package io.github.boulea7.gazerepel.core

/**
 * Stage of the first-round contextual gaze coach (candidate #3).
 *
 * The coach teaches the core loop in three real-event-driven beats:
 *  [LOCK_HINT]  a blob passed the lock debounce (TargetLocked) -> "keep gazing";
 *  [CHARGE_HINT] the charge ring is full (ChargeFull) -> "pinch / trigger now";
 *  [SUCCESS]     the first repel landed (BlobRepelled / UltimateReleased) ->
 *                positive reinforcement and the combo/ultimate summary.
 * [HIDDEN] is both the initial state and the terminal state after
 * [dismiss] / [finishSuccess]; once [completed] is true every event is ignored
 * and the flag is persisted in Profile so the coach never returns.
 */
enum class CoachStage { HIDDEN, LOCK_HINT, CHARGE_HINT, SUCCESS }

/**
 * Pure-Kotlin coach state machine driven by the same [GameEvent] stream the UI
 * consumes. It has no Android/Compose dependencies so the transition rules are
 * covered by plain JUnit tests. The UI owns the timed SUCCESS -> finish and the
 * persistence call; [dismiss] is the explicit "知道了" skip path.
 */
class CoachGuide {

    var stage: CoachStage = CoachStage.HIDDEN
        private set

    var completed: Boolean = false
        private set

    /**
     * Feeds one engine event and returns the resulting stage. After
     * [completed] the stage stays [CoachStage.HIDDEN] and events are ignored.
     * A repel before the ring is full still advances LOCK_HINT/CHARGE_HINT
     * straight to SUCCESS (the player learned the action early).
     */
    fun onEvent(event: GameEvent): CoachStage {
        if (completed) return stage
        when (event) {
            is GameEvent.TargetLocked -> {
                if (stage == CoachStage.HIDDEN) stage = CoachStage.LOCK_HINT
            }

            is GameEvent.ChargeFull -> {
                if (stage == CoachStage.LOCK_HINT) stage = CoachStage.CHARGE_HINT
            }

            is GameEvent.BlobRepelled,
            is GameEvent.UltimateReleased -> {
                if (stage == CoachStage.LOCK_HINT || stage == CoachStage.CHARGE_HINT) {
                    stage = CoachStage.SUCCESS
                }
            }

            else -> Unit
        }
        return stage
    }

    /** Player tapped "知道了": permanently complete and hide immediately. */
    fun dismiss(): CoachStage {
        completed = true
        stage = CoachStage.HIDDEN
        return stage
    }

    /** The SUCCESS bubble finished its auto-dismiss timer: permanently complete. */
    fun finishSuccess(): CoachStage {
        completed = true
        stage = CoachStage.HIDDEN
        return stage
    }
}
