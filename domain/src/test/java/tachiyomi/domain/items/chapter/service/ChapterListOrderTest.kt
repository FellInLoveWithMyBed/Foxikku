package tachiyomi.domain.items.chapter.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter

/**
 * Checks the chapter list rules used by the manga detail screen: the saved sort mode and
 * direction, and the chapter filters that combine with AND.
 */
@Execution(ExecutionMode.CONCURRENT)
class ChapterListOrderTest {

    private fun manga(sorting: Long, ascending: Boolean = false) = Manga.create().copy(
        chapterFlags = sorting or if (ascending) Manga.CHAPTER_SORT_ASC else Manga.CHAPTER_SORT_DESC,
    )

    private fun chapter(
        number: Double,
        name: String = "Ch. $number",
        sourceOrder: Long = 0,
        upload: Long = 0,
        read: Boolean = false,
        bookmarked: Boolean = false,
        downloaded: Boolean = false,
    ) = Chapter.create().copy(
        name = name,
        chapterNumber = number,
        sourceOrder = sourceOrder,
        dateUpload = upload,
        read = read,
        bookmark = bookmarked,
    ) to downloaded

    private fun sorted(manga: Manga, vararg items: Pair<Chapter, Boolean>): List<Double> {
        return items.sortedWith { a, b -> getChapterSort(manga)(a.first, b.first) }
            .map { it.first.chapterNumber }
    }

    @Test
    fun `number sort puts the newest first by default`() {
        val m = manga(Manga.CHAPTER_SORTING_NUMBER)
        sorted(m, chapter(1.0), chapter(3.0), chapter(2.0)) shouldBe listOf(3.0, 2.0, 1.0)
    }

    @Test
    fun `number sort ascending flips the order`() {
        val m = manga(Manga.CHAPTER_SORTING_NUMBER, ascending = true)
        sorted(m, chapter(1.0), chapter(3.0), chapter(2.0)) shouldBe listOf(1.0, 2.0, 3.0)
    }

    @Test
    fun `upload date sort follows the saved direction`() {
        val m = manga(Manga.CHAPTER_SORTING_UPLOAD_DATE)
        val items = arrayOf(
            chapter(1.0, upload = 100),
            chapter(2.0, upload = 300),
            chapter(3.0, upload = 200),
        )
        sorted(m, *items) shouldBe listOf(2.0, 3.0, 1.0)
        sorted(manga(Manga.CHAPTER_SORTING_UPLOAD_DATE, ascending = true), *items) shouldBe listOf(1.0, 3.0, 2.0)
    }

    @Test
    fun `alphabet sort follows the saved direction`() {
        val m = manga(Manga.CHAPTER_SORTING_ALPHABET)
        val items = arrayOf(
            chapter(1.0, name = "Beta"),
            chapter(2.0, name = "Gamma"),
            chapter(3.0, name = "Alpha"),
        )
        sorted(m, *items) shouldBe listOf(2.0, 1.0, 3.0)
        sorted(manga(Manga.CHAPTER_SORTING_ALPHABET, ascending = true), *items) shouldBe listOf(3.0, 1.0, 2.0)
    }

    @Test
    fun `source order sort follows the saved direction`() {
        val m = manga(Manga.CHAPTER_SORTING_SOURCE)
        val items = arrayOf(
            chapter(1.0, sourceOrder = 5),
            chapter(2.0, sourceOrder = 9),
            chapter(3.0, sourceOrder = 7),
        )
        sorted(m, *items) shouldBe listOf(1.0, 3.0, 2.0)
        sorted(manga(Manga.CHAPTER_SORTING_SOURCE, ascending = true), *items) shouldBe listOf(2.0, 3.0, 1.0)
    }

    @Test
    fun `unread and bookmarked filters combine`() {
        val items = listOf(
            chapter(1.0, read = false, bookmarked = true),
            chapter(2.0, read = true, bookmarked = true),
            chapter(3.0, read = false, bookmarked = false),
            chapter(4.0, read = true, bookmarked = false),
        )
        val result = items.asSequence()
            .filter { applyFilter(tachiyomi.core.common.preference.TriState.ENABLED_IS) { !it.first.read } }
            .filter { applyFilter(tachiyomi.core.common.preference.TriState.ENABLED_IS) { it.first.bookmark } }
            .map { it.first.chapterNumber }
            .toList()
        result shouldBe listOf(1.0)
    }

    @Test
    fun `downloaded filter uses the download state and disabled filters keep all`() {
        val items = listOf(
            chapter(1.0, downloaded = true),
            chapter(2.0, downloaded = false),
        )
        val downloaded = items.asSequence()
            .filter { applyFilter(tachiyomi.core.common.preference.TriState.ENABLED_IS) { it.second } }
            .map { it.first.chapterNumber }
            .toList()
        downloaded shouldBe listOf(1.0)
        val all = items.asSequence()
            .filter { applyFilter(tachiyomi.core.common.preference.TriState.DISABLED) { it.second } }
            .map { it.first.chapterNumber }
            .toList()
        all shouldBe listOf(1.0, 2.0)
    }
}
