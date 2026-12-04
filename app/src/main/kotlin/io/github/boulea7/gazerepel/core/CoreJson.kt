package io.github.boulea7.gazerepel.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Hand-rolled JSON serialization for the two local files in SPEC §7:
 * `gazerepel/leaderboard.json` and `gazerepel/profile.json`.
 *
 * Uses the platform `org.json` on Android and the real `org.json:json` artifact
 * on the JVM unit-test classpath. Parsing is tolerant of missing optional fields
 * but throws [org.json.JSONException] on structurally invalid content; the file
 * store then quarantines the bad file and starts from empty data.
 */
object CoreJson {

    // ------------------------------------------------------------------
    // Leaderboard
    // ------------------------------------------------------------------

    fun encodeLeaderboard(board: Leaderboard): String {
        val root = JSONObject()
        root.put("version", board.version)
        val entries = JSONArray()
        for (e in board.entries) {
            entries.put(
                JSONObject()
                    .put("id", e.id)
                    .put("difficulty", e.difficulty.id)
                    .put("score", e.score)
                    .put("repelled", e.repelled)
                    .put("maxCombo", e.maxCombo)
                    .put("titleId", e.titleId)
                    .put("durationSec", e.durationSec)
                    .put("endedReason", e.endedReason)
                    .put("atEpochMs", e.atEpochMs),
            )
        }
        root.put("entries", entries)
        return root.toString()
    }

    fun decodeLeaderboard(text: String): Leaderboard {
        val root = JSONObject(text)
        val version = root.optInt("version", Leaderboard.LEADERBOARD_VERSION)
        val array = root.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<ScoreEntry>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            entries += ScoreEntry(
                id = o.optString("id", ""),
                difficulty = Difficulty.fromId(o.optString("difficulty", "")),
                score = o.optInt("score", 0),
                repelled = o.optInt("repelled", 0),
                maxCombo = o.optInt("maxCombo", 0),
                titleId = o.optString("titleId", ""),
                durationSec = o.optInt("durationSec", 0),
                endedReason = o.optString("endedReason", EndReason.TIME_UP.id),
                atEpochMs = o.optLong("atEpochMs", 0L),
            )
        }
        return Leaderboard(version = version, entries = entries)
    }

    // ------------------------------------------------------------------
    // Profile
    // ------------------------------------------------------------------

    fun encodeProfile(profile: Profile): String {
        val totals = profile.totals
        val totalsJson = JSONObject()
            .put("rounds", totals.rounds)
            .put("repelled", totals.repelled)
            .put("ultimates", totals.ultimates)
            .put("perfects", totals.perfects)
            .put("shares", totals.shares)
        val byDifficulty = JSONObject()
        for ((difficultyId, count) in totals.timeUpByDifficulty) {
            byDifficulty.put(difficultyId, count)
        }
        totalsJson.put("timeUpByDifficulty", byDifficulty)

        val achievements = JSONObject()
        for ((id, at) in profile.achievements) {
            achievements.put(id, at)
        }
        val titles = JSONArray()
        profile.titlesSeen.forEach { titles.put(it) }

        val dailyBest = JSONObject()
        for ((dateKey, best) in profile.dailyBest) {
            dailyBest.put(dateKey, best)
        }

        return JSONObject()
            .put("version", PROFILE_VERSION)
            .put("totals", totalsJson)
            .put("achievements", achievements)
            .put("titlesSeen", titles)
            .put("coachCompleted", profile.coachCompleted)
            .put("dailyBest", dailyBest)
            .toString()
    }

    fun decodeProfile(text: String): Profile {
        val root = JSONObject(text)
        val totalsJson = root.optJSONObject("totals") ?: JSONObject()
        val byDifficultyJson = totalsJson.optJSONObject("timeUpByDifficulty") ?: JSONObject()
        val timeUpByDifficulty = HashMap<String, Int>(byDifficultyJson.length())
        for (key in byDifficultyJson.keys()) {
            timeUpByDifficulty[key] = byDifficultyJson.optInt(key, 0)
        }

        val achievementsJson = root.optJSONObject("achievements") ?: JSONObject()
        val achievements = HashMap<String, Long>(achievementsJson.length())
        for (key in achievementsJson.keys()) {
            achievements[key] = achievementsJson.optLong(key, 0L)
        }

        val titlesArray = root.optJSONArray("titlesSeen") ?: JSONArray()
        val titles = ArrayList<String>(titlesArray.length())
        for (i in 0 until titlesArray.length()) {
            titles += titlesArray.optString(i, "")
        }

        val dailyBestJson = root.optJSONObject("dailyBest") ?: JSONObject()
        val dailyBest = HashMap<String, Int>(dailyBestJson.length())
        for (key in dailyBestJson.keys()) {
            dailyBest[key] = dailyBestJson.optInt(key, 0)
        }

        return Profile(
            totals = Totals(
                rounds = totalsJson.optInt("rounds", 0),
                repelled = totalsJson.optInt("repelled", 0),
                ultimates = totalsJson.optInt("ultimates", 0),
                perfects = totalsJson.optInt("perfects", 0),
                shares = totalsJson.optInt("shares", 0),
                timeUpByDifficulty = timeUpByDifficulty,
            ),
            achievements = achievements,
            titlesSeen = titles,
            coachCompleted = root.optBoolean("coachCompleted", false),
            dailyBest = dailyBest,
        )
    }

    const val PROFILE_VERSION = 1
}
