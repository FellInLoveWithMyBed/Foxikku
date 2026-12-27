package eu.kanade.tachiyomi.util

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// FOX --> extensions throw when getMangaUpdate runs twice at the same time for one manga,
// so every caller (screen, library update, deeplink, migration) waits for its turn here.
object MangaUpdateMutex {

    private val locks = mutableMapOf<Long, Mutex>()

    suspend fun <T> withLock(mangaId: Long, block: suspend () -> T): T {
        val mutex = synchronized(locks) {
            locks.getOrPut(mangaId) { Mutex() }
        }
        return mutex.withLock { block() }
    }
}
// FOX <--
