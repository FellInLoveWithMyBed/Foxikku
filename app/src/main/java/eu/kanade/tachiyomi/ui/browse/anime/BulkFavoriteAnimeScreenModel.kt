// FOX -->
// Bulk favourite, ported from Komikku's BulkFavoriteScreenModel and adapted to anime.
package eu.kanade.tachiyomi.ui.browse.anime

import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.util.removeBackgrounds
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetDuplicateLibraryAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.toAnimeUpdate
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant

class BulkFavoriteAnimeScreenModel(
    initialState: State = State(),
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getDuplicateLibraryAnime: GetDuplicateLibraryAnime = Injekt.get(),
    private val getAnimeCategories: GetAnimeCategories = Injekt.get(),
    private val setAnimeCategories: SetAnimeCategories = Injekt.get(),
    private val updateAnime: UpdateAnime = Injekt.get(),
    private val coverCache: AnimeCoverCache = Injekt.get(),
    private val backgroundCache: AnimeBackgroundCache = Injekt.get(),
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags = Injekt.get(),
    private val addTracks: AddAnimeTracks = Injekt.get(),
) : StateScreenModel<BulkFavoriteAnimeScreenModel.State>(initialState) {

    fun toggleSelectionMode(newMode: Boolean? = null) {
        mutableState.update { state ->
            val mode = newMode ?: !state.selectionMode
            state.copy(
                selectionMode = mode,
                selection = if (mode) state.selection else persistentListOf(),
            )
        }
    }

    /**
     * Selects every given anime, and keeps the ones that were already selected.
     */
    fun selectAll(animes: List<Anime>) {
        mutableState.update { state ->
            val newSelection = state.selection
                .mutate { list ->
                    animes.fastDistinctBy { it.id }.forEach { anime ->
                        if (list.none { it.id == anime.id }) list.add(anime)
                    }
                }
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * Selects the given anime that are not selected, and unselects the ones that are.
     */
    fun reverseSelection(animes: List<Anime>) {
        mutableState.update { state ->
            val newSelection = animes
                .fastDistinctBy { it.id }
                .filterNot { anime -> state.selection.any { it.id == anime.id } }
                .toPersistentList()
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * @param toSelectedState set to `true` to only select, set to `false` to only unselect
     */
    fun toggleSelection(anime: Anime, toSelectedState: Boolean? = null) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val isSelected = list.fastAny { it.id == anime.id }
                val shouldSelect = toSelectedState ?: !isSelected
                if (shouldSelect && !isSelected) {
                    list.add(anime)
                } else if (!shouldSelect && isSelected) {
                    list.removeAll { it.id == anime.id }
                }
            }
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * Looks for a duplicate in the library before adding. If one exists, it shows the duplicate
     * dialog. If not, it adds the selected anime to the library.
     */
    fun addFavorite() {
        screenModelScope.launch {
            startRunning()
            val duplicate = findDuplicate()
            if (duplicate != null) {
                setDialog(Dialog.AddDuplicateAnime(duplicate.first, duplicate.second))
            } else {
                addFavoriteDuplicate()
            }
        }
    }

    /**
     * Adds only the anime of the open duplicate dialog to the library, removes it from the
     * selection, and then looks at the rest of the selection again. This is the "add anyway"
     * action.
     */
    fun addDuplicateAndContinue() {
        val dialog = state.value.dialog as? Dialog.AddDuplicateAnime ?: return
        dismissDialog()
        mutableState.update { state ->
            state.copy(
                selection = state.selection.mutate { list ->
                    list.removeAll { it.id == dialog.anime.id }
                },
            )
        }
        screenModelScope.launchIO {
            try {
                addAnimeToLibrary(dialog.anime)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
        }
        if (state.value.selection.isNotEmpty()) {
            addFavorite()
        } else {
            stopRunning()
            toggleSelectionMode(false)
        }
    }

    private suspend fun addAnimeToLibrary(anime: Anime) {
        val source = sourceManager.getOrStub(anime.source)
        setAnimeDefaultEpisodeFlags.await(anime)
        addTracks.bindEnhancedTrackers(anime, source)
        updateAnime.awaitUpdateFavorite(anime.id, true)
    }

    /**
     * Adds the selected anime to the library. Shows the category dialog when the user has to
     * choose a category.
     *
     * @param skipAllDuplicates true to skip anime that are already in the library.
     */
    fun addFavoriteDuplicate(skipAllDuplicates: Boolean = false) {
        screenModelScope.launch {
            val animeList = if (skipAllDuplicates) {
                getNotDuplicateLibraryAnime()
            } else {
                state.value.selection
            }
            if (animeList.isEmpty()) {
                stopRunning()
                toggleSelectionMode(false)
                return@launch
            }
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultAnimeCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    stopRunning()
                    setAnimesCategories(animeList, listOf(defaultCategory.id), emptyList())
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    stopRunning()
                    setAnimesCategories(animeList, emptyList(), emptyList())
                }

                else -> {
                    // Preselect the categories that all selected anime already share.
                    val common = getCommonCategories(animeList)
                    val mix = getMixCategories(animeList)
                    val preselected = categories
                        .map {
                            when (it) {
                                in common -> CheckboxState.State.Checked(it)
                                in mix -> CheckboxState.TriState.Exclude(it)
                                else -> CheckboxState.State.None(it)
                            }
                        }
                        .toImmutableList()
                    stopRunning()
                    setDialog(Dialog.ChangeAnimeCategory(animeList, preselected))
                }
            }
        }
    }

    private suspend fun getNotDuplicateLibraryAnime(): List<Anime> {
        return state.value.selection.filterNot { anime ->
            getDuplicateLibraryAnime.await(anime).isNotEmpty()
        }
    }

    private suspend fun findDuplicate(): Pair<Anime, Anime>? {
        val animes = state.value.selection
        animes.fastForEach { anime ->
            val duplicate = getDuplicateLibraryAnime.await(anime).getOrNull(0)
                ?: return@fastForEach
            return anime to duplicate
        }
        return null
    }

    /**
     * Bulk update the categories of anime.
     *
     * @param animeList the anime to move.
     * @param addCategories the categories to add for all anime.
     * @param removeCategories the categories to remove for all anime.
     */
    fun setAnimesCategories(animeList: List<Anime>, addCategories: List<Long>, removeCategories: List<Long>) {
        screenModelScope.launchNonCancellable {
            startRunning()
            animeList.fastForEach { anime ->
                val categoryIds = getAnimeCategories.await(anime.id)
                    .map { it.id }
                    .subtract(removeCategories.toSet())
                    .plus(addCategories)
                    .toList()

                moveAnimeToCategoriesAndAddToLibrary(anime, categoryIds)
            }
            stopRunning()
        }
        toggleSelectionMode(false)
    }

    private fun moveAnimeToCategoriesAndAddToLibrary(anime: Anime, categories: List<Long>) {
        moveAnimeToCategories(anime, categories)
        if (anime.favorite) return

        screenModelScope.launchIO {
            try {
                addAnimeToLibrary(anime)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    private fun moveAnimeToCategories(anime: Anime, categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setAnimeCategories.await(animeId = anime.id, categoryIds = categoryIds)
        }
    }

    private suspend fun getCommonCategories(animes: List<Anime>): Collection<Category> {
        if (animes.isEmpty()) return emptyList()
        return animes
            .map { getAnimeCategories.await(it.id).toSet() }
            .reduce { set1, set2 -> set1.intersect(set2) }
    }

    private suspend fun getMixCategories(animes: List<Anime>): Collection<Category> {
        if (animes.isEmpty()) return emptyList()
        val animeCategories = animes.map { getAnimeCategories.await(it.id).toSet() }
        val common = animeCategories.reduce { set1, set2 -> set1.intersect(set2) }
        return animeCategories.flatten().distinct().subtract(common)
    }

    /**
     * Get the user categories, not including the system category.
     */
    private suspend fun getCategories(): List<Category> {
        return getAnimeCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    /**
     * Adds or removes one anime from the library.
     */
    private fun changeAnimeFavorite(anime: Anime) {
        screenModelScope.launch {
            var new = anime.copy(
                favorite = !anime.favorite,
                dateAdded = when (anime.favorite) {
                    true -> 0
                    false -> Instant.now().toEpochMilli()
                },
            )

            if (!new.favorite) {
                new = new.removeCovers(coverCache)
                new = new.removeBackgrounds(backgroundCache)
            } else {
                setAnimeDefaultEpisodeFlags.await(anime)
                addTracks.bindEnhancedTrackers(anime, sourceManager.getOrStub(anime.source))
            }

            updateAnime.await(new.toAnimeUpdate())
        }
    }

    /**
     * Adds one anime to the library, with a category choice when needed.
     */
    fun addFavorite(anime: Anime) {
        screenModelScope.launch {
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultAnimeCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                defaultCategory != null -> {
                    moveAnimeToCategories(anime, listOf(defaultCategory.id))
                    changeAnimeFavorite(anime)
                }

                defaultCategoryId == 0 || categories.isEmpty() -> {
                    moveAnimeToCategories(anime, emptyList())
                    changeAnimeFavorite(anime)
                }

                else -> {
                    val preselectedIds = getAnimeCategories.await(anime.id).map { it.id }
                    setDialog(
                        Dialog.ChangeAnimeCategory(
                            listOf(anime),
                            categories.mapAsCheckboxState { it.id in preselectedIds }.toImmutableList(),
                        ),
                    )
                }
            }
        }
    }

    fun showMigrateDialog(anime: Anime, duplicate: Anime) {
        setDialog(Dialog.Migrate(newAnime = anime, oldAnime = duplicate))
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update {
            it.copy(dialog = dialog)
        }
    }

    fun dismissDialog() {
        mutableState.update {
            it.copy(dialog = null)
        }
    }

    private fun startRunning() {
        mutableState.update {
            it.copy(isRunning = true)
        }
    }

    private fun stopRunning() {
        mutableState.update {
            it.copy(isRunning = false)
        }
    }

    sealed interface Dialog {
        data class Migrate(val newAnime: Anime, val oldAnime: Anime) : Dialog
        data class AddDuplicateAnime(val anime: Anime, val duplicate: Anime) : Dialog
        data class ChangeAnimeCategory(
            val animes: List<Anime>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
    }

    @Immutable
    data class State(
        val dialog: Dialog? = null,
        val selection: PersistentList<Anime> = persistentListOf(),
        val selectionMode: Boolean = false,
        val isRunning: Boolean = false,
    )
}
// FOX <--
