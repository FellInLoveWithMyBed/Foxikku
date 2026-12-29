package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState

class LibraryFilterStateTest {

    @Test
    fun `no filters are inactive`() {
        hasActiveLibraryFilters(false, listOf(TriState.DISABLED)) shouldBe false
    }

    @Test
    fun `the global downloaded filter is active`() {
        hasActiveLibraryFilters(true, listOf(TriState.DISABLED)) shouldBe true
    }

    @Test
    fun `an enabled filter is active`() {
        hasActiveLibraryFilters(false, listOf(TriState.DISABLED, TriState.ENABLED_IS)) shouldBe true
        hasActiveLibraryFilters(false, listOf(TriState.DISABLED, TriState.ENABLED_NOT)) shouldBe true
    }
}
