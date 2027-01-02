package eu.kanade.tachiyomi.ui.entries

import eu.kanade.tachiyomi.ui.entries.anime.animeDownloadOwner
import eu.kanade.tachiyomi.ui.entries.manga.mangaDownloadOwner
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import eu.kanade.tachiyomi.ui.entries.anime.hasMergedDownloads as animeHasMergedDownloads
import eu.kanade.tachiyomi.ui.entries.manga.hasMergedDownloads as mangaHasMergedDownloads

// FOX --> Ranger round 17 finding 1: merged downloads live under the child entry
class MergedDownloadLookupTest {

    private fun manga(id: Long, source: Long, title: String) = Manga.create().copy(
        id = id,
        source = source,
        title = title,
    )

    private fun anime(id: Long, source: Long, title: String) = Anime.create().copy(
        id = id,
        source = source,
        title = title,
    )

    @Test
    fun `a merged manga chapter uses the title and source of its own entry`() {
        val merged = manga(id = 10, source = 6969, title = "Merged")
        val child = manga(id = 2, source = 42, title = "Child")
        val children = mapOf(child.id to child)

        mangaDownloadOwner(merged, children, chapterMangaId = 2) shouldBe child
        mangaDownloadOwner(merged, children, chapterMangaId = 3) shouldBe merged
    }

    @Test
    fun `a normal manga keeps its own title and source`() {
        val plain = manga(id = 1, source = 42, title = "Plain")
        mangaDownloadOwner(plain, emptyMap(), chapterMangaId = 1) shouldBe plain
    }

    @Test
    fun `hasDownloads on a merged manga counts the downloads of the children`() {
        val merged = manga(id = 10, source = 6969, title = "Merged")
        val first = manga(id = 1, source = 42, title = "First")
        val second = manga(id = 2, source = 43, title = "Second")
        val counts = mapOf(1L to 0, 2L to 3, 10L to 0)

        mangaHasMergedDownloads(merged, listOf(first, second)) { counts[it.id] ?: 0 } shouldBe true
        mangaHasMergedDownloads(merged, listOf(first)) { counts[it.id] ?: 0 } shouldBe false
    }

    @Test
    fun `hasDownloads on a normal manga uses its own downloads`() {
        val plain = manga(id = 1, source = 42, title = "Plain")
        mangaHasMergedDownloads(plain, emptyList()) { 2 } shouldBe true
        mangaHasMergedDownloads(plain, emptyList()) { 0 } shouldBe false
    }

    @Test
    fun `a merged anime episode uses the title and source of its own entry`() {
        val merged = anime(id = 10, source = 6969, title = "Merged")
        val child = anime(id = 2, source = 42, title = "Child")
        val children = mapOf(child.id to child)

        animeDownloadOwner(merged, children, episodeAnimeId = 2) shouldBe child
        animeDownloadOwner(merged, children, episodeAnimeId = 3) shouldBe merged
        animeDownloadOwner(child, emptyMap(), episodeAnimeId = 2) shouldBe child
    }

    @Test
    fun `hasDownloads on a merged anime counts the downloads of the children`() {
        val merged = anime(id = 10, source = 6969, title = "Merged")
        val first = anime(id = 1, source = 42, title = "First")
        val second = anime(id = 2, source = 43, title = "Second")
        val counts = mapOf(1L to 0, 2L to 3, 10L to 0)

        animeHasMergedDownloads(merged, listOf(first, second)) { counts[it.id] ?: 0 } shouldBe true
        animeHasMergedDownloads(merged, listOf(first)) { counts[it.id] ?: 0 } shouldBe false
    }
}
// FOX <--
