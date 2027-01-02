package tachiyomi.domain.items.chapter.interactor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.entries.manga.model.MergedMangaReference
import tachiyomi.domain.items.chapter.model.Chapter

@Execution(ExecutionMode.CONCURRENT)
class MergedChapterDedupeTest {

    private fun reference(mangaId: Long, priority: Int, sourceId: Long = mangaId): MergedMangaReference {
        return MergedMangaReference(
            id = mangaId,
            isInfoManga = false,
            getChapterUpdates = true,
            chapterSortMode = 0,
            chapterPriority = priority,
            downloadChapters = true,
            mergeId = 100,
            mergeUrl = "url",
            mangaId = mangaId,
            mangaUrl = "manga-$mangaId",
            mangaSourceId = sourceId,
        )
    }

    private fun chapter(id: Long, mangaId: Long, number: Double): Chapter {
        return Chapter.create().copy(
            id = id,
            mangaId = mangaId,
            chapterNumber = number,
            sourceOrder = id,
        )
    }

    @Test
    fun `keeps every chapter for sort mode none`() {
        val chapters = listOf(chapter(1, 10, 1.0), chapter(2, 20, 1.0), chapter(3, 20, 2.0))
        val result = dedupeChapters(MergedMangaReference.CHAPTER_SORT_NONE, emptyList(), chapters)
        result shouldBe chapters
    }

    @Test
    fun `keeps the source with most chapters`() {
        val chapters = listOf(chapter(1, 10, 1.0), chapter(2, 20, 1.0), chapter(3, 20, 2.0))
        val result = dedupeChapters(MergedMangaReference.CHAPTER_SORT_MOST_CHAPTERS, emptyList(), chapters)
        result.map { it.id } shouldBe listOf(2L, 3L)
    }

    @Test
    fun `keeps the source with the highest chapter number`() {
        val chapters = listOf(chapter(1, 10, 1.0), chapter(2, 20, 2.0), chapter(3, 20, 3.0))
        val result = dedupeChapters(MergedMangaReference.CHAPTER_SORT_HIGHEST_CHAPTER_NUMBER, emptyList(), chapters)
        result.map { it.id } shouldBe listOf(2L, 3L)
    }

    @Test
    fun `priority mode drops duplicate numbers from the lower priority source`() {
        val references = listOf(reference(10, 0), reference(20, 1))
        val chapters = listOf(
            chapter(1, 20, 4.0),
            chapter(2, 10, 1.0),
            chapter(3, 20, 3.0),
            chapter(4, 20, 2.0),
            chapter(5, 10, 2.0),
        )
        val result = dedupeChapters(MergedMangaReference.CHAPTER_SORT_PRIORITY, references, chapters)
        // Priority 0 is source 10, so chapter 4 (number 2 from source 20) is dropped and chapter 5 is kept.
        result.map { it.id }.sorted() shouldBe listOf(1L, 2L, 3L, 5L)
        // sourceOrder is renumbered in sequence.
        result.map { it.sourceOrder } shouldBe result.indices.map { it.toLong() }
    }

    @Test
    fun `priority mode keeps duplicate numbers from the same source`() {
        val references = listOf(reference(10, 0))
        val chapters = listOf(chapter(1, 10, 1.0), chapter(2, 10, 1.0))
        val result = dedupeChapters(MergedMangaReference.CHAPTER_SORT_PRIORITY, references, chapters)
        result.map { it.id } shouldBe listOf(1L, 2L)
    }
}
