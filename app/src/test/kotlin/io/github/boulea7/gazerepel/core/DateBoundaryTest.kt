package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime
import java.time.ZoneOffset

class DateBoundaryTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    // China Standard Time is UTC+8; the product defaults to Chinese users.
    private val cst: ZoneOffset = ZoneOffset.ofHours(8)
    private val utc: ZoneOffset = ZoneOffset.UTC

    private fun epochAt(local: LocalDateTime, zone: ZoneOffset): Long =
        local.toEpochSecond(zone) * 1_000L

    @Test
    fun dateKeyChangesAtLocalMidnightAcrossDays() {
        // 2026-12-04 23:59:00 CST == 2026-12-04 15:59:00 UTC.
        val beforeMidnight = epochAt(LocalDateTime.of(2026, 12, 4, 23, 59, 0), cst)
        // Two minutes later: 2026-12-05 00:01:00 CST.
        val afterMidnight = beforeMidnight + 2 * 60_000L

        assertEquals("2026-12-04", GameDates.dateKey(beforeMidnight, cst))
        assertEquals("2026-12-05", GameDates.dateKey(afterMidnight, cst))
        assertFalse(GameDates.isSameLocalDay(beforeMidnight, afterMidnight, cst))
        assertTrue(GameDates.isSameLocalDay(beforeMidnight, beforeMidnight + 30_000L, cst))
    }

    @Test
    fun sameInstantMapsToDifferentDatesInDifferentZones() {
        // 2026-12-04 16:30 UTC is 2026-12-05 00:30 CST — a cross-day boundary.
        val instant = epochAt(LocalDateTime.of(2026, 12, 4, 16, 30, 0), utc)
        assertEquals("2026-12-04", GameDates.dateKey(instant, utc))
        assertEquals("2026-12-05", GameDates.dateKey(instant, cst))
    }

    @Test
    fun leaderboardRowsAroundMidnightKeepChronologicalTieBreak() {
        val repo = GameRepository(tempDir.root)
        val lateNight = epochAt(LocalDateTime.of(2026, 12, 4, 23, 59, 0), cst)
        val nextMorning = epochAt(LocalDateTime.of(2026, 12, 5, 0, 1, 0), cst)

        repo.recordRound(
            RoundResult(
                sessionId = "midnight-a",
                difficulty = Difficulty.NORMAL,
                stats = RoundStats(
                    score = 100,
                    repelled = 1,
                    maxCombo = 1,
                    endedReason = EndReason.TIME_UP,
                ),
                titleId = TitleEvaluator.ZEN.id,
                achievedAtEpochMs = lateNight,
            ),
        )
        repo.recordRound(
            RoundResult(
                sessionId = "midnight-b",
                difficulty = Difficulty.NORMAL,
                stats = RoundStats(
                    score = 100,
                    repelled = 1,
                    maxCombo = 1,
                    endedReason = EndReason.TIME_UP,
                ),
                titleId = TitleEvaluator.ZEN.id,
                achievedAtEpochMs = nextMorning,
            ),
        )

        // Equal score + combo -> earlier achieved time ranks first (pre-midnight row).
        val top = repo.leaderboardTop(Difficulty.NORMAL)
        assertEquals(listOf("midnight-a", "midnight-b"), top.map { it.id })
        assertEquals("2026-12-04", GameDates.formatDate(top[0].atEpochMs, cst))
        assertEquals("2026-12-05", GameDates.formatDate(top[1].atEpochMs, cst))
    }

    @Test
    fun aggregateTotalsCountsOnlyTimeUpByDifficulty() {
        val results = listOf(
            RoundResult(
                "a", Difficulty.EASY,
                RoundStats(repelled = 3, ultimateCount = 1, perfectCount = 2, endedReason = EndReason.TIME_UP),
                "zen", 1L,
            ),
            RoundResult(
                "b", Difficulty.EASY,
                RoundStats(repelled = 5, ultimateCount = 0, perfectCount = 0, endedReason = EndReason.CALM_DEPLETED),
                "worries_close", 2L,
            ),
            RoundResult(
                "c", Difficulty.HARD,
                RoundStats(repelled = 20, ultimateCount = 2, perfectCount = 8, endedReason = EndReason.TIME_UP),
                "combo_god", 3L,
            ),
        )
        val totals = Statistics.aggregateTotals(results)
        assertEquals(3, totals.rounds)
        assertEquals(28, totals.repelled)
        assertEquals(3, totals.ultimates)
        assertEquals(10, totals.perfects)
        assertEquals(1, totals.timeUpByDifficulty["easy"])
        assertEquals(1, totals.timeUpByDifficulty["hard"])
        assertNull(totals.timeUpByDifficulty["normal"])
    }
}
