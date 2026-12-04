package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {

    private fun result(
        difficulty: Difficulty = Difficulty.NORMAL,
        score: Int = 100,
        repelled: Int = 1,
        maxCombo: Int = 1,
        perfect: Int = 0,
        ultimate: Int = 0,
        reason: EndReason = EndReason.TIME_UP,
        titleId: String = TitleEvaluator.ZEN.id,
        at: Long = 1_700_000_000_000L,
    ) = RoundResult(
        sessionId = "s-$at-$difficulty",
        difficulty = difficulty,
        stats = RoundStats(
            score = score,
            repelled = repelled,
            maxCombo = maxCombo,
            perfectCount = perfect,
            ultimateCount = ultimate,
            endedReason = reason,
            durationMs = 75_000L,
            calm = 100,
        ),
        titleId = titleId,
        achievedAtEpochMs = at,
    )

    private fun profile(
        totals: Totals = Totals(),
        achievements: Map<String, Long> = emptyMap(),
        titlesSeen: List<String> = emptyList(),
    ) = Profile(totals = totals, achievements = achievements, titlesSeen = titlesSeen)

    @Test
    fun exactlyTwelveDefinitionsWithUniqueIdsAndBilingualText() {
        assertEquals(12, Achievements.ALL.size)
        assertEquals(Achievements.ALL.size, Achievements.ALL.map { it.id }.distinct().size)
        for (def in Achievements.ALL) {
            assertTrue(def.id.isNotBlank())
            assertTrue("zh blank for ${def.id}", def.zh.isNotBlank())
            assertTrue("en blank for ${def.id}", def.en.isNotBlank())
            assertTrue(def.zhDesc.isNotBlank())
            assertTrue(def.enDesc.isNotBlank())
            assertEquals(def, Achievements.BY_ID[def.id])
        }
    }

    @Test
    fun wallChineseDescriptionsAreShortAndAvoidOrphanPunctuation() {
        // glass P09: the Hall card text column (~207dp at 15sp in the 960dp
        // window) must fit these descriptions on one line so the wall never
        // shows an orphan character or a lone closing bracket on a second line
        // (visible in store/detail-5). The shortened copy drops the embedded
        // quotes/parentheses entirely.
        val firstUltimate = Achievements.FIRST_ULTIMATE.zhDesc
        assertTrue("FIRST_ULTIMATE zhDesc too long: ${firstUltimate.length}", firstUltimate.length <= 14)
        assertFalse("FIRST_ULTIMATE zhDesc must not contain book-title marks: $firstUltimate", firstUltimate.contains("《") || firstUltimate.contains("》"))
        assertFalse("FIRST_ULTIMATE zhDesc must not contain corner quotes: $firstUltimate", firstUltimate.contains("「") || firstUltimate.contains("」"))
        assertFalse("FIRST_ULTIMATE zhDesc must not contain parentheses: $firstUltimate", firstUltimate.contains("（") || firstUltimate.contains("）"))

        val allDifficulties = Achievements.ALL_DIFFICULTIES.zhDesc
        assertTrue("ALL_DIFFICULTIES zhDesc too long: ${allDifficulties.length}", allDifficulties.length <= 12)
        assertFalse("ALL_DIFFICULTIES zhDesc must not contain a full-width opening parenthesis: $allDifficulties", allDifficulties.contains("（"))
        assertFalse("ALL_DIFFICULTIES zhDesc must not contain a full-width closing parenthesis: $allDifficulties", allDifficulties.contains("）"))
        // The tier wording stays aligned with the renamed HARD difficulty「硬核」.
        assertTrue(allDifficulties, allDifficulties.contains("三档难度"))
    }

    @Test
    fun firstRepelUnlocksFromOneCumulativeRepel() {
        val p = profile(totals = Totals(rounds = 1, repelled = 1))
        val satisfied = Achievements.satisfied(p, Achievements.Event.RoundFinished(result(repelled = 1)))
        assertTrue(satisfied.contains(Achievements.FIRST_REPEL.id))
    }

    @Test
    fun cumulativeRepelThresholds() {
        val at100 = profile(totals = Totals(repelled = 100))
        val s100 = Achievements.satisfied(at100, Achievements.Event.RoundFinished(result(repelled = 100)))
        assertTrue(s100.contains(Achievements.REPEL_100.id))
        assertFalse(s100.contains(Achievements.REPEL_500.id))

        val at500 = profile(totals = Totals(repelled = 500))
        val s500 = Achievements.satisfied(at500, Achievements.Event.RoundFinished(result(repelled = 500)))
        assertTrue(s500.contains(Achievements.REPEL_100.id))
        assertTrue(s500.contains(Achievements.REPEL_500.id))
    }

    @Test
    fun comboAchievementsComeFromTheFinishedRound() {
        val p = profile()
        val s5 = Achievements.satisfied(p, Achievements.Event.RoundFinished(result(maxCombo = 5)))
        assertTrue(s5.contains(Achievements.COMBO_5.id))
        assertFalse(s5.contains(Achievements.COMBO_10.id))

        val s20 = Achievements.satisfied(p, Achievements.Event.RoundFinished(result(maxCombo = 20)))
        assertTrue(s20.contains(Achievements.COMBO_5.id))
        assertTrue(s20.contains(Achievements.COMBO_10.id))
        assertTrue(s20.contains(Achievements.COMBO_20.id))
    }

    @Test
    fun perfectTenAchievement() {
        val s = Achievements.satisfied(profile(), Achievements.Event.RoundFinished(result(perfect = 10)))
        assertTrue(s.contains(Achievements.PERFECT_10.id))
        val below = Achievements.satisfied(profile(), Achievements.Event.RoundFinished(result(perfect = 9)))
        assertFalse(below.contains(Achievements.PERFECT_10.id))
    }

    @Test
    fun ultimateAchievementsUseCumulativeTotals() {
        val first = profile(totals = Totals(ultimates = 1))
        val sFirst = Achievements.satisfied(first, Achievements.Event.RoundFinished(result(ultimate = 1)))
        assertTrue(sFirst.contains(Achievements.FIRST_ULTIMATE.id))
        assertFalse(sFirst.contains(Achievements.ULTIMATE_3.id))

        val three = profile(totals = Totals(ultimates = 3))
        val sThree = Achievements.satisfied(three, Achievements.Event.RoundFinished(result(ultimate = 1)))
        assertTrue(sThree.contains(Achievements.FIRST_ULTIMATE.id))
        assertTrue(sThree.contains(Achievements.ULTIMATE_3.id))
    }

    @Test
    fun allDifficultiesRequiresTimeUpOnEveryTier() {
        val missingHard = profile(
            totals = Totals(timeUpByDifficulty = mapOf("easy" to 1, "normal" to 2)),
        )
        assertFalse(
            Achievements.satisfied(missingHard, Achievements.Event.RoundFinished(result()))
                .contains(Achievements.ALL_DIFFICULTIES.id),
        )

        // A CALM_DEPLETED round on Hard must not count as a completion.
        val calmHard = profile(
            totals = Totals(timeUpByDifficulty = mapOf("easy" to 1, "normal" to 1)),
        )
        val event = Achievements.Event.RoundFinished(
            result(difficulty = Difficulty.HARD, reason = EndReason.CALM_DEPLETED),
        )
        assertFalse(
            Achievements.satisfied(calmHard, event).contains(Achievements.ALL_DIFFICULTIES.id),
        )

        val all = profile(
            totals = Totals(timeUpByDifficulty = mapOf("easy" to 1, "normal" to 1, "hard" to 1)),
        )
        assertTrue(
            Achievements.satisfied(all, Achievements.Event.RoundFinished(result(difficulty = Difficulty.HARD)))
                .contains(Achievements.ALL_DIFFICULTIES.id),
        )
    }

    @Test
    fun shareAchievementUnlocksOnShareEvent() {
        val before = profile(totals = Totals(shares = 0))
        assertFalse(
            Achievements.satisfied(before, Achievements.Event.ShareSaved)
                .contains(Achievements.FIRST_SHARE.id),
        )
        val after = profile(totals = Totals(shares = 1))
        assertTrue(
            Achievements.satisfied(after, Achievements.Event.ShareSaved)
                .contains(Achievements.FIRST_SHARE.id),
        )
    }

    @Test
    fun mentallyWellAchievementFollowsTitleSeen() {
        val withoutTitle = profile(titlesSeen = listOf(TitleEvaluator.ZEN.id))
        assertFalse(
            Achievements.satisfied(withoutTitle, Achievements.Event.RoundFinished(result()))
                .contains(Achievements.MENTALLY_WELL.id),
        )
        val withTitle = profile(titlesSeen = listOf(TitleEvaluator.MENTALLY_WELL.id))
        assertTrue(
            Achievements.satisfied(withTitle, Achievements.Event.RoundFinished(result()))
                .contains(Achievements.MENTALLY_WELL.id),
        )
    }
}
