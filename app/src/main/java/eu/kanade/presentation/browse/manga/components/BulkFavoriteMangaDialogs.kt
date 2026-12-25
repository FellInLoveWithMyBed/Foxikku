// FOX -->
// Bulk favourite dialogs for manga, ported from Komikku. They reuse the anime dialogs.
package eu.kanade.presentation.browse.manga.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.BulkFavoriteMangaScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.BulkFavoriteMangaScreenModel.Dialog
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
        is Dialog.ChangeMangaCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = screenModel::dismissDialog,
                onEditCategories = {
                    navigator?.push(CategoriesTab)
                    CategoriesTab.showMangaCategory()
                },
                onConfirm = { include, exclude ->
                    screenModel.setMangasCategories(dialog.mangas, include, exclude)
                },
            )
        }

        is Dialog.AddDuplicateManga -> {
            DuplicateMangaDialog(
                onDismissRequest = screenModel::dismissDialog,
                onConfirm = { screenModel.addDuplicateAndContinue() },
                onOpenManga = { navigator?.push(MangaScreen(dialog.duplicate.id)) },
                onMigrate = { screenModel.showMigrateDialog(dialog.manga, dialog.duplicate) },
            )
        }

        is Dialog.Migrate -> {
            MigrateMangaDialog(
                oldManga = dialog.oldManga,
                newManga = dialog.newManga,
                screenModel = MigrateMangaDialogScreenModel(),
                onDismissRequest = screenModel::dismissDialog,
                onClickTitle = { navigator?.push(MangaScreen(dialog.oldManga.id)) },
                onPopScreen = {
                    screenModel.dismissDialog()
                },
            )
        }

        null -> {}
    }
}
// FOX <--
