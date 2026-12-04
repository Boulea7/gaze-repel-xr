package io.github.boulea7.gazerepel.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.filled.Image
import com.pico.spatial.ui.design.icons.outlined.CheckCircle
import com.pico.spatial.ui.design.icons.outlined.PlayerPlay
import io.github.boulea7.gazerepel.core.AchievementDef
import io.github.boulea7.gazerepel.core.Achievements
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.GameDates
import io.github.boulea7.gazerepel.core.RecordedRound
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazeHairline
import io.github.boulea7.gazerepel.ui.components.GazePrimaryButton
import kotlinx.coroutines.delay

/**
 * Settlement glass card (SPEC §4.3 step 12): title meme, full stats grid,
 * newly unlocked achievements and the four actions (save share / replay /
 * hall / home). The card is split into a scrollable middle (header / code
 * strip / score / stats / compact achievement chips) and a fixed bottom
 * action area so the primary conversion actions stay inside the viewport even
 * with the large font tier — gaze + pinch users have no reliable drag
 * gesture. The five-or-fewer new achievements are laid out as compact
 * three-per-row chips (name + green check only) so the whole reward summary
 * fits one screen; the fixed second action button jumps straight to the
 * achievement wall when achievements were just unlocked, keeping the full
 * descriptions/dates reachable without scrolling. The share action renders
 * the 1080x1350 card via MediaStore.
 */
@Composable
fun SettlementCard(
    recorded: RecordedRound,
    isNewRecord: Boolean,
    copy: GazeCopy,
    fontMultiplier: Float,
    shareBusy: Boolean,
    onSaveShare: () -> Unit,
    onReplay: () -> Unit,
    onViewHall: () -> Unit,
    /** Opens the Hall on the achievement wall (used when new achievements exist). */
    onViewAchievements: () -> Unit = {},
    onHome: () -> Unit,
    challengeCode: String? = null,
    /** Localized daily-challenge line (date + today's best); null for normal rounds. */
    dailyStrip: String? = null,
) {
    val result = recorded.result
    val stats = result.stats
    val locale = GameApp.shared.settings.locale
    val opaque = GameApp.shared.settings.reduceTransparency
    val scrollState = rememberScrollState()
    val fadeColor = if (opaque) GazeTokens.SolidSurface else Color(0xFFFDFBF7)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GazeTokens.GlassScrim),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(780.dp)
                .heightIn(max = 668.dp)
                .gazeGlassSurface(
                    shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                    fill = GazeTokens.GlassWindowStrong,
                    opaque = opaque,
                    elevation = 14.dp,
                ),
        ) {
            // ---- Scrollable middle: all variable-height content ----
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(
                            start = GazeTokens.SectionGap,
                            end = GazeTokens.SectionGap,
                            top = 10.dp,
                            bottom = 4.dp,
                        ),
                    // Tight 3-4dp rhythm plus compact header/hero/tiles/chips
                    // keeps the full header + optional daily strip + GR code
                    // strip + hero + 3x2 stats + two chip rows inside the
                    // ~500dp scroll viewport at standard font for both the
                    // 5-achievement normal and 6-achievement daily samples
                    // (so no scroll fade washes the chip checks); the
                    // canScrollForward fade still covers the large-font tier.
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    // Header: original blob mark + ended reason / record badge + title.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Canvas(modifier = Modifier.size(48.dp)) {
                            drawBlobMark(
                                type = result.titleId.let {
                                    when (result.difficulty) {
                                        io.github.boulea7.gazerepel.core.Difficulty.EASY -> io.github.boulea7.gazerepel.core.BlobType.UNREAD
                                        io.github.boulea7.gazerepel.core.Difficulty.HARD -> io.github.boulea7.gazerepel.core.BlobType.DEADLINE
                                        else -> io.github.boulea7.gazerepel.core.BlobType.OVERTIME
                                    }
                                },
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.42f,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                SmallPill(
                                    text = if (stats.endedReason == io.github.boulea7.gazerepel.core.EndReason.TIME_UP) {
                                        copy.endedTimeUp
                                    } else {
                                        copy.endedCalmDepleted
                                    },
                                    bg = GazeTokens.AccentSoft,
                                    ink = GazeTokens.AccentStrong,
                                    fontMultiplier = fontMultiplier,
                                )
                                if (isNewRecord) {
                                    SmallPill(
                                        text = copy.newRecordBadge,
                                        bg = GazeTokens.Accent,
                                        ink = GazeTokens.InkOnAccent,
                                        fontMultiplier = fontMultiplier,
                                    )
                                }
                            }
                            Text(
                                text = GazeStrings.titleText(result.titleId, locale),
                                fontSize = GazeTokens.DisplaySize.scaledBy(fontMultiplier) * 0.70f,
                                fontWeight = GazeTokens.WeightBold,
                                color = GazeTokens.AccentStrong,
                            )
                            Text(
                                text = "${copy.difficultyNames[result.difficulty].orEmpty()} · ${GameDates.formatDate(result.achievedAtEpochMs)}",
                                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                                fontWeight = GazeTokens.WeightMedium,
                                color = GazeTokens.InkMuted,
                            )
                        }
                    }

                    // Daily-challenge strip (ITEM 2): the local date key and the
                    // persisted best score for that date, e.g.
                    // 「每日挑战 · 2026-12-04 · 今日最佳 2860」.
                    if (dailyStrip != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .gazeGlassSurface(
                                    shape = RoundedCornerShape(GazeTokens.RadiusRow),
                                    fill = GazeTokens.AccentSoft,
                                    opaque = opaque,
                                )
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(GazeTokens.RadiusPill))
                                    .background(GazeTokens.Accent),
                            )
                            Text(
                                text = dailyStrip,
                                modifier = Modifier.weight(1f),
                                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                                fontWeight = GazeTokens.WeightSemiBold,
                                color = GazeTokens.AccentStrong,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Challenge-code strip (candidate #1): the code encodes this
                    // round's deterministic seed; a friend types it on HOME to
                    // face the exact same waves. Copy button writes the code to
                    // the system clipboard and flips to a copied confirmation.
                    if (challengeCode != null) {
                        val clipboard = LocalClipboardManager.current
                        var copied by remember { mutableStateOf(false) }
                        LaunchedEffect(copied) {
                            if (copied) {
                                delay(1600)
                                copied = false
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .gazeGlassSurface(
                                    shape = RoundedCornerShape(GazeTokens.RadiusRow),
                                    fill = GazeTokens.GlassCard,
                                    opaque = opaque,
                                )
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                                    .background(GazeTokens.AccentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = ChallengeCode.PREFIX,
                                    fontSize = GazeTokens.MetaSize,
                                    fontWeight = GazeTokens.WeightBold,
                                    color = GazeTokens.AccentStrong,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = copy.challengeCodeLabel,
                                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                                    fontWeight = GazeTokens.WeightMedium,
                                    color = GazeTokens.InkMuted,
                                )
                                Text(
                                    text = challengeCode,
                                    fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                                    fontWeight = GazeTokens.WeightBold,
                                    color = GazeTokens.AccentStrong,
                                    letterSpacing = 0.08.sp,
                                )
                                // Item 3 / U13: explain the social loop under the
                                // code so the strip reads as "send this to a
                                // friend" rather than a bare identifier. One
                                // ellipsized line keeps the compact chip grid on
                                // screen (the green-check pixel guard).
                                Text(
                                    text = copy.challengeCodeHint,
                                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                                    fontWeight = GazeTokens.WeightRegular,
                                    color = GazeTokens.InkMuted,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                            GazeGlassButton(
                                text = if (copied) copy.challengeCopied else copy.challengeCopyButton,
                                onClick = {
                                    clipboard.setText(AnnotatedString(challengeCode))
                                    copied = true
                                },
                                fontMultiplier = fontMultiplier,
                            )
                        }
                    }

                    GazeHairline()

                    // Hero score.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .gazeGlassSurface(
                                shape = RoundedCornerShape(GazeTokens.RadiusPanel),
                                fill = GazeTokens.GlassCard,
                                opaque = opaque,
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = copy.statScore,
                            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                            fontWeight = GazeTokens.WeightMedium,
                            color = GazeTokens.InkMuted,
                        )
                        Text(
                            text = stats.score.toString(),
                            fontSize = 42.sp * fontMultiplier,
                            fontWeight = GazeTokens.WeightBold,
                            color = GazeTokens.InkPrimary,
                        )
                    }

                    // Stats grid 3 x 2.
                    val statItems = listOf(
                        stats.repelled.toString() to copy.statRepelled,
                        stats.maxCombo.toString() to copy.statMaxCombo,
                        stats.perfectCount.toString() to copy.statPerfect,
                        stats.escaped.toString() to copy.statEscaped,
                        "${stats.durationMs / 1000}s" to copy.statDuration,
                        stats.ultimateCount.toString() to copy.statUltimate,
                    )
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (col in 0..2) {
                                val (value, label) = statItems[row * 3 + col]
                                StatTile(value = value, label = label, fontMultiplier = fontMultiplier, opaque = opaque, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // New achievements: compact one-screen chip summary. The
                    // freshly unlocked defs (five for the standard hero sample;
                    // six for the daily sample that also earns the first
                    // ultimate) render as rows of three equal-weight chips
                    // showing only the green check and the localized name; full
                    // descriptions and unlock dates are in the achievement wall
                    // opened by the fixed 「查看成就墙」 button below. chunked +
                    // Row/Spacer uses only primitives already used in this file
                    // (no FlowRow / opt-in layout API).
                    if (recorded.newAchievements.isNotEmpty()) {
                        // The repository diffs a Set of unlocked ids, so order
                        // is hash order; present the chips in the canonical
                        // Achievements.ALL wall order for a stable narrative.
                        val orderedAchievements = recorded.newAchievements
                            .sortedBy { Achievements.ALL.indexOf(it) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = copy.newAchievementsTitle,
                                modifier = Modifier.weight(1f),
                                fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
                                fontWeight = GazeTokens.WeightSemiBold,
                                color = GazeTokens.InkPrimary,
                            )
                        }
                        orderedAchievements.chunked(3).forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                chunk.forEach { def ->
                                    AchievementChip(
                                        def = def,
                                        locale = locale,
                                        fontMultiplier = fontMultiplier,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                // Keep every chip column equal-width when the
                                // last chunk has fewer than three achievements.
                                repeat(3 - chunk.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Bottom fade signals that the middle can scroll for more
                // achievements (gaze/pinch users have no drag gesture).
                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(36.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to fadeColor,
                                ),
                            ),
                    )
                }
            }

            // ---- Fixed bottom action area: always visible, never scrolled ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = GazeTokens.SectionGap,
                        end = GazeTokens.SectionGap,
                        top = 4.dp,
                        bottom = 10.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GazeHairline()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
                ) {
                    GazePrimaryButton(
                        text = if (shareBusy) copy.savingButton else copy.saveShareButton,
                        onClick = onSaveShare,
                        enabled = !shareBusy,
                        modifier = Modifier.weight(1f),
                        leadingIcon = PicoIcons.Filled.Image,
                        iconContentDescription = null,
                        fontMultiplier = fontMultiplier,
                    )
                    GazeGlassButton(
                        text = copy.replayButton,
                        onClick = onReplay,
                        modifier = Modifier.weight(1f),
                        leadingIcon = PicoIcons.Outlined.PlayerPlay,
                        iconContentDescription = null,
                        fontMultiplier = fontMultiplier,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
                ) {
                    // With freshly unlocked achievements the left fixed button
                    // jumps straight to the achievement wall (the compact chips
                    // are only a one-screen summary); otherwise it keeps the
                    // leaderboard destination. This row is outside the scroll
                    // viewport, so the reward destination is always reachable.
                    if (recorded.newAchievements.isNotEmpty()) {
                        GazeGlassButton(
                            text = copy.viewAchievementsButton,
                            onClick = onViewAchievements,
                            modifier = Modifier.weight(1f),
                            leadingIcon = PicoIcons.Outlined.CheckCircle,
                            iconContentDescription = null,
                            fontMultiplier = fontMultiplier,
                        )
                    } else {
                        GazeGlassButton(
                            text = copy.viewHallButton,
                            onClick = onViewHall,
                            modifier = Modifier.weight(1f),
                            leadingIcon = PicoIcons.Filled.Grid,
                            iconContentDescription = null,
                            fontMultiplier = fontMultiplier,
                        )
                    }
                    GazeGlassButton(
                        text = copy.backHomeButton,
                        onClick = onHome,
                        modifier = Modifier.weight(1f),
                        fontMultiplier = fontMultiplier,
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallPill(text: String, bg: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color, fontMultiplier: Float) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(GazeTokens.RadiusPill))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = ink,
        )
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    fontMultiplier: Float,
    opaque: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(vertical = 4.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = value,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.InkPrimary,
        )
        Text(
            text = label,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightMedium,
            color = GazeTokens.InkMuted,
        )
    }
}

/**
 * Compact one-line achievement chip for the settlement summary: a small
 * soft-green tile with the Success-green check circle and the localized
 * achievement name (no description — the wall has the full text). The chip
 * reads its own transparency setting exactly like [GazeGlassButton] so the
 * screenshot host and production share the same rendering.
 */
@Composable
private fun AchievementChip(
    def: AchievementDef,
    locale: io.github.boulea7.gazerepel.core.LocaleTag,
    fontMultiplier: Float,
    modifier: Modifier = Modifier,
) {
    val opaque = GameApp.shared.settings.reduceTransparency
    Row(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(GazeTokens.SuccessSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PicoIcons.Outlined.CheckCircle,
                contentDescription = null,
                tint = GazeTokens.Success,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = if (locale == io.github.boulea7.gazerepel.core.LocaleTag.EN) def.en else def.zh,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = GazeTokens.InkPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
