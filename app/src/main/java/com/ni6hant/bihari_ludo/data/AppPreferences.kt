package com.ni6hant.bihari_ludo.data

import android.content.Context

data class UserPreferences(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val volume: Float = 0.7f,
    /** Chosen board background id (see GameBackground); "default" is the plain theme. */
    val background: String = "default",
)

/** Small native preference store for user-visible audio/haptic/background controls. */
class AppPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun load(): UserPreferences = UserPreferences(
        soundEnabled = preferences.getBoolean(KEY_SOUND, true),
        hapticsEnabled = preferences.getBoolean(KEY_HAPTICS, true),
        volume = preferences.getFloat(KEY_VOLUME, 0.7f).coerceIn(0f, 1f),
        background = preferences.getString(KEY_BACKGROUND, "default") ?: "default",
    )

    fun save(value: UserPreferences) {
        preferences.edit()
            .putBoolean(KEY_SOUND, value.soundEnabled)
            .putBoolean(KEY_HAPTICS, value.hapticsEnabled)
            .putFloat(KEY_VOLUME, value.volume.coerceIn(0f, 1f))
            .putString(KEY_BACKGROUND, value.background)
            .apply()
    }

    private companion object {
        const val NAME = "bihari_ludo_preferences"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_VOLUME = "volume"
        const val KEY_BACKGROUND = "background"
    }
}
