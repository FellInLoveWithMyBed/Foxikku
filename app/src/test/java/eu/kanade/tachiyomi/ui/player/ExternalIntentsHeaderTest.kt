package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ExternalIntentsHeaderTest {

    @Test
    fun `header fields keep the first header and every other header`() {
        val headers = listOf(
            "Referer" to "https://example.com/watch",
            "User-Agent" to "Foxikku",
            "Accept" to "*/*",
        )

        buildHttpHeaderFields(headers) shouldBe
            "Referer: https://example.com/watch,User-Agent: Foxikku,Accept: */*"
    }

    @Test
    fun `header fields escape commas inside a value and skip blank names`() {
        val headers = listOf(
            "" to "ignored",
            "Accept" to "text/html,application/xhtml+xml",
        )

        buildHttpHeaderFields(headers) shouldBe "Accept: text/html\\,application/xhtml+xml"
    }

    @Test
    fun `header fields keep the first value of a repeated header name`() {
        val headers = listOf(
            "Referer" to "https://first.example",
            "Referer" to "https://second.example",
        )

        buildHttpHeaderFields(headers) shouldBe "Referer: https://first.example"
    }
}
