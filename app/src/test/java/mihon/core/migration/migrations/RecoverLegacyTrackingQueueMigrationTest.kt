package mihon.core.migration.migrations

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RecoverLegacyTrackingQueueMigrationTest {

    @Test
    fun `a legacy update with only a manga track is recovered`() {
        val addedManga = mutableListOf<Pair<Long, Double>>()
        val addedAnime = mutableListOf<Pair<Long, Double>>()

        val result = recoverLegacyQueue(
            items = mapOf("1" to 12f),
            mangaTrackIds = setOf(1L),
            animeTrackIds = setOf(2L),
            addManga = { id, progress -> addedManga += id to progress },
            addAnime = { id, progress -> addedAnime += id to progress },
        )

        addedManga shouldBe listOf(1L to 12.0)
        addedAnime shouldBe emptyList()
        result.keys shouldBe setOf("1")
        result.manga shouldBe true
        result.anime shouldBe false
    }

    @Test
    fun `a legacy update with only an anime track is recovered`() {
        val addedManga = mutableListOf<Pair<Long, Double>>()
        val addedAnime = mutableListOf<Pair<Long, Double>>()

        val result = recoverLegacyQueue(
            items = mapOf("3" to "99:4.5"),
            mangaTrackIds = emptySet(),
            animeTrackIds = setOf(3L),
            addManga = { id, progress -> addedManga += id to progress },
            addAnime = { id, progress -> addedAnime += id to progress },
        )

        addedManga shouldBe emptyList()
        addedAnime shouldBe listOf(3L to 4.5)
        result.keys shouldBe setOf("3")
        result.anime shouldBe true
    }

    @Test
    fun `an id in both track tables stays in the old queue`() {
        val addedManga = mutableListOf<Pair<Long, Double>>()
        val addedAnime = mutableListOf<Pair<Long, Double>>()

        val result = recoverLegacyQueue(
            items = mapOf("7" to 8f),
            mangaTrackIds = setOf(7L),
            animeTrackIds = setOf(7L),
            addManga = { id, progress -> addedManga += id to progress },
            addAnime = { id, progress -> addedAnime += id to progress },
        )

        addedManga shouldBe emptyList()
        addedAnime shouldBe emptyList()
        result.keys shouldBe emptySet()
        result.manga shouldBe false
        result.anime shouldBe false
    }

    @Test
    fun `an unknown track and a bad value stay in the old queue`() {
        val added = mutableListOf<Pair<Long, Double>>()

        val result = recoverLegacyQueue(
            items = mapOf("9" to 5f, "10" to 2f, "not-a-number" to 4f, "11" to "bad"),
            mangaTrackIds = setOf(10L, 11L),
            animeTrackIds = emptySet(),
            addManga = { id, progress -> added += id to progress },
            addAnime = { _, _ -> error("must not add anime") },
        )

        added shouldBe listOf(10L to 2.0)
        result.keys shouldBe setOf("10")
    }
}
