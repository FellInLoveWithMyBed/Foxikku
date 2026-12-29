package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DownloadQueueSelectTest {

    private data class Item(val id: Int, val source: Int, val active: Boolean)

    private fun select(items: List<Item>, maxParallelSources: Int): List<Int> {
        return selectActiveDownloads(
            downloads = items,
            maxParallelSources = maxParallelSources,
            sourceOf = Item::source,
            isActive = Item::active,
        ).map(Item::id)
    }

    @Test
    fun `only unfinished downloads are picked`() {
        val items = listOf(
            Item(id = 1, source = 1, active = false),
            Item(id = 2, source = 1, active = true),
            Item(id = 3, source = 2, active = false),
        )

        select(items, maxParallelSources = 5) shouldBe listOf(2)
    }

    @Test
    fun `one download per source runs and the queue order is kept`() {
        val items = listOf(
            Item(id = 1, source = 1, active = true),
            Item(id = 2, source = 1, active = true),
            Item(id = 3, source = 2, active = true),
            Item(id = 4, source = 3, active = true),
        )

        select(items, maxParallelSources = 5) shouldBe listOf(1, 3, 4)
    }

    @Test
    fun `parallel downloads setting limits the number of sources`() {
        val items = (1..6).map { Item(id = it, source = it, active = true) }

        select(items, maxParallelSources = 1) shouldBe listOf(1)
        select(items, maxParallelSources = 3) shouldBe listOf(1, 2, 3)
        select(items, maxParallelSources = 9) shouldBe listOf(1, 2, 3, 4, 5)
    }

    @Test
    fun `an invalid parallel downloads value is clamped to one`() {
        val items = listOf(
            Item(id = 1, source = 1, active = true),
            Item(id = 2, source = 2, active = true),
        )

        select(items, maxParallelSources = 0) shouldBe listOf(1)
    }

    @Test
    fun `a failed download in the queue leaves room for the next source`() {
        val items = listOf(
            Item(id = 1, source = 1, active = false),
            Item(id = 2, source = 2, active = true),
        )

        select(items, maxParallelSources = 1) shouldBe listOf(2)
    }
}
