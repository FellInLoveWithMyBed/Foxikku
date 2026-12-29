// FOX --> ported from komikku-app/komikku, mass migration. Adapted for manga.
package mihon.feature.migration.list

import androidx.annotation.FloatRange
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.manga.getNameForMangaInfo
import eu.kanade.tachiyomi.util.MangaUpdateMutex
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import logcat.LogPriority
import mihon.domain.migration.usecase.MigrateMangaUseCase
import mihon.feature.migration.list.model.MangaChapterInfo
import mihon.feature.migration.list.model.MigratingManga
import mihon.feature.migration.list.model.MigratingManga.SearchResult
import mihon.feature.migration.list.search.SmartMangaSearchEngine
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MangaMigrationListScreenModel(
    mangaIds: Collection<Long>,
    extraSearchQuery: String?,
    runManually: Boolean = false,
    val preferences: SourcePreferences = Injekt.get(),
    private val sourceManager: MangaSourceManager = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val syncChaptersWithSource: SyncChaptersWithSource = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
) : StateScreenModel<MangaMigrationListScreenModel.State>(State()) {

    private val smartSearchEngine = SmartMangaSearchEngine(extraSearchQuery)

    private val migrateManga: MigrateMangaUseCase by lazy {
        MigrateMangaUseCase(
            sourceManager = sourceManager,
            trackerManager = Injekt.get(),
            downloadManager = Injekt.get(),
            updateManga = updateManga,
            syncChaptersWithSource = syncChaptersWithSource,
            getChaptersByMangaId = getChaptersByMangaId,
            updateChapter = Injekt.get(),
            getCategories = Injekt.get(),
            setMangaCategories = Injekt.get(),
            getTracks = Injekt.get(),
            insertTrack = Injekt.get(),
            coverCache = Injekt.get(),
            sourcePreferences = preferences,
        )
    }

    val items
        inline get() = state.value.items

    private var hideUnmatched = preferences.mangaMigrationHideUnmatched().get()
    private var hideWithoutUpdates = preferences.mangaMigrationHideWithoutUpdates().get()
    private var prioritizeByChapters = preferences.mangaMigrationPrioritizeByChapters().get()
    private var deepSearchMode = preferences.mangaMigrationDeepSearchMode().get()

    private val navigateBackChannel = Channel<Unit>()
    val navigateBackEvent = navigateBackChannel.receiveAsFlow()

    private var migrateJob: Job? = null

    init {
        screenModelScope.launchIO {
            val manga = mangaIds
                .map {
                    async {
                        val manga = getManga.await(it) ?: return@async null
                        val chapterInfo = getChapterInfo(it)
                        MigratingManga(
                            manga = manga,
                            chapterCount = chapterInfo.chapterCount,
                            latestChapter = chapterInfo.latestChapter,
                            source = sourceManager.getOrStub(manga.source).getNameForMangaInfo(),
                            parentContext = screenModelScope.coroutineContext,
                        ).apply {
                            if (runManually) searchResult.value = SearchResult.NotFound
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
            mutableState.update { it.copy(items = manga.toImmutableList()) }
            if (runManually) return@launchIO
            runMigrations(manga)
        }
    }

    private suspend fun getChapterInfo(id: Long) = getChaptersByMangaId.await(id).let { chapters ->
        MangaChapterInfo(
            latestChapter = chapters.maxOfOrNull { it.chapterNumber },
            chapterCount = chapters.size,
        )
    }

    private suspend fun Manga.toSuccessSearchResult(): SearchResult.Success {
        val chapterInfo = getChapterInfo(id)
        val source = sourceManager.getOrStub(source).getNameForMangaInfo()
        return SearchResult.Success(
            manga = this,
            chapterCount = chapterInfo.chapterCount,
            latestChapter = chapterInfo.latestChapter,
            source = source,
        )
    }

    private fun migrationSources(): List<CatalogueSource> {
        return preferences.mangaMigrationSources().get()
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .mapNotNull { sourceManager.get(it) as? CatalogueSource }
    }

    private suspend fun runMigrations(mangaList: List<MigratingManga>) {
        val sources = migrationSources()

        for (manga in mangaList) {
            if (!currentCoroutineContext().isActive) break
            if (manga.manga.id !in state.value.mangaIds) continue
            if (manga.searchResult.value != SearchResult.Searching) continue
            if (!manga.migrationScope.isActive) continue

            val result = try {
                manga.searchingJob = manga.migrationScope.async {
                    if (prioritizeByChapters) {
                        val sourceSemaphore = Semaphore(5)
                        sources.map { source ->
                            async innerAsync@{
                                sourceSemaphore.withPermit {
                                    val result = searchSource(manga.manga, source, deepSearchMode)
                                    if (result == null || result.second.chapterCount == 0) return@innerAsync null
                                    result
                                }
                            }
                        }
                            .mapNotNull { it.await() }
                            .maxByOrNull { it.second.latestChapter ?: 0.0 }
                    } else {
                        sources.forEach { source ->
                            val result = searchSource(manga.manga, source, deepSearchMode)
                            if (result != null) return@async result
                        }
                        null
                    }
                }
                manga.searchingJob?.await()
            } catch (_: CancellationException) {
                continue
            }

            if (result != null && result.first.thumbnailUrl == null) {
                try {
                    updateManga.awaitUpdateFromSource(
                        localManga = result.first,
                        remoteManga = sourceManager.getOrStub(result.first.source)
                            .getMangaDetails(result.first.toSManga()),
                        manualFetch = true,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A missing cover does not stop the migration
                }
            }

            manga.searchResult.value = result?.first?.toSuccessSearchResult() ?: SearchResult.NotFound

            if (result == null && hideUnmatched) {
                removeManga(manga)
            }
            if (result != null &&
                hideWithoutUpdates &&
                (result.second.latestChapter ?: 0.0) <= (manga.latestChapter ?: 0.0)
            ) {
                removeManga(manga)
            }

            updateMigrationProgress()
        }
    }

    private suspend fun searchSource(
        manga: Manga,
        source: CatalogueSource,
        deepSearchMode: Boolean,
    ): Pair<Manga, MangaChapterInfo>? {
        return try {
            val searchResult = if (deepSearchMode) {
                smartSearchEngine.deepSearch(source, manga.title)
            } else {
                smartSearchEngine.regularSearch(source, manga.title)
            }

            if (searchResult == null || (searchResult.url == manga.url && source.id == manga.source)) return null

            val localManga = networkToLocalManga.await(searchResult.toDomainManga(source.id))
            try {
                val knownChapters = getChaptersByMangaId.await(localManga.id).map { it.toSChapter() }
                val update = MangaUpdateMutex.withLock(localManga.id) {
                    source.getMangaUpdate(
                        manga = localManga.toSManga(),
                        chapters = knownChapters,
                        fetchDetails = false,
                        fetchChapters = true,
                    )
                }
                syncChaptersWithSource.await(update.chapters, localManga, source)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
            localManga to getChapterInfo(localManga.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun updateMigrationProgress() {
        mutableState.update { state ->
            state.copy(
                finishedCount = state.items.count { it.searchResult.value != SearchResult.Searching },
                migrationComplete = state.migrationComplete(),
            )
        }
        if (items.isEmpty()) {
            navigateBack()
        }
    }

    private fun State.migrationComplete() =
        items.all { it.searchResult.value != SearchResult.Searching } &&
            items.any { it.searchResult.value is SearchResult.Success }

    /** Set a manga picked from the manual search as the migration target. */
    fun useMangaForMigration(current: Long, target: Long) {
        val migratingManga = items.find { it.manga.id == current } ?: return
        migratingManga.searchResult.value = SearchResult.Searching
        screenModelScope.launchIO {
            val result = migratingManga.migrationScope.async {
                val manga = getManga.await(target) ?: return@async null
                try {
                    val source = sourceManager.get(manga.source) ?: return@async null
                    val knownChapters = getChaptersByMangaId.await(manga.id).map { it.toSChapter() }
                    val update = MangaUpdateMutex.withLock(manga.id) {
                        source.getMangaUpdate(
                            manga = manga.toSManga(),
                            chapters = knownChapters,
                            fetchDetails = false,
                            fetchChapters = true,
                        )
                    }
                    syncChaptersWithSource.await(update.chapters, manga, source, manualFetch = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return@async null
                }
                manga
            }
                .await()

            if (result == null) {
                migratingManga.searchResult.value = SearchResult.NotFound
                return@launchIO
            }

            try {
                updateManga.awaitUpdateFromSource(
                    localManga = result,
                    remoteManga = sourceManager.getOrStub(result.source).getMangaDetails(result.toSManga()),
                    manualFetch = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A missing cover does not stop the migration
            }
            migratingManga.searchResult.value = result.toSuccessSearchResult()
            updateMigrationProgress()
        }
    }

    fun migrateMangaList() {
        runBatch(replace = true)
    }

    fun copyMangaList() {
        runBatch(replace = false)
    }

    private fun runBatch(replace: Boolean) {
        migrateJob = screenModelScope.launchIO {
            mutableState.update { it.copy(dialog = Dialog.Progress(0f)) }
            val items = items
            try {
                items.forEachIndexed { index, migrating ->
                    try {
                        ensureActive()
                        val target = (migrating.searchResult.value as? SearchResult.Success)?.manga
                        if (target != null) {
                            migrateManga(current = migrating.manga, target = target, replace = replace)
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        logcat(LogPriority.WARN, e)
                    }
                    mutableState.update {
                        it.copy(dialog = Dialog.Progress((index.toFloat() / items.size).coerceAtMost(1f)))
                    }
                }

                navigateBack()
            } finally {
                mutableState.update { it.copy(dialog = null) }
                migrateJob = null
            }
        }
    }

    fun cancelMigrate() {
        migrateJob?.cancel()
        migrateJob = null
    }

    private suspend fun navigateBack() {
        navigateBackChannel.send(Unit)
    }

    fun migrateNow(mangaId: Long, replace: Boolean) {
        screenModelScope.launchIO {
            val migrating = items.find { it.manga.id == mangaId } ?: return@launchIO
            val target = (migrating.searchResult.value as? SearchResult.Success)?.manga ?: return@launchIO
            val migrated = migrateManga(current = migrating.manga, target = target, replace = replace)
            if (migrated) {
                removeManga(mangaId)
            }
        }
    }

    /** Stop the search but keep the entry in the list, so the user can search by hand. */
    fun cancelManga(mangaId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.manga.id == mangaId } ?: return@launchIO
            item.searchingJob?.cancel()
            item.searchingJob = null
            item.searchResult.value = SearchResult.NotFound
            updateMigrationProgress()
        }
    }

    fun removeManga(mangaId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.manga.id == mangaId } ?: return@launchIO
            removeManga(item)
            item.migrationScope.cancel()
            updateMigrationProgress()
        }
    }

    private fun removeManga(item: MigratingManga) {
        mutableState.update { it.copy(items = items.toPersistentList().remove(item)) }
    }

    override fun onDispose() {
        super.onDispose()
        items.forEach {
            it.migrationScope.cancel()
        }
    }

    fun showMigrateDialog(copy: Boolean) {
        mutableState.update { state ->
            state.copy(
                dialog = Dialog.Migrate(
                    copy = copy,
                    totalCount = state.items.size,
                    skippedCount = state.items.count { it.searchResult.value == SearchResult.NotFound },
                ),
            )
        }
    }

    fun showExitDialog() {
        mutableState.update {
            it.copy(dialog = Dialog.Exit)
        }
    }

    fun dismissDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    fun openOptionsDialog() {
        mutableState.update {
            it.copy(dialog = Dialog.Options)
        }
    }

    fun updateOptions() {
        hideUnmatched = preferences.mangaMigrationHideUnmatched().get()
        hideWithoutUpdates = preferences.mangaMigrationHideWithoutUpdates().get()
        prioritizeByChapters = preferences.mangaMigrationPrioritizeByChapters().get()
        deepSearchMode = preferences.mangaMigrationDeepSearchMode().get()
    }

    sealed interface Dialog {
        data class Migrate(val copy: Boolean, val totalCount: Int, val skippedCount: Int) : Dialog
        data class Progress(@FloatRange(0.0, 1.0) val progress: Float) : Dialog
        data object Exit : Dialog
        data object Options : Dialog
    }

    data class State(
        val items: ImmutableList<MigratingManga> = persistentListOf(),
        val finishedCount: Int = 0,
        val migrationComplete: Boolean = false,
        val dialog: Dialog? = null,
    ) {
        val mangaIds: List<Long> = items.map { it.manga.id }
    }
}
// FOX <--
