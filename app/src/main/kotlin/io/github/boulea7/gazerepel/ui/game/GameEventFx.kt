package io.github.boulea7.gazerepel.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.core.GameEngine
import io.github.boulea7.gazerepel.core.GameEvent
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.tokens.GazeTokens

/**
 * Pure visual/particle emission for drained [GameEvent]s, extracted from
 * `GameScreen.handleGameEvents` so the reduced-motion gating is unit-testable
 * without Compose hosts, haptics or audio.
 *
 * Reduced motion (SPEC §9/§11, interaction I07) suppresses the four
 * non-essential particle bursts — ChargeFull (8), BlobRepelled (14 normal / 22
 * perfect), BlobEscaped (10) and UltimateReleased (10 per blob) — while keeping
 * the state-essential feedback: the RoundStarted / ComboMilestone banners
 * (text + milestone copy), the floating `+score` text and the ultimate
 * shockwave (680 ms扩散 + alpha decay, accepted in the fatigue review as the
 * minimal ultimate feedback). Counts and colors are unchanged on the full-motion
 * path.
 *
 * [centerOf] resolves a blob id to its current stage center using the same
 * [StageGeometry] as the Canvas / hit layer (the caller supplies the closure so
 * this file stays free of frame-loop state).
 */
internal fun emitEventFx(
    event: GameEvent,
    fx: FxState,
    stageSize: Size,
    engine: GameEngine,
    copy: GazeCopy,
    reducedMotion: Boolean,
    centerOf: (Long) -> Offset?,
) {
    when (event) {
        is GameEvent.RoundStarted -> fx.showBanner(copy.goBanner)

        is GameEvent.ChargeFull -> {
            if (reducedMotion) return
            val chargedBlob = engine.allBlobs().firstOrNull { it.id == event.blobId }
            centerOf(event.blobId)?.let { c ->
                fx.burst(
                    c.x,
                    c.y,
                    GazeTokens.Blob.ink(chargedBlob?.type ?: BlobType.OVERTIME),
                    count = 8,
                    power = 0.6f,
                )
            }
        }

        is GameEvent.BlobRepelled -> {
            centerOf(event.outcome.blobId)?.let { c ->
                val blob = engine.allBlobs().firstOrNull { it.id == event.outcome.blobId }
                val radius = blob?.let { StageGeometry.radiusPx(stageSize, it) } ?: 40f
                if (!reducedMotion) {
                    fx.burst(
                        c.x,
                        c.y,
                        GazeTokens.Blob.fill(event.outcome.type),
                        count = if (event.outcome.perfect) 22 else 14,
                    )
                }
                // Numeric score feedback is retained under reduced motion.
                fx.scoreFloat(c.x, c.y - radius, "+${event.outcome.scoreGained}", GazeTokens.AccentStrong)
            }
        }

        is GameEvent.ComboMilestone -> {
            val text = when (event.combo) {
                5 -> copy.milestone5
                10 -> copy.milestone10
                else -> copy.milestoneGeneric(event.combo)
            }
            fx.showBanner(text, sub = if (event.bonus > 0) "+${event.bonus}" else null)
        }

        is GameEvent.BlobEscaped -> {
            if (reducedMotion) return
            centerOf(event.blobId)?.let { c ->
                fx.burst(c.x, c.y, GazeTokens.Blob.ink(event.type), count = 10, power = 0.5f)
            }
        }

        is GameEvent.UltimateReleased -> {
            val center = Offset(stageSize.width / 2f, stageSize.height * 0.45f)
            // The shockwave is the retained minimal ultimate feedback.
            fx.shockwave(center.x, center.y, maxOf(stageSize.width, stageSize.height) * 0.78f)
            if (reducedMotion) return
            for (outcome in event.outcomes) {
                centerOf(outcome.blobId)?.let { c ->
                    fx.burst(c.x, c.y, GazeTokens.Blob.fill(outcome.type), count = 10, power = 1.2f)
                }
            }
        }

        // PhaseChanged / RoundSettled / CountdownTick / TargetLocked carry no
        // FX-state emission here (audio, persistence and coach logic live in
        // handleGameEvents).
        else -> Unit
    }
}
