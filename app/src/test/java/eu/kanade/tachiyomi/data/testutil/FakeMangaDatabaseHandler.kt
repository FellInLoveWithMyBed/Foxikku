package eu.kanade.tachiyomi.data.testutil

import androidx.paging.PagingSource
import app.cash.sqldelight.ExecutableQuery
import app.cash.sqldelight.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import tachiyomi.data.Database
import tachiyomi.data.handlers.manga.MangaDatabaseHandler

/**
 * MangaDatabaseHandler for JVM unit tests. `await` runs its block against [database], and
 * `awaitList` returns [awaitListResult] without touching the query. Records how the
 * transactions were requested so the tests can check for nested transactions.
 */
class FakeMangaDatabaseHandler(
    val database: Database,
    var awaitListResult: List<Any?> = emptyList(),
) : MangaDatabaseHandler {

    var subscribeToListFlow: Flow<List<Any?>> = flowOf(emptyList())

    /** Results for successive `awaitList` calls, used when a block reads more than one query. */
    val awaitListResults: ArrayDeque<List<Any?>> = ArrayDeque()

    val awaitTransactions = mutableListOf<Boolean>()
    val awaitListTransactions = mutableListOf<Boolean>()
    var awaitOneExecutableCalls = 0

    override suspend fun <T> await(inTransaction: Boolean, block: suspend Database.() -> T): T {
        awaitTransactions += inTransaction
        return block(database)
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Any> awaitList(
        inTransaction: Boolean,
        block: suspend Database.() -> Query<T>,
    ): List<T> {
        awaitListTransactions += inTransaction
        val result = if (awaitListResults.isEmpty()) awaitListResult else awaitListResults.removeFirst()
        return result as List<T>
    }

    override suspend fun <T : Any> awaitOne(
        inTransaction: Boolean,
        block: suspend Database.() -> Query<T>,
    ): T = error("Not used in this test")

    override suspend fun <T : Any> awaitOneExecutable(
        inTransaction: Boolean,
        block: suspend Database.() -> ExecutableQuery<T>,
    ): T {
        awaitOneExecutableCalls++
        return block(database).executeAsOne()
    }

    override suspend fun <T : Any> awaitOneOrNull(
        inTransaction: Boolean,
        block: suspend Database.() -> Query<T>,
    ): T? = error("Not used in this test")

    override suspend fun <T : Any> awaitOneOrNullExecutable(
        inTransaction: Boolean,
        block: suspend Database.() -> ExecutableQuery<T>,
    ): T? = error("Not used in this test")

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> subscribeToList(block: Database.() -> Query<T>): Flow<List<T>> =
        subscribeToListFlow as Flow<List<T>>

    override fun <T : Any> subscribeToOne(block: Database.() -> Query<T>): Flow<T> =
        error("Not used in this test")

    override fun <T : Any> subscribeToOneOrNull(block: Database.() -> Query<T>): Flow<T?> =
        error("Not used in this test")

    override fun <T : Any> subscribeToPagingSource(
        countQuery: Database.() -> Query<Long>,
        queryProvider: Database.(Long, Long) -> Query<T>,
    ): PagingSource<Long, T> = error("Not used in this test")
}
