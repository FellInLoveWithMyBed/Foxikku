package eu.kanade.tachiyomi.ui.theme

import androidx.compose.ui.graphics.Color
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AmoledColorSchemeTest {

    @Test
    fun `pure black covers every surface and dialog container`() {
        val scheme = TachiyomiColorScheme.getColorScheme(isDark = true, isAmoled = true)

        scheme.background shouldBe Color.Black
        scheme.surface shouldBe Color.Black
        scheme.surfaceVariant shouldBe Color.Black
        scheme.surfaceContainerLowest shouldBe Color.Black
        scheme.surfaceContainerLow shouldBe Color.Black
        scheme.surfaceContainer shouldBe Color.Black
        scheme.surfaceContainerHigh shouldBe Color.Black
        scheme.surfaceContainerHighest shouldBe Color.Black
    }

    @Test
    fun `light theme ignores the pure black option`() {
        val scheme = TachiyomiColorScheme.getColorScheme(isDark = false, isAmoled = true)

        scheme.background shouldBe TachiyomiColorScheme.lightScheme.background
        scheme.surface shouldBe TachiyomiColorScheme.lightScheme.surface
    }
}
