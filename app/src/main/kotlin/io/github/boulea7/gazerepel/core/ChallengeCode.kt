package io.github.boulea7.gazerepel.core

import kotlin.random.Random

/**
 * Shareable same-seed challenge codes (candidate #1: 挑战码 / 同种子约战).
 *
 * The existing [WaveDirector] is fully deterministic from `(difficulty, seed)`:
 * a friend who enters the code reconstructs the exact 40-bit payload and starts
 * the identical wave schedule. The code is a compact, human-typable 8-character
 * string over a 32-symbol alphabet that removes the ambiguous `I/O/0/1`, grouped
 * as `GR-XXXX-XXXX` (`GR` = Gaze Repel).
 *
 * Wire layout (40 bits, MSB first, eight 5-bit alphabet indices):
 *  - bits 39..38: [Difficulty.ordinal] (0..2)
 *  - bits 37..6:  seed low 32 bits (`seed.toInt()` / unsigned round-trip)
 *  - bits 5..0:   6-bit checksum
 *
 * The checksum is a XOR fold of the seed's 6-bit chunks mixed with the
 * difficulty ordinal, so a single mistyped character or a tampered payload is
 * rejected by [parse] instead of starting a wrong wave. Everything here is pure
 * Kotlin (no Android/Compose dependencies) and covered by JVM unit tests.
 */
object ChallengeCode {

    const val PREFIX: String = "GR"

    /** 32 symbols: uppercase letters without I/O and digits without 0/1. */
    const val ALPHABET: String = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private const val CHECK_BITS = 6
    private const val CHECK_MASK = 0x3F
    private const val GROUP_BITS = 5
    private const val CODE_CHARS = 8

    /** A decoded challenge: the exact inputs [GameApp.startChallenge] needs. */
    data class Challenge(
        val difficulty: Difficulty,
        /** Positive Long holding the unsigned low-32-bit seed. */
        val seed: Long,
        /** Canonical `GR-XXXX-XXXX` code this challenge was decoded from. */
        val code: String,
    )

    /** Encodes `(difficulty, seed)` into the canonical `GR-XXXX-XXXX` code. */
    fun encode(difficulty: Difficulty, seed: Long): String {
        val s = seed.toInt()
        val check = checksum(s, difficulty.ordinal)
        val word = (difficulty.ordinal.toLong() shl 38) or
            ((s.toLong() and 0xFFFFFFFFL) shl CHECK_BITS) or
            check.toLong()

        val chars = CharArray(CODE_CHARS)
        for (i in 0 until CODE_CHARS) {
            val shift = 35 - i * GROUP_BITS
            val index = ((word ushr shift) and 0x1FL).toInt()
            chars[i] = ALPHABET[index]
        }
        val body = String(chars)
        return "$PREFIX-${body.substring(0, 4)}-${body.substring(4, 8)}"
    }

    /**
     * Parses a user-typed code. Tolerates surrounding whitespace, lowercase
     * letters, spaces/hyphens inside the body and an optional `GR` prefix.
     * Returns null for ANY malformed / unknown / checksum-invalid input and
     * never throws.
     */
    fun parse(raw: String): Challenge? {
        return try {
            val cleaned = raw.trim()
                .uppercase()
                .filter { it.isLetterOrDigit() }
            val body = if (cleaned.startsWith(PREFIX)) cleaned.removePrefix(PREFIX) else cleaned
            if (body.length != CODE_CHARS) return null
            if (body.any { it !in ALPHABET }) return null

            var word = 0L
            for (c in body) {
                val index = ALPHABET.indexOf(c)
                if (index < 0) return null
                word = (word shl GROUP_BITS) or index.toLong()
            }

            val ordinal = ((word ushr 38) and 0x3L).toInt()
            if (ordinal !in Difficulty.entries.indices) return null
            val difficulty = Difficulty.entries[ordinal]

            val check = (word and CHECK_MASK.toLong()).toInt()
            val seedUnsigned = (word ushr CHECK_BITS) and 0xFFFFFFFFL
            val seedInt = seedUnsigned.toInt()
            if (check != checksum(seedInt, ordinal)) return null

            Challenge(
                difficulty = difficulty,
                seed = seedUnsigned,
                code = encode(difficulty, seedUnsigned),
            )
        } catch (t: Throwable) {
            null
        }
    }

    /** The shareable code for a settled round (carries its deterministic seed). */
    fun codeFor(result: RoundResult): String = encode(result.difficulty, result.seed)

    /** A fresh random positive seed in `1..Int.MAX_VALUE-1` for a normal round. */
    fun newSeed(rng: Random = Random.Default): Long =
        rng.nextInt(1, Int.MAX_VALUE).toLong()

    private fun checksum(seedInt: Int, difficultyOrdinal: Int): Int =
        (seedInt xor
            (seedInt ushr 6) xor
            (seedInt ushr 12) xor
            (seedInt ushr 18) xor
            (seedInt ushr 24) xor
            difficultyOrdinal) and CHECK_MASK
}
