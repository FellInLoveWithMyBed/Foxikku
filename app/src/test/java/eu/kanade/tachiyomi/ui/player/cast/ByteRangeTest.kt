package eu.kanade.tachiyomi.ui.player.cast

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ByteRangeTest {

    @Test
    fun `no header means the whole file`() {
        ByteRange.parse(null, 100) shouldBe null
        ByteRange.parse("", 100) shouldBe null
    }

    @Test
    fun `open and closed ranges are served inside the file`() {
        ByteRange.parse("bytes=0-", 100) shouldBe ByteRange.Result.Ok(0, 99)
        ByteRange.parse("bytes=10-19", 100) shouldBe ByteRange.Result.Ok(10, 19)
        ByteRange.parse("bytes=90-200", 100) shouldBe ByteRange.Result.Ok(90, 99)
        ByteRange.parse("Bytes=5-5", 100) shouldBe ByteRange.Result.Ok(5, 5)
    }

    @Test
    fun `a suffix range returns the last bytes`() {
        ByteRange.parse("bytes=-25", 100) shouldBe ByteRange.Result.Ok(75, 99)
        ByteRange.parse("bytes=-500", 100) shouldBe ByteRange.Result.Ok(0, 99)
    }

    @Test
    fun `wrong ranges are unsatisfiable`() {
        ByteRange.parse("bytes=100-", 100) shouldBe ByteRange.Result.Unsatisfiable
        ByteRange.parse("bytes=20-10", 100) shouldBe ByteRange.Result.Unsatisfiable
        ByteRange.parse("bytes=abc-def", 100) shouldBe ByteRange.Result.Unsatisfiable
        ByteRange.parse("bytes=-0", 100) shouldBe ByteRange.Result.Unsatisfiable
        ByteRange.parse("items=0-5", 100) shouldBe ByteRange.Result.Unsatisfiable
        ByteRange.parse("bytes=0-", 0) shouldBe ByteRange.Result.Unsatisfiable
    }

    @Test
    fun `only the first of several ranges is used`() {
        ByteRange.parse("bytes=0-9, 20-29", 100) shouldBe ByteRange.Result.Ok(0, 9)
    }
}
