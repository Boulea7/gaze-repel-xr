package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scripted multi-round stability harness (review finding #16 follow-up):
 * drives 30 deterministic rounds across all three difficulties through the same
 * public API the frame loop / keyboard automation use — countdown, 50 ms fixed
 * steps, keyboard-style cycle + no-arg repel (the stale-lock resolution path),
 * and energy-full ultimates — and asserts every round settles with consistent
 * invariants and no exception. This is the JVM-side counterpart of the
 * 30-minute headset walkthrough still owned by the user on PICO Space Pro.
 */
class GameEngineStabilityTest {

    @Test
    fun thirtyScriptedRoundsAcrossDifficultiesSettleWithoutInvariantViolation() {
        var totalRepels = 0
        var totalUltimates = 0

        for (round in 1..30) {
            val difficulty = Difficulty.entries[(round - 1) % Difficulty.entries.size]
            val engine = GameEngine(
                difficulty = difficulty,
                seed = 7_000L + round * 7919L,
                sessionId = "stress-$round",
            )

            // Countdown.
            engine.advanceTime(GameRules.COUNTDOWN_MS)
            assertTrue("round $round should enter PLAYING", engine.phase == GamePhase.PLAYING)

            var inputTick = 0
            var steps = 0
            val maxSteps = 4_200 // 4200 * 50 ms = 210 s virtual, beyond the 90 s max round
            while (engine.phase != GamePhase.SETTLED && steps < maxSteps) {
                engine.step(GameRules.MAX_FRAME_DT_MS)
                engine.drainEvents()
                steps++
                inputTick++

                if (engine.phase == GamePhase.PLAYING && inputTick % 4 == 0) {
                    // Keyboard-equivalent: cycle the crosshair then submit with
                    // no explicit id (exercises latest-intent resolution).
                    engine.cycleHoverTarget(forward = true)
                    val outcome = engine.repel()
                    if (outcome != null) totalRepels++
                }

                if (engine.phase == GamePhase.PLAYING &&
                    engine.energy >= GameRules.ULTIMATE_ENERGY_MAX &&
                    engine.activeBlobCount() > 0
                ) {
                    val cleared = engine.activateUltimate()
                    if (cleared.isNotEmpty()) totalUltimates++
                }

                // Invariants after every batch.
                assertTrue("combo cannot exceed maxCombo", engine.combo <= engine.maxCombo)
                assertTrue("calm in range", engine.calm in 0..GameRules.CALM_MAX)
                assertTrue("energy in range", engine.energy in 0..GameRules.ULTIMATE_ENERGY_MAX)
            }

            assertEquals(
                "round $round ($difficulty) must settle within the step guard",
                GamePhase.SETTLED,
                engine.phase,
            )
            val result = engine.result()
            assertNotNull("round $round result must exist", result)
            checkNotNull(result)
            assertTrue(result.stats.score >= 0)
            assertTrue(result.stats.repelled >= 0)
            assertTrue(result.stats.maxCombo >= 1 || result.stats.repelled == 0)
            assertTrue(
                "duration must not exceed the difficulty length",
                result.stats.durationMs <= difficulty.durationMs + GameRules.MAX_FRAME_DT_MS,
            )
        }

        // The scripted policy is aggressive enough to exercise repels and at
        // least one real ultimate and full-screen signal across the campaign.
        assertTrue("expected many scripted repels, got $totalRepels", totalRepels > 100)
        assertTrue("expected scripted ultimates, got $totalUltimates", totalUltimates > 0)
    }
}
