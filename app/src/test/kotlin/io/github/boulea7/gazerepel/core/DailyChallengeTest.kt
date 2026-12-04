package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Tests for the local-date daily challenge seed (ITEM 2): the date→seed
 * function must be pure and stable, map into the ChallengeCode seed range,
 * differ across dates, and drive the exact same [WaveDirector] plan for the
 * same date on every device.
 */
class DailyChallengeTest {

    @Test
    fun dateKeyIsIsoYyyyMmDd() {
        assertEquals("2026-12-04", DailyChallenge.dateKey(LocalDate.of(2026, 12, 4)))
        assertEquals("2025-01-02", DailyChallenge.dateKey(LocalDate.of(2025, 1, 2)))
    }

    @Test
    fun seedForDateIsDeterministicAndPinned() {
        // Pinned known-answer vectors for the stable FNV-1a + SplitMix mix.
        assertEquals(649_681_469L, DailyChallenge.seedForDate(LocalDate.of(2026, 12, 3)))
        assertEquals(896_346_730L, DailyChallenge.seedForDate(LocalDate.of(2026, 12, 4)))
        assertEquals(1_684_214_405L, DailyChallenge.seedForDate(LocalDate.of(2026, 12, 5)))

        val date = LocalDate.of(2026, 12, 4)
        assertEquals(DailyChallenge.seedForDate(date), DailyChallenge.seedForDate(date))
        assertEquals(
            DailyChallenge.seedForDate(date),
            DailyChallenge.seedForKey("2026-12-04"),
        )
    }

    @Test
    fun seedsStayInChallengeCodePositiveRange() {
        var date = LocalDate.of(2020, 1, 1)
        repeat(365 * 8) {
            val seed = DailyChallenge.seedForDate(date)
            assertTrue("seed out of range for $date: $seed", seed in 1L until Int.MAX_VALUE.toLong())
            date = date.plusDays(1)
        }
    }

    @Test
    fun consecutiveDatesGetDifferentSeeds() {
        val day = LocalDate.of(2026, 12, 4)
        val seeds = (0..30).map { DailyChallenge.seedForDate(day.plusDays(it.toLong())) }
        assertEquals(seeds.size, seeds.distinct().size)
        // The domain salt means the seed is not the raw day ordinal.
        assertNotEquals(day.toEpochDay(), DailyChallenge.seedForDate(day))
    }

    @Test
    fun sameDateProducesIdenticalWavePlanOnEveryDevice() {
        val date = LocalDate.of(2026, 12, 4)
        val seed = DailyChallenge.seedForDate(date)
        val planA = WaveDirector(DailyChallenge.DAILY_DIFFICULTY, seed).plan()
        val planB = WaveDirector(DailyChallenge.DAILY_DIFFICULTY, seed).plan()
        assertEquals(planA, planB)
        assertTrue("daily plan should contain waves", planA.size > 10)

        // A different date must (overwhelmingly) change the schedule.
        val otherPlan = WaveDirector(
            DailyChallenge.DAILY_DIFFICULTY,
            DailyChallenge.seedForDate(date.plusDays(1)),
        ).plan()
        assertNotEquals(planA, otherPlan)
    }

    @Test
    fun dailySeedRoundTripsThroughChallengeCode() {
        val date = LocalDate.of(2026, 12, 4)
        val seed = DailyChallenge.seedForDate(date)
        val code = ChallengeCode.encode(DailyChallenge.DAILY_DIFFICULTY, seed)
        val parsed = ChallengeCode.parse(code)
        requireNotNull(parsed)
        assertEquals(DailyChallenge.DAILY_DIFFICULTY, parsed.difficulty)
        assertEquals(seed, parsed.seed)
        // The decoded challenge reconstructs the same daily wave plan.
        assertEquals(
            WaveDirector(DailyChallenge.DAILY_DIFFICULTY, seed).plan(),
            WaveDirector(parsed.difficulty, parsed.seed).plan(),
        )
    }
}
