package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.Achievement

/** Which funny sound a medal uses. */
enum class MedalSound { FANFARE, POP, WAH }

/**
 * Display data for a medal: short glyph for the on-screen medal, the title,
 * and a funny spoken line.
 */
data class AchievementInfo(
    val title: String,
    val line: String,
    val glyph: String,
    val sound: MedalSound,
)

fun Achievement.info(): AchievementInfo = when (this) {
    Achievement.FIRST_BLOOD ->
        AchievementInfo("Shri Ganeshaya Namah", "First cut of the game!", "B", MedalSound.FANFARE)
    Achievement.FIRST_HOMIE ->
        AchievementInfo("Kaun saala home kiya itna jaldi?", "First gotti safely home!", "H", MedalSound.FANFARE)
    Achievement.SAVED ->
        AchievementInfo("Ye hain is desh ka bhavishwya", "Could have been cut... but survived!", "S", MedalSound.POP)
    Achievement.HIGH_ROLLER ->
        AchievementInfo("Kripa bani hui hain.", "Six, six, five! Show off.", "6", MedalSound.FANFARE)
    Achievement.BAD_LUCK ->
        AchievementInfo("Kripa ruki hui hain kahi", "A one on a bonus roll. Ouch.", "!", MedalSound.WAH)
    Achievement.TRIPLE_TROUBLE ->
        AchievementInfo("Saala Kismat hi kharab hain", "Three sixes and nothing to show.", "X", MedalSound.WAH)
    Achievement.EARLY_BIRD ->
        AchievementInfo("Hum chale pardesh!", "First gotti out of the yard.", "E", MedalSound.POP)
    Achievement.SERIAL_KILLER ->
        AchievementInfo("Churi mein bahut dhaar hain re!", "Three gottis cut in one game!", "K", MedalSound.FANFARE)
    Achievement.PUNCHING_BAG ->
        AchievementInfo("Mere Karan Arjun Aayenge", "Cut three times. Stay strong.", "P", MedalSound.WAH)
    Achievement.SIX_ADDICT ->
        AchievementInfo("Six addict", "Five sixes. The die loves you.", "A", MedalSound.FANFARE)
    Achievement.CLOSE_CALL ->
        AchievementInfo("Kanthi", "One square from home!", "C", MedalSound.POP)
    Achievement.UNTOUCHABLE ->
        AchievementInfo("Chota Don", "Finished without ever being cut!", "U", MedalSound.FANFARE)
}
