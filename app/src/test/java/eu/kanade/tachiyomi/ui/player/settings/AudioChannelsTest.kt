package eu.kanade.tachiyomi.ui.player.settings

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AudioChannelsTest {

    @Test
    fun `auto maps to the mpv auto mode and auto-safe maps to auto-safe`() {
        AudioChannels.Auto.property shouldBe "audio-channels"
        AudioChannels.Auto.value shouldBe "auto"
        AudioChannels.AutoSafe.property shouldBe "audio-channels"
        AudioChannels.AutoSafe.value shouldBe "auto-safe"
    }
}
