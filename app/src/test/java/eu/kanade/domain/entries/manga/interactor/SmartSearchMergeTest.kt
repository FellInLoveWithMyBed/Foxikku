package eu.kanade.domain.entries.manga.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMergedIdByMangaId
import tachiyomi.domain.entries.manga.interactor.GetMergedReferencesById
import tachiyomi.domain.entries.manga.interactor.InsertMergedReference
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MergedMangaReference

// FOX --> Ranger round 18 finding 2: a child of a merge must not join a second merge
class SmartSearchMergeTest {

    private fun manga(id: Long, source: Long = 42) = Manga.create().copy(
        id = id,
        source = source,
        url = "/manga/$id",
        title = "Manga $id",
    )

    private fun reference(manga: Manga, mergeId: Long, info: Boolean = false, marker: Boolean = false) =
        MergedMangaReference(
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
    fun `merging a normal entry with a child of another merge uses the child merge`(): Unit = runBlocking {
        val original = manga(id = 1)
        val child = manga(id = 2)
        val merged = manga(id = 10, source = 6969)
        val getManga = mockk<GetManga>()
        val getMergedIdByMangaId = mockk<GetMergedIdByMangaId>()
        val getMergedReferencesById = mockk<GetMergedReferencesById>()
        val insertMergedReference = mockk<InsertMergedReference>()
        val networkToLocalManga = mockk<NetworkToLocalManga>()
        val getMangaCategories = mockk<GetMangaCategories>()
        val setMangaCategories = mockk<SetMangaCategories>()
        coEvery { getManga.await(original.id) } returns original
        coEvery { getMergedIdByMangaId.await(original.id) } returns null
        coEvery { getMergedIdByMangaId.await(child.id) } returns merged.id
        coEvery { getManga.await(merged.id) } returns merged
        coEvery { getMergedReferencesById.await(merged.id) } returns listOf(
            reference(child, mergeId = merged.id, info = true),
            reference(merged, mergeId = merged.id, marker = true),
        )
        val inserted = slot<List<MergedMangaReference>>()
        coEvery { insertMergedReference.awaitAll(capture(inserted)) } returns Unit
        val smartSearchMerge = SmartSearchMerge(
            getManga = getManga,
            getMergedIdByMangaId = getMergedIdByMangaId,
            getMergedReferencesById = getMergedReferencesById,
            insertMergedReference = insertMergedReference,
            networkToLocalManga = networkToLocalManga,
            getMangaCategories = getMangaCategories,
            setMangaCategories = setMangaCategories,
        )

        val result = smartSearchMerge.smartSearchMerge(child, original.id)

        result shouldBe merged
        inserted.captured.size shouldBe 1
        inserted.captured.single().mangaId shouldBe original.id
        inserted.captured.single().mergeId shouldBe merged.id
        inserted.captured.single().isInfoManga shouldBe false
        coVerify(exactly = 0) {
            insertMergedReference.awaitAll(match { it.any { ref -> ref.mangaId == child.id } })
        }
    }

    @Test
    fun `a child of another merge is not added to the original merge`(): Unit = runBlocking {
        val original = manga(id = 1)
        val child = manga(id = 2)
        val originalMerged = manga(id = 20, source = 6969)
        val childMerged = manga(id = 10, source = 6969)
        val getManga = mockk<GetManga>()
        val getMergedIdByMangaId = mockk<GetMergedIdByMangaId>()
        val getMergedReferencesById = mockk<GetMergedReferencesById>()
        val insertMergedReference = mockk<InsertMergedReference>()
        val networkToLocalManga = mockk<NetworkToLocalManga>()
        val getMangaCategories = mockk<GetMangaCategories>()
        val setMangaCategories = mockk<SetMangaCategories>()
        coEvery { getManga.await(original.id) } returns original
        coEvery { getMergedIdByMangaId.await(original.id) } returns originalMerged.id
        coEvery { getMergedIdByMangaId.await(child.id) } returns childMerged.id
        coEvery { getManga.await(originalMerged.id) } returns originalMerged
        coEvery { getManga.await(childMerged.id) } returns childMerged
        coEvery { getMergedReferencesById.await(originalMerged.id) } returns listOf(
            reference(original, mergeId = originalMerged.id, info = true),
            reference(originalMerged, mergeId = originalMerged.id, marker = true),
        )
        val smartSearchMerge = SmartSearchMerge(
            getManga = getManga,
            getMergedIdByMangaId = getMergedIdByMangaId,
            getMergedReferencesById = getMergedReferencesById,
            insertMergedReference = insertMergedReference,
            networkToLocalManga = networkToLocalManga,
            getMangaCategories = getMangaCategories,
            setMangaCategories = setMangaCategories,
        )

        val result = smartSearchMerge.smartSearchMerge(child, original.id)

        result shouldBe originalMerged
        coVerify(exactly = 0) { insertMergedReference.awaitAll(any()) }
    }
}
// FOX <--
