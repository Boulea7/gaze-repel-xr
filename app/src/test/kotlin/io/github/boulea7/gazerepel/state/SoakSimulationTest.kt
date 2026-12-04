package io.github.boulea7.gazerepel.state

import io.github.boulea7.gazerepel.core.Achievements
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.DailyChallenge
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.GamePhase
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.GameRules
import io.github.boulea7.gazerepel.core.Leaderboard
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.TitleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/**
 * 45-minute deterministic soak simulation for the contest's 30-minute
 * crash-free requirement (ITEM 1).
 *
 * Unlike [io.github.boulea7.gazerepel.core.GameEngineStabilityTest] (30 short
 * scripted rounds, engine only), this test drives the real session controller
 * [GameApp] for at least 45 simulated minutes at a ~1 Hz seeded action cadence:
 *  - session starts across all three difficulties, date-derived daily rounds and
 *    `GR-XXXX-XXXX` challenge-code rounds (plus invalid codes that must not
 *    disturb the live session);
 *  - countdown, play, seeded pause episodes (clocks frozen) and resume;
 *  - repeated ZH/EN language switches through [GameApp.updateSettings];
 *  - settlement through [GameApp.recordSettlement] (the production persistence
 *    path) with fresh-repository save/load equality round trips;
 *  - per-tick state-machine invariants and every collection/map/cache bound the
 *    product contracts name;
 *  - cumulative counters cross-checked against per-round sums (no negative /
 *    Int wrap drift).
 *
 * Time is a virtual clock advanced in clamped 50 ms frame chunks (the same
 * path the UI frame loop uses); all random choices come from one fixed-seed
 * [Random]; repository timestamps use a fixed fake clock. The whole campaign
 * must finish in under 20 s of wall time. This is the JVM counterpart of the
 * owner-run headset protocol in `docs/SOAK_CHECKLIST.md`; it cannot exercise the
 * PICO Spatial runtime, eye tracking, SoundPool/haptics native code, MediaStore
 * or device thermals/memory.
 */
class SoakSimulationTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun GameApp.injectRepository(repo: GameRepository) {
        val field = GameApp::class.java.getDeclaredField("repository")
        field.isAccessible = true
        field.set(this, repo)
    }

    @Test
    fun fortyFiveMinuteSeededSoakStaysHealthyAndStateRoundTrips() {
        // Fixed seed: the campaign is reproducible byte-for-byte in its
        // simulation decisions (only the engine's wall-clock result stamp and
        // random session id differ, neither feeds a rule or an assertion).
        val seed = 20261204L
        val rng = Random(seed)
        val fakeEpochMs = 1_764_810_000_000L

        val repository = GameRepository(tempDir.root, clock = { fakeEpochMs })
        val app = GameApp()
        app.injectRepository(repository)

        val targetSimulatedMs = 45L * 60L * 1_000L
        val oneSecondMs = 1_000L
        val maxRoundsGuard = 200

        var simulatedMs = 0L
        var roundIndex = 0
        var completedRounds = 0
        var actionTicks = 0
        var pauseEpisodes = 0
        var pausedSeconds = 0
        var languageSwitches = 0
        var reloadCycles = 0
        var ultimateReleases = 0
        var successfulRepels = 0
        var invalidCodeAttempts = 0
        var eventsDrained = 0

        var sumRepelled = 0L
        var sumUltimates = 0L
        var sumPerfects = 0L
        val timeUpByDifficulty = HashMap<Difficulty, Int>()
        val dailyDates = (0..7).map { LocalDate.of(2026, 12, 1).plusDays(it.toLong()) }
        val dailyKeysUsed = HashSet<String>()
        var dailyOccurrence = 0

        val startedNanos = System.nanoTime()

        while (simulatedMs < targetSimulatedMs && roundIndex < maxRoundsGuard) {
            // ---- Session start: rotate normal / daily / challenge entry paths. ----
            val mode = roundIndex % 4
            val difficulty = Difficulty.entries[rng.nextInt(Difficulty.entries.size)]
            val roundSeed = seed + roundIndex * 1_000_003L + rng.nextInt(100_000)
            var dailyKey: String? = null

            when (mode) {
                0, 1 -> app.startRound(difficulty, roundSeed)

                2 -> {
                    val date = dailyDates[dailyOccurrence++ % dailyDates.size]
                    app.startDailyChallenge(date)
                    dailyKey = app.activeDailyKey
                    assertNotNull("daily round must expose its date key", dailyKey)
                    dailyKeysUsed += dailyKey!!
                    assertEquals(
                        "daily seed must be the deterministic date-derived seed",
                        DailyChallenge.seedForDate(date),
                        app.session!!.engine.seed,
                    )
                    assertEquals(DailyChallenge.DAILY_DIFFICULTY, app.session!!.engine.difficulty)
                }

                else -> {
                    val code = ChallengeCode.encode(difficulty, roundSeed)
                    val challenge = app.startChallenge(code)
                    assertNotNull("encoded challenge must parse: $code", challenge)
                    assertEquals(difficulty, challenge!!.difficulty)
                    assertEquals(roundSeed, challenge.seed)
                    assertEquals(roundSeed, app.session!!.engine.seed)
                }
            }

            // An invalid code must be rejected without replacing the live session.
            if (roundIndex % 7 == 6) {
                val liveSession = app.session
                assertNull(app.startChallenge("GR-0000-0000"))
                assertSame("invalid code must leave the current session untouched", liveSession, app.session)
                invalidCodeAttempts++
            }

            val session = app.session
            assertNotNull("a session must exist after start", session)
            val engine = session!!.engine

            // Countdown (3 s of virtual time in 50 ms chunks).
            eventsDrained += engine.advanceTime(GameRules.COUNTDOWN_MS).size
            simulatedMs += GameRules.COUNTDOWN_MS
            assertEquals("round $roundIndex countdown must finish", GamePhase.PLAYING, engine.phase)

            // ---- Play: one seeded action decision per simulated second. ----
            var advancedSecondsInRound = 0
            var pausedRemainingSeconds = 0
            while (engine.phase != GamePhase.SETTLED && advancedSecondsInRound < 200) {
                if (pausedRemainingSeconds > 0) {
                    // Paused: step() is a clock no-op; the wall of the session
                    // still advances in simulated time (user is away / reading).
                    eventsDrained += engine.advanceTime(oneSecondMs).size
                    pausedRemainingSeconds--
                    pausedSeconds++
                    simulatedMs += oneSecondMs
                    advancedSecondsInRound++
                    if (pausedRemainingSeconds == 0) engine.resume()
                    assertEngineInvariants(engine)
                    continue
                }

                // Seeded pause episode (~1 in 24 seconds), 2..6 frozen seconds.
                if (engine.phase == GamePhase.PLAYING && rng.nextInt(24) == 0) {
                    engine.pause()
                    eventsDrained += engine.drainEvents().size
                    pauseEpisodes++
                    pausedRemainingSeconds = 2 + rng.nextInt(5)
                    continue
                }

                val frameEvents = engine.advanceTime(oneSecondMs)
                eventsDrained += frameEvents.size
                simulatedMs += oneSecondMs
                advancedSecondsInRound++
                actionTicks++

                if (engine.phase == GamePhase.PLAYING) {
                    successfulRepels += performSeededAction(engine, rng)
                    eventsDrained += engine.drainEvents().size

                    // Language switch (the same state write the bottom capsule and
                    // settings panel perform); the frame loop reads it via
                    // rememberUpdatedState in the real UI.
                    if (advancedSecondsInRound % 30 == 0 || rng.nextInt(120) == 0) {
                        app.updateSettings { current ->
                            current.copy(
                                locale = if (current.locale == LocaleTag.ZH) LocaleTag.EN else LocaleTag.ZH,
                            )
                        }
                        languageSwitches++
                    }

                    if (engine.energy >= GameRules.ULTIMATE_ENERGY_MAX && engine.activeBlobCount() > 0) {
                        val cleared = engine.activateUltimate()
                        if (cleared.isNotEmpty()) ultimateReleases++
                        eventsDrained += engine.drainEvents().size
                    }
                }

                assertEngineInvariants(engine)
            }

            assertEquals(
                "round $roundIndex ($mode) must settle within the tick guard",
                GamePhase.SETTLED,
                engine.phase,
            )
            val result = engine.result()
            assertNotNull("settled round must expose a result", result)
            checkNotNull(result)

            // Persist through the app controller exactly like GameScreen's
            // IO coroutine does; failure isolation must not throw here.
            val recorded = app.recordSettlement(result, dailyKey)
            assertNotNull("round $roundIndex persistence must succeed in a writable dir", recorded)
            completedRounds++
            sumRepelled += result.stats.repelled.toLong()
            sumUltimates += result.stats.ultimateCount.toLong()
            sumPerfects += result.stats.perfectCount.toLong()
            if (result.stats.endedReason == EndReason.TIME_UP) {
                timeUpByDifficulty.merge(result.difficulty, 1) { a, b -> a + b }
            }

            // Save/load round trip through a BRAND NEW repository over the same
            // files, every three rounds, comparing the observable state.
            if (completedRounds % 3 == 0) {
                val reloaded = GameRepository(tempDir.root)
                assertEquals(
                    "leaderboard must round-trip equal after round $completedRounds",
                    app.board.entries,
                    reloaded.loadLeaderboard().entries,
                )
                assertEquals(
                    "profile must round-trip equal after round $completedRounds",
                    app.profile,
                    reloaded.loadProfile(),
                )
                reloadCycles++
            }

            // Session ends back to HOME (drops the engine); a short menu gap
            // before the next start is part of realistic usage time.
            app.exitToHome()
            assertNull("exitToHome must clear the session", app.session)
            simulatedMs += 300L + rng.nextInt(1_200)
            roundIndex++
        }

        val elapsedWallMs = (System.nanoTime() - startedNanos) / 1_000_000L

        // ---- Campaign coverage thresholds (evidence-backed, see SOAK_CHECKLIST). ----
        assertTrue(
            "campaign must cover at least 45 simulated minutes, was ${simulatedMs / 60_000} min ($simulatedMs ms)",
            simulatedMs >= targetSimulatedMs,
        )
        assertTrue("expected at least 24 full sessions, got $completedRounds", completedRounds >= 24)
        assertTrue("expected roughly one action per simulated second, actionTicks=$actionTicks", actionTicks >= 2_000)
        assertTrue("expected seeded pause episodes, got $pauseEpisodes", pauseEpisodes >= 5)
        assertTrue("expected pause seconds to be simulated, got $pausedSeconds", pausedSeconds >= 10)
        assertTrue("expected language switches, got $languageSwitches", languageSwitches >= 10)
        assertTrue("expected persistence round trips, got $reloadCycles", reloadCycles >= 5)
        assertTrue("expected at least one ultimate release, got $ultimateReleases", ultimateReleases >= 1)
        assertTrue("expected many successful repels, got $successfulRepels", successfulRepels > 100)
        assertTrue("expected invalid-code attempts", invalidCodeAttempts >= 1)
        assertTrue("events should have been drained throughout, count=$eventsDrained", eventsDrained > 0)
        assertTrue("soak simulation must finish under 20 s wall time, was ${elapsedWallMs} ms", elapsedWallMs < 20_000L)

        // ---- Final persistence round trip + on-disk contract. ----
        val finalRepository = GameRepository(tempDir.root)
        assertEquals(app.board.entries, finalRepository.loadLeaderboard().entries)
        assertEquals(app.profile, finalRepository.loadProfile())

        val dataDir = File(tempDir.root, GameRepository.DATA_DIR_NAME)
        val onDiskFiles = dataDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
        assertEquals(
            "data dir must contain exactly the two contracted JSON files (no .tmp/corrupt leftovers)",
            setOf(GameRepository.LEADERBOARD_FILE, GameRepository.PROFILE_FILE),
            onDiskFiles,
        )

        // ---- Every list/map/cache/history stays within its named cap. ----
        val board = app.board
        assertTrue("leaderboard global cap ${Leaderboard.GLOBAL_CAP}", board.entries.size <= Leaderboard.GLOBAL_CAP)
        for (difficulty in Difficulty.entries) {
            val perDifficulty = board.entries.count { it.difficulty == difficulty }
            assertTrue(
                "per-difficulty leaderboard cap ${Leaderboard.TOP_PER_DIFFICULTY} for $difficulty, was $perDifficulty",
                perDifficulty <= Leaderboard.TOP_PER_DIFFICULTY,
            )
        }
        assertTrue(
            "achievements map cap = ${Achievements.ALL.size} defs, was ${app.profile.achievements.size}",
            app.profile.achievements.size <= Achievements.ALL.size,
        )
        assertTrue(
            "titlesSeen cap = ${TitleEvaluator.ALL.size} titles, was ${app.profile.titlesSeen.size}",
            app.profile.titlesSeen.size <= TitleEvaluator.ALL.size,
        )
        assertEquals("titlesSeen must stay first-seen distinct", app.profile.titlesSeen.size, app.profile.titlesSeen.distinct().size)
        assertTrue(
            "dailyBest has one entry per simulated date key (${dailyKeysUsed.size}), was ${app.profile.dailyBest.size}",
            app.profile.dailyBest.size <= dailyKeysUsed.size,
        )
        for (best in app.profile.dailyBest.values) {
            assertTrue("daily best must be a sane non-negative score, was $best", best in 0..1_000_000)
        }

        // ---- Lifetime counters: non-negative, no Int wrap, exact sum match. ----
        val totals = app.profile.totals
        assertEquals("totals.rounds must equal recorded sessions", completedRounds, totals.rounds)
        assertEquals(sumRepelled, totals.repelled.toLong())
        assertEquals(sumUltimates, totals.ultimates.toLong())
        assertEquals(sumPerfects, totals.perfects.toLong())
        for ((difficulty, count) in timeUpByDifficulty) {
            assertEquals(
                "timeUpByDifficulty[$difficulty] must match per-round sums",
                count,
                totals.timeUpByDifficulty[difficulty.id] ?: 0,
            )
        }
        assertTrue("totals.rounds non-negative", totals.rounds >= 0)
        assertTrue("totals.repelled non-negative", totals.repelled >= 0)
        assertTrue("totals.ultimates non-negative", totals.ultimates >= 0)
        assertTrue("totals.perfects non-negative", totals.perfects >= 0)
        assertTrue("totals.shares non-negative", totals.shares >= 0)
        assertTrue("rounds counter must not overflow Int", totals.rounds < Int.MAX_VALUE)
        assertTrue("repelled counter must not overflow Int", totals.repelled < Int.MAX_VALUE)

        // Settings survived hundreds of writes with valid invariants.
        assertTrue(
            "locale must remain one of the supported tags, was ${app.settings.locale}",
            app.settings.locale == LocaleTag.ZH || app.settings.locale == LocaleTag.EN,
        )
        assertTrue("volume must stay within 0..1", app.settings.volume in 0f..1f)

        println(
            "SOAK_SUMMARY seed=$seed simulatedMs=$simulatedMs rounds=$completedRounds " +
                "actionTicks=$actionTicks pauseEpisodes=$pauseEpisodes pausedSeconds=$pausedSeconds " +
                "languageSwitches=$languageSwitches reloadCycles=$reloadCycles ultimates=$ultimateReleases " +
                "repels=$successfulRepels events=$eventsDrained elapsedWallMs=$elapsedWallMs " +
                "boardRows=${board.entries.size} achievements=${app.profile.achievements.size} " +
                "dailyKeys=${app.profile.dailyBest.size}",
        )
    }

    /** Per-tick state-machine + bounded-entity invariants for one engine. */
    private fun assertEngineInvariants(engine: io.github.boulea7.gazerepel.core.GameEngine) {
        val difficulty = engine.difficulty
        assertTrue("calm must stay in 0..${GameRules.CALM_MAX}, was ${engine.calm}", engine.calm in 0..GameRules.CALM_MAX)
        assertTrue("energy must stay in 0..${GameRules.ULTIMATE_ENERGY_MAX}, was ${engine.energy}", engine.energy in 0..GameRules.ULTIMATE_ENERGY_MAX)
        assertTrue("combo ($engine.combo) cannot exceed maxCombo (${engine.maxCombo})", engine.combo <= engine.maxCombo)
        assertTrue("score must never be negative, was ${engine.score}", engine.score >= 0)
        assertTrue("repelledCount non-negative", engine.repelledCount >= 0)
        assertTrue("perfectCount non-negative", engine.perfectCount >= 0)
        assertTrue("escapedCount non-negative", engine.escapedCount >= 0)
        assertTrue("ultimateCount non-negative", engine.ultimateCount >= 0)
        assertTrue(
            "timeRemainingMs must stay in 0..${difficulty.durationMs}, was ${engine.timeRemainingMs}",
            engine.timeRemainingMs in 0..difficulty.durationMs,
        )
        // Hard spawn cap enforced in GameEngine.spawnDueBlobs.
        assertTrue(
            "active blobs must not exceed ${difficulty.maxOnScreen}, was ${engine.activeBlobCount()}",
            engine.activeBlobCount() <= difficulty.maxOnScreen,
        )
        // Runtime entity list = active (≤ maxOnScreen) plus terminal ghosts kept
        // for TERMINAL_KEEP_MS (one full cap batch at most) plus slack.
        val entityBound = 2 * difficulty.maxOnScreen + 4
        assertTrue(
            "allBlobs must stay bounded by $entityBound, was ${engine.allBlobs().size}",
            engine.allBlobs().size <= entityBound,
        )
        // The deterministic plan is finite per round; derive its maximum size
        // from wave count × blobCountMax so the cap is named, not magic.
        val planCap = planSizeCap(difficulty)
        assertTrue(
            "plan size must not exceed derived cap $planCap, was ${engine.plan.size}",
            engine.plan.size <= planCap,
        )
    }

    /** Maximum planned blobs for a difficulty: number of waves × max blobs/wave. */
    private fun planSizeCap(difficulty: Difficulty): Int {
        val waveCount = if (GameRules.FIRST_WAVE_DELAY_MS <= difficulty.durationMs) {
            (((difficulty.durationMs - GameRules.FIRST_WAVE_DELAY_MS) / difficulty.waveIntervalMs) + 1L).toInt()
        } else {
            0
        }
        return waveCount * difficulty.blobCountMax
    }

    /**
     * One seeded, realistic input decision for a 1 Hz tick. Mixes keyboard
     * cycle+submit (latest-intent resolution), exact-id click repels, pure gaze
     * dwell, ultimate and idle seconds. Returns the number of successful repels.
     */
    private fun performSeededAction(
        engine: io.github.boulea7.gazerepel.core.GameEngine,
        rng: Random,
    ): Int {
        var repels = 0
        when (rng.nextInt(100)) {
            in 0..54 -> {
                engine.cycleHoverTarget(forward = true)
                if (engine.repel() != null) repels++
            }

            in 55..69 -> {
                val ids = engine.activeBlobs().map { it.id }
                if (ids.isNotEmpty() && engine.repel(ids[rng.nextInt(ids.size)]) != null) repels++
            }

            in 70..79 -> {
                // Gaze dwell: feed a raw hover target; the engine's 120 ms
                // debounce + 600 ms charge integration runs on later steps.
                val ids = engine.activeBlobs().map { it.id }
                engine.setHoverTarget(if (ids.isEmpty()) null else ids[rng.nextInt(ids.size)])
            }

            in 80..87 -> {
                if (engine.energy >= GameRules.ULTIMATE_ENERGY_MAX && engine.activeBlobCount() > 0) {
                    repels += engine.activateUltimate().size
                } else {
                    engine.cycleHoverTarget(forward = true)
                    if (engine.repel() != null) repels++
                }
            }

            else -> Unit // idle second: the player watches the stage
        }
        return repels
    }
}
