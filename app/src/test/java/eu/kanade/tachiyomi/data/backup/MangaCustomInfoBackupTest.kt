package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.create.creators.toBackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.restore.restorers.getCustomMangaInfo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga

class MangaCustomInfoBackupTest {

    @Test
    fun `backup keeps the source values in the usual fields and the edits in the custom fields`() {
        val edited = CustomMangaInfo(
            id = 1L,
            title = "Edited title",
            author = "Edited author",
            artist = "Edited artist",
            thumbnailUrl = "edited.jpg",
            description = "Edited description",
            genre = listOf("Action", "Comedy"),
            status = 2L,
        )

        val backup = sourceManga().toBackupManga(edited)

        backup.url shouldBe "url"
        backup.source shouldBe 100L
        backup.title shouldBe "Source title"
        backup.author shouldBe "Source author"
        backup.artist shouldBe "Source artist"
        backup.description shouldBe "Source description"
        backup.genre shouldBe listOf("Drama")
        backup.status shouldBe 1
        backup.thumbnailUrl shouldBe "source.jpg"
        backup.favorite shouldBe true
        backup.dateAdded shouldBe 123L
        backup.version shouldBe 7L
        backup.customTitle shouldBe "Edited title"
        backup.customAuthor shouldBe "Edited author"
        backup.customArtist shouldBe "Edited artist"
        backup.customThumbnailUrl shouldBe "edited.jpg"
        backup.customDescription shouldBe "Edited description"
        backup.customGenre shouldBe listOf("Action", "Comedy")
        backup.customStatus shouldBe 2
        backup.getCustomMangaInfo(1L) shouldBe edited
    }

    @Test
    fun `backup without custom info has no custom fields`() {
        val backup = sourceManga().toBackupManga(null)

        backup.title shouldBe "Source title"
        backup.author shouldBe "Source author"
        backup.genre shouldBe listOf("Drama")
        backup.customTitle shouldBe null
        backup.customAuthor shouldBe null
        backup.customArtist shouldBe null
        backup.customThumbnailUrl shouldBe null
        backup.customDescription shouldBe null
        backup.customGenre shouldBe null
        backup.customStatus shouldBe 0
        backup.getCustomMangaInfo(1L) shouldBe null
    }

    @Test
    fun `backup with a partial edit restores only the edited fields`() {
        val partial = CustomMangaInfo(id = 99L, title = "Only title", status = 2L)
        val backup = sourceManga().toBackupManga(partial.copy(id = 1L))

        backup.customAuthor shouldBe null
        backup.customGenre shouldBe null
        backup.getCustomMangaInfo(99L) shouldBe partial
    }

    @Test
    fun `restore reads the custom fields only when one is set`() {
        BackupManga(source = 1L, url = "url", customStatus = 3).getCustomMangaInfo(5L) shouldBe
            CustomMangaInfo(id = 5L, status = 3L)
        BackupManga(source = 1L, url = "url").getCustomMangaInfo(5L) shouldBe null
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
        favorite = true,
        dateAdded = 123L,
        version = 7L,
        ogTitle = "Source title",
        ogAuthor = "Source author",
        ogArtist = "Source artist",
        ogDescription = "Source description",
        ogGenre = listOf("Drama"),
        ogStatus = 1L,
        ogThumbnailUrl = "source.jpg",
    )
}
