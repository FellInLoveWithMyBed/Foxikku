// FOX --> related manga suggestions screen, ported from Anikku ui/manga/RelatedMangasScreen.kt
package eu.kanade.tachiyomi.ui.entries.manga

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.entries.manga.RelatedMangasContent
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * Shows all the related manga suggestions the source gives for one manga.
 */
class RelatedMangasScreen(
    private val mangaId: Long,
) : Screen() {

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val screenModel =
            rememberScreenModel { MangaScreenModel(context, lifecycleOwner.lifecycle, mangaId, false) }
        val state by screenModel.state.collectAsStateWithLifecycle()

        if (state is MangaScreenModel.State.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as MangaScreenModel.State.Success

        LaunchedEffect(successState.isRelatedMangasFetched) {
            if (successState.isRelatedMangasFetched == null) {
                screenModel.fetchRelatedMangasFromSource(onDemand = true)
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = successState.manga.title,
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            RelatedMangasContent(
                mangaTitle = successState.manga.title,
                relatedMangas = successState.relatedMangasSorted,
                getMangaState = { screenModel.getManga(it) },
                contentPadding = paddingValues,
                onMangaClick = { navigator.push(MangaScreen(it.id)) },
                onKeywordClick = { query ->
                    navigator.push(BrowseMangaSourceScreen(successState.source.id, query))
                },
            )
        }
    }
}
// FOX <--
