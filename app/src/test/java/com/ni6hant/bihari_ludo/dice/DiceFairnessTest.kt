package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * In Red Six every player rolls the same biased die; there is no per-player
 * advantage. Rolls are independent draws, so one player's sixes never reduce
 * another's chance.
 */
class DiceFairnessTest {
    private val gesture = GestureFeatures(
        pathLength = 180f,
        displacement = 120f,
        durationMs = 240,
        peakSpeed = 1.2f,
        averageSpeed = 0.75f,
        directionChanges = 2,
        intensity = 0.8f,
    )

    @Test
    fun redSixGivesEveryPlayerTheSameSixChance() {
        val provider = DefaultDiceOutcomeProvider(SeededEntropySource(2026))
        val rollsPerPlayer = 20_000
        val sixes = IntArray(2)
        repeat(rollsPerPlayer) {
            for (player in 0..1) {
                val request = DiceRollRequest(player, DiceProfile.RED_SIX, null, gesture)
                if (provider.roll(request).face == 6) sixes[player]++
            }
        }
        val rates = sixes.map { it.toDouble() / rollsPerPlayer }
        // Expected 6 chance is 135 / 635 = 21.3% for everyone.
        rates.forEach { rate ->
            assertTrue("six rate $rate should be near 0.213", abs(rate - 0.213) < 0.012)
        }
        assertTrue(
            "players differ by ${abs(rates[0] - rates[1])}",
            abs(rates[0] - rates[1]) < 0.015,
        )
    }

    @Test
    fun rollsAreIndependentBetweenPlayers() {
        // P(second player rolls a six | first player rolled a six) should equal
        // P(second player rolls a six): one player's result never conditions
        // another's, unlike a shared running total.
        val provider = DefaultDiceOutcomeProvider(SeededEntropySource(4242))
        val a = DiceRollRequest(0, DiceProfile.BALANCED, null, gesture)
        val b = DiceRollRequest(1, DiceProfile.BALANCED, null, gesture)
        var afterSix = 0
        var afterSixSixes = 0
        var afterOther = 0
        var afterOtherSixes = 0
        repeat(20_000) {
            val first = provider.roll(a).face
            val second = provider.roll(b).face
            if (first == 6) {
                afterSix++
                if (second == 6) afterSixSixes++
            } else {
                afterOther++
                if (second == 6) afterOtherSixes++
            }
        }
        val conditional = afterSixSixes.toDouble() / afterSix
        val overall = afterOtherSixes.toDouble() / afterOther
        assertTrue(
            "P(6|6)=$conditional vs P(6|other)=$overall",
            abs(conditional - overall) < 0.02,
        )
    }
}
