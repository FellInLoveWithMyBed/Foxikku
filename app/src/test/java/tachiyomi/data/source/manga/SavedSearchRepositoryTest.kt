package tachiyomi.data.source.manga

import app.cash.sqldelight.ExecutableQuery
import eu.kanade.tachiyomi.data.testutil.FakeMangaDatabaseHandler
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.domain.source.manga.model.FeedSavedSearch
import tachiyomi.domain.source.manga.model.FeedSavedSearchUpdate
import tachiyomi.domain.source.manga.model.SavedSearch

class SavedSearchRepositoryTest {

    private val savedSearchQueries = mockk<`data`.Saved_searchQueries>(relaxed = true)
    private val feedQueries = mockk<`data`.Feed_saved_searchQueries>(relaxed = true)

    private fun database(): Database {
        val database = mockk<Database>(relaxed = true)
        every { database.saved_searchQueries } returns savedSearchQueries
        every { database.feed_saved_searchQueries } returns feedQueries
        return database
    }

    @Test
    fun `insert of a new saved search uses the open transaction and returns the new id`(): Unit = runBlocking {
        val lastId = mockk<ExecutableQuery<Long>>()
        every { lastId.executeAsOne() } returns 42L
        every { savedSearchQueries.selectLastInsertedRowId() } returns lastId
        val handler = FakeMangaDatabaseHandler(database())
        val repository = SavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            SavedSearch(id = 0L, source = 7L, name = "Title", query = "q", filtersJson = "[\"filter\"]"),
        )

        id shouldBe 42L
        handler.awaitTransactions shouldBe listOf(true)
        handler.awaitListTransactions shouldBe listOf(false)
        handler.awaitOneExecutableCalls shouldBe 0
        verify(exactly = 1) { savedSearchQueries.insert(7L, "Title", "q", "[\"filter\"]") }
        verify(exactly = 1) { lastId.executeAsOne() }
    }

    @Test
    fun `insert of an existing saved search returns the old id without inserting`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        handler.awaitListResult = listOf(
            SavedSearch(id = 12L, source = 7L, name = "Title", query = "q", filtersJson = null),
        )
        val repository = SavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            SavedSearch(id = 0L, source = 7L, name = "Title", query = "q", filtersJson = null),
        )

        id shouldBe 12L
        handler.awaitTransactions shouldBe listOf(true)
        verify(exactly = 0) { savedSearchQueries.insert(any(), any(), any(), any()) }
        verify(exactly = 0) { savedSearchQueries.selectLastInsertedRowId() }
    }

    @Test
    fun `insert of a saved search with the same name but another query inserts a new row`(): Unit = runBlocking {
        val lastId = mockk<ExecutableQuery<Long>>()
        every { lastId.executeAsOne() } returns 43L
        every { savedSearchQueries.selectLastInsertedRowId() } returns lastId
        val handler = FakeMangaDatabaseHandler(database())
        handler.awaitListResult = listOf(
            SavedSearch(id = 12L, source = 7L, name = "Title", query = "q", filtersJson = null),
        )
        val repository = SavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            SavedSearch(id = 0L, source = 7L, name = "Title", query = "new query", filtersJson = null),
        )

        id shouldBe 43L
        verify(exactly = 1) { savedSearchQueries.insert(7L, "Title", "new query", null) }
        verify(exactly = 1) { savedSearchQueries.selectLastInsertedRowId() }
    }

    @Test
    fun `saved search mapper keeps the filters json`() {
        SavedSearchMapper.map(1L, 2L, "name", "q", "[\"filter\"]").filtersJson shouldBe "[\"filter\"]"
    }

    @Test
    fun `delete removes a saved search`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        val repository = SavedSearchRepositoryImpl(handler)

        repository.delete(12L)

        handler.awaitTransactions shouldBe listOf(false)
        verify(exactly = 1) { savedSearchQueries.deleteById(12L) }
    }

    @Test
    fun `insert of a new feed uses the open transaction and returns the new id`(): Unit = runBlocking {
        val lastId = mockk<ExecutableQuery<Long>>()
        every { lastId.executeAsOne() } returns 9L
        every { feedQueries.selectLastInsertedRowId() } returns lastId
        val handler = FakeMangaDatabaseHandler(database())
        val repository = FeedSavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            FeedSavedSearch(id = 0L, source = 7L, savedSearch = 3L, global = true, feedOrder = 0L),
        )

        id shouldBe 9L
        handler.awaitTransactions shouldBe listOf(true)
        handler.awaitListTransactions shouldBe listOf(false)
        verify(exactly = 1) { feedQueries.insert(7L, 3L, true) }
        verify(exactly = 1) { lastId.executeAsOne() }
    }

    @Test
    fun `insert of an existing feed returns the old id without inserting`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        handler.awaitListResult = listOf(
            FeedSavedSearch(id = 55L, source = 7L, savedSearch = 3L, global = true, feedOrder = 0L),
        )
        val repository = FeedSavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            FeedSavedSearch(id = 0L, source = 7L, savedSearch = 3L, global = true, feedOrder = 4L),
        )

        id shouldBe 55L
        handler.awaitTransactions shouldBe listOf(true)
        verify(exactly = 0) { feedQueries.insert(any(), any(), any()) }
        verify(exactly = 0) { feedQueries.selectLastInsertedRowId() }
    }

    @Test
    fun `insert of a feed with another global flag inserts a new row`(): Unit = runBlocking {
        val lastId = mockk<ExecutableQuery<Long>>()
        every { lastId.executeAsOne() } returns 10L
        every { feedQueries.selectLastInsertedRowId() } returns lastId
        val handler = FakeMangaDatabaseHandler(database())
        handler.awaitListResult = listOf(
            FeedSavedSearch(id = 55L, source = 7L, savedSearch = 3L, global = true, feedOrder = 0L),
        )
        val repository = FeedSavedSearchRepositoryImpl(handler)

        val id = repository.insert(
            FeedSavedSearch(id = 0L, source = 7L, savedSearch = 3L, global = false, feedOrder = 0L),
        )

        id shouldBe 10L
        verify(exactly = 1) { feedQueries.insert(7L, 3L, false) }
    }

    @Test
    fun `updatePartial list updates every feed in one transaction`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        val repository = FeedSavedSearchRepositoryImpl(handler)

        repository.updatePartial(
            listOf(
                FeedSavedSearchUpdate(id = 1L, feedOrder = 0L),
                FeedSavedSearchUpdate(id = 2L, feedOrder = 1L, global = false),
            ),
        )

        handler.awaitTransactions shouldBe listOf(true)
        verify(exactly = 1) { feedQueries.update(null, null, null, 0L, 1L) }
        verify(exactly = 1) { feedQueries.update(null, null, false, 1L, 2L) }
    }

    @Test
    fun `updatePartial of one feed writes only the fields that are set`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        val repository = FeedSavedSearchRepositoryImpl(handler)

        repository.updatePartial(FeedSavedSearchUpdate(id = 1L, savedSearch = 4L))

        handler.awaitTransactions shouldBe listOf(false)
        verify(exactly = 1) { feedQueries.update(null, 4L, null, null, 1L) }
    }

    @Test
    fun `delete removes a feed`(): Unit = runBlocking {
        val handler = FakeMangaDatabaseHandler(database())
        val repository = FeedSavedSearchRepositoryImpl(handler)

        repository.delete(3L)

        handler.awaitTransactions shouldBe listOf(false)
        verify(exactly = 1) { feedQueries.deleteById(3L) }
    }
}
