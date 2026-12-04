package io.github.boulea7.gazerepel.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.tokens.GazeTokens
import kotlin.math.sin

/** Mood drives the face beat (normal drift vs. the cute "too close" escape). */
enum class BlobMood { NORMAL, WORRIED }

/**
 * Draws one original flat macaron worry blob at [center] with body radius [r].
 * All shapes are Compose Canvas vectors; features use the same-family dark ink
 * from [GazeTokens.Blob] (never black / dark-grey solid). The caller applies
 * depth scale, repel rotation/translation and alpha transforms.
 */
fun DrawScope.drawBlobCharacter(
    type: BlobType,
    center: Offset,
    r: Float,
    clockMs: Long,
    mood: BlobMood = BlobMood.NORMAL,
    reducedMotion: Boolean = false,
) {
    val fill = GazeTokens.Blob.fill(type)
    val ink = GazeTokens.Blob.ink(type)
    val seconds = clockMs / 1000f
    val wobble = if (reducedMotion) 0f else sin(seconds * 2.2f + type.ordinal) * 0.02f

    // Soft contact shadow.
    drawOval(
        color = Color(0x22423626),
        topLeft = Offset(center.x - r * 0.9f, center.y + r * 0.80f),
        size = Size(r * 1.8f, r * 0.22f),
    )

    // Body with a low-amplitude squash.
    val sx = 1f + wobble
    val sy = 1f - wobble * 0.6f
    drawOval(
        color = fill,
        topLeft = Offset(center.x - r * 1.02f * sx, center.y - r * 0.98f * sy),
        size = Size(r * 2.04f * sx, r * 1.96f * sy),
    )

    // Upper-left soft highlight.
    drawOval(
        color = Color(0x55FFFFFF),
        topLeft = Offset(center.x - r * 0.62f, center.y - r * 0.72f),
        size = Size(r * 0.67f, r * 0.54f),
    )

    // Cheeks.
    drawCircle(color = ink.copy(alpha = 0.13f), radius = r * 0.13f, center = Offset(center.x - r * 0.52f, center.y + r * 0.16f))
    drawCircle(color = ink.copy(alpha = 0.13f), radius = r * 0.13f, center = Offset(center.x + r * 0.52f, center.y + r * 0.16f))

    // Eyes.
    val eyeR = r * 0.105f
    val eyeY = center.y - r * 0.12f
    val eyeLeft = Offset(center.x - r * 0.30f, eyeY)
    val eyeRight = Offset(center.x + r * 0.30f, eyeY)
    drawCircle(color = ink, radius = eyeR, center = eyeLeft)
    drawCircle(color = ink, radius = eyeR, center = eyeRight)
    drawCircle(color = Color.White, radius = eyeR * 0.34f, center = Offset(eyeLeft.x - eyeR * 0.28f, eyeY - eyeR * 0.34f))
    drawCircle(color = Color.White, radius = eyeR * 0.34f, center = Offset(eyeRight.x + eyeR * 0.28f, eyeY - eyeR * 0.34f))

    if (mood == BlobMood.WORRIED) {
        // Worried eyebrows + frown + a sweat drop.
        val brow = Stroke(width = r * 0.07f, cap = StrokeCap.Round)
        drawLine(ink, Offset(center.x - r * 0.44f, eyeY - r * 0.26f), Offset(center.x - r * 0.16f, eyeY - r * 0.16f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
        drawLine(ink, Offset(center.x + r * 0.44f, eyeY - r * 0.26f), Offset(center.x + r * 0.16f, eyeY - r * 0.16f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
        drawArc(
            color = ink,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.22f, center.y + r * 0.06f),
            size = Size(r * 0.44f, r * 0.30f),
            style = Stroke(width = r * 0.075f, cap = StrokeCap.Round),
        )
        val sweat = Path().apply {
            val sx0 = center.x + r * 0.62f
            val sy0 = center.y - r * 0.52f
            moveTo(sx0, sy0 - r * 0.16f)
            quadraticBezierTo(sx0 + r * 0.14f, sy0 + r * 0.02f, sx0, sy0 + r * 0.12f)
            quadraticBezierTo(sx0 - r * 0.14f, sy0 + r * 0.02f, sx0, sy0 - r * 0.16f)
            close()
        }
        drawPath(sweat, color = GazeTokens.Blob.MondayFill)
    } else {
        // Gentle smile.
        drawArc(
            color = ink,
            startAngle = 22f,
            sweepAngle = 136f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.24f, center.y + r * 0.02f),
            size = Size(r * 0.48f, r * 0.32f),
            style = Stroke(width = r * 0.075f, cap = StrokeCap.Round),
        )
    }

    drawBlobAccessory(type, center, r, ink)
}

/** Original flat theme props per archetype (SPEC §9). */
private fun DrawScope.drawBlobAccessory(type: BlobType, c: Offset, r: Float, ink: Color) {
    val inkStroke = Stroke(width = r * 0.07f, cap = StrokeCap.Round)
    val white = Color(0xF2FFFFFF)
    when (type) {
        BlobType.OVERTIME -> {
            // Eye bags + briefcase.
            drawLine(ink, Offset(c.x - r * 0.42f, c.y + r * 0.02f), Offset(c.x - r * 0.18f, c.y + r * 0.02f), strokeWidth = r * 0.05f, cap = StrokeCap.Round)
            drawLine(ink, Offset(c.x + r * 0.18f, c.y + r * 0.02f), Offset(c.x + r * 0.42f, c.y + r * 0.02f), strokeWidth = r * 0.05f, cap = StrokeCap.Round)
            drawRoundRect(
                color = ink,
                topLeft = Offset(c.x + r * 0.12f, c.y + r * 0.34f),
                size = Size(r * 0.60f, r * 0.38f),
                cornerRadius = CornerRadius(r * 0.10f, r * 0.10f),
            )
            drawArc(
                color = ink,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(c.x + r * 0.28f, c.y + r * 0.20f),
                size = Size(r * 0.28f, r * 0.22f),
                style = inkStroke,
            )
        }

        BlobType.UNREAD -> {
            // Chat bubble with three dots.
            val bubbleTopLeft = Offset(c.x + r * 0.02f, c.y - r * 1.02f)
            val bubbleSize = Size(r * 0.84f, r * 0.60f)
            drawRoundRect(
                color = white,
                topLeft = bubbleTopLeft,
                size = bubbleSize,
                cornerRadius = CornerRadius(r * 0.22f, r * 0.22f),
            )
            drawRoundRect(
                color = ink,
                topLeft = bubbleTopLeft,
                size = bubbleSize,
                cornerRadius = CornerRadius(r * 0.22f, r * 0.22f),
                style = Stroke(width = r * 0.05f),
            )
            val tail = Path().apply {
                moveTo(c.x + r * 0.20f, c.y - r * 0.44f)
                lineTo(c.x + r * 0.10f, c.y - r * 0.20f)
                lineTo(c.x + r * 0.40f, c.y - r * 0.44f)
                close()
            }
            drawPath(tail, color = white)
            for (i in 0..2) {
                drawCircle(
                    color = ink,
                    radius = r * 0.07f,
                    center = Offset(c.x + r * (0.24f + i * 0.22f), c.y - r * 0.72f),
                )
            }
        }

        BlobType.DEADLINE -> {
            // Manuscript with lines + pen.
            val paperTopLeft = Offset(c.x - r * 0.78f, c.y + r * 0.28f)
            val paperSize = Size(r * 0.68f, r * 0.58f)
            drawRoundRect(
                color = white,
                topLeft = paperTopLeft,
                size = paperSize,
                cornerRadius = CornerRadius(r * 0.08f, r * 0.08f),
            )
            val lineColor = ink.copy(alpha = 0.65f)
            for (i in 0..2) {
                val ly = c.y + r * (0.44f + i * 0.15f)
                drawLine(lineColor, Offset(c.x - r * 0.66f, ly), Offset(c.x - r * 0.22f, ly), strokeWidth = r * 0.045f, cap = StrokeCap.Round)
            }
            drawLine(ink, Offset(c.x + r * 0.18f, c.y + r * 0.86f), Offset(c.x + r * 0.62f, c.y + r * 0.20f), strokeWidth = r * 0.08f, cap = StrokeCap.Round)
            drawCircle(color = ink, radius = r * 0.07f, center = Offset(c.x + r * 0.64f, c.y + r * 0.17f))
        }

        BlobType.ALARM -> {
            // Twin bells + clock face badge.
            drawCircle(color = ink, radius = r * 0.22f, center = Offset(c.x - r * 0.46f, c.y - r * 0.92f))
            drawCircle(color = ink, radius = r * 0.22f, center = Offset(c.x + r * 0.46f, c.y - r * 0.92f))
            drawLine(ink, Offset(c.x - r * 0.46f, c.y - r * 1.10f), Offset(c.x - r * 0.30f, c.y - r * 1.22f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
            drawLine(ink, Offset(c.x + r * 0.46f, c.y - r * 1.10f), Offset(c.x + r * 0.30f, c.y - r * 1.22f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
            val faceTopLeft = Offset(c.x - r * 0.26f, c.y + r * 0.30f)
            val faceSize = Size(r * 0.52f, r * 0.52f)
            drawRoundRect(
                color = white,
                topLeft = faceTopLeft,
                size = faceSize,
                cornerRadius = CornerRadius(r * 0.26f, r * 0.26f),
            )
            drawLine(ink, Offset(c.x, c.y + r * 0.56f), Offset(c.x, c.y + r * 0.40f), strokeWidth = r * 0.06f, cap = StrokeCap.Round)
            drawLine(ink, Offset(c.x, c.y + r * 0.56f), Offset(c.x + r * 0.14f, c.y + r * 0.62f), strokeWidth = r * 0.06f, cap = StrokeCap.Round)
        }

        BlobType.MONDAY -> {
            // Calendar with binding + dots.
            val calTopLeft = Offset(c.x + r * 0.06f, c.y + r * 0.30f)
            val calSize = Size(r * 0.74f, r * 0.58f)
            drawRoundRect(
                color = white,
                topLeft = calTopLeft,
                size = calSize,
                cornerRadius = CornerRadius(r * 0.10f, r * 0.10f),
            )
            drawRoundRect(
                color = ink,
                topLeft = calTopLeft,
                size = Size(calSize.width, r * 0.20f),
                cornerRadius = CornerRadius(r * 0.10f, r * 0.10f),
            )
            drawLine(ink, Offset(c.x + r * 0.22f, c.y + r * 0.22f), Offset(c.x + r * 0.22f, c.y + r * 0.40f), strokeWidth = r * 0.06f, cap = StrokeCap.Round)
            drawLine(ink, Offset(c.x + r * 0.64f, c.y + r * 0.22f), Offset(c.x + r * 0.64f, c.y + r * 0.40f), strokeWidth = r * 0.06f, cap = StrokeCap.Round)
            for (row in 0..1) {
                for (col in 0..2) {
                    drawCircle(
                        color = ink,
                        radius = r * 0.055f,
                        center = Offset(c.x + r * (0.22f + col * 0.22f), c.y + r * (0.62f + row * 0.16f)),
                    )
                }
            }
        }
    }
}

/** Charge ring around a targeted blob: track + arc; full charge turns accent. */
fun DrawScope.drawChargeRing(
    center: Offset,
    radius: Float,
    charge: Float,
    full: Boolean,
    reducedMotion: Boolean,
) {
    val ringR = radius * 1.32f
    val stroke = radius * 0.13f
    val trackColor = Color(0x335E5240)
    drawCircle(color = trackColor, radius = ringR, center = center, style = Stroke(width = stroke))

    if (charge > 0.01f) {
        val arcColor = if (full) GazeTokens.Accent else GazeTokens.Blob.OvertimeInk
        // Soft glow when full (skip extra layers in reduced motion).
        if (full && !reducedMotion) {
            drawCircle(color = GazeTokens.Accent.copy(alpha = 0.18f), radius = ringR + stroke * 1.4f, center = center)
        }
        drawArc(
            color = arcColor,
            startAngle = -90f,
            sweepAngle = (charge.coerceIn(0f, 1f) * 360f),
            useCenter = false,
            topLeft = Offset(center.x - ringR, center.y - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * Keyboard virtual-crosshair marker (SPEC §6 `keyboardTargetId`, interaction
 * U1/I09): four rounded corner brackets around a DRIFTING blob immediately
 * after Tab / arrow cycling. The bracket square sits at [radius] * 1.55 —
 * outside the charge ring's outer edge (ringR = r*1.32 plus half the
 * r*0.13 stroke ≈ 1.385r) — and uses the single clay [GazeTokens.Accent] with
 * open brackets instead of a full circle so it stays visually distinct from
 * the indigo charge ring that takes over once the target locks.
 */
fun DrawScope.drawKeyboardCrosshair(center: Offset, radius: Float) {
    val bracketR = radius * 1.55f
    val armLength = radius * 0.34f
    val strokeWidth = radius * 0.07f
    val color = GazeTokens.Accent
    // Four L-shaped corner brackets: (signX, signY) is the outer corner; each
    // arm runs inward along its axis for armLength. Round caps keep the short
    // segments soft and consistent with the blob's own line work.
    val corners = listOf(
        -1f to -1f, // top-left
        1f to -1f,  // top-right
        -1f to 1f,  // bottom-left
        1f to 1f,   // bottom-right
    )
    for ((signX, signY) in corners) {
        val corner = Offset(center.x + signX * bracketR, center.y + signY * bracketR)
        drawLine(
            color = color,
            start = corner,
            end = Offset(corner.x - signX * armLength, corner.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = corner,
            end = Offset(corner.x, corner.y - signY * armLength),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Color of the locked-target charge percentage in the bottom status capsule.
 * It is the text-side counterpart of [drawChargeRing]'s arc: while charging the
 * percentage shares the ring's mid-charge indigo [GazeTokens.Blob.OvertimeInk]
 * (#5E548E), and at full charge — the same `charge >= 0.99f` threshold the
 * canvas uses for its `full` ring state (GameCanvas) — it switches to the deep
 * terracotta [GazeTokens.AccentStrong] (#A84E2E), so number and ring read as
 * one charge spectrum (glass upgrade point 1 / P05).
 */
fun chargePercentColor(charge: Float): Color =
    if (charge >= 0.99f) GazeTokens.AccentStrong else GazeTokens.Blob.OvertimeInk

/** Small decorative blob mark used by the home brand and state cards. */
fun DrawScope.drawBlobMark(type: BlobType, center: Offset, radius: Float, clockMs: Long = 0L) {
    drawBlobCharacter(type = type, center = center, r = radius, clockMs = clockMs)
}
