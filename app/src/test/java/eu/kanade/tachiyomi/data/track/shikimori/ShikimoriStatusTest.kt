package eu.kanade.tachiyomi.data.track.shikimori

import eu.kanade.tachiyomi.data.database.models.manga.MangaTrack
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class ShikimoriStatusTest {

    @Test
    fun `unknown shikimori status falls back to planned`() {
        toTrackStatus("mystery") shouldBe Shikimori.PLAN_TO_READ
        toTrackStatus("watching") shouldBe Shikimori.READING

        val track = mockk<MangaTrack>()
        every { track.status } returns 99L
        track.toShikimoriStatus() shouldBe "planned"
    }
}
