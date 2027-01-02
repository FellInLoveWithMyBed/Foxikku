package eu.kanade.tachiyomi.ui.entries.manga

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.util.fastAny
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.palette.graphics.Palette
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import eu.kanade.core.preference.asState
import eu.kanade.core.util.addOrRemove
import eu.kanade.core.util.insertSeparators
import eu.kanade.domain.entries.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.entries.manga.interactor.SetExcludedScanlators
import eu.kanade.domain.entries.manga.interactor.SmartSearchMerge
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.chaptersFiltered
import eu.kanade.domain.entries.manga.model.downloadedFilter
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.GetAvailableScanlators
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.domain.track.manga.interactor.RefreshMangaTracks
import eu.kanade.domain.track.manga.interactor.TrackChapter
import eu.kanade.domain.track.model.AutoTrackState
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.entries.manga.MergeCandidate
import eu.kanade.presentation.entries.manga.MergedSettingsEntry
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.manga.MergedMangaSource
import eu.kanade.tachiyomi.source.manga.isLocalOrStub
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.entries.manga.RelatedManga.Companion.isLoading
import eu.kanade.tachiyomi.ui.entries.manga.RelatedManga.Companion.removeDuplicates
import eu.kanade.tachiyomi.ui.entries.manga.RelatedManga.Companion.sorted
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.MangaUpdateMutex
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.removeCovers
import eu.kanade.tachiyomi.util.system.toast
import exh.source.MERGED_SOURCE_ID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.domain.items.chapter.interactor.FilterChaptersForDownload
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.manga.interactor.DeleteMergeById
import tachiyomi.domain.entries.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.entries.manga.interactor.GetMergedMangaById
import tachiyomi.domain.entries.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.interactor.ResetCustomMangaInfo
import tachiyomi.domain.entries.manga.interactor.SetCustomMangaInfo
import tachiyomi.domain.entries.manga.interactor.SetMangaChapterFlags
import tachiyomi.domain.entries.manga.interactor.UpdateMergedSettings
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.entries.manga.model.MergeMangaSettingsUpdate
import tachiyomi.domain.entries.manga.model.MergedMangaReference
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.GetMergedChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.items.chapter.model.NoChaptersException
import tachiyomi.domain.items.chapter.service.calculateChapterGap
import tachiyomi.domain.items.chapter.service.getChapterSort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_add
import tachiyomi.i18n.action_delete
import tachiyomi.i18n.action_ok
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.snack_add_to_manga_library
import tachiyomi.i18n.aniyomi.trackers_updated_summary_manga
import tachiyomi.i18n.chapter_settings_updated
import tachiyomi.i18n.confirm_tracker_update
import tachiyomi.i18n.delete_downloads_for_manga
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.merge_unknown_entry
import tachiyomi.i18n.internal_error
import tachiyomi.i18n.no_chapters_error
import tachiyomi.i18n.track_error
import tachiyomi.source.local.entries.manga.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.floor

class MangaScreenModel(
    private val context: Context,
    private val lifecycle: Lifecycle,
    private val mangaId: Long,
    private val isFromSource: Boolean,
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val trackPreferences: TrackPreferences = Injekt.get(),
    readerPreferences: ReaderPreferences = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    private val trackChapter: TrackChapter = Injekt.get(),
    private val downloadManager: MangaDownloadManager = Injekt.get(),
    private val downloadCache: MangaDownloadCache = Injekt.get(),
    private val getMangaAndChapters: GetMangaWithChapters = Injekt.get(),
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga = Injekt.get(),
    private val getAvailableScanlators: GetAvailableScanlators = Injekt.get(),
    private val getExcludedScanlators: GetExcludedScanlators = Injekt.get(),
    private val setExcludedScanlators: SetExcludedScanlators = Injekt.get(),
    private val setMangaChapterFlags: SetMangaChapterFlags = Injekt.get(),
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags = Injekt.get(),
    private val setReadStatus: SetReadStatus = Injekt.get(),
    private val updateChapter: UpdateChapter = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    // FOX --> merged entries
    private val getMergedChaptersByMangaId: GetMergedChaptersByMangaId = Injekt.get(),
    private val getMergedMangaById: GetMergedMangaById = Injekt.get(),
    private val getMergedReferencesById: GetMergedReferencesById = Injekt.get(),
    private val updateMergedSettings: UpdateMergedSettings = Injekt.get(),
    private val deleteMergeById: DeleteMergeById = Injekt.get(),
    private val smartSearchMerge: SmartSearchMerge = Injekt.get(),
    // FOX <--
    private val syncChaptersWithSource: SyncChaptersWithSource = Injekt.get(),
    private val getCategories: GetMangaCategories = Injekt.get(),
    private val getTracks: GetMangaTracks = Injekt.get(),
    private val addTracks: AddMangaTracks = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val mangaRepository: MangaRepository = Injekt.get(),
    private val filterChaptersForDownload: FilterChaptersForDownload = Injekt.get(),
    // FOX --> related manga suggestions, ported from Komikku/Anikku
    private val uiPreferences: UiPreferences = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val getMangaInteractor: GetManga = Injekt.get(),
    // FOX --> custom manga info edit dialog
    private val setCustomMangaInfo: SetCustomMangaInfo = Injekt.get(),
    private val resetCustomMangaInfo: ResetCustomMangaInfo = Injekt.get(),
    // FOX <--
    // FOX <--
    val snackbarHostState: SnackbarHostState = SnackbarHostState(),
) : StateScreenModel<MangaScreenModel.State>(State.Loading) {

    // FOX --> cover based theme, ported from Komikku/Anikku
    val themeCoverBased = uiPreferences.themeCoverBased().get()
    // FOX <--

    private val successState: State.Success?
        get() = state.value as? State.Success

    val manga: Manga?
        get() = successState?.manga

    val source: MangaSource?
        get() = successState?.source

    private val isFavorited: Boolean
        get() = manga?.favorite ?: false

    private val allChapters: List<ChapterList.Item>?
        get() = successState?.chapters

    private val filteredChapters: List<ChapterList.Item>?
        get() = successState?.processedChapters

    val chapterSwipeStartAction = libraryPreferences.swipeChapterEndAction().get()
    val chapterSwipeEndAction = libraryPreferences.swipeChapterStartAction().get()
    var autoTrackState = trackPreferences.autoUpdateTrackOnMarkRead().get()

    private val skipFiltered by readerPreferences.skipFiltered().asState(screenModelScope)

    val isUpdateIntervalEnabled =
        LibraryPreferences.ENTRY_OUTSIDE_RELEASE_PERIOD in libraryPreferences.autoUpdateItemRestrictions().get()

    private val selectedPositions: Array<Int> = arrayOf(-1, -1) // first and last selected index in list
    private val selectedChapterIds: HashSet<Long> = HashSet()

    internal var isFromChangeCategory: Boolean = false

    internal val autoOpenTrack: Boolean
        get() = successState?.trackingAvailable == true && trackPreferences.trackOnAddingToLibrary().get()

    /**
     * Helper function to update the UI state only if it's currently in success state
     */
    private inline fun updateSuccessState(func: (State.Success) -> State.Success) {
        mutableState.update {
            when (it) {
                State.Loading -> it
                is State.Success -> func(it)
            }
        }
    }

    init {
        screenModelScope.launchIO {
            getMangaAndChapters.subscribe(mangaId, applyScanlatorFilter = true)
                // FOX --> merged entries: the chapter list contains all entries in the merge
                .combine(
                    getMergedChaptersByMangaId.subscribe(mangaId, dedupe = true, applyFilter = true),
                ) { mangaAndChapters, mergedChapters ->
                    val (manga, chapters) = mangaAndChapters
                    if (manga.source == MERGED_SOURCE_ID) manga to mergedChapters else manga to chapters
                }
                .distinctUntilChanged()
                // FOX <--
                .combine(downloadCache.changes) { mangaAndChapters, _ -> mangaAndChapters }
                .combine(downloadManager.queueState) { mangaAndChapters, _ -> mangaAndChapters }
                .flowWithLifecycle(lifecycle)
                .collectLatest { (manga, chapters) ->
                    updateSuccessState {
                        it.copy(
                            manga = manga,
                            chapters = chapters.toChapterListItems(manga),
                        )
                    }
                }
        }

        screenModelScope.launchIO {
            getExcludedScanlators.subscribe(mangaId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { excludedScanlators ->
                    updateSuccessState {
                        it.copy(excludedScanlators = excludedScanlators)
                    }
                }
        }

        screenModelScope.launchIO {
            getAvailableScanlators.subscribe(mangaId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { availableScanlators ->
                    updateSuccessState {
                        it.copy(availableScanlators = availableScanlators)
                    }
                }
        }

        observeDownloads()

        screenModelScope.launchIO {
            val manga = getMangaAndChapters.awaitManga(mangaId)
            // FOX --> merged entries
            val chapters = (
                if (manga.source == MERGED_SOURCE_ID) {
                    getMergedChaptersByMangaId.await(mangaId, dedupe = true, applyFilter = true)
                } else {
                    getMangaAndChapters.awaitChapters(mangaId, applyScanlatorFilter = true)
                }
                ).toChapterListItems(manga)
            // FOX <--

            if (!manga.favorite) {
                setMangaDefaultChapterFlags.await(manga)
            }

            val needRefreshInfo = !manga.initialized
            val needRefreshChapter = chapters.isEmpty()

            // Show what we have earlier
            mutableState.update {
                State.Success(
                    manga = manga,
                    source = Injekt.get<MangaSourceManager>().getOrStub(manga.source),
                    isFromSource = isFromSource,
                    chapters = chapters,
                    availableScanlators = getAvailableScanlators.await(mangaId),
                    excludedScanlators = getExcludedScanlators.await(mangaId),
                    isRefreshingData = needRefreshInfo || needRefreshChapter,
                    dialog = null,
                    // FOX --> cover based theme, ported from Komikku/Anikku
                    seedColor = manga.asMangaCover().vibrantCoverColor?.let { Color(it) },
                    // FOX <--
                )
            }
            // FOX --> cover based theme, ported from Komikku/Anikku
            if (themeCoverBased) screenModelScope.launchIO { setPaletteColor(manga) }
            // FOX <--

            // Start observe tracking since it only needs mangaId
            observeTrackers()

            // Fetch info-chapters when needed
            if (screenModelScope.isActive) {
                val fetchFromSourceTasks = listOf(
                    async { if (needRefreshInfo) fetchMangaFromSource() },
                    async { if (needRefreshChapter) fetchChaptersFromSource() },
                )
                fetchFromSourceTasks.awaitAll()
            }

            // Initial loading finished
            updateSuccessState { it.copy(isRefreshingData = false) }

            // FOX --> related manga suggestions, ported from Komikku/Anikku
            launch { fetchRelatedMangasFromSource() }
            // FOX <--
        }
    }

    fun fetchAllFromSource(manualFetch: Boolean = true) {
        screenModelScope.launch {
            updateSuccessState { it.copy(isRefreshingData = true) }
            val fetchFromSourceTasks = listOf(
                async { fetchMangaFromSource(manualFetch) },
                async { fetchChaptersFromSource(manualFetch) },
                // FOX --> related manga suggestions, ported from Komikku/Anikku
                async { fetchRelatedMangasFromSource() },
                // FOX <--
                // FOX --> two-way tracker sync on refresh, ported from Komikku
                async { syncTrackers() },
                // FOX <--
            )
            fetchFromSourceTasks.awaitAll()
            updateSuccessState { it.copy(isRefreshingData = false) }
        }
    }

    // FOX --> two-way tracker sync on refresh, ported from Komikku
    private suspend fun syncTrackers() {
        if (!trackPreferences.autoSyncProgressFromTrackers().get()) return
        refreshTrackers(enhancedTrackersOnly = false)
    }
    // FOX <--

    // Manga info - start

    /**
     * Fetch manga information from source.
     */
    private suspend fun fetchMangaFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return
        try {
            withIOContext {
                // FOX --> one combined call, so extensions built for extensions-lib 1.6 work
                val knownChapters = getChaptersByMangaId.await(state.manga.id)
                    .map { it.toSChapter() }
                val update = MangaUpdateMutex.withLock(state.manga.id) {
                    state.source.getMangaUpdate(
                        manga = state.manga.toSManga(),
                        chapters = knownChapters,
                        fetchDetails = true,
                        fetchChapters = false,
                    )
                }
                updateManga.awaitUpdateFromSource(state.manga, update.manga, manualFetch)
                // FOX <--
            }
        } catch (e: Throwable) {
            // Ignore early hints "errors" that aren't handled by OkHttp
            if (e is HttpException && e.code == 103) return

            logcat(LogPriority.ERROR, e)
            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = with(context) { e.formattedMessage })
            }
        }
    }

    fun toggleFavorite() {
        toggleFavorite(
            onRemoved = {
                screenModelScope.launch {
                    if (!hasDownloads()) return@launch
                    val result = snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.delete_downloads_for_manga),
                        actionLabel = context.stringResource(MR.strings.action_delete),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        deleteDownloads()
                    }
                }
            },
        )
    }

    /**
     * Update favorite status of manga, (removes / adds) manga (to / from) library.
     */
    fun toggleFavorite(
        onRemoved: () -> Unit,
        checkDuplicate: Boolean = true,
    ) {
        val state = successState ?: return
        screenModelScope.launchIO {
            val manga = state.manga

            if (isFavorited) {
                // Remove from library
                if (updateManga.awaitUpdateFavorite(manga.id, false)) {
                    // Remove covers and update last modified in db
                    if (manga.removeCovers() != manga) {
                        updateManga.awaitUpdateCoverLastModified(manga.id)
                    }
                    withUIContext { onRemoved() }
                }
            } else {
                // Add to library
                // First, check if duplicate exists if callback is provided
                if (checkDuplicate) {
                    val duplicate = getDuplicateLibraryManga.await(manga).getOrNull(0)

                    if (duplicate != null) {
                        updateSuccessState {
                            it.copy(
                                dialog = Dialog.DuplicateManga(manga, duplicate),
                            )
                        }
                        return@launchIO
                    }
                }

                // Now check if user previously set categories, when available
                val categories = getCategories()
                val defaultCategoryId = libraryPreferences.defaultMangaCategory().get().toLong()
                val defaultCategory = categories.find { it.id == defaultCategoryId }
                when {
                    // Default category set
                    defaultCategory != null -> {
                        val result = updateManga.awaitUpdateFavorite(manga.id, true)
                        if (!result) return@launchIO
                        moveMangaToCategory(defaultCategory)
                    }

                    // Automatic 'Default' or no categories
                    defaultCategoryId == 0L || categories.isEmpty() -> {
                        val result = updateManga.awaitUpdateFavorite(manga.id, true)
                        if (!result) return@launchIO
                        moveMangaToCategory(null)
                    }

                    // Choose a category
                    else -> {
                        isFromChangeCategory = true
                        showChangeCategoryDialog()
                    }
                }

                // Finally match with enhanced tracking when available
                addTracks.bindEnhancedTrackers(manga, state.source)
                if (autoOpenTrack) {
                    showTrackDialog()
                }
            }
        }
    }

    fun showChangeCategoryDialog() {
        val manga = successState?.manga ?: return
        screenModelScope.launch {
            val categories = getCategories()
            val selection = getMangaCategoryIds(manga)
            updateSuccessState { successState ->
                successState.copy(
                    dialog = Dialog.ChangeCategory(
                        manga = manga,
                        initialSelection = categories.mapAsCheckboxState { it.id in selection }.toImmutableList(),
                    ),
                )
            }
        }
    }

    fun showSetMangaFetchIntervalDialog() {
        val manga = successState?.manga ?: return
        updateSuccessState {
            it.copy(dialog = Dialog.SetMangaFetchInterval(manga))
        }
    }

    fun setFetchInterval(manga: Manga, interval: Int) {
        screenModelScope.launchIO {
            if (
                updateManga.awaitUpdateFetchInterval(
                    // Custom intervals are negative
                    manga.copy(fetchInterval = -interval),
                )
            ) {
                val updatedManga = mangaRepository.getMangaById(manga.id)
                updateSuccessState { it.copy(manga = updatedManga) }
            }
        }
    }

    /**
     * Returns true if the manga has any downloads.
     */
    private suspend fun hasDownloads(): Boolean {
        val manga = successState?.manga ?: return false
        val children = if (manga.source == MERGED_SOURCE_ID) {
            getMergedMangaById.await(manga.id)
        } else {
            emptyList()
        }
        return hasMergedDownloads(manga, children) { downloadManager.getDownloadCount(it) }
    }

    /**
     * Deletes all the downloads for the manga.
     */
    private fun deleteDownloads() {
        val state = successState ?: return
        // FOX --> merged entries delete the downloads of each entry in the merge
        if (state.manga.source == MERGED_SOURCE_ID) {
            screenModelScope.launchIO {
                getMergedMangaById.await(state.manga.id).forEach { child ->
                    downloadManager.deleteManga(child, Injekt.get<MangaSourceManager>().getOrStub(child.source))
                }
            }
        } else {
            downloadManager.deleteManga(state.manga, state.source)
        }
        // FOX <--
    }

    // FOX --> merged entries, ported from Komikku
    suspend fun smartSearchMerge(manga: Manga, originalMangaId: Long): Manga {
        return smartSearchMerge.smartSearchMerge(manga, originalMangaId)
    }

    fun showMergeDialog() {
        val state = successState ?: return
        if (state.manga.source == MERGED_SOURCE_ID) {
            updateSuccessState { it.copy(dialog = Dialog.MergedSettings()) }
            screenModelScope.launchIO {
                reloadMergedSettings(state.manga.id)
            }
        } else {
            screenModelScope.launchIO {
                val sourceManager = Injekt.get<MangaSourceManager>()
                val candidates = getDuplicateLibraryManga.await(state.manga)
                    .filterNot { it.id == state.manga.id || it.source == MERGED_SOURCE_ID }
                    .map { MergeCandidate(it, sourceManager.getOrStub(it.source).toString()) }
                updateSuccessState { it.copy(dialog = Dialog.MergeManga(state.manga, candidates)) }
            }
        }
    }

    fun mergeWith(manga: Manga, duplicate: Manga, onMerged: (Manga) -> Unit) {
        screenModelScope.launchIO {
            val merged = smartSearchMerge.smartSearchMerge(duplicate, manga.id)
            updateSuccessState { it.copy(dialog = null) }
            withUIContext { onMerged(merged) }
        }
    }

    fun setMergedInfoEntry(entryId: Long) {
        val state = successState ?: return
        val dialog = state.dialog as? Dialog.MergedSettings ?: return
        screenModelScope.launchIO {
            updateMergedSettings.awaitAll(
                dialog.entries.map { entry ->
                    MergeMangaSettingsUpdate(
                        id = entry.id,
                        isInfoManga = entry.id == entryId,
                        getChapterUpdates = null,
                        chapterPriority = null,
                        downloadChapters = null,
                        chapterSortMode = null,
                    )
                },
            )
            reloadMergedSettings(state.manga.id)
        }
    }

    fun setMergedGetUpdates(entryId: Long, enabled: Boolean) {
        val state = successState ?: return
        screenModelScope.launchIO {
            updateMergedSettings.await(
                MergeMangaSettingsUpdate(
                    id = entryId,
                    isInfoManga = null,
                    getChapterUpdates = enabled,
                    chapterPriority = null,
                    downloadChapters = null,
                    chapterSortMode = null,
                ),
            )
            reloadMergedSettings(state.manga.id)
        }
    }

    fun setMergedDownloadNew(entryId: Long, enabled: Boolean) {
        val state = successState ?: return
        screenModelScope.launchIO {
            updateMergedSettings.await(
                MergeMangaSettingsUpdate(
                    id = entryId,
                    isInfoManga = null,
                    getChapterUpdates = null,
                    chapterPriority = null,
                    downloadChapters = enabled,
                    chapterSortMode = null,
                ),
            )
            reloadMergedSettings(state.manga.id)
        }
    }

    fun setMergedSortMode(sortMode: Int) {
        val state = successState ?: return
        screenModelScope.launchIO {
            val marker = getMergedReferencesById.await(state.manga.id)
                .firstOrNull { it.mangaSourceId == MERGED_SOURCE_ID } ?: return@launchIO
            updateMergedSettings.await(
                MergeMangaSettingsUpdate(
                    id = marker.id,
                    isInfoManga = null,
                    getChapterUpdates = null,
                    chapterPriority = null,
                    downloadChapters = null,
                    chapterSortMode = sortMode,
                ),
            )
            reloadMergedSettings(state.manga.id)
        }
    }

    fun moveMergedEntryPriority(entryId: Long, up: Boolean) {
        val state = successState ?: return
        val dialog = state.dialog as? Dialog.MergedSettings ?: return
        val index = dialog.entries.indexOfFirst { it.id == entryId }
        val target = if (up) index - 1 else index + 1
        if (index == -1 || target !in dialog.entries.indices) return
        val reordered = dialog.entries.toMutableList().apply { add(target, removeAt(index)) }
        screenModelScope.launchIO {
            updateMergedSettings.awaitAll(
                reordered.mapIndexed { priority, entry ->
                    MergeMangaSettingsUpdate(
                        id = entry.id,
                        isInfoManga = null,
                        getChapterUpdates = null,
                        chapterPriority = priority,
                        downloadChapters = null,
                        chapterSortMode = null,
                    )
                },
            )
            reloadMergedSettings(state.manga.id)
        }
    }

    fun removeMergedEntry(entryId: Long) {
        val state = successState ?: return
        val dialog = state.dialog as? Dialog.MergedSettings ?: return
        val wasInfo = dialog.entries.firstOrNull { it.id == entryId }?.isInfo == true
        screenModelScope.launchIO {
            deleteMergeById.await(entryId)
            if (wasInfo) {
                val next = getMergedReferencesById.await(state.manga.id)
                    .filterNot { it.mangaSourceId == MERGED_SOURCE_ID }
                    .minByOrNull { it.chapterPriority }
                if (next != null) {
                    updateMergedSettings.await(
                        MergeMangaSettingsUpdate(
                            id = next.id,
                            isInfoManga = true,
                            getChapterUpdates = null,
                            chapterPriority = null,
                            downloadChapters = null,
                            chapterSortMode = null,
                        ),
                    )
                }
            }
            reloadMergedSettings(state.manga.id)
        }
    }

    private suspend fun loadMergedSettings(mangaId: Long): Dialog.MergedSettings {
        val references = getMergedReferencesById.await(mangaId)
        val mangas = getMergedMangaById.await(mangaId).associateBy { it.id }
        val sourceManager = Injekt.get<MangaSourceManager>()
        val sortMode = references.firstOrNull { it.mangaSourceId == MERGED_SOURCE_ID }?.chapterSortMode
            ?: MergedMangaReference.CHAPTER_SORT_NONE
        val entries = references
            .filterNot { it.mangaSourceId == MERGED_SOURCE_ID }
            .sortedWith(compareBy({ it.chapterPriority }, { it.id }))
            .map { reference ->
                MergedSettingsEntry(
                    id = reference.id,
                    title = reference.mangaId?.let { mangas[it]?.title }
                        ?: context.stringResource(FXMR.strings.merge_unknown_entry, reference.mangaId ?: 0L),
                    sourceName = sourceManager.getOrStub(reference.mangaSourceId).toString(),
                    isInfo = reference.isInfoManga,
                    getUpdates = reference.getChapterUpdates,
                    downloadNew = reference.downloadChapters,
                )
            }
        return Dialog.MergedSettings(entries = entries, sortMode = sortMode)
    }

    private suspend fun reloadMergedSettings(mangaId: Long) {
        val dialog = loadMergedSettings(mangaId)
        updateSuccessState {
            if (it.dialog is Dialog.MergedSettings) it.copy(dialog = dialog) else it
        }
    }
    // FOX <--

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    suspend fun getCategories(): List<Category> {
        return getCategories.await().filterNot { it.isSystemCategory }
    }

    /**
     * Gets the category id's the manga is in, if the manga is not in a category, returns the default id.
     *
     * @param manga the manga to get categories from.
     * @return Array of category ids the manga is in, if none returns default id
     */
    private suspend fun getMangaCategoryIds(manga: Manga): List<Long> {
        return getCategories.await(manga.id)
            .map { it.id }
    }

    fun moveMangaToCategoriesAndAddToLibrary(manga: Manga, categories: List<Long>) {
        // FOX --> set the categories and add to the library in one job, in that order
        screenModelScope.launchIO {
            val saved = setMangaCategories.await(mangaId, categories)
            if (!saved) {
                withUIContext { context.toast(MR.strings.internal_error) }
            }
            if (!manga.favorite) {
                updateManga.awaitUpdateFavorite(manga.id, true)
            }
        }
        // FOX <--
    }

    /**
     * Move the given manga to categories.
     *
     * @param categories the selected categories.
     */
    private fun moveMangaToCategories(categories: List<Category>) {
        val categoryIds = categories.map { it.id }
        moveMangaToCategory(categoryIds)
    }

    private fun moveMangaToCategory(categoryIds: List<Long>) {
        screenModelScope.launchIO {
            // FOX --> show a message when the database does not save the new categories
            val saved = setMangaCategories.await(mangaId, categoryIds)
            if (!saved) {
                withUIContext { context.toast(MR.strings.internal_error) }
            }
            // FOX <--
        }
    }

    /**
     * Move the given manga to the category.
     *
     * @param category the selected category, or null for default category.
     */
    private fun moveMangaToCategory(category: Category?) {
        moveMangaToCategories(listOfNotNull(category))
    }

    // Manga info - end

    // Chapters list - start

    private fun observeDownloads() {
        screenModelScope.launchIO {
            downloadManager.statusFlow()
                .filter { isDownloadOfScreenEntry(it.manga.id) }
                .catch { error -> logcat(LogPriority.ERROR, error) }
                .flowWithLifecycle(lifecycle)
                .collect {
                    withUIContext {
                        updateDownloadState(it)
                    }
                }
        }

        screenModelScope.launchIO {
            downloadManager.progressFlow()
                .filter { isDownloadOfScreenEntry(it.manga.id) }
                .catch { error -> logcat(LogPriority.ERROR, error) }
                .flowWithLifecycle(lifecycle)
                .collect {
                    withUIContext {
                        updateDownloadState(it)
                    }
                }
        }
    }

    private fun updateDownloadState(download: MangaDownload) {
        updateSuccessState { successState ->
            val modifiedIndex = successState.chapters.indexOfFirst { it.id == download.chapter.id }
            if (modifiedIndex < 0) return@updateSuccessState successState

            val newChapters = successState.chapters.toMutableList().apply {
                val item = removeAt(modifiedIndex)
                    .copy(downloadState = download.status, downloadProgress = download.progress)
                add(modifiedIndex, item)
            }
            successState.copy(chapters = newChapters)
        }
    }

    private fun isDownloadOfScreenEntry(mangaId: Long): Boolean {
        val manga = successState?.manga ?: return false
        // FOX --> merged entries: downloads of the child entries belong to this screen
        return mangaId == manga.id || manga.source == MERGED_SOURCE_ID
        // FOX <--
    }

    private suspend fun List<Chapter>.toChapterListItems(manga: Manga): List<ChapterList.Item> {
        // FOX --> merged entries: files are stored under the folder of each chapter's own entry
        val children = if (manga.source == MERGED_SOURCE_ID) {
            getMergedMangaById.await(manga.id).associateBy { it.id }
        } else {
            emptyMap()
        }
        return map { chapter ->
            val owner = mangaDownloadOwner(manga, children, chapter.mangaId)
            val isLocal = owner.isLocal()
            val activeDownload = if (isLocal) {
                null
            } else {
                downloadManager.getQueuedDownloadOrNull(chapter.id)
            }
            val downloaded = if (isLocal) {
                true
            } else {
                downloadManager.isChapterDownloaded(
                    chapter.name,
                    chapter.scanlator,
                    owner.title,
                    owner.source,
                )
            }
            // FOX <--
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                downloaded -> MangaDownload.State.DOWNLOADED
                else -> MangaDownload.State.NOT_DOWNLOADED
            }

            ChapterList.Item(
                chapter = chapter,
                downloadState = downloadState,
                downloadProgress = activeDownload?.progress ?: 0,
                selected = chapter.id in selectedChapterIds,
            )
        }
    }

    /**
     * Requests an updated list of chapters from the source.
     */
    private suspend fun fetchChaptersFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return
        try {
            // FOX --> merged entries fetch the chapters of every entry in the merge
            if (state.source is MergedMangaSource) {
                val newChapters = withIOContext {
                    state.source.fetchChaptersAndSync(state.manga, fetchWindow = Pair(0, 0)).newChapters
                }
                if (manualFetch) {
                    downloadNewChapters(newChapters)
                }
                return
            }
            // FOX <--
            withIOContext {
                // FOX --> one combined call, so extensions built for extensions-lib 1.6 work
                val knownChapters = getChaptersByMangaId.await(state.manga.id)
                    .map { it.toSChapter() }
                val chapters = MangaUpdateMutex.withLock(state.manga.id) {
                    state.source.getMangaUpdate(
                        manga = state.manga.toSManga(),
                        chapters = knownChapters,
                        fetchDetails = false,
                        fetchChapters = true,
                    )
                }.chapters
                // FOX <--

                val newChapters = syncChaptersWithSource.await(
                    chapters,
                    state.manga,
                    state.source,
                    manualFetch,
                )

                if (manualFetch) {
                    downloadNewChapters(newChapters)
                }
            }
        } catch (e: Throwable) {
            val message = if (e is NoChaptersException) {
                context.stringResource(MR.strings.no_chapters_error)
            } else {
                logcat(LogPriority.ERROR, e)
                with(context) { e.formattedMessage }
            }

            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = message)
            }
            val newManga = mangaRepository.getMangaById(mangaId)
            updateSuccessState { it.copy(manga = newManga, isRefreshingData = false) }
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.ChapterSwipeAction.Disabled]
     */
    fun chapterSwipe(chapterItem: ChapterList.Item, swipeAction: LibraryPreferences.ChapterSwipeAction) {
        screenModelScope.launch {
            executeChapterSwipeAction(chapterItem, swipeAction)
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.ChapterSwipeAction.Disabled]
     */
    private fun executeChapterSwipeAction(
        chapterItem: ChapterList.Item,
        swipeAction: LibraryPreferences.ChapterSwipeAction,
    ) {
        val chapter = chapterItem.chapter
        when (swipeAction) {
            LibraryPreferences.ChapterSwipeAction.ToggleRead -> {
                markChaptersRead(listOf(chapter), !chapter.read)
            }

            LibraryPreferences.ChapterSwipeAction.ToggleBookmark -> {
                bookmarkChapters(listOf(chapter), !chapter.bookmark)
            }

            LibraryPreferences.ChapterSwipeAction.Download -> {
                val downloadAction: ChapterDownloadAction = when (chapterItem.downloadState) {
                    MangaDownload.State.ERROR,
                    MangaDownload.State.NOT_DOWNLOADED,
                    -> ChapterDownloadAction.START_NOW

                    MangaDownload.State.QUEUE,
                    MangaDownload.State.DOWNLOADING,
                    -> ChapterDownloadAction.CANCEL

                    MangaDownload.State.DOWNLOADED -> ChapterDownloadAction.DELETE
                }
                runChapterDownloadActions(
                    items = listOf(chapterItem),
                    action = downloadAction,
                )
            }

            LibraryPreferences.ChapterSwipeAction.Disabled -> throw IllegalStateException()
        }
    }

    /**
     * Returns the next unread chapter or null if everything is read.
     */
    fun getNextUnreadChapter(): Chapter? {
        val successState = successState ?: return null
        return successState.chapters.getNextUnread(successState.manga)
    }

    private fun getUnreadChapters(): List<Chapter> {
        val chapterItems = if (skipFiltered) filteredChapters.orEmpty() else allChapters.orEmpty()
        return chapterItems
            .filter { (chapter, dlStatus) -> !chapter.read && dlStatus == MangaDownload.State.NOT_DOWNLOADED }
            .map { it.chapter }
    }

    private fun getUnreadChaptersSorted(): List<Chapter> {
        val manga = successState?.manga ?: return emptyList()
        val chaptersSorted = getUnreadChapters().sortedWith(getChapterSort(manga))
        return if (manga.sortDescending()) chaptersSorted.reversed() else chaptersSorted
    }

    private fun startDownload(
        chapters: List<Chapter>,
        startNow: Boolean,
    ) {
        val successState = successState ?: return

        screenModelScope.launchNonCancellable {
            if (startNow) {
                val chapterId = chapters.singleOrNull()?.id ?: return@launchNonCancellable
                downloadManager.startDownloadNow(chapterId)
            } else {
                downloadChapters(chapters)
            }

            if (!isFavorited && !successState.hasPromptedToAddBefore) {
                updateSuccessState { state ->
                    state.copy(hasPromptedToAddBefore = true)
                }
                val result = snackbarHostState.showSnackbar(
                    message = context.stringResource(AYMR.strings.snack_add_to_manga_library),
                    actionLabel = context.stringResource(MR.strings.action_add),
                    withDismissAction = true,
                )
                if (result == SnackbarResult.ActionPerformed && !isFavorited) {
                    toggleFavorite()
                }
            }
        }
    }

    fun runChapterDownloadActions(
        items: List<ChapterList.Item>,
        action: ChapterDownloadAction,
    ) {
        when (action) {
            ChapterDownloadAction.START -> {
                startDownload(items.map { it.chapter }, false)
                if (items.any { it.downloadState == MangaDownload.State.ERROR }) {
                    downloadManager.startDownloads()
                }
            }

            ChapterDownloadAction.START_NOW -> {
                val chapter = items.singleOrNull()?.chapter ?: return
                startDownload(listOf(chapter), true)
            }

            ChapterDownloadAction.CANCEL -> {
                val chapterId = items.singleOrNull()?.id ?: return
                cancelDownload(chapterId)
            }

            ChapterDownloadAction.DELETE -> {
                deleteChapters(items.map { it.chapter })
            }
        }
    }

    fun runDownloadAction(action: DownloadAction) {
        val chaptersToDownload = when (action) {
            DownloadAction.NEXT_1_ITEM -> getUnreadChaptersSorted().take(1)
            DownloadAction.NEXT_5_ITEMS -> getUnreadChaptersSorted().take(5)
            DownloadAction.NEXT_10_ITEMS -> getUnreadChaptersSorted().take(10)
            DownloadAction.NEXT_25_ITEMS -> getUnreadChaptersSorted().take(25)
            DownloadAction.UNVIEWED_ITEMS -> getUnreadChapters()
        }
        if (chaptersToDownload.isNotEmpty()) {
            startDownload(chaptersToDownload, false)
        }
    }

    private fun cancelDownload(chapterId: Long) {
        val activeDownload = downloadManager.getQueuedDownloadOrNull(chapterId) ?: return
        downloadManager.cancelQueuedDownloads(listOf(activeDownload))
        updateDownloadState(activeDownload.apply { status = MangaDownload.State.NOT_DOWNLOADED })
    }

    fun markPreviousChapterRead(pointer: Chapter) {
        val manga = successState?.manga ?: return
        val chapters = filteredChapters.orEmpty().map { it.chapter }
        val prevChapters = if (manga.sortDescending()) chapters.asReversed() else chapters
        val pointerPos = prevChapters.indexOf(pointer)
        if (pointerPos != -1) markChaptersRead(prevChapters.take(pointerPos), true)
    }

    /**
     * Mark the selected chapter list as read/unread.
     * @param chapters the list of selected chapters.
     * @param read whether to mark chapters as read or unread.
     */
    fun markChaptersRead(chapters: List<Chapter>, read: Boolean) {
        toggleAllSelection(false)
        if (chapters.isEmpty()) return
        screenModelScope.launchIO {
            setReadStatus.await(
                read = read,
                chapters = chapters.toTypedArray(),
            )

            if (!read || successState?.hasLoggedInTrackers == false || autoTrackState == AutoTrackState.NEVER) {
                return@launchIO
            }

            refreshTrackers()

            val tracks = getTracks.await(mangaId)
            val maxChapterNumber = chapters.maxOf { it.chapterNumber }
            val shouldPromptTrackingUpdate = tracks.any { track -> maxChapterNumber > track.lastChapterRead }

            if (!shouldPromptTrackingUpdate) return@launchIO

            if (autoTrackState == AutoTrackState.ALWAYS) {
                trackChapter.await(context, mangaId, maxChapterNumber)
                withUIContext {
                    context.toast(
                        context.stringResource(AYMR.strings.trackers_updated_summary_manga, maxChapterNumber.toInt()),
                    )
                }
                return@launchIO
            }

            val result = snackbarHostState.showSnackbar(
                message = context.stringResource(MR.strings.confirm_tracker_update, maxChapterNumber.toInt()),
                actionLabel = context.stringResource(MR.strings.action_ok),
                duration = SnackbarDuration.Short,
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) {
                trackChapter.await(context, mangaId, maxChapterNumber)
            }
        }
    }

    private suspend fun refreshTrackers(
        refreshTracks: RefreshMangaTracks = Injekt.get(),
        // FOX --> two-way tracker sync, ported from Komikku
        enhancedTrackersOnly: Boolean = true,
        // FOX <--
    ) {
        refreshTracks.await(mangaId, enhancedTrackersOnly)
            .filter { it.first != null }
            .forEach { (track, e) ->
                logcat(LogPriority.ERROR, e) {
                    "Failed to refresh track data mangaId=$mangaId for service ${track!!.id}"
                }
                withUIContext {
                    context.toast(
                        context.stringResource(
                            MR.strings.track_error,
                            track!!.name,
                            e.message ?: "",
                        ),
                    )
                }
            }
    }

    /**
     * Downloads the given list of chapters with the manager.
     * @param chapters the list of chapters to download.
     */
    private fun downloadChapters(chapters: List<Chapter>) {
        val manga = successState?.manga ?: return
        // FOX --> merged entries download each chapter into the folder of its own entry
        if (manga.source == MERGED_SOURCE_ID) {
            screenModelScope.launchIO {
                val children = getMergedMangaById.await(manga.id).associateBy { it.id }
                chapters.groupBy { it.mangaId }.forEach { (mangaId, childChapters) ->
                    val child = children[mangaId] ?: return@forEach
                    downloadManager.downloadChapters(child, childChapters)
                }
            }
        } else {
            downloadManager.downloadChapters(manga, chapters)
        }
        // FOX <--
        toggleAllSelection(false)
    }

    /**
     * Bookmarks the given list of chapters.
     * @param chapters the list of chapters to bookmark.
     */
    fun bookmarkChapters(chapters: List<Chapter>, bookmarked: Boolean) {
        screenModelScope.launchIO {
            chapters
                .filterNot { it.bookmark == bookmarked }
                .map { ChapterUpdate(id = it.id, bookmark = bookmarked) }
                .let { updateChapter.awaitAll(it) }
        }
        toggleAllSelection(false)
    }

    /**
     * Deletes the given list of chapter.
     *
     * @param chapters the list of chapters to delete.
     */
    fun deleteChapters(chapters: List<Chapter>) {
        screenModelScope.launchNonCancellable {
            try {
                successState?.let { state ->
                    // FOX --> merged entries delete from the folder of each chapter's own entry
                    if (state.manga.source == MERGED_SOURCE_ID) {
                        val children = getMergedMangaById.await(state.manga.id).associateBy { it.id }
                        chapters.groupBy { it.mangaId }.forEach { (mangaId, childChapters) ->
                            val child = children[mangaId] ?: return@forEach
                            downloadManager.deleteChapters(
                                childChapters,
                                child,
                                Injekt.get<MangaSourceManager>().getOrStub(child.source),
                            )
                        }
                    } else {
                        downloadManager.deleteChapters(
                            chapters,
                            state.manga,
                            state.source,
                        )
                    }
                    // FOX <--
                }
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    private fun downloadNewChapters(chapters: List<Chapter>) {
        screenModelScope.launchNonCancellable {
            val manga = successState?.manga ?: return@launchNonCancellable
            val chaptersToDownload = filterChaptersForDownload.await(manga, chapters)

            if (chaptersToDownload.isNotEmpty()) {
                downloadChapters(chaptersToDownload)
            }
        }
    }

    /**
     * Sets the read filter and requests an UI update.
     * @param state whether to display only unread chapters or all chapters.
     */
    fun setUnreadFilter(state: TriState) {
        val manga = successState?.manga ?: return

        val flag = when (state) {
            TriState.DISABLED -> Manga.SHOW_ALL
            TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_UNREAD
            TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_READ
        }
        screenModelScope.launchNonCancellable {
            setMangaChapterFlags.awaitSetUnreadFilter(manga, flag)
        }
    }

    /**
     * Sets the download filter and requests an UI update.
     * @param state whether to display only downloaded chapters or all chapters.
     */
    fun setDownloadedFilter(state: TriState) {
        val manga = successState?.manga ?: return

        val flag = when (state) {
            TriState.DISABLED -> Manga.SHOW_ALL
            TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_NOT_DOWNLOADED
        }

        screenModelScope.launchNonCancellable {
            setMangaChapterFlags.awaitSetDownloadedFilter(manga, flag)
        }
    }

    /**
     * Sets the bookmark filter and requests an UI update.
     * @param state whether to display only bookmarked chapters or all chapters.
     */
    fun setBookmarkedFilter(state: TriState) {
        val manga = successState?.manga ?: return

        val flag = when (state) {
            TriState.DISABLED -> Manga.SHOW_ALL
            TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_NOT_BOOKMARKED
        }

        screenModelScope.launchNonCancellable {
            setMangaChapterFlags.awaitSetBookmarkFilter(manga, flag)
        }
    }

    /**
     * Sets the active display mode.
     * @param mode the mode to set.
     */
    fun setDisplayMode(mode: Long) {
        val manga = successState?.manga ?: return

        screenModelScope.launchNonCancellable {
            setMangaChapterFlags.awaitSetDisplayMode(manga, mode)
        }
    }

    /**
     * Sets the sorting method and requests an UI update.
     * @param sort the sorting mode.
     */
    fun setSorting(sort: Long) {
        val manga = successState?.manga ?: return

        screenModelScope.launchNonCancellable {
            setMangaChapterFlags.awaitSetSortingModeOrFlipOrder(manga, sort)
        }
    }

    fun setCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val manga = successState?.manga ?: return
        screenModelScope.launchNonCancellable {
            libraryPreferences.setChapterSettingsDefault(manga)
            if (applyToExisting) {
                setMangaDefaultChapterFlags.awaitAll()
            }
            snackbarHostState.showSnackbar(
                message = context.stringResource(MR.strings.chapter_settings_updated),
            )
        }
    }

    fun resetToDefaultSettings() {
        val manga = successState?.manga ?: return
        screenModelScope.launchNonCancellable {
            setMangaDefaultChapterFlags.await(manga)
        }
    }

    fun toggleSelection(
        item: ChapterList.Item,
        selected: Boolean,
        userSelected: Boolean = false,
        fromLongPress: Boolean = false,
    ) {
        updateSuccessState { successState ->
            val newChapters = successState.processedChapters.toMutableList().apply {
                val selectedIndex = successState.processedChapters.indexOfFirst { it.id == item.chapter.id }
                if (selectedIndex < 0) return@apply

                val selectedItem = get(selectedIndex)
                if ((selectedItem.selected && selected) || (!selectedItem.selected && !selected)) return@apply

                val firstSelection = none { it.selected }
                set(selectedIndex, selectedItem.copy(selected = selected))
                selectedChapterIds.addOrRemove(item.id, selected)

                if (selected && userSelected && fromLongPress) {
                    if (firstSelection) {
                        selectedPositions[0] = selectedIndex
                        selectedPositions[1] = selectedIndex
                    } else {
                        // Try to select the items in-between when possible
                        val range: IntRange
                        if (selectedIndex < selectedPositions[0]) {
                            range = selectedIndex + 1..<selectedPositions[0]
                            selectedPositions[0] = selectedIndex
                        } else if (selectedIndex > selectedPositions[1]) {
                            range = (selectedPositions[1] + 1)..<selectedIndex
                            selectedPositions[1] = selectedIndex
                        } else {
                            // Just select itself
                            range = IntRange.EMPTY
                        }

                        range.forEach {
                            val inbetweenItem = get(it)
                            if (!inbetweenItem.selected) {
                                selectedChapterIds.add(inbetweenItem.id)
                                set(it, inbetweenItem.copy(selected = true))
                            }
                        }
                    }
                } else if (userSelected && !fromLongPress) {
                    if (!selected) {
                        if (selectedIndex == selectedPositions[0]) {
                            selectedPositions[0] = indexOfFirst { it.selected }
                        } else if (selectedIndex == selectedPositions[1]) {
                            selectedPositions[1] = indexOfLast { it.selected }
                        }
                    } else {
                        if (selectedIndex < selectedPositions[0]) {
                            selectedPositions[0] = selectedIndex
                        } else if (selectedIndex > selectedPositions[1]) {
                            selectedPositions[1] = selectedIndex
                        }
                    }
                }
            }
            successState.copy(chapters = newChapters)
        }
    }

    fun toggleAllSelection(selected: Boolean) {
        updateSuccessState { successState ->
            val newChapters = successState.chapters.map {
                selectedChapterIds.addOrRemove(it.id, selected)
                it.copy(selected = selected)
            }
            selectedPositions[0] = -1
            selectedPositions[1] = -1
            successState.copy(chapters = newChapters)
        }
    }

    fun invertSelection() {
        updateSuccessState { successState ->
            val newChapters = successState.chapters.map {
                selectedChapterIds.addOrRemove(it.id, !it.selected)
                it.copy(selected = !it.selected)
            }
            selectedPositions[0] = -1
            selectedPositions[1] = -1
            successState.copy(chapters = newChapters)
        }
    }

    // Chapters list - end

    // Track sheet - start

    private fun observeTrackers() {
        val manga = successState?.manga ?: return

        screenModelScope.launchIO {
            combine(
                getTracks.subscribe(manga.id).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInTrackersFlow(),
            ) { mangaTracks, loggedInTrackers ->
                // Show only if the service supports this manga's source
                val supportedTrackers = loggedInTrackers.filter {
                    (it as? EnhancedMangaTracker)?.accept(source!!) ?: true
                }
                val supportedTrackerIds = supportedTrackers.map { it.id }.toHashSet()
                val supportedTrackerTracks = mangaTracks.filter { it.trackerId in supportedTrackerIds }
                supportedTrackerTracks.size to supportedTrackers.isNotEmpty()
            }
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { (trackingCount, hasLoggedInTrackers) ->
                    updateSuccessState {
                        it.copy(
                            trackingCount = trackingCount,
                            hasLoggedInTrackers = hasLoggedInTrackers,
                        )
                    }
                }
        }
    }

    // Track sheet - end

    sealed interface Dialog {
        data class ChangeCategory(
            val manga: Manga,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteChapters(val chapters: List<Chapter>) : Dialog
        data class DuplicateManga(val manga: Manga, val duplicate: Manga) : Dialog

        // FOX --> custom manga info edit dialog
        data class EditManga(val manga: Manga) : Dialog
        // FOX <--

        // FOX --> merged entries
        data class MergeManga(val manga: Manga, val candidates: List<MergeCandidate>) : Dialog
        data class MergedSettings(
            val entries: List<MergedSettingsEntry> = emptyList(),
            val sortMode: Int = MergedMangaReference.CHAPTER_SORT_NONE,
        ) : Dialog
        // FOX <--

        data class Migrate(val newManga: Manga, val oldManga: Manga) : Dialog
        data class SetMangaFetchInterval(val manga: Manga) : Dialog
        data object SettingsSheet : Dialog
        data object TrackSheet : Dialog
        data object FullCover : Dialog
    }

    fun dismissDialog() {
        updateSuccessState { it.copy(dialog = null) }
    }

    fun showDeleteChapterDialog(chapters: List<Chapter>) {
        updateSuccessState { it.copy(dialog = Dialog.DeleteChapters(chapters)) }
    }

    fun showSettingsDialog() {
        updateSuccessState { it.copy(dialog = Dialog.SettingsSheet) }
    }

    fun showTrackDialog() {
        updateSuccessState { it.copy(dialog = Dialog.TrackSheet) }
    }

    // FOX --> custom manga info edit dialog, ported from Komikku
    fun showEditMangaDialog() {
        val manga = successState?.manga ?: return
        updateSuccessState { it.copy(dialog = Dialog.EditManga(manga)) }
    }

    fun saveCustomMangaInfo(info: CustomMangaInfo) {
        val oldManga = successState?.manga
        val source = successState?.source
        screenModelScope.launchIO {
            if (info.isEmpty) {
                resetCustomMangaInfo.reset(info.id)
            } else {
                setCustomMangaInfo.set(info)
            }
            refreshCustomMangaState(info.id, oldManga, source)
        }
    }

    fun resetCustomMangaInfo() {
        val manga = successState?.manga ?: return
        val source = successState?.source
        screenModelScope.launchIO {
            resetCustomMangaInfo.reset(manga.id)
            refreshCustomMangaState(manga.id, manga, source)
        }
    }

    // The manga query does not watch custom_manga_info, so it does not re-emit after a save or reset.
    // Read the manga again to show the edited values without leaving the screen.
    private suspend fun refreshCustomMangaState(mangaId: Long, oldManga: Manga?, source: MangaSource?) {
        val updatedManga = mangaRepository.getMangaById(mangaId)
        // FOX --> keep the download folder in line with an edited title
        if (oldManga != null && source != null && oldManga.title != updatedManga.title) {
            downloadManager.renameManga(source, oldManga.title, updatedManga.title)
        }
        // FOX <--
        updateSuccessState { it.copy(manga = updatedManga, dialog = null) }
    }
    // FOX <--

    // FOX --> cover based theme, ported from Komikku/Anikku
    fun setPaletteColor(model: Any) {
        if (model is ImageRequest && model.defined.sizeResolver != null) return
        val imageRequestBuilder = if (model is ImageRequest) {
            model.newBuilder()
        } else {
            ImageRequest.Builder(context).data(model)
        }

        val generatePalette: (coil3.Image) -> Unit = { image ->
            val coilBitmap = (image as? coil3.BitmapImage)?.bitmap
            val bitmap = coilBitmap?.let {
                if (it.config == android.graphics.Bitmap.Config.HARDWARE) {
                    it.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                } else {
                    it
                }
            }
            if (bitmap != null) {
                Palette.from(bitmap).generate(
                    Palette.PaletteAsyncListener { palette ->
                        screenModelScope.launchIO {
                            if (palette == null) return@launchIO
                            val mangaCover = when (model) {
                                is Manga -> model.asMangaCover()
                                is MangaCover -> model
                                else -> return@launchIO
                            }
                            val vibrantColor = palette.getBestColor() ?: return@launchIO
                            mangaCover.vibrantCoverColor = vibrantColor
                            updateSuccessState { it.copy(seedColor = Color(vibrantColor)) }
                        }
                    },
                )
            }
        }

        coil3.SingletonImageLoader.get(context).enqueue(
            imageRequestBuilder
                .target(onSuccess = generatePalette)
                .build(),
        )
    }
    // FOX <--

    // FOX --> related manga suggestions, ported from Komikku/Anikku
    @Composable
    fun getManga(initialManga: Manga): androidx.compose.runtime.State<Manga> {
        return produceState(initialValue = initialManga) {
            getMangaInteractor.subscribe(initialManga.url, initialManga.source)
                .filterNotNull()
                .collectLatest { manga ->
                    value = manga
                }
        }
    }

    private fun setRelatedMangasFetchedStatus(state: Boolean) {
        updateSuccessState { it.copy(isRelatedMangasFetched = state) }
    }

    /**
     * Requests a list of related mangas from the source.
     */
    internal suspend fun fetchRelatedMangasFromSource(onDemand: Boolean = false) {
        val expandRelatedMangas = uiPreferences.expandRelatedMangas.get()
        if (!onDemand && !expandRelatedMangas) return

        updateSuccessState { it.copy(isRelatedMangasFetched = false, relatedMangaCollection = null) }

        fun exceptionHandler(e: Throwable) {
            logcat(LogPriority.ERROR, e)
            val message = with(context) { e.formattedMessage }

            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = message)
            }
        }
        val state = successState ?: return
        val relatedMangasEnabled = sourcePreferences.relatedMangas().get()
        val source = state.source

        try {
            if (source is CatalogueSource && !source.isLocalOrStub() && relatedMangasEnabled) {
                source.getRelatedMangaList(
                    manga = state.manga.toSManga(),
                    exceptionHandler = { e -> exceptionHandler(e) },
                ) { pair, _ ->
                    val relatedManga = RelatedManga.Success.fromPair(pair) { mangaList ->
                        mangaList
                            .map { it.toDomainManga(source.id) }
                            .distinctBy { it.url }
                            .map { networkToLocalManga.await(it) }
                    }

                    updateSuccessState { successState ->
                        val relatedMangaCollection = successState.relatedMangaCollection.orEmpty() + relatedManga
                        successState.copy(relatedMangaCollection = relatedMangaCollection)
                    }
                }
            }
        } catch (e: Exception) {
            exceptionHandler(e)
        } finally {
            setRelatedMangasFetchedStatus(true)
        }
    }
    // FOX <--

    fun showCoverDialog() {
        updateSuccessState { it.copy(dialog = Dialog.FullCover) }
    }

    fun showMigrateDialog(duplicate: Manga) {
        val manga = successState?.manga ?: return
        updateSuccessState { it.copy(dialog = Dialog.Migrate(newManga = manga, oldManga = duplicate)) }
    }

    fun setExcludedScanlators(excludedScanlators: Set<String>) {
        screenModelScope.launchIO {
            setExcludedScanlators.await(mangaId, excludedScanlators)
        }
    }

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data class Success(
            val manga: Manga,
            val source: MangaSource,
            val isFromSource: Boolean,
            val chapters: List<ChapterList.Item>,
            val availableScanlators: Set<String>,
            val excludedScanlators: Set<String>,
            val trackingCount: Int = 0,
            val hasLoggedInTrackers: Boolean = false,
            val isRefreshingData: Boolean = false,
            val dialog: Dialog? = null,
            val hasPromptedToAddBefore: Boolean = false,
            // FOX --> related manga suggestions, ported from Komikku/Anikku
            val isRelatedMangasFetched: Boolean? = null,
            val relatedMangaCollection: List<RelatedManga>? = null,
            // FOX <--
            // FOX --> cover based theme, ported from Komikku/Anikku
            val seedColor: Color? = null,
            // FOX <--
        ) : State {
            // FOX --> related manga suggestions, ported from Komikku/Anikku
            val relatedMangasSorted: List<RelatedManga>?
                get() = relatedMangaCollection
                    ?.sorted(manga)
                    ?.removeDuplicates(manga)
                    ?.filter { it.isVisible() }
                    ?.isLoading(isRelatedMangasFetched)
                    ?: if (isRelatedMangasFetched == true) emptyList() else null

            // FOX <--
            val processedChapters by lazy {
                chapters.applyFilters(manga).toList()
            }

            val isAnySelected by lazy {
                chapters.fastAny { it.selected }
            }

            val chapterListItems by lazy {
                processedChapters.insertSeparators { before, after ->
                    val (lowerChapter, higherChapter) = if (manga.sortDescending()) {
                        after to before
                    } else {
                        before to after
                    }
                    if (higherChapter == null) return@insertSeparators null

                    if (lowerChapter == null) {
                        floor(higherChapter.chapter.chapterNumber)
                            .toInt()
                            .minus(1)
                            .coerceAtLeast(0)
                    } else {
                        calculateChapterGap(higherChapter.chapter, lowerChapter.chapter)
                    }
                        .takeIf { it > 0 }
                        ?.let { missingCount ->
                            ChapterList.MissingCount(
                                id = "${lowerChapter?.id}-${higherChapter.id}",
                                count = missingCount,
                            )
                        }
                }
            }

            val scanlatorFilterActive: Boolean
                get() = excludedScanlators.intersect(availableScanlators).isNotEmpty()

            val filterActive: Boolean
                get() = scanlatorFilterActive || manga.chaptersFiltered()

            val trackingAvailable: Boolean
                get() = trackingCount > 0

            /**
             * Applies the view filters to the list of chapters obtained from the database.
             * @return an observable of the list of chapters filtered and sorted.
             */
            private fun List<ChapterList.Item>.applyFilters(manga: Manga): Sequence<ChapterList.Item> {
                val isLocalManga = manga.isLocal()
                val unreadFilter = manga.unreadFilter
                val downloadedFilter = manga.downloadedFilter
                val bookmarkedFilter = manga.bookmarkedFilter
                return asSequence()
                    .filter { (chapter) -> applyFilter(unreadFilter) { !chapter.read } }
                    .filter { (chapter) -> applyFilter(bookmarkedFilter) { chapter.bookmark } }
                    .filter { applyFilter(downloadedFilter) { it.isDownloaded || isLocalManga } }
                    .sortedWith { (chapter1), (chapter2) ->
                        getChapterSort(manga).invoke(
                            chapter1,
                            chapter2,
                        )
                    }
            }
        }
    }
}

// FOX --> related manga suggestions, ported from Komikku/Anikku MangaScreenModel.kt
sealed interface RelatedManga {
    data object Loading : RelatedManga

    data class Success(
        val keyword: String,
        val mangaList: List<Manga>,
    ) : RelatedManga {
        val isEmpty: Boolean
            get() = mangaList.isEmpty()

        companion object {
            suspend fun fromPair(
                pair: Pair<String, List<SManga>>,
                toManga: suspend (mangaList: List<SManga>) -> List<Manga>,
            ) = Success(pair.first, toManga(pair.second))
        }
    }

    fun isVisible(): Boolean {
        return this is Loading || (this is Success && !this.isEmpty)
    }

    companion object {
        internal fun List<RelatedManga>.sorted(manga: Manga): List<RelatedManga> {
            val success = filterIsInstance<Success>()
            val loading = filterIsInstance<Loading>()
            val title = manga.title.lowercase()
            return success.filter { it.keyword.isEmpty() } +
                success.filter { it.keyword.lowercase() == title } +
                success.filter { it.keyword.isNotEmpty() && it.keyword.lowercase() != title }
                    .sortedByDescending { it.keyword.length }
                    .sortedBy { it.mangaList.size } +
                loading
        }

        internal fun List<RelatedManga>.removeDuplicates(manga: Manga): List<RelatedManga> {
            val mangaIds = HashSet<Long>().apply { add(manga.id) }

            return map { relatedManga ->
                if (relatedManga is Success) {
                    Success(
                        relatedManga.keyword,
                        relatedManga.mangaList
                            .filter { mangaIds.add(it.id) },
                    )
                } else {
                    relatedManga
                }
            }
        }

        internal fun List<RelatedManga>.isLoading(isRelatedMangaFetched: Boolean?): List<RelatedManga> {
            return if (isRelatedMangaFetched == false) this + listOf(Loading) else this
        }
    }
}
// FOX <--

// FOX --> cover based theme, ported from Komikku/Anikku
fun Palette.getBestColor(): Int? {
    val vibPopulation = vibrantSwatch?.population ?: -1
    val domSat = dominantSwatch?.hsl?.get(1) ?: 0f
    val domLum = dominantSwatch?.hsl?.get(2) ?: -1f
    val mutedPopulation = mutedSwatch?.population ?: -1
    val mutedSat = mutedSwatch?.hsl?.get(1) ?: 0f
    val mutedSatMinAcceptable = if (mutedPopulation > vibPopulation * 3f) 0.1f else 0.25f
    val dominantIsColorful = domSat >= .25f
    val dominantBrightnessJustRight = domLum <= .8f && domLum > .2f
    val vibrantIsConsiderableBigEnough = vibPopulation >= mutedPopulation * 0.75f
    val mutedIsBig = mutedPopulation > vibPopulation * 1.5f
    val mutedIsNotTooBoring = mutedSat > mutedSatMinAcceptable
    return when {
        dominantIsColorful && dominantBrightnessJustRight -> dominantSwatch

        vibrantIsConsiderableBigEnough -> vibrantSwatch

        mutedIsBig && mutedIsNotTooBoring -> mutedSwatch

        else -> listOfNotNull(vibrantSwatch, lightVibrantSwatch, darkVibrantSwatch)
            .maxByOrNull { if (it === vibrantSwatch) vibPopulation * 3 else it.population }
    }?.rgb
}
// FOX <--

// FOX --> merged entries: downloads live under the folder of the chapter's own entry
internal fun mangaDownloadOwner(
    manga: Manga,
    children: Map<Long, Manga>,
    chapterMangaId: Long,
): Manga = if (manga.source == MERGED_SOURCE_ID) children[chapterMangaId] ?: manga else manga

internal fun hasMergedDownloads(
    manga: Manga,
    children: List<Manga>,
    downloadCount: (Manga) -> Int,
): Boolean = if (manga.source == MERGED_SOURCE_ID) {
    children.any { downloadCount(it) > 0 }
} else {
    downloadCount(manga) > 0
}
// FOX <--

@Immutable
sealed class ChapterList {
    @Immutable
    data class MissingCount(
        val id: String,
        val count: Int,
    ) : ChapterList()

    @Immutable
    data class Item(
        val chapter: Chapter,
        val downloadState: MangaDownload.State,
        val downloadProgress: Int,
        val selected: Boolean = false,
    ) : ChapterList() {
        val id = chapter.id
        val isDownloaded = downloadState == MangaDownload.State.DOWNLOADED
    }
}
