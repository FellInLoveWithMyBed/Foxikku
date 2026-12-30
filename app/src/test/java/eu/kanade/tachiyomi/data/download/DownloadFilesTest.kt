package eu.kanade.tachiyomi.data.download

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.IOException

class DownloadFilesTest {

    @Test
    fun `the low space warning uses the 200 MB threshold`() {
        isLowDiskSpace(150L * 1024 * 1024) shouldBe true
        isLowDiskSpace(200L * 1024 * 1024 - 1) shouldBe true
        isLowDiskSpace(200L * 1024 * 1024) shouldBe false
        isLowDiskSpace(500L * 1024 * 1024) shouldBe false
        isLowDiskSpace(-1L) shouldBe false
    }

    @Test
    fun `non-image page data fails the image extension check`() {
        val error = shouldThrow<IOException> {
            requireImageExtension(null, "The image couldn't be loaded")
        }
        error.message shouldBe "The image couldn't be loaded"
        requireImageExtension("jpg", "The image couldn't be loaded") shouldBe "jpg"

        val decodeError = shouldThrow<IOException> {
            requireValidImage(false, "The image couldn't be loaded")
        }
        decodeError.message shouldBe "The image couldn't be loaded"
    }

    @Test
    fun `a failed final folder move throws`() {
        shouldThrow<IOException> {
            requireDownloadRenamed(false, "Chapter 1")
        }
    }

    @Test
    fun `a successful final folder move does not throw`() {
        requireDownloadRenamed(true, "Chapter 1")
    }

    @Test
    fun `an anime temp video does not count as downloaded`() {
        isAnimeDownloadComplete(listOf("Episode.tmp")) shouldBe false
    }

    @Test
    fun `an anime video with a leftover temp file counts as downloaded`() {
        isAnimeDownloadComplete(listOf("Episode.mkv", "Episode.tmp")) shouldBe true
    }

    @Test
    fun `two anime videos do not count as a finished download`() {
        isAnimeDownloadComplete(listOf("Episode.mkv", "Episode 2.mkv")) shouldBe false
    }

    @Test
    fun `a missing chapter folder fails with the location message`() {
        val error = shouldThrow<IOException> {
            requireDownloadDirectory(null, "Invalid location: Chapter 1")
        }
        error.message shouldBe "Invalid location: Chapter 1"
    }

    @Test
    fun `a finished chapter folder is accepted`() {
        val folder = io.mockk.mockk<com.hippo.unifile.UniFile>()
        requireDownloadDirectory(folder, "Invalid location") shouldBe folder
    }

    @Test
    fun `a probe duration accepts a positive number only`() {
        parseProbeDuration("1420.370000\n") shouldBe 1420.37f
        parseProbeDuration("0") shouldBe null
        parseProbeDuration("-5") shouldBe null
        parseProbeDuration("N/A") shouldBe null
        parseProbeDuration("") shouldBe null
        parseProbeDuration(null) shouldBe null
    }

    @Test
    fun `a failed session gives a never empty reason`() {
        sessionFailureReason(
            returnCode = 1,
            output = "",
            failStackTrace = "java.lang.IllegalStateException: FFmpegKit has been shut down\n\tat x.y.Z.z(Z.kt:1)",
        ) shouldBe "java.lang.IllegalStateException: FFmpegKit has been shut down"

        sessionFailureReason(
            returnCode = 1,
            output = "line 1\nhttps://host/playlist: Server returned 403 Forbidden\n",
            failStackTrace = null,
        ) shouldBe "line 1 https://host/playlist: Server returned 403 Forbidden"

        sessionFailureReason(returnCode = 1, output = "", failStackTrace = null) shouldBe "exit code 1"
        sessionFailureReason(returnCode = null, output = null, failStackTrace = null) shouldBe "unknown error"
    }

    @Test
    fun `an unfinished download throws instead of staying silent`() {
        val error = shouldThrow<IOException> {
            requireDownloadComplete(false, "Could not download chapter due to unexpected error")
        }
        error.message shouldBe "Could not download chapter due to unexpected error"
    }

    @Test
    fun `an unfinished download reports low space when the disk is full`() {
        downloadIncompleteMessage(
            lowSpace = true,
            lowSpaceMessage = "low space",
            unknownMessage = "unknown",
        ) shouldBe "low space"
        downloadIncompleteMessage(
            lowSpace = false,
            lowSpaceMessage = "low space",
            unknownMessage = "unknown",
        ) shouldBe "unknown"
    }

    @Test
    fun `chapter deletion names include the temp folder`() {
        downloadDirNamesWithTmp(listOf("Chapter 1", "Chapter 1.cbz"), "_tmp") shouldBe listOf(
            "Chapter 1",
            "Chapter 1_tmp",
            "Chapter 1.cbz",
            "Chapter 1.cbz_tmp",
        )
    }

    @Test
    fun `episode deletion names include the temp folder and the old name`() {
        downloadDirNamesWithTmp(listOf("Episode 1", "Old Episode 1"), "_tmp") shouldBe listOf(
            "Episode 1",
            "Episode 1_tmp",
            "Old Episode 1",
            "Old Episode 1_tmp",
        )
    }
}
