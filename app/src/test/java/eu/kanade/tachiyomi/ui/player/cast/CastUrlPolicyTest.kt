package eu.kanade.tachiyomi.ui.player.cast

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CastUrlPolicyTest {

    @Test
    fun `plain network links go to the TV as they are`() {
        CastUrlPolicy.kindOf("https://host/manifest/abc/playlist.m3u8") shouldBe CastUrlPolicy.Kind.DIRECT
        CastUrlPolicy.kindOf("http://10.0.2.2:8099/clip.mp4") shouldBe CastUrlPolicy.Kind.DIRECT
        CastUrlPolicy.kindOf("HTTP://example.com/ep.mp4") shouldBe CastUrlPolicy.Kind.DIRECT
    }

    @Test
    fun `links on the phone itself need the local server`() {
        CastUrlPolicy.kindOf("http://127.0.0.1:8090/stream/ep.mkv?link=a&index=1&play") shouldBe
            CastUrlPolicy.Kind.LOOPBACK
        CastUrlPolicy.kindOf("http://localhost:8080/stream/ep.mkv") shouldBe CastUrlPolicy.Kind.LOOPBACK
        CastUrlPolicy.kindOf("http://[::1]:8080/ep.mp4") shouldBe CastUrlPolicy.Kind.LOOPBACK
        // a host that only starts with the loopback text is a normal host
        CastUrlPolicy.kindOf("http://127.0.0.1.example.com/ep.mp4") shouldBe CastUrlPolicy.Kind.DIRECT
    }

    @Test
    fun `files on the phone need the local server`() {
        val document = "content://com.android.externalstorage.documents/document/primary%3AFoxikku%2Fep.mkv"
        CastUrlPolicy.kindOf(document) shouldBe CastUrlPolicy.Kind.LOCAL
        CastUrlPolicy.kindOf("file:///storage/emulated/0/Foxikku/ep.mp4") shouldBe CastUrlPolicy.Kind.LOCAL
        CastUrlPolicy.kindOf("/storage/emulated/0/Foxikku/ep.mp4") shouldBe CastUrlPolicy.Kind.LOCAL
    }

    @Test
    fun `links the TV cannot open are unsupported`() {
        CastUrlPolicy.kindOf("magnet:?xt=urn:btih:abc&index=0") shouldBe CastUrlPolicy.Kind.UNSUPPORTED
        CastUrlPolicy.kindOf("rtmp://example.com/live/stream") shouldBe CastUrlPolicy.Kind.UNSUPPORTED
        CastUrlPolicy.kindOf("data:video/mp4;base64,AAAA") shouldBe CastUrlPolicy.Kind.UNSUPPORTED
        CastUrlPolicy.kindOf("") shouldBe CastUrlPolicy.Kind.UNSUPPORTED
    }

    @Test
    fun `video content types follow the extension`() {
        CastUrlPolicy.videoContentType("https://host/playlist.m3u8?token=1") shouldBe "application/x-mpegURL"
        CastUrlPolicy.videoContentType("https://host/manifest.mpd") shouldBe "application/dash+xml"
        CastUrlPolicy.videoContentType("http://192.168.1.5:1234/file/1/ep.mkv") shouldBe "video/x-matroska"
        CastUrlPolicy.videoContentType("http://192.168.1.5:1234/file/1/ep.mp4") shouldBe "video/mp4"
        CastUrlPolicy.videoContentType("http://192.168.1.5:1234/file/1/ep.webm") shouldBe "video/webm"
        CastUrlPolicy.videoContentType("http://192.168.1.5:1234/stream/play") shouldBe "video/mp4"
    }

    @Test
    fun `subtitle tracks always get a content type`() {
        CastUrlPolicy.subtitleContentType("https://host/en.vtt") shouldBe "text/vtt"
        CastUrlPolicy.subtitleContentType("https://host/en.srt") shouldBe "application/x-subrip"
        CastUrlPolicy.subtitleContentType("https://host/en.ass") shouldBe "text/x-ssa"
        CastUrlPolicy.subtitleContentType("http://192.168.1.5:1234/proxy?url=x") shouldBe "text/vtt"
    }

    @Test
    fun `file names keep a safe name with the extension`() {
        val document = "content://com.android.externalstorage.documents/document/" +
            "primary%3AFoxikku%2FEpisode%201%20-%20plain.mkv"
        CastUrlPolicy.fileName(document) shouldBe "Episode1-plain.mkv"
        CastUrlPolicy.fileName("file:///storage/emulated/0/Foxikku/My%20Show/ep_02.mp4") shouldBe "ep_02.mp4"
        CastUrlPolicy.fileName("http://192.168.1.5:1234/file/1/play") shouldBe "play"
        CastUrlPolicy.fileName("http://192.168.1.5:1234/") shouldBe "video"
    }
}
