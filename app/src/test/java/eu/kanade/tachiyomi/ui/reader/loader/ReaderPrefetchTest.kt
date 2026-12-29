package eu.kanade.tachiyomi.ui.reader.loader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderPrefetchTest {

    @Test
    fun `prefetch from the previous chapter is stale after a chapter switch`() {
        val guard = PrefetchGuard()
        val startedInPreviousChapter = guard.current()

        guard.cancel()

        guard.isCurrent(startedInPreviousChapter) shouldBe false
    }

    @Test
    fun `prefetch started in the new chapter is still current`() {
        val guard = PrefetchGuard()
        guard.cancel()
        val startedInNewChapter = guard.current()

        guard.isCurrent(startedInNewChapter) shouldBe true
    }
}
