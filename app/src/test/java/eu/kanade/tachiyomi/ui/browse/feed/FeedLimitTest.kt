package eu.kanade.tachiyomi.ui.browse.feed

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FeedLimitTest {

    @Test
    fun `feed limit is reached at MaxFeedItems`() {
        isFeedLimitReached(0L) shouldBe false
        isFeedLimitReached((MaxFeedItems - 1).toLong()) shouldBe false
        isFeedLimitReached(MaxFeedItems.toLong()) shouldBe true
        isFeedLimitReached((MaxFeedItems + 1).toLong()) shouldBe true
    }
}
