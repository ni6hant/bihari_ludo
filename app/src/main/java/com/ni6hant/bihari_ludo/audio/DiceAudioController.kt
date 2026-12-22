package com.ni6hant.bihari_ludo.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import com.bihariludo.engine.Achievement
import com.bihariludo.engine.PlayerColor
import com.ni6hant.bihari_ludo.R

/**
 * Low-latency preloaded sounds: looping dice rattle plus short one-shots for
 * a gotti step tap, a capture (knife swoosh) and a home arrival (chime).
 * Audio failure is non-fatal, and focus is abandoned when the gesture,
 * screen or app lifecycle stops.
 */
class DiceAudioController(context: Context) {
    private val appContext = context.applicationContext
    private val achievementIds = mutableMapOf<String, Int>()
    private val achievementLoaded = mutableMapOf<String, Boolean>()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(6)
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
    private var rattleLoaded = false
    @Volatile
    private var tapLoaded = false
    @Volatile
    private var knifeLoaded = false
    @Volatile
    private var homeLoaded = false
    @Volatile
    private var returnLoaded = false
    @Volatile
    private var failLoaded = false
    @Volatile
    private var partyLoaded = false
    private var medalFanfareId = 0
    private var medalPopId = 0
    private var medalWahId = 0
    @Volatile
    private var medalFanfareLoaded = false
    @Volatile
    private var medalPopLoaded = false
    @Volatile
    private var medalWahLoaded = false
    private val winSoundIds = mutableMapOf<PlayerColor, Int>()
    private val winLoaded = mutableMapOf<PlayerColor, Boolean>()
    private var soundId = 0
    private var tapSoundId = 0
    private var knifeSoundId = 0
    private var homeSoundId = 0
    private var returnSoundId = 0
    private var failSoundId = 0
    private var partySoundId = 0
    private var streamId = 0
    private var volume = 0.7f
    private var focusHeld = false

    init {
        soundId = soundPool.load(context, R.raw.dice_rattle, 1)
        tapSoundId = soundPool.load(context, R.raw.move_tap, 1)
        knifeSoundId = soundPool.load(context, R.raw.knife_cut, 1)
        homeSoundId = soundPool.load(context, R.raw.home_chime, 1)
        returnSoundId = soundPool.load(context, R.raw.return_slide, 1)
        failSoundId = soundPool.load(context, R.raw.three_sixes_fail, 1)
        partySoundId = soundPool.load(context, R.raw.home_party, 1)
        winSoundIds[PlayerColor.RED] = soundPool.load(context, R.raw.win_red, 1)
        winSoundIds[PlayerColor.GREEN] = soundPool.load(context, R.raw.win_green, 1)
        winSoundIds[PlayerColor.YELLOW] = soundPool.load(context, R.raw.win_yellow, 1)
        winSoundIds[PlayerColor.BLUE] = soundPool.load(context, R.raw.win_blue, 1)
        medalFanfareId = soundPool.load(context, R.raw.medal_fanfare, 1)
        medalPopId = soundPool.load(context, R.raw.medal_pop, 1)
        medalWahId = soundPool.load(context, R.raw.medal_wah, 1)
        // One placeholder jingle per achievement (ach_<achievement>.wav), so
        // each medal has its own audio that can be replaced file-for-file.
        Achievement.entries.forEach { achievement ->
            val key = achievement.name.lowercase()
            val res = context.resources.getIdentifier("ach_$key", "raw", context.packageName)
            if (res != 0) achievementIds[key] = soundPool.load(context, res, 1)
        }
        soundPool.setOnLoadCompleteListener { pool, id, status ->
            when (id) {
                soundId -> rattleLoaded = status == 0
                tapSoundId -> tapLoaded = status == 0
                knifeSoundId -> knifeLoaded = status == 0
                homeSoundId -> homeLoaded = status == 0
                returnSoundId -> returnLoaded = status == 0
                failSoundId -> failLoaded = status == 0
                partySoundId -> partyLoaded = status == 0
                medalFanfareId -> medalFanfareLoaded = status == 0
                medalPopId -> medalPopLoaded = status == 0
                medalWahId -> medalWahLoaded = status == 0
                else -> {
                    winSoundIds.entries.firstOrNull { it.value == id }?.let { winLoaded[it.key] = status == 0 }
                    achievementIds.entries.firstOrNull { it.value == id }
                        ?.let { achievementLoaded[it.key] = status == 0 }
                }
            }
        }
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        if (streamId != 0) {
            soundPool.setVolume(streamId, volume, volume)
        }
    }

    fun startOrUpdateRattle(intensity: Float) {
        if (!rattleLoaded) return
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

    /** Slight tap for one gotti step during a move animation. */
    fun playTap() {
        if (!tapLoaded) return
        soundPool.play(tapSoundId, volume * 0.55f, volume * 0.55f, 1, 0, 1f)
    }

    /** Knife swoosh when a gotti is eliminated (cut). */
    fun playKnife() {
        if (!knifeLoaded) return
        if (!focusHeld) requestFocus()
        soundPool.play(knifeSoundId, volume, volume, 1, 0, 1f)
    }

    /** Chime when a gotti reaches home. */
    fun playHome() {
        if (!homeLoaded) return
        if (!focusHeld) requestFocus()
        soundPool.play(homeSoundId, volume, volume, 1, 0, 1f)
    }

    /** Funny descending slide while an eliminated gotti flies back to its base. */
    fun playReturn() {
        if (!returnLoaded) return
        if (!focusHeld) requestFocus()
        soundPool.play(returnSoundId, volume, volume, 1, 0, 1f)
    }

    /** Party fanfare when a gotti reaches home. */
    fun playParty() {
        if (!partyLoaded) return
        if (!focusHeld) requestFocus()
        soundPool.play(partySoundId, volume, volume, 1, 0, 1f)
    }

    /**
     * Plays the achievement's own jingle. Returns false when no such audio is
     * available so the caller can fall back to the shared medal stings.
     */
    fun playAchievement(achievement: Achievement): Boolean {
        val key = achievement.name.lowercase()
        val id = achievementIds[key] ?: return false
        if (achievementLoaded[key] != true) return false
        if (!focusHeld) requestFocus()
        return soundPool.play(id, volume, volume, 1, 0, 1f) != 0
    }

    /** Funny sting for an earned medal. */
    fun playMedalFanfare() { if (medalFanfareLoaded) soundPool.play(medalFanfareId, volume, volume, 1, 0, 1f) }

    fun playMedalPop() { if (medalPopLoaded) soundPool.play(medalPopId, volume, volume, 1, 0, 1f) }

    fun playMedalWah() { if (medalWahLoaded) soundPool.play(medalWahId, volume, volume, 1, 0, 1f) }

    /** Winning jingle, a different melody for each colour. */
    fun playWin(color: PlayerColor) {
        if (winLoaded[color] != true) return
        if (!focusHeld) requestFocus()
        soundPool.play(winSoundIds.getValue(color), volume, volume, 1, 0, 1f)
    }

    /** Distinct fail buzz when three consecutive sixes void a sequence. */
    fun playFail() {
        if (!failLoaded) return
        if (!focusHeld) requestFocus()
        soundPool.play(failSoundId, volume, volume, 1, 0, 1f)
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
