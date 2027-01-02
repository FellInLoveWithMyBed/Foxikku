package eu.kanade.domain.entries.manga.interactor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MergedMangaReference

// FOX --> Ranger round 17 finding 2: merging from a child of a merge must not add it twice
class SmartSearchMergePlanTest {

    private fun manga(id: Long, source: Long = 42) = Manga.create().copy(
        id = id,
        source = source,
        url = "/manga/$id",
        title = "Manga $id",
    )

    private fun reference(
        manga: Manga,
        mergeId: Long,
        info: Boolean = false,
        marker: Boolean = false,
    ) = MergedMangaReference(
        id = -1,
        isInfoManga = info,
        getChapterUpdates = !marker,
        chapterSortMode = 0,
        chapterPriority = if (marker) -1 else 0,
        downloadChapters = !marker,
        mergeId = mergeId,
        mergeUrl = "/manga/$mergeId",
        mangaId = if (marker) mergeId else manga.id,
        mangaUrl = if (marker) "/manga/$mergeId" else manga.url,
        mangaSourceId = if (marker) 6969 else manga.source,
    )

    @Test
    fun `an entry already in the merge is not added a second time`() {
        val merged = manga(id = 10, source = 6969)
        val first = manga(id = 1)
        val second = manga(id = 2)
        val existing = listOf(
            reference(first, mergeId = 10, info = true),
            reference(second, mergeId = 10),
            reference(merged, mergeId = 10, marker = true),
        )

        planMergedReferences(existing, merged, listOf(first), infoMangaId = null) shouldBe emptyList()
        planMergedReferences(existing, merged, listOf(first, second), infoMangaId = null) shouldBe emptyList()
    }

    @Test
    fun `merging from a child adds only the new entry to the existing merge`() {
        val merged = manga(id = 10, source = 6969)
        val child = manga(id = 1)
        val duplicate = manga(id = 3)
        val existing = listOf(
            reference(child, mergeId = 10, info = true),
            reference(merged, mergeId = 10, marker = true),
        )

        val planned = planMergedReferences(existing, merged, listOf(child, duplicate), infoMangaId = child.id)

        planned.size shouldBe 1
        planned.single().mangaId shouldBe duplicate.id
        planned.single().mergeId shouldBe merged.id
        planned.single().isInfoManga shouldBe false
    }

    @Test
    fun `a new entry gets one reference and no extra marker row`() {
        val merged = manga(id = 10, source = 6969)
        val duplicate = manga(id = 3)
        val existing = listOf(
            reference(manga(id = 1), mergeId = 10, info = true),
            reference(merged, mergeId = 10, marker = true),
        )

        val planned = planMergedReferences(existing, merged, listOf(duplicate), infoMangaId = null)

        planned.size shouldBe 1
        planned.single().mangaSourceId shouldBe duplicate.source
    }

    @Test
    fun `a new merge adds both entries and one marker row`() {
        val merged = manga(id = 10, source = 6969)
        val original = manga(id = 1)
        val duplicate = manga(id = 2)

        val planned = planMergedReferences(
            existing = emptyList(),
            mergedManga = merged,
            mangas = listOf(original, duplicate),
            infoMangaId = original.id,
        )

        planned.size shouldBe 3
        planned.first { it.mangaId == original.id }.isInfoManga shouldBe true
        planned.first { it.mangaId == duplicate.id }.isInfoManga shouldBe false
        planned.single { it.mangaSourceId == 6969L }.chapterPriority shouldBe -1
    }
}
// FOX <--
