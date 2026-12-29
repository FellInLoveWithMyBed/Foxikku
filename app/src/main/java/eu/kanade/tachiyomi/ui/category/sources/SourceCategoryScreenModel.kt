// FOX --> source category screen model, ported from Anikku SourceCategoryScreenModel.
package eu.kanade.tachiyomi.ui.category.sources

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.interactor.CreateSourceCategory
import eu.kanade.domain.source.interactor.DeleteSourceCategory
import eu.kanade.domain.source.interactor.GetSourceCategories
import eu.kanade.domain.source.interactor.RenameSourceCategory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.source_category_invalid_name
import tachiyomi.i18n.internal_error
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class SourceCategoryScreenModel(
    private val isAnime: Boolean = false,
    private val getSourceCategories: GetSourceCategories = Injekt.get(),
    private val createSourceCategory: CreateSourceCategory = Injekt.get(),
    private val renameSourceCategory: RenameSourceCategory = Injekt.get(),
    private val deleteSourceCategory: DeleteSourceCategory = Injekt.get(),
) : StateScreenModel<SourceCategoryScreenState>(SourceCategoryScreenState.Loading) {

    private val _events: Channel<SourceCategoryEvent> = Channel(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    init {
        screenModelScope.launchIO {
            getSourceCategories.subscribe(isAnime)
                // FOX --> leave the loading state, so an error does not show a spinner forever
                .catch {
                    logcat(LogPriority.ERROR, it)
                    mutableState.update {
                        SourceCategoryScreenState.Success(categories = persistentListOf())
                    }
                }
                // FOX <--
                .collectLatest { categories ->
                    mutableState.update {
                        SourceCategoryScreenState.Success(
                            categories = categories.toImmutableList(),
                        )
                    }
                }
        }
    }

    fun createCategory(name: String) {
        screenModelScope.launchIO {
            when (createSourceCategory.await(name, isAnime)) {
                is CreateSourceCategory.Result.InvalidName -> _events.send(SourceCategoryEvent.InvalidName)
                else -> {}
            }
        }
    }

    fun deleteCategory(category: String) {
        screenModelScope.launchIO {
            deleteSourceCategory.await(category, isAnime)
        }
    }

    fun renameCategory(categoryOld: String, categoryNew: String) {
        screenModelScope.launchIO {
            when (renameSourceCategory.await(categoryOld, categoryNew, isAnime)) {
                is CreateSourceCategory.Result.InvalidName -> _events.send(SourceCategoryEvent.InvalidName)
                else -> {}
            }
        }
    }

    fun showDialog(dialog: SourceCategoryDialog) {
        mutableState.update {
            when (it) {
                SourceCategoryScreenState.Loading -> it
                is SourceCategoryScreenState.Success -> it.copy(dialog = dialog)
            }
        }
    }

    fun dismissDialog() {
        mutableState.update {
            when (it) {
                SourceCategoryScreenState.Loading -> it
                is SourceCategoryScreenState.Success -> it.copy(dialog = null)
            }
        }
    }
}

sealed class SourceCategoryEvent {
    sealed class LocalizedMessage(val stringRes: StringResource) : SourceCategoryEvent()
    data object InvalidName : LocalizedMessage(FXMR.strings.source_category_invalid_name)
    data object InternalError : LocalizedMessage(MR.strings.internal_error)
}

sealed class SourceCategoryDialog {
    data object Create : SourceCategoryDialog()
    data class Rename(val category: String) : SourceCategoryDialog()
    data class Delete(val category: String) : SourceCategoryDialog()
}

sealed class SourceCategoryScreenState {

    @Immutable
    data object Loading : SourceCategoryScreenState()

    @Immutable
    data class Success(
        val categories: ImmutableList<String>,
        val dialog: SourceCategoryDialog? = null,
    ) : SourceCategoryScreenState() {

        val isEmpty: Boolean
            get() = categories.isEmpty()
    }
}
// FOX <--
