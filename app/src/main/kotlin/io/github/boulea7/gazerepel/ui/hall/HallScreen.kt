package io.github.boulea7.gazerepel.ui.hall

import android.os.Bundle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.CheckCircle
import com.pico.spatial.ui.design.icons.outlined.Lock
import com.pico.spatial.ui.design.icons.outlined.PlayerPlay
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.gazerepel.audio.rememberGameAudioPlayer
import io.github.boulea7.gazerepel.core.Achievements
import io.github.boulea7.gazerepel.core.GameDates
import io.github.boulea7.gazerepel.core.ScoreEntry
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.spatial.GameFeedback
import io.github.boulea7.gazerepel.spatial.rememberSpatialHapticFeedback
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.state.HallTab
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.scaledBy
import io.github.boulea7.gazerepel.ui.components.GazeGlassButton
import io.github.boulea7.gazerepel.ui.components.GazePrimaryButton
import io.github.boulea7.gazerepel.ui.components.GazeSegmented
import io.github.boulea7.gazerepel.ui.components.GazeStateCard
import io.github.boulea7.gazerepel.ui.game.drawBlobMark

/**
 * The independent second OS-level spatial window `GazeRepelHall` (SPEC §5/§7):
 * top segmented 排行榜 / 成就墙; leaderboard with Easy/Normal/Hard Top10 and an
 * empty state; achievement grid with unlocked vector tiles / greyed locks;
 * lifetime totals footer. Reads the same [GameApp] Compose state as the main
 * window, so a freshly settled round appears immediately.
 */
@Composable
fun HallScreen(bundle: Bundle?) {
    val app = GameApp.shared
    val copy = GazeStrings.forLocale(app.settings.locale)
    val navigator = LocalSpatialNavigator.current
    val haptic = rememberSpatialHapticFeedback()
    val audio = rememberGameAudioPlayer()
    // Same settings-gated CC0 feedback facade as the main window, so the
    // sound / haptics toggles and volume apply to the Hall window too.
    val feedback = remember(haptic, audio) { GameFeedback(haptic, audio) }

    // Hall-layer back routing (SPEC §4.2): controller Y/B / system back while
    // the Hall window is focused closes only this window — GameApp's back
    // hierarchy prefers hallBackHandler over the main window's game handler,
    // so opening the Hall from the settlement card no longer wipes the
    // settlement context. Disposal also covers the system title-bar close
    // button tearing down the window composition and syncs hallOpen to false.
    DisposableEffect(navigator) {
        val handler: () -> Boolean = {
            feedback.uiClick()
            closeGazeHall(navigator)
            true
        }
        app.hallBackHandler = handler
        app.markHallOpened()
        onDispose {
            if (app.hallBackHandler === handler) app.hallBackHandler = null
            app.markHallClosed()
        }
    }

    LaunchedEffect(bundle) { applyHallBundle(bundle) }
    LaunchedEffect(Unit) { app.refreshData() }

    HallScreenContent(
        copy = copy,
        onClose = {
            feedback.uiClick()
            closeGazeHall(navigator)
        },
        onSelectTab = { tab ->
            feedback.uiClick()
            app.selectHallTab(tab)
        },
        onSelectDifficulty = { difficulty ->
            feedback.uiClick()
            app.selectHallDifficulty(difficulty)
        },
        onRetry = { app.refreshData() },
        // U5①: the leaderboard CTA starts a round at the Hall's currently
        // selected difficulty first; the main window observes the new session
        // and enters its countdown, then this Hall window closes so the player
        // lands directly in the same-tier round (leaderboard -> play loop).
        onStartRound = {
            feedback.uiConfirm()
            app.startRound(app.hallDifficulty)
            closeGazeHall(navigator)
        },
    )
}

/**
 * Inner content of the independent `GazeRepelHall` Planar window: header +
 * close, the tab/difficulty segmented controls, the leaderboard pane or the
 * achievement grid and the lifetime-totals footer. It reads the shared
 * [GameApp] state exactly like the production tree but needs no Spatial
 * navigator / haptic / audio hosts, so the JVM screenshot tests render this
 * composable with a repository-seeded [GameApp] and empty action lambdas.
 */
@Composable
internal fun HallScreenContent(
    copy: GazeCopy,
    onClose: () -> Unit,
    onSelectTab: (HallTab) -> Unit,
    onSelectDifficulty: (io.github.boulea7.gazerepel.core.Difficulty) -> Unit,
    onRetry: () -> Unit,
    onStartRound: () -> Unit = {},
) {
    val app = GameApp.shared
    val fontMultiplier = app.settings.fontScale.multiplier
    val opaque = app.settings.reduceTransparency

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
            .padding(GazeTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
    ) {
        // Header + close.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = copy.hallTitle,
                    fontSize = GazeTokens.TitleSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightBold,
                    color = GazeTokens.InkPrimary,
                )
                Text(
                    text = copy.achievementProgress(app.profile.achievements.size, Achievements.ALL.size),
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.InkMuted,
                )
            }
            GazeGlassButton(
                text = copy.hallClose,
                onClick = onClose,
                fontMultiplier = fontMultiplier,
            )
        }

        GazeSegmented(
            options = listOf(
                HallTab.LEADERBOARD to copy.hallTabLeaderboard,
                HallTab.ACHIEVEMENTS to copy.hallTabAchievements,
            ),
            selected = app.hallTab,
            onSelect = onSelectTab,
            fontMultiplier = fontMultiplier,
            contentDescription = copy.hallTitle,
        )

        if (app.hallTab == HallTab.LEADERBOARD) {
            GazeSegmented(
                options = io.github.boulea7.gazerepel.core.Difficulty.entries
                    .map { it to copy.difficultyNames[it].orEmpty() },
                selected = app.hallDifficulty,
                onSelect = onSelectDifficulty,
                fontMultiplier = fontMultiplier,
                contentDescription = copy.hallTabLeaderboard,
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (app.dataError != null) {
                GazeStateCard(
                    title = copy.hallErrorTitle,
                    body = copy.hallErrorBody,
                    modifier = Modifier.fillMaxSize(),
                    retryLabel = copy.retryButton,
                    onRetry = onRetry,
                    fontMultiplier = fontMultiplier,
                )
            } else if (app.hallTab == HallTab.LEADERBOARD) {
                LeaderboardPane(copy = copy, fontMultiplier = fontMultiplier, opaque = opaque, onStartRound = onStartRound)
            } else {
                AchievementWall(copy = copy, fontMultiplier = fontMultiplier, opaque = opaque)
            }
        }

        // Lifetime totals footer.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TotalTile(copy.totalsRounds, app.profile.totals.rounds.toString(), fontMultiplier, opaque, Modifier.weight(1f))
            TotalTile(copy.totalsRepelled, app.profile.totals.repelled.toString(), fontMultiplier, opaque, Modifier.weight(1f))
            TotalTile(copy.totalsUltimates, app.profile.totals.ultimates.toString(), fontMultiplier, opaque, Modifier.weight(1f))
            TotalTile(copy.totalsShares, app.profile.totals.shares.toString(), fontMultiplier, opaque, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LeaderboardPane(
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
    onStartRound: () -> Unit,
) {
    val app = GameApp.shared
    // The CTA names the Hall's currently selected tier so the closed loop is
    // explicit: 用「标准」开一局 / Play Normal round (U5①).
    val difficultyName = copy.difficultyNames[app.hallDifficulty].orEmpty()
    val entries = app.board.entries
        .filter { it.difficulty == app.hallDifficulty }
        .sortedWith(
            compareByDescending<ScoreEntry> { it.score }
                .thenByDescending { it.maxCombo }
                .thenBy { it.atEpochMs },
        )
        .take(10)

    if (entries.isEmpty()) {
        GazeStateCard(
            title = copy.hallEmptyTitle,
            body = copy.hallEmptyBody,
            modifier = Modifier.fillMaxSize(),
            illustration = {
                Canvas(modifier = Modifier.size(120.dp)) {
                    drawBlobMark(
                        type = io.github.boulea7.gazerepel.core.BlobType.MONDAY,
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.42f,
                    )
                }
            },
            actionLabel = copy.hallStartWithDifficulty(difficultyName),
            onAction = onStartRound,
            fontMultiplier = fontMultiplier,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Column header. Uses the same horizontal padding and 8dp gaps as
        // RankRow so every column edge aligns with the data rows below.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeaderCell(copy.colRank, 40.dp)
            Box(modifier = Modifier.weight(1f)) {
                Text(copy.colTitle, fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier), color = GazeTokens.InkMuted, fontWeight = GazeTokens.WeightSemiBold)
            }
            HeaderCell(copy.colScore, 84.dp, Alignment.End)
            HeaderCell(copy.colRepelled, 64.dp, Alignment.End)
            HeaderCell(copy.colCombo, 64.dp, Alignment.End)
            HeaderCell(copy.colDate, 92.dp, Alignment.End)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(entries, key = { it.id }) { entry ->
                RankRow(entry = entry, rank = entries.indexOf(entry) + 1, copy = copy, fontMultiplier = fontMultiplier, opaque = opaque)
            }
        }
        // U5① primary CTA: start the selected-difficulty round from the board.
        // The list gives up one row of height (weighted) so the button always
        // stays visible above the lifetime-totals footer without overlap.
        GazePrimaryButton(
            text = copy.hallStartWithDifficulty(difficultyName),
            onClick = onStartRound,
            modifier = Modifier.fillMaxWidth(),
            fontMultiplier = fontMultiplier,
            leadingIcon = PicoIcons.Outlined.PlayerPlay,
        )
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, alignment: Alignment.Horizontal = Alignment.Start) {
    Box(modifier = Modifier.width(width), contentAlignment = when (alignment) {
        Alignment.End -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }) {
        Text(
            text = text,
            fontSize = GazeTokens.MetaSize.scaledBy(GameApp.shared.settings.fontScale.multiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = GazeTokens.InkMuted,
        )
    }
}

@Composable
private fun RankRow(
    entry: ScoreEntry,
    rank: Int,
    copy: GazeCopy,
    fontMultiplier: Float,
    opaque: Boolean,
) {
    val locale = GameApp.shared.settings.locale
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RankBadge(rank = rank)
        // The date is rendered once in the final Date column (same yyyy-MM-dd
        // value); a second date subtitle here was redundant visual noise.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = GazeStrings.titleText(entry.titleId, locale),
                fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = GazeTokens.InkPrimary,
                maxLines = 1,
            )
        }
        ValueCell(entry.score.toString(), 84.dp, GazeTokens.InkPrimary, fontMultiplier)
        ValueCell(entry.repelled.toString(), 64.dp, GazeTokens.InkSecondary, fontMultiplier)
        ValueCell(entry.maxCombo.toString(), 64.dp, GazeTokens.AccentStrong, fontMultiplier)
        ValueCell(GameDates.formatDate(entry.atEpochMs).take(10), 92.dp, GazeTokens.InkMuted, fontMultiplier, meta = true)
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val (bg, ink) = when (rank) {
        1 -> GazeTokens.Blob.AlarmFill to GazeTokens.Blob.AlarmInk
        2 -> GazeTokens.Blob.MondayFill to GazeTokens.Blob.MondayInk
        3 -> GazeTokens.Blob.DeadlineFill to GazeTokens.Blob.DeadlineInk
        else -> GazeTokens.Track to GazeTokens.InkMuted
    }
    // Plain colored fill chip (same primitive as SettlementCard's achievement
    // tile): gazeGlassSurface's opaque branch intentionally paints SolidSurface
    // and would swallow the macaron rank color passed as `fill`.
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rank.toString(),
            fontSize = GazeTokens.BodySize,
            fontWeight = GazeTokens.WeightBold,
            color = ink,
        )
    }
}

@Composable
private fun ValueCell(text: String, width: androidx.compose.ui.unit.Dp, color: androidx.compose.ui.graphics.Color, fontMultiplier: Float, meta: Boolean = false) {
    Box(modifier = Modifier.width(width), contentAlignment = Alignment.CenterEnd) {
        Text(
            text = text,
            fontSize = (if (meta) GazeTokens.MetaSize else GazeTokens.BodySize).scaledBy(fontMultiplier),
            fontWeight = if (meta) GazeTokens.WeightMedium else GazeTokens.WeightBold,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun AchievementWall(copy: GazeCopy, fontMultiplier: Float, opaque: Boolean) {
    val app = GameApp.shared
    // Candidate #2/#6/#11: three compact columns put all 12 achievements in a
    // single 3x4 viewport on the real 960x720dp Hall window (the old 2-column
    // grid clipped row 4 and hid rows 5-6 behind the totals footer).
    val gridState = rememberLazyGridState()
    val canScrollForward by remember { derivedStateOf { gridState.canScrollForward } }
    val fadeColor = if (opaque) GazeTokens.SolidSurface else Color(0xFFFDFBF7)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Achievements.ALL, key = { it.id }) { def ->
                val unlockedAt = app.profile.achievements[def.id]
                val unlocked = unlockedAt != null
                AchievementCard(
                    name = if (app.settings.locale == io.github.boulea7.gazerepel.core.LocaleTag.EN) def.en else def.zh,
                    desc = if (app.settings.locale == io.github.boulea7.gazerepel.core.LocaleTag.EN) def.enDesc else def.zhDesc,
                    unlocked = unlocked,
                    unlockedDate = unlockedAt?.let { GameDates.formatDate(it) },
                    fontMultiplier = fontMultiplier,
                    opaque = opaque,
                )
            }
        }

        // Bottom fade signals more rows when the grid actually scrolls (large
        // font tier / reduced viewport); identical language to SettlementCard.
        if (canScrollForward) {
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
}

@Composable
private fun AchievementCard(
    name: String,
    desc: String,
    unlocked: Boolean,
    unlockedDate: String?,
    fontMultiplier: Float,
    opaque: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // D-pad / Tab can reach all 12 cards (spatial focus parity).
            .focusable()
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = if (unlocked) GazeTokens.GlassCard else GazeTokens.GlassPillSoft,
                opaque = opaque,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Plain soft-fill icon tile (same pattern as SettlementCard's new
        // achievement tile); an opaque gazeGlassSurface would replace the
        // SuccessSoft/Track fill with SolidSurface and erase the color coding.
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(GazeTokens.RadiusIcon))
                .background(if (unlocked) GazeTokens.SuccessSoft else GazeTokens.Track),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (unlocked) PicoIcons.Outlined.CheckCircle else PicoIcons.Outlined.Lock,
                contentDescription = name,
                tint = if (unlocked) GazeTokens.Success else GazeTokens.InkMuted,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                text = name,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightSemiBold,
                color = if (unlocked) GazeTokens.InkPrimary else GazeTokens.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = desc,
                fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                fontWeight = GazeTokens.WeightRegular,
                color = GazeTokens.InkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (unlocked && unlockedDate != null) {
                Text(
                    text = unlockedDate,
                    fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
                    fontWeight = GazeTokens.WeightMedium,
                    color = GazeTokens.SuccessStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TotalTile(label: String, value: String, fontMultiplier: Float, opaque: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusRow),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightBold,
            color = GazeTokens.AccentStrong,
        )
        Text(
            text = label,
            fontSize = GazeTokens.MetaSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightMedium,
            color = GazeTokens.InkMuted,
        )
    }
}
