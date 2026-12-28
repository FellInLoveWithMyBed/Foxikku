// FOX -->
// Ported from Komikku exh/recs/RecommendsScreen.kt (single manga only).
package exh.recs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import exh.recs.components.RecommendsScreen
import exh.recs.sources.RECOMMENDS_SOURCE
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.similar
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.io.Serializable

class RecommendsScreen(private val args: Args) : Screen() {

    sealed interface Args : Serializable {
        data class SingleSourceManga(val mangaId: Long, val sourceId: Long) : Args
    }

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val single = args as Args.SingleSourceManga
        val screenModel = rememberScreenModel { RecommendsScreenModel(single.mangaId, single.sourceId) }
        val state by screenModel.state.collectAsState()

        val onClickItem = { manga: Manga ->
            if (manga.source == RECOMMENDS_SOURCE) {
                // No source yet: open the tracker page in the web view
                WebViewActivity.newIntent(context, manga.url, title = manga.title)
                    .let(context::startActivity)
            } else {
                navigator.push(MangaScreen(manga.id))
            }
        }

        val onLongClickItem = { manga: Manga ->
            if (manga.source == RECOMMENDS_SOURCE) {
                WebViewActivity.newIntent(context, manga.url, title = manga.title)
                    .let(context::startActivity)
            } else {
                navigator.push(MangaScreen(manga.id))
            }
        }

        RecommendsScreen(
            title = stringResource(FXMR.strings.similar, state.title.orEmpty()),
            state = state,
            navigateUp = navigator::pop,
            getManga = @Composable { manga: Manga -> screenModel.getManga(manga) },
            onClickSource = { pagingSource ->
                navigator.push(
                    BrowseRecommendsScreen(
                        single.mangaId,
                        single.sourceId,
                        pagingSource::class.qualifiedName!!,
                    ),
                )
            },
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
        )
    }
}
// FOX <--
