package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HiddenAssignmentFactoryTest {
    @Test
    fun onlyHiddenProfileGetsAnAssignment() {
        assertNull(HiddenAssignmentFactory.create(listOf(0, 1), DiceProfile.BALANCED, SeededEntropySource(1)))
        assertNull(HiddenAssignmentFactory.create(listOf(0, 1), DiceProfile.RED_SIX, SeededEntropySource(1)))
    }

    @Test
    fun assignmentCoversEveryPlayerWithOneAdvantagedAndOneDisadvantaged() {
        for (count in 2..4) {
            val ids = (0 until count).toList()
            val assignment = HiddenAssignmentFactory.create(
                ids,
                DiceProfile.HIDDEN_ADVANTAGE,
                SeededEntropySource(123L + count),
            )!!
            assertEquals(ids, assignment.entries.map { it.playerId }.sorted())
            assertEquals(1, assignment.entries.count { it.role == HiddenRole.ADVANTAGED })
            assertEquals(1, assignment.entries.count { it.role == HiddenRole.DISADVANTAGED })
            assertEquals(count - 2, assignment.entries.count { it.role == HiddenRole.NEUTRAL })
        }
    }

    @Test
    fun sameSeedGivesSameAssignment() {
        val a = HiddenAssignmentFactory.create(
            listOf(0, 1, 2, 3),
            DiceProfile.HIDDEN_ADVANTAGE,
            SeededEntropySource(55),
        )
        val b = HiddenAssignmentFactory.create(
            listOf(0, 1, 2, 3),
            DiceProfile.HIDDEN_ADVANTAGE,
            SeededEntropySource(55),
        )
        assertEquals(a, b)
    }
}
