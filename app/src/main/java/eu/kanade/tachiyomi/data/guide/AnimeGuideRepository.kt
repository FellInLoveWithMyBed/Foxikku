/*
 * Foxikku - Parents guide and cast repository with an in-memory cache.
 *
 * Ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.tachiyomi.data.guide

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

class AnimeGuideRepository(
    client: OkHttpClient,
    json: Json,
) {
    private val api = AnimeGuideApi(
        client = client.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build(),
        json = json,
    )

    private val mutex = Mutex()
    private val matchCache = mutableMapOf<String, String?>()
    private val guideCache = mutableMapOf<String, ParentsGuide?>()
    private val castCache = mutableMapOf<String, List<CastMember>>()

    /** Load the parents guide and cast for an anime. Returns null when nothing matches or the network fails. */
    suspend fun getGuide(title: String, year: Int? = null): AnimeGuide? = silent {
        val imdbId = resolveImdbId(title, year) ?: return@silent null
        val guide = loadParentsGuide(imdbId)
        val cast = loadCast(imdbId)
        if (guide == null && cast.isEmpty()) null else AnimeGuide(guide, cast)
    }

    /** Load only the parents guide ratings, for the player. Returns null when nothing matches or the network fails. */
    suspend fun getParentsGuide(title: String, year: Int? = null): ParentsGuide? = silent {
        val imdbId = resolveImdbId(title, year) ?: return@silent null
        loadParentsGuide(imdbId)
    }

    private suspend fun resolveImdbId(title: String, year: Int?): String? {
        val key = "${normalizeTitle(title)}|${year ?: ""}"
        mutex.withLock {
            if (matchCache.containsKey(key)) return matchCache[key]
        }
        val candidates = try {
            withContext(Dispatchers.IO) { api.searchTitles(title) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        }
        val match = matchImdbId(title, year, candidates)
        mutex.withLock {
            trimCache(matchCache)
            matchCache[key] = match
        }
        return match
    }

    private suspend fun loadParentsGuide(imdbId: String): ParentsGuide? {
        mutex.withLock {
            if (guideCache.containsKey(imdbId)) return guideCache[imdbId]
        }
        val guide = try {
            val response = withContext(Dispatchers.IO) { api.parentsGuide(imdbId) }
            mapParentsGuideResponse(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        }
        mutex.withLock {
            trimCache(guideCache)
            guideCache[imdbId] = guide
        }
        return guide
    }

    private suspend fun loadCast(imdbId: String): List<CastMember> {
        mutex.withLock {
            castCache[imdbId]?.let { return it }
        }
        val cast = try {
            val response = withContext(Dispatchers.IO) { api.credits(imdbId) }
            mapCreditsResponse(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return emptyList()
        }
        mutex.withLock {
            trimCache(castCache)
            castCache[imdbId] = cast
        }
        return cast
    }

    private fun <K, V> trimCache(cache: MutableMap<K, V>) {
        if (cache.size >= MAX_CACHE_ENTRIES) cache.clear()
    }

    private suspend fun <T> silent(block: suspend () -> T?): T? {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private companion object {
        const val MAX_CACHE_ENTRIES = 128
    }
}
