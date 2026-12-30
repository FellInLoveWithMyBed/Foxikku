package eu.kanade.tachiyomi.ui.browse

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BrowseTabSearchTest {

    @Test
    fun `browse tab page numbers match the tab list order`() {
        BrowsePages.FEED shouldBe 0
        BrowsePages.ANIME_SOURCES shouldBe 1
        BrowsePages.MANGA_SOURCES shouldBe 2
        BrowsePages.ANIME_EXTENSIONS shouldBe 3
        BrowsePages.MANGA_EXTENSIONS shouldBe 4
        BrowsePages.MIGRATE_ANIME_SOURCES shouldBe 5
        BrowsePages.MIGRATE_MANGA_SOURCES shouldBe 6
    }

    @Test
    fun `manga extensions page uses the manga search model and anime extensions page uses the anime model`() {
        browseSearchTarget(BrowsePages.ANIME_EXTENSIONS) shouldBe BrowseSearchTarget.AnimeExtensions
        browseSearchTarget(BrowsePages.MANGA_EXTENSIONS) shouldBe BrowseSearchTarget.MangaExtensions
    }

    @Test
    fun `non extension pages have no extension search model`() {
        browseSearchTarget(BrowsePages.FEED) shouldBe null
        browseSearchTarget(BrowsePages.ANIME_SOURCES) shouldBe null
        browseSearchTarget(BrowsePages.MANGA_SOURCES) shouldBe null
        browseSearchTarget(BrowsePages.MIGRATE_ANIME_SOURCES) shouldBe null
        browseSearchTarget(BrowsePages.MIGRATE_MANGA_SOURCES) shouldBe null
    }
}
