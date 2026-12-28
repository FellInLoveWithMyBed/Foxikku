package eu.kanade.tachiyomi.data.backup

import app.cash.sqldelight.ExecutableQuery
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.backupFeedMapper
import eu.kanade.tachiyomi.data.backup.models.backupSavedSearchMapper
import eu.kanade.tachiyomi.data.backup.restore.restorers.FeedRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.SavedSearchRestorer
import eu.kanade.tachiyomi.data.testutil.FakeMangaDatabaseHandler
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.domain.source.manga.model.SavedSearch

class SavedSearchBackupTest {

    private val savedSearchQueries = mockk<`data`.Saved_searchQueries>(relaxed = true)
    private val feedQueries = mockk<`data`.Feed_saved_searchQueries>(relaxed = true)

    private fun database(): Database {
        val database = mockk<Database>(relaxed = true)
        every { database.saved_searchQueries } returns savedSearchQueries
        every { database.feed_saved_searchQueries } returns feedQueries
        return database
    }

    @Test
    fun `backup mappers turn database rows into saved searches and feeds`() {
        backupSavedSearchMapper(1L, 7L, "Name", null, null) shouldBe BackupSavedSearch(
            name = "Name",
            query = "",
            filterList = "[]",
            source = 7L,
        )
        backupFeedMapper(7L, false, 3L, "Name", "q", "[\"f\"]") shouldBe BackupFeed(
            source = 7L,
            global = false,
            savedSearch = BackupSavedSearch(
                name = "Name",
                query = "q",
                filterList = "[\"f\"]",
                source = 7L,
            ),
        )
        backupFeedMapper(8L, true, null, null, null, null) shouldBe BackupFeed(
            source = 8L,
            global = true,
            savedSearch = null,
        )
    }

    @Test
    fun `saved search restore skips rows already present and inserts new ones in one transaction`(): Unit =
        runBlocking {
            val lastId = mockk<ExecutableQuery<Long>>()
            every { lastId.executeAsOne() } returns 9L
            every { savedSearchQueries.selectLastInsertedRowId() } returns lastId
            val handler = FakeMangaDatabaseHandler(database())
            handler.awaitListResults += listOf(
                SavedSearch(id = 3L, source = 7L, name = "Existing", query = "q", filtersJson = "[\"f\"]"),
            )
            val restorer = SavedSearchRestorer(handler)

            restorer.restoreSavedSearches(
                listOf(
                    BackupSavedSearch(name = "Existing", query = "q", filterList = "[\"f\"]", source = 7L),
                    BackupSavedSearch(name = "New", query = "  ", filterList = "[]", source = 8L),
                ),
            )

            handler.awaitTransactions shouldBe listOf(true)
            handler.awaitListTransactions shouldBe listOf(false)
            verify(exactly = 0) { savedSearchQueries.insert(7L, "Existing", any(), any()) }
            verify(exactly = 1) { savedSearchQueries.insert(8L, "New", null, null) }
            verify(exactly = 1) { lastId.executeAsOne() }
        }

    @Test
    fun `feed restore skips feeds already present, creates a missing saved search once and reuses it`(): Unit =
        runBlocking {
            val lastId = mockk<ExecutableQuery<Long>>()
            every { lastId.executeAsOne() } returns 4L
            every { savedSearchQueries.selectLastInsertedRowId() } returns lastId
            val handler = FakeMangaDatabaseHandler(database())
            handler.awaitListResults += listOf(
                BackupFeed(source = 7L, global = true, savedSearch = null),
            )
            handler.awaitListResults += listOf(
                SavedSearch(id = 3L, source = 7L, name = "Search", query = "q", filtersJson = "[\"f\"]"),
            )
            val restorer = FeedRestorer(handler)
            val existingSavedSearch = BackupSavedSearch(
                name = "Search",
                query = "q",
                filterList = "[\"f\"]",
                source = 7L,
            )
            val newSavedSearch = BackupSavedSearch(
                name = "New",
                query = "",
                filterList = "[]",
                source = 8L,
            )

            restorer.restoreFeeds(
                listOf(
                    BackupFeed(source = 7L, global = true, savedSearch = null),
                    BackupFeed(source = 7L, global = true, savedSearch = existingSavedSearch),
                    BackupFeed(source = 8L, global = false, savedSearch = newSavedSearch),
                    BackupFeed(source = 8L, global = true, savedSearch = newSavedSearch),
                ),
            )

            handler.awaitTransactions shouldBe listOf(true)
            handler.awaitListTransactions shouldBe listOf(false, false)
            handler.awaitOneExecutableCalls shouldBe 0
            verify(exactly = 0) { feedQueries.insert(7L, null, true) }
            verify(exactly = 1) { savedSearchQueries.insert(8L, "New", null, null) }
            verify(exactly = 1) { feedQueries.insert(7L, 3L, true) }
            verify(exactly = 1) { feedQueries.insert(8L, 4L, false) }
            verify(exactly = 1) { feedQueries.insert(8L, 4L, true) }
        }
}
