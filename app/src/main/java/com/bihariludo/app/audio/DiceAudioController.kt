package com.bihariludo.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import com.bihariludo.app.R

/**
 * Low-latency, looping dice rattle. The sample is preloaded once and only played
 * while the container is moving. Audio failure is non-fatal, and focus is
 * abandoned when the gesture, screen or app lifecycle stops.
 */
class DiceAudioController(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(attributes)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            if (change <= AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                stopRattle()
            }
        }
        .build()

    @Volatile
    private var loaded = false
    private var soundId = 0
    private var streamId = 0
    private var volume = 0.7f
    private var focusHeld = false

    init {
        soundId = soundPool.load(context, R.raw.dice_rattle, 1)
        soundPool.setOnLoadCompleteListener { _, _, status ->
            loaded = status == 0
        }
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        if (streamId != 0) {
            soundPool.setVolume(streamId, volume, volume)
        }
    }

    fun startOrUpdateRattle(intensity: Float) {
        if (!loaded) return
        if (streamId == 0) {
            if (!requestFocus()) return
            val rate = (0.85f + intensity.coerceIn(0f, 1f) * 0.45f).coerceIn(0.5f, 2f)
            streamId = soundPool.play(soundId, volume, volume, 1, -1, rate)
        } else {
            soundPool.setRate(streamId, (0.85f + intensity.coerceIn(0f, 1f) * 0.45f).coerceIn(0.5f, 2f))
            soundPool.setVolume(streamId, volume, volume)
        }
    }

    fun stopRattle() {
        if (streamId != 0) {
            soundPool.stop(streamId)
            streamId = 0
        }
        if (focusHeld) {
            audioManager.abandonAudioFocusRequest(focusRequest)
            focusHeld = false
        }
    }

    fun release() {
        stopRattle()
        soundPool.release()
    }

    private fun requestFocus(): Boolean {
        if (focusHeld) return true
        val result = audioManager.requestAudioFocus(focusRequest)
        focusHeld = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return focusHeld
    }
}
