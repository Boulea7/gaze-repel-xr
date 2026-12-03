package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    private val fixedEpoch: () -> Long = { 1_700_000_000_123L }

    private fun engine(
        difficulty: Difficulty = Difficulty.NORMAL,
        seed: Long = 123L,
        sessionId: String = "test-session",
    ): GameEngine = GameEngine(
        difficulty = difficulty,
        seed = seed,
        sessionId = sessionId,
        epochClock = fixedEpoch,
    )

    /** Advances through the 3-2-1 countdown and returns the events. */
    private fun startPlaying(e: GameEngine): List<GameEvent> = e.advanceTime(GameRules.COUNTDOWN_MS)

    /** Locks, fully charges (120 ms debounce + 600 ms fill) and repels one blob. */
    private fun chargeFullAndRepel(e: GameEngine, id: Long): RepelOutcome? {
        e.setHoverTarget(id)
        e.advanceTime(750L)
        return e.repel(id)
    }

    /** Repels every currently active blob at zero charge, one batch per call. */
    private fun repelAllActive(e: GameEngine): List<RepelOutcome> {
        val outcomes = ArrayList<RepelOutcome>()
        for (id in e.activeBlobs().map { it.id }) {
            e.repel(id)?.let { outcomes += it }
        }
        return outcomes
    }

    // ------------------------------------------------------------------
    // Countdown / phase machine
    // ------------------------------------------------------------------

    @Test
    fun countdownTransitionsThreeTwoOneAndStartsPlaying() {
        val e = engine()
        assertEquals(GamePhase.COUNTDOWN, e.phase)
        assertEquals(3, e.countdownSecond)
        assertEquals(GameRules.COUNTDOWN_MS, e.countdownRemainingMs)

        val first = e.advanceTime(1_000L)
        assertEquals(2, e.countdownSecond)
        assertTrue(first.any { it is GameEvent.CountdownTick && it.second == 2 })

        val second = e.advanceTime(1_000L)
        assertEquals(1, e.countdownSecond)
        assertTrue(second.any { it is GameEvent.CountdownTick && it.second == 1 })

        val third = e.advanceTime(1_000L)
        assertEquals(GamePhase.PLAYING, e.phase)
        assertTrue(third.any { it is GameEvent.RoundStarted })
        assertEquals(Difficulty.NORMAL.durationMs, e.timeRemainingMs)
    }

    @Test
    fun pauseOnlyWorksWhilePlayingAndFreezesAllClocks() {
        val e = engine()
        // Pause during countdown is ignored.
        e.pause()
        assertEquals(GamePhase.COUNTDOWN, e.phase)
        e.drainEvents()

        startPlaying(e)
        e.advanceTime(500L)
        val playTime = e.playTimeMs
        val remaining = e.timeRemainingMs
        val calm = e.calm

        e.pause()
        assertEquals(GamePhase.PAUSED, e.phase)
        val phaseEvent = e.drainEvents().single { it is GameEvent.PhaseChanged }
        assertEquals(GamePhase.PAUSED, (phaseEvent as GameEvent.PhaseChanged).phase)

        // Steps while paused are no-ops and produce no simulation events.
        val pausedEvents = e.advanceTime(5_000L)
        assertTrue(pausedEvents.isEmpty())
        assertEquals(playTime, e.playTimeMs)
        assertEquals(remaining, e.timeRemainingMs)
        assertEquals(calm, e.calm)
        assertEquals(GamePhase.PAUSED, e.phase)

        e.resume()
        assertEquals(GamePhase.PLAYING, e.phase)
        e.drainEvents()
        e.advanceTime(500L)
        assertEquals(playTime + 500L, e.playTimeMs)
        assertEquals(remaining - 500L, e.timeRemainingMs)
    }

    @Test
    fun togglePauseFlipsBetweenPlayingAndPaused() {
        val e = engine()
        startPlaying(e)
        e.togglePause()
        assertEquals(GamePhase.PAUSED, e.phase)
        e.togglePause()
        assertEquals(GamePhase.PLAYING, e.phase)
    }

    @Test
    fun frameDeltaIsClampedTo50Ms() {
        val e = engine()
        startPlaying(e)
        e.step(10_000L) // would be a 10 s jump; clamped to one 50 ms frame
        assertEquals(50L, e.playTimeMs)
        assertEquals(Difficulty.NORMAL.durationMs - 50L, e.timeRemainingMs)

        // Negative / zero deltas are safe.
        e.step(-500L)
        e.step(0L)
        assertEquals(50L, e.playTimeMs)
    }

    @Test
    fun actionsAreRejectedOutsidePlaying() {
        val e = engine() // COUNTDOWN
        assertNull(e.repel())
        assertTrue(e.activateUltimate().isEmpty())
        startPlaying(e)
        e.advanceTime(60_000L + 15_000L) // settle via TIME_UP on Normal (75 s)
        assertEquals(GamePhase.SETTLED, e.phase)
        assertNull(e.repel())
        assertTrue(e.activateUltimate().isEmpty())
        assertTrue(e.step(16L).isEmpty())
        assertNotNull(e.result())
    }

    // ------------------------------------------------------------------
    // Lock debounce / charge / decay
    // ------------------------------------------------------------------

    @Test
    fun lockDebounceThen600msChargeProducesFullPerfectRepel() {
        val e = engine(seed = 123L)
        startPlaying(e)
        e.advanceTime(2_000L) // first wave sub-groups are due

        val target = e.activeBlobs().first()
        e.setHoverTarget(target.id)

        // 100 ms of continuous hover: still inside the 120 ms debounce.
        val earlyEvents = e.advanceTime(100L)
        assertFalse(earlyEvents.any { it is GameEvent.TargetLocked })
        val mid = e.allBlobs().first { it.id == target.id }
        assertEquals(0f, mid.charge, 1e-6f)
        assertEquals(BlobState.DRIFTING, mid.state)

        // Another ~150 ms crosses the debounce and starts filling.
        val lockEvents = e.advanceTime(150L)
        assertTrue(lockEvents.any { it is GameEvent.TargetLocked && it.blobId == target.id })

        // Fill to full (total locked filling time reaches 600 ms).
        val fullEvents = e.advanceTime(600L)
        assertTrue(fullEvents.any { it is GameEvent.ChargeFull && it.blobId == target.id })
        val charged = e.allBlobs().first { it.id == target.id }
        assertEquals(1f, charged.charge, 1e-6f)
        assertEquals(BlobState.TARGETED, charged.state)

        val outcome = e.repel(target.id)
        assertNotNull(outcome)
        checkNotNull(outcome)
        assertTrue(outcome.perfect)
        assertEquals(1f, outcome.charge, 1e-6f)
        assertEquals(1, outcome.combo)
        assertEquals(GameRules.repelScore(1f, 1) + GameRules.PERFECT_BONUS, outcome.scoreGained)
        assertEquals(210, outcome.scoreGained) // 150 base + 10 combo + 50 perfect
        assertEquals(210, e.score)
        assertEquals(1, e.repelledCount)
        assertEquals(1, e.perfectCount)
        assertEquals(1, e.maxCombo)
        assertEquals(10, e.energy) // combo-1 energy gain is the base 10
        assertEquals(BlobState.REPELLED, e.allBlobs().first { it.id == target.id }.state)

        val repelEvents = e.drainEvents()
        assertTrue(repelEvents.any { ev -> ev is GameEvent.BlobRepelled && ev.outcome.blobId == target.id })
    }

    @Test
    fun chargeDecaysOver180MsWhenTargetSwitchesAndNeverTransfers() {
        val e = engine(seed = 123L)
        startPlaying(e)
        e.advanceTime(2_000L)
        val blobs = e.activeBlobs()
        assertTrue("need at least two spawned blobs", blobs.size >= 2)
        val a = blobs.first()
        val b = blobs.last()

        // Charge A to roughly full-ish (~550 ms of filling after lock).
        e.setHoverTarget(a.id)
        e.advanceTime(700L)
        val chargeABefore = e.allBlobs().first { it.id == a.id }.charge
        assertTrue(chargeABefore > 0.8f)

        // Switch to B and wait a full decay window.
        e.setHoverTarget(b.id)
        e.advanceTime(180L)

        val aAfter = e.allBlobs().first { it.id == a.id }
        val bAfter = e.allBlobs().first { it.id == b.id }
        assertEquals("old target charge must decay to zero", 0f, aAfter.charge, 1e-6f)
        assertTrue("new target must not inherit charge", bAfter.charge < 0.1f)

        val outcome = e.repel(b.id)
        assertNotNull(outcome)
        checkNotNull(outcome)
        assertFalse(outcome.perfect)
        // Score stays consistent with the actual (small) charge and combo level.
        assertEquals(
            GameRules.repelScore(outcome.charge, outcome.combo),
            outcome.scoreGained,
        )
    }

    @Test
    fun keyboardCycleMovesTargetAmongAliveBlobs() {
        val e = engine(seed = 123L)
        startPlaying(e)
        e.advanceTime(2_000L)
        val ids = e.activeBlobs().map { it.id }
        assertTrue(ids.size >= 2)

        assertNull(e.hoveredTargetId)
        val first = e.cycleHoverTarget(forward = true)
        assertEquals(ids.first(), first)
        val second = e.cycleHoverTarget(forward = true)
        assertEquals(ids[1], second)
        // Wrap around.
        repeat(ids.size - 2) { e.cycleHoverTarget(true) }
        assertEquals(ids.first(), e.cycleHoverTarget(true))
        // Backward wraps to last.
        assertEquals(ids.last(), e.cycleHoverTarget(forward = false))
    }

    @Test
    fun repelWithoutIdUsesLatestCycledTargetBeforeStaleLock() {
        // Regression for the stale-lock routing bug: after locking A for the
        // 120 ms debounce, cycling the keyboard crosshair to B and immediately
        // submitting a no-arg repel must hit B (the latest hover intent), not
        // the lock that has not caught up yet.
        val e = engine(seed = 123L)
        startPlaying(e)
        e.advanceTime(2_000L)
        val ids = e.activeBlobs().map { it.id }
        assertTrue("need at least two spawned blobs", ids.size >= 2)
        val a = ids.first()
        val b = ids[1]

        e.setHoverTarget(a)
        // advanceTime drains events through step(), so inspect its returned list.
        val lockEvents = e.advanceTime(200L) // crosses the 120 ms lock debounce -> lockedTargetId = A
        assertTrue(lockEvents.any { it is GameEvent.TargetLocked && it.blobId == a })

        assertEquals(b, e.cycleHoverTarget(forward = true))
        val outcome = e.repel()
        assertNotNull("no-arg repel after cycle must not be swallowed", outcome)
        checkNotNull(outcome)
        assertEquals("must commit the freshly cycled target B", b, outcome.blobId)
        assertEquals(1, e.repelledCount)
        val aState = e.allBlobs().first { it.id == a }.state
        assertTrue(
            "stale locked target A must not have been repelled (was $aState)",
            aState == BlobState.DRIFTING || aState == BlobState.TARGETED,
        )
    }

    @Test
    fun repelWithoutIdSkipsDeadHoverAndFallsBackToActiveLock() {
        val e = engine(seed = 123L)
        startPlaying(e)
        e.advanceTime(2_000L)
        val ids = e.activeBlobs().map { it.id }
        val a = ids.first()
        val b = ids[1]

        e.setHoverTarget(a)
        e.advanceTime(200L)
        e.drainEvents()

        // Cycle to B and repel it explicitly; the raw hover stays on the now
        // terminal B while the debounced lock still points at active A.
        e.cycleHoverTarget(forward = true)
        assertNotNull(e.repel(b))
        assertEquals(BlobState.REPELLED, e.allBlobs().first { it.id == b }.state)

        val outcome = e.repel()
        assertNotNull(outcome)
        assertEquals(a, outcome?.blobId)
    }

    @Test
    fun ultimateOnEmptyFieldIsNoOpAndKeepsEnergyAndCount() {
        // Regression: the ultimate used to fire whenever energy was full even
        // with zero active blobs, spending energy, counting the ultimate and
        // emitting UltimateReleased(0) (which triggered full clear feedback).
        val e = engine(difficulty = Difficulty.NORMAL, seed = 11L)
        startPlaying(e)

        var guard = 0
        while (e.energy < GameRules.ULTIMATE_ENERGY_MAX && guard < 400) {
            guard++
            repelAllActive(e)
            e.advanceTime(100L)
        }
        assertEquals(GameRules.ULTIMATE_ENERGY_MAX, e.energy)

        // Repel every currently active blob without stepping the schedule, so
        // the field is empty while energy is still full.
        repelAllActive(e)
        assertEquals(0, e.activeBlobCount())

        val outcomes = e.activateUltimate()
        assertTrue("empty-field ultimate must produce no outcomes", outcomes.isEmpty())
        assertEquals("energy must not be spent on an empty field", 100, e.energy)
        assertEquals("ultimate count must not increment", 0, e.ultimateCount)
        assertTrue(
            "no UltimateReleased event may be emitted",
            e.drainEvents().none { it is GameEvent.UltimateReleased },
        )

        // With a blob present the same full energy still clears the field.
        // Poll for the next wave (the schedule has gaps between waves), using
        // the same wait pattern as the full-energy ultimate test.
        var wait = 0
        while (e.activeBlobCount() == 0 && wait < 300) {
            e.advanceTime(100L)
            wait++
        }
        val expectedTargets = e.activeBlobCount()
        assertTrue("expected blobs for the real ultimate after waiting", expectedTargets > 0)
        val clear = e.activateUltimate()
        assertEquals(expectedTargets, clear.size)
        assertTrue(clear.all { it.viaUltimate })
        assertTrue(e.activeBlobs().isEmpty())
        assertEquals(0, e.energy)
        assertEquals(1, e.ultimateCount)
        val ultimateEvents = e.drainEvents().filterIsInstance<GameEvent.UltimateReleased>()
        assertEquals(1, ultimateEvents.size)
        assertEquals(expectedTargets, ultimateEvents.single().repelledCount)
    }

    // ------------------------------------------------------------------
    // Combo / milestones / energy
    // ------------------------------------------------------------------

    @Test
    fun comboChainsAndMilestoneBonusAtFive() {
        // Hard first wave always has 5–7 blobs, enough to reach combo 5 quickly.
        val e = engine(difficulty = Difficulty.HARD, seed = 7L)
        startPlaying(e)

        val outcomes = ArrayList<RepelOutcome>()
        val allEvents = ArrayList<GameEvent>()
        var guard = 0
        while (e.maxCombo < 5 && guard < 300) {
            guard++
            outcomes += repelAllActive(e)
            allEvents += e.advanceTime(100L)
        }

        // A single poll batch may repel several blobs at once and overshoot 5;
        // the milestone at exactly combo 5 must still have fired.
        assertTrue(e.maxCombo >= 5)
        val fifth = outcomes.last { it.combo == 5 }
        assertEquals(100, fifth.milestoneBonus)
        assertEquals(0f, fifth.charge, 1e-6f) // quick zero-charge releases
        assertEquals(e.score, outcomes.sumOf { it.scoreGained })

        assertTrue(
            allEvents.any { it is GameEvent.ComboMilestone && it.combo == 5 && it.bonus == 100 },
        )
    }

    @Test
    fun comboExpiresAfter3000MsWindowAndRestartsAtOne() {
        val e = engine(difficulty = Difficulty.HARD, seed = 7L)
        startPlaying(e)

        var guard = 0
        while (e.combo < 3 && guard < 300) {
            guard++
            repelAllActive(e)
            e.advanceTime(100L)
        }
        assertTrue(e.combo >= 3)
        assertTrue(e.maxCombo >= 3)

        // No repels for longer than the combo window.
        e.advanceTime(3_100L)
        assertEquals(0, e.combo)

        val next = e.activeBlobs().firstOrNull() ?: run {
            e.advanceTime(500L)
            e.activeBlobs().first()
        }
        val outcome = e.repel(next.id)
        assertNotNull(outcome)
        assertEquals(1, outcome?.combo)
        assertEquals(1, e.combo)
    }

    @Test
    fun ultimateRequiresFullEnergyClearsAllAndResetsEnergy() {
        val e = engine(seed = 11L)
        startPlaying(e)

        // Not enough energy yet.
        assertTrue(e.activateUltimate().isEmpty())
        assertEquals(0, e.ultimateCount)

        // Drive repels across waves until energy is full (energy persists across
        // combo resets; each repel grants 10 + 2*(combo-1)).
        var guard = 0
        while (e.energy < GameRules.ULTIMATE_ENERGY_MAX && guard < 400) {
            guard++
            repelAllActive(e)
            e.advanceTime(100L)
        }
        assertEquals(GameRules.ULTIMATE_ENERGY_MAX, e.energy)

        // Make sure there are active blobs on screen for the clear. Between waves
        // there can be a ~10 s empty gap, so wait up to 30 s of virtual time.
        var wait = 0
        while (e.activeBlobCount() == 0 && wait < 300) {
            e.advanceTime(100L)
            wait++
        }
        val targetCount = e.activeBlobCount()
        assertTrue("expected active blobs for ultimate", targetCount > 0)

        val outcomes = e.activateUltimate()
        assertEquals(targetCount, outcomes.size)
        assertTrue(outcomes.all { it.viaUltimate })
        assertEquals(0, e.energy)
        assertEquals(1, e.ultimateCount)
        assertTrue(e.activeBlobs().isEmpty())

        val events = e.drainEvents()
        val ultimateEvent = events.filterIsInstance<GameEvent.UltimateReleased>().single()
        assertEquals(targetCount, ultimateEvent.repelledCount)
        assertEquals(0, ultimateEvent.energyAfter)

        // Energy was not re-granted by the ultimate-cleared repels.
        assertEquals(0, e.energy)
    }

    @Test
    fun screenFullThresholdsComeFromDifficultyTable() {
        assertEquals(8, Difficulty.EASY.fullScreenThreshold)
        assertEquals(10, Difficulty.NORMAL.fullScreenThreshold)
        assertEquals(12, Difficulty.HARD.fullScreenThreshold)
        val e = engine(Difficulty.EASY)
        startPlaying(e)
        assertFalse(e.isScreenFull())
    }

    // ------------------------------------------------------------------
    // Escapes / calm / end conditions
    // ------------------------------------------------------------------

    @Test
    fun escapedBlobDrainsCalmBreaksComboAndSettlesCalmDepletedOnHard() {
        val e = engine(difficulty = Difficulty.HARD, seed = 21L)
        startPlaying(e)

        // Build a small combo first so the escape must break it.
        var guard = 0
        while (e.combo < 2 && guard < 100) {
            guard++
            repelAllActive(e)
            e.advanceTime(100L)
        }
        assertEquals(2, e.combo)
        e.drainEvents()

        // Let the simulation run until settlement (Hard penalty 20 -> 5 escapes).
        val events = ArrayList<GameEvent>()
        var steps = 0
        while (e.phase != GamePhase.SETTLED && steps < 1_400) {
            steps++
            events += e.step(50L)
        }

        assertEquals(GamePhase.SETTLED, e.phase)
        val result = e.result()
        assertNotNull(result)
        checkNotNull(result)
        assertEquals(EndReason.CALM_DEPLETED, result.stats.endedReason)
        assertEquals(0, result.stats.calm)
        assertTrue("expected at least 5 escapes, got ${e.escapedCount}", e.escapedCount >= 5)
        assertEquals("escape must reset combo", 0, e.combo)
        assertEquals(TitleEvaluator.WORRIES_CLOSE.id, result.titleId)
        assertTrue(events.filterIsInstance<GameEvent.BlobEscaped>().size >= 5)
        assertTrue(events.any { it is GameEvent.RoundSettled })
        // Result timestamp comes from the injectable clock.
        assertEquals(1_700_000_000_123L, result.achievedAtEpochMs)
        assertEquals("test-session", result.sessionId)
    }

    @Test
    fun timeUpSettlesAtFullDurationWhenPlayerKeepsRepelling() {
        val e = engine(difficulty = Difficulty.EASY, seed = 5L)
        startPlaying(e)

        val events = ArrayList<GameEvent>()
        var elapsed = 0L
        while (elapsed < Difficulty.EASY.durationMs) {
            repelAllActive(e)
            events += e.advanceTime(250L)
            elapsed += 250L
        }

        assertEquals(GamePhase.SETTLED, e.phase)
        val result = e.result()
        assertNotNull(result)
        checkNotNull(result)
        assertEquals(EndReason.TIME_UP, result.stats.endedReason)
        assertEquals(Difficulty.EASY.durationMs, result.stats.durationMs)
        assertTrue(result.stats.repelled > 0)
        assertTrue("repelling everything should prevent calm loss", result.stats.calm > 0)
        assertTrue(
            "no blob should reach the near line when repelled promptly",
            events.none { it is GameEvent.BlobEscaped },
        )
        assertTrue(TitleEvaluator.BY_ID.containsKey(result.titleId))
    }

    @Test
    fun engineExposesDeterministicPlanAndRespectsSpawnCap() {
        val e = engine(Difficulty.NORMAL, seed = 123L)
        assertEquals(e.plan, WaveDirector(Difficulty.NORMAL, 123L).plan())
        // The cap is the difficulty max; the queue never spawns beyond it in one step.
        startPlaying(e)
        e.advanceTime(20_000L) // several waves due
        assertTrue(e.activeBlobCount() <= Difficulty.NORMAL.maxOnScreen)
    }
}
