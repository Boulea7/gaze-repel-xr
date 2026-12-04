package io.github.boulea7.gazerepel.ui.game

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Boundedness guards for the UI-side [FxState] effect bookkeeping exercised by
 * the 45-minute soak audit: particles have a hard 120 cap and shockwave rings
 * gained a symmetric hard cap so a burst of ultimates can never grow the effect
 * lists without bound even if frame advancement is skipped.
 */
class FxStateCapTest {

    @Test
    fun shockwaveListIsHardCappedAndOldestRingsAreDroppedFirst() {
        val fx = FxState()

        repeat(30) { i ->
            fx.shockwave(x = i.toFloat(), y = 0f, maxRadiusPx = 100f)
        }

        assertEquals(FxState.MAX_SHOCKWAVES, fx.shockwaves.size)
        // ids are assigned monotonically from 1; the 30 emissions keep the
        // newest MAX_SHOCKWAVES rings (ids 23..30).
        assertEquals(23L, fx.shockwaves.first().id)
        assertEquals(30L, fx.shockwaves.last().id)
    }

    @Test
    fun expiredShockwavesArePrunedByAdvance() {
        val fx = FxState()
        fx.shockwave(x = 0f, y = 0f, maxRadiusPx = 100f)

        // Shockwave.lifeMs defaults to 680 ms; advancing 700 ms ages it out.
        fx.advance(700)

        assertTrue("expired shockwave must be removed", fx.shockwaves.isEmpty())
    }

    @Test
    fun particleStormNeverExceedsTheHardCapAndDrainsAfterLife() {
        val fx = FxState()

        repeat(20) {
            fx.burst(x = 0f, y = 0f, color = Color.Black, count = 22, power = 1.2f)
            fx.scoreFloat(x = 10f, y = 10f, text = "+100", color = Color.Black)
        }

        assertTrue("particles must stay at or below MAX_PARTICLES", fx.particles.size <= FxState.MAX_PARTICLES)
        assertEquals(FxState.MAX_PARTICLES, fx.particles.size)

        // Long advance ages every particle (max life ~740 ms for bursts,
        // 850 ms for score text) and integrates motion without growth.
        fx.advance(10_000)
        assertTrue("all particles must expire", fx.particles.isEmpty())
    }

    @Test
    fun clearEmptiesAllEffectLists() {
        val fx = FxState()
        fx.burst(0f, 0f, Color.Black)
        fx.shockwave(0f, 0f, 100f)
        fx.showBanner("go")

        fx.clear()

        assertTrue(fx.particles.isEmpty())
        assertTrue(fx.shockwaves.isEmpty())
        assertEquals(null, fx.banner)
    }
}
