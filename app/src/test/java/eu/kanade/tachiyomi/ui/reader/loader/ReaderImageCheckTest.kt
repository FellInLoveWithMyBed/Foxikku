package eu.kanade.tachiyomi.ui.reader.loader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ReaderImageCheckTest {

    @Test
    fun `html error page is not image data`() {
        isImageHeader("<html>error</html>".toByteArray()) shouldBe false
    }

    @Test
    fun `empty response is not image data`() {
        isImageHeader(ByteArray(0)) shouldBe false
    }

    @Test
    fun `jpeg png gif webp and avif headers are image data`() {
        isImageHeader(
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()),
        ) shouldBe true
        isImageHeader(
            byteArrayOf(
                0x89.toByte(),
                'P'.code.toByte(),
                'N'.code.toByte(),
                'G'.code.toByte(),
                0x0D,
                0x0A,
                0x1A,
                0x0A,
            ),
        ) shouldBe true
        isImageHeader("GIF89a".toByteArray()) shouldBe true
        isImageHeader("RIFF0000WEBP".toByteArray()) shouldBe true
        isImageHeader("0000ftypavif".toByteArray()) shouldBe true
    }

    @Test
    fun `a cached html file is not a valid image`(@TempDir tempDir: File) {
        val file = File(tempDir, "page.0")
        file.writeText("<html>error</html>")
        isValidImageFile(file) shouldBe false
        file.writeBytes(
            byteArrayOf(
                0x89.toByte(),
                'P'.code.toByte(),
                'N'.code.toByte(),
                'G'.code.toByte(),
                0x0D,
                0x0A,
                0x1A,
                0x0A,
            ),
        )
        isValidImageFile(file) shouldBe true
    }

    @Test
    fun `a missing or empty cached file is not a valid image`(@TempDir tempDir: File) {
        val empty = File(tempDir, "empty.0")
        empty.writeBytes(ByteArray(0))
        isValidImageFile(empty) shouldBe false
        isValidImageFile(File(tempDir, "missing.0")) shouldBe false
    }
}
