package eu.kanade.tachiyomi.data.testutil

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Small HTTP/1.1 test server on 127.0.0.1, so OkHttp code can be tested without the Android stack
 * or an extra dependency. Each response closes its connection.
 */
class LocalHttpServer(
    private val handler: (Request) -> Response,
) : AutoCloseable {

    data class Request(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: ByteArray,
    ) {
        fun header(name: String): String? = headers[name.lowercase()]
    }

    data class Response(
        val code: Int,
        val headers: Map<String, String> = emptyMap(),
        val body: ByteArray = ByteArray(0),
    )

    private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "local-http-server").apply { isDaemon = true }
    }
    private val closed = java.util.concurrent.atomic.AtomicBoolean(false)

    val requests: MutableList<Request> = CopyOnWriteArrayList()
    val url: String = "http://127.0.0.1:${serverSocket.localPort}"

    init {
        executor.execute {
            while (!closed.get()) {
                try {
                    serverSocket.accept().use { client ->
                        val request = readRequest(client.getInputStream()) ?: return@use
                        requests += request
                        writeResponse(client.getOutputStream(), handler(request))
                    }
                } catch (e: IOException) {
                    if (!closed.get()) e.printStackTrace()
                }
            }
        }
    }

    override fun close() {
        closed.set(true)
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    private fun readRequest(input: InputStream): Request? {
        val headerBytes = ByteArrayOutputStream()
        var matched = 0
        while (matched < 4) {
            val byte = input.read()
            if (byte == -1) return null
            headerBytes.write(byte)
            matched = when {
                byte == '\r'.code && (matched == 0 || matched == 2) -> matched + 1
                byte == '\n'.code && (matched == 1 || matched == 3) -> matched + 1
                byte == '\r'.code -> 1
                else -> 0
            }
        }
        val lines = headerBytes.toString(Charsets.ISO_8859_1.name())
            .split("\r\n")
            .filter { it.isNotEmpty() }
        val requestLine = lines.first().split(" ")
        val headers = lines.drop(1).associate { line ->
            val separator = line.indexOf(':')
            line.substring(0, separator).trim().lowercase() to line.substring(separator + 1).trim()
        }
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val body = ByteArray(contentLength)
        var read = 0
        while (read < contentLength) {
            val count = input.read(body, read, contentLength - read)
            if (count == -1) break
            read += count
        }
        return Request(
            method = requestLine[0],
            path = requestLine[1],
            headers = headers,
            body = body.copyOf(read),
        )
    }

    private fun writeResponse(output: OutputStream, response: Response) {
        val reason = REASONS[response.code] ?: "Status"
        val headerText = buildString {
            append("HTTP/1.1 ${response.code} $reason\r\n")
            response.headers.forEach { (name, value) -> append("$name: $value\r\n") }
            append("Content-Length: ${response.body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headerText.toByteArray(Charsets.ISO_8859_1))
        output.write(response.body)
        output.flush()
    }

    companion object {
        private val REASONS = mapOf(
            200 to "OK",
            201 to "Created",
            401 to "Unauthorized",
            404 to "Not Found",
            405 to "Method Not Allowed",
            409 to "Conflict",
            412 to "Precondition Failed",
            500 to "Internal Server Error",
        )
    }
}
