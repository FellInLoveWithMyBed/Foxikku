// FOX -->
// Update error list, ported from Komikku.
//
// Komikku keeps the failed updates in a SQL table. A new table needs a database migration, so
// Foxikku keeps the same data in one small JSON file in the app folder instead.
package eu.kanade.tachiyomi.data.library.anime

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import logcat.LogPriority
import org.json.JSONArray
import org.json.JSONObject
import tachiyomi.core.common.util.system.logcat
import java.io.File

data class AnimeUpdateError(
    val animeId: Long,
    val title: String,
    val sourceId: Long,
    val message: String,
    val timestamp: Long,
)

object AnimeUpdateErrorStore {
    private const val FILE_NAME = "anime_update_errors.json"
    private const val MAX_ERRORS = 200

    private val mutableErrors = MutableStateFlow<List<AnimeUpdateError>>(emptyList())
    val errors: StateFlow<List<AnimeUpdateError>> = mutableErrors.asStateFlow()

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    /**
     * Reads the saved errors. Call it before showing the list.
     */
    @Synchronized
    fun load(context: Context) {
        val file = file(context)
        if (!file.exists()) {
            mutableErrors.value = emptyList()
            return
        }
        runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).map { index ->
                val json = array.getJSONObject(index)
                AnimeUpdateError(
                    animeId = json.getLong("animeId"),
                    title = json.getString("title"),
                    sourceId = json.getLong("sourceId"),
                    message = json.getString("message"),
                    timestamp = json.getLong("timestamp"),
                )
            }
        }
            .onSuccess { mutableErrors.value = it }
            .onFailure { logcat(LogPriority.ERROR, it) }
    }

    /**
     * Adds the failed anime to the list and writes the file once. When the same anime fails
     * again, the new error replaces the old one.
     */
    @Synchronized
    fun recordAll(context: Context, errors: List<AnimeUpdateError>) {
        if (errors.isEmpty()) return
        val newIds = errors.map { it.animeId }.toSet()
        val updated = mutableErrors.value
            .filterNot { it.animeId in newIds }
            .plus(errors)
            .sortedByDescending { it.timestamp }
            .take(MAX_ERRORS)
        mutableErrors.value = updated
        save(context, updated)
    }

    @Synchronized
    fun remove(context: Context, animeIds: Collection<Long>) {
        val updated = mutableErrors.value.filterNot { it.animeId in animeIds }
        mutableErrors.value = updated
        save(context, updated)
    }

    @Synchronized
    fun clear(context: Context) {
        mutableErrors.value = emptyList()
        save(context, emptyList())
    }

    private fun save(context: Context, errors: List<AnimeUpdateError>) {
        runCatching {
            val array = JSONArray()
            errors.forEach { error ->
                array.put(
                    JSONObject().apply {
                        put("animeId", error.animeId)
                        put("title", error.title)
                        put("sourceId", error.sourceId)
                        put("message", error.message)
                        put("timestamp", error.timestamp)
                    },
                )
            }
            file(context).writeText(array.toString())
        }.onFailure { logcat(LogPriority.ERROR, it) }
    }
}
// FOX <--
