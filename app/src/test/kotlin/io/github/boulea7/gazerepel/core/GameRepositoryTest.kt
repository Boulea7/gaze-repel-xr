package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameRepositoryTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private val fixedClock: () -> Long = { 1_700_000_000_000L }

    private fun repo(dir: File = tempDir.root, clock: () -> Long = fixedClock) =
        GameRepository(filesDir = dir, clock = clock)

    private fun roundResult(
        id: String,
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
        sessionId = id,
        difficulty = difficulty,
        stats = RoundStats(
            score = score,
            repelled = repelled,
            maxCombo = maxCombo,
            perfectCount = perfect,
            ultimateCount = ultimate,
            calm = 100,
            durationMs = difficulty.durationMs,
            endedReason = reason,
        ),
        titleId = titleId,
        achievedAtEpochMs = at,
    )

    // ------------------------------------------------------------------
    // JSON round-trip
    // ------------------------------------------------------------------

    @Test
    fun missingFilesStartFromEmptyData() {
        val r = repo()
        assertTrue(r.loadLeaderboard().entries.isEmpty())
        assertEquals(Profile.empty(), r.loadProfile())
        assertTrue(r.leaderboardTop(Difficulty.NORMAL).isEmpty())
    }

    @Test
    fun recordRoundPersistsLeaderboardAndProfileAndReloads() {
        val r = repo()
        val outcome = r.recordRound(
            roundResult("s1", score = 321, repelled = 7, maxCombo = 4, titleId = TitleEvaluator.REPEL_MASTER.id),
        )

        assertTrue(File(r.dataDir, GameRepository.LEADERBOARD_FILE).exists())
        assertTrue(File(r.dataDir, GameRepository.PROFILE_FILE).exists())
        // No atomic-write temp files left behind.
        assertFalse(File(r.dataDir, GameRepository.LEADERBOARD_FILE + ".tmp").exists())
        assertFalse(File(r.dataDir, GameRepository.PROFILE_FILE + ".tmp").exists())

        // A brand-new repository instance reads the same files.
        val reloaded = repo()
        val board = reloaded.loadLeaderboard()
        assertEquals(1, board.entries.size)
        val entry = board.entries.single()
        assertEquals("s1", entry.id)
        assertEquals(Difficulty.NORMAL, entry.difficulty)
        assertEquals(321, entry.score)
        assertEquals(7, entry.repelled)
        assertEquals(4, entry.maxCombo)
        assertEquals(TitleEvaluator.REPEL_MASTER.id, entry.titleId)
        assertEquals(75, entry.durationSec)
        assertEquals(EndReason.TIME_UP.id, entry.endedReason)
        assertEquals(1_700_000_000_000L, entry.atEpochMs)

        val profile = reloaded.loadProfile()
        assertEquals(1, profile.totals.rounds)
        assertEquals(7, profile.totals.repelled)
        assertEquals(0, profile.totals.ultimates)
        assertEquals(0, profile.totals.perfects)
        assertEquals(1, profile.totals.timeUpByDifficulty["normal"])
        assertEquals(listOf(TitleEvaluator.REPEL_MASTER.id), profile.titlesSeen)
        // First repel achievement unlocked and stamped with the injected clock.
        assertTrue(profile.achievements.containsKey(Achievements.FIRST_REPEL.id))
        assertEquals(1_700_000_000_000L, profile.achievements[Achievements.FIRST_REPEL.id])
        assertEquals(
            listOf(Achievements.FIRST_REPEL),
            outcome.newAchievements,
        )
    }

    @Test
    fun profileCodecRoundTripsAllFields() {
        val profile = Profile(
            totals = Totals(
                rounds = 42,
                repelled = 999,
                ultimates = 7,
                perfects = 33,
                shares = 2,
                timeUpByDifficulty = mapOf("easy" to 10, "normal" to 20, "hard" to 12),
            ),
            achievements = mapOf("first_repel" to 111L, "combo_20" to 222L),
            titlesSeen = listOf("zen", "combo_god", "mentally_well"),
        )
        val json = CoreJson.encodeProfile(profile)
        val decoded = CoreJson.decodeProfile(json)
        assertEquals(profile, decoded)
    }

    @Test
    fun leaderboardCodecRoundTripsEntries() {
        val board = Leaderboard(
            entries = listOf(
                ScoreEntry("a", Difficulty.EASY, 10, 1, 1, "zen", 60, "time_up", 1L),
                ScoreEntry("b", Difficulty.HARD, 999, 40, 20, "combo_god", 90, "time_up", 2L),
            ),
        )
        assertEquals(board, CoreJson.decodeLeaderboard(CoreJson.encodeLeaderboard(board)))
    }

    // ------------------------------------------------------------------
    // Ranking / trimming
    // ------------------------------------------------------------------

    @Test
    fun leaderboardSortsScoreThenComboThenEarlierTime() {
        val entries = listOf(
            ScoreEntry("late-high", Difficulty.NORMAL, 500, 10, 5, "zen", 75, "time_up", 2_000L),
            ScoreEntry("same-score-low-combo", Difficulty.NORMAL, 500, 10, 3, "zen", 75, "time_up", 1_000L),
            ScoreEntry("same-score-combo-early", Difficulty.NORMAL, 500, 10, 5, "zen", 75, "time_up", 1_000L),
            ScoreEntry("top", Difficulty.NORMAL, 900, 20, 12, "combo_god", 75, "time_up", 3_000L),
        )
        val top = LeaderboardRules.top(entries, Difficulty.NORMAL)
        assertEquals(listOf("top", "same-score-combo-early", "late-high", "same-score-low-combo"), top.map { it.id })
    }

    @Test
    fun keepsTopTenPerDifficultyAndDropsLowerScores() {
        val r = repo()
        // 12 Easy rounds with increasing scores; ids encode rank.
        for (i in 1..12) {
            r.recordRound(
                roundResult(
                    id = "easy-$i",
                    difficulty = Difficulty.EASY,
                    score = i * 10,
                    repelled = i,
                    maxCombo = i,
                    at = 1_700_000_000_000L + i,
                ),
            )
        }
        val easyTop = r.leaderboardTop(Difficulty.EASY)
        assertEquals(10, easyTop.size)
        // Highest scores survive (i=12..3).
        assertEquals((12 downTo 3).map { "easy-$it" }, easyTop.map { it.id })
        // Other difficulties stay empty.
        assertTrue(r.leaderboardTop(Difficulty.HARD).isEmpty())

        val board = r.loadLeaderboard()
        assertEquals(10, board.entries.size)
    }

    @Test
    fun difficultiesAreRankedIndependently() {
        val r = repo()
        repeat(3) { i ->
            r.recordRound(roundResult("e$i", Difficulty.EASY, score = 100 + i, at = i.toLong()))
            r.recordRound(roundResult("n$i", Difficulty.NORMAL, score = 200 + i, at = i.toLong()))
            r.recordRound(roundResult("h$i", Difficulty.HARD, score = 300 + i, at = i.toLong()))
        }
        assertEquals(listOf("e2", "e1", "e0"), r.leaderboardTop(Difficulty.EASY).map { it.id })
        assertEquals(listOf("n2", "n1", "n0"), r.leaderboardTop(Difficulty.NORMAL).map { it.id })
        assertEquals(listOf("h2", "h1", "h0"), r.leaderboardTop(Difficulty.HARD).map { it.id })
    }

    // ------------------------------------------------------------------
    // Achievements across events
    // ------------------------------------------------------------------

    @Test
    fun shareSavedIncrementsSharesAndUnlocksFirstShare() {
        val r = repo()
        val first = r.recordShareSaved()
        assertEquals(1, first.profile.totals.shares)
        assertEquals(listOf(Achievements.FIRST_SHARE), first.newAchievements)

        val reloaded = repo().loadProfile()
        assertEquals(1, reloaded.totals.shares)
        assertTrue(reloaded.achievements.containsKey(Achievements.FIRST_SHARE.id))

        // Second share grants no new achievement.
        val second = r.recordShareSaved()
        assertEquals(2, second.profile.totals.shares)
        assertTrue(second.newAchievements.isEmpty())
    }

    @Test
    fun multipleRoundsAccumulateTowardCumulativeAchievements() {
        val r = repo()
        // 100 repels in one round unlocks first_repel + repel_100 + combo? no combo.
        val big = r.recordRound(
            roundResult("big", repelled = 100, maxCombo = 1, perfect = 0, ultimate = 0),
        )
        val ids = big.newAchievements.map { it.id }
        assertTrue(ids.contains(Achievements.FIRST_REPEL.id))
        assertTrue(ids.contains(Achievements.REPEL_100.id))

        // Three ultimates across rounds unlock first_ultimate then ultimate_3.
        r.recordRound(roundResult("u1", ultimate = 1, repelled = 1))
        val u2 = r.recordRound(roundResult("u2", ultimate = 1, repelled = 1))
        val u3 = r.recordRound(roundResult("u3", ultimate = 1, repelled = 1))
        // u1 already had totals.ultimates=1 -> first_ultimate unlocked at u1 record.
        assertTrue(u2.newAchievements.none { it.id == Achievements.ULTIMATE_3.id })
        assertTrue(u3.newAchievements.any { it.id == Achievements.ULTIMATE_3.id })

        val profile = r.loadProfile()
        assertEquals(3, profile.totals.ultimates)
        assertTrue(profile.achievements.containsKey(Achievements.FIRST_ULTIMATE.id))
        assertTrue(profile.achievements.containsKey(Achievements.ULTIMATE_3.id))
    }

    @Test
    fun allDifficultiesAchievementOnlyAfterTimeUpOnAllThree() {
        val r = repo()
        r.recordRound(roundResult("e", Difficulty.EASY, reason = EndReason.TIME_UP))
        r.recordRound(roundResult("n", Difficulty.NORMAL, reason = EndReason.CALM_DEPLETED))
        // Normal calm-depleted does not count; Hard time-up still leaves Normal missing.
        val hard = r.recordRound(roundResult("h", Difficulty.HARD, reason = EndReason.TIME_UP))
        assertFalse(hard.newAchievements.any { it.id == Achievements.ALL_DIFFICULTIES.id })

        val normalTimeUp = r.recordRound(roundResult("n2", Difficulty.NORMAL, reason = EndReason.TIME_UP))
        assertTrue(
            normalTimeUp.newAchievements.any { it.id == Achievements.ALL_DIFFICULTIES.id },
        )
        val profile = r.loadProfile()
        assertEquals(1, profile.totals.timeUpByDifficulty["easy"])
        assertEquals(1, profile.totals.timeUpByDifficulty["normal"])
        assertEquals(1, profile.totals.timeUpByDifficulty["hard"])
    }

    // ------------------------------------------------------------------
    // Corrupt data recovery
    // ------------------------------------------------------------------

    @Test
    fun corruptLeaderboardIsQuarantinedAndAppStartsEmpty() {
        val dir = tempDir.root
        val gazerepel = File(dir, GameRepository.DATA_DIR_NAME).apply { mkdirs() }
        val boardFile = File(gazerepel, GameRepository.LEADERBOARD_FILE)
        boardFile.writeText("{ this is not valid json !!!", Charsets.UTF_8)

        val r = repo(dir = dir, clock = { 4242L })
        val board = r.loadLeaderboard()
        assertTrue(board.entries.isEmpty())

        val quarantine = gazerepel.listFiles { f -> f.name.startsWith("leaderboard.json.corrupt-") }
        assertNotNull(quarantine)
        assertEquals(1, quarantine!!.size)
        assertTrue(quarantine.first().name.endsWith(".corrupt-4242"))
        // The corrupt original path is gone (renamed).
        assertFalse(boardFile.exists())

        // A subsequent record works and writes a fresh valid file.
        r.recordRound(roundResult("after-corrupt"))
        assertEquals(1, repo(dir).loadLeaderboard().entries.size)
    }

    @Test
    fun corruptProfileIsQuarantinedAndDefaultsAreUsed() {
        val dir = tempDir.root
        val gazerepel = File(dir, GameRepository.DATA_DIR_NAME).apply { mkdirs() }
        File(gazerepel, GameRepository.PROFILE_FILE).writeText("not json at all", Charsets.UTF_8)

        val r = repo(dir = dir, clock = { 777L })
        val profile = r.loadProfile()
        assertEquals(Profile.empty(), profile)

        val quarantined = gazerepel.listFiles { f -> f.name.startsWith("profile.json.corrupt-") }
        assertEquals(1, quarantined?.size)
        assertEquals("profile.json.corrupt-777", quarantined!!.first().name)

        // Recording a share against the default profile still unlocks first_share.
        val share = r.recordShareSaved()
        assertTrue(share.newAchievements.any { it.id == Achievements.FIRST_SHARE.id })
    }

    @Test
    fun truncatedJsonArrayDoesNotCrashAndQuarantines() {
        val dir = tempDir.root
        val gazerepel = File(dir, GameRepository.DATA_DIR_NAME).apply { mkdirs() }
        File(gazerepel, GameRepository.LEADERBOARD_FILE).writeText(
            """{"version":1,"entries":[{"id":"x","score":""",
            Charsets.UTF_8,
        )
        val r = repo(dir = dir)
        assertTrue(r.loadLeaderboard().entries.isEmpty())
        val quarantined = gazerepel.listFiles { f -> f.name.contains(".corrupt-") }
        assertEquals(1, quarantined?.size)
    }
}
