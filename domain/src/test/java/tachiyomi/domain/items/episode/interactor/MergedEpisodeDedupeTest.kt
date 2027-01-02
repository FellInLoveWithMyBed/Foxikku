package tachiyomi.domain.items.episode.interactor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.entries.anime.model.MergedAnimeReference
import tachiyomi.domain.items.episode.model.Episode

@Execution(ExecutionMode.CONCURRENT)
class MergedEpisodeDedupeTest {

    private fun reference(animeId: Long, priority: Int): MergedAnimeReference {
        return MergedAnimeReference(
            id = animeId,
            isInfoAnime = false,
            getEpisodeUpdates = true,
            episodeSortMode = 0,
            episodePriority = priority,
            downloadEpisodes = true,
            mergeId = 100,
            mergeUrl = "url",
            animeId = animeId,
            animeUrl = "anime-$animeId",
            animeSourceId = animeId,
        )
    }

    private fun episode(id: Long, animeId: Long, number: Double): Episode {
        return Episode.create().copy(
            id = id,
            animeId = animeId,
            episodeNumber = number,
            sourceOrder = id,
        )
    }

    @Test
    fun `keeps every episode for sort mode none`() {
        val episodes = listOf(episode(1, 10, 1.0), episode(2, 20, 1.0))
        val result = dedupeEpisodes(MergedAnimeReference.EPISODE_SORT_NONE, emptyList(), episodes)
        result shouldBe episodes
    }

    @Test
    fun `keeps the source with most episodes`() {
        val episodes = listOf(episode(1, 10, 1.0), episode(2, 20, 1.0), episode(3, 20, 2.0))
        val result = dedupeEpisodes(MergedAnimeReference.EPISODE_SORT_MOST_EPISODES, emptyList(), episodes)
        result.map { it.id } shouldBe listOf(2L, 3L)
    }

    @Test
    fun `keeps the source with the highest episode number`() {
        val episodes = listOf(episode(1, 10, 1.5), episode(2, 20, 2.0), episode(3, 20, 3.0))
        val result = dedupeEpisodes(MergedAnimeReference.EPISODE_SORT_HIGHEST_EPISODE_NUMBER, emptyList(), episodes)
        result.map { it.id } shouldBe listOf(2L, 3L)
    }

    @Test
    fun `priority mode drops duplicate numbers from the lower priority source`() {
        val references = listOf(reference(10, 0), reference(20, 1))
        val episodes = listOf(
            episode(1, 20, 3.0),
            episode(2, 10, 1.0),
            episode(3, 20, 2.0),
            episode(4, 10, 2.0),
        )
        val result = dedupeEpisodes(MergedAnimeReference.EPISODE_SORT_PRIORITY, references, episodes)
        result.map { it.id }.sorted() shouldBe listOf(1L, 2L, 4L)
        result.map { it.sourceOrder } shouldBe result.indices.map { it.toLong() }
    }
}
