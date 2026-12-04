package io.github.boulea7.gazerepel.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazePrimaryButton

/**
 * Modal for entering a friend's `GR-XXXX-XXXX` challenge code (candidate #1).
 *
 * The scrim consumes taps to dismiss; the glass card itself consumes taps so
 * tapping empty card space does not close the dialog. [onSubmit] returns true
 * when the code was accepted (the parent starts the same-seed round and closes
 * the dialog); false shows the inline invalid-code message. The text field
 * normalizes input to the challenge alphabet plus spaces/hyphens and caps at
 * 14 characters.
 */
@Composable
fun ChallengeCodeDialog(
    copy: GazeCopy,
    fontMultiplier: Float,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean,
) {
    val opaque = GameApp.shared.settings.reduceTransparency
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val cardInteraction = remember { MutableInteractionSource() }

    fun applyInput(raw: String) {
        text = raw.uppercase()
            .filter { it in ChallengeCode.ALPHABET || it == ' ' || it == '-' }
            .take(14)
        error = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GazeTokens.GlassScrim)
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(640.dp)
                .gazeGlassSurface(
                    shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                    fill = GazeTokens.GlassWindowStrong,
                    opaque = opaque,
                    elevation = 14.dp,
                )
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = { /* Consume card taps; only the scrim dismisses. */ },
                )
                .padding(GazeTokens.SectionGap),
            verticalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
        ) {
            Text(
                text = copy.challengeDialogTitle,
                fontSize = GazeTokens.TitleSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightBold,
                color = GazeTokens.InkPrimary,
            )

            BasicTextField(
                value = text,
                onValueChange = { applyInput(it) },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .gazeGlassSurface(
                        shape = RoundedCornerShape(GazeTokens.RadiusControl),
                        fill = GazeTokens.GlassInput,
                        opaque = opaque,
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(
                                text = copy.challengeInputHint,
                                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                                fontWeight = GazeTokens.WeightRegular,
                                color = GazeTokens.InkMuted,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )

            // Format help (onboarding U13/U19): where to find the code and the
            // GR-XXXX-XXXX shape, including case-insensitive paste support.
            Text(
                text = copy.challengeDialogHelp,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                color = GazeTokens.InkMuted,
                maxLines = 2,
            )

            if (error) {
                Text(
                    text = copy.challengeInvalid,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.Danger,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GazeGlassButton(
                    text = copy.challengePaste,
                    onClick = {
                        clipboard.getText()?.text?.let { applyInput(it) }
                    },
                    fontMultiplier = fontMultiplier,
                )
                GazeGlassButton(
                    text = copy.settingsClose,
                    onClick = onDismiss,
                    fontMultiplier = fontMultiplier,
                )
                // The CTA stays enabled=true and swaps to the explicit warm-grey
                // disabled pair for empty input: the PICO Button's enabled=false
                // path applies a ~0.3 disable-alpha wash (see Hud.kt UltimateButton),
                // which produced the 1.45:1 contrast failure (glass P01).
                val codeValid = text.isNotBlank()
                GazePrimaryButton(
                    text = copy.challengeStart,
                    onClick = {
                        if (text.isNotBlank() && !onSubmit(text)) error = true
                    },
                    enabled = true,
                    containerColor = if (codeValid) GazeTokens.Accent else GazeTokens.DisabledButtonContainer,
                    contentColor = if (codeValid) GazeTokens.InkOnAccent else GazeTokens.DisabledButtonContent,
                    modifier = Modifier.weight(1f),
                    fontMultiplier = fontMultiplier,
                )
            }
        }
    }
}
