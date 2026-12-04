package io.github.boulea7.gazerepel.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.GameDates
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.tokens.GazeTokens
import kotlin.math.max

/**
 * Renders the 1080x1350 share card (SPEC §4.3 step 13 / §7) with
 * `android.graphics.Canvas`: warm white glass ground, the round title and stats,
 * and a row of original macaron worry blobs. The card contains NO personal
 * information — only game data, the bilingual brand and a date.
 *
 * The drawing language mirrors the Compose `BlobArt` (same palette and face
 * grammar); this renderer stays framework-free so it can run on an IO dispatcher
 * and produce a PNG without a Compose view.
 */
object ShareCardRenderer {

    const val WIDTH = 1080
    const val HEIGHT = 1350

    /**
     * Daily-challenge context printed on the share card: the local date key
     * (`yyyy-MM-dd`) and the persisted best score for that date. Null for
     * normal / challenge-code rounds.
     */
    data class DailyCardInfo(val dateKey: String, val bestScore: Int)

    fun render(
        result: RoundResult,
        locale: LocaleTag,
        isNewRecord: Boolean = false,
        daily: DailyCardInfo? = null,
    ): Bitmap {
        val copy = GazeStrings.forLocale(locale)
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawBackground(canvas)
        drawDecorations(canvas)
        drawHeader(canvas, copy.brandWordmark, copy.brandLatin)
        drawTitleBlock(canvas, result, locale, copy, isNewRecord, daily)
        drawStatsPanel(canvas, result, locale, copy)
        drawBlobRow(canvas)
        drawFooter(canvas, copy.shareTagline, copy.shareFooter)
        return bitmap
    }

    // ------------------------------------------------------------------
    // Background / decoration
    // ------------------------------------------------------------------

    private fun drawBackground(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                intArrayOf(
                    GazeTokens.PaperBright.toArgb(),
                    ColorArgb(0xFFF7F4FB),
                    ColorArgb(0xFFEFEAF7),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
    }

    private fun drawDecorations(canvas: Canvas) {
        softCircle(canvas, 980f, 130f, 230f, GazeTokens.Blob.OvertimeFill.toArgb(), 0x33)
        softCircle(canvas, 70f, 1290f, 270f, GazeTokens.Blob.UnreadFill.toArgb(), 0x33)
        softCircle(canvas, 1010f, 1180f, 150f, GazeTokens.Blob.DeadlineFill.toArgb(), 0x2E)
        softCircle(canvas, 120f, 330f, 120f, GazeTokens.Blob.MondayFill.toArgb(), 0x2E)
    }

    private fun softCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, r, paint)
    }

    // ------------------------------------------------------------------
    // Header
    // ------------------------------------------------------------------

    private fun drawHeader(canvas: Canvas, wordmark: String, latin: String) {
        drawAndroidBlob(canvas, 158f, 158f, 66f, BlobType.OVERTIME, 0f)

        val titlePaint = textPaint(62f, Typeface.create("sans-serif", Typeface.BOLD), GazeTokens.InkPrimary.toArgb())
        canvas.drawText(wordmark, 252f, 178f, titlePaint)

        val latinPaint = textPaint(26f, Typeface.create("sans-serif", Typeface.NORMAL), GazeTokens.InkMuted.toArgb())
        latinPaint.letterSpacing = 0.18f
        canvas.drawText(latin.uppercase(), 254f, 226f, latinPaint)
    }

    // ------------------------------------------------------------------
    // Title + meta
    // ------------------------------------------------------------------

    private fun drawTitleBlock(
        canvas: Canvas,
        result: RoundResult,
        locale: LocaleTag,
        copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
        isNewRecord: Boolean,
        daily: DailyCardInfo? = null,
    ) {
        val labelPaint = textPaint(28f, Typeface.create("sans-serif-medium", Typeface.NORMAL), GazeTokens.InkMuted.toArgb())
        labelPaint.letterSpacing = 0.12f
        canvas.drawText(copy.shareTitleLabel, 72f, 352f, labelPaint)

        if (isNewRecord) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = GazeTokens.Accent.toArgb()
                style = Paint.Style.FILL
            }
            val badgeRect = RectF(72f, 372f, 72f + 196f, 424f)
            canvas.drawRoundRect(badgeRect, 26f, 26f, badgePaint)
            val badgeText = textPaint(26f, Typeface.create("sans-serif", Typeface.BOLD), GazeTokens.InkOnAccent.toArgb())
            drawTextCentered(canvas, copy.newRecordBadge, badgeRect.centerX(), badgeRect.centerY() + 9f, badgeText)
        }

        val title = GazeStrings.titleText(result.titleId, locale)
        val titlePaint = textPaint(84f, Typeface.create("sans-serif", Typeface.BOLD), GazeTokens.AccentStrong.toArgb())
        val titleSize = fitTextSize(titlePaint, title, WIDTH - 144f, 84f, 44f)
        titlePaint.textSize = titleSize
        val titleY = if (isNewRecord) 500f else 452f
        canvas.drawText(title, 72f, titleY, titlePaint)

        val difficultyName = copy.difficultyNames[result.difficulty].orEmpty()
        val ended = if (result.stats.endedReason == EndReason.TIME_UP) copy.endedTimeUp else copy.endedCalmDepleted
        val date = GameDates.formatDate(result.achievedAtEpochMs)
        val metaPaint = textPaint(30f, Typeface.create("sans-serif-medium", Typeface.NORMAL), GazeTokens.InkSecondary.toArgb())
        canvas.drawText("$difficultyName · $ended · $date", 72f, titleY + 58f, metaPaint)

        val codeRightX = drawChallengeCode(canvas, result, copy)
        if (daily != null) drawDailyPill(canvas, daily, copy, codeRightX)
    }

    /**
     * Daily-challenge pill on the free right side of the challenge-code row
     * (baseline y=612): a soft terracotta rounded chip carrying the localized
     * `每日挑战 <date> · 最佳 <score>` line. The text is auto-shrunk and the
     * chip is placed only where it clears the measured challenge code.
     */
    private fun drawDailyPill(
        canvas: Canvas,
        daily: DailyCardInfo,
        copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
        codeRightX: Float,
    ) {
        val text = copy.dailyShareLine(daily.dateKey, daily.bestScore)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GazeTokens.Accent.toArgb()
            alpha = 28
            style = Paint.Style.FILL
        }
        val pillTextPaint = textPaint(
            26f,
            Typeface.create("sans-serif", Typeface.BOLD),
            GazeTokens.AccentStrong.toArgb(),
        )
        val maxTextWidth = WIDTH - 72f - codeRightX - 24f - 44f
        val textSize = fitTextSize(pillTextPaint, text, maxTextWidth.coerceAtLeast(160f), 26f, 18f)
        pillTextPaint.textSize = textSize
        val textWidth = pillTextPaint.measureText(text)
        val padX = 22f
        val pillHeight = 58f
        val pillRight = WIDTH - 72f
        val pillLeft = pillRight - textWidth - padX * 2f
        val pillTop = 582f
        val pillRect = RectF(pillLeft, pillTop, pillRight, pillTop + pillHeight)
        canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, pillPaint)
        // A faint rim keeps the chip legible on the light card.
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = GazeTokens.AccentHairline.toArgb()
        }
        canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, rimPaint)
        val baselineY = pillTop + pillHeight / 2f + textSize * 0.36f
        canvas.drawText(text, pillLeft + padX, baselineY, pillTextPaint)
    }

    /**
     * Challenge-code line (candidate #1): the localized label sits left-aligned
     * at x=72 on baseline y=612 in 28sp medium muted ink; the canonical
     * `GR-XXXX-XXXX` code follows 24px after the measured label width in 46sp
     * bold accent. The stats panel below is shifted down 48px to make room.
     * Returns the code text's right edge x for the daily pill collision check.
     */
    private fun drawChallengeCode(
        canvas: Canvas,
        result: RoundResult,
        copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
    ): Float {
        val baselineY = 612f
        val labelPaint = textPaint(
            28f,
            Typeface.create("sans-serif-medium", Typeface.NORMAL),
            GazeTokens.InkMuted.toArgb(),
        )
        canvas.drawText(copy.shareChallengeLabel, 72f, baselineY, labelPaint)

        val codePaint = textPaint(
            46f,
            Typeface.create("sans-serif", Typeface.BOLD),
            GazeTokens.AccentStrong.toArgb(),
        )
        val code = ChallengeCode.codeFor(result)
        val codeX = 72f + labelPaint.measureText(copy.shareChallengeLabel) + 24f
        canvas.drawText(code, codeX, baselineY, codePaint)
        return codeX + codePaint.measureText(code)
    }

    // ------------------------------------------------------------------
    // Stats panel
    // ------------------------------------------------------------------

    private fun drawStatsPanel(
        canvas: Canvas,
        result: RoundResult,
        locale: LocaleTag,
        copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
    ) {
        // Shifted down 48px from the original 588..1096 layout to clear the
        // new challenge-code line at baseline y=612.
        val panel = RectF(72f, 640f, WIDTH - 72f, 1124f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorArgb(0x66423626)
            setShadowLayer(28f, 0f, 14f, ColorArgb(0x55423626))
        }
        canvas.drawRoundRect(panel, 48f, 48f, shadow)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorArgb(0xEBFFFFFF)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(panel, 48f, 48f, panelPaint)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = ColorArgb(0x66FFFFFF)
        }
        canvas.drawRoundRect(panel, 48f, 48f, rimPaint)

        val s = result.stats
        // Hero score.
        val scoreLabel = textPaint(30f, Typeface.create("sans-serif-medium", Typeface.NORMAL), GazeTokens.InkMuted.toArgb())
        drawTextCentered(canvas, copy.statScore, panel.centerX(), 728f, scoreLabel)
        val scorePaint = textPaint(120f, Typeface.create("sans-serif", Typeface.BOLD), GazeTokens.InkPrimary.toArgb())
        drawTextCentered(canvas, s.score.toString(), panel.centerX(), 852f, scorePaint)

        // Hairline.
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GazeTokens.Hairline.toArgb()
            strokeWidth = 2f
        }
        canvas.drawLine(150f, 898f, WIDTH - 150f, 898f, linePaint)

        // 3 x 2 grid. Baselines are spaced so the 46sp bold row-1 numbers
        // (cap top ~baseline-33) clear the 26sp row-0 labels' ink bottom
        // (~baseline+6 for CJK / Latin descenders) by ~10px, and the last
        // label stays inside the panel bottom (1124).
        val columns = floatArrayOf(252f, 540f, 828f)
        val rowValueY = floatArrayOf(964f, 1060f)
        val rowLabelY = floatArrayOf(1010f, 1106f)
        val items = listOf(
            s.repelled.toString() to copy.statRepelled,
            s.maxCombo.toString() to copy.statMaxCombo,
            s.perfectCount.toString() to copy.statPerfect,
            s.escaped.toString() to copy.statEscaped,
            "${s.durationMs / 1000}s" to copy.statDuration,
            s.ultimateCount.toString() to copy.statUltimate,
        )
        val valuePaint = textPaint(46f, Typeface.create("sans-serif", Typeface.BOLD), GazeTokens.InkPrimary.toArgb())
        val labelPaint = textPaint(26f, Typeface.create("sans-serif-medium", Typeface.NORMAL), GazeTokens.InkMuted.toArgb())
        items.forEachIndexed { index, (value, label) ->
            val col = index % 3
            val row = index / 3
            drawTextCentered(canvas, value, columns[col], rowValueY[row], valuePaint)
            drawTextCentered(canvas, label, columns[col], rowLabelY[row], labelPaint)
        }
    }

    // ------------------------------------------------------------------
    // Blob row + footer
    // ------------------------------------------------------------------

    private fun drawBlobRow(canvas: Canvas) {
        val types = BlobType.entries
        val centers = floatArrayOf(150f, 345f, 540f, 735f, 930f)
        types.forEachIndexed { i, type ->
            drawAndroidBlob(canvas, centers[i], 1206f, 68f, type, i * 0.7f)
        }
    }

    private fun drawFooter(canvas: Canvas, tagline: String, footer: String) {
        val tagPaint = textPaint(30f, Typeface.create("sans-serif-medium", Typeface.NORMAL), GazeTokens.InkSecondary.toArgb())
        drawTextCentered(canvas, tagline, WIDTH / 2f, 1302f, tagPaint)
        val footPaint = textPaint(24f, Typeface.create("sans-serif", Typeface.NORMAL), GazeTokens.InkMuted.toArgb())
        footPaint.letterSpacing = 0.06f
        drawTextCentered(canvas, footer, WIDTH / 2f, 1342f, footPaint)
    }

    // ------------------------------------------------------------------
    // Original flat blob illustration (android.graphics mirror of BlobArt)
    // ------------------------------------------------------------------

    private fun drawAndroidBlob(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        type: BlobType,
        phase: Float,
    ) {
        val fill = GazeTokens.Blob.fill(type).toArgb()
        val ink = GazeTokens.Blob.ink(type).toArgb()
        val squash = 1f + 0.03f * kotlin.math.sin(phase)

        // Contact shadow.
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorArgb(0x22423626)
            style = Paint.Style.FILL
        }
        canvas.drawOval(
            RectF(cx - r * 0.9f, cy + r * 0.82f, cx + r * 0.9f, cy + r * 1.02f),
            shadowPaint,
        )

        // Body (rounded, slightly squashed).
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fill
            style = Paint.Style.FILL
        }
        val body = RectF(
            cx - r * 1.02f,
            cy - r * 0.98f / squash,
            cx + r * 1.02f,
            cy + r * 0.98f * squash,
        )
        canvas.drawOval(body, bodyPaint)

        // Soft upper-left belly light.
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorArgb(0x55FFFFFF)
            style = Paint.Style.FILL
        }
        canvas.drawOval(
            RectF(cx - r * 0.62f, cy - r * 0.72f, cx + r * 0.05f, cy - r * 0.18f),
            highlight,
        )

        // Cheeks.
        val cheek = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            alpha = 34
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx - r * 0.52f, cy + r * 0.16f, r * 0.13f, cheek)
        canvas.drawCircle(cx + r * 0.52f, cy + r * 0.16f, r * 0.13f, cheek)

        // Eyes (same-family dark ink, with tiny white catchlights).
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.FILL
        }
        val eyeR = r * 0.105f
        val eyeY = cy - r * 0.12f
        canvas.drawCircle(cx - r * 0.30f, eyeY, eyeR, eye)
        canvas.drawCircle(cx + r * 0.30f, eyeY, eyeR, eye)
        val catchlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx - r * 0.27f, eyeY - r * 0.035f, eyeR * 0.34f, catchlight)
        canvas.drawCircle(cx + r * 0.33f, eyeY - r * 0.035f, eyeR * 0.34f, catchlight)

        // Smile.
        val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.STROKE
            strokeWidth = r * 0.075f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(
            RectF(cx - r * 0.24f, cy + r * 0.02f, cx + r * 0.24f, cy + r * 0.34f),
            22f, 136f, false, smile,
        )

        drawAccessory(canvas, cx, cy, r, type, ink, fill)
    }

    private fun drawAccessory(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        type: BlobType,
        ink: Int,
        @Suppress("UNUSED_PARAMETER") fill: Int,
    ) {
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.FILL
        }
        val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            style = Paint.Style.STROKE
            strokeWidth = r * 0.07f
            strokeCap = Paint.Cap.ROUND
        }
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorArgb(0xF2FFFFFF)
            style = Paint.Style.FILL
        }

        when (type) {
            BlobType.OVERTIME -> {
                // Eye bags + briefcase.
                canvas.drawLine(cx - r * 0.42f, cy + r * 0.02f, cx - r * 0.18f, cy + r * 0.02f, inkStroke)
                canvas.drawLine(cx + r * 0.18f, cy + r * 0.02f, cx + r * 0.42f, cy + r * 0.02f, inkStroke)
                val case = RectF(cx + r * 0.12f, cy + r * 0.34f, cx + r * 0.72f, cy + r * 0.72f)
                canvas.drawRoundRect(case, r * 0.10f, r * 0.10f, inkPaint)
                canvas.drawArc(
                    RectF(cx + r * 0.28f, cy + r * 0.20f, cx + r * 0.56f, cy + r * 0.42f),
                    180f, 180f, false, inkStroke,
                )
            }

            BlobType.UNREAD -> {
                // Chat bubble with three dots, floating upper-right.
                val bubble = RectF(cx + r * 0.02f, cy - r * 1.02f, cx + r * 0.86f, cy - r * 0.42f)
                canvas.drawRoundRect(bubble, r * 0.22f, r * 0.22f, whitePaint)
                canvas.drawRoundRect(bubble, r * 0.22f, r * 0.22f, inkStroke)
                canvas.drawPath(
                    android.graphics.Path().apply {
                        moveTo(cx + r * 0.20f, cy - r * 0.44f)
                        lineTo(cx + r * 0.10f, cy - r * 0.20f)
                        lineTo(cx + r * 0.40f, cy - r * 0.44f)
                        close()
                    },
                    whitePaint,
                )
                for (i in 0..2) {
                    canvas.drawCircle(
                        cx + r * (0.24f + i * 0.22f),
                        cy - r * 0.72f,
                        r * 0.07f,
                        inkPaint,
                    )
                }
            }

            BlobType.DEADLINE -> {
                // Manuscript paper with lines + pen.
                val paper = RectF(cx - r * 0.78f, cy + r * 0.28f, cx - r * 0.10f, cy + r * 0.86f)
                canvas.drawRoundRect(paper, r * 0.08f, r * 0.08f, whitePaint)
                val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink
                    alpha = 160
                    strokeWidth = r * 0.045f
                }
                for (i in 0..2) {
                    val ly = cy + r * (0.44f + i * 0.15f)
                    canvas.drawLine(cx - r * 0.66f, ly, cx - r * 0.22f, ly, line)
                }
                // Pen diagonal.
                canvas.drawLine(cx + r * 0.18f, cy + r * 0.86f, cx + r * 0.62f, cy + r * 0.20f, inkStroke)
                canvas.drawCircle(cx + r * 0.64f, cy + r * 0.17f, r * 0.07f, inkPaint)
            }

            BlobType.ALARM -> {
                // Twin alarm bells on top.
                canvas.drawCircle(cx - r * 0.46f, cy - r * 0.92f, r * 0.22f, inkPaint)
                canvas.drawCircle(cx + r * 0.46f, cy - r * 0.92f, r * 0.22f, inkPaint)
                canvas.drawLine(cx - r * 0.46f, cy - r * 1.12f, cx - r * 0.30f, cy - r * 1.22f, inkStroke)
                canvas.drawLine(cx + r * 0.46f, cy - r * 1.12f, cx + r * 0.30f, cy - r * 1.22f, inkStroke)
                // Clock face badge on the body.
                val face = RectF(cx - r * 0.26f, cy + r * 0.30f, cx + r * 0.26f, cy + r * 0.82f)
                canvas.drawRoundRect(face, r * 0.26f, r * 0.26f, whitePaint)
                canvas.drawLine(cx, cy + r * 0.56f, cx, cy + r * 0.40f, inkStroke)
                canvas.drawLine(cx, cy + r * 0.56f, cx + r * 0.14f, cy + r * 0.62f, inkStroke)
            }

            BlobType.MONDAY -> {
                // Calendar with top binding and dots.
                val cal = RectF(cx + r * 0.06f, cy + r * 0.30f, cx + r * 0.80f, cy + r * 0.88f)
                canvas.drawRoundRect(cal, r * 0.10f, r * 0.10f, whitePaint)
                val topBar = RectF(cal.left, cal.top, cal.right, cal.top + r * 0.20f)
                canvas.drawRoundRect(topBar, r * 0.10f, r * 0.10f, inkPaint)
                canvas.drawLine(cx + r * 0.22f, cy + r * 0.22f, cx + r * 0.22f, cy + r * 0.40f, inkStroke)
                canvas.drawLine(cx + r * 0.64f, cy + r * 0.22f, cx + r * 0.64f, cy + r * 0.40f, inkStroke)
                for (row in 0..1) {
                    for (col in 0..2) {
                        canvas.drawCircle(
                            cx + r * (0.22f + col * 0.22f),
                            cy + r * (0.62f + row * 0.16f),
                            r * 0.055f,
                            inkPaint,
                        )
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Text helpers
    // ------------------------------------------------------------------

    private fun textPaint(sizePx: Float, typeface: Typeface, color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.typeface = typeface
            this.color = color
            textAlign = Paint.Align.LEFT
        }

    private fun drawTextCentered(canvas: Canvas, text: String, centerX: Float, baselineY: Float, paint: Paint) {
        val width = paint.measureText(text)
        canvas.drawText(text, centerX - width / 2f, baselineY, paint)
    }

    /** Shrinks [startSize] until [text] fits [maxWidth] or reaches [minSize]. */
    private fun fitTextSize(paint: Paint, text: String, maxWidth: Float, startSize: Float, minSize: Float): Float {
        var size = startSize
        while (size > minSize) {
            paint.textSize = size
            if (paint.measureText(text) <= maxWidth) break
            size -= 4f
        }
        return size
    }

    private fun ColorArgb(hex: Long): Int = hex.toInt()
}
