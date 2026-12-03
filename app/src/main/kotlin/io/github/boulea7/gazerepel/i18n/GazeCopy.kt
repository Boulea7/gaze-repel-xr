package io.github.boulea7.gazerepel.i18n

import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.TitleEvaluator

/**
 * All runtime in-Compose copy for Gaze Repel (SPEC §10). The app defaults to
 * Simplified Chinese ([LocaleTag.ZH]); the language toggle persists the choice
 * in Settings and every window recomposes instantly because [GazeStrings] is
 * read through the Compose state-held [io.github.boulea7.gazerepel.state.GameApp.settings].
 *
 * Keep English strings short enough for the 1120x680 / 960x720 spatial windows.
 * Parameterized copy uses lambdas. Android resource strings under `res/values*`
 * only cover the launcher label (`app_name`).
 */
data class GazeCopy(
    // Brand / home
    val brandWordmark: String,
    val brandLatin: String,
    val homeEyebrow: String,
    val homeTagline: String,
    val difficultySection: String,
    val difficultyNames: Map<Difficulty, String>,
    val difficultyDesc: Map<Difficulty, String>,
    val startButton: String,
    val hallButton: String,
    val settingsButton: String,
    val langToggleLabel: String,
    val howToTitle: String,
    val howToGaze: String,
    val howToPinch: String,
    val howToCombo: String,
    val readyStatus: String,
    val controllerFallbackHint: String,
    // Countdown / HUD
    val readyWord: String,
    val goBanner: String,
    val timeLabel: (mmss: String) -> String,
    val scoreLabel: String,
    val comboLabel: (combo: Int) -> String,
    val calmLabel: String,
    val energyLabel: String,
    val ultimateButton: String,
    val ultimateReady: String,
    val ultimateCharging: (energy: Int) -> String,
    val pauseDesc: String,
    val targetLabel: (typeName: String) -> String,
    val targetStateDesc: (typeName: String, chargePercent: Int) -> String,
    val gazeHint: String,
    // Milestones / feedback banners
    val milestone5: String,
    val milestone10: String,
    val milestoneGeneric: (combo: Int) -> String,
    // Pause
    val pauseTitle: String,
    val pauseHint: String,
    val resumeButton: String,
    val restartButton: String,
    val settingsEntry: String,
    val homeButton: String,
    // Settlement
    val settlementTitle: String,
    val endedTimeUp: String,
    val endedCalmDepleted: String,
    val newRecordBadge: String,
    val titleLabel: String,
    val statScore: String,
    val statRepelled: String,
    val statMaxCombo: String,
    val statPerfect: String,
    val statEscaped: String,
    val statDuration: String,
    val statUltimate: String,
    val newAchievementsTitle: String,
    val saveShareButton: String,
    val savingButton: String,
    val replayButton: String,
    val viewHallButton: String,
    val backHomeButton: String,
    val shareSavedToast: String,
    val shareFailedToast: String,
    val shareAchievementToast: (names: String) -> String,
    val settlementSaveFailedToast: String,
    val ultimateNoTargets: String,
    // Privacy / about
    val privacyEntry: String,
    val privacyTitle: String,
    val privacyBody: String,
    // Hall
    val hallTitle: String,
    val hallTabLeaderboard: String,
    val hallTabAchievements: String,
    val hallClose: String,
    val hallEmptyTitle: String,
    val hallEmptyBody: String,
    val hallEmptyCta: String,
    val hallErrorTitle: String,
    val hallErrorBody: String,
    val retryButton: String,
    val colRank: String,
    val colTitle: String,
    val colScore: String,
    val colRepelled: String,
    val colCombo: String,
    val colDate: String,
    val totalsRounds: String,
    val totalsRepelled: String,
    val totalsUltimates: String,
    val totalsShares: String,
    val achievementProgress: (unlocked: Int, total: Int) -> String,
    // Settings
    val settingsTitle: String,
    val settingsSubtitle: String,
    val setLanguage: String,
    val langOptionZh: String,
    val langOptionEn: String,
    val setDefaultDifficulty: String,
    val setReduceTransparency: String,
    val setReduceTransparencyDesc: String,
    val setFontScale: String,
    val fontStandard: String,
    val fontLarge: String,
    val fontExtraLarge: String,
    val setReducedMotion: String,
    val setReducedMotionDesc: String,
    val setSound: String,
    val setVolume: String,
    val setHaptics: String,
    val setHapticsDesc: String,
    val aboutTitle: String,
    val aboutBody: String,
    val settingsClose: String,
    val settingsBackHint: String,
    // Share card (bitmap)
    val shareBrand: String,
    val shareTagline: String,
    val shareTitleLabel: String,
    val shareFooter: String,
)

object GazeStrings {

    fun forLocale(locale: LocaleTag): GazeCopy = when (locale) {
        LocaleTag.ZH -> zh
        LocaleTag.EN -> en
    }

    /** Localized blob archetype name (SPEC §9). */
    fun blobName(type: BlobType, locale: LocaleTag): String = when (locale) {
        LocaleTag.ZH -> when (type) {
            BlobType.OVERTIME -> "加班团子"
            BlobType.UNREAD -> "未读消息团子"
            BlobType.DEADLINE -> "催更团子"
            BlobType.ALARM -> "闹钟团子"
            BlobType.MONDAY -> "周一例会团子"
        }
        LocaleTag.EN -> when (type) {
            BlobType.OVERTIME -> "Overtime Blob"
            BlobType.UNREAD -> "Unread Blob"
            BlobType.DEADLINE -> "Deadline Blob"
            BlobType.ALARM -> "Alarm Blob"
            BlobType.MONDAY -> "Monday Meeting Blob"
        }
    }

    /** Localized round title by [TitleEvaluator] id; unknown ids fall back to Zen. */
    fun titleText(titleId: String, locale: LocaleTag): String {
        val title = TitleEvaluator.BY_ID[titleId] ?: TitleEvaluator.ZEN
        return when (locale) {
            LocaleTag.ZH -> title.zh
            LocaleTag.EN -> title.en
        }
    }

    private val zh = GazeCopy(
        brandWordmark = "眼神退退退",
        brandLatin = "Gaze Repel",
        homeEyebrow = "眼手解压 · 一局 60–90 秒",
        homeTagline = "注视烦恼团子蓄力约 0.6 秒，捏合释放「退退退」把它弹飞。",
        difficultySection = "选择难度",
        difficultyNames = mapOf(
            Difficulty.EASY to "轻松",
            Difficulty.NORMAL to "标准",
            Difficulty.HARD to "挑战",
        ),
        difficultyDesc = mapOf(
            Difficulty.EASY to "60 秒 · 每波 3–4 只 · 漏接扣 10 精神",
            Difficulty.NORMAL to "75 秒 · 每波 4–5 只 · 漏接扣 15 精神",
            Difficulty.HARD to "90 秒 · 每波 5–7 只 · 含快速小只 · 扣 20",
        ),
        startButton = "开始一局",
        hallButton = "排行榜与成就",
        settingsButton = "设置",
        langToggleLabel = "English",
        howToTitle = "三步上手",
        howToGaze = "注视团子，光环约 0.6 秒填满",
        howToPinch = "捏合 / 扳机 / 空格，把它退飞",
        howToCombo = "视线连串成连击，满屏放大招清场",
        readyStatus = "就绪 · 注视团子即可开始",
        controllerFallbackHint = "没有眼动也能玩：手柄射线指向 + 扳机完整兜底",
        readyWord = "准备",
        goBanner = "退退退！",
        timeLabel = { t -> "剩余时间 $t" },
        scoreLabel = "分数",
        comboLabel = { n -> "连击 ×$n" },
        calmLabel = "精神",
        energyLabel = "大招能量",
        ultimateButton = "退！退！退！",
        ultimateReady = "大招就绪 · 点按或按 E",
        ultimateCharging = { e -> "大招能量 $e%" },
        pauseDesc = "暂停",
        targetLabel = { name -> "目标：$name" },
        targetStateDesc = { name, pct -> "$name，蓄力 $pct%" },
        gazeHint = "注视团子开始蓄力",
        milestone5 = "手感来了",
        milestone10 = "一串到底",
        milestoneGeneric = { n -> "连击 ×$n！" },
        pauseTitle = "已暂停",
        pauseHint = "游戏计时与帧循环已冻结",
        resumeButton = "继续",
        restartButton = "重新开始",
        settingsEntry = "设置",
        homeButton = "返回主菜单",
        settlementTitle = "本局结算",
        endedTimeUp = "时间到",
        endedCalmDepleted = "精神耗尽",
        newRecordBadge = "新纪录",
        titleLabel = "本局称号",
        statScore = "分数",
        statRepelled = "击退数",
        statMaxCombo = "最高连击",
        statPerfect = "满蓄完美",
        statEscaped = "漏接数",
        statDuration = "用时",
        statUltimate = "大招次数",
        newAchievementsTitle = "新解锁成就",
        saveShareButton = "保存分享图",
        savingButton = "保存中…",
        replayButton = "再来一局",
        viewHallButton = "查看排行榜",
        backHomeButton = "返回主页",
        shareSavedToast = "已保存到相册 Pictures/GazeRepel",
        shareFailedToast = "保存失败，请重试",
        shareAchievementToast = { names -> "分享图已保存，解锁新成就：$names" },
        settlementSaveFailedToast = "战绩保存失败，本局结算仍可查看",
        ultimateNoTargets = "暂无团子，等它们飘来再放大招",
        hallTitle = "排行榜与成就墙",
        hallTabLeaderboard = "排行榜",
        hallTabAchievements = "成就墙",
        hallClose = "关闭窗口",
        hallEmptyTitle = "还没有排行榜记录",
        hallEmptyBody = "完成一局后，这里会显示三档难度各自的 Top10、称号与日期。",
        hallEmptyCta = "关闭窗口，去开一局",
        hallErrorTitle = "本地数据读取失败",
        hallErrorBody = "损坏的存档已被隔离，应用以空数据启动；可重试加载。",
        retryButton = "重试",
        colRank = "名次",
        colTitle = "称号",
        colScore = "分数",
        colRepelled = "击退",
        colCombo = "连击",
        colDate = "日期",
        totalsRounds = "总局数",
        totalsRepelled = "累计击退",
        totalsUltimates = "累计大招",
        totalsShares = "分享图",
        achievementProgress = { unlocked, total -> "已解锁 $unlocked / $total" },
        settingsTitle = "设置",
        settingsSubtitle = "所有偏好仅保存在本机",
        setLanguage = "语言",
        langOptionZh = "简体中文",
        langOptionEn = "English",
        setDefaultDifficulty = "默认难度",
        setReduceTransparency = "降低透明度",
        setReduceTransparencyDesc = "玻璃表面切换为纯白实底，提升对比",
        setFontScale = "大字号",
        fontStandard = "标准",
        fontLarge = "大",
        fontExtraLarge = "特大",
        setReducedMotion = "减弱动态效果",
        setReducedMotionDesc = "关闭呼吸光、流光与拖尾粒子",
        setSound = "音效",
        setVolume = "音量",
        setHaptics = "触觉反馈",
        setHapticsDesc = "仅在满蓄、击退、漏接等刻意事件震动，悬停零震动",
        aboutTitle = "关于与素材许可",
        aboutBody = "眼神退退退 v0.1.0 · 纯离线、无网络权限。\n团子形象为原创矢量绘制；音效全部为 CC0，来源与许可见仓库 ASSET_CREDITS.md。",
        privacyEntry = "隐私政策",
        privacyTitle = "隐私政策（简版）",
        privacyBody = """
            眼神退退退是纯离线应用：
            · 不申请 INTERNET 网络权限，不发起任何网络请求；
            · 不收集姓名、手机号、位置等个人信息，无统计、广告或账号 SDK；
            · 排行榜与成就仅保存在应用私有目录 filesDir/gazerepel 的两个 JSON 文件；
            · 分享图仅经 MediaStore 写入系统相册 Pictures/GazeRepel，不联网上传；
            · PICO Spatial SDK 是头显平台运行时，不携带本应用的个人数据；
            · 卸载应用或清除应用数据即可删除全部本地记录；
            · 联系渠道：GitHub 仓库 Issues（github.com/Boulea7/gaze-repel-xr）。
            完整政策见仓库根目录 PRIVACY.md。
        """.trimIndent(),
        settingsClose = "关闭",
        settingsBackHint = "手柄 Y/B 或系统返回键可关闭本面板",
        shareBrand = "眼神退退退",
        shareTagline = "注视蓄力 · 捏合退退退",
        shareTitleLabel = "本局称号",
        shareFooter = "眼神退退退 Gaze Repel · 纯离线眼手小游戏",
    )

    private val en = GazeCopy(
        brandWordmark = "Gaze Repel",
        brandLatin = "眼神退退退",
        homeEyebrow = "Eye-hand chill · 60–90 s rounds",
        homeTagline = "Gaze at a worry blob to charge for ~0.6 s, then pinch to repel it.",
        difficultySection = "Difficulty",
        difficultyNames = mapOf(
            Difficulty.EASY to "Easy",
            Difficulty.NORMAL to "Normal",
            Difficulty.HARD to "Hard",
        ),
        difficultyDesc = mapOf(
            Difficulty.EASY to "60s · 3–4 per wave · -10 calm",
            Difficulty.NORMAL to "75s · 4–5 per wave · -15 calm",
            Difficulty.HARD to "90s · 5–7 per wave · fast small blobs · -20",
        ),
        startButton = "Start round",
        hallButton = "Leaderboard & Awards",
        settingsButton = "Settings",
        langToggleLabel = "中文",
        howToTitle = "How to play",
        howToGaze = "Gaze at a blob; the ring fills in ~0.6 s",
        howToPinch = "Pinch / trigger / Space to repel",
        howToCombo = "Chain gazes for combos; fill the ultimate to clear",
        readyStatus = "Ready · gaze at a blob to begin",
        controllerFallbackHint = "No eye tracking? Controller ray + trigger works fully",
        readyWord = "Ready",
        goBanner = "Repel!",
        timeLabel = { t -> "Time left $t" },
        scoreLabel = "Score",
        comboLabel = { n -> "Combo ×$n" },
        calmLabel = "Calm",
        energyLabel = "Ultimate energy",
        ultimateButton = "REPEL!",
        ultimateReady = "Ultimate ready · tap or press E",
        ultimateCharging = { e -> "Ultimate $e%" },
        pauseDesc = "Pause",
        targetLabel = { name -> "Target: $name" },
        targetStateDesc = { name, pct -> "$name, charge $pct percent" },
        gazeHint = "Gaze at a blob to charge",
        milestone5 = "In the Groove",
        milestone10 = "Chain Reaction",
        milestoneGeneric = { n -> "Combo ×$n!" },
        pauseTitle = "Paused",
        pauseHint = "Timer and simulation are frozen",
        resumeButton = "Resume",
        restartButton = "Restart",
        settingsEntry = "Settings",
        homeButton = "Back to menu",
        settlementTitle = "Round result",
        endedTimeUp = "Time's up",
        endedCalmDepleted = "Calm depleted",
        newRecordBadge = "New record",
        titleLabel = "Title",
        statScore = "Score",
        statRepelled = "Repelled",
        statMaxCombo = "Max combo",
        statPerfect = "Perfect charges",
        statEscaped = "Missed",
        statDuration = "Time",
        statUltimate = "Ultimates",
        newAchievementsTitle = "New achievements",
        saveShareButton = "Save share card",
        savingButton = "Saving…",
        replayButton = "Play again",
        viewHallButton = "Leaderboard",
        backHomeButton = "Main menu",
        shareSavedToast = "Saved to Gallery (Pictures/GazeRepel)",
        shareFailedToast = "Save failed, please try again",
        shareAchievementToast = { names -> "Share card saved — new achievement: $names" },
        settlementSaveFailedToast = "Could not save the record; the result is still shown",
        ultimateNoTargets = "No blobs yet — wait for the wave",
        hallTitle = "Leaderboard & Achievement Wall",
        hallTabLeaderboard = "Ranks",
        hallTabAchievements = "Awards",
        hallClose = "Close window",
        hallEmptyTitle = "No scores yet",
        hallEmptyBody = "Finish a round and the Top 10 for each difficulty, titles and dates appear here.",
        hallEmptyCta = "Close and play a round",
        hallErrorTitle = "Could not read local data",
        hallErrorBody = "Corrupt saves were quarantined and the app started empty. Retry loading.",
        retryButton = "Retry",
        colRank = "Rank",
        colTitle = "Title",
        colScore = "Score",
        colRepelled = "Repel",
        colCombo = "Combo",
        colDate = "Date",
        totalsRounds = "Rounds",
        totalsRepelled = "Total repels",
        totalsUltimates = "Ultimates",
        totalsShares = "Shares",
        achievementProgress = { unlocked, total -> "$unlocked / $total unlocked" },
        settingsTitle = "Settings",
        settingsSubtitle = "Preferences stay on this device",
        setLanguage = "Language",
        langOptionZh = "简体中文",
        langOptionEn = "English",
        setDefaultDifficulty = "Default difficulty",
        setReduceTransparency = "Reduce transparency",
        setReduceTransparencyDesc = "Render glass surfaces as solid white",
        setFontScale = "Text size",
        fontStandard = "Standard",
        fontLarge = "Large",
        fontExtraLarge = "Extra large",
        setReducedMotion = "Reduce motion",
        setReducedMotionDesc = "Disable breathing, sheen and trail particles",
        setSound = "Sound effects",
        setVolume = "Volume",
        setHaptics = "Haptics",
        setHapticsDesc = "Only deliberate events vibrate; hover is silent",
        aboutTitle = "About & credits",
        aboutBody = "Gaze Repel v0.1.0 · Fully offline, no network permission.\nBlob art is original vector drawing; all sounds are CC0 — see ASSET_CREDITS.md.",
        privacyEntry = "Privacy policy",
        privacyTitle = "Privacy policy (summary)",
        privacyBody = """
            Gaze Repel is fully offline:
            · No INTERNET permission and no network requests;
            · No personal data collection, analytics, ads or accounts;
            · Leaderboard and achievements live only in private filesDir/gazerepel JSON files;
            · Share cards are written to Gallery Pictures/GazeRepel via MediaStore, never uploaded;
            · The PICO Spatial SDK is the headset platform runtime;
            · Uninstall or clear app data to remove all local records;
            · Contact: GitHub Issues at github.com/Boulea7/gaze-repel-xr.
            Full policy: PRIVACY.md in the repository root.
        """.trimIndent(),
        settingsClose = "Close",
        settingsBackHint = "Controller Y/B or system back closes this panel",
        shareBrand = "Gaze Repel",
        shareTagline = "Gaze charge · pinch repel",
        shareTitleLabel = "Title",
        shareFooter = "Gaze Repel · offline eye-hand game",
    )
}
