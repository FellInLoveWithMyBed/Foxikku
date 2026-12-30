package eu.kanade.tachiyomi.ui.browse

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.animeExtensionsTab
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.migrateAnimeSourceTab
import eu.kanade.tachiyomi.ui.browse.anime.source.animeSourcesTab
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.feed.FeedScreenModel
import eu.kanade.tachiyomi.ui.browse.feed.feedTab
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.mangaExtensionsTab
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.migrateMangaSourceTab
import eu.kanade.tachiyomi.ui.browse.manga.source.mangaSourcesTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.i18n.MR
import tachiyomi.i18n.browse
import tachiyomi.presentation.core.i18n.stringResource

// FOX --> page numbers of the tabs below; showExtension and the search wiring use these
internal object BrowsePages {
    const val FEED = 0
    const val ANIME_SOURCES = 1
    const val MANGA_SOURCES = 2
    const val ANIME_EXTENSIONS = 3
    const val MANGA_EXTENSIONS = 4
    const val MIGRATE_ANIME_SOURCES = 5
    const val MIGRATE_MANGA_SOURCES = 6
}

internal enum class BrowseSearchTarget {
    AnimeExtensions,
    MangaExtensions,
}

internal fun browseSearchTarget(page: Int): BrowseSearchTarget? = when (page) {
    BrowsePages.ANIME_EXTENSIONS -> BrowseSearchTarget.AnimeExtensions
    BrowsePages.MANGA_EXTENSIONS -> BrowseSearchTarget.MangaExtensions
    else -> null
}
// FOX <--

data object BrowseTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current is BrowseTab
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_browse_enter)
            return TabOptions(
                index = 3u,
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    // TODO: Find a way to let it open Global Anime/Manga Search depending on what Tab(e.g. Anime/Manga Source Tab) is open
    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalAnimeSearchScreen())
    }

    private val switchToTabNumberChannel = Channel<Int>(1, BufferOverflow.DROP_OLDEST)

    fun showExtension() {
        switchToTabNumberChannel.trySend(BrowsePages.MANGA_EXTENSIONS)
    }

    fun showAnimeExtension() {
        switchToTabNumberChannel.trySend(BrowsePages.ANIME_EXTENSIONS)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current

        // Hoisted for extensions tab's search bar
        val mangaExtensionsScreenModel = rememberScreenModel { MangaExtensionsScreenModel() }
        val mangaExtensionsState by mangaExtensionsScreenModel.state.collectAsState()

        val animeExtensionsScreenModel = rememberScreenModel { AnimeExtensionsScreenModel() }
        val animeExtensionsState by animeExtensionsScreenModel.state.collectAsState()

        val feedScreenModel = rememberScreenModel { FeedScreenModel() }

        // FOX --> the tab positions must match BrowsePages
        val tabs = persistentListOf(
            feedTab(feedScreenModel),
            animeSourcesTab(),
            mangaSourcesTab(),
            animeExtensionsTab(animeExtensionsScreenModel),
            mangaExtensionsTab(mangaExtensionsScreenModel),
            migrateAnimeSourceTab(),
            migrateMangaSourceTab(),
        )
        // FOX <--

        val state = rememberPagerState { tabs.size }

        // FOX --> the Feed tab at page 0 breaks TabbedScreen's odd/even model rule, so each
        // extension page is wired to its own search model by page number.
        TabbedScreen(
            titleRes = MR.strings.browse,
            tabs = tabs,
            state = state,
            searchQueryForPage = { page ->
                when (browseSearchTarget(page)) {
                    BrowseSearchTarget.AnimeExtensions -> animeExtensionsState.searchQuery
                    BrowseSearchTarget.MangaExtensions -> mangaExtensionsState.searchQuery
                    null -> null
                }
            },
            onChangeSearchQueryForPage = { page ->
                when (browseSearchTarget(page)) {
                    BrowseSearchTarget.AnimeExtensions -> { query -> animeExtensionsScreenModel.search(query) }
                    BrowseSearchTarget.MangaExtensions -> { query -> mangaExtensionsScreenModel.search(query) }
                    null -> { _ -> }
                }
            },
            scrollable = true,
        )
        // FOX <--
        LaunchedEffect(Unit) {
            switchToTabNumberChannel.receiveAsFlow()
                .collectLatest { state.scrollToPage(it) }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }
}
