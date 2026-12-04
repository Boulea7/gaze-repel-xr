package io.github.boulea7.gazerepel.audio

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Short-cue player for Gaze Repel built on [SoundPool] (low latency, concurrent
 * short sounds). Every cue is a CC0 file copied under `assets/audio/game/` and
 * registered in `ASSET_CREDITS.md`; there is no network audio and no bundled
 * music. Playback is gated by the Settings sound switch + master volume at the
 * call site (or via [play]'s [masterVolume]).
 *
 * All platform calls are defensive: outside the PICO runtime / on preview JVMs
 * or when an asset cannot be opened, the player degrades to silence instead of
 * crashing the frame loop.
 */
class GameAudioPlayer(private val appContext: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val soundIds = HashMap<Cue, Int>()
    private val openDescriptors = ArrayList<AssetFileDescriptor>()

    init {
        Cue.entries.forEach { cue ->
            try {
                val afd = appContext.assets.openFd(ASSET_DIR + cue.fileName)
                openDescriptors.add(afd)
                val id = soundPool.load(afd, 1)
                if (id > 0) soundIds[cue] = id
            } catch (_: Throwable) {
                // Compressed asset / missing file / no audio service: cue stays unavailable.
            }
        }
    }

    /**
     * Plays [cue] at [masterVolume] (0..1, the Settings volume) scaled by the
     * cue's own mix gain. [rate] slightly varies the boing pitch for variety.
     *
     * When [pan] is non-null the cue is stereo-panned for a blob at a horizontal
     * play-area position (equal-power law from [StereoPan]); the master volume and
     * the Settings sound switch still gate the whole cue at the call site. When
     * [pan] is null both channels get the same mono volume (UI / non-positional
     * cues keep the historical fixed equal-volume behavior).
     */
    fun play(
        cue: Cue,
        masterVolume: Float = 0.8f,
        rate: Float = 1f,
        pan: StereoPanVolumes? = null,
    ) {
        if (masterVolume <= 0f) return
        val id = soundIds[cue] ?: return
        val mix = (masterVolume.coerceIn(0f, 1f) * cue.gain).coerceIn(0f, 1f)
        val leftVolume = if (pan == null) mix else (mix * pan.left).coerceIn(0f, 1f)
        val rightVolume = if (pan == null) mix else (mix * pan.right).coerceIn(0f, 1f)
        try {
            soundPool.play(id, leftVolume, rightVolume, 1, 0, rate.coerceIn(0.75f, 1.25f))
        } catch (_: Throwable) {
            // Audio service unavailable — ignore.
        }
    }

    /** Pauses all active streams (used when the round is paused). */
    fun pauseAll() {
        try {
            soundPool.autoPause()
        } catch (_: Throwable) {
            // Ignore.
        }
    }

    /** Resumes streams paused by [pauseAll]. */
    fun resumeAll() {
        try {
            soundPool.autoResume()
        } catch (_: Throwable) {
            // Ignore.
        }
    }

    fun release() {
        try {
            soundPool.release()
        } catch (_: Throwable) {
            // Already released.
        }
        openDescriptors.forEach { afd -> runCatching { afd.close() } }
        openDescriptors.clear()
        soundIds.clear()
    }

    /** The nine CC0 cues shipped in `assets/audio/game/`. */
    enum class Cue(val fileName: String, val gain: Float) {
        REPEL_BOING("gaze_repel_boing.ogg", 0.9f),
        CHARGE_FULL_BELL("gaze_charge_bell.ogg", 0.45f),
        MILESTONE_CHIME("gaze_milestone_chime.ogg", 0.6f),
        SETTLE_CHIME("gaze_settle_chime.ogg", 0.8f),
        ACHIEVEMENT_JINGLE("gaze_achievement_jingle.ogg", 0.8f),
        ULTIMATE_WHOOSH("gaze_ultimate_whoosh.wav", 0.9f),
        UI_CLICK("gaze_ui_click.ogg", 0.5f),
        UI_CONFIRM("gaze_ui_confirm.ogg", 0.7f),
        ESCAPE_DROP("gaze_escape_drop.ogg", 0.7f),
    }

    companion object {
        const val ASSET_DIR = "audio/game/"
    }
}

/** Remembers a process-bound [GameAudioPlayer] and releases its SoundPool on dispose. */
@Composable
fun rememberGameAudioPlayer(): GameAudioPlayer {
    val context = LocalContext.current
    val player = remember(context.applicationContext) {
        GameAudioPlayer(context.applicationContext)
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    return player
}
