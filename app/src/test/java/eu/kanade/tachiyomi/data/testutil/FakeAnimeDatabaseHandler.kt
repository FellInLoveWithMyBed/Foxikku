package eu.kanade.tachiyomi.data.testutil

import androidx.paging.PagingSource
import app.cash.sqldelight.ExecutableQuery
import app.cash.sqldelight.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler
import tachiyomi.mi.data.AnimeDatabase

/**
 * AnimeDatabaseHandler for JVM unit tests. `await` runs its block against [database], and
 * `awaitList` returns [awaitListResult] without touching the query. Records how the
 * transactions were requested so the tests can check for nested transactions.
 */
class FakeAnimeDatabaseHandler(
    val database: AnimeDatabase,
    var awaitListResult: List<Any?> = emptyList(),
) : AnimeDatabaseHandler {

    var subscribeToListFlow: Flow<List<Any?>> = flowOf(emptyList())

    val awaitTransactions = mutableListOf<Boolean>()
    val awaitListTransactions = mutableListOf<Boolean>()
    var awaitOneExecutableCalls = 0

    override suspend fun <T> await(inTransaction: Boolean, block: suspend AnimeDatabase.() -> T): T {
        awaitTransactions += inTransaction
        return block(database)
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Any> awaitList(
        inTransaction: Boolean,
        block: suspend AnimeDatabase.() -> Query<T>,
    ): List<T> {
        awaitListTransactions += inTransaction
        return awaitListResult as List<T>
    }

    override suspend fun <T : Any> awaitOne(
        inTransaction: Boolean,
        block: suspend AnimeDatabase.() -> Query<T>,
    ): T = error("Not used in this test")

    override suspend fun <T : Any> awaitOneExecutable(
        inTransaction: Boolean,
        block: suspend AnimeDatabase.() -> ExecutableQuery<T>,
    ): T {
        awaitOneExecutableCalls++
        return block(database).executeAsOne()
    }

    override suspend fun <T : Any> awaitOneOrNull(
        inTransaction: Boolean,
        block: suspend AnimeDatabase.() -> Query<T>,
    ): T? = error("Not used in this test")

    override suspend fun <T : Any> awaitOneOrNullExecutable(
        inTransaction: Boolean,
        block: suspend AnimeDatabase.() -> ExecutableQuery<T>,
    ): T? = error("Not used in this test")

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> subscribeToList(block: AnimeDatabase.() -> Query<T>): Flow<List<T>> =
        subscribeToListFlow as Flow<List<T>>

    override fun <T : Any> subscribeToOne(block: AnimeDatabase.() -> Query<T>): Flow<T> =
        error("Not used in this test")

    override fun <T : Any> subscribeToOneOrNull(block: AnimeDatabase.() -> Query<T>): Flow<T?> =
        error("Not used in this test")

    override fun <T : Any> subscribeToPagingSource(
        countQuery: AnimeDatabase.() -> Query<Long>,
        queryProvider: AnimeDatabase.(Long, Long) -> Query<T>,
    ): PagingSource<Long, T> = error("Not used in this test")
}
