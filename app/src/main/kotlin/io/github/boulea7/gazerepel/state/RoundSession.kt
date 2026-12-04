package io.github.boulea7.gazerepel.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GameEngine
import io.github.boulea7.gazerepel.core.GamePhase

/**
 * One active round: the pure [GameEngine] plus the per-frame HUD snapshot that
 * Compose observes. The engine itself is not Compose state (the Canvas reads it
 * directly inside DrawScope); only the small HUD data class is published each
 * frame so the top bar / Augment recompose cheaply.
 */
class RoundSession(
    val difficulty: Difficulty,
    seed: Long,
    /**
     * Non-null ISO local-date key when this round is the daily challenge
     * (seed derived from that date by [io.github.boulea7.gazerepel.core.DailyChallenge]);
     * null for normal random-seed and typed-code rounds.
     */
    val dailyDateKey: String? = null,
) {
    val engine: GameEngine = GameEngine(difficulty = difficulty, seed = seed)

    var hud by mutableStateOf(HudSnapshot())
        private set

    fun publishHud(snapshot: HudSnapshot) {
        hud = snapshot
    }
}

/** Immutable-ish HUD values published by the frame loop. */
data class HudSnapshot(
    val phase: GamePhase = GamePhase.COUNTDOWN,
    val countdownSecond: Int = 3,
    val timeRemainingMs: Long = 0L,
    val score: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val calm: Int = 100,
    val energy: Int = 0,
    val screenFull: Boolean = false,
    val lockedType: BlobType? = null,
    val lockedCharge: Float = 0f,
    val activeCount: Int = 0,
) {
    val timeMmSs: String
        get() {
            val totalSec = (timeRemainingMs / 1000L).toInt()
            val m = totalSec / 60
            val s = totalSec % 60
            return "%d:%02d".format(m, s)
        }

    val ultimateReady: Boolean get() = energy >= 100
}
