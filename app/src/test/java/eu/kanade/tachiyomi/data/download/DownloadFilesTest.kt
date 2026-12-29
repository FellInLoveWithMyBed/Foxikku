package eu.kanade.tachiyomi.data.download

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.IOException

class DownloadFilesTest {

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
