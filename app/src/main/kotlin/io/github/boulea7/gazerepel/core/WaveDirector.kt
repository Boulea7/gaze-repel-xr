package io.github.boulea7.gazerepel.core

import kotlin.random.Random

/**
 * One pre-computed blob spawn instruction produced by [WaveDirector].
 *
 * Times are relative to the moment the round enters PLAYING (countdown finished).
 * The engine queues these and gates actual spawns by the on-screen cap.
 */
data class PlannedBlob(
    val spawnAtMs: Long,
    val type: BlobType,
    val wave: Int,
    val laneX: Float,
    val speed: Float,
    val wobblePhase: Float,
    val travelMs: Long,
    val fastVariant: Boolean,
)

/**
 * Deterministic wave planner (SPEC §4.1).
 *
 * The seed is `roundSeed + difficulty` (the engine passes `seed` already mixed
 * with the difficulty id), so the same seed + difficulty always yields the exact
 * same schedule — required for reproducible unit tests and the stability script.
 *
 * Each wave contains the difficulty's blob count and is split into 2–3 delayed
 * sub-groups so blobs appear in small clusters from the far vanishing point.
 */
class WaveDirector(
    private val difficulty: Difficulty,
    seed: Long,
) {
    private val rng: Random = Random(seed)

    /** Builds the full spawn schedule for the round. */
    fun plan(): List<PlannedBlob> {
        val result = ArrayList<PlannedBlob>(64)
        var waveIndex = 0
        var waveStart = GameRules.FIRST_WAVE_DELAY_MS
        while (waveStart <= difficulty.durationMs) {
            result += planWave(waveIndex, waveStart)
            waveIndex += 1
            waveStart += difficulty.waveIntervalMs
        }
        return result.sortedBy { it.spawnAtMs }
    }

    private fun planWave(wave: Int, waveStartMs: Long): List<PlannedBlob> {
        val count = difficulty.blobCountMin +
            rng.nextInt(difficulty.blobCountMax - difficulty.blobCountMin + 1)
        val groupCount = 2 + rng.nextInt(2) // 2 or 3 delayed groups
        val groupDelayMs = IntArray(groupCount) { g ->
            g * 550 + rng.nextInt(220)
        }

        val blobs = ArrayList<PlannedBlob>(count)
        for (j in 0 until count) {
            val group = j % groupCount
            val spawnAt = waveStartMs + groupDelayMs[group]
            val type = BlobType.entries[rng.nextInt(BlobType.entries.size)]
            val laneX = 0.12f + rng.nextFloat() * 0.76f
            val wobblePhase = rng.nextFloat() * (2f * Math.PI.toFloat())

            val fastVariant = difficulty == Difficulty.HARD && rng.nextFloat() < FAST_VARIANT_CHANCE
            val speedMultiplier = difficulty.speedFactor *
                if (fastVariant) GameRules.FAST_VARIANT_SPEED_FACTOR else 1f
            val variation = 0.9f + rng.nextFloat() * 0.2f // ±10% travel variation
            val travelMs = (GameRules.BASE_TRAVEL_MS * variation / speedMultiplier)
                .toLong()
                .let { base ->
                    if (fastVariant) (base * GameRules.FAST_VARIANT_TRAVEL_FACTOR).toLong()
                    else base
                }

            blobs += PlannedBlob(
                spawnAtMs = spawnAt,
                type = type,
                wave = wave,
                laneX = laneX,
                speed = speedMultiplier,
                wobblePhase = wobblePhase,
                travelMs = travelMs.coerceAtLeast(1_500L),
                fastVariant = fastVariant,
            )
        }
        return blobs
    }

    private companion object {
        /** Chance for a Hard-wave blob to be the quick small variant. */
        const val FAST_VARIANT_CHANCE = 0.25f
    }
}
