package eu.kanade.domain.entries.anime.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetMergedAnimeReferencesById
import tachiyomi.domain.entries.anime.interactor.GetMergedIdByAnimeId
import tachiyomi.domain.entries.anime.interactor.InsertMergedAnimeReference
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.MergedAnimeReference

// FOX --> Ranger round 18 finding 2: a child of a merge must not join a second merge
class SmartSearchMergeTest {

    private fun anime(id: Long, source: Long = 42) = Anime.create().copy(
        id = id,
        source = source,
        url = "/anime/$id",
        title = "Anime $id",
    )

    private fun reference(anime: Anime, mergeId: Long, info: Boolean = false, marker: Boolean = false) =
        MergedAnimeReference(
            id = -1,
            isInfoAnime = info,
            getEpisodeUpdates = !marker,
            episodeSortMode = 0,
            episodePriority = if (marker) -1 else 0,
            downloadEpisodes = !marker,
            mergeId = mergeId,
            mergeUrl = "/anime/$mergeId",
            animeId = if (marker) mergeId else anime.id,
            animeUrl = if (marker) "/anime/$mergeId" else anime.url,
            animeSourceId = if (marker) 6969 else anime.source,
        )

    @Test
    fun `merging a normal entry with a child of another merge uses the child merge`(): Unit = runBlocking {
        val original = anime(id = 1)
        val child = anime(id = 2)
        val merged = anime(id = 10, source = 6969)
        val getAnime = mockk<GetAnime>()
        val getMergedIdByAnimeId = mockk<GetMergedIdByAnimeId>()
        val getMergedAnimeReferencesById = mockk<GetMergedAnimeReferencesById>()
        val insertMergedAnimeReference = mockk<InsertMergedAnimeReference>()
        val networkToLocalAnime = mockk<NetworkToLocalAnime>()
        val getAnimeCategories = mockk<GetAnimeCategories>()
        val setAnimeCategories = mockk<SetAnimeCategories>()
        coEvery { getAnime.await(original.id) } returns original
        coEvery { getMergedIdByAnimeId.await(original.id) } returns null
        coEvery { getMergedIdByAnimeId.await(child.id) } returns merged.id
        coEvery { getAnime.await(merged.id) } returns merged
        coEvery { getMergedAnimeReferencesById.await(merged.id) } returns listOf(
            reference(child, mergeId = merged.id, info = true),
            reference(merged, mergeId = merged.id, marker = true),
        )
        val inserted = slot<List<MergedAnimeReference>>()
        coEvery { insertMergedAnimeReference.awaitAll(capture(inserted)) } returns Unit
        val smartSearchMerge = SmartSearchMerge(
            getAnime = getAnime,
            getMergedIdByAnimeId = getMergedIdByAnimeId,
            getMergedAnimeReferencesById = getMergedAnimeReferencesById,
            insertMergedAnimeReference = insertMergedAnimeReference,
            networkToLocalAnime = networkToLocalAnime,
            getAnimeCategories = getAnimeCategories,
            setAnimeCategories = setAnimeCategories,
        )

        val result = smartSearchMerge.smartSearchMerge(child, original.id)

        result shouldBe merged
        inserted.captured.size shouldBe 1
        inserted.captured.single().animeId shouldBe original.id
        inserted.captured.single().mergeId shouldBe merged.id
        inserted.captured.single().isInfoAnime shouldBe false
        coVerify(exactly = 0) {
            insertMergedAnimeReference.awaitAll(match { it.any { ref -> ref.animeId == child.id } })
        }
    }

    @Test
    fun `a child of another merge is not added to the original merge`(): Unit = runBlocking {
        val original = anime(id = 1)
        val child = anime(id = 2)
        val originalMerged = anime(id = 20, source = 6969)
        val childMerged = anime(id = 10, source = 6969)
        val getAnime = mockk<GetAnime>()
        val getMergedIdByAnimeId = mockk<GetMergedIdByAnimeId>()
        val getMergedAnimeReferencesById = mockk<GetMergedAnimeReferencesById>()
        val insertMergedAnimeReference = mockk<InsertMergedAnimeReference>()
        val networkToLocalAnime = mockk<NetworkToLocalAnime>()
        val getAnimeCategories = mockk<GetAnimeCategories>()
        val setAnimeCategories = mockk<SetAnimeCategories>()
        coEvery { getAnime.await(original.id) } returns original
        coEvery { getMergedIdByAnimeId.await(original.id) } returns originalMerged.id
        coEvery { getMergedIdByAnimeId.await(child.id) } returns childMerged.id
        coEvery { getAnime.await(originalMerged.id) } returns originalMerged
        coEvery { getAnime.await(childMerged.id) } returns childMerged
        coEvery { getMergedAnimeReferencesById.await(originalMerged.id) } returns listOf(
            reference(original, mergeId = originalMerged.id, info = true),
            reference(originalMerged, mergeId = originalMerged.id, marker = true),
        )
        val smartSearchMerge = SmartSearchMerge(
            getAnime = getAnime,
            getMergedIdByAnimeId = getMergedIdByAnimeId,
            getMergedAnimeReferencesById = getMergedAnimeReferencesById,
            insertMergedAnimeReference = insertMergedAnimeReference,
            networkToLocalAnime = networkToLocalAnime,
            getAnimeCategories = getAnimeCategories,
            setAnimeCategories = setAnimeCategories,
        )

        val result = smartSearchMerge.smartSearchMerge(child, original.id)

        result shouldBe originalMerged
        coVerify(exactly = 0) { insertMergedAnimeReference.awaitAll(any()) }
    }
}
// FOX <--
