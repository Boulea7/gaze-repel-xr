package io.github.boulea7.gazerepel.audio

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

/**
 * Left/right SoundPool channel multipliers produced by the equal-power pan
 * law. The master volume / cue gain is applied by [GameAudioPlayer] on top of
 * these coefficients.
 */
data class StereoPanVolumes(val left: Float, val right: Float)

/**
 * Pure equal-power stereo panning for blob-positioned SoundPool cues
 * (hit/repel boing and miss/escape drop).
 *
 * The blob's normalized horizontal position in the play area is [xNorm]:
 * `0` = far left edge, `0.5` = center, `1` = far right edge. The pan angle
 * is `theta = xNorm * PI / 2`, and the law is
 *
 *   left  = cos(theta)
 *   right = sin(theta)
 *
 * so the center lands at ~0.707/0.707 (constant perceived power,
 * `left^2 + right^2 == 1`), the far-left extreme is `1/0` and the far-right
 * extreme is `0/1`. Out-of-range positions are clamped to `0..1` before the
 * angle is computed.
 *
 * This object has no Android/Compose dependencies so the law is covered by
 * plain JVM unit tests.
 */
object StereoPan {

    /**
     * Computes the stereo volumes for [xNorm]. Accepts any Float; values
     * outside `0..1` are clamped (e.g. wobble-derived fractions).
     */
    fun volumes(xNorm: Float): StereoPanVolumes {
        val x = xNorm.coerceIn(0f, 1f)
        val theta = x * (PI / 2.0).toFloat()
        // Coerce the trig results too: the Float approximation of PI/2 can make
        // cos(theta) at x == 1 a few 1e-8 below zero, which is not a valid
        // SoundPool channel volume.
        return StereoPanVolumes(
            left = cos(theta).coerceIn(0f, 1f),
            right = sin(theta).coerceIn(0f, 1f),
        )
    }
}
