package io.github.boulea7.gazerepel.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.outlined.PlayerPlay
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazePrimaryButton

/**
 * Pause glass card over a warm scrim (SPEC §4.3 step 11). The engine clock is
 * frozen by the frame loop because [io.github.boulea7.gazerepel.core.GameEngine.step]
 * is a no-op in PAUSED. Back / controller Y-B resumes via GameApp's handler.
 */
@Composable
fun PauseOverlay(
    copy: GazeCopy,
    fontMultiplier: Float,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onOpenHall: () -> Unit,
    onHome: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GazeTokens.GlassScrim),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .gazeGlassSurface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(GazeTokens.RadiusWindow),
                    fill = GazeTokens.GlassWindowStrong,
                    opaque = io.github.boulea7.gazerepel.state.GameApp.shared.settings.reduceTransparency,
                    elevation = 12.dp,
                )
                .padding(GazeTokens.SectionGap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
        ) {
            Text(
                text = copy.pauseTitle,
                fontSize = GazeTokens.DisplaySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightBold,
                color = GazeTokens.InkPrimary,
            )
            Text(
                text = copy.pauseHint,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkMuted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            GazePrimaryButton(
                text = copy.resumeButton,
                onClick = onResume,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = PicoIcons.Outlined.PlayerPlay,
                iconContentDescription = null,
                fontMultiplier = fontMultiplier,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
            ) {
                GazeGlassButton(
                    text = copy.restartButton,
                    onClick = onRestart,
                    modifier = Modifier.weight(1f),
                    fontMultiplier = fontMultiplier,
                )
                GazeGlassButton(
                    text = copy.settingsEntry,
                    onClick = onSettings,
                    modifier = Modifier.weight(1f),
                    leadingIcon = PicoIcons.Filled.Gear,
                    iconContentDescription = null,
                    fontMultiplier = fontMultiplier,
                )
            }
            GazeGlassButton(
                text = copy.hallButton,
                onClick = onOpenHall,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = PicoIcons.Filled.Grid,
                iconContentDescription = null,
                fontMultiplier = fontMultiplier,
            )
            // Abandoning the round is separated by the 24dp destructive gap.
            Spacer(modifier = Modifier.height(GazeTokens.DestructiveGap - GazeTokens.GapMin))
            GazeGlassButton(
                text = copy.homeButton,
                onClick = onHome,
                modifier = Modifier.fillMaxWidth(),
                fontMultiplier = fontMultiplier,
            )
        }
    }
}
