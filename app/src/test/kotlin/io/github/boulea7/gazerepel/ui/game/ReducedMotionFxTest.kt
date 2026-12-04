package io.github.boulea7.gazerepel.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GameEngine
import io.github.boulea7.gazerepel.core.GameEvent
import io.github.boulea7.gazerepel.core.GameRules
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.RepelOutcome
import io.github.boulea7.gazerepel.i18n.GazeStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the I07 reduced-motion FX contract extracted into [emitEventFx]:
 * with reduced motion on, the four non-essential particle bursts
 * (ChargeFull 8, BlobRepelled 14/22, BlobEscaped 10, Ultimate 10/blob) are
 * suppressed while banners, the floating score text and the ultimate
 * shockwave survive; with reduced motion off the exact historical counts are
 * emitted. Pure JUnit (no Robolectric), matching [FxStateCapTest].
 */
class ReducedMotionFxTest {

    private val copy = GazeStrings.forLocale(LocaleTag.ZH)
    private val stageSize = Size(1000f, 680f)
    private val centerOf: (Long) -> Offset? = { Offset(200f, 300f) }

    /** Fixed-seed engine advanced through countdown into the first wave. */
    private fun engineWithBlobs(seed: Long = 123L): GameEngine {
        val e = GameEngine(
            difficulty = Difficulty.NORMAL,
            seed = seed,
            sessionId = "reduced-motion-fx-test",
            epochClock = { 1_700_000_000_000L },
        )
        e.advanceTime(GameRules.COUNTDOWN_MS)
        e.advanceTime(2_000L)
        assertTrue("expected spawned blobs", e.activeBlobs().isNotEmpty())
        return e
    }

    private fun dotSparkCount(fx: FxState): Int =
        fx.particles.count { it.kind == FxParticle.Kind.DOT || it.kind == FxParticle.Kind.SPARK }

    private fun textCount(fx: FxState): Int =
        fx.particles.count { it.kind == FxParticle.Kind.TEXT }

    private fun normalOutcome(blobId: Long, type: io.github.boulea7.gazerepel.core.BlobType): RepelOutcome =
        RepelOutcome(
            blobId = blobId,
            type = type,
            charge = 0f,
            scoreGained = 20,
            combo = 1,
            perfect = false,
            milestoneBonus = 0,
            energyGained = 10,
            viaUltimate = false,
        )

    private fun perfectOutcome(blobId: Long, type: io.github.boulea7.gazerepel.core.BlobType): RepelOutcome =
        RepelOutcome(
            blobId = blobId,
            type = type,
            charge = 1f,
            scoreGained = 210,
            combo = 1,
            perfect = true,
            milestoneBonus = 0,
            energyGained = 10,
            viaUltimate = false,
        )

    @Test
    fun reducedMotionSuppressesRepelBurstButKeepsScoreFloat() {
        val e = engineWithBlobs()
        val blob = e.activeBlobs().first()
        // Drive a real repel through the engine so the event/outcome is the
        // production shape (the outcome is then fed to emitEventFx directly).
        val outcome = e.repel(blob.id)
        assertNotNull(outcome)
        checkNotNull(outcome)
        assertTrue("zero-charge quick repel is not perfect", !outcome.perfect)

        val fx = FxState()
        emitEventFx(
            event = GameEvent.BlobRepelled(outcome),
            fx = fx,
            stageSize = stageSize,
            engine = e,
            copy = copy,
            reducedMotion = true,
            centerOf = centerOf,
        )

        assertEquals("no DOT/SPARK burst under reduced motion", 0, dotSparkCount(fx))
        assertEquals("the +score TEXT float is retained", 1, textCount(fx))
        assertEquals(1, fx.particles.size)
    }

    @Test
    fun fullMotionNormalRepelEmitsFourteenBurstParticlesPlusScoreText() {
        val e = engineWithBlobs()
        val blob = e.activeBlobs().first()
        val outcome = e.repel(blob.id) ?: error("repel failed")

        val fx = FxState()
        emitEventFx(
            event = GameEvent.BlobRepelled(outcome),
            fx = fx,
            stageSize = stageSize,
            engine = e,
            copy = copy,
            reducedMotion = false,
            centerOf = centerOf,
        )

        // burst(count=14) mixes DOT and SPARK; the score float is one TEXT.
        assertEquals(14, dotSparkCount(fx))
        assertEquals(1, textCount(fx))
        assertEquals(15, fx.particles.size)
    }

    @Test
    fun perfectRepelUsesTwentyTwoBurstParticlesOnFullMotionAndIsGated() {
        val e = engineWithBlobs()
        val blob = e.activeBlobs().first()
        val perfect = perfectOutcome(blob.id, blob.type)

        val full = FxState()
        emitEventFx(GameEvent.BlobRepelled(perfect), full, stageSize, e, copy, false, centerOf)
        assertEquals(22, dotSparkCount(full))
        assertEquals(1, textCount(full))

        val reduced = FxState()
        emitEventFx(GameEvent.BlobRepelled(perfect), reduced, stageSize, e, copy, true, centerOf)
        assertEquals(0, dotSparkCount(reduced))
        assertEquals(1, textCount(reduced))
    }

    @Test
    fun chargeFullBurstIsGatedUnderReducedMotionAndEmitsEightOtherwise() {
        val e = engineWithBlobs()
        val blobId = e.activeBlobs().first().id
        val event = GameEvent.ChargeFull(blobId)

        val reduced = FxState()
        emitEventFx(event, reduced, stageSize, e, copy, true, centerOf)
        assertTrue("ChargeFull must emit no particles under reduced motion", reduced.particles.isEmpty())

        val full = FxState()
        emitEventFx(event, full, stageSize, e, copy, false, centerOf)
        assertEquals(8, dotSparkCount(full))
    }

    @Test
    fun escapeBurstIsGatedUnderReducedMotionAndEmitsTenOtherwise() {
        val e = engineWithBlobs()
        val blob = e.activeBlobs().first()
        val event = GameEvent.BlobEscaped(
            blobId = blob.id,
            type = blob.type,
            calmAfter = 80,
            penalty = 20,
        )

        val reduced = FxState()
        emitEventFx(event, reduced, stageSize, e, copy, true, centerOf)
        assertTrue("escape must emit no particles under reduced motion", reduced.particles.isEmpty())

        val full = FxState()
        emitEventFx(event, full, stageSize, e, copy, false, centerOf)
        assertEquals(10, dotSparkCount(full))
    }

    @Test
    fun ultimateBurstsAreGatedButShockwaveSurvivesInBothModes() {
        val e = engineWithBlobs()
        val blobs = e.activeBlobs()
        assertTrue(blobs.size >= 1)
        val outcomes = blobs.map { normalOutcome(it.id, it.type) }
        val event = GameEvent.UltimateReleased(
            repelledCount = outcomes.size,
            outcomes = outcomes,
            energyAfter = 0,
        )

        val reduced = FxState()
        emitEventFx(event, reduced, stageSize, e, copy, true, centerOf)
        assertEquals(0, dotSparkCount(reduced))
        assertEquals(
            "ultimate shockwave is the retained minimal feedback",
            1,
            reduced.shockwaves.size,
        )

        val full = FxState()
        emitEventFx(event, full, stageSize, e, copy, false, centerOf)
        assertEquals(10 * outcomes.size, dotSparkCount(full))
        assertEquals(1, full.shockwaves.size)
    }

    @Test
    fun bannersStillEmitUnderReducedMotionWithLocalizedMilestoneCopy() {
        val e = engineWithBlobs()
        val fx = FxState()

        emitEventFx(GameEvent.RoundStarted(Difficulty.NORMAL.durationMs), fx, stageSize, e, copy, true, centerOf)
        assertNotNull(fx.banner)
        assertEquals(copy.goBanner, fx.banner?.text)

        emitEventFx(GameEvent.ComboMilestone(combo = 5, bonus = 100), fx, stageSize, e, copy, true, centerOf)
        assertNotNull(fx.banner)
        assertEquals(copy.milestone5, fx.banner?.text)
        assertEquals("+100", fx.banner?.sub)

        // Combo 10 and generic branches keep their copy selection.
        emitEventFx(GameEvent.ComboMilestone(combo = 10, bonus = 0), fx, stageSize, e, copy, false, centerOf)
        assertEquals(copy.milestone10, fx.banner?.text)
        assertNull(fx.banner?.sub)
    }
}
