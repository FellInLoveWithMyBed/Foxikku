package eu.kanade.tachiyomi.ui.entries.anime

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

// FOX --> Ranger round 17 finding 3: merged anime refresh must fetch the info entry details
class AnimeMergedRefreshTest {

    @Test
    fun `a merged anime refresh fetches the details before the episodes`(): Unit = runBlocking {
        val calls = mutableListOf<String>()

        refreshMergedAnime(
            fetchDetails = true,
            updateDetails = { calls += "details" },
            fetchEpisodes = { calls += "episodes" },
        )

        calls shouldBe listOf("details", "episodes")
    }

    @Test
    fun `a merged anime refresh without details skips the details call`(): Unit = runBlocking {
        val calls = mutableListOf<String>()

        refreshMergedAnime(
            fetchDetails = false,
            updateDetails = { calls += "details" },
            fetchEpisodes = { calls += "episodes" },
        )

        calls shouldBe listOf("episodes")
    }

    @Test
    fun `a failed details fetch stops the merged anime refresh`(): Unit = runBlocking {
        val calls = mutableListOf<String>()
        var failed = false

        try {
            refreshMergedAnime(
                fetchDetails = true,
                updateDetails = {
                    calls += "details"
                    throw IllegalStateException("details failed")
                },
                fetchEpisodes = { calls += "episodes" },
            )
        } catch (_: IllegalStateException) {
            failed = true
        }

        failed shouldBe true
        calls shouldBe listOf("details")
    }
}
// FOX <--
