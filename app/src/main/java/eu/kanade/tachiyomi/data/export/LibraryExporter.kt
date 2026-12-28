package eu.kanade.tachiyomi.data.export

import android.content.Context
import android.net.Uri
// FOX --> export replace guard (Komikku and Anikku, 27 Dec 2026)
import com.hippo.unifile.UniFile
// FOX <--
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
// FOX --> export replace guard
import okio.buffer
import okio.source
import tachiyomi.core.common.util.system.logcat
// FOX <--
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

enum class ExportEntryType {
    MANGA,
    ANIME,
}

data class ExportEntry(
    val type: ExportEntryType,
    val title: String,
    val author: String?,
    val artist: String?,
) {
    companion object {
        fun Anime.toExportEntry(): ExportEntry = ExportEntry(
            title = this.title,
            type = ExportEntryType.ANIME,
            author = this.author,
            artist = this.artist,
        )

        fun Manga.toExportEntry(): ExportEntry = ExportEntry(
            title = this.title,
            type = ExportEntryType.MANGA,
            author = this.author,
            artist = this.artist,
        )
    }
}

object LibraryExporter {

    data class ExportOptions(
        val includeTitle: Boolean,
        val includeType: Boolean,
        val includeAuthor: Boolean,
        val includeArtist: Boolean,
    )

    suspend fun exportToCsv(
        context: Context,
        uri: Uri,
        favorites: List<ExportEntry>,
        options: ExportOptions,
        onExportComplete: () -> Unit,
    ) {
        withContext(Dispatchers.IO) {
            // FOX --> export replace guard (Komikku and Anikku, 27 Dec 2026)
            val csvData = generateCsvData(favorites, options).toByteArray()
            val file = UniFile.fromUri(context, uri) ?: throw java.io.IOException("Can't write to $uri")
            replaceContent(file, csvData)
            // FOX <--
            onExportComplete()
        }
    }

    // FOX --> export replace guard (Komikku and Anikku, 27 Dec 2026)
    /** Kept in memory while exporting, since the storage may be full. */
    private const val MAX_RESTORABLE_SIZE = 8L * 1024 * 1024

    /**
     * Opening [file] empties it, so when the new content can't be written, an earlier export that was picked to be
     * replaced is put back. A file over [MAX_RESTORABLE_SIZE] is no library export, and is replaced without that.
     */
    internal fun replaceContent(file: UniFile, content: ByteArray) {
        val previousContent = try {
            file.openInputStream().source().buffer().use {
                // request() is true when there is more than the limit, reading no further than that
                if (it.request(MAX_RESTORABLE_SIZE + 1)) null else it.readByteArray()
            }
        } catch (e: Exception) {
            // Some providers only let the file be written, which is no reason to refuse the export
            logcat { "Can't read the file to replace, it won't be restored if the export fails" }
            null
        }
        var opened = false
        try {
            // Unlike ContentResolver's, UniFile's stream truncates a file picked to be replaced
            file.openOutputStream().use {
                opened = true
                it.write(content)
            }
        } catch (e: Exception) {
            if (previousContent != null) {
                try {
                    // A file that failed to open is untouched unless it is now empty, and opening it again would only put
                    // it at risk. Once it was opened, reading it proves nothing: a provider may save it after closing.
                    val isIntact = !opened &&
                        runCatching { file.openInputStream().use { it.read() != -1 } }.getOrDefault(false)
                    if (!isIntact) file.openOutputStream().use { it.write(previousContent) }
                } catch (restoreError: Exception) {
                    e.addSuppressed(restoreError)
                }
            }
            throw e
        }
    }
    // FOX <--

    private val escapeRequired = listOf("\r", "\n", "\"", ",")

    private fun generateCsvData(favorites: List<ExportEntry>, options: ExportOptions): String {
        val columnSize = listOf(
            options.includeTitle,
            options.includeType,
            options.includeAuthor,
            options.includeArtist,
        )
            .count { it }

        val rows = buildList(favorites.size) {
            favorites.forEach { entry ->
                buildList(columnSize) {
                    if (options.includeTitle) add(entry.title)
                    if (options.includeType) add(entry.type.name.lowercase())
                    if (options.includeAuthor) add(entry.author)
                    if (options.includeArtist) add(entry.artist)
                }
                    .let(::add)
            }
        }
        return rows.joinToString("\r\n") { columns ->
            columns.joinToString(",") columns@{ column ->
                if (column.isNullOrBlank()) return@columns ""
                if (escapeRequired.any { column.contains(it) }) {
                    column.replace("\"", "\"\"").let { "\"$it\"" }
                } else {
                    column
                }
            }
        }
    }
}
