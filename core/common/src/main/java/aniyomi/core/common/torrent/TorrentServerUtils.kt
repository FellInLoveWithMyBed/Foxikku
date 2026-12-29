package aniyomi.core.common.torrent

import aniyomi.core.common.torrent.model.Torrent
import xyz.secozzi.torrserver.TorrServer
import java.io.File
import java.net.URLEncoder
import kotlin.text.split

class TorrentServerUtils(
    preferences: TorrentPreferences,
    private val api: TorrentServerApi,
) {
    private val animeTrackers = preferences.torrServerTrackers().get()
        .split("\n")
        .joinToString(",\n")

    fun setTrackersList() {
        TorrServer.addTrackers(animeTrackers)
    }

    /**
     * Builds the local torrent server play link for one file of [torr].
     *
     * [fileIndex] is the 0-based file position used by torrent extensions in the magnet
     * `index` parameter (Torrentio `fileIdx`). The bundled TorrServer numbers the files from 1
     * (first file id is 1), so the file id is `fileIndex + 1`. The server then answers with the
     * file for that id. An id it does not know gets `HTTP 200` with an empty body.
     */
    fun getTorrentPlayLink(torr: Torrent, fileIndex: Int): String {
        val fileId = fileIndex + 1
        val file = torr.fileStats?.firstOrNull {
            it.id == fileId
        }
        val name = file?.let { File(it.path).name } ?: torr.title
        return "http://127.0.0.1:${api.getPort()}/stream/${name.urlEncode()}?link=${torr.hash}&index=$fileId&play"
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, "utf8")
}
