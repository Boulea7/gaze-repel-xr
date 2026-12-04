package io.github.boulea7.gazerepel.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the equal-power pan law used by blob-positioned SoundPool
 * cues (ITEM 1: stereo panning). The required anchor points are center
 * ~0.707/0.707, far left 1/0 and far right 0/1, plus clamping.
 */
class StereoPanTest {

    private val eps = 1e-3f

    @Test
    fun centerIsEqualPowerHalfOnBothChannels() {
        val pan = StereoPan.volumes(0.5f)
        assertEquals("center left", 0.7071f, pan.left, eps)
        assertEquals("center right", 0.7071f, pan.right, eps)
        // Equal-power law preserves total power: cos^2 + sin^2 == 1.
        assertEquals(1f, pan.left * pan.left + pan.right * pan.right, 1e-5f)
    }

    @Test
    fun farLeftIsFullLeftSilentRight() {
        val pan = StereoPan.volumes(0f)
        assertEquals(1f, pan.left, 1e-6f)
        assertEquals(0f, pan.right, 1e-6f)
        assertEquals(1f, pan.left * pan.left + pan.right * pan.right, 1e-6f)
    }

    @Test
    fun farRightIsSilentLeftFullRight() {
        val pan = StereoPan.volumes(1f)
        assertEquals(0f, pan.left, 1e-6f)
        assertEquals(1f, pan.right, 1e-6f)
        assertEquals(1f, pan.left * pan.left + pan.right * pan.right, 1e-6f)
    }

    @Test
    fun clampsOutOfRangePositions() {
        assertEquals(StereoPan.volumes(0f), StereoPan.volumes(-0.25f))
        assertEquals(StereoPan.volumes(0f), StereoPan.volumes(-100f))
        assertEquals(StereoPan.volumes(1f), StereoPan.volumes(1.25f))
        assertEquals(StereoPan.volumes(1f), StereoPan.volumes(99f))
    }

    @Test
    fun panMovesMonotonicallyLeftToRight() {
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { StereoPan.volumes(it) }
        for (i in 0 until steps.size - 1) {
            assertTrue("left should decrease as x grows: $i", steps[i].left >= steps[i + 1].left)
            assertTrue("right should increase as x grows: $i", steps[i].right <= steps[i + 1].right)
        }
        // Symmetry around the center.
        val q1 = StereoPan.volumes(0.25f)
        val q3 = StereoPan.volumes(0.75f)
        assertEquals(q1.left, q3.right, 1e-6f)
        assertEquals(q1.right, q3.left, 1e-6f)
    }

    @Test
    fun everyPositionKeepsChannelsWithinUnitRangeAndPower() {
        var x = -0.5f
        while (x <= 1.5f) {
            val pan = StereoPan.volumes(x)
            assertTrue(pan.left in 0f..1f)
            assertTrue(pan.right in 0f..1f)
            assertEquals(1f, pan.left * pan.left + pan.right * pan.right, 1e-5f)
            x += 0.07f
        }
    }
}
