package io.github.boulea7.gazerepel.data

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings as AndroidSettings
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.FontScale
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.Settings

/**
 * SharedPreferences persistence for the six settings groups in SPEC §7/§11:
 * language, default difficulty, reduce-transparency, font scale, reduced motion,
 * sound enabled + volume, haptics enabled. Every mutation is `apply()`ed
 * immediately; the Compose state in `GameApp` is the in-memory source of truth.
 *
 * The reduced-motion switch takes the system animator/transition scale as its
 * initial suggestion on first launch (SPEC §11); afterwards the persisted user
 * choice wins.
 */
class SettingsStore(private val prefs: SharedPreferences) {

    fun load(context: Context? = null): Settings {
        val locale = LocaleTag.fromId(prefs.getString(KEY_LOCALE, null))
        val reduceTransparency = prefs.getBoolean(KEY_REDUCE_TRANSPARENCY, false)
        val fontScale = FontScale.fromId(prefs.getString(KEY_FONT_SCALE, null))
        val reducedMotion = if (prefs.contains(KEY_REDUCED_MOTION)) {
            prefs.getBoolean(KEY_REDUCED_MOTION, false)
        } else {
            context?.let { systemReducedMotionSuggestion(it) } ?: false
        }
        val soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        val hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        val volume = prefs.getFloat(KEY_VOLUME, 0.8f).coerceIn(0f, 1f)
        val defaultDifficulty = Difficulty.fromId(prefs.getString(KEY_DEFAULT_DIFFICULTY, null))
        return Settings(
            locale = locale,
            reduceTransparency = reduceTransparency,
            fontScale = fontScale,
            reducedMotion = reducedMotion,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            volume = volume,
            defaultDifficulty = defaultDifficulty,
        )
    }

    fun save(settings: Settings) {
        prefs.edit()
            .putString(KEY_LOCALE, settings.locale.id)
            .putBoolean(KEY_REDUCE_TRANSPARENCY, settings.reduceTransparency)
            .putString(KEY_FONT_SCALE, settings.fontScale.id)
            .putBoolean(KEY_REDUCED_MOTION, settings.reducedMotion)
            .putBoolean(KEY_SOUND_ENABLED, settings.soundEnabled)
            .putBoolean(KEY_HAPTICS_ENABLED, settings.hapticsEnabled)
            .putFloat(KEY_VOLUME, settings.volume)
            .putString(KEY_DEFAULT_DIFFICULTY, settings.defaultDifficulty.id)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "gazerepel_settings"

        private const val KEY_LOCALE = "locale"
        private const val KEY_REDUCE_TRANSPARENCY = "reduce_transparency"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_VOLUME = "volume"
        private const val KEY_DEFAULT_DIFFICULTY = "default_difficulty"

        /**
         * True when the system has animation scales turned down to zero
         * (Developer options / accessibility "Remove animations"). Read defensively;
         * returns false on any failure or unavailable provider.
         */
        fun systemReducedMotionSuggestion(context: Context): Boolean = try {
            val resolver = context.contentResolver
            val animator = AndroidSettings.Global.getFloat(
                resolver,
                AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            val transition = AndroidSettings.Global.getFloat(
                resolver,
                AndroidSettings.Global.TRANSITION_ANIMATION_SCALE,
                1f,
            )
            animator <= 0f || transition <= 0f
        } catch (_: Throwable) {
            false
        }
    }
}
