// FOX -->
// Update error list for manga, ported from Komikku. The screen is shared with anime.
package eu.kanade.tachiyomi.ui.updates.manga

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.updates.UpdateErrorContent
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.library.UpdateErrorStores
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaSearchScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen

class MangaUpdateErrorScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        LaunchedEffect(Unit) {
            UpdateErrorStores.manga.load(context)
        }
        val errors by UpdateErrorStores.manga.errors.collectAsState()

        UpdateErrorContent(
            errors = errors,
            navigateUp = navigator::pop,
            onClear = { UpdateErrorStores.manga.clear(context) },
            onOpenEntry = { navigator.push(MangaScreen(it)) },
            onMigrateEntry = { navigator.push(MigrateMangaSearchScreen(it)) },
            onDeleteEntry = { UpdateErrorStores.manga.remove(context, listOf(it)) },
        )
    }
}
// FOX <--
