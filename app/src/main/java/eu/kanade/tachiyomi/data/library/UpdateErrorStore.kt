// FOX -->
// Failed-update list for the in-app error screens, ported from Komikku.
//
// Komikku keeps the failed updates in a SQL table. A new table needs a database migration, so
// Foxikku keeps the same data in one small JSON file in the app folder instead. Manga and anime
// share this class. Each one writes its own file.
package eu.kanade.tachiyomi.data.library

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import logcat.LogPriority
import org.json.JSONArray
import org.json.JSONObject
import tachiyomi.core.common.util.system.logcat
import java.io.File

data class UpdateError(
    val entryId: Long,
    val title: String,
    val sourceId: Long,
    val message: String,
    val timestamp: Long,
)

class UpdateErrorStore(private val fileName: String) {
    private val mutableErrors = MutableStateFlow<List<UpdateError>>(emptyList())
    val errors: StateFlow<List<UpdateError>> = mutableErrors.asStateFlow()

    private fun file(context: Context) = File(context.filesDir, fileName)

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
                UpdateError(
                    // The first build of Foxikku wrote "animeId" or "mangaId". Read both.
                    entryId = when {
                        json.has("entryId") -> json.getLong("entryId")
                        json.has("mangaId") -> json.getLong("mangaId")
                        else -> json.optLong("animeId")
                    },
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
     * Adds the failed entries to the list and writes the file once. When the same entry fails
     * again, the new error replaces the old one.
     */
    @Synchronized
    fun recordAll(context: Context, errors: List<UpdateError>) {
        if (errors.isEmpty()) return
        val newIds = errors.map { it.entryId }.toSet()
        val updated = mutableErrors.value
            .filterNot { it.entryId in newIds }
            .plus(errors)
            .sortedByDescending { it.timestamp }
            .take(MAX_ERRORS)
        mutableErrors.value = updated
        save(context, updated)
    }

    @Synchronized
    fun remove(context: Context, entryIds: Collection<Long>) {
        val updated = mutableErrors.value.filterNot { it.entryId in entryIds }
        mutableErrors.value = updated
        save(context, updated)
    }

    @Synchronized
    fun clear(context: Context) {
        mutableErrors.value = emptyList()
        save(context, emptyList())
    }

    private fun save(context: Context, errors: List<UpdateError>) {
        runCatching {
            val array = JSONArray()
            errors.forEach { error ->
                array.put(
                    JSONObject().apply {
                        put("entryId", error.entryId)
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

    private companion object {
        const val MAX_ERRORS = 200
    }
}

object UpdateErrorStores {
    /** Errors of the last anime library update. */
    val anime = UpdateErrorStore("anime_update_errors.json")

    /** Errors of the last manga library update. */
    val manga = UpdateErrorStore("manga_update_errors.json")
}
// FOX <--
