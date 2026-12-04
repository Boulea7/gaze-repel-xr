package io.github.boulea7.gazerepel.core

import java.time.LocalDate

/**
 * Deterministic local-date "每日挑战" (Daily Challenge) seed source.
 *
 * The main-menu daily entry derives the round seed from the device's local
 * calendar date through a pure, stable hash of the ISO `yyyy-MM-dd` key with a
 * fixed domain salt. Because [WaveDirector] plans waves purely from
 * `(Difficulty, seed)` (see commit 1090d48 / [ChallengeCode]), every device on
 * the same date reconstructs the exact same wave schedule — same date → same
 * waves — with no network, server or account.
 *
 * The daily round uses the fixed [DAILY_DIFFICULTY] ([Difficulty.NORMAL]) so
 * the difficulty input is identical everywhere; the seed is mapped into the
 * same positive 32-bit range as [ChallengeCode.newSeed] (`1..Int.MAX_VALUE-1`)
 * and therefore also encodes into a shareable `GR-XXXX-XXXX` code.
 *
 * Best score per date is persisted in [Profile.dailyBest] keyed by [dateKey].
 * Everything here is pure Kotlin + `java.time` and covered by JVM tests.
 */
object DailyChallenge {

    /** Fixed difficulty shared by every device's daily plan. */
    val DAILY_DIFFICULTY: Difficulty = Difficulty.NORMAL

    /** Profile map key / canonical local date string: ISO `yyyy-MM-dd`. */
    fun dateKey(date: LocalDate): String = date.toString()

    /** Today's key using the JVM default time zone (the device local date). */
    fun todayKey(now: () -> LocalDate = { LocalDate.now() }): String = dateKey(now())

    /** Deterministic positive seed in `1..Int.MAX_VALUE - 1` for [date]. */
    fun seedForDate(date: LocalDate): Long = seedForKey(dateKey(date))

    /** Same seed as [seedForDate] for an ISO `yyyy-MM-dd` key. */
    fun seedForKey(key: String): Long {
        val hash = mixKey(DOMAIN_SALT + key)
        val positive = hash and Long.MAX_VALUE // clear the sign bit -> non-negative
        return 1L + positive % (Int.MAX_VALUE - 1L)
    }

    /**
     * FNV-1a 64-bit over the UTF-8 key followed by a SplitMix64-style
     * avalanche so consecutive dates (which differ in only a couple of bytes)
     * get unrelated seeds. Long arithmetic wraps modulo 2^64 on the JVM.
     */
    private fun mixKey(text: String): Long {
        var hash = FNV_OFFSET_BASIS
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            hash = hash xor (byte.toInt() and 0xFF).toLong()
            hash *= FNV_PRIME
        }
        hash = hash xor (hash ushr 30)
        hash *= MIX_MULTIPLIER_A
        hash = hash xor (hash ushr 27)
        hash *= MIX_MULTIPLIER_B
        hash = hash xor (hash ushr 31)
        return hash
    }

    private const val DOMAIN_SALT = "gaze-repel-daily-v1:"

    // FNV-1a 64-bit offset basis 0xcbf29ce484222325 (stored as signed Long).
    private const val FNV_OFFSET_BASIS: Long = -0x340D631B7BDDDCDBL

    // FNV-1a 64-bit prime 0x100000001b3.
    private const val FNV_PRIME: Long = 0x100000001B3L

    // SplitMix64 finalizer constants (unsigned hex stored as signed Long).
    private const val MIX_MULTIPLIER_A: Long = -0x40A7B892E31B1A47L // 0xBF58476D1CE4E5B9
    private const val MIX_MULTIPLIER_B: Long = -0x6B2FB644ECCEEE15L // 0x94D049BB133111EB
}
