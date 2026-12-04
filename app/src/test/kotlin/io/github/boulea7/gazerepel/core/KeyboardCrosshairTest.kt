package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the SPEC §6 `keyboardTargetId` visual-marker slot (interaction
 * U1/I09): Tab / arrow cycling must populate the dedicated
 * [GameEngine.keyboardCrosshairId] immediately (independent of the 120 ms lock
 * debounce) so the Canvas can draw the four-corner crosshair on the next frame,
 * while [GameEngine.hoveredTargetId] keeps driving the charge pipeline.
 */
class KeyboardCrosshairTest {

    private fun engine(seed: Long = 123L): GameEngine = GameEngine(
        difficulty = Difficulty.NORMAL,
        seed = seed,
        sessionId = "keyboard-crosshair-test",
        epochClock = { 1_700_000_000_123L },
    )

    /** Advances through the 3-2-1 countdown and grows the first wave. */
    private fun playingWithBlobs(e: GameEngine): List<Long> {
        e.advanceTime(GameRules.COUNTDOWN_MS)
        assertEquals(GamePhase.PLAYING, e.phase)
        e.advanceTime(2_000L)
        val ids = e.activeBlobs().map { it.id }
        assertTrue("need at least two spawned blobs for cycle tests, got $ids", ids.size >= 2)
        return ids
    }

    @Test
    fun cycleSetsKeyboardCrosshairInLockstepWithHoverTarget() {
        val e = engine()
        val ids = playingWithBlobs(e)

        // Before any keyboard cycle the marker slot is empty even though the
        // engine is playing with a live field.
        assertNull(e.keyboardCrosshairId)
        assertNull(e.hoveredTargetId)

        val first = e.cycleHoverTarget(forward = true)
        assertEquals(ids.first(), first)
        assertNotNull(e.keyboardCrosshairId)
        assertEquals(first, e.keyboardCrosshairId)
        // The raw hover slot used by the charge/repel pipeline mirrors the cycle.
        assertEquals(first, e.hoveredTargetId)

        val second = e.cycleHoverTarget(forward = true)
        assertEquals(ids[1], second)
        assertEquals(second, e.keyboardCrosshairId)
        assertEquals(second, e.hoveredTargetId)
    }

    @Test
    fun consecutiveForwardCyclesWrapModuloAndBackwardWrapsToLast() {
        val e = engine()
        val ids = playingWithBlobs(e)

        ids.forEachIndexed { index, expectedId ->
            assertEquals(expectedId, e.cycleHoverTarget(forward = true))
            assertEquals("crosshair slot must track cycle at index $index", expectedId, e.keyboardCrosshairId)
        }
        // One more forward step wraps to the first alive blob.
        assertEquals(ids.first(), e.cycleHoverTarget(forward = true))
        assertEquals(ids.first(), e.keyboardCrosshairId)

        // Backward from the first wraps to the last.
        assertEquals(ids.last(), e.cycleHoverTarget(forward = false))
        assertEquals(ids.last(), e.keyboardCrosshairId)
    }

    @Test
    fun cycleOnEmptyFieldReturnsNullAndClearsBothSlots() {
        val e = engine()
        e.advanceTime(GameRules.COUNTDOWN_MS)
        e.advanceTime(2_000L)
        val ids = e.activeBlobs().map { it.id }
        assertTrue(ids.isNotEmpty())

        // A cycle first establishes the marker.
        val cycled = e.cycleHoverTarget(forward = true)
        assertNotNull(cycled)
        assertEquals(cycled, e.keyboardCrosshairId)

        // Repel every active blob without advancing the schedule, so the field
        // is empty while no new wave has spawned.
        ids.forEach { id -> assertNotNull(e.repel(id)) }
        assertEquals(0, e.activeBlobCount())

        assertNull(e.cycleHoverTarget(forward = true))
        assertNull(e.keyboardCrosshairId)
        assertNull(e.hoveredTargetId)

        // Backward cycle on an empty field is also a safe null.
        assertNull(e.cycleHoverTarget(forward = false))
        assertNull(e.keyboardCrosshairId)
    }

    @Test
    fun clearKeyboardCrosshairDropsMarkerButKeepsHoverTarget() {
        val e = engine()
        val ids = playingWithBlobs(e)

        val cycled = e.cycleHoverTarget(forward = true)
        assertEquals(ids.first(), cycled)
        assertEquals(cycled, e.keyboardCrosshairId)

        e.clearKeyboardCrosshair()
        assertNull("gaze/ray hand-off must remove the keyboard marker", e.keyboardCrosshairId)
        // The hover/charge slot is independent and must survive the marker clear.
        assertEquals(cycled, e.hoveredTargetId)

        // A subsequent keyboard cycle repopulates the marker immediately.
        assertEquals(ids[1], e.cycleHoverTarget(forward = true))
        assertEquals(ids[1], e.keyboardCrosshairId)
    }

    @Test
    fun gazeHoverTargetDoesNotPopulateKeyboardCrosshairSlot() {
        val e = engine()
        val ids = playingWithBlobs(e)

        // setHoverTarget is the gaze / ray / hit-layer entry point; it drives
        // the charge pipeline but must not draw the keyboard-only brackets.
        e.setHoverTarget(ids.first())
        assertEquals(ids.first(), e.hoveredTargetId)
        assertNull(e.keyboardCrosshairId)

        // A keyboard cycle moves the shared hover slot forward from the current
        // index (ids.first -> ids[1]) and populates the marker slot.
        val cycled = e.cycleHoverTarget(forward = true)
        assertEquals(ids[1], cycled)
        assertEquals(ids[1], e.keyboardCrosshairId)

        // The BlobHitLayer hover hand-off calls setHoverTarget(blob.id) and
        // then clearKeyboardCrosshair(); the marker disappears while the gaze
        // target owns the charge pipeline.
        e.setHoverTarget(ids.first())
        e.clearKeyboardCrosshair()
        assertNull(e.keyboardCrosshairId)
        assertEquals(ids.first(), e.hoveredTargetId)
    }
}
