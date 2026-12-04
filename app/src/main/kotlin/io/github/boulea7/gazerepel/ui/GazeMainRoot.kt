package io.github.boulea7.gazerepel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.gazerepel.audio.rememberGameAudioPlayer
import io.github.boulea7.gazerepel.core.GamePhase
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.spatial.GameFeedback
import io.github.boulea7.gazerepel.spatial.rememberSpatialHapticFeedback
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.gazeHitTarget
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeToastHost
import io.github.boulea7.gazerepel.ui.components.GazeIcons
import io.github.boulea7.gazerepel.ui.game.GameScreen
import io.github.boulea7.gazerepel.ui.game.chargePercentColor
import io.github.boulea7.gazerepel.ui.hall.openGazeHall
import io.github.boulea7.gazerepel.ui.home.HomeScreen
import io.github.boulea7.gazerepel.ui.settings.SettingsPanel

/**
 * Root of the main `DefaultWindowContainer`: switches between HOME and the
 * active [GameScreen], hosts the bottom [Augment] status capsule and the right
 * settings [Subwindow], and the global toast host. The independent Hall window
 * is declared separately in `Main.kt` and shares [GameApp.shared].
 */
@Composable
fun GazeMainRoot() {
    val app = GameApp.shared
    val haptic = rememberSpatialHapticFeedback()
    val audio = rememberGameAudioPlayer()
    val feedback = remember(haptic, audio) { GameFeedback(haptic, audio) }
    val navigator = LocalSpatialNavigator.current

    val copy = GazeStrings.forLocale(app.settings.locale)
    val fontMultiplier = app.settings.fontScale.multiplier

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val followPoints = remember(isRtl) {
        setOf(ViewPoint.Front, if (isRtl) ViewPoint.Right else ViewPoint.Left)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val session = app.session
        if (session == null) {
            HomeScreen(
                copy = copy,
                feedback = feedback,
                onStart = { app.startRound() },
                onStartDaily = { app.startDailyChallenge() },
                onOpenHall = { openGazeHall(navigator) },
                onOpenSettings = { app.openSettings() },
            )
        } else {
            GameScreen(
                session = session,
                feedback = feedback,
                onExitHome = { app.exitToHome() },
                onOpenSettings = { app.openSettings() },
            )
        }

        GazeToastHost(modifier = Modifier.padding(top = 18.dp))

        // The pause and settlement overlays already carry their own status and
        // actions and are near-full-height modals; the persistent bottom capsule
        // would project onto their bottom button rows and duplicate the settled
        // score, so it is hidden for those phases (HOME / COUNTDOWN / PLAYING
        // keep the gaze hint, energy and HOME language/settings controls).
        val bottomPhase = app.session?.hud?.phase
        if (bottomPhase != GamePhase.PAUSED && bottomPhase != GamePhase.SETTLED) {
            GazeBottomAugment(
                copy = copy,
                fontMultiplier = fontMultiplier,
                feedback = feedback,
                followPoints = followPoints,
            )
        }

        if (app.settingsOpen) {
            Subwindow(
                followViewpoints = followPoints,
                placement = SubwindowPlacement.Right,
                focusable = true,
            ) {
                SettingsPanel(
                    copy = copy,
                    feedback = feedback,
                    onClose = { app.closeSettings() },
                )
            }
        }
    }
}

@Composable
private fun GazeBottomAugment(
    copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
    fontMultiplier: Float,
    feedback: GameFeedback,
    followPoints: Set<ViewPoint>,
) {
    val app = GameApp.shared
    val settings = app.settings
    val hud = app.session?.hud

    Augment(
        anchor = NormalizedPoint3D.Bottom,
        alignment = AugmentContentAlignment.TopCenter,
        offset = DpOffset3D(x = 0.dp, y = (-24).dp, z = 24.dp),
        followViewpoints = followPoints,
        cornerRadius = GazeTokens.RadiusPill,
        enableMaterialBackground = !settings.reduceTransparency,
    ) {
        GazeBottomCapsuleContent(
            copy = copy,
            fontMultiplier = fontMultiplier,
            opaque = settings.reduceTransparency,
            hud = hud,
            onToggleLocale = {
                feedback.uiClick()
                app.updateSettings {
                    it.copy(
                        locale = if (it.locale == LocaleTag.ZH) LocaleTag.EN else LocaleTag.ZH,
                    )
                }
            },
            onOpenSettings = {
                feedback.uiClick()
                app.openSettings()
            },
        )
    }
}

/**
 * Exact inner Row of the bottom status capsule hosted by the Spatial
 * [Augment]: the HOME status with the language/settings controls, the settled
 * score line, or the live locked-target charge + ultimate energy while a round
 * plays. Extracted from [GazeBottomAugment] so the JVM screenshot tests render
 * the real capsule tree without the Augment / viewpoint CompositionLocals.
 */
@Composable
internal fun GazeBottomCapsuleContent(
    copy: io.github.boulea7.gazerepel.i18n.GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    hud: io.github.boulea7.gazerepel.state.HudSnapshot?,
    onToggleLocale: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusPill),
                fill = GazeTokens.GlassPill,
                opaque = opaque,
            )
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (hud == null || hud.phase == GamePhase.HOME) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(GazeTokens.Success),
            )
            Text(
                text = copy.readyStatus,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightMedium,
                color = GazeTokens.InkSecondary,
            )
            CapsuleButton(
                text = copy.langToggleLabel,
                container = GazeTokens.Accent,
                content = GazeTokens.InkOnAccent,
                fontMultiplier = fontMultiplier,
                onClick = onToggleLocale,
            )
            // U10/U3②: the HOME capsule no longer duplicates the Settings entry —
            // the main HOME panel has its own full-width「设置」glass button.
            // [onOpenSettings] is retained on this content composable so the two
            // call sites (GazeBottomAugment and the JVM screenshot hosts) keep
            // their wiring; the HOME branch simply does not render a second
            // settings control.
        } else if (hud.phase == GamePhase.SETTLED) {
            Text(
                text = copy.settlementTitle,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkSecondary,
            )
            Text(
                text = hud.score.toString(),
                fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightBold,
                color = GazeTokens.AccentStrong,
            )
        } else {
            val lockedType = hud.lockedType
            if (lockedType != null) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(GazeTokens.Blob.fill(lockedType)),
                )
                Text(
                    text = copy.targetLabel(GazeStrings.blobName(lockedType, GameApp.shared.settings.locale)),
                    modifier = Modifier.weight(1f),
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightSemiBold,
                    color = GazeTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${(hud.lockedCharge * 100f).toInt()}%",
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = chargePercentColor(hud.lockedCharge),
                )
            } else {
                Text(
                    text = copy.gazeHint,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 18.dp)
                    .background(GazeTokens.HairlineStrong),
            )
            if (hud.ultimateReady) {
                Icon(
                    imageVector = GazeIcons.Bolt,
                    contentDescription = null,
                    tint = GazeTokens.Accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = copy.ultimateReady,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightSemiBold,
                    color = GazeTokens.AccentStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = copy.ultimateCharging(hud.energy),
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun CapsuleButton(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    fontMultiplier: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.gazeHitTarget(),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Text(
            text = text,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = content,
        )
    }
}
