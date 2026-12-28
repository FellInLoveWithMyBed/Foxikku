package tachiyomi.domain.source.manga.interactor

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.manga.model.FeedSavedSearch
import tachiyomi.domain.source.manga.model.FeedSavedSearchUpdate
import tachiyomi.domain.source.manga.model.SavedSearch
import tachiyomi.domain.source.manga.repository.FeedSavedSearchRepository

class ReorderFeedTest {

    private val globalFeeds = listOf(
        FeedSavedSearch(id = 1L, source = 10L, savedSearch = 100L, global = true, feedOrder = 0L),
        FeedSavedSearch(id = 2L, source = 10L, savedSearch = 101L, global = true, feedOrder = 1L),
        FeedSavedSearch(id = 3L, source = 11L, savedSearch = null, global = true, feedOrder = 2L),
    )

    @Test
    fun `moving the first global feed to the end updates the order of every feed`(): Unit = runBlocking {
        val repository = FakeFeedSavedSearchRepository(globalFeeds = globalFeeds)

        val result = ReorderFeed(repository).changeOrder(globalFeeds.first(), newIndex = 2)

        result shouldBe ReorderFeed.Result.Success
        repository.updatedLists shouldBe listOf(
            listOf(
                FeedSavedSearchUpdate(id = 2L, feedOrder = 0L),
                FeedSavedSearchUpdate(id = 3L, feedOrder = 1L),
                FeedSavedSearchUpdate(id = 1L, feedOrder = 2L),
            ),
        )
        repository.globalCalls shouldBe 1
        repository.sourceCalls shouldBe 0
    }

    @Test
    fun `moving the last global feed to the front updates the order of every feed`(): Unit = runBlocking {
        val repository = FakeFeedSavedSearchRepository(globalFeeds = globalFeeds)

        val result = ReorderFeed(repository).changeOrder(globalFeeds.last(), newIndex = 0)

        result shouldBe ReorderFeed.Result.Success
        repository.updatedLists shouldBe listOf(
            listOf(
                FeedSavedSearchUpdate(id = 3L, feedOrder = 0L),
                FeedSavedSearchUpdate(id = 1L, feedOrder = 1L),
                FeedSavedSearchUpdate(id = 2L, feedOrder = 2L),
            ),
        )
    }

    @Test
    fun `moving a source feed changes only the feeds of that source`(): Unit = runBlocking {
        val sourceFeeds = listOf(
            FeedSavedSearch(id = 5L, source = 10L, savedSearch = null, global = false, feedOrder = 0L),
            FeedSavedSearch(id = 6L, source = 10L, savedSearch = 100L, global = false, feedOrder = 1L),
        )
        val repository = FakeFeedSavedSearchRepository(
            globalFeeds = globalFeeds,
            sourceFeeds = sourceFeeds,
        )

        val result = ReorderFeed(repository).changeOrder(sourceFeeds.first(), newIndex = 1, global = false)

        result shouldBe ReorderFeed.Result.Success
        repository.updatedLists shouldBe listOf(
            listOf(
                FeedSavedSearchUpdate(id = 6L, feedOrder = 0L),
                FeedSavedSearchUpdate(id = 5L, feedOrder = 1L),
            ),
        )
        repository.globalCalls shouldBe 0
        repository.sourceCalls shouldBe 1
    }

    @Test
    fun `moving a feed that is not in the list changes nothing`(): Unit = runBlocking {
        val repository = FakeFeedSavedSearchRepository(globalFeeds = globalFeeds)
        val unknownFeed = FeedSavedSearch(
            id = 99L,
            source = 10L,
            savedSearch = null,
            global = true,
            feedOrder = 0L,
        )

        val result = ReorderFeed(repository).changeOrder(unknownFeed, newIndex = 1)

        result shouldBe ReorderFeed.Result.Unchanged
        repository.updatedLists shouldBe emptyList()
    }

    private class FakeFeedSavedSearchRepository(
        private val globalFeeds: List<FeedSavedSearch> = emptyList(),
        private val sourceFeeds: List<FeedSavedSearch> = emptyList(),
    ) : FeedSavedSearchRepository {

        val updatedLists = mutableListOf<List<FeedSavedSearchUpdate>>()
        var globalCalls = 0
        var sourceCalls = 0

        override suspend fun getGlobal(): List<FeedSavedSearch> {
            globalCalls++
            return globalFeeds
        }

        override fun getGlobalAsFlow(): Flow<List<FeedSavedSearch>> = flowOf(globalFeeds)

        override suspend fun getGlobalFeedSavedSearch(): List<SavedSearch> = emptyList()

        override suspend fun countGlobal(): Long = globalFeeds.size.toLong()

        override suspend fun getBySourceId(sourceId: Long): List<FeedSavedSearch> {
            sourceCalls++
            return sourceFeeds
        }

        override fun getBySourceIdAsFlow(sourceId: Long): Flow<List<FeedSavedSearch>> = flowOf(sourceFeeds)

        override suspend fun getBySourceIdFeedSavedSearch(sourceId: Long): List<SavedSearch> = emptyList()

        override suspend fun countBySourceId(sourceId: Long): Long = sourceFeeds.size.toLong()

        override suspend fun delete(feedSavedSearchId: Long) = Unit

        override suspend fun insert(feedSavedSearch: FeedSavedSearch): Long? = null

        override suspend fun insertAll(feedSavedSearch: List<FeedSavedSearch>) = Unit

        override suspend fun updatePartial(update: FeedSavedSearchUpdate) {
            updatedLists += listOf(update)
        }

        override suspend fun updatePartial(updates: List<FeedSavedSearchUpdate>) {
            updatedLists += updates
        }
    }
}
