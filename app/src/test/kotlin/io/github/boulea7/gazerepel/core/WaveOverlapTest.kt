package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Schedule-vs-threshold guard for the "full screen" ultimate hint
 * (review finding: the old wave spacing made [Difficulty.fullScreenThreshold]
 * mathematically unreachable, so `isScreenFull()` and the ultimate red dot were
 * dead paths). The plan approximates each blob's active lifetime by the interval
 * `[spawnAtMs, spawnAtMs + travelMs]`; the maximum interval overlap is the
 * schedule's peak simultaneous-alive count before player repels / cap gating.
 */
class WaveOverlapTest {

    /** Maximum number of planned blobs whose active travel intervals overlap. */
    private fun maxOverlap(plan: List<PlannedBlob>): Int {
        val events = ArrayList<Pair<Long, Int>>(plan.size * 2)
        for (b in plan) {
            events += b.spawnAtMs to +1
            events += (b.spawnAtMs + b.travelMs) to -1
        }
        events.sortWith(compareBy({ it.first }, { it.second }))
        var current = 0
        var peak = 0
        for ((_, delta) in events) {
            current += delta
            peak = maxOf(peak, current)
        }
        return peak
    }

    @Test
    fun pinnedEngineSeedReachesFullScreenThresholdOnEveryDifficulty() {
        // Seed 7 is shared by the engine combo / escape / ultimate tests.
        val expectedSeed7Peak = mapOf(
            Difficulty.EASY to 9,
            Difficulty.NORMAL to 10,
            Difficulty.HARD to 15,
        )
        for (d in Difficulty.entries) {
            val peak = maxOverlap(WaveDirector(d, 7L).plan())
            assertTrue(
                "${d.id}: seed-7 overlap $peak below threshold ${d.fullScreenThreshold}",
                peak >= d.fullScreenThreshold,
            )
            assertEquals(expectedSeed7Peak[d]!!, peak)
        }
    }

    @Test
    fun acrossSeedsTheScheduleCanReachTheFullScreenThreshold() {
        for (d in Difficulty.entries) {
            val best = (1..64).maxOf { seed ->
                maxOverlap(WaveDirector(d, seed.toLong()).plan())
            }
            assertTrue(
                "${d.id}: best plan overlap $best below fullScreenThreshold ${d.fullScreenThreshold}",
                best >= d.fullScreenThreshold,
            )
        }
    }
}
