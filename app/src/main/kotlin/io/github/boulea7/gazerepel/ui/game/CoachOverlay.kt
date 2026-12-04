package io.github.boulea7.gazerepel.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.CheckCircle
import io.github.boulea7.gazerepel.core.CoachStage
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton

/**
 * First-round contextual gaze coach bubble (candidate #3). The bubble is a
 * self-contained glass card: a 48dp stage tile (1 / 2 / success check), the
 * localized title + up-to-3-line body and a "知道了 / Got it" dismiss button.
 * It does NOT install a full-screen pointer/scrim layer — only the card and its
 * button consume clicks, so the player can keep gazing / repelling while the
 * coach is visible.
 *
 * [animate]=false renders the stable card directly for JVM screenshot tests.
 */
@Composable
internal fun CoachBubble(
    stage: CoachStage,
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    if (stage == CoachStage.HIDDEN) return

    val title = when (stage) {
        CoachStage.LOCK_HINT -> copy.coachLockTitle
        CoachStage.CHARGE_HINT -> copy.coachFullTitle
        CoachStage.SUCCESS -> copy.coachSuccessTitle
        CoachStage.HIDDEN -> ""
    }
    val body = when (stage) {
        CoachStage.LOCK_HINT -> copy.coachLockBody
        CoachStage.CHARGE_HINT -> copy.coachFullBody
        CoachStage.SUCCESS -> copy.coachSuccessBody
        CoachStage.HIDDEN -> ""
    }

    val card: @Composable () -> Unit = {
        Row(
            modifier = modifier
                .widthIn(max = 760.dp)
                .gazeGlassSurface(
                    shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                    fill = GazeTokens.GlassWindowStrong,
                    opaque = opaque,
                    elevation = 10.dp,
                )
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                    .background(GazeTokens.AccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                when (stage) {
                    CoachStage.LOCK_HINT -> Text(
                        text = "1",
                        fontSize = GazeTokens.TitleSmSize,
                        fontWeight = GazeTokens.WeightBold,
                        color = GazeTokens.AccentStrong,
                    )

                    CoachStage.CHARGE_HINT -> Text(
                        text = "2",
                        fontSize = GazeTokens.TitleSmSize,
                        fontWeight = GazeTokens.WeightBold,
                        color = GazeTokens.AccentStrong,
                    )

                    CoachStage.SUCCESS -> Icon(
                        imageVector = PicoIcons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = GazeTokens.Success,
                        modifier = Modifier.size(28.dp),
                    )

                    CoachStage.HIDDEN -> Unit
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.AccentStrong,
                )
                Text(
                    text = body,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkSecondary,
                    maxLines = 3,
                )
            }

            GazeGlassButton(
                text = copy.coachDismiss,
                onClick = onDismiss,
                fontMultiplier = fontMultiplier,
            )
        }
    }

    if (animate) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(tween(180)) +
                slideInVertically(tween(220, easing = GazeTokens.EaseOut)) { 24 },
            exit = fadeOut(tween(160)),
        ) {
            card()
        }
    } else {
        card()
    }
}
