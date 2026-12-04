package io.github.boulea7.gazerepel.ui.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import io.github.boulea7.gazerepel.core.BlobState
import io.github.boulea7.gazerepel.core.BlobType
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.CoachGuide
import io.github.boulea7.gazerepel.core.CoachStage
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GameEvent
import io.github.boulea7.gazerepel.core.GamePhase
import io.github.boulea7.gazerepel.core.GameRules
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.state.HudSnapshot
import io.github.boulea7.gazerepel.state.RoundSession
import io.github.boulea7.gazerepel.spatial.GameFeedback
import io.github.boulea7.gazerepel.ui.hall.openGazeHall
import io.github.boulea7.gazerepel.state.HallTab
import io.github.boulea7.gazerepel.tokens.GazeTokens
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

/**
 * The full-screen game stage for one round (SPEC §4–§6):
 *  - a fixed-step frame loop drives [io.github.boulea7.gazerepel.core.GameEngine]
 *    with clamped dt and drains [GameEvent]s into haptics / CC0 audio / FX;
 *  - [GameCanvas] renders the world and [BlobHitLayer] provides gaze/ray/pinch
 *    hit boxes;
 *  - HUD, countdown, milestone banner, ultimate button, pause and settlement
 *    overlays;
 *  - keyboard equivalence (arrows cycle the virtual crosshair, Space/Enter
 *    repel, E/F ultimate) and the Activity back hierarchy via GameApp.
 */
@Composable
fun GameScreen(
    session: RoundSession,
    feedback: GameFeedback,
    onExitHome: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = GameApp.shared
    val engine = session.engine
    val copy = GazeStrings.forLocale(app.settings.locale)
    // The long-lived frame-loop coroutine must read the latest locale instead
    // of the copy captured at first composition (language switches happen in the
    // pause → settings subwindow while this effect keeps running).
    val copyState = rememberUpdatedState(copy)
    val fontMultiplier = app.settings.fontScale.multiplier
    val reducedMotion = app.settings.reducedMotion
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()

    // HUD / pause-overlay entry to the independent Hall window: freeze the
    // round first (the Hall is a separate OS window with its own back handler).
    val openHallFromGame: () -> Unit = {
        feedback.uiClick()
        engine.pause()
        feedback.pauseAudio()
        openGazeHall(
            navigator = navigator,
            tab = HallTab.LEADERBOARD,
            difficulty = engine.difficulty,
        )
    }

    val fx = remember(engine) { FxState() }
    var stageSize by remember(engine) { mutableStateOf(Size.Zero) }
    var frameTick by remember(engine) { mutableLongStateOf(0L) }

    // First-round contextual gaze coach (candidate #3). The guide is tied to the
    // engine/round: a restart creates a fresh guide, but the persisted
    // Profile.coachCompleted flag suppresses it for returning players.
    val coachGuide = remember(engine) { CoachGuide() }
    var coachStage by remember(engine) { mutableStateOf(CoachStage.HIDDEN) }

    // The SUCCESS beat auto-completes after 2.2s and is persisted off the main
    // thread; the dismiss button completes immediately via the overlay callback.
    LaunchedEffect(coachStage) {
        if (coachStage == CoachStage.SUCCESS) {
            delay(2200)
            coachStage = coachGuide.finishSuccess()
            withContext(Dispatchers.IO) { app.completeCoachGuide() }
        }
    }

    // Register the game-layer back handler (settings layer is handled by GameApp first).
    DisposableEffect(engine) {
        val handler: () -> Boolean = {
            when (engine.phase) {
                GamePhase.PLAYING -> {
                    engine.pause()
                    feedback.pauseAudio()
                    true
                }

                GamePhase.PAUSED -> {
                    engine.resume()
                    feedback.resumeAudio()
                    true
                }

                GamePhase.COUNTDOWN, GamePhase.SETTLED -> {
                    onExitHome()
                    true
                }

                GamePhase.HOME -> false
            }
        }
        app.gameBackHandler = handler
        onDispose {
            if (app.gameBackHandler === handler) app.gameBackHandler = null
        }
    }

    // Key events are routed at the Activity boundary (LaunchActivity.dispatchKeyEvent)
    // so the keyboard / adb automation path works without stealing focus on open
    // (spatial-lint SP-A11Y-001); this Compose handler remains as a local backup.

    // Fixed-step-ish frame loop: dt clamped to 50 ms inside the engine.
    // Render/HUD work is gated by phase + FX activity so a paused or fully
    // settled stage does not keep redrawing all blob vectors at refresh rate.
    LaunchedEffect(engine) {
        var lastNanos = withFrameNanos { it }
        var lastPublishedPhase = engine.phase
        while (true) {
            val nowNanos = withFrameNanos { it }
            val dtMs = ((nowNanos - lastNanos) / 1_000_000L).coerceIn(0L, GameRules.MAX_FRAME_DT_MS)
            lastNanos = nowNanos

            val events = engine.step(dtMs)
            if (events.isNotEmpty()) {
                handleGameEvents(
                    events = events,
                    session = session,
                    fx = fx,
                    stageSize = stageSize,
                    feedback = feedback,
                    scope = scope,
                    copy = copyState.value,
                    coachGuide = coachGuide,
                    onCoachStageChanged = { coachStage = it },
                    onRoundSettled = { result ->
                        feedback.settle()
                        // Disk persistence runs off the frame/main thread and is
                        // failure-isolated inside GameApp.recordSettlement.
                        scope.launch {
                            val recorded = withContext(Dispatchers.IO) {
                                app.recordSettlement(result, dailyDateKey = session.dailyDateKey)
                            }
                            if (recorded == null) {
                                app.showToast(copyState.value.settlementSaveFailedToast)
                            } else if (recorded.newAchievements.isNotEmpty()) {
                                delay(700)
                                feedback.achievement()
                            }
                        }
                    },
                )
            }

            val phase = engine.phase
            val fxWasBusy = fx.particles.isNotEmpty() ||
                fx.shockwaves.isNotEmpty() || fx.banner != null
            if (phase != GamePhase.PAUSED) fx.advance(dtMs)
            val fxBusy = fx.particles.isNotEmpty() ||
                fx.shockwaves.isNotEmpty() || fx.banner != null
            val phaseChanged = phase != lastPublishedPhase
            // Every simulation frame ticks; PAUSED only publishes the transition
            // (so the overlay appears) and then stays frozen; SETTLED keeps
            // ticking until the last particle / shockwave / banner drains, with
            // one final tick on the drain frame to clear the canvas.
            val animating = phase == GamePhase.COUNTDOWN ||
                phase == GamePhase.PLAYING ||
                (phase == GamePhase.SETTLED && (fxWasBusy || fxBusy))
            if (phaseChanged || animating) {
                session.publishHud(buildGameHud(engine))
                frameTick += 1L
                lastPublishedPhase = phase
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusTarget()
            .onKeyEvent { event ->
                // The PICO Compose fork wraps android.view.KeyEvent; route by
                // stable key codes so the keyboard / automation path is robust.
                val native = event.nativeKeyEvent
                if (native.action != android.view.KeyEvent.ACTION_DOWN) return@onKeyEvent false
                app.handleGameKeyCode(native.keyCode)
            },
    ) {
        // The persistent playing stack (stage canvas, hit layer, HUD top bar,
        // milestone banner and ultimate button) is extracted as
        // [GamePlayingContent] so the JVM screenshot tests render the exact same
        // tree with a driven sample engine and empty action lambdas.
        GamePlayingContent(
            session = session,
            fx = fx,
            copy = copy,
            fontMultiplier = fontMultiplier,
            reducedMotion = reducedMotion,
            stageSize = stageSize,
            frameTick = frameTick,
            onStageSizeChanged = { stageSize = it },
            onOpenHall = openHallFromGame,
            onPause = {
                feedback.uiClick()
                engine.pause()
                feedback.pauseAudio()
            },
            onRepel = { blobId -> engine.repel(blobId) },
            onUltimateClick = {
                // The ultimate button stays clickable while charging; the engine
                // no-ops below full energy, so give gaze/click users an explicit
                // energy toast + click feedback instead of a dead press.
                when {
                    engine.energy < GameRules.ULTIMATE_ENERGY_MAX -> {
                        feedback.uiClick()
                        app.showToast(copy.ultimateCharging(engine.energy))
                    }
                    engine.activeBlobCount() > 0 -> engine.activateUltimate()
                    else -> app.showToast(copy.ultimateNoTargets)
                }
            },
        )

        // Countdown.
        if (session.hud.phase == GamePhase.COUNTDOWN) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CountdownOverlay(second = session.hud.countdownSecond, copy = copy, fontMultiplier = fontMultiplier)
            }
        }

        // First-round gaze coach bubble (candidate #3). Hidden once the profile
        // flag is set; only shown while PLAYING so pause / settlement hide it
        // (the stage state is retained and resumes with the round). The bubble
        // now lives in the TOP safety slot (interaction I02 / onboarding U12):
        // TopCenter with top=196dp clears the HUD score pill (bottom ~84dp) and
        // the milestone banner slot (top=108dp, ~76dp tall -> bottom ~184dp),
        // while the card bottom stays around y<600px@2x — well above the
        // blob/charge-ring band at y>=739px that the old bottom=196 slot
        // (card at ~y784-974) used to cover.
        if (!app.profile.coachCompleted &&
            coachStage != CoachStage.HIDDEN &&
            session.hud.phase == GamePhase.PLAYING
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                CoachBubble(
                    stage = coachStage,
                    copy = copy,
                    fontMultiplier = fontMultiplier,
                    opaque = app.settings.reduceTransparency,
                    onDismiss = {
                        coachStage = coachGuide.dismiss()
                        scope.launch {
                            withContext(Dispatchers.IO) { app.completeCoachGuide() }
                        }
                    },
                    modifier = Modifier.padding(top = 196.dp, start = 24.dp, end = 24.dp),
                )
            }
        }

        // Pause layer.
        if (session.hud.phase == GamePhase.PAUSED) {
            PauseOverlay(
                copy = copy,
                fontMultiplier = fontMultiplier,
                onResume = {
                    feedback.uiClick()
                    engine.resume()
                    feedback.resumeAudio()
                },
                onRestart = {
                    feedback.uiConfirm()
                    // A daily round restarts the same date-seeded plan so the
                    // player can beat today's best; normal rounds draw a new seed.
                    val dailyKey = session.dailyDateKey
                    if (dailyKey != null) {
                        app.startDailyChallenge(java.time.LocalDate.parse(dailyKey))
                    } else {
                        app.startRound(engine.difficulty)
                    }
                },
                onSettings = { app.openSettings() },
                onOpenHall = openHallFromGame,
                onHome = {
                    feedback.uiClick()
                    onExitHome()
                },
            )
        }

        // Settlement layer.
        val recorded = app.lastSettlement
        if (recorded != null && engine.phase == GamePhase.SETTLED) {
            val dailyKey = session.dailyDateKey
            val dailyStrip = dailyKey?.let { key ->
                copy.dailyResultStrip(
                    key,
                    app.profile.dailyBest[key] ?: recorded.result.stats.score,
                )
            }
            SettlementCard(
                recorded = recorded,
                isNewRecord = app.lastNewRecord,
                copy = copy,
                fontMultiplier = fontMultiplier,
                shareBusy = app.shareBusy,
                challengeCode = ChallengeCode.codeFor(recorded.result),
                dailyStrip = dailyStrip,
                onSaveShare = {
                    scope.launch {
                        val outcome = withContext(Dispatchers.IO) {
                            app.saveShareCard(recorded.result)
                        }
                        when (outcome) {
                            is io.github.boulea7.gazerepel.state.ShareSaveOutcome.Success -> {
                                feedback.uiConfirm()
                                if (outcome.newAchievementNames.isNotEmpty()) {
                                    feedback.achievement()
                                    app.showToast(
                                        copy.shareAchievementToast(
                                            outcome.newAchievementNames.joinToString("、"),
                                        ),
                                    )
                                } else {
                                    app.showToast(copy.shareSavedToast)
                                }
                            }

                            io.github.boulea7.gazerepel.state.ShareSaveOutcome.Failure -> {
                                app.showToast(copy.shareFailedToast)
                            }
                        }
                    }
                },
                onReplay = {
                    feedback.uiConfirm()
                    val dailyKey = session.dailyDateKey
                    if (dailyKey != null) {
                        app.startDailyChallenge(java.time.LocalDate.parse(dailyKey))
                    } else {
                        app.startRound(recorded.result.difficulty)
                    }
                },
                onViewHall = {
                    feedback.uiClick()
                    openGazeHall(
                        navigator = navigator,
                        tab = HallTab.LEADERBOARD,
                        difficulty = recorded.result.difficulty,
                    )
                },
                onViewAchievements = {
                    feedback.uiClick()
                    openGazeHall(
                        navigator = navigator,
                        tab = HallTab.ACHIEVEMENTS,
                        difficulty = recorded.result.difficulty,
                    )
                },
                onHome = {
                    feedback.uiClick()
                    onExitHome()
                },
            )
        }
    }
}

/**
 * The persistent in-round render stack extracted from [GameScreen]: the
 * [GameCanvas] world, the transparent [BlobHitLayer], the [GameHudTopBar], the
 * milestone/go banner and the bottom [UltimateButton]. It contains no frame
 * loop, navigator or Spatial locals, so the JVM screenshot tests can host the
 * exact production tree with a driven [RoundSession] and empty actions.
 * Countdown / pause / settlement overlays stay in [GameScreen] (and the
 * settlement card is rendered directly by its own screenshot host).
 */
@Composable
internal fun GamePlayingContent(
    session: RoundSession,
    fx: FxState,
    copy: GazeCopy,
    fontMultiplier: Float,
    reducedMotion: Boolean,
    stageSize: Size,
    frameTick: Long,
    onStageSizeChanged: (Size) -> Unit,
    onOpenHall: () -> Unit,
    onPause: () -> Unit,
    onRepel: (Long) -> Unit,
    onUltimateClick: () -> Unit,
) {
    val engine = session.engine
    Box(modifier = Modifier.fillMaxSize()) {
        GameCanvas(
            engine = engine,
            fx = fx,
            frameTick = frameTick,
            reducedMotion = reducedMotion,
            onSizeChanged = onStageSizeChanged,
            modifier = Modifier.fillMaxSize(),
        )

        BlobHitLayer(
            session = session,
            stageSize = stageSize,
            onRepel = onRepel,
        )

        GameHudTopBar(
            hud = session.hud,
            copy = copy,
            fontMultiplier = fontMultiplier,
            reducedMotion = reducedMotion,
            onOpenHall = onOpenHall,
            onPause = onPause,
        )

        // Milestone / go banner under the top bar.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.padding(top = 108.dp)) {
                MilestoneBannerView(banner = fx.banner, copy = copy, fontMultiplier = fontMultiplier)
            }
        }

        // Ultimate button above the bottom Augment capsule reserve.
        if (session.hud.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp),
            ) {
                UltimateButton(
                    ready = session.hud.ultimateReady,
                    energy = session.hud.energy,
                    screenFull = session.hud.screenFull,
                    reducedMotion = reducedMotion,
                    onClick = onUltimateClick,
                    copy = copy,
                    fontMultiplier = fontMultiplier,
                )
            }
        }
    }
}

/** Builds the immutable HUD snapshot published each simulation frame. */
internal fun buildGameHud(engine: io.github.boulea7.gazerepel.core.GameEngine): HudSnapshot {
    val targeted = engine.allBlobs().firstOrNull { it.state == BlobState.TARGETED }
    return HudSnapshot(
        phase = engine.phase,
        countdownSecond = engine.countdownSecond,
        timeRemainingMs = engine.timeRemainingMs,
        score = engine.score,
        combo = engine.combo,
        maxCombo = engine.maxCombo,
        calm = engine.calm,
        energy = engine.energy,
        screenFull = engine.isScreenFull(),
        lockedType = targeted?.type,
        lockedCharge = targeted?.charge ?: 0f,
        activeCount = engine.activeBlobCount(),
    )
}

/**
 * Drains engine events into feedback + FX. All platform calls are defensive
 * inside [GameFeedback]; FX coordinates use the current stage size.
 */
private fun handleGameEvents(
    events: List<GameEvent>,
    session: RoundSession,
    fx: FxState,
    stageSize: Size,
    feedback: GameFeedback,
    scope: kotlinx.coroutines.CoroutineScope,
    copy: GazeCopy,
    coachGuide: CoachGuide? = null,
    onCoachStageChanged: (CoachStage) -> Unit = {},
    onRoundSettled: (io.github.boulea7.gazerepel.core.RoundResult) -> Unit,
) {
    val engine = session.engine
    val strings = copy

    fun blobCenter(blobId: Long): Offset? {
        if (stageSize == Size.Zero) return null
        val blob = engine.allBlobs().firstOrNull { it.id == blobId } ?: return null
        return StageGeometry.center(stageSize, blob, engine.playTimeMs)
    }

    /**
     * Normalized horizontal play-area position (0 far left .. 1 far right) of
     * the blob at [blobId], derived from the same [StageGeometry] x fraction
     * used by the Canvas/hit boxes (lane + wobble). Falls back to the deterministic
     * lane and finally center when the stage size or blob is unavailable; the pan
     * math clamps anyway.
     */
    fun blobXNorm(blobId: Long): Float {
        val blob = engine.allBlobs().firstOrNull { it.id == blobId }
        if (blob == null) return GameFeedback.CENTER_X_NORM
        if (stageSize == Size.Zero || stageSize.width <= 0f) return blob.laneX.coerceIn(0f, 1f)
        val xFraction = StageGeometry.center(stageSize, blob, engine.playTimeMs).x / stageSize.width
        return xFraction.coerceIn(0f, 1f)
    }

    for (event in events) {
        // The coach state machine observes the same event stream before the
        // feedback/FX when-branch; its stage drives the CoachBubble overlay.
        coachGuide?.let { onCoachStageChanged(it.onEvent(event)) }
        when (event) {
            is GameEvent.RoundStarted -> fx.showBanner(strings.goBanner)

            is GameEvent.ChargeFull -> {
                feedback.chargeFull()
                val chargedBlob = engine.allBlobs().firstOrNull { it.id == event.blobId }
                blobCenter(event.blobId)?.let { c ->
                    fx.burst(
                        c.x,
                        c.y,
                        GazeTokens.Blob.ink(chargedBlob?.type ?: BlobType.OVERTIME),
                        count = 8,
                        power = 0.6f,
                    )
                }
            }

            is GameEvent.BlobRepelled -> {
                val outcome = event.outcome
                // Ultimate-cleared blobs share one whoosh/haptic from UltimateReleased.
                // The single-blob hit boing is stereo-panned from the victim's x.
                if (!outcome.viaUltimate) feedback.repel(outcome.blobId, blobXNorm(outcome.blobId))
                blobCenter(outcome.blobId)?.let { c ->
                    val blob = engine.allBlobs().firstOrNull { it.id == outcome.blobId }
                    val radius = blob?.let { StageGeometry.radiusPx(stageSize, it) } ?: 40f
                    fx.burst(c.x, c.y, GazeTokens.Blob.fill(outcome.type), count = if (outcome.perfect) 22 else 14)
                    fx.scoreFloat(c.x, c.y - radius, "+${outcome.scoreGained}", GazeTokens.AccentStrong)
                }
            }

            is GameEvent.ComboMilestone -> {
                feedback.milestone()
                scope.launch {
                    delay(120)
                    feedback.milestoneSecondPulse()
                }
                val text = when (event.combo) {
                    5 -> strings.milestone5
                    10 -> strings.milestone10
                    else -> strings.milestoneGeneric(event.combo)
                }
                fx.showBanner(text, sub = if (event.bonus > 0) "+${event.bonus}" else null)
            }

            is GameEvent.BlobEscaped -> {
                feedback.escape(event.blobId, blobXNorm(event.blobId))
                blobCenter(event.blobId)?.let { c ->
                    fx.burst(c.x, c.y, GazeTokens.Blob.ink(event.type), count = 10, power = 0.5f)
                }
            }

            is GameEvent.UltimateReleased -> {
                feedback.ultimate()
                scope.launch {
                    delay(70)
                    feedback.ultimateSecondPulse()
                }
                val center = Offset(stageSize.width / 2f, stageSize.height * 0.45f)
                fx.shockwave(center.x, center.y, maxOf(stageSize.width, stageSize.height) * 0.78f)
                for (outcome in event.outcomes) {
                    blobCenter(outcome.blobId)?.let { c ->
                        fx.burst(c.x, c.y, GazeTokens.Blob.fill(outcome.type), count = 10, power = 1.2f)
                    }
                }
            }

            is GameEvent.PhaseChanged -> {
                when (event.phase) {
                    GamePhase.PAUSED -> feedback.pauseAudio()
                    GamePhase.PLAYING -> feedback.resumeAudio()
                    else -> Unit
                }
            }

            is GameEvent.RoundSettled -> {
                // The screen owns persistence (IO dispatcher + failure toast)
                // and the delayed achievement jingle based on the record.
                onRoundSettled(event.result)
            }

            is GameEvent.CountdownTick, is GameEvent.TargetLocked -> Unit
        }
    }
}
