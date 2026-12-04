package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

/**
 * Persistence for the daily challenge best score (ITEM 2): per-date max
 * merge through [GameRepository.recordDailyBest], reload from profile.json,
 * and decoding of old profile files that predate the `dailyBest` field.
 */
class DailyChallengePersistenceTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun repo(): GameRepository = GameRepository(tempDir.root)

    @Test
    fun recordsMaxScorePerDateAndReloads() {
        val r = repo()
        val key = "2026-12-04"

        var profile = r.recordDailyBest(key, 1200)
        assertEquals(1200, profile.dailyBest[key])

        // A lower score does not replace the best and does not lose other dates.
        profile = r.recordDailyBest(key, 900)
        assertEquals(1200, profile.dailyBest[key])

        // A higher score updates it; another date is tracked independently.
        profile = r.recordDailyBest(key, 2860)
        profile = r.recordDailyBest("2026-12-05", 500)
        assertEquals(2860, profile.dailyBest["2026-12-04"])
        assertEquals(500, profile.dailyBest["2026-12-05"])

        val reloaded = GameRepository(tempDir.root).loadProfile()
        assertEquals(2860, reloaded.dailyBest["2026-12-04"])
        assertEquals(500, reloaded.dailyBest["2026-12-05"])
    }

    @Test
    fun dailyBestSurvivesRoundRecordingAndAchievementFold() {
        val r = repo()
        r.recordDailyBest("2026-12-04", 2860)

        val result = RoundResult(
            sessionId = "daily-round-1",
            difficulty = Difficulty.NORMAL,
            stats = RoundStats(
                score = 1500,
                repelled = 9,
                maxCombo = 6,
                perfectCount = 3,
                durationMs = Difficulty.NORMAL.durationMs,
                endedReason = EndReason.TIME_UP,
            ),
            titleId = TitleEvaluator.ZEN.id,
            achievedAtEpochMs = 1_700_000_000_000L,
            seed = DailyChallenge.seedForDate(LocalDate.of(2026, 12, 4)),
        )
        r.recordRound(result)

        val profile = r.loadProfile()
        assertEquals(2860, profile.dailyBest["2026-12-04"])
        assertEquals(1, profile.totals.rounds)
    }

    @Test
    fun oldProfileJsonWithoutDailyBestDecodesEmptyMap() {
        val dataDir = File(tempDir.root, GameRepository.DATA_DIR_NAME).apply { mkdirs() }
        File(dataDir, GameRepository.PROFILE_FILE).writeText(
            """
            {
              "version": 1,
              "totals": { "rounds": 3, "repelled": 20, "ultimates": 1, "perfects": 4, "shares": 0,
                          "timeUpByDifficulty": { "normal": 3 } },
              "achievements": { "first_repel": 1700000000000 },
              "titlesSeen": ["zen"],
              "coachCompleted": true
            }
            """.trimIndent(),
        )

        val profile = repo().loadProfile()
        assertTrue("old profile must decode with no daily best", profile.dailyBest.isEmpty())
        assertEquals(3, profile.totals.rounds)
        assertTrue(profile.coachCompleted)
    }
}
