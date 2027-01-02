package eu.kanade.tachiyomi.ui.entries.anime

import eu.kanade.domain.entries.anime.interactor.SyncSeasonsWithSource
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.source.anime.MergedAnimeSource
import eu.kanade.tachiyomi.source.anime.MergedAnimeUpdateResult
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.items.episode.repository.EpisodeRepository
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.io.File

// FOX --> Ranger round 18 finding 1: merged anime refresh must not sync episodes of the merged entry
class AnimeMergedRefreshTest {

    private class Fixture {
        val sourceManager: AnimeSourceManager = mockk(relaxed = true)
        val episodeRepository: EpisodeRepository = mockk()
        val animeRepository: AnimeRepository = mockk()
        val syncEpisodes: SyncEpisodesWithSource = mockk(relaxed = true)
        val syncSeasons: SyncSeasonsWithSource = mockk(relaxed = true)
        val coverCache: AnimeCoverCache = mockk(relaxed = true)
        val backgroundCache: AnimeBackgroundCache = mockk(relaxed = true)
        val source: MergedAnimeSource = mockk()
        val merged = Anime.create().copy(
            id = 10L,
            source = 6969L,
            favorite = true,
            title = "Merged",
        )
        val updater = UpdateAnimeFromRemote(
            sourceManager,
            episodeRepository,
            animeRepository,
            syncEpisodes,
            syncSeasons,
            coverCache,
            backgroundCache,
        )

        init {
            every { coverCache.getCustomCoverFile(any()) } returns File("/not-a-real-cover")
            every { backgroundCache.getCustomBackgroundFile(any()) } returns File("/not-a-real-background")
            coEvery { animeRepository.updateAnime(any()) } returns true
            coEvery { animeRepository.getAnimeById(merged.id) } returns merged.copy(title = "Info title")
            coEvery { source.fetchEpisodesAndSync(merged, any()) } returns MergedAnimeUpdateResult(emptyList(), false)
        }

        fun infoAnime() = SAnime.create().apply {
            title = "Info title"
            description = "Info description"
            thumbnail_url = "https://example.org/cover.jpg"
            background_url = "https://example.org/background.jpg"
        }
    }

    @Test
    fun `a merged anime refresh fetches details without syncing episodes of the merged entry`(): Unit = runBlocking {
        val fixture = Fixture()
        coEvery { fixture.source.getAnimeDetails(any()) } returns fixture.infoAnime()
        val update = slot<AnimeUpdate>()
        coEvery { fixture.animeRepository.updateAnime(capture(update)) } returns true

        fetchMergedAnime(
            source = fixture.source,
            anime = fixture.merged,
            fetchDetails = true,
            manualFetch = true,
            updateAnimeFromRemote = fixture.updater,
        )

        coVerify(exactly = 1) { fixture.source.getAnimeDetails(any()) }
        coVerify(exactly = 1) { fixture.animeRepository.updateAnime(any()) }
        update.captured.id shouldBe fixture.merged.id
        update.captured.description shouldBe "Info description"
        coVerify(exactly = 0) { fixture.episodeRepository.getEpisodeByAnimeId(any()) }
        coVerify(exactly = 0) {
            fixture.syncEpisodes.await(
                rawSourceEpisodes = any(),
                anime = any(),
                source = any(),
                manualFetch = any(),
                fetchWindow = any(),
            )
        }
        coVerify(exactly = 1) { fixture.source.fetchEpisodesAndSync(fixture.merged, any()) }
    }

    @Test
    fun `a merged anime refresh without details still fetches the episodes`(): Unit = runBlocking {
        val fixture = Fixture()

        fetchMergedAnime(
            source = fixture.source,
            anime = fixture.merged,
            fetchDetails = false,
            manualFetch = true,
            updateAnimeFromRemote = fixture.updater,
        )

        coVerify(exactly = 0) { fixture.source.getAnimeDetails(any()) }
        coVerify(exactly = 0) { fixture.animeRepository.updateAnime(any()) }
        coVerify(exactly = 1) { fixture.source.fetchEpisodesAndSync(fixture.merged, any()) }
    }

    @Test
    fun `a failed info entry does not block the merged anime episode fetch`(): Unit = runBlocking {
        val fixture = Fixture()
        coEvery { fixture.source.getAnimeDetails(any()) } throws IllegalStateException("info source failed")

        fetchMergedAnime(
            source = fixture.source,
            anime = fixture.merged,
            fetchDetails = true,
            manualFetch = true,
            updateAnimeFromRemote = fixture.updater,
        )

        coVerify(exactly = 0) { fixture.animeRepository.updateAnime(any()) }
        coVerify(exactly = 1) { fixture.source.fetchEpisodesAndSync(fixture.merged, any()) }
    }
}
// FOX <--
