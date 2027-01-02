package eu.kanade.tachiyomi.ui.deeplink.anime

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.ResolvableAnimeSource
import eu.kanade.tachiyomi.animesource.online.UriType
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.GetEpisodeByUrlAndAnimeId
import tachiyomi.domain.source.anime.service.AnimeSourceManager

@OptIn(ExperimentalCoroutinesApi::class)
class DeepLinkAnimeScreenModelTest {
    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `source failure produces an error state`(): Unit = runBlocking {
        val sourceManager = mockk<AnimeSourceManager>()
        val failure = IllegalStateException("source failed")
        every { sourceManager.getAll() } throws failure
        val model = DeepLinkAnimeScreenModel(
            query = "url",
            sourceManager = sourceManager,
            networkToLocalAnime = mockk(),
            getEpisodeByUrlAndAnimeId = mockk(),
            getAnimeByUrlAndSourceId = mockk(),
            updateAnimeFromRemote = mockk(),
        )

        withTimeout(3000) {
            while (model.state.value is DeepLinkAnimeScreenModel.State.Loading) delay(10)
        }
        model.state.value shouldBe DeepLinkAnimeScreenModel.State.Error(failure)
    }

    @Test
    fun `episode refresh failure opens the anime page`(): Unit = runBlocking {
        val sourceManager = mockk<AnimeSourceManager>()
        val source = mockk<ResolvableAnimeSource>(relaxed = true)
        val sAnime = SAnime.create().apply {
            url = "https://example.com/anime/1"
            title = "Example Anime"
        }
        val sEpisode = SEpisode.create().apply {
            url = "https://example.com/anime/1/episode/2"
            name = "Episode 2"
        }
        val anime = mockk<Anime>()
        every { anime.id } returns 1L
        val networkToLocalAnime = mockk<NetworkToLocalAnime>()
        val getEpisodeByUrlAndAnimeId = mockk<GetEpisodeByUrlAndAnimeId>()
        val getAnimeByUrlAndSourceId = mockk<GetAnimeByUrlAndSourceId>()
        val updateAnimeFromRemote = mockk<UpdateAnimeFromRemote>()

        every { sourceManager.getAll() } returns listOf(source)
        every { source.getUriType(any()) } returns UriType.Episode
        coEvery { source.getAnime(any()) } returns sAnime
        coEvery { source.getEpisode(any()) } returns sEpisode
        coEvery { getAnimeByUrlAndSourceId.await(any(), any()) } returns null
        coEvery { networkToLocalAnime.await(any()) } returns anime
        coEvery { getEpisodeByUrlAndAnimeId.await(any(), any()) } returns null
        coEvery { updateAnimeFromRemote.awaitEpisodesUpdate(anime, fetchEpisodes = true) } returns
            Result.failure(IllegalStateException("episode refresh failed"))

        val model = DeepLinkAnimeScreenModel(
            query = "https://example.com/anime/1/episode/2",
            sourceManager = sourceManager,
            networkToLocalAnime = networkToLocalAnime,
            getEpisodeByUrlAndAnimeId = getEpisodeByUrlAndAnimeId,
            getAnimeByUrlAndSourceId = getAnimeByUrlAndSourceId,
            updateAnimeFromRemote = updateAnimeFromRemote,
        )

        withTimeout(3000) {
            while (model.state.value is DeepLinkAnimeScreenModel.State.Loading) delay(10)
        }
        model.state.value shouldBe DeepLinkAnimeScreenModel.State.Result(anime)
    }
}
