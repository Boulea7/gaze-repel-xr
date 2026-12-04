package io.github.boulea7.gazerepel.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Clock
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.outlined.PlayerPause
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.state.HudSnapshot
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.gazeHitTarget
import io.github.boulea7.gazerepel.tokens.scaledBy

/** Breathing scale for the ready ultimate / hint; disabled by reduced motion. */
@Composable
private fun Modifier.breathing(enabled: Boolean, periodMs: Int = 1100): Modifier {
    if (!enabled) return this
    val transition = rememberInfiniteTransition(label = "breath")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(periodMs, easing = GazeTokens.EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun GameHudTopBar(
    hud: HudSnapshot,
    copy: GazeCopy,
    fontMultiplier: Float,
    reducedMotion: Boolean,
    onOpenHall: () -> Unit,
    onPause: () -> Unit,
) {
    val opaque = GameApp.shared.settings.reduceTransparency
    val lowTime = hud.timeRemainingMs <= 10_000L && hud.phase == io.github.boulea7.gazerepel.core.GamePhase.PLAYING
    val lowCalm = hud.calm <= 30
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Time.
        HudPill(opaque = opaque) {
            Icon(
                imageVector = PicoIcons.Filled.Clock,
                contentDescription = null,
                tint = if (lowTime) GazeTokens.Danger else GazeTokens.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = hud.timeMmSs,
                fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = if (lowTime) GazeTokens.DangerStrong else GazeTokens.InkPrimary,
                // Tabular figures keep 1:02 / 0:59 from changing pill width.
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.semantics { contentDescription = copy.timeLabel(hud.timeMmSs) },
            )
        }

        // Score. Single-line pill isomorphic to the clock pill (glass P04):
        // the old two-line label+value Column made this pill ~56dp tall and
        // broke top/bottom/baseline alignment with the ~40dp clock/combo pills.
        HudPill(opaque = opaque) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = copy.scoreLabel,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkMuted,
                )
                Text(
                    text = hud.score.toString(),
                    fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.InkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }

        // Combo (pop on each increment).
        if (hud.combo > 0) {
            ComboPill(
                combo = hud.combo,
                copy = copy,
                fontMultiplier = fontMultiplier,
                opaque = opaque,
                reducedMotion = reducedMotion,
            )
        }

        Box(modifier = Modifier.weight(1f))

        // Calm (number + icon + bar, not color-only).
        HudPill(opaque = opaque) {
            Icon(
                imageVector = GazeIconsHeart,
                contentDescription = copy.calmLabel,
                tint = if (lowCalm) GazeTokens.Danger else GazeTokens.Success,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = hud.calm.toString(),
                fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = if (lowCalm) GazeTokens.DangerStrong else GazeTokens.InkPrimary,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            MiniBar(
                fraction = hud.calm / 100f,
                color = if (lowCalm) GazeTokens.Danger else GazeTokens.Success,
                width = 72.dp,
            )
        }

        // Ultimate energy.
        HudPill(opaque = opaque) {
            Icon(
                imageVector = GazeIconsBolt,
                contentDescription = copy.energyLabel,
                tint = if (hud.ultimateReady) GazeTokens.Accent else GazeTokens.InkMuted,
                modifier = Modifier.size(20.dp),
            )
            MiniBar(
                fraction = hud.energy / 100f,
                color = if (hud.ultimateReady) GazeTokens.Accent else GazeTokens.Blob.OvertimeFill,
                width = 72.dp,
            )
            Text(
                text = if (hud.ultimateReady) "100" else hud.energy.toString(),
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = if (hud.ultimateReady) GazeTokens.AccentStrong else GazeTokens.InkSecondary,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        // Hall (local leaderboard + achievement wall) entry reachable mid-round;
        // the caller pauses the round before opening the independent window.
        Button(
            onClick = onOpenHall,
            modifier = Modifier.gazeHitTarget(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (opaque) Color.White else GazeTokens.GlassPill,
                contentColor = GazeTokens.InkPrimary,
            ),
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Grid,
                contentDescription = copy.hallButton,
                tint = GazeTokens.InkPrimary,
                modifier = Modifier.size(26.dp),
            )
        }

        // Pause.
        Button(
            onClick = onPause,
            modifier = Modifier.gazeHitTarget(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (opaque) Color.White else GazeTokens.GlassPill,
                contentColor = GazeTokens.InkPrimary,
            ),
        ) {
            Icon(
                imageVector = PicoIcons.Outlined.PlayerPause,
                contentDescription = copy.pauseDesc,
                tint = GazeTokens.InkPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

private val GazeIconsHeart = io.github.boulea7.gazerepel.ui.components.GazeIcons.Heart
private val GazeIconsBolt = io.github.boulea7.gazerepel.ui.components.GazeIcons.Bolt

@Composable
private fun HudPill(opaque: Boolean, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusPill),
                fill = GazeTokens.GlassPill,
                opaque = opaque,
                elevation = 1.dp,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun MiniBar(fraction: Float, color: Color, width: androidx.compose.ui.unit.Dp) {
    val animated by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), label = "miniBar")
    Box(
        modifier = Modifier
            .width(width)
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(GazeTokens.Track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
    }
}

@Composable
private fun ComboPill(
    combo: Int,
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    reducedMotion: Boolean,
) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(combo, reducedMotion) {
        if (reducedMotion) {
            // Reduced motion (I07): no 1.4 -> 1 spring pop; stay at scale 1.
            scale.snapTo(1f)
        } else {
            scale.snapTo(1.4f)
            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f))
        }
    }
    Row(
        modifier = Modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusPill),
                fill = GazeTokens.AccentSoft,
                opaque = opaque,
                elevation = 1.dp,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .semantics { contentDescription = copy.comboLabel(combo) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = copy.comboLabel(combo),
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.AccentStrong,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
fun CountdownOverlay(second: Int, copy: GazeCopy, fontMultiplier: Float, reducedMotion: Boolean) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(second, reducedMotion) {
        if (reducedMotion) {
            // Reduced motion (I07): the countdown number stays at scale 1
            // instead of the 1.5 -> 1 zoom.
            scale.snapTo(1f)
        } else {
            scale.snapTo(1.5f)
            scale.animateTo(1f, animationSpec = tween(420, easing = GazeTokens.EaseOut))
        }
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .gazeGlassSurface(
                        shape = CircleShape,
                        fill = GazeTokens.GlassWindowStrong,
                        opaque = GameApp.shared.settings.reduceTransparency,
                        elevation = 8.dp,
                    )
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = second.toString(),
                    fontSize = 96.sp * fontMultiplier.coerceAtMost(1.2f),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.Accent,
                )
            }
            Box(
                modifier = Modifier
                    .gazeGlassSurface(
                        shape = RoundedCornerShape(GazeTokens.RadiusPill),
                        fill = GazeTokens.GlassPill,
                        opaque = GameApp.shared.settings.reduceTransparency,
                    )
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = copy.readyWord,
                    fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightSemiBold,
                    color = GazeTokens.InkSecondary,
                )
            }
        }
    }
}

@Composable
fun MilestoneBannerView(
    banner: FxBanner?,
    copy: GazeCopy,
    fontMultiplier: Float,
    reducedMotion: Boolean,
) {
    // Reduced motion (I07): pure fade in/out with no vertical slide; the
    // default path keeps the one-shot rise/fall (SPEC §9 入场一次上浮淡入).
    val enter = if (reducedMotion) {
        androidx.compose.animation.fadeIn(tween(180))
    } else {
        androidx.compose.animation.fadeIn(tween(180)) +
            androidx.compose.animation.slideInVertically(tween(260, easing = GazeTokens.EaseOut)) { -40 }
    }
    val exit = if (reducedMotion) {
        androidx.compose.animation.fadeOut(tween(220))
    } else {
        androidx.compose.animation.fadeOut(tween(220)) +
            androidx.compose.animation.slideOutVertically(tween(220)) { -30 }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = banner != null,
        enter = enter,
        exit = exit,
    ) {
        if (banner != null) {
            Column(
                modifier = Modifier
                    .gazeGlassSurface(
                        shape = RoundedCornerShape(GazeTokens.RadiusPill),
                        fill = GazeTokens.GlassWindowStrong,
                        opaque = GameApp.shared.settings.reduceTransparency,
                        elevation = 6.dp,
                    )
                    .padding(horizontal = 32.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = banner.text,
                    fontSize = GazeTokens.TitleSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.AccentStrong,
                )
                if (banner.sub != null) {
                    Text(
                        text = banner.sub,
                        fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                        fontWeight = GazeTokens.WeightMedium,
                        color = GazeTokens.InkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun UltimateButton(
    ready: Boolean,
    energy: Int,
    screenFull: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    copy: GazeCopy,
    fontMultiplier: Float,
    modifier: Modifier = Modifier,
) {
    // The charging state stays fully clickable (the engine no-ops below 100%
    // and GameScreen surfaces the charging toast/haptic). We never pass
    // enabled=false: the PICO design Button applies LocalDisableAlpha 0.3 to a
    // disabled button, which pushed the InkMuted label to ~1.5:1 contrast on the
    // pale stage. The un-ready container is an opaque-rendered glass pill with
    // full-opacity ink text and an in-button energy bar.
    val opaque = GameApp.shared.settings.reduceTransparency
    val container = when {
        ready -> GazeTokens.Accent
        opaque -> Color.White
        else -> GazeTokens.GlassPill
    }
    val content = if (ready) GazeTokens.InkOnAccent else GazeTokens.InkMuted
    Button(
        onClick = onClick,
        enabled = true,
        modifier = modifier
            .heightIn(min = 72.dp)
            .gazeHitTarget()
            .breathing(enabled = ready && !reducedMotion)
            .semantics {
                contentDescription = if (ready) copy.ultimateReady else copy.ultimateCharging(energy)
            },
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Icon(
            imageVector = GazeIconsBolt,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(28.dp),
        )
        Box(modifier = Modifier.padding(horizontal = 4.dp))
        Text(
            text = copy.ultimateButton,
            fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = content,
        )
        if (!ready) {
            // In-button energy progress so the charging state reads at a glance
            // even before the top HUD energy pill is noticed.
            Box(modifier = Modifier.padding(start = 12.dp)) {
                MiniBar(
                    fraction = energy / 100f,
                    color = GazeTokens.Blob.OvertimeFill,
                    width = 72.dp,
                )
            }
            Text(
                text = "$energy%",
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkSecondary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (ready && screenFull && !reducedMotion) {
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(GazeTokens.Danger),
            )
        }
    }
}
