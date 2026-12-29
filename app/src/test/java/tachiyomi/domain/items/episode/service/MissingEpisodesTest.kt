package tachiyomi.domain.items.episode.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MissingEpisodesTest {

    @Test
    fun `adjacent episodes have no gap`() {
        calculateEpisodeGap(higherEpisodeNumber = 2.0, lowerEpisodeNumber = 1.0) shouldBe 0
    }

    @Test
    fun `a gap counts the numbers between two episodes`() {
        calculateEpisodeGap(higherEpisodeNumber = 5.0, lowerEpisodeNumber = 2.0) shouldBe 2
        calculateEpisodeGap(higherEpisodeNumber = 5.5, lowerEpisodeNumber = 2.0) shouldBe 2
    }

    @Test
    fun `a lower number above the higher number has no gap`() {
        calculateEpisodeGap(higherEpisodeNumber = 2.0, lowerEpisodeNumber = 5.0) shouldBe -4
    }

    @Test
    fun `an unknown episode number has no gap`() {
        calculateEpisodeGap(higherEpisodeNumber = 5.0, lowerEpisodeNumber = -1.0) shouldBe 0
    }

    @Test
    fun `missing count ignores unknown numbers and duplicates`() {
        emptyList<Double>().missingEntriesCount() shouldBe 0
        listOf(1.0, 2.0, 3.0).missingEntriesCount() shouldBe 0
        listOf(1.0, 3.0, 5.0).missingEntriesCount() shouldBe 2
        listOf(1.0, 1.0, 3.0, 3.5).missingEntriesCount() shouldBe 1
        listOf(-1.0, 2.0, 4.0).missingEntriesCount() shouldBe 2
        listOf(-1.0, 2.0, 3.0).missingEntriesCount() shouldBe 1
    }
}
