// FOX -->
// Bulk favourite for manga, ported from Komikku's BulkFavoriteScreenModel. It reuses the anime
// model, without the season picker.
package eu.kanade.tachiyomi.ui.browse.manga

import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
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
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class BulkFavoriteMangaScreenModel(
    initialState: State = State(),
    private val sourceManager: MangaSourceManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga = Injekt.get(),
    private val getMangaCategories: GetMangaCategories = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags = Injekt.get(),
    private val addTracks: AddMangaTracks = Injekt.get(),
) : StateScreenModel<BulkFavoriteMangaScreenModel.State>(initialState) {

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
     * Selects every given manga, and keeps the ones that were already selected.
     */
    fun selectAll(mangas: List<Manga>) {
        mutableState.update { state ->
            val newSelection = state.selection
                .mutate { list ->
                    mangas.fastDistinctBy { it.id }.forEach { manga ->
                        if (list.none { it.id == manga.id }) list.add(manga)
                    }
                }
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * Selects the given manga that are not selected, and unselects the ones that are.
     */
    fun reverseSelection(mangas: List<Manga>) {
        mutableState.update { state ->
            val newSelection = mangas
                .fastDistinctBy { it.id }
                .filterNot { manga -> state.selection.any { it.id == manga.id } }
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
    fun toggleSelection(manga: Manga, toSelectedState: Boolean? = null) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val isSelected = list.fastAny { it.id == manga.id }
                val shouldSelect = toSelectedState ?: !isSelected
                if (shouldSelect && !isSelected) {
                    list.add(manga)
                } else if (!shouldSelect && isSelected) {
                    list.removeAll { it.id == manga.id }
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
     * dialog. If not, it adds the selected manga to the library.
     */
    fun addFavorite() {
        screenModelScope.launch {
            startRunning()
            val duplicate = findDuplicate()
            if (duplicate != null) {
                setDialog(Dialog.AddDuplicateManga(duplicate.first, duplicate.second))
            } else {
                addFavoriteDuplicate()
            }
        }
    }

    /**
     * Adds only the manga of the open duplicate dialog to the library, removes it from the
     * selection, and then looks at the rest of the selection again. This is the "add anyway"
     * action.
     */
    fun addDuplicateAndContinue() {
        val dialog = state.value.dialog as? Dialog.AddDuplicateManga ?: return
        dismissDialog()
        mutableState.update { state ->
            state.copy(
                selection = state.selection.mutate { list ->
                    list.removeAll { it.id == dialog.manga.id }
                },
            )
        }
        screenModelScope.launchIO {
            try {
                addMangaToLibrary(dialog.manga)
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

    private suspend fun addMangaToLibrary(manga: Manga) {
        val source = sourceManager.getOrStub(manga.source)
        setMangaDefaultChapterFlags.await(manga)
        addTracks.bindEnhancedTrackers(manga, source)
        updateManga.awaitUpdateFavorite(manga.id, true)
    }

    /**
     * Adds the selected manga to the library. Shows the category dialog when the user has to
     * choose a category.
     */
    private fun addFavoriteDuplicate() {
        screenModelScope.launch {
            val mangaList = state.value.selection
            if (mangaList.isEmpty()) {
                stopRunning()
                toggleSelectionMode(false)
                return@launch
            }
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultMangaCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    stopRunning()
                    setMangasCategories(mangaList, listOf(defaultCategory.id), emptyList())
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    stopRunning()
                    setMangasCategories(mangaList, emptyList(), emptyList())
                }

                else -> {
                    stopRunning()
                    setDialog(Dialog.ChangeMangaCategory(mangaList, categorySelection(mangaList, categories)))
                }
            }
        }
    }

    private suspend fun findDuplicate(): Pair<Manga, Manga>? {
        for (manga in state.value.selection) {
            val duplicate = getDuplicateLibraryManga.await(manga).getOrNull(0) ?: continue
            return manga to duplicate
        }
        return null
    }

    /**
     * Bulk update the categories of manga.
     *
     * @param mangaList the manga to move.
     * @param addCategories the categories to add for all manga.
     * @param removeCategories the categories to remove for all manga.
     */
    fun setMangasCategories(mangaList: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        screenModelScope.launchNonCancellable {
            startRunning()
            mangaList.fastForEach { manga ->
                val categoryIds = getMangaCategories.await(manga.id)
                    .map { it.id }
                    .subtract(removeCategories.toSet())
                    .plus(addCategories)
                    .toList()

                moveMangaToCategoriesAndAddToLibrary(manga, categoryIds)
            }
            stopRunning()
        }
        toggleSelectionMode(false)
    }

    private fun moveMangaToCategoriesAndAddToLibrary(manga: Manga, categories: List<Long>) {
        moveMangaToCategories(manga, categories)
        if (manga.favorite) return

        screenModelScope.launchIO {
            try {
                addMangaToLibrary(manga)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    private fun moveMangaToCategories(manga: Manga, categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setMangaCategories.await(mangaId = manga.id, categoryIds = categoryIds)
        }
    }

    /**
     * Ticks the categories that every manga already shares, and marks the others as mixed.
     */
    private suspend fun categorySelection(
        mangas: List<Manga>,
        categories: List<Category>,
    ): ImmutableList<CheckboxState<Category>> {
        val perManga = mangas.map { getMangaCategories.await(it.id).toSet() }
        val common = perManga.reduceOrNull { first, second -> first.intersect(second) }.orEmpty()
        val mixed = perManga.flatten().distinct() - common
        return categories
            .map {
                when (it) {
                    in common -> CheckboxState.State.Checked(it)
                    in mixed -> CheckboxState.TriState.Exclude(it)
                    else -> CheckboxState.State.None(it)
                }
            }
            .toImmutableList()
    }

    /**
     * Get the user categories, not including the system category.
     */
    private suspend fun getCategories(): List<Category> {
        return getMangaCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    fun showMigrateDialog(manga: Manga, duplicate: Manga) {
        setDialog(Dialog.Migrate(newManga = manga, oldManga = duplicate))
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
        data class Migrate(val newManga: Manga, val oldManga: Manga) : Dialog
        data class AddDuplicateManga(val manga: Manga, val duplicate: Manga) : Dialog
        data class ChangeMangaCategory(
            val mangas: List<Manga>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
    }

    @Immutable
    data class State(
        val dialog: Dialog? = null,
        val selection: PersistentList<Manga> = persistentListOf(),
        val selectionMode: Boolean = false,
        val isRunning: Boolean = false,
    )
}
// FOX <--
