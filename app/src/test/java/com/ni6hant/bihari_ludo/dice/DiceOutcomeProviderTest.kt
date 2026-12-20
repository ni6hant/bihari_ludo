package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenAssignment
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.HiddenRoleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceOutcomeProviderTest {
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
    fun balancedProfileHasEqualWeights() {
        val weights = DiceWeights.forProfile(DiceProfile.BALANCED)
        assertEquals(6, weights.size)
        assertEquals(1, weights.distinct().size)
        assertEquals(600, DiceWeights.total(weights))
    }

    @Test
    fun biasedProfilesHaveDocumentedRelativeOrdering() {
        val six = DiceWeights.forProfile(DiceProfile.RED_SIX)
        assertTrue(six[5] > six[0])
        assertEquals(six[0], six[4])

        val one = DiceWeights.forProfile(DiceProfile.RED_ONE)
        assertTrue(one[0] > one[5])
        assertEquals(one[1], one[5])

        val advantaged = DiceWeights.forProfile(DiceProfile.HIDDEN_ADVANTAGE, HiddenRole.ADVANTAGED)
        val neutral = DiceWeights.forProfile(DiceProfile.HIDDEN_ADVANTAGE, HiddenRole.NEUTRAL)
        val disadvantaged = DiceWeights.forProfile(DiceProfile.HIDDEN_ADVANTAGE, HiddenRole.DISADVANTAGED)
        assertTrue(advantaged[5] > neutral[5])
        assertTrue(neutral[5] > disadvantaged[5])
    }

    @Test
    fun sameSeedAndMotionProduceSameResult() {
        val request = DiceRollRequest(0, DiceProfile.RED_SIX, null, gesture)
        val a = DefaultDiceOutcomeProvider(SeededEntropySource(42)).roll(request)
        val b = DefaultDiceOutcomeProvider(SeededEntropySource(42)).roll(request)
        assertEquals(a, b)
    }

    @Test
    fun motionContributesToMixedOutcome() {
        val requestA = DiceRollRequest(0, DiceProfile.BALANCED, null, gesture)
        val requestB = DiceRollRequest(
            0,
            DiceProfile.BALANCED,
            null,
            gesture.copy(pathLength = 300f, peakSpeed = 4.5f, directionChanges = 5, intensity = 1f),
        )
        val a = DefaultDiceOutcomeProvider(SeededEntropySource(7))
        val b = DefaultDiceOutcomeProvider(SeededEntropySource(7))
        val auditsA = (0 until 20).map { a.roll(requestA).auditId }
        val auditsB = (0 until 20).map { b.roll(requestB).auditId }
        assertNotEquals(auditsA, auditsB)
    }

    @Test
    fun balancedDistributionIsBroadlyUniform() {
        val provider = DefaultDiceOutcomeProvider(SeededEntropySource(1234))
        val request = DiceRollRequest(0, DiceProfile.BALANCED, null, gesture)
        val counts = IntArray(6)
        repeat(12_000) { counts[provider.roll(request).face - 1]++ }
        val expected = 2_000
        counts.forEach { count ->
            assertTrue("count $count should be near $expected", kotlin.math.abs(count - expected) < 250)
        }
    }

    @Test
    fun redSixProducesMoreSixesThanOrdinaryFaces() {
        val provider = DefaultDiceOutcomeProvider(SeededEntropySource(99))
        val request = DiceRollRequest(0, DiceProfile.RED_SIX, null, gesture)
        val counts = IntArray(6)
        repeat(12_000) { counts[provider.roll(request).face - 1]++ }
        assertTrue(counts[5] > counts[0])
        assertTrue(counts[5] > counts.dropLast(1).average())
    }

    @Test
    fun hiddenAdvantageChangesSixFrequencyWithoutExposingRole() {
        val assignment = HiddenAssignment(
            listOf(
                HiddenRoleEntry(0, HiddenRole.ADVANTAGED),
                HiddenRoleEntry(1, HiddenRole.DISADVANTAGED),
            ),
        )
        val request0 = DiceRollRequest(0, DiceProfile.HIDDEN_ADVANTAGE, assignment, gesture)
        val request1 = DiceRollRequest(1, DiceProfile.HIDDEN_ADVANTAGE, assignment, gesture)
        val provider0 = DefaultDiceOutcomeProvider(SeededEntropySource(77))
        val provider1 = DefaultDiceOutcomeProvider(SeededEntropySource(77))
        var sixes0 = 0
        var sixes1 = 0
        repeat(12_000) {
            if (provider0.roll(request0).face == 6) sixes0++
            if (provider1.roll(request1).face == 6) sixes1++
        }
        assertTrue(sixes0 > sixes1)
        val result = provider0.roll(request0)
        assertFalse(result.toString().contains("ADVANTAGED"))
        assertFalse(result.toString().contains("DISADVANTAGED"))
        assertTrue(result.auditId.isNotBlank())
    }
}
