package eu.kanade.presentation.more.settings.screen

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SettingsSearchLogicTest {

    @Test
    fun `a setting matches on its translated title`() {
        settingMatchesQuery("Clear cache", null, "cache") shouldBe true
        settingMatchesQuery("Clear cache", null, "CLEAR") shouldBe true
    }

    @Test
    fun `a setting matches on its subtitle`() {
        settingMatchesQuery("Storage", "Space used by chapters", "chapters") shouldBe true
    }

    @Test
    fun `a setting without a subtitle only matches on its title`() {
        settingMatchesQuery("Storage", null, "chapters") shouldBe false
    }

    @Test
    fun `a search with no match finds nothing`() {
        settingMatchesQuery("Clear cache", "Deletes the chapter cache", "zzzz") shouldBe false
    }

    @Test
    fun `the breadcrumb follows the reading direction`() {
        getLocalizedBreadcrumb(listOf("Settings", "Data", "Storage"), isLtr = true) shouldBe
            "Settings > Data > Storage"
        getLocalizedBreadcrumb(listOf("Settings", "Data", "Storage"), isLtr = false) shouldBe
            "Storage < Data < Settings"
    }
}
