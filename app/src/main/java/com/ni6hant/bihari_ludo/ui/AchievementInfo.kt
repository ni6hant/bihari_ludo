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
    Achievement.EK_VILLAIN ->
        AchievementInfo("Ek Villain", "All four gottis of one player, gone.", "V", MedalSound.FANFARE)
    Achievement.ZERO ->
        AchievementInfo("Zero", "Five ones. Zero luck.", "0", MedalSound.WAH)
    Achievement.KHEL_KHEL_MEIN ->
        AchievementInfo("Khel Khel Mein", "Rolled every number from one to six.", "1", MedalSound.POP)
    Achievement.HATTRICK ->
        AchievementInfo("Hattrick", "Same number three times in a row!", "3", MedalSound.POP)
    Achievement.JACKPOT ->
        AchievementInfo("Jackpot", "Six sixes in a row across turns!", "$", MedalSound.FANFARE)
    Achievement.KISMAT_CONNECTION ->
        AchievementInfo("Kismat Connection", "Three sixes this game.", "6", MedalSound.POP)
    Achievement.SWADES ->
        AchievementInfo("Swades", "All four gottis out of the yard.", "W", MedalSound.FANFARE)
    Achievement.GHAR_WAPSI ->
        AchievementInfo("Ghar Wapsi", "Two gottis home.", "G", MedalSound.FANFARE)
    Achievement.CHAK_DE_INDIA ->
        AchievementInfo("Chak De India", "All four gottis home!", "C", MedalSound.FANFARE)
    Achievement.DHAMAAL ->
        AchievementInfo("Dhamaal", "Four eliminations in one game.", "D", MedalSound.FANFARE)
    Achievement.SINGHAM ->
        AchievementInfo("Singham", "Five eliminations. Full force.", "S", MedalSound.FANFARE)
    Achievement.MARD_KO_DARD_NAHI_HOTA ->
        AchievementInfo("Mard Ko Dard Nahi Hota", "Cut five times and still won!", "M", MedalSound.FANFARE)
    Achievement.WELCOME ->
        AchievementInfo("Welcome", "Three players on one square.", "W", MedalSound.POP)
    Achievement.BADLA ->
        AchievementInfo("Badla", "Ab hisaab barabar hoga!", "R", MedalSound.FANFARE)
    Achievement.KARAN_ARJUN ->
        AchievementInfo("Karan Arjun", "Bach gaya bhai! Kismat ho toh aisi!", "2", MedalSound.POP)
    Achievement.JAANI_DUSHMAN ->
        AchievementInfo("Jaani Dushman", "Phir se isi gotti par vaar!", "J", MedalSound.WAH)
    Achievement.GARAM_MASALA ->
        AchievementInfo("Garam Masala", "Teenon milke ek ke peeche! Kya planning hai!", "M", MedalSound.POP)
    Achievement.DUSHMAN ->
        AchievementInfo("Dushman", "Teesri baar! Ab toh dushmani pakki hai.", "D", MedalSound.WAH)
    Achievement.PHIR_HERA_PHERI ->
        AchievementInfo("Phir Hera Pheri", "Khud maara, khud pit gaye! Wah!", "P", MedalSound.WAH)
    Achievement.ANDAZ_APNA_APNA ->
        AchievementInfo("Andaz Apna Apna", "Yeh dono lad rahe hain ya khel rahe hain?", "A", MedalSound.POP)
    Achievement.THANK_YOU ->
        AchievementInfo("Thank You", "Mauka haath se nikal gaya, par ek gotti bach gayi!", "T", MedalSound.POP)
}
