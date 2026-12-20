package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenAssignment
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.HiddenRoleEntry

/**
 * Provisional Hidden Advantage assignment (OD-004/OD-005): exactly one advantaged
 * and one disadvantaged player, with every other player neutral. The assignment is
 * generated from the entropy boundary so it can be reproduced in tests, and is
 * kept private until the post-game summary.
 */
object HiddenAssignmentFactory {
    fun create(
        playerIds: List<Int>,
        profile: DiceProfile,
        entropy: EntropySource,
    ): HiddenAssignment? {
        if (profile != DiceProfile.HIDDEN_ADVANTAGE) return null
        require(playerIds.size >= 2)
        val shuffled = playerIds.distinct().toMutableList()
        for (index in shuffled.lastIndex downTo 1) {
            val other = entropy.nextInt(index + 1)
            val value = shuffled[index]
            shuffled[index] = shuffled[other]
            shuffled[other] = value
        }
        val entries = shuffled.mapIndexed { index, playerId ->
            HiddenRoleEntry(
                playerId = playerId,
                role = when (index) {
                    0 -> HiddenRole.ADVANTAGED
                    1 -> HiddenRole.DISADVANTAGED
                    else -> HiddenRole.NEUTRAL
                },
            )
        }.sortedBy { it.playerId }
        return HiddenAssignment(entries)
    }
}
