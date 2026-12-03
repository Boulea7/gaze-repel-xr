package io.github.boulea7.gazerepel.core

/**
 * One-shot feedback / state events emitted by [GameEngine].
 *
 * The Android layer drains these after each `step` (and after direct actions) to
 * trigger haptics, SoundPool cues, particles and UI toasts. The core itself never
 * touches Android, audio or haptics.
 */
sealed interface GameEvent {

    /** Countdown big number changed to [second] (3 → 2 → 1). */
    data class CountdownTick(val second: Int) : GameEvent

    /** Countdown finished; the playing clock starts with [durationMs]. */
    data class RoundStarted(val durationMs: Long) : GameEvent

    /** A blob passed the 120 ms lock debounce and now shows the target ring. */
    data class TargetLocked(val blobId: Long, val type: BlobType) : GameEvent

    /** A locked blob's charge ring reached 100% (bell + 12 ms haptic). */
    data class ChargeFull(val blobId: Long) : GameEvent

    /** A single blob was repelled by pinch / trigger / keyboard / ultimate. */
    data class BlobRepelled(val outcome: RepelOutcome) : GameEvent

    /** A combo milestone threshold was reached; [bonus] was added to the score. */
    data class ComboMilestone(val combo: Int, val bonus: Int) : GameEvent

    /** A blob reached the near line; calm was reduced and combo broken. */
    data class BlobEscaped(
        val blobId: Long,
        val type: BlobType,
        val calmAfter: Int,
        val penalty: Int,
    ) : GameEvent

    /** The screen-clearing ultimate was released; all active blobs were repelled. */
    data class UltimateReleased(
        val repelledCount: Int,
        val outcomes: List<RepelOutcome>,
        val energyAfter: Int,
    ) : GameEvent

    /** Phase changed (pause / resume). */
    data class PhaseChanged(val phase: GamePhase) : GameEvent

    /** The round settled; the result is ready for the settlement card / repository. */
    data class RoundSettled(val result: RoundResult) : GameEvent
}

/** Detailed outcome of one repel, used by scoring, events and tests. */
data class RepelOutcome(
    val blobId: Long,
    val type: BlobType,
    /** Charge at release, 0..1. */
    val charge: Float,
    /** Total points added (charge score + combo term + perfect + milestone). */
    val scoreGained: Int,
    /** Combo level after this repel (1-based). */
    val combo: Int,
    val perfect: Boolean,
    /** Milestone bonus included in [scoreGained] (0 when no milestone). */
    val milestoneBonus: Int,
    /** Ultimate energy granted by this repel (0 for ultimate-cleared blobs). */
    val energyGained: Int,
    /** True when this repel was caused by the screen-clearing ultimate. */
    val viaUltimate: Boolean,
)
