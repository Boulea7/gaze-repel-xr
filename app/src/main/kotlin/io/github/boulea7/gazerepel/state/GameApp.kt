package io.github.boulea7.gazerepel.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.DailyChallenge
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GamePhase
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.GameRules
import io.github.boulea7.gazerepel.core.Leaderboard
import io.github.boulea7.gazerepel.core.Profile
import io.github.boulea7.gazerepel.core.RecordedRound
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.core.Settings
import io.github.boulea7.gazerepel.data.MediaStoreSaver
import io.github.boulea7.gazerepel.data.SettingsStore
import io.github.boulea7.gazerepel.data.ShareCardRenderer
import io.github.boulea7.gazerepel.i18n.GazeStrings
import java.time.LocalDate

/** Tabs of the independent GazeRepelHall window. */
enum class HallTab { LEADERBOARD, ACHIEVEMENTS }

/** A transient toast rendered by the main window ToastHost. */
data class ToastData(val id: Long, val message: String)

/** Outcome of the background share-card save. */
sealed interface ShareSaveOutcome {
    data class Success(val newAchievementNames: List<String>) : ShareSaveOutcome
    data object Failure : ShareSaveOutcome
}

/**
 * Process-wide singleton state controller (SPEC §5 state sharing).
 *
 * All spatial containers run in the same process and Application; the main
 * window and the independent `GazeRepelHall` WindowContainer read the same
 * Compose state here, so a freshly settled round is visible in the Hall on the
 * next recomposition. The singleton never holds an Activity/View; only the
 * application context and the file-backed [GameRepository].
 *
 * The Android 13+ `OnBackInvokedCallback` in LaunchActivity delegates here; the
 * active GameScreen registers [gameBackHandler] to implement the
 * 设置层 → 暂停层 → 主菜单 → 退出 hierarchy.
 */
class GameApp {

    lateinit var appContext: Context
        private set

    lateinit var repository: GameRepository
        private set

    private lateinit var settingsStore: SettingsStore

    /** Persisted user settings, observed by every screen/window. */
    var settings by mutableStateOf(Settings())
        private set

    /** Leaderboard + profile snapshots observed by the Hall and settlement. */
    var board by mutableStateOf(Leaderboard())
        private set

    var profile by mutableStateOf(Profile())
        private set

    /** Non-null when local JSON loading failed after quarantine; Hall shows the error state. */
    var dataError by mutableStateOf<String?>(null)
        private set

    /** The active round session; null on HOME. */
    var session by mutableStateOf<RoundSession?>(null)
        private set

    /**
     * ISO local-date key of the active daily challenge round, or null for
     * normal / typed-code rounds. Set by [startDailyChallenge], cleared by
     * [startRound] and [exitToHome]; the settlement flow uses it to fold the
     * score into [Profile.dailyBest] and to label the result/share card.
     */
    var activeDailyKey by mutableStateOf<String?>(null)
        private set

    /** The latest recorded settlement, shown by the settlement card. Cleared on start/home. */
    var lastSettlement by mutableStateOf<RecordedRound?>(null)
        private set

    /** Whether the latest settled round is the #1 row of its difficulty board. */
    var lastNewRecord by mutableStateOf(false)
        private set

    var shareBusy by mutableStateOf(false)
        private set

    var toast by mutableStateOf<ToastData?>(null)
        private set

    /** Right-side settings Subwindow of the main window. */
    var settingsOpen by mutableStateOf(false)
        private set

    /** Hall selection state (source of truth for both the Bundle and live sync). */
    var hallTab by mutableStateOf(HallTab.LEADERBOARD)
        private set

    var hallDifficulty by mutableStateOf(Difficulty.NORMAL)
        private set

    var hallOpen by mutableStateOf(false)
        private set

    /** Registered by the composed GameScreen; implements game-layer back routing. */
    var gameBackHandler: (() -> Boolean)? = null

    /**
     * Registered by the independent Hall window's composition; implements the
     * Hall-layer back routing (close the Hall window instead of finishing the
     * whole Activity when the Hall is the focused window).
     */
    var hallBackHandler: (() -> Boolean)? = null

    fun bootstrap(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        settingsStore = SettingsStore(
            appContext.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE),
        )
        settings = settingsStore.load(appContext)
        repository = GameRepository(appContext.filesDir)
        refreshData()
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val next = transform(settings)
        settings = next
        if (::settingsStore.isInitialized) settingsStore.save(next)
    }

    fun selectHallTab(tab: HallTab) {
        hallTab = tab
    }

    fun selectHallDifficulty(difficulty: Difficulty) {
        hallDifficulty = difficulty
    }

    fun markHallOpened() {
        hallOpen = true
    }

    fun markHallClosed() {
        hallOpen = false
    }

    fun openSettings() {
        settingsOpen = true
    }

    fun closeSettings() {
        settingsOpen = false
    }

    fun showToast(message: String) {
        toast = ToastData(toastId++ , message)
    }

    fun clearToast(id: Long) {
        if (toast?.id == id) toast = null
    }

    /**
     * Starts a fresh round. When [seed] is null (the normal menu / replay /
     * restart paths) a fresh random seed is drawn via [ChallengeCode.newSeed];
     * a challenge entry passes the decoded seed so the [WaveDirector] plan is
     * identical to the challenger's round. Any daily context is cleared.
     */
    fun startRound(
        difficulty: Difficulty = settings.defaultDifficulty,
        seed: Long? = null,
    ) {
        lastSettlement = null
        lastNewRecord = false
        toast = null
        activeDailyKey = null
        val roundSeed = seed ?: ChallengeCode.newSeed()
        session = RoundSession(
            difficulty = difficulty,
            seed = roundSeed,
        )
    }

    /**
     * Starts the 每日挑战 daily round for [date] (defaults to the device's
     * local today): the fixed [DailyChallenge.DAILY_DIFFICULTY] with the
     * deterministic date-derived seed, so every device on the same date plays
     * the exact same waves. The date key is remembered for the per-date best
     * score and the result/share-card date line.
     */
    fun startDailyChallenge(date: LocalDate = LocalDate.now()) {
        lastSettlement = null
        lastNewRecord = false
        toast = null
        val key = DailyChallenge.dateKey(date)
        activeDailyKey = key
        session = RoundSession(
            difficulty = DailyChallenge.DAILY_DIFFICULTY,
            seed = DailyChallenge.seedForDate(date),
            dailyDateKey = key,
        )
    }

    /**
     * Parses a shareable `GR-XXXX-XXXX` challenge code and starts the exact
     * same-seed round on the code's difficulty. Returns the decoded challenge
     * (and has already started the session) on success, null for an invalid
     * code without touching the current session.
     */
    fun startChallenge(rawCode: String): ChallengeCode.Challenge? =
        ChallengeCode.parse(rawCode)?.also { challenge ->
            startRound(challenge.difficulty, challenge.seed)
        }

    /** Leaves the active round back to HOME (drops the engine). */
    fun exitToHome() {
        session = null
        lastSettlement = null
        lastNewRecord = false
        activeDailyKey = null
        gameBackHandler = null
    }

    /**
     * Records a settled round into JSON + observable state. Persistence is
     * failure-isolated: an IOException from the atomic JSON stores must never
     * propagate into the frame-loop coroutine (which would freeze the canvas or
     * crash at the end of a round). On failure the engine result is still exposed
     * via a fallback [RecordedRound] so the settlement card renders, [dataError]
     * is set for the Hall error state and the caller shows a save-failed toast.
     * Returns the recorded round on success, null when persistence failed.
     *
     * When [dailyDateKey] is non-null (a 每日挑战 round), the score is also
     * folded into [Profile.dailyBest] (max per date) before the observable
     * profile is published, so the settlement card and the menu entry show
     * today's best.
     *
     * Callers invoke this on [kotlinx.coroutines.Dispatchers.IO] so the disk
     * writes never run on the frame/main thread.
     */
    fun recordSettlement(result: RoundResult, dailyDateKey: String? = null): RecordedRound? {
        return try {
            val recorded = repository.recordRound(result)
            var updatedProfile = recorded.profile
            if (dailyDateKey != null) {
                updatedProfile = repository.recordDailyBest(dailyDateKey, result.stats.score)
            }
            board = recorded.leaderboard
            profile = updatedProfile
            lastSettlement = recorded.copy(profile = updatedProfile)
            lastNewRecord = isTopRank(result)
            lastSettlement
        } catch (t: Throwable) {
            dataError = t.message ?: "storage unavailable"
            lastSettlement = RecordedRound(
                result = result,
                leaderboard = board,
                profile = profile,
                newAchievements = emptyList(),
            )
            lastNewRecord = false
            null
        }
    }

    fun refreshData() {
        if (!::repository.isInitialized) return
        try {
            board = repository.loadLeaderboard()
            profile = repository.loadProfile()
            dataError = null
        } catch (t: Throwable) {
            dataError = t.message ?: "storage unavailable"
        }
    }

    /**
     * Persists the first-round coach completion (called from the GameScreen
     * IO coroutine on dismiss / SUCCESS auto-finish). Failure is isolated like
     * [recordSettlement]: the in-memory coach state still hides the bubble for
     * this round, and a storage error is surfaced via [dataError].
     */
    fun completeCoachGuide() {
        try {
            profile = repository.markCoachCompleted()
        } catch (t: Throwable) {
            dataError = t.message ?: "storage unavailable"
        }
    }

    /**
     * Renders and saves the share card off the main thread (call from an IO
     * dispatcher). Updates the share counter / achievements on success.
     */
    fun saveShareCard(result: RoundResult): ShareSaveOutcome {
        if (shareBusy) return ShareSaveOutcome.Failure
        shareBusy = true
        return try {
            val isNewRecord = isTopRank(result)
            // A daily round prints its date key and the persisted per-date best
            // (which already includes this just-recorded score).
            val daily = activeDailyKey?.let { key ->
                ShareCardRenderer.DailyCardInfo(
                    dateKey = key,
                    bestScore = profile.dailyBest[key] ?: result.stats.score,
                )
            }
            val bitmap = ShareCardRenderer.render(
                result = result,
                locale = settings.locale,
                isNewRecord = isNewRecord,
                daily = daily,
            )
            // The share card is a 1080x1350 ARGB_8888 bitmap (~5.8 MB native
            // memory). Recycle on every exit path — including a throw from the
            // MediaStore write or the profile update — so a long session with
            // repeated share saves cannot leak bitmap memory.
            val outcome = try {
                val fileName = "GazeRepel_${result.sessionId.take(8)}.png"
                val uri = MediaStoreSaver.saveShareCard(appContext, bitmap, fileName)
                if (uri == null) {
                    ShareSaveOutcome.Failure
                } else {
                    val recordedShare = repository.recordShareSaved()
                    profile = recordedShare.profile
                    ShareSaveOutcome.Success(
                        newAchievementNames = recordedShare.newAchievements.map {
                            if (settings.locale.id == "en") it.en else it.zh
                        },
                    )
                }
            } finally {
                bitmap.recycle()
            }
            outcome
        } catch (t: Throwable) {
            ShareSaveOutcome.Failure
        } finally {
            shareBusy = false
        }
    }

    /** True when the just-settled session is the #1 row of its difficulty board. */
    private fun isTopRank(result: RoundResult): Boolean {
        val top = board.entries
            .filter { it.difficulty == result.difficulty }
            .sortedWith(
                compareByDescending<io.github.boulea7.gazerepel.core.ScoreEntry> { it.score }
                    .thenByDescending { it.maxCombo }
                    .thenBy { it.atEpochMs },
            )
            .take(Leaderboard.TOP_PER_DIFFICULTY)
        return top.firstOrNull()?.id == result.sessionId
    }

    /**
     * Back hierarchy (SPEC §4.2): settings layer first, then the independent
     * Hall window (its own back handler closes only that window), then the
     * active game layer (pause/resume/countdown/settled→home), then false so
     * the Activity closes the app at HOME.
     */
    fun handleBackNavigation(): Boolean {
        if (settingsOpen) {
            closeSettings()
            return true
        }
        val hallHandler = hallBackHandler
        if (hallHandler != null && hallOpen) return hallHandler()
        val handler = gameBackHandler
        if (handler != null) return handler()
        return false
    }

    /**
     * Keyboard / automation equivalent (SPEC §6): arrows/Tab-cycle the virtual
     * crosshair among alive blobs, Space/Enter submit a repel, E/F release the
     * ultimate. Routed both from the GameScreen `onKeyEvent` and from
     * LaunchActivity.dispatchKeyEvent so `adb shell input keyevent` stability
     * scripts drive the full loop. Returns true when the key was consumed.
     */
    fun handleGameKeyCode(keyCode: Int): Boolean {
        val current = session ?: return false
        val engine = current.engine
        val live = engine.phase == GamePhase.PLAYING || engine.phase == GamePhase.COUNTDOWN
        return when (keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
            android.view.KeyEvent.KEYCODE_DPAD_DOWN,
            android.view.KeyEvent.KEYCODE_TAB -> {
                if (live) {
                    engine.cycleHoverTarget(forward = true)
                    true
                } else {
                    false
                }
            }

            android.view.KeyEvent.KEYCODE_DPAD_LEFT,
            android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                if (live) {
                    engine.cycleHoverTarget(forward = false)
                    true
                } else {
                    false
                }
            }

            android.view.KeyEvent.KEYCODE_SPACE,
            android.view.KeyEvent.KEYCODE_ENTER -> {
                if (engine.phase == GamePhase.PLAYING) {
                    engine.repel()
                    true
                } else {
                    false
                }
            }

            android.view.KeyEvent.KEYCODE_E,
            android.view.KeyEvent.KEYCODE_F -> {
                if (engine.phase == GamePhase.PLAYING) {
                    // Empty-field ultimate is a no-op at the engine level; give
                    // keyboard/automation users the same hint as the button.
                    if (engine.activeBlobCount() > 0) {
                        engine.activateUltimate()
                    } else if (engine.energy >= GameRules.ULTIMATE_ENERGY_MAX) {
                        showToast(GazeStrings.forLocale(settings.locale).ultimateNoTargets)
                    }
                    true
                } else {
                    false
                }
            }

            else -> false
        }
    }

    companion object {
        val shared: GameApp = GameApp()
        private var toastId: Long = 0L
    }
}
