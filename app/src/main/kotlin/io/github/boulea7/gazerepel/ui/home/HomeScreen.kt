package io.github.boulea7.gazerepel.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Hand
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.outlined.Eye
import com.pico.spatial.ui.design.icons.outlined.EyeSlash
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.DailyChallenge
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.spatial.GameFeedback
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazeHairline
import io.github.boulea7.gazerepel.ui.components.GazeIcons
import io.github.boulea7.gazerepel.ui.components.GazePrimaryButton
import io.github.boulea7.gazerepel.ui.components.GazeSegmented
import io.github.boulea7.gazerepel.ui.game.drawBlobMark
import java.time.LocalDate

/**
 * HOME main menu (SPEC §4.3 step 1): brand wordmark, one-line pitch, the
 * three-tier difficulty segmented control (selected = raised white capsule +
 * accent dot, not color-only), the primary start button and the Hall / Settings
 * entries, the 每日挑战 daily entry (local-date deterministic seed + today's
 * best) beside the challenge-code entry, plus the three input-equivalence hints.
 *
 * The Spatial host wiring (feedback facade + the [GameApp] controller) stays
 * here; the exact panel content tree is [HomeScreenContent], which the JVM
 * screenshot tests render with seeded sample state and empty action lambdas.
 *
 * Vertical rhythm is tuned so the ENTIRE first screen (brand through the
 * controller fallback) fits the 1120x680dp main panel at fontScale=1 without
 * scrolling; the Column still scrolls for the large-font / reduced-height
 * cases. The bottom status capsule is a separate Spatial Augment and is not
 * part of this document flow.
 */
@Composable
fun HomeScreen(
    copy: GazeCopy,
    feedback: GameFeedback,
    onStart: () -> Unit,
    onStartDaily: () -> Unit,
    onOpenHall: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = GameApp.shared
    HomeScreenContent(
        copy = copy,
        onStart = {
            feedback.uiConfirm()
            onStart()
        },
        onStartDaily = {
            feedback.uiConfirm()
            onStartDaily()
        },
        onOpenHall = {
            feedback.uiClick()
            onOpenHall()
        },
        onOpenSettings = {
            feedback.uiClick()
            onOpenSettings()
        },
        onSelectDifficulty = { d ->
            feedback.uiClick()
            app.updateSettings { it.copy(defaultDifficulty = d) }
        },
    )
}

/**
 * Inner content of the main Planar window's HOME state. Reads the shared
 * [GameApp] settings (font scale / transparency / default difficulty) and the
 * persisted [DailyChallenge] best exactly like the production tree; all actions
 * are plain lambdas so the same tree can be rendered on the JVM without the
 * Spatial input/feedback hosts.
 */
@Composable
internal fun HomeScreenContent(
    copy: GazeCopy,
    onStart: () -> Unit,
    onOpenHall: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onStartDaily: () -> Unit = {},
) {
    val app = GameApp.shared
    val fontMultiplier = app.settings.fontScale.multiplier
    val opaque = app.settings.reduceTransparency
    var showChallenge by remember { mutableStateOf(false) }

    // The daily card always describes the device's local today; the persisted
    // best map is keyed by the same ISO date (Profile.dailyBest).
    val today = remember { LocalDate.now() }
    val dailyKey = DailyChallenge.dateKey(today)
    val dailyBest = app.profile.dailyBest[dailyKey]

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(GazeTokens.WindowPadding)
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                fill = GazeTokens.GlassWindow,
                opaque = opaque,
                elevation = 6.dp,
            )
            .padding(horizontal = GazeTokens.WindowPadding, vertical = 10.dp)
            .verticalScroll(rememberScrollState()),
        // Compact 6dp rhythm: the Item 2 review added the brand eyebrow, the
        // 36dp How-to icon tiles and the dedicated two-line fallback strip, so
        // the rhythm was tightened from 10dp to keep the ENTIRE first screen
        // (brand through the controller-fallback card) inside the 680dp panel
        // at fontScale=1; the Column still scrolls for the large-font tiers.
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Brand row with an original blob mark.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Canvas(modifier = Modifier.size(64.dp)) {
                drawBlobMark(
                    type = io.github.boulea7.gazerepel.core.BlobType.OVERTIME,
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.minDimension * 0.44f,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = copy.homeEyebrow,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightSemiBold,
                    color = GazeTokens.AccentStrong,
                )
                Text(
                    text = copy.brandWordmark,
                    fontSize = GazeTokens.DisplaySize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.InkPrimary,
                )
                Text(
                    text = copy.brandLatin,
                    fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightSemiBold,
                    color = GazeTokens.AccentStrong,
                )
            }
        }

        Text(
            text = copy.homeTagline,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightMedium,
            color = GazeTokens.InkSecondary,
        )

        GazeHairline()

        // Difficulty selection (persisted as the default difficulty).
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = copy.difficultySection,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
            )
            GazeSegmented(
                options = Difficulty.entries.map { it to copy.difficultyNames[it].orEmpty() },
                selected = app.settings.defaultDifficulty,
                onSelect = { d -> onSelectDifficulty(d) },
                fontMultiplier = fontMultiplier,
                contentDescription = copy.difficultySection,
            )
            Text(
                text = copy.difficultyDesc[app.settings.defaultDifficulty].orEmpty(),
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkMuted,
            )
        }

        // Primary + secondary actions.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GazePrimaryButton(
                text = copy.startButton,
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                fontMultiplier = fontMultiplier,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
            ) {
                GazeGlassButton(
                    text = copy.hallButton,
                    onClick = onOpenHall,
                    modifier = Modifier.weight(1f),
                    leadingIcon = PicoIcons.Filled.Grid,
                    iconContentDescription = null,
                    fontMultiplier = fontMultiplier,
                )
                GazeGlassButton(
                    text = copy.settingsButton,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    leadingIcon = PicoIcons.Filled.Gear,
                    iconContentDescription = null,
                    fontMultiplier = fontMultiplier,
                )
            }
        }

        // Daily challenge + challenge-code entries side by side in one compact
        // row so both social/daily loops stay above the fold on the 680dp panel.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
        ) {
            DailyEntryCard(
                copy = copy,
                fontMultiplier = fontMultiplier,
                opaque = opaque,
                dateKey = dailyKey,
                best = dailyBest,
                dayOfMonth = today.dayOfMonth,
                onClick = onStartDaily,
                modifier = Modifier.weight(1f),
            )
            ChallengeEntryCard(
                copy = copy,
                fontMultiplier = fontMultiplier,
                opaque = opaque,
                onClick = { showChallenge = true },
                modifier = Modifier.weight(1f),
            )
        }

        GazeHairline()

        // How-to / multi-input equivalence. The three hints use semantically
        // matched glyphs (eye = gaze charge, hand = pinch, bolt = combo ult)
        // inside a soft terracotta tile so the icon weight matches the text.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = copy.howToTitle,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
            ) {
                HowToHint(
                    icon = PicoIcons.Outlined.Eye,
                    text = copy.howToGaze,
                    fontMultiplier = fontMultiplier,
                    opaque = opaque,
                    modifier = Modifier.weight(1f),
                )
                HowToHint(
                    icon = PicoIcons.Filled.Hand,
                    text = copy.howToPinch,
                    fontMultiplier = fontMultiplier,
                    opaque = opaque,
                    modifier = Modifier.weight(1f),
                )
                HowToHint(
                    icon = GazeIcons.Bolt,
                    text = copy.howToCombo,
                    fontMultiplier = fontMultiplier,
                    opaque = opaque,
                    modifier = Modifier.weight(1f),
                )
            }
            // No-eye-tracking fallback (U03): a dedicated success-tinted glass
            // strip with an EyeSlash glyph and up to two lines at large font.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .gazeGlassSurface(
                        shape = RoundedCornerShape(GazeTokens.RadiusRow),
                        fill = GazeTokens.GlassCard,
                        opaque = opaque,
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.EyeSlash,
                    contentDescription = null,
                    tint = GazeTokens.SuccessStrong,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = copy.controllerFallbackHint,
                    modifier = Modifier.weight(1f),
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.SuccessStrong,
                    maxLines = 2,
                )
            }
        }

        // Scroll tail reserve for the separate bottom status Augment capsule
        // (HOME branch): when the column is scrolled to its end the last hint
        // strip can clear the floating capsule instead of hiding behind it.
        Spacer(modifier = Modifier.height(96.dp))
    }

        if (showChallenge) {
            ChallengeCodeDialog(
                copy = copy,
                fontMultiplier = fontMultiplier,
                onDismiss = { showChallenge = false },
                onSubmit = { raw ->
                    GameApp.shared.startChallenge(raw)?.let {
                        showChallenge = false
                        true
                    } ?: false
                },
            )
        }
    }
}

/**
 * Compact 每日挑战 entry tile: a calendar day-number chip, the localized title
 * and today's date + best score (or the same-seed promise before the first
 * daily run), and a typographic chevron. The whole tile is the click target.
 */
@Composable
private fun DailyEntryCard(
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    dateKey: String,
    best: Int?,
    dayOfMonth: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                .background(GazeTokens.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dayOfMonth.toString(),
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightBold,
                color = GazeTokens.AccentStrong,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = copy.dailyEntryTitle,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
                maxLines = 1,
            )
            Text(
                text = if (best != null) copy.dailyEntryBest(dateKey, best) else copy.dailyEntryNoBest(dateKey),
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "›",
            fontSize = GazeTokens.TitleSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.AccentStrong,
        )
    }
}

/** Compact challenge-code entry tile opening the [ChallengeCodeDialog]. */
@Composable
private fun ChallengeEntryCard(
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                .background(GazeTokens.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ChallengeCode.PREFIX,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightBold,
                color = GazeTokens.AccentStrong,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = copy.challengeEntryTitle,
                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
                maxLines = 1,
            )
            Text(
                text = copy.challengeEntryBody,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "›",
            fontSize = GazeTokens.TitleSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.AccentStrong,
        )
    }
}

@Composable
private fun HowToHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    fontMultiplier: Float,
    opaque: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 36dp soft-terracotta tile with a 20dp strong-accent glyph: the old
        // bare 26dp clay icon carried too much visual weight and mismatched the
        // semantic step icons (U01 / glass P07).
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                .background(GazeTokens.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GazeTokens.AccentStrong,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightMedium,
            color = GazeTokens.InkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
