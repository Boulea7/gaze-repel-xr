package io.github.boulea7.gazerepel.tokens

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG 2.1 contrast guard for the explicit disabled-CTA token pair introduced
 * by the glass P01 / onboarding U13 fix.
 *
 * The challenge dialog's empty-input CTA no longer goes through the PICO Button
 * `enabled=false` disable-alpha wash (which rendered the clay accent as a
 * ~1.45:1 washed #E8C9BC-ish fill); it stays enabled and swaps to
 * [GazeTokens.DisabledButtonContainer] / [GazeTokens.DisabledButtonContent].
 * The pair must clear the WCAG AA 4.5:1 threshold for normal text.
 *
 * The math uses the Compose [Color] sRGB components directly: `Color(0xAARRGGBB)`
 * stores the encoded sRGB channels in `red/green/blue` (0..1), which is exactly
 * what the WCAG relative-luminance linearization expects.
 */
class ButtonColorContrastTest {

    @Test
    fun disabledButtonPairMatchesSpecifiedHexes() {
        assertColorHex(GazeTokens.DisabledButtonContainer, 0xE8, 0xE1, 0xD6)
        assertColorHex(GazeTokens.DisabledButtonContent, 0x4C, 0x46, 0x3C)
    }

    @Test
    fun disabledButtonContentOnContainerMeetsWcagAa() {
        val ratio = contrastRatio(
            foreground = GazeTokens.DisabledButtonContent,
            background = GazeTokens.DisabledButtonContainer,
        )
        println("DISABLED_BUTTON_CONTRAST fg=#4C463C bg=#E8E1D6 ratio=$ratio")
        assertTrue(
            "disabled CTA text/container contrast $ratio is below WCAG AA 4.5:1",
            ratio >= 4.5,
        )
        // The reviewed pair was recomputed at ~7.2:1; lock that design intent so
        // a future token tweak cannot silently drop back toward the old 1.45:1.
        assertTrue("disabled CTA contrast $ratio should stay near the designed ~7:1", ratio >= 7.0)
    }

    @Test
    fun disabledPairContrastBeatsTheOldWashedAccentFailure() {
        // Regression baseline: the old enabled=false path washed #C05F3C through
        // the PICO ~0.3 disable alpha over the warm card, landing near #E8C9BC
        // with the InkOnAccent label — the reported 1.45:1 failure.
        val oldWashContainer = Color(0xFFE8C9BC)
        val oldLabel = GazeTokens.InkOnAccent
        val oldRatio = contrastRatio(foreground = oldLabel, background = oldWashContainer)
        val newRatio = contrastRatio(
            foreground = GazeTokens.DisabledButtonContent,
            background = GazeTokens.DisabledButtonContainer,
        )
        println("OLD_WASH_CONTRAST=$oldRatio NEW_PAIR_CONTRAST=$newRatio")
        assertTrue("new pair must be materially more legible than the old wash", newRatio > oldRatio + 3.0)
    }

    private fun assertColorHex(color: Color, r: Int, g: Int, b: Int) {
        assertEquals("red channel", r / 255f, color.red, 1f / 255f)
        assertEquals("green channel", g / 255f, color.green, 1f / 255f)
        assertEquals("blue channel", b / 255f, color.blue, 1f / 255f)
    }

    /** WCAG 2.1 relative luminance (sRGB channels linearized). */
    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
