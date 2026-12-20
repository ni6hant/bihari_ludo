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
        AchievementInfo("First Blood", "First cut of the game!", "B", MedalSound.FANFARE)
    Achievement.FIRST_HOMIE ->
        AchievementInfo("First Homie", "First gotti safely home!", "H", MedalSound.FANFARE)
    Achievement.SAVED ->
        AchievementInfo("Saved", "Could have been cut... but survived!", "S", MedalSound.POP)
    Achievement.HIGH_ROLLER ->
        AchievementInfo("High Roller", "Six, six, five! Show off.", "6", MedalSound.FANFARE)
    Achievement.BAD_LUCK ->
        AchievementInfo("Bad Luck", "A one on a bonus roll. Ouch.", "!", MedalSound.WAH)
    Achievement.TRIPLE_TROUBLE ->
        AchievementInfo("Triple Trouble", "Three sixes and nothing to show.", "X", MedalSound.WAH)
    Achievement.EARLY_BIRD ->
        AchievementInfo("Early Bird", "First gotti out of the yard.", "E", MedalSound.POP)
    Achievement.SERIAL_KILLER ->
        AchievementInfo("Serial Killer", "Three gottis cut in one game!", "K", MedalSound.FANFARE)
    Achievement.PUNCHING_BAG ->
        AchievementInfo("Punching Bag", "Cut three times. Stay strong.", "P", MedalSound.WAH)
    Achievement.SIX_ADDICT ->
        AchievementInfo("Six Addict", "Five sixes. The die loves you.", "A", MedalSound.FANFARE)
    Achievement.CLOSE_CALL ->
        AchievementInfo("Close Call", "One square from home!", "C", MedalSound.POP)
    Achievement.UNTOUCHABLE ->
        AchievementInfo("Untouchable", "Finished without ever being cut!", "U", MedalSound.FANFARE)
}
