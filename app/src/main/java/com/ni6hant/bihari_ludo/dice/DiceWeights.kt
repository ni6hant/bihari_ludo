package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenRole

/**
 * Provisional dice weights. The product owner has not confirmed bias percentages
 * (OD-003), so these are deliberately modest, named constants. Weight index 0 is
 * face 1. Any approved value can be changed here without touching the engine.
 */
object DiceWeights {
    const val BASE = 100

    const val RED_SIX_SIX = 135
    const val RED_ONE_ONE = 135
    const val HIDDEN_ADVANTAGED_SIX = 135
    const val HIDDEN_DISADVANTAGED_SIX = 65

    val balanced: List<Int> = List(6) { BASE }

    fun forProfile(profile: DiceProfile, hiddenRole: HiddenRole = HiddenRole.NEUTRAL): List<Int> {
        val weights = MutableList(6) { BASE }
        when (profile) {
            DiceProfile.BALANCED -> Unit
            DiceProfile.RED_SIX -> weights[5] = RED_SIX_SIX
            DiceProfile.RED_ONE -> weights[0] = RED_ONE_ONE
            DiceProfile.HIDDEN_ADVANTAGE -> {
                weights[5] = when (hiddenRole) {
                    HiddenRole.ADVANTAGED -> HIDDEN_ADVANTAGED_SIX
                    HiddenRole.DISADVANTAGED -> HIDDEN_DISADVANTAGED_SIX
                    HiddenRole.NEUTRAL -> BASE
                }
            }
        }
        return weights
    }

    fun total(weights: List<Int>): Int {
        require(weights.size == 6 && weights.all { it > 0 })
        return weights.sum()
    }
}
