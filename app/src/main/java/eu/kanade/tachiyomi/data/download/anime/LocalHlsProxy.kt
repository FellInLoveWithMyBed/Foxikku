package eu.kanade.tachiyomi.data.download.anime

import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Local HTTP proxy for HLS inputs.
 *
 * FFmpeg 9.1 verifies TLS by default, but the HLS demuxer does not pass `-ca_file` to segment
 * requests. OkHttp uses the Android CA store, so FFmpeg gets plain HTTP URLs from this proxy.
 */
class LocalHlsProxy(
    private val client: OkHttpClient,
    private val headers: Headers,
) : Closeable {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val nextId = AtomicInteger()
    private val targets = ConcurrentHashMap<String, String>()

    init {
        executor.execute {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: IOException) {
                    return@execute
                }
                executor.execute { handle(socket) }
            }
        }
    }

    /**
     * Returns a local URL for [originalUrl]. The file name is kept, so FFmpeg extension checks pass.
     */
    fun localUrl(originalUrl: String): String {
        val absolute = originalUrl.replace(" ", "%20")
        val id = "p${nextId.incrementAndGet()}"
        targets[id] = absolute
        return "http://127.0.0.1:${server.localPort}/$id/${fileName(absolute)}"
    }

    override fun close() {
        runCatching { server.close() }
        executor.shutdownNow()
    }

    private fun handle(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 15000
                val input = BufferedInputStream(s.getInputStream())
                val requestLine = readLine(input) ?: return
                val path = requestLine.split(" ").getOrNull(1)?.substringBefore('?') ?: return
                var range: String? = null
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        range = line.substringAfter(':').trim()
                    }
                }
                val id = path.trim('/').substringBefore('/')
                val original = targets[id]
                if (original == null) {
                    respondText(s, 404, "Not found")
                    return
                }
                val builder = Request.Builder().url(original)
                headers.forEach { (name, value) -> runCatching { builder.header(name, value) } }
                if (range != null) builder.header("Range", range)
                val call = try {
                    client.newCall(builder.build()).execute()
                } catch (e: IOException) {
                    // TLS or network failure on the origin: tell FFmpeg instead of dropping the socket
                    respondText(s, 502, "Upstream fetch failed: ${e.message ?: e.javaClass.simpleName}")
                    return
                }
                call.use { response ->
                    if (!response.isSuccessful) {
                        respondText(s, response.code, "Upstream error ${response.code}")
                        return
                    }
                    val body = response.body
                    val contentType = response.header("Content-Type").orEmpty()
                    val out = s.getOutputStream()
                    val responseUrl = response.request.url.toString()
                    if (isPlaylist(responseUrl, contentType)) {
                        val text = body.string()
                        val bytes = rewritePlaylist(text, responseUrl).toByteArray()
                        val head = "HTTP/1.1 200 OK\r\nContent-Type: application/vnd.apple.mpegurl\r\n" +
                            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        out.write(head.toByteArray())
                        out.write(bytes)
                        out.flush()
                    } else {
                        val status = if (response.code == 206) "206 Partial Content" else "200 OK"
                        val head = buildString {
                            append("HTTP/1.1 $status\r\n")
                            append("Content-Type: ${contentType.ifEmpty { "application/octet-stream" }}\r\n")
                            if (body.contentLength() >= 0) {
                                append("Content-Length: ${body.contentLength()}\r\n")
                            }
                            response.header("Content-Range")?.let { append("Content-Range: $it\r\n") }
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(head.toByteArray())
                        val buffer = ByteArray(32 * 1024)
                        body.byteStream().use { src ->
                            while (!server.isClosed) {
                                val read = src.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                        out.flush()
                    }
                }
            } catch (_: IOException) {
                // FFmpeg closed the connection or the proxy is shutting down
            }
        }
    }

    private fun rewritePlaylist(text: String, playlistUrl: String): String {
        return text.lineSequence().joinToString("\n") { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> raw

                line.startsWith("#") -> URI_ATTRIBUTE.replace(raw) { match ->
                    "URI=\"${localUrl(resolve(playlistUrl, match.groupValues[1]))}\""
                }

                else -> localUrl(resolve(playlistUrl, line))
            }
        }
    }

    private fun resolve(baseUrl: String, reference: String): String {
        return URI(baseUrl).resolve(reference.trim()).toString()
    }

    private fun isPlaylist(url: String, contentType: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return path.endsWith(".m3u8") || path.endsWith(".m3u") || contentType.contains("mpegurl", true)
    }

    private fun fileName(url: String): String {
        val name = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return name.takeIf { it.isNotBlank() && it.none { c -> c == '/' || c == '\\' || c.isWhitespace() } }
            ?: "segment"
    }

    private fun respondText(socket: Socket, code: Int, text: String) {
        val bytes = text.toByteArray()
        val head = "HTTP/1.1 $code Error\r\nContent-Type: text/plain\r\nContent-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        val out = socket.getOutputStream()
        out.write(head.toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun readLine(input: InputStream): String? {
        val line = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) return if (line.isEmpty()) null else line.toString()
            if (b == '\n'.code) return line.toString().trimEnd('\r')
            line.append(b.toChar())
            if (line.length > 8192) return null
        }
    }

    companion object {
        private val URI_ATTRIBUTE = Regex("URI=\"([^\"]+)\"")
    }
}
