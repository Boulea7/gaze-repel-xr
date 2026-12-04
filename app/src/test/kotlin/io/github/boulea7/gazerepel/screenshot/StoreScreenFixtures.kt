package io.github.boulea7.gazerepel.screenshot

import io.github.boulea7.gazerepel.core.DailyChallenge
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.GameEvent
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.GameRules
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.core.RoundStats
import io.github.boulea7.gazerepel.core.Settings
import io.github.boulea7.gazerepel.core.TitleEvaluator
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.state.HallTab
import io.github.boulea7.gazerepel.state.RoundSession
import io.github.boulea7.gazerepel.ui.game.FxState
import io.github.boulea7.gazerepel.ui.game.buildGameHud
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Sample-state builders for the JVM store screenshots.
 *
 * Every render uses the app's OWN production state pipeline rather than
 * hand-built UI props:
 *  - the playing scene drives a real [RoundSession] / [io.github.boulea7.gazerepel.core.GameEngine]
 *    with the deterministic [io.github.boulea7.gazerepel.core.WaveDirector] seed plan
 *    (the repo's bundled "seed data" — there are no JSON seed assets), through
 *    countdown → wave spawn → real `repel()` combo events → hover lock and the
 *    real charge integration;
 *  - the settlement card and Hall panes read a [GameApp] whose repository is a
 *    real [GameRepository] over a temp directory: seeded rounds go through
 *    `recordRound` (CoreJson encode/decode, leaderboard trimming, profile
 *    totals and [Achievements] evaluation) exactly like a settled round in the
 *    shipped app.
 *
 * The Spatial SDK hosts (panels, Augment/Subwindow, navigator, haptics, audio)
 * are never composed; action callbacks are empty lambdas. Settings are pushed
 * through the public [GameApp.updateSettings] API (the SharedPreferences store
 * is only touched after `bootstrap`, which never runs under the plain
 * `Application` used by the Robolectric tests).
 */
object StoreScreenFixtures {

    /** Main Planar window size from AndroidManifest meta `1120x680` dp. */
    const val MAIN_QUALIFIERS = "w1120dp-h680dp-xhdpi"

    /** Independent Hall window size from `Main.kt` `WindowContainerSize(960x720)`. */
    const val HALL_QUALIFIERS = "w960dp-h720dp-xhdpi"

    /** Fixed round seed so the wave layout in the store PNG is reproducible. */
    private const val GAME_SEED: Long = 20261204L

    // Virtual play-clock timeline for the playing shot.
    private const val PLAY_SCENE_MS = 11_500L   // first wave large, second wave far
    private const val CHARGE_SETTLE_MS = 560L    // 120 ms debounce + ~410 ms charge -> ~68% ring
    private const val COMBO_VICTIM_COUNT = 5

    private val zone: ZoneId = ZoneId.systemDefault()

    /** Pushes the deterministic screenshot settings (glass on, reduced motion). */
    fun configureSharedSettings(
        locale: LocaleTag,
        fontScale: io.github.boulea7.gazerepel.core.FontScale = io.github.boulea7.gazerepel.core.FontScale.STANDARD,
    ) {
        GameApp.shared.updateSettings {
            Settings(
                locale = locale,
                reduceTransparency = false,
                fontScale = fontScale,
                reducedMotion = true,
                soundEnabled = false,
                hapticsEnabled = false,
                volume = 0.8f,
                defaultDifficulty = Difficulty.NORMAL,
            )
        }
    }

    /**
     * A real PLAYING sample: an overlapping two-wave field, a genuine 5-hit
     * combo (the five farthest blobs are repelled through the engine), and one
     * closest blob locked with a ~68% charge ring. The [FxState] banner is the
     * same `milestone5` banner the GameScreen frame loop shows from the
     * `ComboMilestone` event.
     *
     * When [ready] is true the ultimate meter is seeded to full so the frame
     * shows the energy-ready clay CTA (the state a real round reaches after
     * enough repels); the HUD snapshot is still built by the production
     * [buildGameHud] pipeline from that engine state.
     */
    fun playingSample(locale: LocaleTag, ready: Boolean = false): PlayingSample {
        configureSharedSettings(locale)
        val copy = GazeStrings.forLocale(locale)
        val session = RoundSession(difficulty = Difficulty.NORMAL, seed = GAME_SEED)
        val engine = session.engine

        // 3-2-1 countdown finishes and the round enters PLAYING.
        engine.advanceTime(GameRules.COUNTDOWN_MS)
        check(engine.phase == io.github.boulea7.gazerepel.core.GamePhase.PLAYING) {
            "countdown did not reach PLAYING: ${engine.phase}"
        }

        // Grow the first wave to mid/near depth while the overlapping second
        // wave is still small and far (the designed crowd moment).
        engine.advanceTime(PLAY_SCENE_MS)
        val field = engine.activeBlobs()
        check(field.size >= 6) { "expected an overlapping wave field, got ${field.size} blobs" }

        // Build the 5-combo by repelling the five farthest (mostly second-wave)
        // blobs via the engine's public submit API.
        val victims = field.sortedBy { it.depth }.take(COMBO_VICTIM_COUNT)
        victims.forEach { blob ->
            check(engine.repel(blob.id) != null) { "fixture repel failed for blob ${blob.id}" }
        }
        val events = engine.drainEvents()
        val milestone = events.filterIsInstance<GameEvent.ComboMilestone>()
            .maxByOrNull { it.combo }
        check(milestone != null && milestone.combo >= COMBO_VICTIM_COUNT) {
            "expected a ComboMilestone(5) event, got $events"
        }

        // Lock the closest remaining blob and integrate the real charge ring.
        val target = engine.activeBlobs().maxByOrNull { it.depth }
            ?: error("no active blob remains for the charging ring")
        engine.setHoverTarget(target.id)
        engine.advanceTime(CHARGE_SETTLE_MS)
        val charged = engine.allBlobs().first { it.id == target.id }
        check(charged.state == io.github.boulea7.gazerepel.core.BlobState.TARGETED) {
            "target blob was not locked: ${charged.state}"
        }
        check(charged.charge in 0.35f..0.95f) {
            "charging ring out of the intended mid-charge range: ${charged.charge}"
        }

        if (ready) {
            // Seed the full ultimate meter for the ready CTA frame. `energy`
            // has a private setter on the production engine; the screenshot
            // fixture reaches the backing field the same way it injects the
            // repository, and buildGameHud() still derives ultimateReady from
            // the real snapshot pipeline.
            val energyField = io.github.boulea7.gazerepel.core.GameEngine::class.java
                .getDeclaredField("energy")
            energyField.isAccessible = true
            energyField.setInt(engine, io.github.boulea7.gazerepel.core.GameRules.ULTIMATE_ENERGY_MAX)
            check(engine.energy == io.github.boulea7.gazerepel.core.GameRules.ULTIMATE_ENERGY_MAX) {
                "ready sample energy seed failed: ${engine.energy}"
            }
        }

        session.publishHud(buildGameHud(engine))

        val fx = FxState()
        val bannerText = when (milestone.combo) {
            5 -> copy.milestone5
            10 -> copy.milestone10
            else -> copy.milestoneGeneric(milestone.combo)
        }
        val bannerSub = if (milestone.bonus > 0) "+${milestone.bonus}" else null
        // Mirrors GameScreen.handleGameEvents for ComboMilestone.
        fx.showBanner(bannerText, bannerSub)

        return PlayingSample(
            locale = locale,
            session = session,
            fx = fx,
            bannerText = bannerText,
            bannerSub = bannerSub,
            targetCharge = charged.charge,
            combo = engine.combo,
            energy = engine.energy,
        )
    }

    /**
     * A settled round recorded through the real [GameRepository] pipeline so the
     * SettlementCard gets a production [io.github.boulea7.gazerepel.core.RecordedRound]
     * with freshly unlocked achievements and the #1 record badge. The playing
     * sample's frozen stage is reused as the dimmed backdrop behind the scrim.
     */
    fun settlementSample(locale: LocaleTag): SettlementSample {
        configureSharedSettings(locale)
        val app = GameApp.shared
        injectRepository(app, newTempRepository())

        val stats = RoundStats(
            score = 2860,
            repelled = 14,
            maxCombo = 10,
            perfectCount = 10,
            escaped = 2,
            calm = 88,
            durationMs = Difficulty.NORMAL.durationMs,
            endedReason = EndReason.TIME_UP,
        )
        val title = TitleEvaluator.evaluate(
            stats = stats,
            overtimeRepelled = 6,
            unreadRepelled = 3,
        )
        val hero = RoundResult(
            sessionId = "store-hero-normal-20261203",
            difficulty = Difficulty.NORMAL,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = epochMs(2026, 12, 3, 20, 30),
            // Fixed seed matches the committed real-share-card-challenge-zh.png
            // code GR-JBGW-WXKQ, so detail-1 and detail-6 show the same code.
            seed = GAME_SEED,
        )
        val recorded = app.recordSettlement(hero)
            ?: error("fixture settlement recording failed: ${app.dataError}")
        val isNewRecord = app.lastNewRecord

        // Re-seed settings for the backdrop host (same locale) and build the
        // real stage that shows through the settlement scrim.
        val backdrop = playingSample(locale)
        return SettlementSample(
            recorded = recorded,
            isNewRecord = isNewRecord,
            backdrop = backdrop,
        )
    }

    /**
     * Pushes an empty repository so the standard HOME frames render the
     * first-time daily card (no best for today) regardless of test order in
     * the shared [GameApp] singleton.
     */
    fun emptyHomeState(locale: LocaleTag) {
        configureSharedSettings(locale)
        injectRepository(GameApp.shared, newTempRepository())
    }

    /**
     * Seeds the shared [GameApp] with one completed DAILY round for the JVM's
     * local today (date-derived seed via [DailyChallenge]) and persists the
     * per-date best, so the HOME daily entry shows the date + today's best.
     */
    fun dailyHomeSample(locale: LocaleTag) {
        configureSharedSettings(locale)
        val app = GameApp.shared
        injectRepository(app, newTempRepository())

        val today = LocalDate.now()
        val key = DailyChallenge.dateKey(today)
        val stats = RoundStats(
            score = 2860,
            repelled = 14,
            maxCombo = 10,
            perfectCount = 10,
            escaped = 2,
            calm = 88,
            durationMs = DailyChallenge.DAILY_DIFFICULTY.durationMs,
            endedReason = EndReason.TIME_UP,
        )
        val title = TitleEvaluator.evaluate(stats = stats, overtimeRepelled = 6, unreadRepelled = 3)
        val hero = RoundResult(
            sessionId = "store-daily-home-$key",
            difficulty = DailyChallenge.DAILY_DIFFICULTY,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = epochMs(today.year, today.monthValue, today.dayOfMonth, 20, 30),
            seed = DailyChallenge.seedForDate(today),
        )
        val recorded = app.recordSettlement(hero, dailyDateKey = key)
            ?: error("daily home fixture recording failed: ${app.dataError}")
        check(app.profile.dailyBest[key] == 2860) {
            "daily best not persisted: ${app.profile.dailyBest}"
        }
        println("DAILY_HOME_FIXTURE $key seed=${DailyChallenge.seedForDate(today)} recorded=${recorded.result.sessionId}")
    }

    /**
     * A settled DAILY round for today with a fresh per-date best and the
     * localized strip string the production [io.github.boulea7.gazerepel.ui.game.SettlementCard]
     * receives from GameScreen.
     */
    fun dailySettlementSample(locale: LocaleTag): SettlementSample {
        configureSharedSettings(locale)
        val app = GameApp.shared
        injectRepository(app, newTempRepository())

        val today = LocalDate.now()
        val key = DailyChallenge.dateKey(today)
        val stats = RoundStats(
            score = 3240,
            repelled = 16,
            maxCombo = 12,
            perfectCount = 12,
            escaped = 1,
            calm = 92,
            durationMs = DailyChallenge.DAILY_DIFFICULTY.durationMs,
            endedReason = EndReason.TIME_UP,
            ultimateCount = 1,
        )
        val title = TitleEvaluator.evaluate(stats = stats, overtimeRepelled = 7, unreadRepelled = 4)
        val hero = RoundResult(
            sessionId = "store-daily-settlement-$key",
            difficulty = DailyChallenge.DAILY_DIFFICULTY,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = epochMs(today.year, today.monthValue, today.dayOfMonth, 20, 30),
            seed = DailyChallenge.seedForDate(today),
        )
        val recorded = app.recordSettlement(hero, dailyDateKey = key)
            ?: error("daily settlement fixture recording failed: ${app.dataError}")
        val best = app.profile.dailyBest[key] ?: stats.score
        val strip = GazeStrings.forLocale(locale).dailyResultStrip(key, best)

        val backdrop = playingSample(locale)
        return SettlementSample(
            recorded = recorded,
            isNewRecord = app.lastNewRecord,
            backdrop = backdrop,
            dailyStrip = strip,
        )
    }

    /**
     * Seeds the shared [GameApp] with a realistic multi-difficulty history via
     * the real repository (13 rounds across Easy/Normal/Hard, fixed November –
     * December dates, 97 cumulative repels so 7 of 12 achievements are unlocked
     * and the wall shows both checked and locked tiles), then selects the
     * requested Hall tab/difficulty.
     */
    fun hallSample(tab: HallTab, difficulty: Difficulty, locale: LocaleTag) {
        configureSharedSettings(locale)
        val app = GameApp.shared
        injectRepository(app, GameRepository(newTempDir(), clock = { FIXED_STAMP_MS }))

        hallSeedRows().forEach { row ->
            val stats = RoundStats(
                score = row.score,
                repelled = row.repelled,
                maxCombo = row.maxCombo,
                perfectCount = row.perfect,
                escaped = row.escaped,
                calm = row.calm,
                durationMs = row.difficulty.durationMs,
                endedReason = EndReason.TIME_UP,
                ultimateCount = row.ultimates,
            )
            val title = TitleEvaluator.evaluate(
                stats = stats,
                overtimeRepelled = row.overtime,
                unreadRepelled = row.unread,
            )
            val result = RoundResult(
                sessionId = row.id,
                difficulty = row.difficulty,
                stats = stats,
                titleId = title.id,
                achievedAtEpochMs = epochMs(row.year, row.month, row.day, 19, 30),
            )
            app.recordSettlement(result)
        }

        app.selectHallTab(tab)
        app.selectHallDifficulty(difficulty)
    }

    private fun injectRepository(app: GameApp, repository: GameRepository) {
        val field = GameApp::class.java.getDeclaredField("repository")
        field.isAccessible = true
        field.set(app, repository)
    }

    private fun newTempRepository(): GameRepository = GameRepository(newTempDir())

    private fun newTempDir(): java.io.File =
        Files.createTempDirectory("gaze-repel-store-screens").toFile()

    private fun epochMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private val FIXED_STAMP_MS: Long = epochMs(2026, 12, 3, 20, 0)

    /** One seeded leaderboard row spec; totals are tuned to the 7/12 unlock mix. */
    private data class SeedRow(
        val id: String,
        val year: Int,
        val month: Int,
        val day: Int,
        val difficulty: Difficulty,
        val score: Int,
        val repelled: Int,
        val maxCombo: Int,
        val perfect: Int = 0,
        val escaped: Int = 0,
        val calm: Int = 100,
        val ultimates: Int = 0,
        val overtime: Int = 0,
        val unread: Int = 0,
    )

    private fun hallSeedRows(): List<SeedRow> = listOf(
        // Normal board (the screenshot tab), score-sorted by the Hall pane.
        SeedRow("seed-n-01", 2026, 11, 18, Difficulty.NORMAL, 2180, 12, 12, perfect = 6, escaped = 1, calm = 84, ultimates = 1, overtime = 12),
        SeedRow("seed-n-02", 2026, 11, 20, Difficulty.NORMAL, 1760, 13, 10, perfect = 3, escaped = 2, calm = 76, unread = 12, overtime = 1),
        SeedRow("seed-n-03", 2026, 11, 23, Difficulty.NORMAL, 1420, 11, 10, perfect = 10, escaped = 1, calm = 88, overtime = 6, unread = 3),
        SeedRow("seed-n-04", 2026, 11, 25, Difficulty.NORMAL, 1180, 9, 8, perfect = 2, escaped = 3, calm = 62),
        SeedRow("seed-n-05", 2026, 11, 28, Difficulty.NORMAL, 980, 8, 6, escaped = 2, calm = 70),
        SeedRow("seed-n-06", 2026, 12, 1, Difficulty.NORMAL, 720, 5, 5, escaped = 4, calm = 48),
        SeedRow("seed-n-07", 2026, 12, 3, Difficulty.NORMAL, 520, 3, 4, escaped = 3, calm = 55),
        // Easy board.
        SeedRow("seed-e-01", 2026, 11, 19, Difficulty.EASY, 720, 5, 5, perfect = 1, escaped = 1, calm = 90),
        SeedRow("seed-e-02", 2026, 11, 27, Difficulty.EASY, 540, 4, 4, escaped = 2, calm = 80),
        SeedRow("seed-e-03", 2026, 12, 2, Difficulty.EASY, 380, 3, 3, escaped = 1, calm = 92),
        // Hard board.
        SeedRow("seed-h-01", 2026, 11, 22, Difficulty.HARD, 2400, 12, 10, perfect = 10, escaped = 2, calm = 72),
        SeedRow("seed-h-02", 2026, 11, 29, Difficulty.HARD, 1980, 8, 8, perfect = 4, escaped = 3, calm = 60),
        SeedRow("seed-h-03", 2026, 12, 3, Difficulty.HARD, 1560, 6, 6, perfect = 2, escaped = 2, calm = 78),
    )
}

/** Driven PLAYING sample handed to the screenshot host. */
data class PlayingSample(
    val locale: LocaleTag,
    val session: RoundSession,
    val fx: FxState,
    val bannerText: String,
    val bannerSub: String?,
    val targetCharge: Float,
    val combo: Int,
    val energy: Int,
)

/** Settlement sample: the recorded card data plus a stage backdrop. */
data class SettlementSample(
    val recorded: io.github.boulea7.gazerepel.core.RecordedRound,
    val isNewRecord: Boolean,
    val backdrop: PlayingSample,
    /** Non-null for the daily-challenge settlement frame (date + today's best). */
    val dailyStrip: String? = null,
)
