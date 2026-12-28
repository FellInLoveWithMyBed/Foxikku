package tachiyomi.data.entries.manga

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga

class MangaMapperCustomInfoTest {

    @Test
    fun `edited values win over the source values and the og values keep the source`() {
        val customInfo = CustomMangaInfo(
            id = 1L,
            title = "Edited title",
            author = "Edited author",
            artist = "Edited artist",
            thumbnailUrl = "edited.jpg",
            description = "Edited description",
            genre = listOf("Action", "Comedy"),
            status = 2L,
        )

        val manga = sourceManga().applyCustomMangaInfo(customInfo)

        manga.title shouldBe "Edited title"
        manga.author shouldBe "Edited author"
        manga.artist shouldBe "Edited artist"
        manga.thumbnailUrl shouldBe "edited.jpg"
        manga.description shouldBe "Edited description"
        manga.genre shouldBe listOf("Action", "Comedy")
        manga.status shouldBe 2L
        manga.ogTitle shouldBe "Source title"
        manga.ogAuthor shouldBe "Source author"
        manga.ogArtist shouldBe "Source artist"
        manga.ogThumbnailUrl shouldBe "source.jpg"
        manga.ogDescription shouldBe "Source description"
        manga.ogGenre shouldBe listOf("Drama")
        manga.ogStatus shouldBe 1L
    }

    @Test
    fun `fields without an edit keep the source value`() {
        val manga = sourceManga().applyCustomMangaInfo(CustomMangaInfo(id = 1L, title = "Only title"))

        manga.title shouldBe "Only title"
        manga.author shouldBe "Source author"
        manga.artist shouldBe "Source artist"
        manga.thumbnailUrl shouldBe "source.jpg"
        manga.description shouldBe "Source description"
        manga.genre shouldBe listOf("Drama")
        manga.status shouldBe 1L
    }

    @Test
    fun `without custom info the manga is unchanged`() {
        val source = sourceManga()

        source.applyCustomMangaInfo(null) shouldBe source
    }

    private fun sourceManga() = Manga.create().copy(
        id = 1L,
        source = 100L,
        url = "url",
        title = "Source title",
        author = "Source author",
        artist = "Source artist",
        description = "Source description",
        genre = listOf("Drama"),
        status = 1L,
        thumbnailUrl = "source.jpg",
        ogTitle = "Source title",
        ogAuthor = "Source author",
        ogArtist = "Source artist",
        ogDescription = "Source description",
        ogGenre = listOf("Drama"),
        ogStatus = 1L,
        ogThumbnailUrl = "source.jpg",
    )
}
