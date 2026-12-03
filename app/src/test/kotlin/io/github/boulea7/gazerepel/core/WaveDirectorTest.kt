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
            Difficulty.EASY to 4,   // starts 1.2 / 17.2 / 33.2 / 49.2 s
            Difficulty.NORMAL to 7, // 1.2 + 12k, k=0..6 (last 73.2 s)
            Difficulty.HARD to 10,  // 1.2 + 9k,  k=0..9 (last 82.2 s)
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
     * NORMAL / seed 42 (33 blobs across 7 waves) so any deliberate tuning of the
     * wave algorithm updates this fixture explicitly. Timings were reviewed
     * against the SPEC §4.1 table: wave starts at 1200 + 12000*w ms plus the
     * 2–3 sub-group delays, counts are 4–5 per wave, travel times sit around
     * the 10 s Normal baseline with ±10% variation.
     */
    @Test
    fun normalSeed42PinnedSnapshot() {
        val plan = WaveDirector(Difficulty.NORMAL, 42L).plan()
        val signature = plan.joinToString("\n") {
            "${it.wave}|${it.spawnAtMs}|${it.type.id}|lane=${String.format(Locale.US, "%.4f", it.laneX)}|travel=${it.travelMs}|fast=${it.fastVariant}"
        }
        val expected = """
            0|1241|unread|lane=0.2350|travel=10955|fast=false
            0|1241|monday|lane=0.6740|travel=10885|fast=false
            0|1792|monday|lane=0.1686|travel=10345|fast=false
            0|1792|monday|lane=0.2062|travel=9383|fast=false
            1|13390|overtime|lane=0.4879|travel=10398|fast=false
            1|13390|overtime|lane=0.1326|travel=10815|fast=false
            1|13390|overtime|lane=0.7115|travel=9282|fast=false
            1|13961|unread|lane=0.3146|travel=9910|fast=false
            1|13961|deadline|lane=0.1374|travel=9834|fast=false
            2|25240|unread|lane=0.8288|travel=9414|fast=false
            2|25240|monday|lane=0.2833|travel=10299|fast=false
            2|25876|alarm|lane=0.7810|travel=9778|fast=false
            2|25876|monday|lane=0.5309|travel=10609|fast=false
            2|26321|deadline|lane=0.2666|travel=10909|fast=false
            3|37378|deadline|lane=0.2774|travel=9095|fast=false
            3|37378|alarm|lane=0.2038|travel=9300|fast=false
            3|37809|overtime|lane=0.6541|travel=10675|fast=false
            3|37809|alarm|lane=0.6175|travel=10932|fast=false
            3|38435|unread|lane=0.6983|travel=10247|fast=false
            4|49371|deadline|lane=0.3681|travel=10485|fast=false
            4|49371|alarm|lane=0.4908|travel=10490|fast=false
            4|49815|monday|lane=0.2664|travel=9582|fast=false
            4|49815|unread|lane=0.1499|travel=10813|fast=false
            4|50459|overtime|lane=0.4970|travel=10561|fast=false
            5|61270|deadline|lane=0.6453|travel=9512|fast=false
            5|61270|unread|lane=0.4371|travel=9909|fast=false
            5|61877|unread|lane=0.4748|travel=9927|fast=false
            5|62303|overtime|lane=0.3871|travel=9734|fast=false
            6|73244|deadline|lane=0.2374|travel=9090|fast=false
            6|73244|unread|lane=0.2054|travel=9425|fast=false
            6|73244|overtime|lane=0.5650|travel=9394|fast=false
            6|73796|deadline|lane=0.6275|travel=9328|fast=false
            6|73796|overtime|lane=0.1980|travel=9929|fast=false
        """.trimIndent()
        assertEquals(expected, signature)
    }
}
