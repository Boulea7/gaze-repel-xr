package io.github.boulea7.gazerepel.core

/** A bilingual round title (称号) from SPEC §4.4. */
data class Title(val id: String, val zh: String, val en: String)

/** Inputs for title evaluation: round stats plus per-type repel counts the stats model omits. */
data class TitleContext(
    val stats: RoundStats,
    val overtimeRepelled: Int = 0,
    val unreadRepelled: Int = 0,
)

/**
 * Evaluates the round title by the exact priority order in SPEC §4.4
 * (first matching rule wins). Every round must produce a title: a TIME_UP round
 * that matches none of the conditional rules falls back to [ZEN], the lowest
 * priority time-up title. A CALM_DEPLETED round always matches [WORRIES_CLOSE].
 */
object TitleEvaluator {

    val WORRIES_CLOSE = Title("worries_close", "烦恼贴脸了", "Worries Got Too Close")
    val COMBO_GOD = Title("combo_god", "连击之神", "Combo Deity")
    val REPEL_MASTER = Title("repel_master", "退退退大师", "Repel Master")
    val OVERTIME_NEMESIS = Title("overtime_nemesis", "加班克星", "Overtime Nemesis")
    val DND = Title("dnd", "消息免打扰", "Do Not Disturb")
    val VACUUM = Title("vacuum", "烦恼清空机", "Worry Vacuum")
    val MENTALLY_WELL = Title("mentally_well", "精神状态良好", "Mentally Well")
    val ZEN = Title("zen", "佛系退散", "Zen Repeller")

    /** All eight titles in spec priority order (useful for i18n / tests). */
    val ALL: List<Title> = listOf(
        WORRIES_CLOSE,
        COMBO_GOD,
        REPEL_MASTER,
        OVERTIME_NEMESIS,
        DND,
        VACUUM,
        MENTALLY_WELL,
        ZEN,
    )

    val BY_ID: Map<String, Title> = ALL.associateBy { it.id }

    /** Returns the first matching title, or the [ZEN] fallback; never null. */
    fun evaluate(context: TitleContext): Title {
        val s = context.stats
        return when {
            // 1. Calm depleted — the worries reached the user.
            s.endedReason == EndReason.CALM_DEPLETED -> WORRIES_CLOSE

            // 2. Peak combo >= 20.
            s.maxCombo >= 20 -> COMBO_GOD

            // 3. 40+ repels or a 15+ combo chain.
            s.repelled >= 40 || s.maxCombo >= 15 -> REPEL_MASTER

            // 4. 12+ overtime blobs repelled.
            context.overtimeRepelled >= 12 -> OVERTIME_NEMESIS

            // 5. 12+ unread-message blobs repelled.
            context.unreadRepelled >= 12 -> DND

            // 6. Two+ ultimates and 30+ repels.
            s.ultimateCount >= 2 && s.repelled >= 30 -> VACUUM

            // 7. Time up with at least 70 calm remaining.
            s.endedReason == EndReason.TIME_UP && s.calm >= 70 -> MENTALLY_WELL

            // 8. Time up with fewer than 10 repels — and the guaranteed fallback
            //    for any TIME_UP round not covered by a higher-priority rule.
            else -> ZEN
        }
    }

    /** Convenience overload used by the engine. */
    fun evaluate(
        stats: RoundStats,
        overtimeRepelled: Int = 0,
        unreadRepelled: Int = 0,
    ): Title = evaluate(TitleContext(stats, overtimeRepelled, unreadRepelled))
}
