package tachiyomi.data.entries.manga

import eu.kanade.tachiyomi.source.model.UpdateStrategy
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

    @Test
    fun `mapper reads the custom columns of the same query row`() {
        val manga = MangaMapper.mapManga(
            id = 7L,
            source = 100L,
            url = "url",
            artist = "Source artist",
            author = "Source author",
            description = "Source description",
            genre = listOf("Drama"),
            title = "Source title",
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
            customTitle = "Edited title",
            customAuthor = "Edited author",
            customArtist = "Edited artist",
            customThumbnailUrl = "edited.jpg",
            customDescription = "Edited description",
            customGenre = "[\"Action\",\"Comedy\"]",
            customStatus = 2L,
        )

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
    fun `mapper ignores an invalid custom genre and keeps the source genre`() {
        val manga = mapManga(customTitle = "Only title", customGenre = "not json")

        manga.title shouldBe "Only title"
        manga.genre shouldBe listOf("Drama")
    }

    @Test
    fun `library mapper passes the custom columns of the view row`() {
        val library = MangaMapper.mapLibraryManga(
            id = 7L,
            source = 100L,
            url = "url",
            artist = "Source artist",
            author = "Source author",
            description = "Source description",
            genre = listOf("Drama"),
            title = "Source title",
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
            totalCount = 12L,
            readCount = 4.0,
            latestUpload = 500L,
            chapterFetchedAt = 600L,
            lastRead = 700L,
            bookmarkCount = 2.0,
            category = 3L,
            customTitle = "Edited title",
            customStatus = 2L,
        )

        library.manga.title shouldBe "Edited title"
        library.manga.status shouldBe 2L
        library.manga.ogTitle shouldBe "Source title"
        library.category shouldBe 3L
        library.totalChapters shouldBe 12L
        library.readCount shouldBe 4L
        library.latestUpload shouldBe 500L
        library.chapterFetchedAt shouldBe 600L
        library.lastRead shouldBe 700L
        library.bookmarkCount shouldBe 2L
    }

    private fun mapManga(
        customTitle: String? = null,
        customGenre: String? = null,
    ) = MangaMapper.mapManga(
        id = 7L,
        source = 100L,
        url = "url",
        artist = "Source artist",
        author = "Source author",
        description = "Source description",
        genre = listOf("Drama"),
        title = "Source title",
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
        customTitle = customTitle,
        customGenre = customGenre,
    )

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
