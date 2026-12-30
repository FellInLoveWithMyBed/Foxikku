package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class VideoFilterChainTest {

    @Test
    fun `cpu debanding is kept when yuv420p is also on`() {
        videoFilterChain(Debanding.CPU, useYuv420p = true) shouldBe "gradfun=radius=12,format=yuv420p"
    }

    @Test
    fun `cpu debanding alone sets only gradfun`() {
        videoFilterChain(Debanding.CPU, useYuv420p = false) shouldBe "gradfun=radius=12"
    }

    @Test
    fun `yuv420p alone sets only the format filter`() {
        videoFilterChain(Debanding.None, useYuv420p = true) shouldBe "format=yuv420p"
    }

    @Test
    fun `gpu debanding and no yuv420p leave vf unset`() {
        videoFilterChain(Debanding.GPU, useYuv420p = false) shouldBe null
        videoFilterChain(Debanding.None, useYuv420p = false) shouldBe null
    }
}
