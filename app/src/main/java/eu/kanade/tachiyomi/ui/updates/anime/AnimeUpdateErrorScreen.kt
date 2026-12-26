// FOX -->
// Update error list for anime, ported from Komikku. The screen is shared with manga.
package eu.kanade.tachiyomi.ui.updates.anime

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
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeSearchScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen

class AnimeUpdateErrorScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        LaunchedEffect(Unit) {
            UpdateErrorStores.anime.load(context)
        }
        val errors by UpdateErrorStores.anime.errors.collectAsState()

        UpdateErrorContent(
            errors = errors,
            navigateUp = navigator::pop,
            onClear = { UpdateErrorStores.anime.clear(context) },
            onOpenEntry = { navigator.push(AnimeScreen(it)) },
            onMigrateEntry = { navigator.push(MigrateAnimeSearchScreen(it)) },
            onDeleteEntry = { UpdateErrorStores.anime.remove(context, listOf(it)) },
        )
    }
}
// FOX <--
