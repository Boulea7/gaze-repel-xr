package io.github.boulea7.gazerepel.core

/**
 * Pure Kotlin domain core for Gaze Repel (眼神退退退).
 *
 * This package must stay free of Android / Compose dependencies so that the whole
 * game rules engine, persistence models and serialization can run in plain JVM
 * unit tests. Android-facing layers (Compose UI, SharedPreferences settings,
 * MediaStore) live in sibling packages and drive [GameEngine] through its public
 * methods and [GameEvent] stream.
 */

/** Difficulty tiers and their tuned parameters (SPEC §4.1). */
enum class Difficulty(
    val id: String,
    /** Total round length in milliseconds (60 / 75 / 90 s). */
    val durationMs: Long,
    /** Interval between wave starts in milliseconds. */
    val waveIntervalMs: Long,
    /** Inclusive number of blobs per wave. */
    val blobCountMin: Int,
    val blobCountMax: Int,
    /** Multiplier applied to the base travel speed. */
    val speedFactor: Float,
    /** Hard cap of simultaneously alive blobs. */
    val maxOnScreen: Int,
    /** Calm (精神值) lost when one blob reaches the near line. */
    val calmPenalty: Int,
    /** Alive count at which the ultimate button gets the strong full-screen hint. */
    val fullScreenThreshold: Int,
) {
    // Intervals are tuned together with GameRules.BASE_TRAVEL_MS so adjacent
    // waves overlap and the fullScreenThreshold hint is reachable on every
    // difficulty (guarded by WaveOverlapTest).
    EASY("easy", 60_000L, 10_000L, 3, 4, 0.75f, 10, 10, 8),
    NORMAL("normal", 75_000L, 8_000L, 4, 5, 1.00f, 14, 15, 10),
    HARD("hard", 90_000L, 6_000L, 5, 7, 1.25f, 18, 20, 12);

    companion object {
        /** Parses a persisted id; unknown / null values fall back to [NORMAL]. */
        fun fromId(id: String?): Difficulty =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

/** Original macaron-colored worry blob archetypes (SPEC §9). */
enum class BlobType(val id: String) {
    OVERTIME("overtime"),   // 加班团子 · lavender
    UNREAD("unread"),       // 未读消息团子 · mint
    DEADLINE("deadline"),   // 催更团子 · peach
    ALARM("alarm"),         // 闹钟团子 · cream
    MONDAY("monday");       // 周一例会团子 · sky blue

    companion object {
        fun fromId(id: String?): BlobType =
            entries.firstOrNull { it.id == id } ?: OVERTIME
    }
}

/** Runtime blob lifecycle state (SPEC §7). */
enum class BlobState {
    /** Drifting toward the near line, not currently locked. */
    DRIFTING,

    /** The current gaze/ray target that passed the lock debounce. */
    TARGETED,

    /** Repelled by a pinch / trigger / keyboard submit; plays the fly-away animation. */
    REPELLED,

    /** Reached the near line and drained calm; plays the cute "too close" beat. */
    ESCAPED,
}

/** How a round ended (SPEC §4.4). */
enum class EndReason(val id: String) {
    TIME_UP("time_up"),
    CALM_DEPLETED("calm_depleted");

    companion object {
        fun fromId(id: String?): EndReason =
            entries.firstOrNull { it.id == id } ?: TIME_UP
    }
}

/**
 * Outer UI / round phase machine (SPEC §4.2).
 *
 * The core engine owns the COUNTDOWN → PLAYING ⇄ PAUSED → SETTLED sub-machine.
 * HOME is the menu phase owned by the application controller; it is included here
 * so callers can express the full hierarchy and tests can assert engine rejection
 * of ticks/actions outside a live round.
 */
enum class GamePhase { HOME, COUNTDOWN, PLAYING, PAUSED, SETTLED }

/** UI language tag; default is Simplified Chinese (SPEC §10). */
enum class LocaleTag(val id: String) {
    ZH("zh"),
    EN("en");

    companion object {
        fun fromId(id: String?): LocaleTag =
            entries.firstOrNull { it.id == id } ?: ZH
    }
}

/** Font scale tiers (SPEC §11): standard / large / extra large. */
enum class FontScale(val id: String, val multiplier: Float) {
    STANDARD("standard", 1.00f),
    LARGE("large", 1.16f),
    EXTRA_LARGE("extra_large", 1.32f);

    companion object {
        fun fromId(id: String?): FontScale =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

/**
 * A single worry blob in the runtime simulation.
 *
 * `depth` runs 0 (far vanishing point) → 1 (near line) and drives the UI scale
 * 0.35 → 1.0 and opacity. `laneX` is the deterministic normalized horizontal
 * lane (0..1) used by the Canvas renderer and hit boxes.
 */
data class Blob(
    val id: Long,
    val type: BlobType,
    val wave: Int,
    val laneX: Float,
    val depth: Float,
    /** Effective speed multiplier (difficulty × fast variant). */
    val speed: Float,
    val wobblePhase: Float,
    /** Milliseconds from spawn until the near line at depth 1. */
    val travelMs: Long,
    /** Engine play-clock timestamp of spawn. */
    val bornAtMs: Long,
    val state: BlobState = BlobState.DRIFTING,
    /** Charge ring 0..1; fills in 600 ms after the 120 ms lock debounce. */
    val charge: Float = 0f,
    val fastVariant: Boolean = false,
    /** Play-clock timestamp when the terminal state (REPELLED/ESCAPED) began. */
    val terminalAtMs: Long = -1L,
    /** Whether the ChargeFull event for this blob has already been emitted. */
    val fullChargeAnnounced: Boolean = false,
) {
    /** True while the blob can be targeted / hit. */
    fun isActive(): Boolean = state == BlobState.DRIFTING || state == BlobState.TARGETED
}

/** Aggregated numbers of one finished round (SPEC §7). */
data class RoundStats(
    val score: Int = 0,
    val repelled: Int = 0,
    val maxCombo: Int = 0,
    val perfectCount: Int = 0,
    val escaped: Int = 0,
    val ultimateCount: Int = 0,
    /** Remaining calm (精神值) at settlement, 0..100. */
    val calm: Int = GameRules.CALM_MAX,
    val durationMs: Long = 0L,
    val endedReason: EndReason = EndReason.TIME_UP,
)

/** Immutable record of a finished round, written to the leaderboard / profile. */
data class RoundResult(
    val sessionId: String,
    val difficulty: Difficulty,
    val stats: RoundStats,
    /** Title id from [TitleEvaluator]; always non-blank. */
    val titleId: String,
    val achievedAtEpochMs: Long,
    /**
     * Deterministic wave seed of the round (see [WaveDirector] and
     * [ChallengeCode]); defaults to 0 for hand-built test fixtures. The share
     * card / settlement challenge code encodes this so a friend can replay the
     * exact same waves.
     */
    val seed: Long = 0L,
)

/** One leaderboard row (SPEC §7). */
data class ScoreEntry(
    val id: String,
    val difficulty: Difficulty,
    val score: Int,
    val repelled: Int,
    val maxCombo: Int,
    val titleId: String,
    val durationSec: Int,
    val endedReason: String,
    val atEpochMs: Long,
)

/** Bilingual achievement definition (SPEC §7 / §4.4). */
data class AchievementDef(
    val id: String,
    val zh: String,
    val en: String,
    val zhDesc: String,
    val enDesc: String,
)

/** Lifetime counters shown in the Hall footer and used by achievement rules. */
data class Totals(
    val rounds: Int = 0,
    val repelled: Int = 0,
    val ultimates: Int = 0,
    val perfects: Int = 0,
    val shares: Int = 0,
    /** TIME_UP completions per difficulty id — drives the all-difficulties achievement. */
    val timeUpByDifficulty: Map<String, Int> = emptyMap(),
)

/** Persistent player profile (SPEC §7). */
data class Profile(
    val totals: Totals = Totals(),
    /** achievement id → unlock epoch millis. */
    val achievements: Map<String, Long> = emptyMap(),
    /** Title ids ever earned, in first-seen order. */
    val titlesSeen: List<String> = emptyList(),
    /**
     * Whether the first-round gaze coach (CoachGuide) has been completed or
     * dismissed; old profile.json files without the field decode as false so
     * existing players see the coach once.
     */
    val coachCompleted: Boolean = false,
    /**
     * Daily-challenge best score per local calendar date, keyed by the ISO
     * `yyyy-MM-dd` key from [DailyChallenge.dateKey]. Only the max score of
     * each date is kept; old profile.json files without the field decode as
     * an empty map.
     */
    val dailyBest: Map<String, Int> = emptyMap(),
) {
    companion object {
        fun empty(): Profile = Profile()
    }
}

/** User settings model; Android persistence is SharedPreferences in the data layer. */
data class Settings(
    val locale: LocaleTag = LocaleTag.ZH,
    val reduceTransparency: Boolean = false,
    val fontScale: FontScale = FontScale.STANDARD,
    val reducedMotion: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val volume: Float = 0.8f,
    val defaultDifficulty: Difficulty = Difficulty.NORMAL,
) {
    init {
        require(volume in 0f..1f) { "volume must be within 0..1, was $volume" }
    }
}

/** Leaderboard file payload: up to Top10 per difficulty, hard global cap 100. */
data class Leaderboard(
    val version: Int = LEADERBOARD_VERSION,
    val entries: List<ScoreEntry> = emptyList(),
) {
    companion object {
        const val LEADERBOARD_VERSION = 1
        const val TOP_PER_DIFFICULTY = 10
        const val GLOBAL_CAP = 100
    }
}
