package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {

    @Test
    fun scoreFormulaMatchesSpecAtKeyCharges() {
        // round(100 * (0.6 + 0.9 * charge))
        assertEquals(60, GameRules.repelBaseScore(0f))
        assertEquals(105, GameRules.repelBaseScore(0.5f))
        assertEquals(150, GameRules.repelBaseScore(1f))
        // Out-of-range charges are clamped.
        assertEquals(60, GameRules.repelBaseScore(-0.5f))
        assertEquals(150, GameRules.repelBaseScore(1.5f))
    }

    @Test
    fun repelScoreAddsComboTerm() {
        // charge 1 -> base 150; combo 1 -> +10; combo 12 -> +120.
        assertEquals(160, GameRules.repelScore(1f, comboAfter = 1))
        assertEquals(270, GameRules.repelScore(1f, comboAfter = 12))
        // charge 0, combo 3 -> 60 + 30.
        assertEquals(90, GameRules.repelScore(0f, comboAfter = 3))
    }

    @Test
    fun perfectThresholdIsInclusiveAt099() {
        assertFalse(GameRules.isPerfectCharge(0.989f))
        assertTrue(GameRules.isPerfectCharge(0.99f))
        assertTrue(GameRules.isPerfectCharge(1f))
    }

    @Test
    fun milestoneBonusesMatchSpecTable() {
        assertEquals(0, GameRules.milestoneBonus(1))
        assertEquals(0, GameRules.milestoneBonus(4))
        assertEquals(100, GameRules.milestoneBonus(5))
        assertEquals(250, GameRules.milestoneBonus(10))
        assertEquals(500, GameRules.milestoneBonus(15))
        assertEquals(1_000, GameRules.milestoneBonus(20))
        assertEquals(1_000, GameRules.milestoneBonus(30))
        assertTrue(GameRules.isMilestone(5))
        assertFalse(GameRules.isMilestone(6))
    }

    @Test
    fun ultimateEnergyGainBaselineAndComboScaling() {
        assertEquals(10, GameRules.ultimateEnergyGain(comboAfter = 1))
        assertEquals(12, GameRules.ultimateEnergyGain(comboAfter = 2))
        assertEquals(18, GameRules.ultimateEnergyGain(comboAfter = 5))
        // Defensive: non-positive combo never goes below the base gain.
        assertEquals(10, GameRules.ultimateEnergyGain(comboAfter = 0))
    }

    @Test
    fun chargeAdvanceFillsAndDecaysWithSpecDurations() {
        // 600 ms of filling reaches exactly 1.
        var charge = 0f
        repeat(12) { charge = GameRules.advanceCharge(charge, 50L, filling = true) }
        assertEquals(1f, charge, 1e-6f)

        // 180 ms of decay from full reaches exactly 0.
        var decaying = 1f
        repeat(4) { decaying = GameRules.advanceCharge(decaying, 50L, filling = false) }
        assertEquals(0f, decaying, 1e-6f)

        // Partial steps are linear.
        assertEquals(0.5f, GameRules.advanceCharge(0f, 300L, filling = true), 1e-6f)
        assertEquals(0.5f, GameRules.advanceCharge(1f, 90L, filling = false), 1e-6f)
    }

    @Test
    fun countdownSecondMapsRemainingToThreeTwoOne() {
        assertEquals(3, GameRules.countdownSecond(3_000L))
        assertEquals(3, GameRules.countdownSecond(2_001L))
        assertEquals(2, GameRules.countdownSecond(2_000L))
        assertEquals(2, GameRules.countdownSecond(1_001L))
        assertEquals(1, GameRules.countdownSecond(1_000L))
        assertEquals(1, GameRules.countdownSecond(1L))
    }

    @Test
    fun difficultyTableMatchesSpec() {
        assertEquals(60_000L, Difficulty.EASY.durationMs)
        assertEquals(75_000L, Difficulty.NORMAL.durationMs)
        assertEquals(90_000L, Difficulty.HARD.durationMs)
        // Wave spacing is tuned together with GameRules.BASE_TRAVEL_MS so
        // adjacent waves overlap and fullScreenThreshold is reachable
        // (guarded by WaveOverlapTest).
        assertEquals(10_000L, Difficulty.EASY.waveIntervalMs)
        assertEquals(8_000L, Difficulty.NORMAL.waveIntervalMs)
        assertEquals(6_000L, Difficulty.HARD.waveIntervalMs)
        assertEquals(0.75f, Difficulty.EASY.speedFactor, 1e-6f)
        assertEquals(1.00f, Difficulty.NORMAL.speedFactor, 1e-6f)
        assertEquals(1.25f, Difficulty.HARD.speedFactor, 1e-6f)
        assertEquals(10, Difficulty.EASY.maxOnScreen)
        assertEquals(14, Difficulty.NORMAL.maxOnScreen)
        assertEquals(18, Difficulty.HARD.maxOnScreen)
        assertEquals(10, Difficulty.EASY.calmPenalty)
        assertEquals(15, Difficulty.NORMAL.calmPenalty)
        assertEquals(20, Difficulty.HARD.calmPenalty)
        assertEquals(8, Difficulty.EASY.fullScreenThreshold)
        assertEquals(10, Difficulty.NORMAL.fullScreenThreshold)
        assertEquals(12, Difficulty.HARD.fullScreenThreshold)
    }

    @Test
    fun enumIdParsingFallsBackToDefaults() {
        assertEquals(Difficulty.EASY, Difficulty.fromId("easy"))
        assertEquals(Difficulty.HARD, Difficulty.fromId("hard"))
        assertEquals(Difficulty.NORMAL, Difficulty.fromId(null))
        assertEquals(Difficulty.NORMAL, Difficulty.fromId("unknown"))
        assertEquals(LocaleTag.ZH, LocaleTag.fromId(null))
        assertEquals(LocaleTag.EN, LocaleTag.fromId("en"))
        assertEquals(FontScale.EXTRA_LARGE, FontScale.fromId("extra_large"))
        assertEquals(FontScale.STANDARD, FontScale.fromId("bogus"))
        assertEquals(EndReason.CALM_DEPLETED, EndReason.fromId("calm_depleted"))
        assertEquals(BlobType.UNREAD, BlobType.fromId("unread"))
    }

    @Test
    fun settingsRejectsOutOfRangeVolume() {
        Settings(volume = 0f)
        Settings(volume = 1f)
        try {
            Settings(volume = 1.5f)
            throw AssertionError("Expected IllegalArgumentException for volume 1.5")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }
}
