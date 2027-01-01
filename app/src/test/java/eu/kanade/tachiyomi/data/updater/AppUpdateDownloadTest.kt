package eu.kanade.tachiyomi.data.updater

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// FOX --> Ranger round 15 finding 10: download progress must stay in 0..100 or be skipped
class AppUpdateDownloadTest {

    @Test
    fun `progress is skipped when the content length is unknown`() {
        downloadProgressPercent(bytesRead = 1024, contentLength = 0) shouldBe null
        downloadProgressPercent(bytesRead = 1024, contentLength = -1) shouldBe null
    }

    @Test
    fun `progress is a percent between 0 and 100`() {
        downloadProgressPercent(bytesRead = 500, contentLength = 1000) shouldBe 50
        downloadProgressPercent(bytesRead = 2000, contentLength = 1000) shouldBe 100
        downloadProgressPercent(bytesRead = 0, contentLength = 1000) shouldBe 0
    }
}
// FOX <--
