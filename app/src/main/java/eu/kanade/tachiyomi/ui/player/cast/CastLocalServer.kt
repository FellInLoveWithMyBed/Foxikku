// FOX --> Chromecast: small HTTP server on the phone, so the TV can read local files and the
// torrent stream (127.0.0.1) over the local network
package eu.kanade.tachiyomi.ui.player.cast

import android.content.Context
import android.net.Uri
import fi.iki.elonen.NanoHTTPD
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Serves what the Chromecast cannot reach by itself:
 * - `/file/<id>/<name>`: a registered local file (`content://`, `file://` or a plain path), with
 *   range support so the TV can seek;
 * - `/proxy?url=<encoded>`: passes a request on to a link on the phone (127.0.0.1 / localhost,
 *   the torrent server), keeping the range header.
 *
 * It listens on all network interfaces; the phone's IPv4 address is added by [CastUrlResolver].
 */
class CastLocalServer(
    private val openFile: (String) -> LocalFile?,
) : NanoHTTPD(0) {
    /** A local file the server can stream to the TV. */
    class LocalFile(
        val length: Long,
        val contentType: String,
        val open: () -> InputStream,
    )

    private val files = ConcurrentHashMap<String, String>()
    private val nextId = AtomicInteger(0)

    /** Starts the server if it is not running yet. Returns true when it listens. */
    @Synchronized
    fun ensureStarted(): Boolean {
        if (isAlive) return true
        return try {
            start()
            true
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e) { "Cast server could not start" }
            false
        }
    }

    /** Remembers a local link and returns the path the TV must request. Null when it cannot be read. */
    fun registerFile(localUrl: String, name: String): String? {
        val file = openFile(localUrl) ?: return null
        val readable = runCatching { file.open().use { true } }.getOrDefault(false)
        if (!readable) return null
        val id = nextId.incrementAndGet().toString()
        files[id] = localUrl
        return "/file/$id/${name.ifBlank { "video" }}"
    }

    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.uri.startsWith("/file/") -> serveFile(session)
                session.uri == "/proxy" -> serveProxy(session)
                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Cast server request failed: ${session.uri}" }
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Error")
        }
    }

    private fun serveFile(session: IHTTPSession): Response {
        val id = session.uri.removePrefix("/file/").substringBefore('/')
        val localUrl = files[id]
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        val file = openFile(localUrl)
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        val length = file.length
        if (length <= 0) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }

        return when (val range = ByteRange.parse(session.headers["range"], length)) {
            null -> {
                val response = newFixedLengthResponse(
                    Response.Status.OK,
                    file.contentType,
                    openBounded(file, 0, length),
                    length,
                )
                response.addHeader("Accept-Ranges", "bytes")
                response
            }

            ByteRange.Result.Unsatisfiable -> {
                val response = newFixedLengthResponse(
                    Response.Status.RANGE_NOT_SATISFIABLE,
                    MIME_PLAINTEXT,
                    "",
                )
                response.addHeader("Content-Range", "bytes */$length")
                response
            }

            is ByteRange.Result.Ok -> {
                val response = newFixedLengthResponse(
                    Response.Status.PARTIAL_CONTENT,
                    file.contentType,
                    openBounded(file, range.start, range.length),
                    range.length,
                )
                response.addHeader("Accept-Ranges", "bytes")
                response.addHeader("Content-Range", "bytes ${range.start}-${range.endInclusive}/$length")
                response
            }
        }
    }

    private fun serveProxy(session: IHTTPSession): Response {
        val target = session.parameters["url"]?.firstOrNull()
            ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Missing url")
        if (CastUrlPolicy.kindOf(target) != CastUrlPolicy.Kind.LOOPBACK) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Only phone links")
        }

        val connection = (URL(target).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 0
            instanceFollowRedirects = true
            session.headers["range"]?.let { setRequestProperty("Range", it) }
        }
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
            connection.disconnect()
            return newFixedLengthResponse(statusFor(code), MIME_PLAINTEXT, "Upstream error $code")
        }

        val mime = connection.contentType
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "application/octet-stream"
        val status = if (code == HttpURLConnection.HTTP_PARTIAL) {
            Response.Status.PARTIAL_CONTENT
        } else {
            Response.Status.OK
        }
        val length = connection.contentLengthLong
        val body = connection.inputStream
        val response = if (length >= 0) {
            newFixedLengthResponse(status, mime, body, length)
        } else {
            newChunkedResponse(status, mime, body)
        }
        response.addHeader("Accept-Ranges", "bytes")
        connection.getHeaderField("Content-Range")?.let { response.addHeader("Content-Range", it) }
        return response
    }

    private fun openBounded(file: LocalFile, start: Long, length: Long): InputStream {
        val stream = file.open()
        try {
            skipFully(stream, start)
        } catch (e: IOException) {
            stream.close()
            throw e
        }
        return BoundedInputStream(stream, length)
    }

    private fun skipFully(stream: InputStream, count: Long) {
        var left = count
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (left > 0) {
            val read = stream.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (read < 0) throw IOException("File is shorter than its length")
            left -= read
        }
    }

    private fun statusFor(code: Int): Response.IStatus =
        Response.Status.values().firstOrNull { it.requestStatus == code } ?: Response.Status.INTERNAL_ERROR

    private class BoundedInputStream(
        stream: InputStream,
        private var left: Long,
    ) : FilterInputStream(stream) {
        override fun read(): Int {
            if (left <= 0) return -1
            val value = super.read()
            if (value >= 0) left--
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val read = super.read(b, off, minOf(len.toLong(), left).toInt())
            if (read > 0) left -= read
            return read
        }

        override fun skip(n: Long): Long {
            val skipped = super.skip(minOf(n, left))
            left -= skipped
            return skipped
        }
    }

    companion object {
        fun forContext(context: Context): CastLocalServer = CastLocalServer { url ->
            openLocal(context.applicationContext, url)
        }

        private fun openLocal(context: Context, url: String): LocalFile? {
            val contentType = CastUrlPolicy.videoContentType(url)
            return if (url.startsWith("content://")) {
                val uri = Uri.parse(url)
                val length = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                if (length <= 0) {
                    null
                } else {
                    LocalFile(length, contentType) {
                        context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $url")
                    }
                }
            } else {
                val path = if (url.startsWith("file://")) Uri.parse(url).path else url
                val file = path?.let { File(it) }
                if (file == null || !file.isFile || !file.canRead()) {
                    null
                } else {
                    LocalFile(file.length(), contentType) { FileInputStream(file) }
                }
            }
        }
    }
}
// FOX <--
