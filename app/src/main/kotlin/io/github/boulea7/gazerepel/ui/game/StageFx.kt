package io.github.boulea7.gazerepel.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import io.github.boulea7.gazerepel.core.Blob
import io.github.boulea7.gazerepel.core.GameRules
import kotlin.math.sin

/**
 * Shared normalized stage geometry so the single [GameCanvas] drawing and the
 * per-blob Compose hit boxes compute exactly the same center/radius.
 *
 * The stage is a 2D pseudo-depth lane (SPEC §4.1): blobs spawn at the far
 * vanishing point (upper-middle) and drift along an eased path to the near line
 * (lower area), with depth 0→1 driving scale 0.35→1.0 and opacity.
 */
object StageGeometry {
    const val VANISH_Y_FRAC = 0.22f
    const val NEAR_Y_FRAC = 0.72f

    /** Horizontal fraction of the far vanishing point. */
    const val VANISH_X_FRAC = 0.5f

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun center(size: Size, blob: Blob, clockMs: Long): Offset {
        val d = blob.depth.coerceIn(0f, 1f)
        val eased = smoothstep(d)
        val yFrac = VANISH_Y_FRAC + (NEAR_Y_FRAC - VANISH_Y_FRAC) * eased

        val seconds = clockMs / 1000f
        val wobbleAmpX = 0.008f + 0.018f * d
        val xFrac = blob.laneX +
            sin(seconds * 1.5f + blob.wobblePhase) * wobbleAmpX

        val bobPx = sin(seconds * 2.1f + blob.wobblePhase) *
            (size.minDimension * 0.008f * (0.4f + d))
        return Offset(xFrac * size.width, yFrac * size.height + bobPx)
    }

    /** Visual body radius in pixels at the current depth. */
    fun radiusPx(size: Size, blob: Blob): Float {
        val d = blob.depth.coerceIn(0f, 1f)
        val scale = 0.35f + (1.0f - 0.35f) * smoothstep(d)
        val base = size.minDimension * 0.072f
        val variant = if (blob.fastVariant) 0.82f else 1f
        return base * scale * variant
    }

    /** Opacity for a drifting blob (far blobs slightly fainter). */
    fun driftAlpha(blob: Blob): Float = 0.55f + 0.45f * smoothstep(blob.depth)

    /** Repel fly-away progress 0..1 over [GameRules.REPEL_ANIM_MS]. */
    fun repelProgress(blob: Blob, playTimeMs: Long): Float {
        if (blob.state != io.github.boulea7.gazerepel.core.BlobState.REPELLED) return 0f
        val elapsed = playTimeMs - blob.terminalAtMs
        return (elapsed.toFloat() / GameRules.REPEL_ANIM_MS).coerceIn(0f, 1f)
    }

    /** Escape "too close" beat progress over the terminal keep window. */
    fun escapeProgress(blob: Blob, playTimeMs: Long): Float {
        if (blob.state != io.github.boulea7.gazerepel.core.BlobState.ESCAPED) return 0f
        val elapsed = playTimeMs - blob.terminalAtMs
        return (elapsed.toFloat() / GameRules.TERMINAL_KEEP_MS).coerceIn(0f, 1f)
    }
}

/** A short-lived canvas particle (dot / spark / floating score text). */
data class FxParticle(
    val id: Long,
    var x: Float,
    var y: Float,
    val vx: Float,
    var vy: Float,
    val bornMs: Long,
    val lifeMs: Long,
    val sizePx: Float,
    val color: Color,
    val kind: Kind,
    val text: String? = null,
) {
    enum class Kind { DOT, SPARK, TEXT }
}

/** Expanding white shockwave ring from the ultimate. */
data class Shockwave(
    val id: Long,
    val x: Float,
    val y: Float,
    val bornMs: Long,
    val lifeMs: Long = 680L,
    val maxRadiusPx: Float,
)

/** Center milestone / go banner rendered as crisp Compose text. */
data class FxBanner(
    val id: Long,
    val text: String,
    val sub: String? = null,
    val bornMs: Long,
    val lifeMs: Long = 1500L,
)

/**
 * UI-side particle / effect bookkeeping driven by the frame loop. Hard cap of
 * 120 particles (SPEC §6); oldest dots are dropped first.
 */
class FxState {
    var timeMs: Long = 0L
        private set

    val particles = ArrayList<FxParticle>()
    val shockwaves = ArrayList<Shockwave>()
    var banner: FxBanner? = null
        private set

    private var nextId = 1L
    private val random = kotlin.random.Random(System.nanoTime())

    fun advance(dtMs: Long) {
        val dt = dtMs.coerceAtLeast(0L) / 1000f
        timeMs += dtMs.coerceAtLeast(0L)
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (timeMs - p.bornMs >= p.lifeMs) {
                it.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.kind != FxParticle.Kind.TEXT) {
                p.vy += 620f * dt // gentle gravity for dots/sparks
            }
        }
        shockwaves.removeAll { timeMs - it.bornMs >= it.lifeMs }
        val b = banner
        if (b != null && timeMs - b.bornMs >= b.lifeMs) banner = null
    }

    fun burst(x: Float, y: Float, color: Color, count: Int = 14, power: Float = 1f) {
        repeat(count) {
            val angle = random.nextFloat() * 2f * Math.PI.toFloat()
            val speed = (60f + random.nextFloat() * 220f) * power
            particles += FxParticle(
                id = nextId++,
                x = x,
                y = y,
                vx = kotlin.math.cos(angle) * speed,
                vy = kotlin.math.sin(angle) * speed - 60f,
                bornMs = timeMs,
                lifeMs = 420L + random.nextLong(320L),
                sizePx = 5f + random.nextFloat() * 7f,
                color = color,
                kind = if (random.nextFloat() < 0.35f) FxParticle.Kind.SPARK else FxParticle.Kind.DOT,
            )
        }
        trimParticles()
    }

    fun scoreFloat(x: Float, y: Float, text: String, color: Color) {
        particles += FxParticle(
            id = nextId++,
            x = x,
            y = y - 10f,
            vx = 0f,
            vy = -90f,
            bornMs = timeMs,
            lifeMs = 850L,
            sizePx = 34f,
            color = color,
            kind = FxParticle.Kind.TEXT,
            text = text,
        )
        trimParticles()
    }

    fun shockwave(x: Float, y: Float, maxRadiusPx: Float) {
        shockwaves += Shockwave(
            id = nextId++,
            x = x,
            y = y,
            bornMs = timeMs,
            maxRadiusPx = maxRadiusPx,
        )
        // Defense-in-depth hard cap symmetric with [MAX_PARTICLES]. [advance]
        // already expires rings after [Shockwave.lifeMs] every frame, so normal
        // play never approaches this; the cap guarantees the list cannot grow
        // unbounded if a caller emits bursts without advancing the clock.
        while (shockwaves.size > MAX_SHOCKWAVES) {
            shockwaves.removeAt(0)
        }
    }

    fun showBanner(text: String, sub: String? = null) {
        banner = FxBanner(id = nextId++, text = text, sub = sub, bornMs = timeMs)
    }

    fun clear() {
        particles.clear()
        shockwaves.clear()
        banner = null
    }

    private fun trimParticles() {
        while (particles.size > MAX_PARTICLES) {
            particles.removeAt(0)
        }
    }

    companion object {
        const val MAX_PARTICLES = 120

        /** Hard cap on concurrent ultimate shockwave rings; oldest dropped first. */
        const val MAX_SHOCKWAVES = 8
    }
}
