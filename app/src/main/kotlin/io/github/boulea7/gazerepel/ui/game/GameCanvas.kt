package io.github.boulea7.gazerepel.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.boulea7.gazerepel.core.BlobState
import io.github.boulea7.gazerepel.core.GameEngine
import io.github.boulea7.gazerepel.core.GamePhase
import io.github.boulea7.gazerepel.tokens.GazeTokens

/**
 * The single game stage Canvas (SPEC §6 rendering plan): soft white-glass stage
 * backdrop with pseudo-depth lanes, all worry blobs with their charge rings,
 * repel/escape animation transforms, particles and ultimate shockwaves.
 *
 * The per-blob interactive hit boxes are separate Compose nodes layered on top
 * (see [BlobHitLayer]); both use [StageGeometry] so visuals and targets align.
 * [frameTick] changes every frame from the GameScreen loop and drives redraw.
 */
@Composable
fun GameCanvas(
    engine: GameEngine,
    fx: FxState,
    frameTick: Long,
    reducedMotion: Boolean,
    onSizeChanged: (Size) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(
        modifier = modifier.onSizeChanged { intSize ->
            onSizeChanged(Size(intSize.width.toFloat(), intSize.height.toFloat()))
        },
    ) {
        // Touch the tick so the draw lambda stays frame-fresh.
        @Suppress("UNUSED_EXPRESSION")
        frameTick
        drawStage(engine, fx, reducedMotion, textMeasurer)
    }
}

private fun DrawScope.drawStage(
    engine: GameEngine,
    fx: FxState,
    reducedMotion: Boolean,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
) {
    val w = size.width
    val h = size.height
    val vanish = Offset(w * StageGeometry.VANISH_X_FRAC, h * StageGeometry.VANISH_Y_FRAC)

    // 1. Stage backdrop.
    drawRect(brush = GazeTokens.StageSky)

    // 2. Far vanishing radial glow: a soft depth cue only. The three fan
    // lane lines that used to run from the vanishing point to the bottom edge
    // were removed (glass P11): in store frames they read as leftover reference
    // guides forming an X + cross skeleton. Depth is carried by blob scale,
    // overlap and the contact shadows in BlobArt instead.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x33C9B8F0), Color(0x00C9B8F0)),
            center = vanish,
            radius = w * 0.42f,
        ),
        radius = w * 0.42f,
        center = vanish,
    )

    // 3. Near ground horizon (where blobs do their cute "too close" beat).
    val nearY = h * StageGeometry.NEAR_Y_FRAC
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0x005E5240),
            1f to Color(0x125E5240),
            startY = nearY,
            endY = h,
        ),
        topLeft = Offset(0f, nearY),
        size = Size(w, h - nearY),
    )
    drawLine(
        color = GazeTokens.Hairline,
        start = Offset(w * 0.05f, nearY),
        end = Offset(w * 0.95f, nearY),
        strokeWidth = 1.5f,
    )

    // 4. Shockwaves behind blobs are drawn after; draw blob layer sorted far→near.
    val blobs = engine.allBlobs().sortedBy { it.depth }
    for (blob in blobs) {
        val center = StageGeometry.center(size, blob, engine.playTimeMs)
        val radius = StageGeometry.radiusPx(size, blob)
        when (blob.state) {
            BlobState.DRIFTING, BlobState.TARGETED -> {
                // The 1+charge*0.05 squeeze is a low-amplitude charge beat;
                // reduced motion (I07) keeps the blob at scale 1 (the ring
                // still communicates charge).
                val squeeze = if (blob.state == BlobState.TARGETED && !reducedMotion) {
                    1f + blob.charge * 0.05f
                } else {
                    1f
                }
                val alpha = StageGeometry.driftAlpha(blob)
                drawBlobWithAlpha(center, radius, alpha) {
                    scale(squeeze, squeeze, pivot = center) {
                        drawBlobCharacter(
                            type = blob.type,
                            center = center,
                            r = radius,
                            clockMs = engine.playTimeMs,
                            mood = BlobMood.NORMAL,
                            reducedMotion = reducedMotion,
                        )
                    }
                }
                if (blob.state == BlobState.TARGETED) {
                    drawChargeRing(
                        center = center,
                        radius = radius,
                        charge = blob.charge,
                        full = blob.charge >= 0.99f,
                        reducedMotion = reducedMotion,
                    )
                }
            }

            BlobState.REPELLED -> drawRepelledBlob(blob, center, radius, engine.playTimeMs, vanish, reducedMotion)

            BlobState.ESCAPED -> drawEscapedBlob(blob, center, radius, engine.playTimeMs, reducedMotion)
        }
    }

    // 4b. Keyboard virtual-crosshair four-corner marker (SPEC §6
    // keyboardTargetId / U1-I09). It is drawn on top of the blob layer for the
    // freshly cycled DRIFTING target only; once the 120 ms debounce locks it,
    // the blob becomes TARGETED and the charge ring takes over the indication
    // (U1: "锁定后仍由蓄力环接管"). Gaze/ray hover clears the marker slot.
    if (engine.phase == GamePhase.PLAYING) {
        engine.keyboardCrosshairId?.let { crosshairId ->
            val crosshairBlob = engine.allBlobs().firstOrNull { it.id == crosshairId }
            if (crosshairBlob != null && crosshairBlob.state == BlobState.DRIFTING) {
                drawKeyboardCrosshair(
                    center = StageGeometry.center(size, crosshairBlob, engine.playTimeMs),
                    radius = StageGeometry.radiusPx(size, crosshairBlob),
                )
            }
        }
    }

    // 5. Particles.
    for (p in fx.particles) {
        val age = fx.timeMs - p.bornMs
        val lifeFrac = (age.toFloat() / p.lifeMs).coerceIn(0f, 1f)
        val alpha = 1f - lifeFrac
        when (p.kind) {
            FxParticle.Kind.DOT -> {
                drawCircle(
                    color = p.color.copy(alpha = p.color.alpha * alpha),
                    radius = p.sizePx * (1f - lifeFrac * 0.35f),
                    center = Offset(p.x, p.y),
                )
            }

            FxParticle.Kind.SPARK -> {
                drawLine(
                    color = p.color.copy(alpha = p.color.alpha * alpha),
                    start = Offset(p.x, p.y),
                    end = Offset(p.x - p.vx * 0.03f, p.y - p.vy * 0.03f),
                    strokeWidth = p.sizePx * 0.45f,
                    cap = StrokeCap.Round,
                )
            }

            FxParticle.Kind.TEXT -> {
                val layout = textMeasurer.measure(
                    AnnotatedString(p.text.orEmpty()),
                    style = TextStyle(
                        color = p.color,
                        fontSize = with(this) { p.sizePx.toSp() },
                        fontWeight = FontWeight.Bold,
                    ),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f),
                    alpha = alpha,
                )
            }
        }
    }

    // 6. Ultimate shockwave rings on top.
    for (wave in fx.shockwaves) {
        val p = ((fx.timeMs - wave.bornMs).toFloat() / wave.lifeMs).coerceIn(0f, 1f)
        val eased = GazeTokens.EaseOut.transform(p)
        val r = wave.maxRadiusPx * eased
        val alpha = 1f - p
        drawCircle(
            color = GazeTokens.Blob.OvertimeInk.copy(alpha = 0.16f * alpha),
            radius = r + 10f,
            center = Offset(wave.x, wave.y),
            style = Stroke(width = 26f * (1f - p) + 6f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * alpha),
            radius = r,
            center = Offset(wave.x, wave.y),
            style = Stroke(width = 16f * (1f - p) + 3f),
        )
    }
}

/** Draws [block] with an overall alpha via a bounded save layer. */
private fun DrawScope.drawBlobWithAlpha(
    center: Offset,
    radius: Float,
    alpha: Float,
    block: DrawScope.() -> Unit,
) {
    if (alpha >= 0.999f) {
        block()
        return
    }
    val paint = Paint().apply { this.alpha = alpha.coerceIn(0f, 1f) }
    val bounds = Rect(center.x - radius * 2.2f, center.y - radius * 2.2f, center.x + radius * 2.2f, center.y + radius * 2.2f)
    drawContext.canvas.saveLayer(bounds, paint)
    block()
    drawContext.canvas.restore()
}

private fun DrawScope.drawRepelledBlob(
    blob: io.github.boulea7.gazerepel.core.Blob,
    center: Offset,
    radius: Float,
    playTimeMs: Long,
    vanish: Offset,
    reducedMotion: Boolean,
) {
    val p = StageGeometry.repelProgress(blob, playTimeMs)
    val eased = GazeTokens.EaseOut.transform(p)
    val dir = vanish - center
    val dirLen = kotlin.math.hypot(dir.x, dir.y).coerceAtLeast(1f)
    val unit = Offset(dir.x / dirLen, dir.y / dirLen)
    val travel = radius * 2.6f + size.minDimension * 0.16f
    val move = travel * eased
    val pos = Offset(center.x + unit.x * move, center.y + unit.y * move)
    val scaleT = 1f - 0.42f * eased
    val alpha = 1f - p * 0.95f
    val rotation = p * 320f * if (blob.id % 2L == 0L) 1f else -1f

    // Motion trail ghosts.
    if (!reducedMotion) {
        val fill = GazeTokens.Blob.fill(blob.type)
        listOf(0.55f, 0.34f, 0.16f).forEachIndexed { i, frac ->
            drawCircle(
                color = fill.copy(alpha = 0.12f * (1f - p)),
                radius = radius * scaleT * (0.8f - i * 0.18f),
                center = Offset(center.x + (pos.x - center.x) * frac, center.y + (pos.y - center.y) * frac),
            )
        }
    }

    drawBlobWithAlpha(pos, radius * scaleT, alpha) {
        rotate(rotation, pivot = pos) {
            scale(scaleT, scaleT, pivot = pos) {
                drawBlobCharacter(
                    type = blob.type,
                    center = pos,
                    r = radius,
                    clockMs = playTimeMs,
                    mood = BlobMood.NORMAL,
                    reducedMotion = reducedMotion,
                )
            }
        }
    }
}

private fun DrawScope.drawEscapedBlob(
    blob: io.github.boulea7.gazerepel.core.Blob,
    center: Offset,
    radius: Float,
    playTimeMs: Long,
    reducedMotion: Boolean,
) {
    val p = StageGeometry.escapeProgress(blob, playTimeMs)
    val pop = 1f + if (reducedMotion) 0f else 0.10f * kotlin.math.sin(p * Math.PI).toFloat()
    val shifted = Offset(center.x, center.y + p * radius * 0.5f)
    val alpha = 1f - p * 0.9f
    drawBlobWithAlpha(shifted, radius * pop, alpha) {
        scale(pop, pop, pivot = shifted) {
            drawBlobCharacter(
                type = blob.type,
                center = shifted,
                r = radius,
                clockMs = playTimeMs,
                mood = BlobMood.WORRIED,
                reducedMotion = reducedMotion,
            )
        }
    }
}
