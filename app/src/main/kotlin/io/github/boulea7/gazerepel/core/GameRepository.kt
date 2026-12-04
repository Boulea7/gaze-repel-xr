package io.github.boulea7.gazerepel.core

import java.io.File

/**
 * Leaderboard ranking / trimming rules (SPEC §7):
 * group by difficulty, sort score desc → maxCombo desc → earlier achieved time,
 * keep Top10 per difficulty, then enforce the global 100-entry cap.
 */
object LeaderboardRules {

    private val COMPARATOR: Comparator<ScoreEntry> =
        compareByDescending<ScoreEntry> { it.score }
            .thenByDescending { it.maxCombo }
            .thenBy { it.atEpochMs }

    fun ranked(entries: List<ScoreEntry>, difficulty: Difficulty): List<ScoreEntry> =
        entries.filter { it.difficulty == difficulty }
            .sortedWith(COMPARATOR)

    fun top(
        entries: List<ScoreEntry>,
        difficulty: Difficulty,
        limit: Int = Leaderboard.TOP_PER_DIFFICULTY,
    ): List<ScoreEntry> = ranked(entries, difficulty).take(limit)

    /** Returns a new board with [entry] merged and the trim rules applied. */
    fun withEntry(board: Leaderboard, entry: ScoreEntry): Leaderboard {
        val merged = board.entries + entry
        val perDifficulty = Difficulty.entries.flatMap { d ->
            ranked(merged, d).take(Leaderboard.TOP_PER_DIFFICULTY)
        }
        val trimmed = perDifficulty
            .sortedWith(compareByDescending<ScoreEntry> { it.score })
            .take(Leaderboard.GLOBAL_CAP)
        return Leaderboard(version = Leaderboard.LEADERBOARD_VERSION, entries = trimmed)
    }

    fun toEntry(result: RoundResult): ScoreEntry = ScoreEntry(
        id = result.sessionId,
        difficulty = result.difficulty,
        score = result.stats.score,
        repelled = result.stats.repelled,
        maxCombo = result.stats.maxCombo,
        titleId = result.titleId,
        durationSec = (result.stats.durationMs / 1_000L).toInt(),
        endedReason = result.stats.endedReason.id,
        atEpochMs = result.achievedAtEpochMs,
    )
}

/** Outcome of recording a finished round. */
data class RecordedRound(
    val result: RoundResult,
    val leaderboard: Leaderboard,
    val profile: Profile,
    /** Achievement defs newly unlocked by this round (already stamped in [profile]). */
    val newAchievements: List<AchievementDef>,
)

/** Outcome of recording a saved share card. */
data class RecordedShare(
    val profile: Profile,
    val newAchievements: List<AchievementDef>,
)

/**
 * Process-level data gateway for the two local JSON files under
 * `&lt;filesDir&gt;/gazerepel/`. The Android layer constructs it with
 * `applicationContext.filesDir`; JVM tests pass a `@TempDir`.
 *
 * All mutations are atomic file replacements; corrupt files are quarantined and
 * the app continues with empty data. No Android types are referenced here.
 */
class GameRepository(
    filesDir: File,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    /** Directory containing `leaderboard.json` and `profile.json`. */
    val dataDir: File = File(filesDir, DATA_DIR_NAME)

    private val leaderboardStore = JsonFileStore(
        file = File(dataDir, LEADERBOARD_FILE),
        encode = CoreJson::encodeLeaderboard,
        decode = CoreJson::decodeLeaderboard,
        clock = clock,
    )
    private val profileStore = JsonFileStore(
        file = File(dataDir, PROFILE_FILE),
        encode = CoreJson::encodeProfile,
        decode = CoreJson::decodeProfile,
        clock = clock,
    )

    fun loadLeaderboard(): Leaderboard = leaderboardStore.load() ?: Leaderboard()

    fun loadProfile(): Profile = profileStore.load() ?: Profile.empty()

    fun saveProfile(profile: Profile) {
        profileStore.save(profile)
    }

    /** Top10 rows for one difficulty, ready for the Hall leaderboard tab. */
    fun leaderboardTop(difficulty: Difficulty): List<ScoreEntry> =
        LeaderboardRules.top(loadLeaderboard().entries, difficulty)

    /**
     * Records a finished round: appends the leaderboard row with trimming,
     * folds the stats into [Profile.totals], records the title, evaluates
     * achievements and persists both files atomically.
     */
    fun recordRound(result: RoundResult): RecordedRound {
        val board = LeaderboardRules.withEntry(
            loadLeaderboard(),
            LeaderboardRules.toEntry(result),
        )
        leaderboardStore.save(board)

        val previous = loadProfile()
        val totals = previous.totals
        val updatedTotals = totals.copy(
            rounds = totals.rounds + 1,
            repelled = totals.repelled + result.stats.repelled,
            ultimates = totals.ultimates + result.stats.ultimateCount,
            perfects = totals.perfects + result.stats.perfectCount,
            timeUpByDifficulty = if (result.stats.endedReason == EndReason.TIME_UP) {
                totals.timeUpByDifficulty.toMutableMap().apply {
                    merge(result.difficulty.id, 1) { a, b -> a + b }
                }
            } else {
                totals.timeUpByDifficulty
            },
        )
        val progressProfile = previous.copy(
            totals = updatedTotals,
            titlesSeen = (previous.titlesSeen + result.titleId).distinct(),
        )

        val unlock = applyAchievements(
            profile = progressProfile,
            event = Achievements.Event.RoundFinished(result),
        )
        profileStore.save(unlock.profile)

        return RecordedRound(
            result = result,
            leaderboard = board,
            profile = unlock.profile,
            newAchievements = unlock.newAchievements,
        )
    }

    /** Records a saved share image: increments the share counter and checks achievements. */
    fun recordShareSaved(): RecordedShare {
        val previous = loadProfile()
        val progressProfile = previous.copy(
            totals = previous.totals.copy(shares = previous.totals.shares + 1),
        )
        val unlock = applyAchievements(
            profile = progressProfile,
            event = Achievements.Event.ShareSaved,
        )
        profileStore.save(unlock.profile)
        return RecordedShare(profile = unlock.profile, newAchievements = unlock.newAchievements)
    }

    /**
     * Marks the first-round gaze coach as finished/dismissed and persists the
     * profile (load-copy-save, same pattern as [recordShareSaved]). The coach
     * then never shows again for this data directory.
     */
    fun markCoachCompleted(): Profile {
        val updated = loadProfile().copy(coachCompleted = true)
        profileStore.save(updated)
        return updated
    }

    /**
     * Folds a daily-challenge score into [Profile.dailyBest] for [dateKey],
     * keeping only the max score per local date. Load-copy-save like the other
     * profile mutations; returns the persisted profile (unchanged when the new
     * score does not beat the stored best, but still re-saved is unnecessary —
     * the in-memory returned profile is the current one either way).
     */
    fun recordDailyBest(dateKey: String, score: Int): Profile {
        val previous = loadProfile()
        val currentBest = previous.dailyBest[dateKey] ?: 0
        if (score <= currentBest) return previous
        val updated = previous.copy(
            dailyBest = previous.dailyBest.toMutableMap().apply { put(dateKey, score) },
        )
        profileStore.save(updated)
        return updated
    }

    /**
     * Computes newly satisfied achievements against [profile], stamps their
     * unlock time with [clock], and returns the stamped profile plus defs.
     */
    private fun applyAchievements(
        profile: Profile,
        event: Achievements.Event,
    ): UnlockResult {
        val satisfied = Achievements.satisfied(profile, event)
        val newlyUnlocked = satisfied - profile.achievements.keys
        if (newlyUnlocked.isEmpty()) return UnlockResult(profile, emptyList())

        val now = clock()
        val stamped = profile.achievements.toMutableMap()
        for (id in newlyUnlocked) {
            stamped[id] = now
        }
        return UnlockResult(
            profile = profile.copy(achievements = stamped),
            newAchievements = newlyUnlocked.mapNotNull { Achievements.BY_ID[it] },
        )
    }

    private data class UnlockResult(
        val profile: Profile,
        val newAchievements: List<AchievementDef>,
    )

    companion object {
        const val DATA_DIR_NAME = "gazerepel"
        const val LEADERBOARD_FILE = "leaderboard.json"
        const val PROFILE_FILE = "profile.json"
    }
}
