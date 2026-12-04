package io.github.boulea7.gazerepel.i18n

import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.LocaleTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the onboarding-review copy rewrite (work package 3): the reviewed
 * zh/en guidance must land in [GazeCopy] with the exact wording, the placeholder
 * code must be the verified `GR-JBGW-WXKQ` (seed 20261204 / NORMAL, matching
 * the committed share-card frame), and no user-visible String may carry the old
 * internal seed/frame-loop vocabulary or the invalid `GR-7K2P-9XQM` example.
 *
 * The `GR-7K2P-9X` malformed-input case stays covered by
 * `ChallengeStartTest.invalidCodeReturnsNullAndLeavesNoSession`.
 */
class GazeCopyStringsTest {

    private val zh = GazeStrings.forLocale(LocaleTag.ZH)
    private val en = GazeStrings.forLocale(LocaleTag.EN)

    @Test
    fun reviewedChineseKeyValues() {
        assertEquals("眼手解压 · 每局 60–90 秒", zh.homeEyebrow)
        assertEquals(
            "盯住烦恼团子约 0.6 秒填满蓄力环，捏合或扣扳机，把它「退退退」弹飞。",
            zh.homeTagline,
        )
        assertEquals("硬核", zh.difficultyNames[Difficulty.HARD])
        assertEquals("轻松", zh.difficultyNames[Difficulty.EASY])
        assertEquals("标准", zh.difficultyNames[Difficulty.NORMAL])
        assertEquals(
            "60 秒 · 每波 3–4 只 · 漏接扣 10 精神，精神耗尽即结束",
            zh.difficultyDesc[Difficulty.EASY],
        )
        assertEquals(
            "75 秒 · 每波 4–5 只 · 漏接扣 15 精神，精神耗尽即结束",
            zh.difficultyDesc[Difficulty.NORMAL],
        )
        assertEquals(
            "90 秒 · 每波 5–7 只，含快速小团子 · 漏接扣 20 精神，精神耗尽即结束",
            zh.difficultyDesc[Difficulty.HARD],
        )
        assertEquals("盯住团子，蓄力环约 0.6 秒填满", zh.howToGaze)
        assertEquals("捏合或扣扳机，把团子弹飞", zh.howToPinch)
        assertEquals("连击攒能量，能量满放大招清场", zh.howToCombo)
        assertEquals(
            "没有眼动也能玩：手柄射线指向团子即可蓄力、扣扳机击退；键盘用空格击退、E 放大招。",
            zh.controllerFallbackHint,
        )
        assertEquals("就绪 · 选好难度，点「开始一局」", zh.readyStatus)
        assertEquals("游戏已暂停，计时和团子都停住了", zh.pauseHint)
        assertEquals("退！退！退！", zh.ultimateButton)
        assertEquals(
            "2026-12-04 · 今日固定标准难度，人人同一波",
            zh.dailyEntryNoBest("2026-12-04"),
        )
        assertEquals("输入好友结算卡上的挑战码，重开同一波团子", zh.challengeEntryBody)
        assertEquals("例如 GR-JBGW-WXKQ", zh.challengeInputHint)
        assertEquals("开始同一波挑战", zh.challengeStart)
        assertEquals("挑战码无效，请核对格式 GR-XXXX-XXXX 后重试", zh.challengeInvalid)
        assertEquals("把这串码发给朋友，TA 输入后就能开同一波", zh.challengeCodeHint)
        assertEquals(
            "码在朋友的结算卡或分享图上，格式 GR-XXXX-XXXX；不区分大小写，可直接粘贴。",
            zh.challengeDialogHelp,
        )
        assertEquals(
            "用视线或手柄射线对准团子；蓄力环填满后，捏合、扣扳机或按空格把它弹飞",
            zh.coachLockBody,
        )
        assertEquals("现在捏合 / 扣扳机 / 按空格，把团子「退退退」！", zh.coachFullBody)
        assertEquals(
            "对准 → 蓄力 → 弹飞；连续击退叠连击，能量满后放大招清场",
            zh.coachSuccessBody,
        )
        // The six coach titles and dismiss label are unchanged by the rewrite.
        assertEquals("盯住团子", zh.coachLockTitle)
        assertEquals("蓄力已满！", zh.coachFullTitle)
        assertEquals("漂亮，就是这样！", zh.coachSuccessTitle)
        assertEquals("知道了", zh.coachDismiss)
    }

    @Test
    fun reviewedEnglishKeyValues() {
        assertEquals("Eye-hand chill · 60–90 s rounds", en.homeEyebrow)
        assertEquals(
            "Hold your gaze on a worry blob for ~0.6 s to fill the charge ring, then pinch or pull the trigger to repel it.",
            en.homeTagline,
        )
        assertEquals("Hard", en.difficultyNames[Difficulty.HARD])
        assertEquals(
            "60s · 3–4 blobs per wave · a miss costs 10 calm; at 0 calm the round ends",
            en.difficultyDesc[Difficulty.EASY],
        )
        assertEquals(
            "75s · 4–5 blobs per wave · a miss costs 15 calm; at 0 calm the round ends",
            en.difficultyDesc[Difficulty.NORMAL],
        )
        assertEquals(
            "90s · 5–7 blobs per wave, including fast small ones · a miss costs 20 calm; at 0 calm the round ends",
            en.difficultyDesc[Difficulty.HARD],
        )
        assertEquals("Gaze at a blob; ring fills in 0.6 s", en.howToGaze)
        assertEquals("Pinch or pull trigger to repel", en.howToPinch)
        assertEquals("Chain combos; fill energy to ult", en.howToCombo)
        assertEquals(
            "No eye tracking? Aim the controller ray at a blob to charge, pull the trigger to repel; keyboard works too (Space repels, E fires the ultimate).",
            en.controllerFallbackHint,
        )
        assertEquals("Ready · pick a difficulty and press Start round", en.readyStatus)
        assertEquals("Paused — the timer and the blobs are frozen", en.pauseHint)
        // Renamed from REPEL! to avoid colliding with the ordinary repel action.
        assertEquals("ULTIMATE!", en.ultimateButton)
        assertEquals(
            "2026-12-04 · Standard difficulty today, same waves for everyone",
            en.dailyEntryNoBest("2026-12-04"),
        )
        assertEquals(
            "Enter a friend's code from their result card to replay the same waves",
            en.challengeEntryBody,
        )
        assertEquals("e.g. GR-JBGW-WXKQ", en.challengeInputHint)
        assertEquals("Start same waves", en.challengeStart)
        assertEquals("Invalid code — check the format GR-XXXX-XXXX and try again", en.challengeInvalid)
        assertEquals(
            "Send this code to a friend — they can replay the exact same waves",
            en.challengeCodeHint,
        )
        assertEquals(
            "Find the code on a friend's result card or share image, format GR-XXXX-XXXX. Case-insensitive; paste works.",
            en.challengeDialogHelp,
        )
        assertEquals(
            "Aim with your gaze or controller ray at a blob; when the ring is full, pinch, pull the trigger, or press Space to repel it.",
            en.coachLockBody,
        )
        assertEquals("Pinch, pull the trigger, or press Space now — repel it!", en.coachFullBody)
        assertEquals(
            "Aim → charge → repel. Chain hits into combos; when ultimate energy is full, clear the field.",
            en.coachSuccessBody,
        )
        assertEquals("Keep gazing", en.coachLockTitle)
        assertEquals("Charge full!", en.coachFullTitle)
        assertEquals("Nice, that's it!", en.coachSuccessTitle)
        assertEquals("Got it", en.coachDismiss)
    }

    @Test
    fun dialogHelpIsNonEmptyInBothLocales() {
        assertTrue(zh.challengeDialogHelp.isNotBlank())
        assertTrue(en.challengeDialogHelp.isNotBlank())
        assertTrue(zh.challengeDialogHelp.contains("GR-XXXX-XXXX"))
        assertTrue(en.challengeDialogHelp.contains("GR-XXXX-XXXX"))
    }

    @Test
    fun placeholderCodeIsTheVerifiedNormalCode() {
        assertTrue(zh.challengeInputHint.contains("GR-JBGW-WXKQ"))
        assertTrue(en.challengeInputHint.contains("GR-JBGW-WXKQ"))
        val challenge = ChallengeCode.parse("GR-JBGW-WXKQ")
        assertNotNull("GR-JBGW-WXKQ must parse as a valid challenge code", challenge)
        assertEquals(Difficulty.NORMAL, challenge!!.difficulty)
        // The code round-trips to its canonical grouped form.
        assertEquals("GR-JBGW-WXKQ", challenge.code)
        // The old illustrative code must remain invalid (it was never a real
        // checksum-valid payload); the malformed short case is tested separately.
        assertNull(ChallengeCode.parse("GR-7K2P-9XQM"))
    }

    @Test
    fun noUserVisibleStringCarriesInternalSeedOrFrameLoopVocabulary() {
        val forbidden = listOf("种子", "帧循环", "7K2P", "same-seed", "Same seed")
        listOf(LocaleTag.ZH to zh, LocaleTag.EN to en).forEach { (locale, copy) ->
            stringFields(copy).forEach { (fieldName, value) ->
                forbidden.forEach { term ->
                    assertTrue(
                        "${locale.id}.$fieldName contains forbidden internal term '$term': $value",
                        !value.contains(term),
                    )
                }
            }
        }
    }

    /** Reflects every `String` property value of a [GazeCopy] instance. */
    private fun stringFields(copy: GazeCopy): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        copy.javaClass.declaredFields.forEach { field ->
            if (field.type == String::class.java) {
                field.isAccessible = true
                val value = field.get(copy) as? String
                if (value != null) result += field.name to value
            }
        }
        return result
    }
}
