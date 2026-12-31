package eu.kanade.tachiyomi.data.track.simkl

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SimklStatusTest {

    @Test
    fun `unknown simkl status falls back to plan to watch`() {
        toTrackStatus("mystery") shouldBe Simkl.PLAN_TO_WATCH
        toTrackStatus("watching") shouldBe Simkl.WATCHING
    }
}
