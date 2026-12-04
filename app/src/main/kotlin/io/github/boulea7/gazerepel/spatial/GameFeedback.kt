package io.github.boulea7.gazerepel.spatial

import io.github.boulea7.gazerepel.audio.GameAudioPlayer
import io.github.boulea7.gazerepel.audio.StereoPan
import io.github.boulea7.gazerepel.state.GameApp

/**
 * Single facade for deliberate UI / game feedback. Every method gates haptics
 * and sound on the persisted Settings and routes through the defensive
 * [SpatialHapticFeedback] / [GameAudioPlayer] (both no-op off-device).
 *
 * There is deliberately NO hover feedback here — the ZeroHoverBuzz
 * configuration stays in place and gaze sweeps never vibrate or sound.
 */
class GameFeedback(
    private val haptic: SpatialHapticFeedback,
    private val audio: GameAudioPlayer,
) {
    private val settings get() = GameApp.shared.settings

    /** Generic button / segmented / switch activation. */
    fun uiClick() {
        if (settings.hapticsEnabled) haptic.confirmSelection()
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.UI_CLICK, settings.volume)
    }

    /** Primary confirmation (start round, save, resume). */
    fun uiConfirm() {
        if (settings.hapticsEnabled) haptic.confirmSelection()
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.UI_CONFIRM, settings.volume)
    }

    /**
     * Pinch / trigger / keyboard repel commit: 18 ms pinch pulse + boing.
     * [xNorm] is the victim blob's normalized horizontal play-area position
     * (0 far left .. 1 far right); the boing is equal-power stereo panned so
     * the cue feels attached to the blob. Defaults to center for callers that
     * do not have a position.
     */
    fun repel(blobId: Long, xNorm: Float = CENTER_X_NORM) {
        if (settings.hapticsEnabled) haptic.commitPinch()
        if (settings.soundEnabled) {
            // Tiny deterministic pitch variety per blob.
            val rate = 0.94f + (blobId % 7L) * 0.02f
            audio.play(
                GameAudioPlayer.Cue.REPEL_BOING,
                settings.volume,
                rate = rate,
                pan = StereoPan.volumes(xNorm),
            )
        }
    }

    /** Charge ring reached 100%: 12 ms light tick + soft bell. */
    fun chargeFull() {
        if (settings.hapticsEnabled) haptic.chargeFull()
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.CHARGE_FULL_BELL, settings.volume)
    }

    /** Combo milestone first pulse + wooden chime; the second pulse is scheduled by the screen. */
    fun milestone() {
        if (settings.hapticsEnabled) haptic.milestoneFirst()
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.MILESTONE_CHIME, settings.volume)
    }

    fun milestoneSecondPulse() {
        if (settings.hapticsEnabled) haptic.milestoneSecond()
    }

    /**
     * Blob reached the near line (a miss): gentle low drop + destructive-style
     * haptic. [xNorm] positions the drop in the stereo field like [repel].
     */
    fun escape(blobId: Long, xNorm: Float = CENTER_X_NORM) {
        if (settings.hapticsEnabled) haptic.destructiveConfirm()
        if (settings.soundEnabled) {
            audio.play(
                GameAudioPlayer.Cue.ESCAPE_DROP,
                settings.volume,
                pan = StereoPan.volumes(xNorm),
            )
        }
    }

    /** Ultimate release: strong pulse + whoosh; the follow-up pulse is scheduled by the screen. */
    fun ultimate() {
        if (settings.hapticsEnabled) haptic.ultimateFirst()
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.ULTIMATE_WHOOSH, settings.volume)
    }

    fun ultimateSecondPulse() {
        if (settings.hapticsEnabled) haptic.ultimateSecond()
    }

    /** Settlement jingle. */
    fun settle() {
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.SETTLE_CHIME, settings.volume)
    }

    /** Achievement unlock jingle. */
    fun achievement() {
        if (settings.soundEnabled) audio.play(GameAudioPlayer.Cue.ACHIEVEMENT_JINGLE, settings.volume)
    }

    fun pauseAudio() = audio.pauseAll()
    fun resumeAudio() = audio.resumeAll()

    companion object {
        /** Center of the normalized play-area horizontal axis. */
        const val CENTER_X_NORM: Float = 0.5f
    }
}
