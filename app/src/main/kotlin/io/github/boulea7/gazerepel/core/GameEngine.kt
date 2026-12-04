package io.github.boulea7.gazerepel.core

import java.util.ArrayDeque
import java.util.EnumMap
import java.util.UUID

/**
 * Pure-Kotlin round engine: the state machine, fixed-step timing, gaze charge
 * rhythm, wave spawning, scoring / combo / ultimate rules, calm and end conditions
 * from SPEC §4.
 *
 * Time is virtual and driven by the caller through [step] (the UI frame loop
 * passes frame nanos converted to ms; the stability script and JVM tests drive
 * it directly). Pausing freezes every clock: [step] is a no-op while
 * [GamePhase.PAUSED]. Frame deltas are clamped to [GameRules.MAX_FRAME_DT_MS].
 *
 * The engine is not thread-safe; the UI drives it from a single frame loop /
 * main thread, and tests drive it from one thread.
 */
class GameEngine(
    val difficulty: Difficulty,
    val seed: Long,
    val sessionId: String = UUID.randomUUID().toString(),
    /** Epoch-millis clock used only for the persisted result timestamp. */
    private val epochClock: () -> Long = { System.currentTimeMillis() },
    waveDirector: WaveDirector = WaveDirector(difficulty, seed),
) {
    /** Deterministic spawn schedule for this round (exposed for tests / tooling). */
    val plan: List<PlannedBlob> = waveDirector.plan()

    private val spawnQueue: ArrayDeque<PlannedBlob> =
        ArrayDeque(plan.sortedBy { it.spawnAtMs })

    private val blobs = ArrayList<Blob>()
    private val pendingEvents = ArrayList<GameEvent>()

    // --- Phase / clocks ---
    var phase: GamePhase = GamePhase.COUNTDOWN
        private set

    /** Play-clock milliseconds accumulated while PLAYING (frozen on pause). */
    var playTimeMs: Long = 0L
        private set

    var countdownRemainingMs: Long = GameRules.COUNTDOWN_MS
        private set

    var timeRemainingMs: Long = difficulty.durationMs
        private set

    private var lastCountdownSecond: Int = GameRules.countdownSecond(countdownRemainingMs)

    // --- Player state ---
    var calm: Int = GameRules.CALM_MAX
        private set
    var score: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var comboExpiryMs: Long = 0L
        private set
    var energy: Int = 0
        private set

    var repelledCount: Int = 0
        private set
    var perfectCount: Int = 0
        private set
    var escapedCount: Int = 0
        private set
    var ultimateCount: Int = 0
        private set

    private val typeRepelled: EnumMap<BlobType, Int> = EnumMap(BlobType::class.java)

    private var settledResult: RoundResult? = null

    // --- Targeting / charge rhythm ---
    /** Raw hover / ray / keyboard target id set by the input layer each frame. */
    var hoveredTargetId: Long? = null
        private set

    /**
     * Dedicated keyboard virtual-crosshair marker slot (SPEC §6
     * `keyboardTargetId`). It mirrors [hoveredTargetId] whenever Tab / arrows
     * cycle the target, but is independent so the four-corner marker can be
     * drawn immediately after a cycle — without waiting for the 120 ms lock
     * debounce that gates charge. Gaze / ray hover clears it via
     * [clearKeyboardCrosshair] once the eye/ray path takes over.
     */
    var keyboardCrosshairId: Long? = null
        private set

    private var candidateId: Long? = null
    private var lockDebounceMs: Long = 0L
    private var lockedTargetId: Long? = null

    private var nextBlobId: Long = 1L

    // ------------------------------------------------------------------
    // Public API
    // ------------------------------------------------------------------

    /** Current countdown big number (3 / 2 / 1). */
    val countdownSecond: Int
        get() = GameRules.countdownSecond(countdownRemainingMs)

    /** The settled round result, available after [GameEvent.RoundSettled]. */
    fun result(): RoundResult? = settledResult

    /** All entities for rendering, including short-lived REPELLED/ESCAPED ghosts. */
    fun allBlobs(): List<Blob> = blobs.toList()

    /** Currently targetable blobs (DRIFTING / TARGETED). */
    fun activeBlobs(): List<Blob> = blobs.filter { it.isActive() }

    /** Number of alive (targetable) blobs. */
    fun activeBlobCount(): Int = blobs.count { it.isActive() }

    /** True when alive count reaches the difficulty full-screen hint threshold. */
    fun isScreenFull(): Boolean = activeBlobCount() >= difficulty.fullScreenThreshold

    /**
     * Feed the current gaze / ray / keyboard hover target. `null` means the
     * pointer left every hit box. The engine applies the 120 ms debounce and the
     * 600 ms charge integration on subsequent [step] calls.
     */
    fun setHoverTarget(blobId: Long?) {
        hoveredTargetId = blobId
    }

    /**
     * Move the keyboard / virtual crosshair among alive blobs in spawn order.
     * Returns the new target id, or null when no blob is alive.
     */
    fun cycleHoverTarget(forward: Boolean = true): Long? {
        val ids = activeBlobs().map { it.id }
        if (ids.isEmpty()) {
            hoveredTargetId = null
            keyboardCrosshairId = null
            return null
        }
        val currentIndex = ids.indexOf(hoveredTargetId)
        val nextIndex = when {
            currentIndex < 0 -> if (forward) 0 else ids.lastIndex
            forward -> (currentIndex + 1) % ids.size
            else -> (currentIndex - 1 + ids.size) % ids.size
        }
        hoveredTargetId = ids[nextIndex]
        // Independent marker slot: the Canvas draws the four-corner crosshair
        // from this value on the very next frame, while hoveredTargetId keeps
        // driving the debounced charge pipeline.
        keyboardCrosshairId = ids[nextIndex]
        return hoveredTargetId
    }

    /**
     * Clear the keyboard crosshair marker. Called when gaze / ray hover enters a
     * hit box so the eye/ray path owns the target indication again (the charge
     * ring takes over once the debounced lock engages).
     */
    fun clearKeyboardCrosshair() {
        keyboardCrosshairId = null
    }

    /** Pause the round; only valid while PLAYING. Clocks freeze until [resume]. */
    fun pause() {
        if (phase != GamePhase.PLAYING) return
        phase = GamePhase.PAUSED
        pendingEvents += GameEvent.PhaseChanged(phase)
    }

    /** Resume a paused round; only valid while PAUSED. */
    fun resume() {
        if (phase != GamePhase.PAUSED) return
        phase = GamePhase.PLAYING
        pendingEvents += GameEvent.PhaseChanged(phase)
    }

    fun togglePause() {
        when (phase) {
            GamePhase.PLAYING -> pause()
            GamePhase.PAUSED -> resume()
            else -> Unit
        }
    }

    /**
     * Advance the simulation by [dtMsRaw] milliseconds. Returns and drains the
     * events produced during this step. Frame deltas are clamped to 50 ms.
     */
    fun step(dtMsRaw: Long): List<GameEvent> {
        val dt = dtMsRaw.coerceIn(0L, GameRules.MAX_FRAME_DT_MS)
        if (phase == GamePhase.PAUSED ||
            phase == GamePhase.SETTLED ||
            phase == GamePhase.HOME
        ) {
            return drainEvents()
        }

        if (phase == GamePhase.COUNTDOWN) {
            advanceCountdown(dt)
            return drainEvents()
        }

        // PLAYING
        playTimeMs += dt
        timeRemainingMs = (difficulty.durationMs - playTimeMs).coerceAtLeast(0L)

        expireComboIfWindowPassed()
        updateTargeting(dt)
        spawnDueBlobs()
        updateBlobMotion()
        pruneTerminalBlobs()

        if (phase == GamePhase.PLAYING && timeRemainingMs <= 0L) {
            settle(EndReason.TIME_UP)
        }
        return drainEvents()
    }

    /**
     * Test / stability-script helper: advance virtual time in clamped frame
     * chunks until [ms] milliseconds are consumed, accumulating all events.
     */
    fun advanceTime(ms: Long): List<GameEvent> {
        val collected = ArrayList<GameEvent>()
        var remaining = ms.coerceAtLeast(0L)
        while (remaining > 0L) {
            val chunk = minOf(remaining, GameRules.MAX_FRAME_DT_MS)
            collected += step(chunk)
            remaining -= chunk
        }
        return collected
    }

    /**
     * Submit a repel for [requestedId] (pinch / trigger / Space / Enter).
     * When null, the latest input intent wins: the raw hover / keyboard-cycle
     * target first, then the debounced lock. The 120 ms lock debounce gates
     * charge fill and [GameEvent.TargetLocked] only — it must never route a
     * quick keyboard release to a stale locked blob. Candidates that no longer
     * have an active body are skipped so a dead crosshair does not swallow the
     * input while another target is still available.
     * Returns the outcome, or null when the round is not playing or no active
     * target exists.
     */
    fun repel(requestedId: Long? = null): RepelOutcome? {
        if (phase != GamePhase.PLAYING) return null
        val id = requestedId
            ?: hoveredTargetId?.takeIf { findActiveBlob(it) != null }
            ?: lockedTargetId?.takeIf { findActiveBlob(it) != null }
            ?: return null
        val blob = findActiveBlob(id) ?: return null
        return applyRepel(blob, viaUltimate = false, grantEnergy = true)
    }

    /**
     * Release the screen-clearing ultimate when energy is full AND at least one
     * blob is active. Every active blob is repelled with normal scoring; energy
     * is reset to zero and the ultimate count increments. An empty field is a
     * no-op: no energy is spent, no count/event/feedback is produced (SPEC §4.3
     * step 10 semantics — the ultimate clears the whole screen of blobs).
     * Returns the per-blob outcomes (empty when unavailable or the field is empty).
     */
    fun activateUltimate(): List<RepelOutcome> {
        if (phase != GamePhase.PLAYING) return emptyList()
        if (energy < GameRules.ULTIMATE_ENERGY_MAX) return emptyList()
        val targets = blobs.filter { it.isActive() }
        if (targets.isEmpty()) return emptyList()

        energy = 0
        ultimateCount += 1

        val outcomes = targets.map { blob ->
            applyRepel(blob, viaUltimate = true, grantEnergy = false)
        }
        pendingEvents += GameEvent.UltimateReleased(
            repelledCount = outcomes.size,
            outcomes = outcomes,
            energyAfter = energy,
        )
        return outcomes
    }

    /** Drains and returns all pending events (also called by [step]). */
    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val out = ArrayList(pendingEvents)
        pendingEvents.clear()
        return out
    }

    // ------------------------------------------------------------------
    // Countdown
    // ------------------------------------------------------------------

    private fun advanceCountdown(dt: Long) {
        countdownRemainingMs -= dt
        val second = countdownSecond
        if (second != lastCountdownSecond && countdownRemainingMs > 0L) {
            lastCountdownSecond = second
            pendingEvents += GameEvent.CountdownTick(second)
        }
        if (countdownRemainingMs <= 0L) {
            countdownRemainingMs = 0L
            phase = GamePhase.PLAYING
            playTimeMs = 0L
            timeRemainingMs = difficulty.durationMs
            pendingEvents += GameEvent.RoundStarted(difficulty.durationMs)
        }
    }

    // ------------------------------------------------------------------
    // Combo / targeting / charge
    // ------------------------------------------------------------------

    private fun expireComboIfWindowPassed() {
        if (combo > 0 && playTimeMs > comboExpiryMs) {
            combo = 0
            comboExpiryMs = 0L
        }
    }

    private fun updateTargeting(dt: Long) {
        val candidate = hoveredTargetId?.takeIf { id -> findActiveBlob(id) != null }

        if (candidate != candidateId) {
            candidateId = candidate
            lockDebounceMs = 0L
        } else if (candidate != null) {
            lockDebounceMs += dt
        }

        val lockedNow = candidate != null &&
            lockDebounceMs >= GameRules.LOCK_DEBOUNCE_MS
        if (lockedNow && lockedTargetId != candidate) {
            lockedTargetId = candidate
            val blob = candidate?.let { findBlob(it) }
            if (blob != null) {
                pendingEvents += GameEvent.TargetLocked(blob.id, blob.type)
            }
        }

        for (index in blobs.indices) {
            val blob = blobs[index]
            if (!blob.isActive()) continue

            val isLockedTarget = lockedNow && blob.id == candidate
            val newCharge = GameRules.advanceCharge(blob.charge, dt, filling = isLockedTarget)
            var updated = blob.copy(
                charge = newCharge,
                state = if (isLockedTarget) BlobState.TARGETED else BlobState.DRIFTING,
            )
            if (isLockedTarget &&
                newCharge >= 1f &&
                !blob.fullChargeAnnounced
            ) {
                updated = updated.copy(fullChargeAnnounced = true)
                pendingEvents += GameEvent.ChargeFull(blob.id)
            }
            blobs[index] = updated
        }
    }

    // ------------------------------------------------------------------
    // Spawning / motion / escape
    // ------------------------------------------------------------------

    private fun spawnDueBlobs() {
        while (spawnQueue.isNotEmpty()) {
            val next = spawnQueue.first()
            if (next.spawnAtMs > playTimeMs) break
            // Cap gating: when the screen is full, leave due spawns queued and
            // retry on later steps (SPEC §4.1: over-cap waves are delayed).
            if (activeBlobCount() >= difficulty.maxOnScreen) break

            spawnQueue.removeFirst()
            val id = nextBlobId++
            blobs += Blob(
                id = id,
                type = next.type,
                wave = next.wave,
                laneX = next.laneX,
                depth = 0f,
                speed = next.speed,
                wobblePhase = next.wobblePhase,
                travelMs = next.travelMs,
                bornAtMs = playTimeMs,
                fastVariant = next.fastVariant,
            )
        }
    }

    private fun updateBlobMotion() {
        for (index in blobs.indices) {
            val blob = blobs[index]
            when (blob.state) {
                BlobState.DRIFTING, BlobState.TARGETED -> {
                    val age = playTimeMs - blob.bornAtMs
                    val depth = (age.toFloat() / blob.travelMs).coerceIn(0f, 1f)
                    if (depth >= 1f) {
                        blobs[index] = blob.copy(
                            depth = 1f,
                            state = BlobState.ESCAPED,
                            terminalAtMs = playTimeMs,
                        )
                        handleEscape(blob)
                        if (phase != GamePhase.PLAYING) return
                    } else {
                        blobs[index] = blob.copy(depth = depth)
                    }
                }

                BlobState.REPELLED, BlobState.ESCAPED -> Unit // aged by pruneTerminalBlobs
            }
        }
    }

    private fun pruneTerminalBlobs() {
        blobs.removeAll { blob ->
            (blob.state == BlobState.REPELLED || blob.state == BlobState.ESCAPED) &&
                playTimeMs - blob.terminalAtMs >= GameRules.TERMINAL_KEEP_MS
        }
    }

    private fun handleEscape(blob: Blob) {
        escapedCount += 1
        calm = (calm - difficulty.calmPenalty).coerceAtLeast(0)
        // An escape breaks the combo chain immediately.
        combo = 0
        comboExpiryMs = 0L
        pendingEvents += GameEvent.BlobEscaped(
            blobId = blob.id,
            type = blob.type,
            calmAfter = calm,
            penalty = difficulty.calmPenalty,
        )
        if (calm <= 0) {
            settle(EndReason.CALM_DEPLETED)
        }
    }

    // ------------------------------------------------------------------
    // Repel / scoring / ultimate
    // ------------------------------------------------------------------

    private fun applyRepel(
        blob: Blob,
        viaUltimate: Boolean,
        grantEnergy: Boolean,
    ): RepelOutcome {
        // Defensive expiry check (the per-step check handles the frame loop).
        if (combo > 0 && playTimeMs > comboExpiryMs) {
            combo = 0
            comboExpiryMs = 0L
        }

        combo += 1
        if (combo > maxCombo) maxCombo = combo
        comboExpiryMs = playTimeMs + GameRules.COMBO_WINDOW_MS

        val charge = blob.charge.coerceIn(0f, 1f)
        val perfect = GameRules.isPerfectCharge(charge)
        val chargeScore = GameRules.repelBaseScore(charge)
        val comboScore = combo * GameRules.COMBO_SCORE_PER_LEVEL
        val perfectBonus = if (perfect) GameRules.PERFECT_BONUS else 0
        val milestoneBonus = GameRules.milestoneBonus(combo)
        val gained = chargeScore + comboScore + perfectBonus + milestoneBonus

        score += gained
        repelledCount += 1
        if (perfect) perfectCount += 1
        typeRepelled[blob.type] = (typeRepelled[blob.type] ?: 0) + 1

        val energyGained = if (grantEnergy) {
            val gain = GameRules.ultimateEnergyGain(combo)
            energy = (energy + gain).coerceAtMost(GameRules.ULTIMATE_ENERGY_MAX)
            gain
        } else {
            0
        }

        updateBlob(blob.id) {
            it.copy(
                state = BlobState.REPELLED,
                charge = charge,
                terminalAtMs = playTimeMs,
            )
        }

        val outcome = RepelOutcome(
            blobId = blob.id,
            type = blob.type,
            charge = charge,
            scoreGained = gained,
            combo = combo,
            perfect = perfect,
            milestoneBonus = milestoneBonus,
            energyGained = energyGained,
            viaUltimate = viaUltimate,
        )
        pendingEvents += GameEvent.BlobRepelled(outcome)
        if (milestoneBonus > 0) {
            pendingEvents += GameEvent.ComboMilestone(combo, milestoneBonus)
        }
        return outcome
    }

    // ------------------------------------------------------------------
    // Settlement
    // ------------------------------------------------------------------

    private fun settle(reason: EndReason) {
        if (phase == GamePhase.SETTLED) return
        phase = GamePhase.SETTLED

        val elapsed = playTimeMs.coerceAtMost(difficulty.durationMs)
        val stats = RoundStats(
            score = score,
            repelled = repelledCount,
            maxCombo = maxCombo,
            perfectCount = perfectCount,
            escaped = escapedCount,
            ultimateCount = ultimateCount,
            calm = calm,
            durationMs = elapsed,
            endedReason = reason,
        )
        val title = TitleEvaluator.evaluate(
            stats = stats,
            overtimeRepelled = typeRepelled[BlobType.OVERTIME] ?: 0,
            unreadRepelled = typeRepelled[BlobType.UNREAD] ?: 0,
        )
        val result = RoundResult(
            sessionId = sessionId,
            difficulty = difficulty,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = epochClock(),
            seed = seed,
        )
        settledResult = result
        pendingEvents += GameEvent.RoundSettled(result)
    }

    // ------------------------------------------------------------------
    // Entity helpers
    // ------------------------------------------------------------------

    private fun findBlob(id: Long): Blob? = blobs.firstOrNull { it.id == id }

    private fun findActiveBlob(id: Long): Blob? =
        blobs.firstOrNull { it.id == id && it.isActive() }

    private inline fun updateBlob(id: Long, transform: (Blob) -> Blob) {
        val index = blobs.indexOfFirst { it.id == id }
        if (index >= 0) blobs[index] = transform(blobs[index])
    }
}
