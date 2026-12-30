package eu.kanade.tachiyomi.data.connections.discord

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PlayerPresenceTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `position seconds are subtracted as milliseconds`() {
        // 10:00 into the episode: the started-at time is 10 minutes before now
        val (start, end) = PlayerPresence.timestamps(
            positionSeconds = 600f,
            durationSeconds = 1440f,
            nowMs = now,
        )

        start shouldBe now - 600_000L
        end shouldBe now - 600_000L + 1_440_000L
    }

    @Test
    fun `an unknown duration has no end`() {
        val (start, end) = PlayerPresence.timestamps(positionSeconds = 12.5f, durationSeconds = 0f, nowMs = now)

        start shouldBe now - 12_500L
        end shouldBe null
    }

    @Test
    fun `a negative position or duration is treated as zero`() {
        val (start, end) = PlayerPresence.timestamps(positionSeconds = -4f, durationSeconds = -1f, nowMs = now)

        start shouldBe now
        end shouldBe null
    }
}
