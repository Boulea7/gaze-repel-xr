package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleEvaluatorTest {

    private fun stats(
        reason: EndReason = EndReason.TIME_UP,
        score: Int = 0,
        repelled: Int = 0,
        maxCombo: Int = 0,
        perfect: Int = 0,
        escaped: Int = 0,
        ultimate: Int = 0,
        calm: Int = GameRules.CALM_MAX,
        durationMs: Long = 75_000L,
    ) = RoundStats(
        score = score,
        repelled = repelled,
        maxCombo = maxCombo,
        perfectCount = perfect,
        escaped = escaped,
        ultimateCount = ultimate,
        calm = calm,
        durationMs = durationMs,
        endedReason = reason,
    )

    @Test
    fun calmDepletedHasTopPriorityEvenWithHugeCombo() {
        val title = TitleEvaluator.evaluate(
            TitleContext(stats(reason = EndReason.CALM_DEPLETED, maxCombo = 30, repelled = 50)),
        )
        assertEquals(TitleEvaluator.WORRIES_CLOSE.id, title.id)
        assertEquals("烦恼贴脸了", title.zh)
        assertTrue(title.en.isNotBlank())
    }

    @Test
    fun comboGodAt20() {
        assertEquals(
            TitleEvaluator.COMBO_GOD.id,
            TitleEvaluator.evaluate(stats(maxCombo = 20, repelled = 10)).id,
        )
        // 19 combo does not reach combo_god; repel_master needs 15+.
        assertEquals(
            TitleEvaluator.REPEL_MASTER.id,
            TitleEvaluator.evaluate(stats(maxCombo = 19, repelled = 10)).id,
        )
    }

    @Test
    fun repelMasterByRepelCountOrCombo() {
        assertEquals(
            TitleEvaluator.REPEL_MASTER.id,
            TitleEvaluator.evaluate(stats(repelled = 40, maxCombo = 3)).id,
        )
        assertEquals(
            TitleEvaluator.REPEL_MASTER.id,
            TitleEvaluator.evaluate(stats(repelled = 10, maxCombo = 15)).id,
        )
        // Below both thresholds and no type counts -> falls through to time-up titles.
        val title = TitleEvaluator.evaluate(stats(repelled = 9, maxCombo = 4, calm = 100))
        assertEquals(TitleEvaluator.MENTALLY_WELL.id, title.id)
    }

    @Test
    fun overtimeNemesisAt12() {
        val ctx = TitleContext(
            stats = stats(repelled = 12, maxCombo = 4, calm = 100),
            overtimeRepelled = 12,
        )
        assertEquals(TitleEvaluator.OVERTIME_NEMESIS.id, TitleEvaluator.evaluate(ctx).id)
        // 11 overtime is not enough.
        val below = TitleContext(
            stats = stats(repelled = 11, maxCombo = 4, calm = 100),
            overtimeRepelled = 11,
        )
        assertEquals(TitleEvaluator.MENTALLY_WELL.id, TitleEvaluator.evaluate(below).id)
    }

    @Test
    fun dndAt12Unread() {
        val ctx = TitleContext(
            stats = stats(repelled = 12, maxCombo = 4, calm = 100),
            unreadRepelled = 12,
        )
        assertEquals(TitleEvaluator.DND.id, TitleEvaluator.evaluate(ctx).id)
    }

    @Test
    fun vacuumRequiresTwoUltimatesAnd30Repels() {
        val ctx = TitleContext(stats(repelled = 30, ultimate = 2, maxCombo = 8, calm = 100))
        assertEquals(TitleEvaluator.VACUUM.id, TitleEvaluator.evaluate(ctx).id)

        val onlyOneUlt = TitleContext(stats(repelled = 30, ultimate = 1, maxCombo = 8, calm = 100))
        // repelled 30 < 40 and combo 8 < 15 -> mentally_well (calm 100).
        assertEquals(TitleEvaluator.MENTALLY_WELL.id, TitleEvaluator.evaluate(onlyOneUlt).id)

        val notEnoughRepels = TitleContext(stats(repelled = 29, ultimate = 2, maxCombo = 8, calm = 100))
        assertEquals(TitleEvaluator.MENTALLY_WELL.id, TitleEvaluator.evaluate(notEnoughRepels).id)
    }

    @Test
    fun mentallyWellRequiresTimeUpAndCalmAtLeast70() {
        assertEquals(
            TitleEvaluator.MENTALLY_WELL.id,
            TitleEvaluator.evaluate(stats(calm = 70, repelled = 15, maxCombo = 6)).id,
        )
        assertEquals(
            TitleEvaluator.MENTALLY_WELL.id,
            TitleEvaluator.evaluate(stats(calm = 100, repelled = 5)).id,
        )
        // Calm 69 with a moderate round falls to the guaranteed zen fallback.
        val lowCalm = TitleEvaluator.evaluate(stats(calm = 69, repelled = 15, maxCombo = 6))
        assertEquals(TitleEvaluator.ZEN.id, lowCalm.id)
    }

    @Test
    fun zenForLowRepelTimeUp() {
        // Rule 7 (mentally_well, calm >= 70) outranks zen even with very few repels.
        assertEquals(
            TitleEvaluator.MENTALLY_WELL.id,
            TitleEvaluator.evaluate(stats(calm = 100, repelled = 9, maxCombo = 2)).id,
        )
        // Zen's own condition: TIME_UP, calm below 70 and fewer than 10 repels.
        assertEquals(
            TitleEvaluator.ZEN.id,
            TitleEvaluator.evaluate(stats(calm = 60, repelled = 9, maxCombo = 2)).id,
        )
        assertEquals(
            TitleEvaluator.ZEN.id,
            TitleEvaluator.evaluate(stats(calm = 50, repelled = 0, maxCombo = 0)).id,
        )
    }

    @Test
    fun everyRoundProducesAKnownTitle() {
        // Exhaustive-ish sweep over the rule dimensions to prove the guarantee.
        for (reason in EndReason.entries) {
            for (calm in listOf(0, 1, 55, 69, 70, 100)) {
                for (repelled in listOf(0, 9, 10, 15, 29, 30, 39, 40, 60)) {
                    for (combo in listOf(0, 4, 14, 15, 19, 20, 30)) {
                        val title = TitleEvaluator.evaluate(
                            stats(
                                reason = reason,
                                calm = calm,
                                repelled = repelled,
                                maxCombo = combo,
                                ultimate = if (repelled >= 30) 2 else 0,
                            ),
                        )
                        assertTrue("unknown title ${title.id}", TitleEvaluator.BY_ID.containsKey(title.id))
                        assertTrue(title.zh.isNotBlank())
                        assertTrue(title.en.isNotBlank())
                    }
                }
            }
        }
    }
}
