package eu.kanade.tachiyomi.ui.browse

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import java.util.Collections

// FOX --> Ranger round 15 finding 5: bulk category changes must finish before the action stops
@OptIn(ExperimentalCoroutinesApi::class)
class BulkFavoriteScreenModelTest {

    private class FakeEntry(val id: Long, val favorite: Boolean)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `bulk category change waits for every entry before it stops running`(): Unit = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val firstAddStarted = CompletableDeferred<Unit>()
        val moved = Collections.synchronizedList(mutableListOf<Pair<Long, List<Long>>>())
        val added = Collections.synchronizedList(mutableListOf<Long>())
        val model = object : BulkFavoriteScreenModel<FakeEntry>(State()) {
            override fun idOf(entry: FakeEntry): Long = entry.id
            override fun isInLibrary(entry: FakeEntry): Boolean = entry.favorite
            override fun defaultCategoryId(): Int = 0
            override suspend fun userCategories(): List<Category> = emptyList()
            override suspend fun categoriesOf(entryId: Long): List<Category> = emptyList()
            override suspend fun setCategoriesOf(entryId: Long, categoryIds: List<Long>) {
                moved += entryId to categoryIds
            }

            override suspend fun duplicateOf(entry: FakeEntry): FakeEntry? = null
            override suspend fun addToLibrary(entry: FakeEntry) {
                if (added.isEmpty()) firstAddStarted.complete(Unit)
                gate.await()
                added += entry.id
            }
        }
        val entries = listOf(FakeEntry(1, false), FakeEntry(2, false))
        model.toggleSelection(entries[0])
        model.toggleSelection(entries[1])

        model.setCategories(entries, listOf(5L), emptyList())
        withTimeout(3000) { firstAddStarted.await() }
        delay(100)

        // The bulk action must still be running while entries are not added yet.
        model.state.value.isRunning shouldBe true

        gate.complete(Unit)
        withTimeout(3000) {
            while (model.state.value.isRunning || added.size < 2) delay(10)
        }

        moved.map { it.first } shouldBe listOf(1L, 2L)
        added.toList() shouldBe listOf(1L, 2L)
        model.state.value.selectionMode shouldBe false
    }
}
// FOX <--
