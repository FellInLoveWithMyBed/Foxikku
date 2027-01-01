package eu.kanade.tachiyomi.data.backup.restore.restorers

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

class RestoredDateAddedTest {

    @Test
    fun `restoring a season never uses its backup database parent id`() {
        restoredTopLevelParentId(100L, 42L) shouldBe 42L
        restoredTopLevelParentId(100L, null) shouldBe null
        restoredTopLevelParentId(null, 42L) shouldBe null
    }

    @Test
    fun `manga date added stays when either side is in the library`() {
        restoredDateAdded(manga(favorite = false, dateAdded = 0), manga(favorite = true, dateAdded = 42_000)) shouldBe
            42_000L
        restoredDateAdded(manga(favorite = true, dateAdded = 42_000), manga(favorite = false, dateAdded = 0)) shouldBe
            42_000L
        restoredDateAdded(
            manga(favorite = true, dateAdded = 42_000),
            manga(favorite = true, dateAdded = 7_000),
        ) shouldBe
            42_000L
        restoredDateAdded(manga(favorite = false, dateAdded = 0), manga(favorite = false, dateAdded = 0)) shouldBe 0L
    }

    @Test
    fun `anime date added stays when either side is in the library`() {
        restoredDateAdded(anime(favorite = false, dateAdded = 0), anime(favorite = true, dateAdded = 42_000)) shouldBe
            42_000L
        restoredDateAdded(anime(favorite = true, dateAdded = 42_000), anime(favorite = false, dateAdded = 0)) shouldBe
            42_000L
        restoredDateAdded(
            anime(favorite = true, dateAdded = 42_000),
            anime(favorite = true, dateAdded = 7_000),
        ) shouldBe
            42_000L
        restoredDateAdded(anime(favorite = false, dateAdded = 0), anime(favorite = false, dateAdded = 0)) shouldBe 0L
    }

    private fun manga(favorite: Boolean, dateAdded: Long) = Manga.create().copy(
        favorite = favorite,
        dateAdded = dateAdded,
    )

    private fun anime(favorite: Boolean, dateAdded: Long) = Anime.create().copy(
        favorite = favorite,
        dateAdded = dateAdded,
    )
}
