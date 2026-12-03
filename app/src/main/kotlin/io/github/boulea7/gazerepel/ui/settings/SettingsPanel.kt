package io.github.boulea7.gazerepel.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.VolumeLoud
import com.pico.spatial.ui.design.icons.filled.VolumeNone
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.LocalContentColor
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import io.github.boulea7.gazerepel.core.FontScale
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.spatial.GameFeedback
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.gazeHitTarget
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazeSegmented

/**
 * Right-side settings Subwindow (SPEC §5 / §11): language, default difficulty,
 * reduce transparency, font scale, reduced motion, sound + volume, haptics and
 * the about / CC0 credits note. Every change persists immediately via
 * [GameApp.updateSettings] and recomposes all windows. Dismissible by the close
 * button or the Android 13+ back callback (CE-011).
 */
@Composable
fun SettingsPanel(
    copy: GazeCopy,
    feedback: GameFeedback,
    onClose: () -> Unit,
) {
    val app = GameApp.shared
    val settings = app.settings
    val fontMultiplier = settings.fontScale.multiplier
    val opaque = settings.reduceTransparency

    Column(
        modifier = Modifier
            .width(GazeTokens.SubwindowWidth)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                fill = GazeTokens.GlassWindowStrong,
                opaque = opaque,
                elevation = 10.dp,
            )
            .padding(GazeTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(GazeTokens.SectionGap),
    ) {
        Text(
            text = copy.settingsTitle,
            fontSize = GazeTokens.DisplaySize.scaledBy(fontMultiplier) * 0.8f,
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.InkPrimary,
        )
        Text(
            text = copy.settingsSubtitle,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightRegular,
            color = GazeTokens.InkMuted,
        )

        // Language.
        SettingGroup(title = copy.setLanguage, fontMultiplier = fontMultiplier) {
            GazeSegmented(
                options = listOf(
                    LocaleTag.ZH to copy.langOptionZh,
                    LocaleTag.EN to copy.langOptionEn,
                ),
                selected = settings.locale,
                onSelect = { locale ->
                    feedback.uiClick()
                    app.updateSettings { it.copy(locale = locale) }
                },
                fontMultiplier = fontMultiplier,
                contentDescription = copy.setLanguage,
            )
        }

        // Default difficulty.
        SettingGroup(title = copy.setDefaultDifficulty, fontMultiplier = fontMultiplier) {
            GazeSegmented(
                options = io.github.boulea7.gazerepel.core.Difficulty.entries
                    .map { it to copy.difficultyNames[it].orEmpty() },
                selected = settings.defaultDifficulty,
                onSelect = { d ->
                    feedback.uiClick()
                    app.updateSettings { it.copy(defaultDifficulty = d) }
                },
                fontMultiplier = fontMultiplier,
                contentDescription = copy.setDefaultDifficulty,
            )
        }

        // Font scale.
        SettingGroup(title = copy.setFontScale, fontMultiplier = fontMultiplier) {
            GazeSegmented(
                options = listOf(
                    FontScale.STANDARD to copy.fontStandard,
                    FontScale.LARGE to copy.fontLarge,
                    FontScale.EXTRA_LARGE to copy.fontExtraLarge,
                ),
                selected = settings.fontScale,
                onSelect = { scale ->
                    feedback.uiClick()
                    app.updateSettings { it.copy(fontScale = scale) }
                },
                fontMultiplier = fontMultiplier,
                contentDescription = copy.setFontScale,
            )
        }

        SettingSwitchRow(
            title = copy.setReduceTransparency,
            desc = copy.setReduceTransparencyDesc,
            checked = settings.reduceTransparency,
            fontMultiplier = fontMultiplier,
            onCheckedChange = { value ->
                feedback.uiClick()
                app.updateSettings { it.copy(reduceTransparency = value) }
            },
        )

        SettingSwitchRow(
            title = copy.setReducedMotion,
            desc = copy.setReducedMotionDesc,
            checked = settings.reducedMotion,
            fontMultiplier = fontMultiplier,
            onCheckedChange = { value ->
                feedback.uiClick()
                app.updateSettings { it.copy(reducedMotion = value) }
            },
        )

        SettingSwitchRow(
            title = copy.setSound,
            desc = null,
            checked = settings.soundEnabled,
            fontMultiplier = fontMultiplier,
            onCheckedChange = { value ->
                app.updateSettings { it.copy(soundEnabled = value) }
                if (value) feedback.uiClick()
            },
        )

        // Volume slider.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (settings.soundEnabled && settings.volume > 0f) {
                    PicoIcons.Filled.VolumeLoud
                } else {
                    PicoIcons.Filled.VolumeNone
                },
                contentDescription = copy.setVolume,
                tint = GazeTokens.InkSecondary,
                modifier = Modifier.gazeHitTarget().padding(8.dp),
            )
            Slider(
                value = settings.volume,
                onValueChange = { v -> app.updateSettings { it.copy(volume = v) } },
                modifier = Modifier
                    .weight(1f)
                    .gazeHitTarget()
                    .semantics { contentDescription = copy.setVolume },
                valueRange = 0f..1f,
                enabled = settings.soundEnabled,
            )
            Text(
                text = "${(settings.volume * 100).toInt()}%",
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkSecondary,
            )
        }

        SettingSwitchRow(
            title = copy.setHaptics,
            desc = copy.setHapticsDesc,
            checked = settings.hapticsEnabled,
            fontMultiplier = fontMultiplier,
            onCheckedChange = { value ->
                app.updateSettings { it.copy(hapticsEnabled = value) }
                if (value) feedback.uiClick()
            },
        )

        // About / credits.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .gazeGlassSurface(
                    shape = RoundedCornerShape(GazeTokens.RadiusPanel),
                    fill = GazeTokens.GlassCard,
                    opaque = opaque,
                )
                .padding(GazeTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = copy.aboutTitle,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
            )
            Text(
                text = copy.aboutBody,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkSecondary,
            )
        }

        Text(
            text = copy.settingsBackHint,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier) * 0.92f,
            fontWeight = GazeTokens.WeightRegular,
            color = GazeTokens.InkMuted,
        )

        GazeGlassButton(
            text = copy.settingsClose,
            onClick = {
                feedback.uiClick()
                onClose()
            },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = PicoIcons.Outlined.ArrowLeft,
            iconContentDescription = null,
            fontMultiplier = fontMultiplier,
        )
    }
}

@Composable
private fun SettingGroup(
    title: String,
    fontMultiplier: Float,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GazeTokens.GapMin)) {
        Text(
            text = title,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = GazeTokens.InkPrimary,
        )
        content()
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    desc: String?,
    checked: Boolean,
    fontMultiplier: Float,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightMedium,
                color = GazeTokens.InkPrimary,
            )
            if (desc != null) {
                Text(
                    text = desc,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier) * 0.94f,
                    fontWeight = GazeTokens.WeightRegular,
                    color = GazeTokens.InkMuted,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .gazeHitTarget()
                .semantics { contentDescription = title },
        )
    }
}
