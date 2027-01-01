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
    fun `a missing download child returns null without probing a missing file`() {
        val child = io.mockk.mockk<com.hippo.unifile.UniFile>()
        io.mockk.every { child.name } returns "existing"
        val parent = io.mockk.mockk<com.hippo.unifile.UniFile>()
        io.mockk.every { parent.listFiles() } returns arrayOf(child)

        findDownloadChild(parent, "existing") shouldBe child
        findDownloadChild(parent, "missing") shouldBe null
        findDownloadChild(null, "missing") shouldBe null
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
        ) shouldBe "https://host/playlist: Server returned 403 Forbidden"

        sessionFailureReason(returnCode = 1, output = "", failStackTrace = null) shouldBe "exit code 1"
        sessionFailureReason(returnCode = null, output = null, failStackTrace = null) shouldBe "unknown error"
    }

    @Test
    fun `generic open errors are kept when there is no cause line`() {
        val output = "[in#0 @ 0x1] Error opening input: I/O error\n" +
            "Error opening input file https://host/clip.mp4.\n" +
            "Error opening input files: I/O error\n"

        sessionFailureReason(returnCode = 1, output = output, failStackTrace = null) shouldBe
            "[in#0 @ 0x1] Error opening input: I/O error Error opening input file https://host/clip.mp4. " +
            "Error opening input files: I/O error"
    }

    @Test
    fun `a TLS cause line wins over the generic open errors`() {
        val output = "[tls @ 0x1] error:0A000086:SSL routines::certificate verify failed\n" +
            "[in#0 @ 0x2] Error opening input: I/O error\n" +
            "Error opening input file https://10.0.2.2:8444/clip.mp4.\n" +
            "Error opening input files: I/O error\n"

        val reason = sessionFailureReason(returnCode = 1, output = output, failStackTrace = null)

        reason shouldBe "[tls @ 0x1] error:0A000086:SSL routines::certificate verify failed"
    }

    @Test
    fun `a cause line in long output is kept and the reason is capped`() {
        val noise = (1..40).joinToString("\n") { "frame=$it pts=$it useless progress line" }
        val cause = "[tls @ 0x1] error:0A000086:SSL routines::certificate verify failed " + "x".repeat(400)
        val output = "$noise\n$cause\nError opening input files: I/O error\n"

        val reason = sessionFailureReason(returnCode = 1, output = output, failStackTrace = null)

        reason.length shouldBe 300
        reason.startsWith("[tls @ 0x1] error:0A000086:SSL routines::certificate verify failed") shouldBe true
        reason.contains("I/O error") shouldBe false
    }

    @Test
    fun `DNS and HTTP status lines count as causes`() {
        sessionFailureReason(
            returnCode = 1,
            output = "Could not resolve host: example.com\nError opening input: I/O error\n",
            failStackTrace = null,
        ) shouldBe "Could not resolve host: example.com"
        sessionFailureReason(
            returnCode = 1,
            output = "https://host/ep: Server returned 404 Not Found\nError opening input files: I/O error\n",
            failStackTrace = null,
        ) shouldBe "https://host/ep: Server returned 404 Not Found"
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
