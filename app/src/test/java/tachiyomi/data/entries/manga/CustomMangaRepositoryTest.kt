package tachiyomi.data.entries.manga

import eu.kanade.tachiyomi.data.testutil.FakeMangaDatabaseHandler
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.domain.entries.manga.model.CustomMangaInfo

class CustomMangaRepositoryTest {

    private val queries = mockk<`data`.Custom_manga_infoQueries>(relaxed = true)

    private fun database(): Database {
        val database = mockk<Database>(relaxed = true)
        every { database.custom_manga_infoQueries } returns queries
        return database
    }

    @Test
    fun `set writes the edited fields with the genre as json and updates the cache`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        handler.subscribeToListFlow = emptyFlow()
        val repository = CustomMangaRepositoryImpl(handler, Json)
        val info = CustomMangaInfo(
            id = 1L,
            title = "Edited",
            author = "Author",
            genre = listOf("Action", "Comedy"),
            status = 2L,
        )

        repository.set(info)

        repository.get(1L) shouldBe info
        repository.getAll() shouldBe listOf(info)
        verify(exactly = 1) {
            queries.upsert(
                mangaId = 1L,
                title = "Edited",
                author = "Author",
                artist = null,
                thumbnailUrl = null,
                description = null,
                genre = "[\"Action\",\"Comedy\"]",
                status = 2L,
            )
        }
        verify(exactly = 0) { queries.deleteById(any()) }
    }

    @Test
    fun `set with no values deletes the row instead of upserting`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        handler.subscribeToListFlow = emptyFlow()
        val repository = CustomMangaRepositoryImpl(handler, Json)

        repository.set(CustomMangaInfo(id = 2L))

        repository.get(2L) shouldBe null
        verify(exactly = 1) { queries.deleteById(2L) }
        verify(exactly = 0) { queries.upsert(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `delete removes the row and the cache entry`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        handler.subscribeToListFlow = emptyFlow()
        val repository = CustomMangaRepositoryImpl(handler, Json)
        repository.set(CustomMangaInfo(id = 3L, title = "Edited"))

        repository.delete(3L)

        repository.get(3L) shouldBe null
        verify(exactly = 1) { queries.deleteById(3L) }
    }

    @Test
    fun `listener result fills the cache`(): Unit = runBlocking {
        val dbFlow = MutableSharedFlow<List<Any?>>(replay = 1, extraBufferCapacity = 1)
        val handler = FakeMangaDatabaseHandler(database())
        handler.subscribeToListFlow = dbFlow
        val repository = CustomMangaRepositoryImpl(handler, Json)

        dbFlow.emit(listOf(CustomMangaInfo(id = 7L, title = "From DB")))
        val loaded = withTimeout(2_000) {
            while (repository.get(7L) == null) delay(10)
            repository.get(7L)
        }

        loaded shouldBe CustomMangaInfo(id = 7L, title = "From DB")
    }
}
