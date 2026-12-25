// FOX -->
// Bulk favourite dialogs for manga, ported from Komikku.
package eu.kanade.presentation.browse.manga.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel.Dialog
import eu.kanade.tachiyomi.ui.browse.manga.BulkFavoriteMangaScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialogScreenModel
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen

/**
 * Shows the dialogs of the bulk favourite mode.
 */
@Composable
fun BulkFavoriteMangaDialogs(
    screenModel: BulkFavoriteMangaScreenModel,
) {
    val navigator = LocalNavigator.current
    val state by screenModel.state.collectAsState()

    when (val dialog = state.dialog) {
        is Dialog.ChangeCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = screenModel::dismissDialog,
                onEditCategories = {
                    navigator?.push(CategoriesTab)
                    CategoriesTab.showMangaCategory()
                },
                onConfirm = { include, exclude ->
                    screenModel.setCategories(dialog.entries, include, exclude)
                },
            )
        }

        is Dialog.AddDuplicate -> {
            DuplicateMangaDialog(
                onDismissRequest = screenModel::dismissDialog,
                onConfirm = { screenModel.addDuplicateAndContinue() },
                onOpenManga = { navigator?.push(MangaScreen(dialog.duplicate.id)) },
                onMigrate = { screenModel.showMigrateDialog(dialog.entry, dialog.duplicate) },
            )
        }

        is Dialog.Migrate -> {
            MigrateMangaDialog(
                oldManga = dialog.oldEntry,
                newManga = dialog.newEntry,
                screenModel = MigrateMangaDialogScreenModel(),
                onDismissRequest = screenModel::dismissDialog,
                onClickTitle = { navigator?.push(MangaScreen(dialog.oldEntry.id)) },
                onPopScreen = {
                    screenModel.dismissDialog()
                },
            )
        }

        null -> {}
    }
}
// FOX <--
