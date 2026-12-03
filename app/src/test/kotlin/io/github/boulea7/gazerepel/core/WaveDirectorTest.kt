package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class WaveDirectorTest {

    @Test
    fun sameSeedAndDifficultyProduceIdenticalPlan() {
        val a = WaveDirector(Difficulty.NORMAL, 42L).plan()
        val b = WaveDirector(Difficulty.NORMAL, 42L).plan()
        assertEquals(a, b)
    }

    @Test
    fun differentSeedsProduceDifferentPlans() {
        val a = WaveDirector(Difficulty.NORMAL, 1L).plan()
        val b = WaveDirector(Difficulty.NORMAL, 2L).plan()
        assertNotEquals(a, b)
    }

    @Test
    fun differentDifficultiesProduceDifferentSchedules() {
        val easy = WaveDirector(Difficulty.EASY, 99L).plan()
        val hard = WaveDirector(Difficulty.HARD, 99L).plan()
        assertNotEquals(easy, hard)
    }

    @Test
    fun waveCountAndPerWaveCountsFollowDifficultyTable() {
        val expectedWaves = mapOf(
            Difficulty.EASY to 6,   // starts 1.2 / 11.2 / 21.2 / 31.2 / 41.2 / 51.2 s
            Difficulty.NORMAL to 10, // 1.2 + 8k, k=0..9 (last 73.2 s)
            Difficulty.HARD to 15,  // 1.2 + 6k,  k=0..14 (last 85.2 s)
        )
        for (d in Difficulty.entries) {
            val plan = WaveDirector(d, 7L).plan()
            val waves = plan.groupBy { it.wave }
            assertEquals("wave count for $d", expectedWaves[d], waves.size)
            assertEquals((0 until waves.size).toList(), waves.keys.sorted())

            for ((waveIndex, blobs) in waves) {
                assertTrue(
                    "wave $waveIndex count ${blobs.size} outside ${d.blobCountMin}..${d.blobCountMax}",
                    blobs.size in d.blobCountMin..d.blobCountMax,
                )
                val waveStart = GameRules.FIRST_WAVE_DELAY_MS + waveIndex * d.waveIntervalMs
                // 2–3 sub-groups spread each wave over roughly 1.5 s.
                assertTrue(blobs.all { it.spawnAtMs >= waveStart })
                assertTrue(blobs.all { it.spawnAtMs <= waveStart + 1_600L })
            }
        }
    }

    @Test
    fun planIsSortedBySpawnTimeAndFieldsAreInRange() {
        for (d in Difficulty.entries) {
            val plan = WaveDirector(d, 2026L).plan()
            val times = plan.map { it.spawnAtMs }
            assertEquals(times.sorted(), times)
            for (b in plan) {
                assertTrue("lane ${b.laneX}", b.laneX in 0.12f..0.88f)
                assertTrue("wobble ${b.wobblePhase}", b.wobblePhase in 0f..(2f * Math.PI.toFloat()))
                assertTrue("travel ${b.travelMs}", b.travelMs >= 1_500L)
                assertTrue(BlobType.entries.contains(b.type))
                assertTrue(b.speed > 0f)
            }
        }
    }

    @Test
    fun travelDurationScalesWithSpeedFactor() {
        // With the same seed the per-blob variation sequence is identical; compare
        // the median travel time across difficulties to verify the speed table.
        fun medianTravel(d: Difficulty): Long {
            val values = WaveDirector(d, 31L).plan().map { it.travelMs }.sorted()
            return values[values.size / 2]
        }
        val easy = medianTravel(Difficulty.EASY)
        val normal = medianTravel(Difficulty.NORMAL)
        val hard = medianTravel(Difficulty.HARD)
        // Easy is slower (longer travel) than Normal; Hard faster (shorter).
        assertTrue("easy=$easy normal=$normal", easy > normal)
        assertTrue("normal=$normal hard=$hard", normal > hard)
        // Ratios are close to the inverse speed factors (0.75 / 1.25).
        val easyRatio = easy.toDouble() / normal.toDouble()
        val hardRatio = hard.toDouble() / normal.toDouble()
        assertTrue("easy ratio $easyRatio", easyRatio in 1.15..1.5)
        assertTrue("hard ratio $hardRatio", hardRatio in 0.55..0.95)
    }

    @Test
    fun hardPlanContainsFastVariantsWhileEasyDoesNot() {
        val hard = WaveDirector(Difficulty.HARD, 123L).plan()
        assertTrue("hard should include fast small variants", hard.any { it.fastVariant })
        val easy = WaveDirector(Difficulty.EASY, 123L).plan()
        assertTrue(easy.none { it.fastVariant })
    }

    /**
     * Characterization snapshot: pins the exact deterministic schedule for
     * NORMAL / seed 42 (46 blobs across 10 waves) so any deliberate tuning of
     * the wave algorithm updates this fixture explicitly. Timings were reviewed
     * against the overlap-tuned table: wave starts at 1200 + 8000*w ms plus the
     * 2–3 sub-group delays, counts are 4–5 per wave, travel times sit around
     * the 15 s Normal baseline with ±10% variation so adjacent waves overlap
     * and the fullScreenThreshold (10) is reachable (WaveOverlapTest).
     */
    @Test
    fun normalSeed42PinnedSnapshot() {
        val plan = WaveDirector(Difficulty.NORMAL, 42L).plan()
        val signature = plan.joinToString("\n") {
            "${it.wave}|${it.spawnAtMs}|${it.type.id}|lane=${String.format(Locale.US, "%.4f", it.laneX)}|travel=${it.travelMs}|fast=${it.fastVariant}"
        }
        val expected = """
            0|1241|unread|lane=0.2350|travel=16432|fast=false
            0|1241|monday|lane=0.6740|travel=16328|fast=false
            0|1792|monday|lane=0.1686|travel=15517|fast=false
            0|1792|monday|lane=0.2062|travel=14074|fast=false
            1|9390|overtime|lane=0.4879|travel=15598|fast=false
            1|9390|overtime|lane=0.1326|travel=16223|fast=false
            1|9390|overtime|lane=0.7115|travel=13924|fast=false
            1|9961|unread|lane=0.3146|travel=14866|fast=false
            1|9961|deadline|lane=0.1374|travel=14751|fast=false
            2|17240|unread|lane=0.8288|travel=14121|fast=false
            2|17240|monday|lane=0.2833|travel=15449|fast=false
            2|17876|alarm|lane=0.7810|travel=14667|fast=false
            2|17876|monday|lane=0.5309|travel=15913|fast=false
            2|18321|deadline|lane=0.2666|travel=16364|fast=false
            3|25378|deadline|lane=0.2774|travel=13643|fast=false
            3|25378|alarm|lane=0.2038|travel=13950|fast=false
            3|25809|overtime|lane=0.6541|travel=16013|fast=false
            3|25809|alarm|lane=0.6175|travel=16398|fast=false
            3|26435|unread|lane=0.6983|travel=15371|fast=false
            4|33371|deadline|lane=0.3681|travel=15728|fast=false
            4|33371|alarm|lane=0.4908|travel=15736|fast=false
            4|33815|monday|lane=0.2664|travel=14373|fast=false
            4|33815|unread|lane=0.1499|travel=16220|fast=false
            4|34459|overtime|lane=0.4970|travel=15841|fast=false
            5|41270|deadline|lane=0.6453|travel=14269|fast=false
            5|41270|unread|lane=0.4371|travel=14864|fast=false
            5|41877|unread|lane=0.4748|travel=14891|fast=false
            5|42303|overtime|lane=0.3871|travel=14602|fast=false
            6|49244|deadline|lane=0.2374|travel=13636|fast=false
            6|49244|unread|lane=0.2054|travel=14138|fast=false
            6|49244|overtime|lane=0.5650|travel=14092|fast=false
            6|49796|deadline|lane=0.6275|travel=13992|fast=false
            6|49796|overtime|lane=0.1980|travel=14893|fast=false
            7|57246|alarm|lane=0.5523|travel=14246|fast=false
            7|57246|unread|lane=0.2102|travel=13986|fast=false
            7|57958|monday|lane=0.3196|travel=13963|fast=false
            7|57958|overtime|lane=0.3222|travel=16486|fast=false
            8|65228|deadline|lane=0.4918|travel=14335|fast=false
            8|65228|alarm|lane=0.5699|travel=15625|fast=false
            8|65963|deadline|lane=0.1779|travel=13781|fast=false
            8|66350|deadline|lane=0.7936|travel=14637|fast=false
            9|73330|deadline|lane=0.4582|travel=15204|fast=false
            9|73330|deadline|lane=0.7961|travel=14924|fast=false
            9|73752|overtime|lane=0.1662|travel=15687|fast=false
            9|73752|overtime|lane=0.4731|travel=13904|fast=false
            9|74389|deadline|lane=0.7180|travel=14574|fast=false
        """.trimIndent()
        assertEquals(expected, signature)
    }
}
