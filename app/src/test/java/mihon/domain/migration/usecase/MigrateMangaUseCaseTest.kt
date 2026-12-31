package mihon.domain.migration.usecase

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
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
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.io.IOException

/** Ranger round 10: the migration use case maps each result to the right MigrationOutcome. */
class MigrateMangaUseCaseTest {

    private val sourceManager = mockk<MangaSourceManager>()
    private val targetSource = mockk<MangaSource>()
    private val updateManga = mockk<UpdateManga>(relaxed = true)

    private val useCase = MigrateMangaUseCase(
        sourceManager = sourceManager,
        trackerManager = mockk(relaxed = true),
        downloadManager = mockk(relaxed = true),
        updateManga = updateManga,
        syncChaptersWithSource = mockk(relaxed = true),
        getChaptersByMangaId = mockk(relaxed = true),
        updateChapter = mockk(relaxed = true),
        getCategories = mockk(relaxed = true),
        setMangaCategories = mockk(relaxed = true),
        getTracks = mockk(relaxed = true),
        insertTrack = mockk(relaxed = true),
        coverCache = mockk(relaxed = true),
        sourcePreferences = mockk(relaxed = true),
    )

    private val current = Manga.create().copy(id = 1L, source = 10L, title = "Old title")
    private val target = Manga.create().copy(id = 2L, source = 20L, title = "New title")
    private val flags = emptySet<MigrationFlag>()

    @Test
    fun `success path returns Success and the Boolean call returns true`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { targetSource.getMangaUpdate(any(), any(), any(), any()) } returns mangaUpdate()

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe MigrationOutcome.Success
        useCase(current, target, replace = false, presetFlags = flags) shouldBe true

        coVerify(exactly = 2) { updateManga.await(any()) }
    }

    @Test
    fun `missing target source maps to SOURCE_NOT_INSTALLED`() = runBlocking<Unit> {
        every { sourceManager.get(target.source) } returns null

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_NOT_INSTALLED)
        useCase(current, target, replace = false, presetFlags = flags) shouldBe false

        coVerify(exactly = 0) { updateManga.await(any()) }
    }

    @Test
    fun `source fetch error maps to SOURCE_FETCH_FAILED and writes nothing`() = runBlocking<Unit> {
        stubTargetSource()
        val error = IOException("network down")
        coEvery { targetSource.getMangaUpdate(any(), any(), any(), any()) } throws error

        useCase.migrate(current, target, replace = false, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.SOURCE_FETCH_FAILED, error)

        coVerify(exactly = 0) { updateManga.await(any()) }
    }

    @Test
    fun `cancellation during fetch is rethrown and not mapped to a failure reason`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { targetSource.getMangaUpdate(any(), any(), any(), any()) } throws
            CancellationException("stopped")

        shouldThrow<CancellationException> {
            useCase.migrate(current, target, replace = false, presetFlags = flags)
        }
    }

    @Test
    fun `write error maps to WRITE_FAILED`() = runBlocking<Unit> {
        stubTargetSource()
        coEvery { targetSource.getMangaUpdate(any(), any(), any(), any()) } returns mangaUpdate()
        val error = IllegalStateException("disk full")
        coEvery { updateManga.await(any()) } throws error

        useCase.migrate(current, target, replace = true, presetFlags = flags) shouldBe
            MigrationOutcome.Failure(MigrationOutcome.FailureReason.WRITE_FAILED, error)
    }

    private fun stubTargetSource() {
        every { sourceManager.get(target.source) } returns targetSource
        every { sourceManager.get(current.source) } returns null
    }

    private fun mangaUpdate() = SMangaUpdate(
        manga = SManga.create(),
        chapters = listOf(SChapter.create()),
    )
}
