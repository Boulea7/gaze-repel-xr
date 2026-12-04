package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Contract tests for [ChallengeCode]: the 40-bit `GR-XXXX-XXXX` encoding is
 * a bijection over `(difficulty, low-32-bit seed)` with a checksum, tolerates
 * human typing variants, rejects tampered / malformed input, and the decoded
 * seed reproduces the exact deterministic [WaveDirector] plan.
 */
class ChallengeCodeTest {

    private val codeRegex = Regex("^GR-[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}$")

    private val fixedSeeds: List<Long> = listOf(
        0L,
        1L,
        Int.MAX_VALUE.toLong(),
        20261204L,
    )

    private fun seeds(): List<Long> =
        fixedSeeds + List(100) { ChallengeCode.newSeed(Random(0xC0FFEEL + it)) }

    @Test
    fun encodeParseRoundTripsForEveryDifficultyAndSeed() {
        for (difficulty in Difficulty.entries) {
            for (seed in seeds()) {
                val code = ChallengeCode.encode(difficulty, seed)
                assertTrue("code $code does not match canonical alphabet pattern", code.matches(codeRegex))

                val parsed = ChallengeCode.parse(code)
                assertNotNull("valid code failed to parse: $code", parsed)
                assertEquals(difficulty, parsed!!.difficulty)
                assertEquals("seed round-trip failed for $seed", seed, parsed.seed)
                assertEquals("canonical code should be reproduced", code, parsed.code)
            }
        }
    }

    @Test
    fun parseAcceptsLowercaseSpacesHyphensAndOptionalPrefix() {
        val code = ChallengeCode.encode(Difficulty.NORMAL, 20261204L)
        val body = code.removePrefix("GR-")

        val variants = listOf(
            code.lowercase(),                       // gr-7k2p-...
            code.replace("-", " "),                 // GR 7K2P 9XQM
            code.lowercase().replace("-", " "),     // gr 7k2p 9xqm
            body,                                   // no GR prefix, no dashes? body still has one dash
            body.replace("-", ""),                  // bare 8 chars
            "  $code  ",                            // surrounding whitespace
            "gr-$body".lowercase(),
        )
        for (variant in variants) {
            val parsed = ChallengeCode.parse(variant)
            assertNotNull("normalization variant should parse: '$variant'", parsed)
            assertEquals(Difficulty.NORMAL, parsed!!.difficulty)
            assertEquals(20261204L, parsed.seed)
        }
    }

    @Test
    fun parseRejectsCharactersOutsideAlphabet() {
        val code = ChallengeCode.encode(Difficulty.NORMAL, 20261204L)
        // 0 / 1 / I / O are deliberately excluded from the alphabet.
        for (badChar in listOf('0', '1', 'I', 'O')) {
            val tampered = code.replaceRange(3, 4, badChar.toString())
            assertNull("code containing '$badChar' must be rejected: $tampered", ChallengeCode.parse(tampered))
        }
        assertNull(ChallengeCode.parse("GR-0000-0000"))
        assertNull(ChallengeCode.parse("GR-IIII-OOOO"))
        assertNull(ChallengeCode.parse("GR-1111-1111"))
    }

    @Test
    fun parseRejectsWrongLengthAndGarbage() {
        assertNull(ChallengeCode.parse(""))
        assertNull(ChallengeCode.parse("GR"))
        assertNull(ChallengeCode.parse("GR-ABC"))
        assertNull(ChallengeCode.parse("GR-ABCD-EFG"))
        assertNull(ChallengeCode.parse("GR-ABCD-EFGH-IJKL"))
        assertNull(ChallengeCode.parse("ABCDEFGH"))
        assertNull(ChallengeCode.parse("not-a-code"))
        assertNull(ChallengeCode.parse("HELLO WORLD"))
        assertNull(ChallengeCode.parse("GR-7K2P-9X")) // 7 body chars
    }

    @Test
    fun parseRejectsChecksumMismatchAfterSingleCharTamper() {
        val code = ChallengeCode.encode(Difficulty.HARD, 20261204L)
        val alphabet = ChallengeCode.ALPHABET

        // Flip each of the 8 body positions to a different valid alphabet char.
        val bodyStart = code.indexOf('-') + 1 // first body group starts after "GR-"
        val bodyIndices = listOf(bodyStart, bodyStart + 1, bodyStart + 2, bodyStart + 3,
            bodyStart + 5, bodyStart + 6, bodyStart + 7, bodyStart + 8)
        for (pos in bodyIndices) {
            val original = code[pos]
            val replacement = alphabet.first { it != original }
            val tampered = code.substring(0, pos) + replacement + code.substring(pos + 1)
            assertNull("tampered code must fail checksum/difficulty: $tampered (pos $pos)",
                ChallengeCode.parse(tampered))
        }
    }

    @Test
    fun sameCodeReproducesExactWavePlanAndDifferentSeedDiffers() {
        val seed = 20261204L
        val code = ChallengeCode.encode(Difficulty.NORMAL, seed)
        val parsed = ChallengeCode.parse(code)!!

        val originalPlan = WaveDirector(Difficulty.NORMAL, seed).plan()
        val challengedPlan = WaveDirector(Difficulty.NORMAL, parsed.seed).plan()

        assertEquals("decoded seed must drive the identical WaveDirector plan", originalPlan, challengedPlan)
        assertTrue("plan should contain waves", originalPlan.isNotEmpty())

        val otherPlan = WaveDirector(Difficulty.NORMAL, seed + 1L).plan()
        assertNotEquals("a different seed must produce a different plan", originalPlan, otherPlan)
    }

    @Test
    fun sameSeedProducesDifferentCodesPerDifficultyAndParsesBack() {
        val seed = 987654321L
        val codes = Difficulty.entries.associateWith { ChallengeCode.encode(it, seed) }
        val distinct = codes.values.toSet()
        assertEquals("three difficulties must yield three distinct codes", 3, distinct.size)

        for (difficulty in Difficulty.entries) {
            val parsed = ChallengeCode.parse(codes[difficulty]!!)!!
            assertEquals(difficulty, parsed.difficulty)
            assertEquals(seed, parsed.seed)
        }
    }

    @Test
    fun codeForRoundResultCarriesEngineSeed() {
        val result = RoundResult(
            sessionId = "test-session",
            difficulty = Difficulty.HARD,
            stats = RoundStats(score = 100),
            titleId = TitleEvaluator.ZEN.id,
            achievedAtEpochMs = 1_700_000_000_000L,
            seed = 424242L,
        )
        val code = ChallengeCode.codeFor(result)
        assertTrue(code.matches(codeRegex))
        val parsed = ChallengeCode.parse(code)!!
        assertEquals(Difficulty.HARD, parsed.difficulty)
        assertEquals(424242L, parsed.seed)
    }
}
