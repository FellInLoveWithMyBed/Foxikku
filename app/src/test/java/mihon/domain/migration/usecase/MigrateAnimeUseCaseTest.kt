package mihon.domain.migration.usecase

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.tachiyomi.animesource.AnimeSource
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import mihon.domain.migration.model.MigrationFlag
import mihon.domain.migration.model.MigrationOutcome
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import mihon.domain.source.models.RemoteAnimeEpisodeUpdate
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.io.IOException

/** Ranger round 10: the migration use case maps each result to the right MigrationOutcome. */
class MigrateAnimeUseCaseTest {

    private val sourceManager = mockk<AnimeSourceManager>()
    private val targetSource = mockk<AnimeSource>()
    private val updateAnime = mockk<UpdateAnime>(relaxed = true)
    private val updateAnimeFromRemote = mockk<UpdateAnimeFromRemote>(relaxed = true)

    private val useCase = MigrateAnimeUseCase(
        sourceManager = sourceManager,
        trackerManager = mockk(relaxed = true),
        downloadManager = mockk(relaxed = true),
        updateAnime = updateAnime,
        updateAnimeFromRemote = updateAnimeFromRemote,
        getEpisodesByAnimeId = mockk(relaxed = true),
        updateEpisode = mockk(relaxed = true),
        getCategories = mockk(relaxed = true),
        setAnimeCategories = mockk(relaxed = true),
        getTracks = mockk(relaxed = true),
        insertTrack = mockk(relaxed = true),
        coverCache = mockk(relaxed = true),
        backgroundCache = mockk(relaxed = true),
        sourcePreferences = mockk(relaxed = true),
    )

    private val current = Anime.create().copy(id = 1L, source = 10L, title = "Old title")
    private val target = Anime.create().copy(id = 2L, source = 20L, title = "New title")
    private val flags = emptySet<MigrationFlag>()

    @Test
    fun `success path returns Success and the Boolean call returns true`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { updateAnimeFromRemote.awaitEpisodesUpdate(any(), any(), any(), any(), any(), any()) } returns
            Result.success(RemoteAnimeEpisodeUpdate(anime = target, newEpisodes = emptyList()))

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe MigrationOutcome.Success
        useCase(current, target, replace = false, presetFlags = flags) shouldBe true

        coVerify(exactly = 2) { updateAnime.await(any()) }
    }

    @Test
    fun `missing target source maps to SOURCE_NOT_INSTALLED`() = runBlocking<Unit> {
        every { sourceManager.get(target.source) } returns null

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_NOT_INSTALLED)
        useCase(current, target, replace = false, presetFlags = flags) shouldBe false

        coVerify(exactly = 0) { updateAnime.await(any()) }
    }

    @Test
    fun `source fetch error maps to SOURCE_FETCH_FAILED and writes nothing`() = runBlocking<Unit> {
        stubTargetSource()
        val error = IOException("network down")
        coEvery { updateAnimeFromRemote.awaitEpisodesUpdate(any(), any(), any(), any(), any(), any()) } returns
            Result.failure(error)

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_FETCH_FAILED, error)

        coVerify(exactly = 0) { updateAnime.await(any()) }
    }

    @Test
    fun `cancellation during fetch is rethrown and not mapped to a failure reason`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { updateAnimeFromRemote.awaitEpisodesUpdate(any(), any(), any(), any(), any(), any()) } throws
            CancellationException("stopped")

        shouldThrow<CancellationException> {
            useCase.migrate(current, target, replace = false, presetFlags = flags)
        }
    }

    @Test
    fun `write error maps to WRITE_FAILED`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { updateAnimeFromRemote.awaitEpisodesUpdate(any(), any(), any(), any(), any(), any()) } returns
            Result.success(RemoteAnimeEpisodeUpdate(anime = target, newEpisodes = emptyList()))
        val error = IllegalStateException("disk full")
        coEvery { updateAnime.await(any()) } throws error

        useCase.migrate(current, target, replace = true, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.WRITE_FAILED, error)
    }

    private fun stubTargetSource() {
        every { sourceManager.get(target.source) } returns targetSource
        every { sourceManager.get(current.source) } returns null
    }
}
