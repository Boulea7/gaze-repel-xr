package io.github.boulea7.gazerepel.core

import kotlin.math.round

/**
 * Central, testable tuning constants and pure rule functions from SPEC §4.4.
 * No Android or clock dependencies: every function is a deterministic value
 * transformation so JVM tests can pin the exact numbers.
 */
object GameRules {
    // --- Gaze lock / charge timing (SPEC §4.4) ---
    /** Hover must stay on a blob for this long before the target ring locks. */
    const val LOCK_DEBOUNCE_MS: Long = 120L

    /** Continuous locked gaze fills the charge ring from 0 to 1 in this long. */
    const val CHARGE_FULL_MS: Long = 600L

    /** Charge ring decays to zero after gaze leaves / switches in this long. */
    const val CHARGE_DECAY_MS: Long = 180L

    // --- Combo ---
    /** A repel extends the combo chain only within this window. */
    const val COMBO_WINDOW_MS: Long = 3_000L

    /** Charge at/above this counts as a perfect full charge (>= 0.99). */
    const val PERFECT_CHARGE_THRESHOLD: Float = 0.99f

    /** Flat bonus for a perfect (full) charge repel. */
    const val PERFECT_BONUS: Int = 50

    /** Base score coefficient: round(100 * (0.6 + 0.9 * charge)). */
    const val SCORE_BASE: Int = 100
    const val SCORE_MIN_FACTOR: Float = 0.6f
    const val SCORE_CHARGE_FACTOR: Float = 0.9f

    /** Each combo level adds this many points on top of the charge score. */
    const val COMBO_SCORE_PER_LEVEL: Int = 10

    // --- Calm (精神值) ---
    const val CALM_MAX: Int = 100

    // --- Ultimate (大招) energy ---
    const val ULTIMATE_ENERGY_MAX: Int = 100
    /** Every repel grants this much energy at combo level 1. */
    const val ULTIMATE_ENERGY_BASE: Int = 10
    /** Each extra combo level adds this much energy per repel. */
    const val ULTIMATE_ENERGY_COMBO_STEP: Int = 2

    // --- Frame loop safety / presentation lifetimes ---
    /** Frame dt is clamped to this to prevent background-resume jumps. */
    const val MAX_FRAME_DT_MS: Long = 50L

    /** Countdown 3-2-1 total duration. */
    const val COUNTDOWN_MS: Long = 3_000L

    /** Repel fly-away animation length (~450 ms ease-out, SPEC §4.3 step 7). */
    const val REPEL_ANIM_MS: Long = 450L

    /** Terminal blobs (repelled/escaped) stay in the entity list briefly for UI. */
    const val TERMINAL_KEEP_MS: Long = 520L

    /** First wave starts this long after PLAYING begins (stage settle-in). */
    const val FIRST_WAVE_DELAY_MS: Long = 1_200L

    /**
     * Base travel time at speed factor 1.0 (Normal), before per-blob variation.
     * Tuned so consecutive waves overlap enough to produce the designed
     * "full screen" crowd moments (see WaveOverlapTest guard against
     * Difficulty.fullScreenThreshold); the 2-3 sub-groups still appear as
     * small clusters from the vanishing point.
     */
    const val BASE_TRAVEL_MS: Long = 15_000L

    /** Hard-difficulty fast small variant travel multiplier. */
    const val FAST_VARIANT_TRAVEL_FACTOR: Float = 0.72f

    /** Hard-difficulty fast small variant speed multiplier on top of difficulty. */
    const val FAST_VARIANT_SPEED_FACTOR: Float = 1.35f

    /**
     * Charge score before combo / perfect bonuses:
     * `round(100 × (0.6 + 0.9 × charge))`.
     */
    fun repelBaseScore(charge: Float): Int {
        val c = charge.coerceIn(0f, 1f)
        return round(SCORE_BASE * (SCORE_MIN_FACTOR + SCORE_CHARGE_FACTOR * c)).toInt()
    }

    /** Full per-repel score including the combo-level term `comboAfter × 10`. */
    fun repelScore(charge: Float, comboAfter: Int): Int =
        repelBaseScore(charge) + comboAfter * COMBO_SCORE_PER_LEVEL

    /** A release is perfect when charge is at least 0.99 (SPEC §4.4). */
    fun isPerfectCharge(charge: Float): Boolean =
        charge.coerceIn(0f, 1f) >= PERFECT_CHARGE_THRESHOLD

    /**
     * Combo milestone bonus for reaching exactly [combo] (SPEC §4.4):
     * 5→100, 10→250, 15→500, 20→1000, 30→1000 (top reward retained).
     * Returns 0 for non-milestone combos.
     */
    fun milestoneBonus(combo: Int): Int = when (combo) {
        5 -> 100
        10 -> 250
        15 -> 500
        20 -> 1_000
        30 -> 1_000
        else -> 0
    }

    fun isMilestone(combo: Int): Boolean = milestoneBonus(combo) > 0

    /**
     * Ultimate energy gained by a repel at the given post-increment combo level:
     * base 10 plus 2 per combo level above 1 (SPEC §4.3 step 10).
     */
    fun ultimateEnergyGain(comboAfter: Int): Int =
        ULTIMATE_ENERGY_BASE +
            ULTIMATE_ENERGY_COMBO_STEP * (comboAfter - 1).coerceAtLeast(0)

    /** Advance a charge value by [dtMs]; [filling] fills toward 1, otherwise decays toward 0. */
    fun advanceCharge(charge: Float, dtMs: Long, filling: Boolean): Float {
        val dt = dtMs.coerceAtLeast(0L)
        return if (filling) {
            (charge + dt.toFloat() / CHARGE_FULL_MS).coerceAtMost(1f)
        } else {
            (charge - dt.toFloat() / CHARGE_DECAY_MS).coerceAtLeast(0f)
        }
    }

    /** Countdown big number (3/2/1) for [remainingMs] remaining. */
    fun countdownSecond(remainingMs: Long): Int =
        ((remainingMs + 999L) / 1_000L).coerceIn(1L, 3L).toInt()
}
