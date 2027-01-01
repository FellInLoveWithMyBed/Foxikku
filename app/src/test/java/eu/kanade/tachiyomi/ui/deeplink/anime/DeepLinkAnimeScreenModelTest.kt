package eu.kanade.tachiyomi.ui.deeplink.anime

import io.kotest.matchers.shouldBe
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
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
}
