// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.list

import androidx.annotation.FloatRange
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.anime.model.toDomainAnime
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.source.anime.getNameForAnimeInfo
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
import mihon.domain.migration.usecase.MigrateAnimeUseCase
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import mihon.feature.migration.list.model.ChapterInfo
import mihon.feature.migration.list.model.MigratingAnime
import mihon.feature.migration.list.model.MigratingAnime.SearchResult
import mihon.feature.migration.list.search.SmartAnimeSearchEngine
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MigrationListScreenModel(
    animeIds: Collection<Long>,
    extraSearchQuery: String?,
    runManually: Boolean = false,
    val preferences: SourcePreferences = Injekt.get(),
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val getAnime: GetAnime = Injekt.get(),
    private val networkToLocalAnime: NetworkToLocalAnime = Injekt.get(),
    private val updateAnimeFromRemote: UpdateAnimeFromRemote = Injekt.get(),
    private val syncEpisodesWithSource: SyncEpisodesWithSource = Injekt.get(),
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId = Injekt.get(),
) : StateScreenModel<MigrationListScreenModel.State>(State()) {

    private val smartSearchEngine = SmartAnimeSearchEngine(extraSearchQuery)

    private val migrateAnime: MigrateAnimeUseCase by lazy {
        MigrateAnimeUseCase(
            sourceManager = sourceManager,
            trackerManager = Injekt.get(),
            downloadManager = Injekt.get(),
            updateAnime = Injekt.get(),
            updateAnimeFromRemote = updateAnimeFromRemote,
            getEpisodesByAnimeId = getEpisodesByAnimeId,
            updateEpisode = Injekt.get(),
            getCategories = Injekt.get(),
            setAnimeCategories = Injekt.get(),
            getTracks = Injekt.get(),
            insertTrack = Injekt.get(),
            coverCache = Injekt.get(),
            backgroundCache = Injekt.get(),
            sourcePreferences = preferences,
        )
    }

    val items
        inline get() = state.value.items

    private var hideUnmatched = preferences.migrationHideUnmatched().get()
    private var hideWithoutUpdates = preferences.migrationHideWithoutUpdates().get()
    private var prioritizeByEpisodes = preferences.migrationPrioritizeByEpisodes().get()
    private var deepSearchMode = preferences.migrationDeepSearchMode().get()

    private val navigateBackChannel = Channel<Unit>()
    val navigateBackEvent = navigateBackChannel.receiveAsFlow()

    private var migrateJob: Job? = null

    init {
        screenModelScope.launchIO {
            val anime = animeIds
                .map {
                    async {
                        val anime = getAnime.await(it) ?: return@async null
                        val episodeInfo = getEpisodeInfo(it)
                        MigratingAnime(
                            anime = anime,
                            episodeCount = episodeInfo.episodeCount,
                            latestEpisode = episodeInfo.latestEpisode,
                            source = sourceManager.getOrStub(anime.source).getNameForAnimeInfo(),
                            parentContext = screenModelScope.coroutineContext,
                        ).apply {
                            if (runManually) searchResult.value = SearchResult.NotFound
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
            mutableState.update { it.copy(items = anime.toImmutableList()) }
            if (runManually) return@launchIO
            runMigrations(anime)
        }
    }

    private suspend fun getEpisodeInfo(id: Long) = getEpisodesByAnimeId.await(id).let { episodes ->
        ChapterInfo(
            latestEpisode = episodes.maxOfOrNull { it.episodeNumber },
            episodeCount = episodes.size,
        )
    }

    private suspend fun Anime.toMismatchSearchResult(): SearchResult.MismatchedFetchType {
        val episodeInfo = getEpisodeInfo(id)
        val source = sourceManager.getOrStub(source).getNameForAnimeInfo()
        return SearchResult.MismatchedFetchType(
            anime = this,
            episodeCount = episodeInfo.episodeCount,
            source = source,
        )
    }

    private suspend fun Anime.toSuccessSearchResult(): SearchResult.Success {
        val episodeInfo = getEpisodeInfo(id)
        val source = sourceManager.getOrStub(source).getNameForAnimeInfo()
        return SearchResult.Success(
            anime = this,
            episodeCount = episodeInfo.episodeCount,
            latestEpisode = episodeInfo.latestEpisode,
            source = source,
        )
    }

    private fun migrationSources(): List<AnimeCatalogueSource> {
        return preferences.migrationSources().get()
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .mapNotNull { sourceManager.get(it) as? AnimeCatalogueSource }
    }

    private suspend fun runMigrations(animeList: List<MigratingAnime>) {
        val sources = migrationSources()

        for (anime in animeList) {
            if (!currentCoroutineContext().isActive) break
            if (anime.anime.id !in state.value.animeIds) continue
            if (anime.searchResult.value != SearchResult.Searching) continue
            if (!anime.migrationScope.isActive) continue

            val result = try {
                anime.searchingJob = anime.migrationScope.async {
                    if (prioritizeByEpisodes) {
                        val sourceSemaphore = Semaphore(5)
                        sources.map { source ->
                            async innerAsync@{
                                sourceSemaphore.withPermit {
                                    val result = searchSource(anime.anime, source, deepSearchMode)
                                    if (result == null || result.second.episodeCount == 0) return@innerAsync null
                                    result
                                }
                            }
                        }
                            .mapNotNull { it.await() }
                            .maxByOrNull { it.second.latestEpisode ?: 0.0 }
                    } else {
                        sources.forEach { source ->
                            val result = searchSource(anime.anime, source, deepSearchMode)
                            if (result != null) return@async result
                        }
                        null
                    }
                }
                anime.searchingJob?.await()
            } catch (_: CancellationException) {
                continue
            }

            if (result != null && result.first.thumbnailUrl == null) {
                try {
                    val newAnime = sourceManager.getOrStub(result.first.source)
                    updateAnimeFromRemote.awaitEpisodesUpdate(
                        source = newAnime,
                        anime = result.first,
                        fetchDetails = true,
                        manualFetch = true,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A missing cover does not stop the migration
                }
            }

            anime.searchResult.value = result?.first?.let {
                if (anime.anime.fetchType == it.fetchType) {
                    it.toSuccessSearchResult()
                } else {
                    it.toMismatchSearchResult()
                }
            } ?: SearchResult.NotFound

            if (result == null && hideUnmatched) {
                removeAnime(anime)
            }
            if (result != null &&
                hideWithoutUpdates &&
                (result.second.latestEpisode ?: 0.0) <= (anime.latestEpisode ?: 0.0)
            ) {
                removeAnime(anime)
            }

            updateMigrationProgress()
        }
    }

    private suspend fun searchSource(
        anime: Anime,
        source: AnimeCatalogueSource,
        deepSearchMode: Boolean,
    ): Pair<Anime, ChapterInfo>? {
        return try {
            val searchResult = if (deepSearchMode) {
                smartSearchEngine.deepSearch(source, anime.title)
            } else {
                smartSearchEngine.regularSearch(source, anime.title)
            }

            if (searchResult == null || (searchResult.url == anime.url && source.id == anime.source)) return null

            val localAnime = networkToLocalAnime.await(searchResult.toDomainAnime(source.id))
            try {
                val episodes = source.getEpisodeList(localAnime.toSAnime())
                syncEpisodesWithSource.await(episodes, localAnime, source)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
            localAnime to getEpisodeInfo(localAnime.id)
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
        items.all {
            it.searchResult.value != SearchResult.Searching &&
                it.searchResult.value !is SearchResult.MismatchedFetchType
        } &&
            items.any { it.searchResult.value is SearchResult.Success }

    /** Set an anime picked from the manual search as the migration target. */
    fun useAnimeForMigration(current: Long, target: Long, onMissingEpisodes: (FetchType) -> Unit) {
        val migratingAnime = items.find { it.anime.id == current } ?: return
        migratingAnime.searchResult.value = SearchResult.Searching
        screenModelScope.launchIO {
            val result = migratingAnime.migrationScope.async {
                val anime = getAnime.await(target) ?: return@async null
                try {
                    val source = sourceManager.get(anime.source)
                        ?: return@async MigrateSearchResult.Failure(anime.fetchType)
                    val episodes = source.getEpisodeList(anime.toSAnime())
                    syncEpisodesWithSource.await(episodes, anime, source)
                } catch (e: CancellationException) {
                    // FOX fix: do not report a cancelled search as missing episodes.
                    throw e
                } catch (_: Exception) {
                    return@async MigrateSearchResult.Failure(anime.fetchType)
                }
                MigrateSearchResult.Success(anime)
            }
                .await()

            if (result is MigrateSearchResult.Failure) {
                migratingAnime.searchResult.value = SearchResult.NotFound
                withUIContext { onMissingEpisodes(result.fetchType) }
                return@launchIO
            }

            // FOX fix: the target can be gone. Treat it as no match and do not cast null.
            val resultAnime = (result as? MigrateSearchResult.Success)?.anime
            if (resultAnime == null) {
                migratingAnime.searchResult.value = SearchResult.NotFound
                return@launchIO
            }
            if (migratingAnime.anime.fetchType != resultAnime.fetchType) {
                migratingAnime.searchResult.value = resultAnime.toMismatchSearchResult()
                return@launchIO
            }

            try {
                updateAnimeFromRemote.awaitEpisodesUpdate(
                    source = sourceManager.getOrStub(resultAnime.source),
                    anime = resultAnime,
                    fetchDetails = true,
                    manualFetch = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A missing cover does not stop the migration
            }
            migratingAnime.searchResult.value = resultAnime.toSuccessSearchResult()
            updateMigrationProgress()
        }
    }

    fun migrateAnimeList() {
        runBatch(replace = true)
    }

    fun copyAnimeList() {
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
                        val target = (migrating.searchResult.value as? SearchResult.Success)?.anime
                        if (target != null) {
                            migrateAnime(current = migrating.anime, target = target, replace = replace)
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

    fun migrateNow(animeId: Long, replace: Boolean) {
        screenModelScope.launchIO {
            val migrating = items.find { it.anime.id == animeId } ?: return@launchIO
            val target = (migrating.searchResult.value as? SearchResult.Success)?.anime ?: return@launchIO
            val migrated = migrateAnime(current = migrating.anime, target = target, replace = replace)
            if (migrated) {
                removeAnime(animeId)
            }
        }
    }

    /** Stop the search but keep the entry in the list, so the user can search by hand. */
    fun cancelAnime(animeId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.anime.id == animeId } ?: return@launchIO
            item.searchingJob?.cancel()
            item.searchingJob = null
            item.searchResult.value = SearchResult.NotFound
            updateMigrationProgress()
        }
    }

    fun removeAnime(animeId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.anime.id == animeId } ?: return@launchIO
            removeAnime(item)
            item.migrationScope.cancel()
            updateMigrationProgress()
        }
    }

    private fun removeAnime(item: MigratingAnime) {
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
        hideUnmatched = preferences.migrationHideUnmatched().get()
        hideWithoutUpdates = preferences.migrationHideWithoutUpdates().get()
        prioritizeByEpisodes = preferences.migrationPrioritizeByEpisodes().get()
        deepSearchMode = preferences.migrationDeepSearchMode().get()
    }

    private sealed interface MigrateSearchResult {
        data class Success(val anime: Anime) : MigrateSearchResult
        data class Failure(val fetchType: FetchType) : MigrateSearchResult
    }

    sealed interface Dialog {
        data class Migrate(val copy: Boolean, val totalCount: Int, val skippedCount: Int) : Dialog
        data class Progress(@FloatRange(0.0, 1.0) val progress: Float) : Dialog
        data object Exit : Dialog
        data object Options : Dialog
    }

    data class State(
        val items: ImmutableList<MigratingAnime> = persistentListOf(),
        val finishedCount: Int = 0,
        val migrationComplete: Boolean = false,
        val dialog: Dialog? = null,
    ) {
        val animeIds: List<Long> = items.map { it.anime.id }
    }
}
// FOX <--
