package eu.kanade.tachiyomi.ui.home

import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test

class NavStyleTest {

    @Test
    fun `the tab sent to more is removed from the main tabs`() {
        NavStyle.MOVE_HISTORY_TO_MORE.tabs shouldContainExactly listOf(
            AnimeLibraryTab,
            MangaLibraryTab,
            UpdatesTab,
            BrowseTab,
            MoreTab,
        )
        NavStyle.MOVE_BROWSE_TO_MORE.tabs shouldContainExactly listOf(
            AnimeLibraryTab,
            MangaLibraryTab,
            UpdatesTab,
            HistoriesTab,
            MoreTab,
        )
        NavStyle.MOVE_MANGA_TO_MORE.tabs shouldContainExactly listOf(
            AnimeLibraryTab,
            UpdatesTab,
            HistoriesTab,
            BrowseTab,
            MoreTab,
        )
        NavStyle.MOVE_UPDATES_TO_MORE.tabs shouldContainExactly listOf(
            AnimeLibraryTab,
            MangaLibraryTab,
            HistoriesTab,
            BrowseTab,
            MoreTab,
        )
    }
}
