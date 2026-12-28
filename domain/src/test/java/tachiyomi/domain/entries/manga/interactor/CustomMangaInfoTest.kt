package tachiyomi.domain.entries.manga.interactor

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository

class CustomMangaInfoTest {

    @Test
    fun `set stores the edited values and get reads them back`(): Unit = runBlocking {
        val repository = FakeCustomMangaRepository()
        val getCustomMangaInfo = GetCustomMangaInfo(repository)
        val info = CustomMangaInfo(
            id = 3L,
            title = "Edited title",
            author = "Edited author",
            genre = listOf("Action", "Comedy"),
            status = 2L,
        )

        SetCustomMangaInfo(repository).set(info)

        getCustomMangaInfo.get(3L) shouldBe info
        getCustomMangaInfo.getAll() shouldBe listOf(info)
    }

    @Test
    fun `set with no values removes the entry`(): Unit = runBlocking {
        val repository = FakeCustomMangaRepository()
        val setCustomMangaInfo = SetCustomMangaInfo(repository)
        val getCustomMangaInfo = GetCustomMangaInfo(repository)

        setCustomMangaInfo.set(CustomMangaInfo(id = 3L, title = "Edited title"))
        setCustomMangaInfo.set(CustomMangaInfo(id = 3L))

        getCustomMangaInfo.get(3L) shouldBe null
        getCustomMangaInfo.getAll() shouldBe emptyList()
    }

    @Test
    fun `reset removes the edited values of one manga`(): Unit = runBlocking {
        val repository = FakeCustomMangaRepository()
        val setCustomMangaInfo = SetCustomMangaInfo(repository)
        val getCustomMangaInfo = GetCustomMangaInfo(repository)
        setCustomMangaInfo.set(CustomMangaInfo(id = 3L, title = "Edited title"))
        setCustomMangaInfo.set(CustomMangaInfo(id = 4L, title = "Other title"))

        ResetCustomMangaInfo(repository).reset(3L)

        getCustomMangaInfo.get(3L) shouldBe null
        getCustomMangaInfo.get(4L) shouldBe CustomMangaInfo(id = 4L, title = "Other title")
    }

    @Test
    fun `isEmpty is true only when no field is set`() {
        CustomMangaInfo(id = 1L).isEmpty shouldBe true
        CustomMangaInfo(id = 1L, title = "t").isEmpty shouldBe false
        CustomMangaInfo(id = 1L, author = "a").isEmpty shouldBe false
        CustomMangaInfo(id = 1L, artist = "a").isEmpty shouldBe false
        CustomMangaInfo(id = 1L, thumbnailUrl = "u").isEmpty shouldBe false
        CustomMangaInfo(id = 1L, description = "d").isEmpty shouldBe false
        CustomMangaInfo(id = 1L, genre = listOf("g")).isEmpty shouldBe false
        CustomMangaInfo(id = 1L, status = 1L).isEmpty shouldBe false
    }

    private class FakeCustomMangaRepository : CustomMangaRepository {
        private val entries = mutableMapOf<Long, CustomMangaInfo>()

        override fun getAll(): List<CustomMangaInfo> = entries.values.toList()

        override fun get(mangaId: Long): CustomMangaInfo? = entries[mangaId]

        override suspend fun set(mangaInfo: CustomMangaInfo) {
            if (mangaInfo.isEmpty) {
                entries.remove(mangaInfo.id)
            } else {
                entries[mangaInfo.id] = mangaInfo
            }
        }

        override suspend fun delete(mangaId: Long) {
            entries.remove(mangaId)
        }
    }
}
