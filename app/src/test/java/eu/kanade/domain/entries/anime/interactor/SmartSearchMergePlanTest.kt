package eu.kanade.domain.entries.anime.interactor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.MergedAnimeReference

// FOX --> Ranger round 17 finding 2: merging from a child of a merge must not add it twice
class SmartSearchMergePlanTest {

    private fun anime(id: Long, source: Long = 42) = Anime.create().copy(
        id = id,
        source = source,
        url = "/anime/$id",
        title = "Anime $id",
    )

    private fun reference(
        anime: Anime,
        mergeId: Long,
        info: Boolean = false,
        marker: Boolean = false,
    ) = MergedAnimeReference(
        id = -1,
        isInfoAnime = info,
        getEpisodeUpdates = !marker,
        episodeSortMode = 0,
        episodePriority = if (marker) -1 else 0,
        downloadEpisodes = !marker,
        mergeId = mergeId,
        mergeUrl = "/anime/$mergeId",
        animeId = if (marker) mergeId else anime.id,
        animeUrl = if (marker) "/anime/$mergeId" else anime.url,
        animeSourceId = if (marker) 6969 else anime.source,
    )

    @Test
    fun `an entry already in the merge is not added a second time`() {
        val merged = anime(id = 10, source = 6969)
        val first = anime(id = 1)
        val second = anime(id = 2)
        val existing = listOf(
            reference(first, mergeId = 10, info = true),
            reference(second, mergeId = 10),
            reference(merged, mergeId = 10, marker = true),
        )

        planMergedReferences(existing, merged, listOf(first), infoAnimeId = null) shouldBe emptyList()
        planMergedReferences(existing, merged, listOf(first, second), infoAnimeId = null) shouldBe emptyList()
    }

    @Test
    fun `merging from a child adds only the new entry to the existing merge`() {
        val merged = anime(id = 10, source = 6969)
        val child = anime(id = 1)
        val duplicate = anime(id = 3)
        val existing = listOf(
            reference(child, mergeId = 10, info = true),
            reference(merged, mergeId = 10, marker = true),
        )

        val planned = planMergedReferences(existing, merged, listOf(child, duplicate), infoAnimeId = child.id)

        planned.size shouldBe 1
        planned.single().animeId shouldBe duplicate.id
        planned.single().mergeId shouldBe merged.id
        planned.single().isInfoAnime shouldBe false
    }

    @Test
    fun `a new entry gets one reference and no extra marker row`() {
        val merged = anime(id = 10, source = 6969)
        val duplicate = anime(id = 3)
        val existing = listOf(
            reference(anime(id = 1), mergeId = 10, info = true),
            reference(merged, mergeId = 10, marker = true),
        )

        val planned = planMergedReferences(existing, merged, listOf(duplicate), infoAnimeId = null)

        planned.size shouldBe 1
        planned.single().animeSourceId shouldBe duplicate.source
    }

    @Test
    fun `a new merge adds both entries and one marker row`() {
        val merged = anime(id = 10, source = 6969)
        val original = anime(id = 1)
        val duplicate = anime(id = 2)

        val planned = planMergedReferences(
            existing = emptyList(),
            mergedAnime = merged,
            animes = listOf(original, duplicate),
            infoAnimeId = original.id,
        )

        planned.size shouldBe 3
        planned.first { it.animeId == original.id }.isInfoAnime shouldBe true
        planned.first { it.animeId == duplicate.id }.isInfoAnime shouldBe false
        planned.single { it.animeSourceId == 6969L }.episodePriority shouldBe -1
    }
}
// FOX <--
