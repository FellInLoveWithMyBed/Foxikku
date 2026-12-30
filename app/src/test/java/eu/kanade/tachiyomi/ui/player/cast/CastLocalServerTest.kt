package eu.kanade.tachiyomi.ui.player.cast

import eu.kanade.tachiyomi.data.testutil.LocalHttpServer
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class CastLocalServerTest {

    private val content = ByteArray(1000) { (it % 251).toByte() }
    private val opened = mutableListOf<String>()
    private val server = CastLocalServer { url ->
        opened += url
        if (url == "content://test/ep.mkv") {
            CastLocalServer.LocalFile(
                length = content.size.toLong(),
                contentType = "video/x-matroska",
                open = { ByteArrayInputStream(content) },
            )
        } else {
            null
        }
    }

    @AfterEach
    fun tearDown() {
        server.stop()
    }

    private data class Reply(val code: Int, val body: ByteArray, val headers: Map<String, String>)

    private fun get(path: String, headers: Map<String, String> = emptyMap()): Reply {
        val connection = URL("http://127.0.0.1:${server.listeningPort}$path").openConnection() as HttpURLConnection
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        val body = stream?.use { it.readBytes() } ?: ByteArray(0)
        val replyHeaders = connection.headerFields
            .filterKeys { it != null }
            .mapKeys { it.key.lowercase() }
            .mapValues { it.value.firstOrNull() ?: "" }
        connection.disconnect()
        return Reply(code, body, replyHeaders)
    }

    @Test
    fun `a local file is served whole and in byte ranges`() {
        server.ensureStarted() shouldBe true
        val path = server.registerFile("content://test/ep.mkv", "ep.mkv")!!

        val whole = get(path)
        whole.code shouldBe 200
        whole.headers["content-type"] shouldBe "video/x-matroska"
        whole.headers["accept-ranges"] shouldBe "bytes"
        whole.body shouldBe content

        val middle = get(path, mapOf("Range" to "bytes=100-199"))
        middle.code shouldBe 206
        middle.headers["content-range"] shouldBe "bytes 100-199/1000"
        middle.body shouldBe content.copyOfRange(100, 200)

        val tail = get(path, mapOf("Range" to "bytes=-10"))
        tail.code shouldBe 206
        tail.headers["content-range"] shouldBe "bytes 990-999/1000"
        tail.body shouldBe content.copyOfRange(990, 1000)

        val bad = get(path, mapOf("Range" to "bytes=5000-"))
        bad.code shouldBe 416
        bad.headers["content-range"] shouldBe "bytes */1000"
    }

    @Test
    fun `unknown or unreadable files are not registered and unknown paths are 404`() {
        server.ensureStarted() shouldBe true

        server.registerFile("content://test/missing.mkv", "missing.mkv") shouldBe null
        get("/file/999/none.mkv").code shouldBe 404
        get("/something").code shouldBe 404
    }

    @Test
    fun `a phone link is passed on with its range header`() {
        server.ensureStarted() shouldBe true
        LocalHttpServer { request ->
            val data = ByteArray(500) { it.toByte() }
            val range = request.header("range")
            if (range == "bytes=100-199") {
                LocalHttpServer.Response(
                    code = 206,
                    headers = mapOf(
                        "Content-Type" to "video/x-matroska",
                        "Content-Range" to "bytes 100-199/500",
                    ),
                    body = data.copyOfRange(100, 200),
                )
            } else {
                LocalHttpServer.Response(
                    code = 200,
                    headers = mapOf("Content-Type" to "video/mp4"),
                    body = data,
                )
            }
        }.use { upstream ->
            val target = "${upstream.url}/stream/ep.mkv?link=a&play"
            val path = "/proxy?url=${URLEncoder.encode(target, "UTF-8")}"

            val whole = get(path)
            whole.code shouldBe 200
            whole.headers["content-type"] shouldBe "video/mp4"
            whole.body.size shouldBe 500

            val part = get(path, mapOf("Range" to "bytes=100-199"))
            part.code shouldBe 206
            part.headers["content-type"] shouldBe "video/x-matroska"
            part.headers["content-range"] shouldBe "bytes 100-199/500"
            part.body.size shouldBe 100

            upstream.requests.last().path shouldBe "/stream/ep.mkv?link=a&play"
            upstream.requests.last().header("range") shouldBe "bytes=100-199"
        }
    }

    @Test
    fun `the proxy only passes on links to the phone itself`() {
        server.ensureStarted() shouldBe true

        val external = URLEncoder.encode("http://example.com/ep.mp4", "UTF-8")
        get("/proxy?url=$external").code shouldBe 400
        get("/proxy").code shouldBe 400
    }

    @Test
    fun `a file link on disk is served too`() {
        val file = File.createTempFile("cast-test", ".mp4")
        try {
            val data = ByteArray(64) { it.toByte() }
            file.writeBytes(data)
            val diskServer = CastLocalServer { url ->
                if (url.startsWith("file://") && url.endsWith(".mp4")) {
                    CastLocalServer.LocalFile(
                        length = file.length(),
                        contentType = CastUrlPolicy.videoContentType(url),
                        open = { file.inputStream() },
                    )
                } else {
                    null
                }
            }
            try {
                diskServer.ensureStarted() shouldBe true
                val path = diskServer.registerFile("file://${file.absolutePath}", file.name)!!
                path shouldStartWith "/file/"

                val url = "http://127.0.0.1:${diskServer.listeningPort}$path"
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.responseCode shouldBe 200
                connection.inputStream.use { it.readBytes() } shouldBe data
                connection.disconnect()
            } finally {
                diskServer.stop()
            }
        } finally {
            file.delete()
        }
    }
}
