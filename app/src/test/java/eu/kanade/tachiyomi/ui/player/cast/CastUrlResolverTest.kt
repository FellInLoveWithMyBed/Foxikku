package eu.kanade.tachiyomi.ui.player.cast

import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream

class CastUrlResolverTest {

    private val server = CastLocalServer { url ->
        if (url.startsWith("content://")) {
            CastLocalServer.LocalFile(16, "video/mp4", open = { ByteArrayInputStream(ByteArray(16)) })
        } else {
            null
        }
    }

    @AfterEach
    fun tearDown() {
        server.stop()
    }

    private fun resolver(ip: String?) = CastUrlResolver(server) { ip }

    @Test
    fun `a network stream stays as it is and needs no server`() {
        val video = Video(videoUrl = "https://host/ep.m3u8")

        val result = resolver(ip = null).prepare(video)

        result shouldBe CastUrlResolver.Result.Ready(video)
        server.isAlive shouldBe false
    }

    @Test
    fun `a torrent stream on the phone goes through the proxy on the local network`() {
        val video = Video(
            videoUrl = "http://127.0.0.1:8090/stream/ep.mkv?link=abc&index=0",
            subtitleTracks = listOf(
                Track("http://127.0.0.1:8090/stream/ep.mkv?link=abc&sub=en", "en"),
                Track("https://host/remote.vtt", "it"),
                Track("magnet:?xt=urn:btih:abc", "bad"),
            ),
        )

        val result = resolver("192.168.1.50").prepare(video)

        val ready = result as CastUrlResolver.Result.Ready
        val port = server.listeningPort
        val proxyStart = "http://192.168.1.50:$port/proxy?url=http%3A%2F%2F127.0.0.1%3A8090%2F"
        ready.video.videoUrl shouldStartWith proxyStart
        CastUrlPolicy.kindOf(ready.video.videoUrl) shouldBe CastUrlPolicy.Kind.DIRECT
        ready.video.subtitleTracks.map { it.lang } shouldBe listOf("en", "it")
        ready.video.subtitleTracks[0].url shouldStartWith "http://192.168.1.50:$port/proxy?url="
        ready.video.subtitleTracks[1].url shouldBe "https://host/remote.vtt"
    }

    @Test
    fun `a local file is served by the phone server`() {
        val video = Video(
            videoUrl = "content://media/external/video/media/42",
            subtitleTracks = listOf(Track("content://media/external/video/media/43", "en")),
        )

        val ready = resolver("10.0.0.7").prepare(video) as CastUrlResolver.Result.Ready

        ready.video.videoUrl shouldStartWith "http://10.0.0.7:${server.listeningPort}/file/"
        ready.video.subtitleTracks.single().url shouldStartWith "http://10.0.0.7:${server.listeningPort}/file/"
    }

    @Test
    fun `phone content without a local network fails clearly`() {
        resolver(ip = null).prepare(Video(videoUrl = "http://127.0.0.1:8090/stream/ep.mkv")) shouldBe
            CastUrlResolver.Result.NoLocalNetwork
        resolver(ip = null).prepare(Video(videoUrl = "content://media/external/video/media/42")) shouldBe
            CastUrlResolver.Result.NoLocalNetwork
    }

    @Test
    fun `a stream the TV cannot open is not supported`() {
        resolver("10.0.0.7").prepare(Video(videoUrl = "magnet:?xt=urn:btih:abc")) shouldBe
            CastUrlResolver.Result.NotSupported
    }
}
