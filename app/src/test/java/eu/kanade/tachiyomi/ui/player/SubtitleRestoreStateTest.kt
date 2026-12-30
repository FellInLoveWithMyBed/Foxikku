package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SubtitleRestoreStateTest {

    @Test
    fun `no track selected does not start a restore`() {
        val state = SubtitleRestoreState()

        state.begin(-1, -1) shouldBe false
        state.take() shouldBe null
    }

    @Test
    fun `tracks stay remembered until the second step runs`() {
        val state = SubtitleRestoreState()
        state.begin(3, -1) shouldBe true

        // a pause or stop between the two steps does not clear the state
        state.take() shouldBe (3 to -1)
        state.take() shouldBe null
    }

    @Test
    fun `destroy clears the pending tracks`() {
        val state = SubtitleRestoreState()
        state.begin(1, 2) shouldBe true

        state.cancel()

        state.take() shouldBe null
    }

    @Test
    fun `secondary track alone can be restored`() {
        val state = SubtitleRestoreState()
        state.begin(-1, 2) shouldBe true

        state.take() shouldBe (-1 to 2)
    }
}
