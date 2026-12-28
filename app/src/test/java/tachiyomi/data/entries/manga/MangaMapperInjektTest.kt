package tachiyomi.data.entries.manga

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addSingleton

class MangaMapperInjektTest {

    @Test
    fun `mapManga reads custom info through the Injekt-wired repository`() {
        FakeCustomMangaRepository.entries[7L] = CustomMangaInfo(
            id = 7L,
            title = "Edited title",
            author = "Edited author",
            artist = "Edited artist",
            thumbnailUrl = "edited.jpg",
            description = "Edited description",
            genre = listOf("Action", "Comedy"),
            status = 2L,
        )
        Injekt.importModule(
            object : InjektModule {
                override fun InjektRegistrar.registerInjectables() {
                    addSingleton<CustomMangaRepository>(FakeCustomMangaRepository)
                }
            },
        )

        val edited = mapManga(id = 7L, sourceTitle = "Source title", sourceAuthor = "Source author")

        edited.title shouldBe "Edited title"
        edited.author shouldBe "Edited author"
        edited.artist shouldBe "Edited artist"
        edited.thumbnailUrl shouldBe "edited.jpg"
        edited.description shouldBe "Edited description"
        edited.genre shouldBe listOf("Action", "Comedy")
        edited.status shouldBe 2L
        edited.ogTitle shouldBe "Source title"
        edited.ogAuthor shouldBe "Source author"
        edited.ogArtist shouldBe "Source artist"
        edited.ogThumbnailUrl shouldBe "source.jpg"
        edited.ogDescription shouldBe "Source description"
        edited.ogGenre shouldBe listOf("Drama")
        edited.ogStatus shouldBe 1L

        val plain = mapManga(id = 8L, sourceTitle = "Plain title", sourceAuthor = "Plain author")

        plain.title shouldBe "Plain title"
        plain.author shouldBe "Plain author"
        plain.artist shouldBe "Source artist"
        plain.ogTitle shouldBe "Plain title"
    }

    private fun mapManga(id: Long, sourceTitle: String, sourceAuthor: String) = MangaMapper.mapManga(
        id = id,
        source = 1L,
        url = "manga-$id",
        artist = "Source artist",
        author = sourceAuthor,
        description = "Source description",
        genre = listOf("Drama"),
        title = sourceTitle,
        status = 1L,
        thumbnailUrl = "source.jpg",
        favorite = true,
        lastUpdate = null,
        nextUpdate = null,
        initialized = true,
        viewerFlags = 0L,
        chapterFlags = 0L,
        coverLastModified = 0L,
        dateAdded = 100L,
        updateStrategy = UpdateStrategy.ALWAYS_UPDATE,
        calculateInterval = 0L,
        lastModifiedAt = 0L,
        favoriteModifiedAt = null,
        version = 1L,
        isSyncing = 0L,
    )

    private object FakeCustomMangaRepository : CustomMangaRepository {
        val entries = mutableMapOf<Long, CustomMangaInfo>()

        override fun getAll(): List<CustomMangaInfo> = entries.values.toList()

        override fun get(mangaId: Long): CustomMangaInfo? = entries[mangaId]

        override suspend fun set(mangaInfo: CustomMangaInfo) {
            entries[mangaInfo.id] = mangaInfo
        }

        override suspend fun delete(mangaId: Long) {
            entries.remove(mangaId)
        }
    }
}
