package tachiyomi.data.items

import androidx.paging.PagingSource
import app.cash.sqldelight.ExecutableQuery
import app.cash.sqldelight.Query
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadProvider
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadProvider
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.SChapter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.data.items.chapter.ChapterRepositoryImpl
import tachiyomi.data.items.episode.EpisodeRepositoryImpl
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.ShouldUpdateDbChapter
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.items.chapter.repository.ChapterRepository
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.ShouldUpdateDbEpisode
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.items.episode.repository.EpisodeRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.mi.data.AnimeDatabase

/**
 * Ranger round 8 M1 and L1: a failed chapter/episode save must be reported to the sync, must not
 * delete the old rows, and must not move the next update date. Episode sync must save the upload
 * date set by prepareNewEpisode.
 */
class SyncWriteFailureTest {

    // region repositories

    @Test
    fun `chapter insert failure is thrown and cancellation stays cancellation`() = runBlocking {
        val failure = IllegalStateException("disk full")
        shouldThrow<IllegalStateException> {
            ChapterRepositoryImpl(FailingMangaHandler(failure)).addAllChapters(listOf(chapter(id = -1L)))
        }

        val cancel = CancellationException("stopped")
        shouldThrow<CancellationException> {
            ChapterRepositoryImpl(FailingMangaHandler(cancel)).addAllChapters(listOf(chapter(id = -1L)))
        }
    }

    @Test
    fun `episode insert failure is thrown and cancellation stays cancellation`() = runBlocking {
        val failure = IllegalStateException("disk full")
        shouldThrow<IllegalStateException> {
            EpisodeRepositoryImpl(FailingAnimeHandler(failure)).addAllEpisodes(listOf(episode(id = -1L)))
        }

        val cancel = CancellationException("stopped")
        shouldThrow<CancellationException> {
            EpisodeRepositoryImpl(FailingAnimeHandler(cancel)).addAllEpisodes(listOf(episode(id = -1L)))
        }
    }

    // endregion

    // region chapter sync

    @Test
    fun `failed chapter insert keeps the old rows and does not move the next update date`() = runBlocking {
        val old = chapter(id = 10L, url = "old-url", read = true, bookmark = true)
        val repository = FakeChapterRepository(listOf(old))
        repository.addError = IllegalStateException("disk full")
        val updateManga = mockk<UpdateManga>(relaxed = true)

        shouldThrow<IllegalStateException> {
            chapterSync(
                repository,
                updateManga,
            ).await(listOf(sChapter("new-url")), manga, mockk<MangaSource>(relaxed = true))
        }

        repository.calls shouldBe listOf("add")
        repository.stored shouldBe listOf(old)
        coVerify(exactly = 0) { updateManga.awaitUpdateFetchInterval(any(), any(), any()) }
        coVerify(exactly = 0) { updateManga.awaitUpdateLastUpdate(any()) }
    }

    @Test
    fun `chapter sync inserts the new rows before it deletes the old ones`() = runBlocking {
        val old = chapter(id = 10L, url = "old-url", chapterNumber = 1.0)
        val repository = FakeChapterRepository(listOf(old))
        val updateManga = mockk<UpdateManga>(relaxed = true)

        chapterSync(repository, updateManga).await(
            listOf(sChapter("new-url", number = 2f)),
            manga,
            mockk<MangaSource>(relaxed = true),
        )

        repository.calls shouldBe listOf("add", "remove")
        repository.stored.map { it.url } shouldBe listOf("new-url")
        coVerify { updateManga.awaitUpdateFetchInterval(manga, any(), any()) }
        coVerify { updateManga.awaitUpdateLastUpdate(1L) }
    }

    @Test
    fun `failed chapter metadata update is reported and does not move the next update date`() = runBlocking {
        val old = chapter(id = 10L, url = "same-url", name = "Old name", chapterNumber = 1.0)
        val repository = FakeChapterRepository(listOf(old))
        repository.updateError = IllegalStateException("disk full")
        val updateManga = mockk<UpdateManga>(relaxed = true)

        shouldThrow<IllegalStateException> {
            chapterSync(repository, updateManga).await(
                listOf(sChapter("same-url", name = "New name", number = 1f)),
                manga,
                mockk<MangaSource>(relaxed = true),
            )
        }

        repository.calls shouldBe listOf("update")
        coVerify(exactly = 0) { updateManga.awaitUpdateFetchInterval(any(), any(), any()) }
        coVerify(exactly = 0) { updateManga.awaitUpdateLastUpdate(any()) }
    }

    // endregion

    // region episode sync

    @Test
    fun `failed episode insert keeps the old rows and does not move the next update date`() = runBlocking {
        val old = episode(id = 10L, url = "old-url", seen = true, bookmark = true)
        val repository = FakeEpisodeRepository(listOf(old))
        repository.addError = IllegalStateException("disk full")
        val updateAnime = mockk<UpdateAnime>(relaxed = true)

        shouldThrow<IllegalStateException> {
            episodeSync(repository, updateAnime).await(
                listOf(sEpisode("new-url")),
                anime,
                mockk<AnimeSource>(relaxed = true),
            )
        }

        repository.calls shouldBe listOf("add")
        repository.stored shouldBe listOf(old)
        coVerify(exactly = 0) { updateAnime.awaitUpdateFetchInterval(any(), any(), any()) }
        coVerify(exactly = 0) { updateAnime.awaitUpdateLastUpdate(any()) }
    }

    @Test
    fun `episode sync inserts the new rows before it deletes the old ones`() = runBlocking {
        val old = episode(id = 10L, url = "old-url", episodeNumber = 1.0)
        val repository = FakeEpisodeRepository(listOf(old))
        val updateAnime = mockk<UpdateAnime>(relaxed = true)

        episodeSync(repository, updateAnime).await(
            listOf(sEpisode("new-url", number = 2f)),
            anime,
            mockk<AnimeSource>(relaxed = true),
        )

        repository.calls shouldBe listOf("add", "remove")
        repository.stored.map { it.url } shouldBe listOf("new-url")
        coVerify { updateAnime.awaitUpdateFetchInterval(anime, any(), any()) }
        coVerify { updateAnime.awaitUpdateLastUpdate(1L) }
    }

    @Test
    fun `failed episode metadata update is reported and does not move the next update date`() = runBlocking {
        val old = episode(id = 10L, url = "same-url", name = "Old name", episodeNumber = 1.0)
        val repository = FakeEpisodeRepository(listOf(old))
        repository.updateError = IllegalStateException("disk full")
        val updateAnime = mockk<UpdateAnime>(relaxed = true)

        shouldThrow<IllegalStateException> {
            episodeSync(repository, updateAnime).await(
                listOf(sEpisode("same-url", name = "New name", number = 1f)),
                anime,
                mockk<AnimeSource>(relaxed = true),
            )
        }

        repository.calls shouldBe listOf("update")
        coVerify(exactly = 0) { updateAnime.awaitUpdateFetchInterval(any(), any(), any()) }
        coVerify(exactly = 0) { updateAnime.awaitUpdateLastUpdate(any()) }
    }

    @Test
    fun `episode sync saves the upload date set by prepareNewEpisode`() = runBlocking {
        val old = episode(id = 10L, url = "same-url", dateUpload = 5L, episodeNumber = 1.0)
        val repository = FakeEpisodeRepository(listOf(old))
        val updateAnime = mockk<UpdateAnime>(relaxed = true)
        val source = mockk<AnimeHttpSource>(relaxed = true)
        every { source.prepareNewEpisode(any(), any()) } answers {
            firstArg<SEpisode>().date_upload = 777L
        }

        episodeSync(repository, updateAnime).await(
            listOf(sEpisode("same-url", dateUpload = 5L, number = 1f)),
            anime,
            source,
        )

        repository.updated.single().dateUpload shouldBe 777L
        repository.stored.single().dateUpload shouldBe 777L
    }

    // endregion

    // region fixtures

    private val manga = Manga.create().copy(id = 1L, url = "manga-url", title = "Manga", source = 1L, favorite = true)

    private val anime = Anime.create().copy(id = 1L, url = "anime-url", title = "Anime", source = 1L, favorite = true)

    private fun chapterSync(
        repository: ChapterRepository,
        updateManga: UpdateManga,
    ): SyncChaptersWithSource {
        val getExcludedScanlators = mockk<GetExcludedScanlators>()
        coEvery { getExcludedScanlators.await(any()) } returns emptySet()
        return SyncChaptersWithSource(
            downloadManager = mockk<MangaDownloadManager>(relaxed = true),
            downloadProvider = mockk<MangaDownloadProvider>(relaxed = true),
            chapterRepository = repository,
            shouldUpdateDbChapter = ShouldUpdateDbChapter(),
            updateManga = updateManga,
            updateChapter = UpdateChapter(repository),
            getChaptersByMangaId = GetChaptersByMangaId(repository),
            getExcludedScanlators = getExcludedScanlators,
            libraryPreferences = LibraryPreferences(FakePreferenceStore()),
        )
    }

    private fun episodeSync(
        repository: EpisodeRepository,
        updateAnime: UpdateAnime,
    ): SyncEpisodesWithSource {
        return SyncEpisodesWithSource(
            downloadManager = mockk<AnimeDownloadManager>(relaxed = true),
            downloadProvider = mockk<AnimeDownloadProvider>(relaxed = true),
            episodeRepository = repository,
            shouldUpdateDbEpisode = ShouldUpdateDbEpisode(),
            updateAnime = updateAnime,
            updateEpisode = UpdateEpisode(repository),
            getEpisodesByAnimeId = GetEpisodesByAnimeId(repository),
            libraryPreferences = LibraryPreferences(FakePreferenceStore()),
        )
    }

    private fun chapter(
        id: Long = 10L,
        url: String = "url",
        name: String = "Chapter",
        chapterNumber: Double = 1.0,
        read: Boolean = false,
        bookmark: Boolean = false,
    ) = Chapter.create().copy(
        id = id,
        mangaId = 1L,
        url = url,
        name = name,
        chapterNumber = chapterNumber,
        read = read,
        bookmark = bookmark,
    )

    private fun episode(
        id: Long = 10L,
        url: String = "url",
        name: String = "Episode",
        episodeNumber: Double = 1.0,
        dateUpload: Long = 0L,
        seen: Boolean = false,
        bookmark: Boolean = false,
    ) = Episode.create().copy(
        id = id,
        animeId = 1L,
        url = url,
        name = name,
        episodeNumber = episodeNumber,
        dateUpload = dateUpload,
        seen = seen,
        bookmark = bookmark,
    )

    private fun sChapter(
        url: String,
        name: String = "Chapter",
        number: Float = 1f,
    ) = SChapter.create().apply {
        this.url = url
        this.name = name
        chapter_number = number
        date_upload = 1L
    }

    private fun sEpisode(
        url: String,
        name: String = "Episode",
        number: Float = 1f,
        dateUpload: Long = 1L,
    ) = SEpisode.create().apply {
        this.url = url
        this.name = name
        episode_number = number
        date_upload = dateUpload
    }

    private class FakeChapterRepository(
        chapters: List<Chapter> = emptyList(),
    ) : ChapterRepository {
        val stored = chapters.toMutableList()
        val calls = mutableListOf<String>()
        var addError: Throwable? = null
        var updateError: Throwable? = null

        override suspend fun addAllChapters(chapters: List<Chapter>): List<Chapter> {
            calls += "add"
            addError?.let { throw it }
            val added = chapters.mapIndexed { index, chapter -> chapter.copy(id = 100L + index) }
            stored += added
            return added
        }

        override suspend fun updateChapter(chapterUpdate: ChapterUpdate) {
            calls += "updateOne"
        }

        override suspend fun updateAllChapters(chapterUpdates: List<ChapterUpdate>) {
            calls += "update"
            updateError?.let { throw it }
            stored.replaceAll { chapter ->
                val update = chapterUpdates.find { it.id == chapter.id }
                if (update == null) {
                    chapter
                } else {
                    chapter.copy(
                        name = update.name ?: chapter.name,
                        dateUpload = update.dateUpload ?: chapter.dateUpload,
                    )
                }
            }
        }

        override suspend fun updateChapterProgress(chapterId: Long, read: Boolean?, lastPageRead: Long) = Unit

        override suspend fun removeChaptersWithIds(chapterIds: List<Long>) {
            calls += "remove"
            stored.removeAll { it.id in chapterIds }
        }

        override suspend fun getChapterByMangaId(mangaId: Long, applyScanlatorFilter: Boolean): List<Chapter> {
            return stored.filter { it.mangaId == mangaId }
        }

        override suspend fun getScanlatorsByMangaId(mangaId: Long): List<String> = emptyList()

        override fun getScanlatorsByMangaIdAsFlow(mangaId: Long): Flow<List<String>> = error("not used")

        override suspend fun getBookmarkedChaptersByMangaId(mangaId: Long): List<Chapter> = emptyList()

        override suspend fun getChapterById(id: Long): Chapter? = stored.find { it.id == id }

        override suspend fun getChapterByMangaIdAsFlow(
            mangaId: Long,
            applyScanlatorFilter: Boolean,
        ): Flow<List<Chapter>> = error("not used")

        override suspend fun getChapterByUrlAndMangaId(url: String, mangaId: Long): Chapter? {
            return stored.find { it.mangaId == mangaId && it.url == url }
        }
    }

    private class FakeEpisodeRepository(
        episodes: List<Episode> = emptyList(),
    ) : EpisodeRepository {
        val stored = episodes.toMutableList()
        val updated = mutableListOf<EpisodeUpdate>()
        val calls = mutableListOf<String>()
        var addError: Throwable? = null
        var updateError: Throwable? = null

        override suspend fun addAllEpisodes(episodes: List<Episode>): List<Episode> {
            calls += "add"
            addError?.let { throw it }
            val added = episodes.mapIndexed { index, episode -> episode.copy(id = 100L + index) }
            stored += added
            return added
        }

        override suspend fun updateEpisode(episodeUpdate: EpisodeUpdate) {
            calls += "updateOne"
        }

        override suspend fun updateAllEpisodes(episodeUpdates: List<EpisodeUpdate>) {
            calls += "update"
            updateError?.let { throw it }
            updated += episodeUpdates
            stored.replaceAll { episode ->
                val update = episodeUpdates.find { it.id == episode.id }
                if (update == null) {
                    episode
                } else {
                    episode.copy(
                        name = update.name ?: episode.name,
                        dateUpload = update.dateUpload ?: episode.dateUpload,
                    )
                }
            }
        }

        override suspend fun updateEpisodeProgress(
            episodeId: Long,
            seen: Boolean?,
            lastSecondSeen: Long,
            totalSeconds: Long,
        ) = Unit

        override suspend fun removeEpisodesWithIds(episodeIds: List<Long>) {
            calls += "remove"
            stored.removeAll { it.id in episodeIds }
        }

        override suspend fun getEpisodeByAnimeId(animeId: Long): List<Episode> {
            return stored.filter { it.animeId == animeId }
        }

        override suspend fun getBookmarkedEpisodesByAnimeId(animeId: Long): List<Episode> = emptyList()

        override suspend fun getEpisodeById(id: Long): Episode? = stored.find { it.id == id }

        override suspend fun getEpisodeByAnimeIdAsFlow(animeId: Long): Flow<List<Episode>> = error("not used")

        override suspend fun getEpisodeByUrlAndAnimeId(url: String, animeId: Long): Episode? {
            return stored.find { it.animeId == animeId && it.url == url }
        }
    }

    private class FailingMangaHandler(private val error: Throwable) : MangaDatabaseHandler {
        override suspend fun <T> await(inTransaction: Boolean, block: suspend Database.() -> T): T = throw error

        override suspend fun <T : Any> awaitList(
            inTransaction: Boolean,
            block: suspend Database.() -> Query<T>,
        ): List<T> = error("not used")

        override suspend fun <T : Any> awaitOne(inTransaction: Boolean, block: suspend Database.() -> Query<T>): T =
            error("not used")

        override suspend fun <T : Any> awaitOneExecutable(
            inTransaction: Boolean,
            block: suspend Database.() -> ExecutableQuery<T>,
        ): T = error("not used")

        override suspend fun <T : Any> awaitOneOrNull(
            inTransaction: Boolean,
            block: suspend Database.() -> Query<T>,
        ): T? = error("not used")

        override suspend fun <T : Any> awaitOneOrNullExecutable(
            inTransaction: Boolean,
            block: suspend Database.() -> ExecutableQuery<T>,
        ): T? = error("not used")

        override fun <T : Any> subscribeToList(block: Database.() -> Query<T>): Flow<List<T>> = error("not used")

        override fun <T : Any> subscribeToOne(block: Database.() -> Query<T>): Flow<T> = error("not used")

        override fun <T : Any> subscribeToOneOrNull(block: Database.() -> Query<T>): Flow<T?> = error("not used")

        override fun <T : Any> subscribeToPagingSource(
            countQuery: Database.() -> Query<Long>,
            queryProvider: Database.(Long, Long) -> Query<T>,
        ): PagingSource<Long, T> = error("not used")
    }

    private class FailingAnimeHandler(private val error: Throwable) : AnimeDatabaseHandler {
        override suspend fun <T> await(inTransaction: Boolean, block: suspend AnimeDatabase.() -> T): T = throw error

        override suspend fun <T : Any> awaitList(
            inTransaction: Boolean,
            block: suspend AnimeDatabase.() -> Query<T>,
        ): List<T> = error("not used")

        override suspend fun <T : Any> awaitOne(
            inTransaction: Boolean,
            block: suspend AnimeDatabase.() -> Query<T>,
        ): T = error("not used")

        override suspend fun <T : Any> awaitOneExecutable(
            inTransaction: Boolean,
            block: suspend AnimeDatabase.() -> ExecutableQuery<T>,
        ): T = error("not used")

        override suspend fun <T : Any> awaitOneOrNull(
            inTransaction: Boolean,
            block: suspend AnimeDatabase.() -> Query<T>,
        ): T? = error("not used")

        override suspend fun <T : Any> awaitOneOrNullExecutable(
            inTransaction: Boolean,
            block: suspend AnimeDatabase.() -> ExecutableQuery<T>,
        ): T? = error("not used")

        override fun <T : Any> subscribeToList(block: AnimeDatabase.() -> Query<T>): Flow<List<T>> = error("not used")

        override fun <T : Any> subscribeToOne(block: AnimeDatabase.() -> Query<T>): Flow<T> = error("not used")

        override fun <T : Any> subscribeToOneOrNull(block: AnimeDatabase.() -> Query<T>): Flow<T?> = error("not used")

        override fun <T : Any> subscribeToPagingSource(
            countQuery: AnimeDatabase.() -> Query<Long>,
            queryProvider: AnimeDatabase.(Long, Long) -> Query<T>,
        ): PagingSource<Long, T> = error("not used")
    }

    // endregion
}
