// FOX --> Custom manga info, ported from Komikku (tachiyomi.data.manga.CustomMangaRepositoryImpl).
// Komikku keeps this data in a JSON file. Here it lives in the manga database, because the
// table, the backup and the queries must be in one place.
package tachiyomi.data.entries.manga

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

class CustomMangaRepositoryImpl(
    private val handler: MangaDatabaseHandler = Injekt.get(),
    private val json: Json = Injekt.get(),
) : CustomMangaRepository {

    private val genreSerializer = ListSerializer(String.serializer())

    // The read path calls get() for every manga row, so it must not query the database.
    private val cache = ConcurrentHashMap<Long, CustomMangaInfo>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        handler.subscribeToList { custom_manga_infoQueries.getAll(::mapCustomMangaInfo) }
            .onEach { list ->
                cache.clear()
                list.forEach { cache[it.id] = it }
            }
            .catch { logcat(LogPriority.ERROR, it) }
            .launchIn(scope)
    }

    override fun getAll(): List<CustomMangaInfo> = cache.values.toList()

    override fun get(mangaId: Long): CustomMangaInfo? = cache[mangaId]

    override suspend fun set(mangaInfo: CustomMangaInfo) {
        if (mangaInfo.isEmpty) {
            delete(mangaInfo.id)
            return
        }

        handler.await {
            custom_manga_infoQueries.upsert(
                mangaId = mangaInfo.id,
                title = mangaInfo.title,
                author = mangaInfo.author,
                artist = mangaInfo.artist,
                thumbnailUrl = mangaInfo.thumbnailUrl,
                description = mangaInfo.description,
                genre = mangaInfo.genre?.let { json.encodeToString(genreSerializer, it) },
                status = mangaInfo.status,
            )
        }
        cache[mangaInfo.id] = mangaInfo
    }

    override suspend fun delete(mangaId: Long) {
        handler.await {
            custom_manga_infoQueries.deleteById(mangaId)
        }
        cache.remove(mangaId)
    }

    private fun mapCustomMangaInfo(
        mangaId: Long,
        title: String?,
        author: String?,
        artist: String?,
        thumbnailUrl: String?,
        description: String?,
        genre: String?,
        status: Long?,
    ): CustomMangaInfo {
        return CustomMangaInfo(
            id = mangaId,
            title = title,
            author = author,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            description = description,
            genre = genre?.let {
                runCatching { json.decodeFromString(genreSerializer, it) }.getOrNull()
            },
            status = status,
        )
    }
}
// FOX <--
