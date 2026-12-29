package aniyomi.core.common.torrent

import aniyomi.core.common.torrent.model.FileStats
import aniyomi.core.common.torrent.model.Torrent
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class TorrentServerUtilsTest {

    private fun createUtils(): TorrentServerUtils {
        val trackers = mockk<Preference<String>>()
        every { trackers.get() } returns ""
        val store = mockk<PreferenceStore>()
        every { store.getString(any(), any()) } returns trackers
        val api = mockk<TorrentServerApi>()
        every { api.getPort() } returns 8090
        return TorrentServerUtils(TorrentPreferences(store), api)
    }

    private val multiFileTorrent = Torrent(
        title = "TBBT EDGE2020",
        hash = "3433b5fd5636d75a0bee22ea6bc9fef93d201d19",
        fileStats = listOf(
            FileStats(1, "S01/The.Big.Bang.Theory.S01E01.mkv", 2930261366L),
            FileStats(2, "S01/The.Big.Bang.Theory.S01E02.mkv", 911969639L),
            FileStats(3, "S01/The.Big.Bang.Theory.S01E03.mkv", 884795317L),
        ),
    )

    @Test
    fun `Torrentio fileIdx 0 plays the first file with torrent server file id 1`() {
        createUtils().getTorrentPlayLink(multiFileTorrent, 0) shouldBe
            "http://127.0.0.1:8090/stream/The.Big.Bang.Theory.S01E01.mkv" +
            "?link=3433b5fd5636d75a0bee22ea6bc9fef93d201d19&index=1&play"
    }

    @Test
    fun `Torrentio fileIdx 2 plays the third file and not the second`() {
        createUtils().getTorrentPlayLink(multiFileTorrent, 2) shouldBe
            "http://127.0.0.1:8090/stream/The.Big.Bang.Theory.S01E03.mkv" +
            "?link=3433b5fd5636d75a0bee22ea6bc9fef93d201d19&index=3&play"
    }

    @Test
    fun `file list not loaded yet uses the torrent title and still sends file id 1`() {
        val torrent = Torrent(title = "Torrentio file title", hash = "abc", fileStats = null)
        createUtils().getTorrentPlayLink(torrent, 0) shouldBe
            "http://127.0.0.1:8090/stream/Torrentio+file+title?link=abc&index=1&play"
    }
}
