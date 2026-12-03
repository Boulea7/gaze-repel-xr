package io.github.boulea7.gazerepel.core

/**
 * The 12 local achievements (SPEC §4.4 / §7). Evaluation is centralized here;
 * [GameRepository] applies the returned satisfied-id set against the persisted
 * profile and stamps unlock timestamps.
 */
object Achievements {

    val FIRST_REPEL = AchievementDef(
        id = "first_repel",
        zh = "初次退退退",
        en = "First Repel",
        zhDesc = "击退第一只烦恼团子",
        enDesc = "Repel your first worry blob",
    )
    val REPEL_100 = AchievementDef(
        id = "repel_100",
        zh = "百团大战",
        en = "Hundred Repels",
        zhDesc = "累计击退 100 只烦恼团子",
        enDesc = "Repel 100 worry blobs in total",
    )
    val REPEL_500 = AchievementDef(
        id = "repel_500",
        zh = "退退退宗师",
        en = "Repel Grandmaster",
        zhDesc = "累计击退 500 只烦恼团子",
        enDesc = "Repel 500 worry blobs in total",
    )
    val COMBO_5 = AchievementDef(
        id = "combo_5",
        zh = "手感来了",
        en = "In the Groove",
        zhDesc = "单局最高连击达到 5",
        enDesc = "Reach a 5-hit combo in one round",
    )
    val COMBO_10 = AchievementDef(
        id = "combo_10",
        zh = "一串到底",
        en = "Chain Reaction",
        zhDesc = "单局最高连击达到 10",
        enDesc = "Reach a 10-hit combo in one round",
    )
    val COMBO_20 = AchievementDef(
        id = "combo_20",
        zh = "连击之神",
        en = "Combo Deity",
        zhDesc = "单局最高连击达到 20",
        enDesc = "Reach a 20-hit combo in one round",
    )
    val PERFECT_10 = AchievementDef(
        id = "perfect_10",
        zh = "完美蓄力",
        en = "Perfect Charge",
        zhDesc = "单局满蓄击退至少 10 次",
        enDesc = "Land 10 fully charged repels in one round",
    )
    val FIRST_ULTIMATE = AchievementDef(
        id = "first_ultimate",
        zh = "大招初体验",
        en = "Big Move",
        zhDesc = "首次释放「退！退！退！」清屏大招",
        enDesc = "Release the screen-clearing ultimate once",
    )
    val ULTIMATE_3 = AchievementDef(
        id = "ultimate_3",
        zh = "清屏专家",
        en = "Clear Expert",
        zhDesc = "累计释放大招 3 次",
        enDesc = "Release ultimates 3 times in total",
    )
    val ALL_DIFFICULTIES = AchievementDef(
        id = "all_difficulties",
        zh = "三档通关",
        en = "All Tiers",
        zhDesc = "在轻松 / 标准 / 挑战各完成一局（时间到）",
        enDesc = "Finish a TIME_UP round on Easy, Normal and Hard",
    )
    val FIRST_SHARE = AchievementDef(
        id = "first_share",
        zh = "分享好心情",
        en = "Share the Good Mood",
        zhDesc = "保存第一张分享图到相册",
        enDesc = "Save your first share card to the gallery",
    )
    val MENTALLY_WELL = AchievementDef(
        id = "mentally_well",
        zh = "精神状态良好",
        en = "Mentally Well",
        zhDesc = "获得「精神状态良好」称号",
        enDesc = "Earn the \"Mentally Well\" title",
    )

    /** Exactly the 12 spec achievements, in wall display order. */
    val ALL: List<AchievementDef> = listOf(
        FIRST_REPEL,
        REPEL_100,
        REPEL_500,
        COMBO_5,
        COMBO_10,
        COMBO_20,
        PERFECT_10,
        FIRST_ULTIMATE,
        ULTIMATE_3,
        ALL_DIFFICULTIES,
        FIRST_SHARE,
        MENTALLY_WELL,
    )

    val BY_ID: Map<String, AchievementDef> = ALL.associateBy { it.id }

    /** Events that can move achievement progress. [profile] must already reflect the event's effects. */
    sealed interface Event {
        /** A round was recorded; profile totals/titles already include [result]. */
        data class RoundFinished(val result: RoundResult) : Event

        /** A share card was saved; profile.totals.shares already incremented. */
        data object ShareSaved : Event
    }

    /**
     * Returns the ids of every achievement whose condition is satisfied by the
     * given (already-updated) profile and event. The repository diffs this
     * against previously unlocked ids to find newly earned achievements.
     */
    fun satisfied(profile: Profile, event: Event): Set<String> {
        val t = profile.totals
        val out = HashSet<String>()

        if (t.repelled >= 1) out += FIRST_REPEL.id
        if (t.repelled >= 100) out += REPEL_100.id
        if (t.repelled >= 500) out += REPEL_500.id
        if (t.ultimates >= 1) out += FIRST_ULTIMATE.id
        if (t.ultimates >= 3) out += ULTIMATE_3.id
        if (t.shares >= 1) out += FIRST_SHARE.id

        if (Difficulty.entries.all { (t.timeUpByDifficulty[it.id] ?: 0) > 0 }) {
            out += ALL_DIFFICULTIES.id
        }

        if (profile.titlesSeen.contains(TitleEvaluator.MENTALLY_WELL.id)) {
            out += MENTALLY_WELL.id
        }

        if (event is Event.RoundFinished) {
            val s = event.result.stats
            if (s.maxCombo >= 5) out += COMBO_5.id
            if (s.maxCombo >= 10) out += COMBO_10.id
            if (s.maxCombo >= 20) out += COMBO_20.id
            if (s.perfectCount >= 10) out += PERFECT_10.id
        }

        return out
    }
}
