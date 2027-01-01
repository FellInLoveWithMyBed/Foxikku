// FOX -->
// Bulk favourite, ported from Komikku's BulkFavoriteScreenModel.
//
// Komikku has one entry type. Foxikku has anime and manga, so each one fills in the abstract
// members below and shares the rest of the logic here.
package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.model.Category
import kotlin.coroutines.cancellation.CancellationException

abstract class BulkFavoriteScreenModel<T : Any>(
    initialState: State<T> = State(),
) : StateScreenModel<BulkFavoriteScreenModel.State<T>>(initialState) {

    protected abstract fun idOf(entry: T): Long
    protected abstract fun isInLibrary(entry: T): Boolean

    /** Category the user picked for new entries, or 0 for the automatic one. */
    protected abstract fun defaultCategoryId(): Int

    protected abstract suspend fun userCategories(): List<Category>
    protected abstract suspend fun categoriesOf(entryId: Long): List<Category>
    protected abstract suspend fun setCategoriesOf(entryId: Long, categoryIds: List<Long>)
    protected abstract suspend fun duplicateOf(entry: T): T?

    /** Sets the default flags of the entry, binds the trackers, and adds it to the library. */
    protected abstract suspend fun addToLibrary(entry: T)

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
     * Selects every given entry, and keeps the ones that were already selected.
     */
    fun selectAll(entries: List<T>) {
        mutableState.update { state ->
            val newSelection = state.selection
                .mutate { list ->
                    entries.fastDistinctBy { idOf(it) }.forEach { entry ->
                        if (list.none { idOf(it) == idOf(entry) }) list.add(entry)
                    }
                }
            state.copy(
                selection = newSelection,
                selectionMode = newSelection.isNotEmpty(),
            )
        }
    }

    /**
     * Selects the given entries that are not selected, and unselects the ones that are.
     */
    fun reverseSelection(entries: List<T>) {
        mutableState.update { state ->
            val newSelection = entries
                .fastDistinctBy { idOf(it) }
                .filterNot { entry -> state.selection.any { idOf(it) == idOf(entry) } }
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
    fun toggleSelection(entry: T, toSelectedState: Boolean? = null) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val isSelected = list.fastAny { idOf(it) == idOf(entry) }
                val shouldSelect = toSelectedState ?: !isSelected
                if (shouldSelect && !isSelected) {
                    list.add(entry)
                } else if (!shouldSelect && isSelected) {
                    list.removeAll { idOf(it) == idOf(entry) }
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
     * dialog. If not, it adds the selected entries to the library.
     */
    fun addFavorite() {
        screenModelScope.launch {
            startRunning()
            // FOX --> leave the running state on errors, not keep the bulk buttons disabled
            try {
                val duplicate = findDuplicate()
                if (duplicate != null) {
                    setDialog(Dialog.AddDuplicate(duplicate.first, duplicate.second))
                } else {
                    addFavoriteDuplicate()
                }
            } catch (e: CancellationException) {
                stopRunning()
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                stopRunning()
            }
            // FOX <--
        }
    }

    /**
     * Adds only the entry of the open duplicate dialog to the library, removes it from the
     * selection, and then looks at the rest of the selection again. This is the "add anyway"
     * action.
     */
    fun addDuplicateAndContinue() {
        val dialog = state.value.dialog as? Dialog.AddDuplicate<T> ?: return
        dismissDialog()
        mutableState.update { state ->
            state.copy(
                selection = state.selection.mutate { list ->
                    list.removeAll { idOf(it) == idOf(dialog.entry) }
                },
            )
        }
        screenModelScope.launchIO {
            try {
                addToLibrary(dialog.entry)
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

    /**
     * Adds the selected entries to the library. Shows the category dialog when the user has to
     * choose a category.
     */
    private fun addFavoriteDuplicate() {
        screenModelScope.launch {
            // FOX --> leave the running state if the category lookup fails
            try {
                val entries = state.value.selection
                if (entries.isEmpty()) {
                    stopRunning()
                    toggleSelectionMode(false)
                    return@launch
                }
                val categories = userCategories()
                val defaultCategoryId = defaultCategoryId()
                val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

                when {
                    // Default category set
                    defaultCategory != null -> {
                        stopRunning()
                        setCategories(entries, listOf(defaultCategory.id), emptyList())
                    }

                    // Automatic 'Default' or no categories
                    defaultCategoryId == 0 || categories.isEmpty() -> {
                        stopRunning()
                        setCategories(entries, emptyList(), emptyList())
                    }

                    else -> {
                        stopRunning()
                        setDialog(Dialog.ChangeCategory(entries, categorySelection(entries, categories)))
                    }
                }
            } catch (e: CancellationException) {
                stopRunning()
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                stopRunning()
            }
            // FOX <--
        }
    }

    private suspend fun findDuplicate(): Pair<T, T>? {
        for (entry in state.value.selection) {
            val duplicate = duplicateOf(entry) ?: continue
            return entry to duplicate
        }
        return null
    }

    /**
     * Bulk update the categories of the entries.
     *
     * @param entries the entries to move.
     * @param addCategories the categories to add for all entries.
     * @param removeCategories the categories to remove for all entries.
     */
    fun setCategories(entries: List<T>, addCategories: List<Long>, removeCategories: List<Long>) {
        screenModelScope.launchNonCancellable {
            startRunning()
            // FOX --> always leave the running state
            try {
                entries.fastForEach { entry ->
                    val categoryIds = categoriesOf(idOf(entry))
                        .map { it.id }
                        .subtract(removeCategories.toSet())
                        .plus(addCategories)
                        .toList()

                    moveToCategoriesAndAddToLibrary(entry, categoryIds)
                }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            } finally {
                stopRunning()
            }
            // FOX <--
        }
        toggleSelectionMode(false)
    }

    // FOX --> await the category change, then the add, inside the running bulk job. Detached
    // child jobs were cancelled when the screen closed and could run in the wrong order.
    private suspend fun moveToCategoriesAndAddToLibrary(entry: T, categories: List<Long>) {
        moveToCategories(entry, categories)
        if (isInLibrary(entry)) return

        try {
            addToLibrary(entry)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }

    private suspend fun moveToCategories(entry: T, categoryIds: List<Long>) {
        try {
            setCategoriesOf(idOf(entry), categoryIds)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }
    // FOX <--

    /**
     * Ticks the categories that every entry already shares, and marks the others as mixed.
     */
    private suspend fun categorySelection(
        entries: List<T>,
        categories: List<Category>,
    ): ImmutableList<CheckboxState<Category>> {
        val perEntry = entries.map { categoriesOf(idOf(it)).toSet() }
        val common = perEntry.reduceOrNull { first, second -> first.intersect(second) }.orEmpty()
        val mixed = perEntry.flatten().distinct() - common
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

    fun showMigrateDialog(entry: T, duplicate: T) {
        setDialog(Dialog.Migrate(newEntry = entry, oldEntry = duplicate))
    }

    fun setDialog(dialog: Dialog<T>?) {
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

    sealed interface Dialog<E : Any> {
        data class Migrate<E : Any>(val newEntry: E, val oldEntry: E) : Dialog<E>
        data class AddDuplicate<E : Any>(val entry: E, val duplicate: E) : Dialog<E>
        data class ChangeCategory<E : Any>(
            val entries: List<E>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog<E>
    }

    @Immutable
    data class State<T : Any>(
        val dialog: Dialog<T>? = null,
        val selection: PersistentList<T> = persistentListOf(),
        val selectionMode: Boolean = false,
        val isRunning: Boolean = false,
    )
}
// FOX <--
