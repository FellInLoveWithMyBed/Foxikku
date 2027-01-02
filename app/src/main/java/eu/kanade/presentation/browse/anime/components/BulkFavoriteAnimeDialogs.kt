// FOX -->
// Bulk favourite dialogs, ported from Komikku. Only anime has a season picker.
package eu.kanade.presentation.browse.anime.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.anime.DuplicateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteScreenModel.Dialog
import eu.kanade.tachiyomi.ui.browse.anime.BulkFavoriteAnimeScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialogScreenModel
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen

/**
 * Shows the dialogs of the bulk favourite mode.
 */
@Composable
fun BulkFavoriteAnimeDialogs(
    screenModel: BulkFavoriteAnimeScreenModel,
) {
    val navigator = LocalNavigator.current
    val state by screenModel.state.collectAsState()

    when (val dialog = state.dialog) {
        is Dialog.ChangeCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = screenModel::dismissDialog,
                onEditCategories = { navigator?.push(CategoriesTab) },
                onConfirm = { include, exclude ->
                    screenModel.setCategories(dialog.entries, include, exclude)
                },
            )
        }

        is Dialog.AddDuplicate -> {
            DuplicateAnimeDialog(
                onDismissRequest = screenModel::dismissDialog,
                onConfirm = { screenModel.addDuplicateAndContinue() },
                onOpenAnime = { navigator?.push(AnimeScreen(dialog.duplicate.id)) },
                onMigrate = { screenModel.showMigrateDialog(dialog.entry, dialog.duplicate) },
            )
        }

        is Dialog.Migrate -> {
            MigrateAnimeDialog(
                oldAnime = dialog.oldEntry,
                newAnime = dialog.newEntry,
                screenModel = MigrateAnimeDialogScreenModel(),
                onDismissRequest = screenModel::dismissDialog,
                onClickTitle = { navigator?.push(AnimeScreen(dialog.oldEntry.id)) },
                onClickSeasons = {
                    navigator?.push(MigrateSeasonSelectScreen(dialog.oldEntry.id, dialog.newEntry.id))
                },
                onPopScreen = {
                    screenModel.dismissDialog()
                },
            )
        }

        null -> {}
    }
}
// FOX <--
