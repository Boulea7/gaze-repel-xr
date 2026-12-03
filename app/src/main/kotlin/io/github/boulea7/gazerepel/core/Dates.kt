package io.github.boulea7.gazerepel.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.EnumMap
import java.util.Locale

/**
 * Local-date helpers for leaderboard rows and the Hall date column.
 *
 * Timestamps are epoch millis (UTC); display grouping uses the device zone by
 * default but tests pass an explicit zone to pin cross-midnight behaviour.
 */
object GameDates {
    private val DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    /** `yyyy-MM-dd` local date key for [epochMs] in [zone]. */
    fun dateKey(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(DATE_FORMAT)

    /** Short display date (same ISO form for now; the UI may localize further). */
    fun formatDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dateKey(epochMs, zone)

    /** True when two epoch millis fall on the same local calendar day in [zone]. */
    fun isSameLocalDay(
        firstEpochMs: Long,
        secondEpochMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean = dateKey(firstEpochMs, zone) == dateKey(secondEpochMs, zone)
}

/** Lifetime statistics aggregation over recorded rounds. */
object Statistics {
    /** Aggregates round results into cumulative [Totals]. */
    fun aggregateTotals(results: List<RoundResult>): Totals {
        var rounds = 0
        var repelled = 0
        var ultimates = 0
        var perfects = 0
        val timeUpByDifficulty = EnumMap<Difficulty, Int>(Difficulty::class.java)

        for (result in results) {
            rounds += 1
            repelled += result.stats.repelled
            ultimates += result.stats.ultimateCount
            perfects += result.stats.perfectCount
            if (result.stats.endedReason == EndReason.TIME_UP) {
                timeUpByDifficulty[result.difficulty] =
                    (timeUpByDifficulty[result.difficulty] ?: 0) + 1
            }
        }
        return Totals(
            rounds = rounds,
            repelled = repelled,
            ultimates = ultimates,
            perfects = perfects,
            shares = 0,
            timeUpByDifficulty = timeUpByDifficulty.entries.associate { (d, n) -> d.id to n },
        )
    }
}
