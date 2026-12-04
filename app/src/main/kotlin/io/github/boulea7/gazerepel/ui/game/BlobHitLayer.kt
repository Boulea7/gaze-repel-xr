package io.github.boulea7.gazerepel.ui.game

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.state.RoundSession

/**
 * Transparent >= 60dp hit boxes, one per active blob, positioned from the same
 * [StageGeometry] as the Canvas art. The PICO spatial input pipeline maps gaze
 * / controller ray focus to hover and bare-hand pinch / trigger to click
 * (SPATIAL_API_NOTES §6.1/§6.3). Hover enter/exit feeds the engine's raw
 * target (the engine applies the 120 ms debounce + 600 ms charge); the click
 * submits a repel for that exact blob id. Keyboard focus + Enter also reaches
 * the clickable node; the global arrow-key virtual crosshair is handled in
 * GameScreen.
 */
@Composable
fun BlobHitLayer(
    session: RoundSession,
    stageSize: Size,
    onRepel: (Long) -> Unit,
) {
    val engine = session.engine
    val density = LocalDensity.current
    val locale = GameApp.shared.settings.locale
    val copy = GazeStrings.forLocale(locale)
    // Reading the per-frame HUD snapshot makes positions follow the simulation.
    @Suppress("UNUSED_VARIABLE")
    val hudTick = session.hud
    if (stageSize == Size.Zero) return

    Box(modifier = Modifier.fillMaxSize()) {
        // Depth-ascending order matches GameCanvas' far→near paint order: the
        // nearest blob's hit node is added last and is therefore the topmost
        // child for overlap hit-testing (interaction I05).
        val blobs = HitGeometry.placementOrder(engine.activeBlobs())
        for (blob in blobs) {
            val center = StageGeometry.center(stageSize, blob, engine.playTimeMs)
            val visualRadius = StageGeometry.radiusPx(stageSize, blob)
            // Expand the square hit box to cover the charge-ring outer edge
            // (1.385r + tolerance) with the 60 dp minimum floor (I06).
            val visualRadiusDp = with(density) { visualRadius.toDp() }
            val hitSize = HitGeometry.hitSizeDp(visualRadiusDp.value).dp
            val hitPx = with(density) { hitSize.toPx() }
            val topLeftX = (center.x - hitPx / 2f).toInt()
            val topLeftY = (center.y - hitPx / 2f).toInt()

            val interactionSource = remember(blob.id) { MutableInteractionSource() }
            val isHovered by interactionSource.collectIsHoveredAsState()

            LaunchedEffect(isHovered, blob.id) {
                if (isHovered) {
                    engine.setHoverTarget(blob.id)
                    // Gaze / controller ray has taken the target: drop the
                    // keyboard four-corner marker so only the hover/charge
                    // indication remains (SPEC §6 keyboardTargetId hand-off).
                    engine.clearKeyboardCrosshair()
                } else if (engine.hoveredTargetId == blob.id) {
                    engine.setHoverTarget(null)
                }
            }

            val typeName = GazeStrings.blobName(blob.type, locale)
            val chargePercent = (blob.charge * 100f).toInt().coerceIn(0, 100)
            Box(
                modifier = Modifier
                    .offset { IntOffset(topLeftX, topLeftY) }
                    .size(hitSize)
                    .spatialHoverEffect()
                    .hoverable(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        role = Role.Button,
                        onClick = { onRepel(blob.id) },
                    )
                    .semantics {
                        contentDescription = copy.targetStateDesc(typeName, chargePercent)
                        stateDescription = "$chargePercent%"
                    },
            )
        }
    }
}
