package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Transition contract for the first-round [CoachGuide] state machine: the three
 * beats are driven by real [GameEvent]s, early repels skip the charge hint,
 * terminal completion is permanent, and dismiss behaves like success finish.
 */
class CoachGuideTest {

    private fun lockedEvent(id: Long = 1L, type: BlobType = BlobType.OVERTIME) =
        GameEvent.TargetLocked(id, type)

    private fun fullEvent(id: Long = 1L) = GameEvent.ChargeFull(id)

    private fun repelledEvent(charge: Float = 0.68f, viaUltimate: Boolean = false) =
        GameEvent.BlobRepelled(
            RepelOutcome(
                blobId = 1L,
                type = BlobType.OVERTIME,
                charge = charge,
                scoreGained = 100,
                combo = 1,
                perfect = false,
                milestoneBonus = 0,
                energyGained = 10,
                viaUltimate = viaUltimate,
            ),
        )

    private fun ultimateEvent() = GameEvent.UltimateReleased(
        repelledCount = 1,
        outcomes = listOf(
            RepelOutcome(
                blobId = 1L,
                type = BlobType.OVERTIME,
                charge = 0.68f,
                scoreGained = 100,
                combo = 1,
                perfect = false,
                milestoneBonus = 0,
                energyGained = 0,
                viaUltimate = true,
            ),
        ),
        energyAfter = 100,
    )

    @Test
    fun startsHiddenAndNotCompleted() {
        val guide = CoachGuide()
        assertEquals(CoachStage.HIDDEN, guide.stage)
        assertFalse(guide.completed)
    }

    @Test
    fun firstTargetLockedMovesToLockHintAndRepeatedLockDoesNotRegress() {
        val guide = CoachGuide()
        assertEquals(CoachStage.LOCK_HINT, guide.onEvent(lockedEvent()))
        assertEquals(CoachStage.LOCK_HINT, guide.stage)
        // Another TargetLocked (e.g. a second blob) must not bounce the stage.
        assertEquals(CoachStage.LOCK_HINT, guide.onEvent(lockedEvent(id = 2L)))
    }

    @Test
    fun chargeFullMovesLockHintToChargeHint() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        assertEquals(CoachStage.CHARGE_HINT, guide.onEvent(fullEvent()))
    }

    @Test
    fun chargeFullBeforeAnyLockStaysHidden() {
        val guide = CoachGuide()
        assertEquals(CoachStage.HIDDEN, guide.onEvent(fullEvent()))
    }

    @Test
    fun earlyRepelBeforeRingFullGoesStraightToSuccess() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        // Player repels at 30% charge (before the 600ms ring fills).
        assertEquals(CoachStage.SUCCESS, guide.onEvent(repelledEvent(charge = 0.3f)))
    }

    @Test
    fun repelFromChargeHintGoesToSuccess() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        guide.onEvent(fullEvent())
        assertEquals(CoachStage.SUCCESS, guide.onEvent(repelledEvent()))
    }

    @Test
    fun ultimateReleasedFromHiddenStaysHidden() {
        val guide = CoachGuide()
        assertEquals(CoachStage.HIDDEN, guide.onEvent(ultimateEvent()))
        assertFalse(guide.completed)
    }

    @Test
    fun ultimateReleasedFromLockHintGoesToSuccess() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        assertEquals(CoachStage.SUCCESS, guide.onEvent(ultimateEvent()))
    }

    @Test
    fun finishSuccessHidesAndCompletesAndIgnoresLaterEvents() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        guide.onEvent(fullEvent())
        guide.onEvent(repelledEvent())
        assertEquals(CoachStage.HIDDEN, guide.finishSuccess())
        assertTrue(guide.completed)
        assertEquals(CoachStage.HIDDEN, guide.stage)

        // A brand-new round's events must not revive the coach.
        assertEquals(CoachStage.HIDDEN, guide.onEvent(lockedEvent()))
        assertEquals(CoachStage.HIDDEN, guide.onEvent(fullEvent()))
        assertEquals(CoachStage.HIDDEN, guide.onEvent(repelledEvent()))
        assertEquals(CoachStage.HIDDEN, guide.onEvent(ultimateEvent()))
    }

    @Test
    fun dismissFromLockHintCompletesAndHides() {
        val guide = CoachGuide()
        guide.onEvent(lockedEvent())
        assertEquals(CoachStage.HIDDEN, guide.dismiss())
        assertTrue(guide.completed)
        assertEquals(CoachStage.HIDDEN, guide.stage)
        assertEquals(CoachStage.HIDDEN, guide.onEvent(lockedEvent()))
    }

    @Test
    fun unrelatedEventsDoNotAdvanceTheCoach() {
        val guide = CoachGuide()
        val tick = GameEvent.CountdownTick(2)
        val started = GameEvent.RoundStarted(75_000L)
        val escaped = GameEvent.BlobEscaped(1L, BlobType.OVERTIME, calmAfter = 85, penalty = 15)
        val phase = GameEvent.PhaseChanged(GamePhase.PAUSED)
        val settled = GameEvent.RoundSettled(
            RoundResult(
                sessionId = "s",
                difficulty = Difficulty.NORMAL,
                stats = RoundStats(),
                titleId = TitleEvaluator.ZEN.id,
                achievedAtEpochMs = 1L,
            ),
        )
        listOf(tick, started, escaped, phase, settled).forEach { event ->
            assertEquals(CoachStage.HIDDEN, guide.onEvent(event))
        }
    }
}
