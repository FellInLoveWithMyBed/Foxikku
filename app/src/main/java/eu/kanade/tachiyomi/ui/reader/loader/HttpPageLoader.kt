package eu.kanade.tachiyomi.ui.reader.loader

import aniyomi.util.DataSaver
import aniyomi.util.DataSaver.Companion.getImage
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.database.models.manga.toDomainChapter
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.min

/**
 * Loader used to load chapters from an online source.
 */
internal class HttpPageLoader(
    private val chapter: ReaderChapter,
    private val source: HttpSource,
    private val chapterCache: ChapterCache = Injekt.get(),
    // FOX --> instant retry for a failed page (Komikku v1.14.3)
    private val readerPreferences: ReaderPreferences = Injekt.get(),
    // FOX <--
    // SY -->
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    // SY <--
) : PageLoader() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * A queue used to manage requests one by one while allowing priorities.
     */
    private val queue = PriorityBlockingQueue<PriorityPage>()

    private val preloadSize = 4

    // FOX --> retry downloads the image again (Komikku v1.14.3). One lock per page, so a retry outside
    // the queue and a queue entry for the same page never load it twice at once.
    private val pageLocks = ConcurrentHashMap<Int, Mutex>()
    // FOX <--

    // SY -->
    private val dataSaver = DataSaver(source, sourcePreferences)
    // SY <--

    // FOX --> stop queued prefetch work when the reader moves to another chapter
    private val prefetchGuard = PrefetchGuard()
    private var workerJob: Job? = null

    private fun startWorker() {
        if (workerJob?.isActive == true) return
        workerJob = scope.launchIO {
            flow {
                while (true) {
                    // FOX --> retry downloads the image again (Komikku v1.14.3)
                    // The priority travels with the page so a retry can bypass the image cache.
                    emit(runInterruptible { queue.take() })
                    // FOX <--
                }
            }
                // FOX --> retry downloads the image again (Komikku v1.14.3)
                .filter { it.page.status == Page.State.QUEUE || it.priority == PriorityPage.RETRY }
                .collect {
                    if (it.priority == PriorityPage.PREFETCH &&
                        !prefetchGuard.isCurrent(it.prefetchGeneration)
                    ) {
                        return@collect
                    }
                    loadPageExclusively(
                        page = it.page,
                        force = it.priority == PriorityPage.RETRY,
                        onlyIfQueued = it.priority != PriorityPage.RETRY,
                    )
                }
            // FOX <--
        }
    }

    init {
        startWorker()
    }

    override fun cancelPrefetch() {
        prefetchGuard.cancel()
        queue.removeIf { it.priority == PriorityPage.PREFETCH }
        workerJob?.cancel()
        workerJob = null
        startWorker()
    }
    // FOX <--

    override var isLocal: Boolean = false

    /**
     * Returns the page list for a chapter. It tries to return the page list from the local cache,
     * otherwise fallbacks to network.
     */
    override suspend fun getPages(): List<ReaderPage> {
        val pages = try {
            chapterCache.getPageListFromCache(chapter.chapter.toDomainChapter()!!)
        } catch (e: Throwable) {
            if (e is CancellationException) {
                throw e
            }
            source.getPageList(chapter.chapter)
        }
        return pages.mapIndexed { index, page ->
            // Don't trust sources and use our own indexing
            ReaderPage(index, page.url, page.imageUrl)
        }
    }

    /**
     * Loads a page through the queue. Handles re-enqueueing pages if they were evicted from the cache.
     */
    override suspend fun loadPage(page: ReaderPage) = withIOContext {
        val imageUrl = page.imageUrl

        // Check if the image has been deleted
        if (page.status == Page.State.READY &&
            imageUrl != null &&
            !chapterCache.isImageInCache(
                imageUrl,
            )
        ) {
            page.status = Page.State.QUEUE
        }

        // Automatically retry failed pages when subscribed to this page
        if (page.status == Page.State.ERROR) {
            page.status = Page.State.QUEUE
        }

        val queuedPages = mutableListOf<PriorityPage>()
        if (page.status == Page.State.QUEUE) {
            queuedPages += PriorityPage(page, 1).also { queue.offer(it) }
        }
        queuedPages += preloadNextPages(page, preloadSize)

        suspendCancellableCoroutine<Nothing> { continuation ->
            continuation.invokeOnCancellation {
                queuedPages.forEach {
                    if (it.page.status == Page.State.QUEUE) {
                        queue.remove(it)
                    }
                }
            }
        }
    }

    /**
     * Retries a page. This method is only called from user interaction on the viewer.
     */
    override fun retryPage(page: ReaderPage) {
        // FOX --> retry downloads the image again (Komikku v1.14.3). A page whose image failed to decode
        // is still READY, so it is queued too, and the retry skips the cached image.
        if (page.status == Page.State.ERROR || page.status == Page.State.READY) {
            page.status = Page.State.QUEUE
        }
        // FOX --> instant retry (Komikku v1.14.3): load the page now, not after the pages ahead in the queue.
        if (readerPreferences.readerInstantRetry().get()) {
            // Leave the queue at once, so no second queue entry for the page can slip in while it loads.
            if (page.status == Page.State.QUEUE) {
                page.status = Page.State.LOAD_PAGE
            }
            scope.launchIO { loadPageExclusively(page, force = true, onlyIfQueued = false) }
        } else {
            queue.offer(PriorityPage(page, PriorityPage.RETRY))
        }
        // FOX <--
    }

    override fun recycle() {
        super.recycle()
        scope.cancel()
        queue.clear()

        // Cache current page list progress for online chapters to allow a faster reopen
        chapter.pages?.let { pages ->
            scope.launch(NonCancellable) {
                try {
                    // Convert to pages without reader information
                    val pagesToSave = pages.map { Page(it.index, it.url, it.imageUrl) }
                    chapterCache.putPageListToCache(
                        chapter.chapter.toDomainChapter()!!,
                        pagesToSave,
                    )
                } catch (e: Throwable) {
                    if (e is CancellationException) {
                        throw e
                    }
                }
            }
        }
    }

    /**
     * Preloads the given [amount] of pages after the [currentPage] with a lower priority.
     *
     * @return a list of [PriorityPage] that were added to the [queue]
     */
    private fun preloadNextPages(currentPage: ReaderPage, amount: Int): List<PriorityPage> {
        val pageIndex = currentPage.index
        val pages = currentPage.chapter.pages ?: return emptyList()
        if (pageIndex == pages.lastIndex) return emptyList()

        return pages
            .subList(pageIndex + 1, min(pageIndex + 1 + amount, pages.size))
            .mapNotNull {
                if (it.status == Page.State.QUEUE) {
                    PriorityPage(it, PriorityPage.PREFETCH, prefetchGuard.current()).apply { queue.offer(this) }
                } else {
                    null
                }
            }
    }

    // FOX --> retry downloads the image again and instant retry (Komikku v1.14.3)
    private suspend fun loadPageExclusively(page: ReaderPage, force: Boolean, onlyIfQueued: Boolean) {
        pageLocks.computeIfAbsent(page.index) { Mutex() }.withLock {
            if (!onlyIfQueued || page.status == Page.State.QUEUE) {
                internalLoadPage(page, force)
            }
        }
    }
    // FOX <--

    /**
     * Loads the page, retrieving the image URL and downloading the image if necessary.
     * Downloaded images are stored in the chapter cache.
     *
     * @param page the page whose source image has to be downloaded.
     */
    // FOX --> retry downloads the image again (Komikku v1.14.3)
    private suspend fun internalLoadPage(page: ReaderPage, force: Boolean = false) {
        try {
            if (page.imageUrl.isNullOrEmpty()) {
                page.status = Page.State.LOAD_PAGE
                page.imageUrl = source.getImageUrl(page)
            }
            val imageUrl = page.imageUrl!!

            // FOX --> validate image bytes before caching or marking the page ready
            if (force ||
                !chapterCache.isImageInCache(imageUrl) ||
                !isValidImageFile(chapterCache.getImageFile(imageUrl))
            ) {
                // FOX <--
                page.status = Page.State.DOWNLOAD_IMAGE
                val imageResponse = source.getImage(page, dataSaver)
                try {
                    val header = imageResponse.peekBody(16).bytes()
                    if (!isImageHeader(header)) {
                        throw IOException("No image data")
                    }
                    chapterCache.putImageToCache(imageUrl, imageResponse)
                } finally {
                    imageResponse.close()
                }
                if (!isValidImageFile(chapterCache.getImageFile(imageUrl))) {
                    throw IOException("No image data")
                }
            }

            page.stream = { chapterCache.getImageFile(imageUrl).inputStream() }
            page.status = Page.State.READY
        } catch (e: CancellationException) {
            // A chapter switch cancels queued prefetch work. Put the page back in the queue so it
            // loads again when the user returns, and do not show an error for a cancelled load.
            if (page.stream == null) {
                page.status = Page.State.QUEUE
            }
            throw e
        } catch (e: Throwable) {
            page.status = Page.State.ERROR
        }
    }
}

/**
 * Data class used to keep ordering of pages in order to maintain priority.
 */
private class PriorityPage(
    val page: ReaderPage,
    val priority: Int,
    val prefetchGeneration: Int = 0,
) : Comparable<PriorityPage> {
    companion object {
        private val idGenerator = AtomicInteger()

        const val PREFETCH = 0

        // FOX --> retry downloads the image again (Komikku v1.14.3)
        const val RETRY = 2
        // FOX <--
    }

    private val identifier = idGenerator.incrementAndGet()

    override fun compareTo(other: PriorityPage): Int {
        val p = other.priority.compareTo(priority)
        return if (p != 0) p else identifier.compareTo(other.identifier)
    }
}
