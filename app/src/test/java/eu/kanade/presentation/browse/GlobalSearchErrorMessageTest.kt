package eu.kanade.presentation.browse

import exh.recs.sources.NoResultsException
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class GlobalSearchErrorMessageTest {

    @Test
    fun `no results shows the no results message`() {
        globalSearchErrorMessage(NoResultsException(), "No results found") shouldBe "No results found"
    }

    @Test
    fun `other error keeps its own message`() {
        globalSearchErrorMessage(IllegalStateException("boom"), "No results found") shouldBe "boom"
    }

    @Test
    fun `other error without text stays empty so the caller can show the fallback`() {
        globalSearchErrorMessage(RuntimeException(), "No results found") shouldBe null
        globalSearchErrorMessage(null, "No results found") shouldBe null
    }
}
