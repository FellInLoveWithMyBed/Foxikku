package eu.kanade.tachiyomi.source.manga

import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import exh.source.MERGED_SOURCE_ID
import logcat.LogPriority
import mihon.domain.items.chapter.interactor.FilterChaptersForDownload
import okhttp3.Request
import okhttp3.Response
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.injectLazy

// FOX --> merged entries, ported from Komikku (MergedSource)
class MergedMangaSource : HttpSource() {
    private val getManga: GetManga by injectLazy()
    private val getMergedReferencesById: GetMergedReferencesById by injectLazy()
    private val getChaptersByMangaId: GetChaptersByMangaId by injectLazy()
    private val syncChaptersWithSource: SyncChaptersWithSource by injectLazy()
    private val filterChaptersForDownload: FilterChaptersForDownload by injectLazy()
    private val sourceManager: MangaSourceManager by injectLazy()
    private val downloadManager: MangaDownloadManager by injectLazy()

    override val id: Long = MERGED_SOURCE_ID

    override val baseUrl = ""

    override val lang = "all"

    override val name = "MergedSource"

    override val supportsLatest = false

    override fun popularMangaRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun popularMangaParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request =
        throw UnsupportedOperationException()

    override fun searchMangaParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    override fun latestUpdatesParse(response: Response): MangasPage = throw UnsupportedOperationException()
    override fun mangaDetailsParse(response: Response): SManga = throw UnsupportedOperationException()
    override fun chapterListParse(response: Response): List<SChapter> = throw UnsupportedOperationException()
    override fun chapterPageParse(response: Response): SChapter = throw UnsupportedOperationException()
    override fun pageListParse(response: Response): List<Page> = throw UnsupportedOperationException()
    override fun imageUrlParse(response: Response): String = throw UnsupportedOperationException()

    override suspend fun getMangaDetails(manga: SManga): SManga {
        val mergedManga = getManga.await(manga.url, id) ?: return manga
        val references = getMergedReferencesById.await(mergedManga.id)
        val infoReference = references.firstOrNull { it.isInfoManga }
            ?: references.firstOrNull { it.mangaId != null && it.mangaId != it.mergeId }
        val infoManga = infoReference
            ?.takeIf { it.mangaId != mergedManga.id }
            ?.let { getManga.await(it.mangaUrl, it.mangaSourceId) }
        return (infoManga ?: mergedManga).toSManga().also {
            it.url = manga.url
            it.thumbnail_url = infoManga?.thumbnailUrl ?: mergedManga.ogThumbnailUrl
        }
    }

    override suspend fun getChapterList(manga: SManga): List<SChapter> = throw UnsupportedOperationException()

    /**
     * Fetches chapter updates for every entry in the merge, syncs them to their own entry and
     * queues downloads for the entries that have downloads enabled.
     */
    suspend fun fetchChaptersAndSync(manga: Manga, fetchWindow: Pair<Long, Long>): MergedUpdateResult {
        val references = getMergedReferencesById.await(manga.id)
        if (references.isEmpty()) {
            throw IllegalStateException("Merged manga has no references")
        }
        var hasDownloads = false
        val newChapters = mutableListOf<Chapter>()
        for (reference in references) {
            if (reference.mangaSourceId == MERGED_SOURCE_ID || !reference.getChapterUpdates) continue
            val mangaId = reference.mangaId ?: continue
            try {
                val childManga = getManga.await(mangaId) ?: continue
                val source = sourceManager.getOrStub(childManga.source)
                val knownChapters = getChaptersByMangaId.await(childManga.id).map { it.toSChapter() }
                val update = source.getMangaUpdate(
                    manga = childManga.toSManga(),
                    chapters = knownChapters,
                    fetchDetails = false,
                    fetchChapters = true,
                )
                val syncedChapters = syncChaptersWithSource.await(
                    rawSourceChapters = update.chapters,
                    manga = childManga,
                    source = source,
                    manualFetch = false,
                    fetchWindow = fetchWindow,
                )
                if (reference.downloadChapters && syncedChapters.isNotEmpty()) {
                    val chaptersToDownload = filterChaptersForDownload.await(childManga, syncedChapters)
                    if (chaptersToDownload.isNotEmpty()) {
                        downloadManager.downloadChapters(childManga, chaptersToDownload, autoStart = false)
                        hasDownloads = true
                    }
                }
                newChapters.addAll(syncedChapters)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to update merged entry $mangaId of ${manga.id}" }
            }
        }
        return MergedUpdateResult(newChapters, hasDownloads)
    }
}

data class MergedUpdateResult(
    val newChapters: List<Chapter>,
    val hasDownloads: Boolean,
)
// FOX <--
