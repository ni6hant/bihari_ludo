package com.ni6hant.bihari_ludo.dice

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenAssignment
import com.bihariludo.engine.HiddenRole

data class DiceRollRequest(
    val playerId: Int,
    val profile: DiceProfile,
    val hiddenAssignment: HiddenAssignment?,
    val gesture: GestureFeatures,
)

data class DiceRollResult(
    val face: Int,
    val profile: DiceProfile,
    val weights: List<Int>,
    val auditId: String,
)

fun interface DiceOutcomeProvider {
    fun roll(request: DiceRollRequest): DiceRollResult
}

/**
 * Gesture dynamics are mixed into an entropy draw before weighted face selection.
 * This is intentionally not "distance -> face": the secure entropy remains the
 * primary source and motion only perturbs the mixed value. It is an interaction
 * mechanic, not a claim of physical-dice randomness.
 */
class DefaultDiceOutcomeProvider(
    private val entropy: EntropySource,
) : DiceOutcomeProvider {
    override fun roll(request: DiceRollRequest): DiceRollResult {
        val role = if (request.profile == DiceProfile.HIDDEN_ADVANTAGE) {
            request.hiddenAssignment?.roleFor(request.playerId) ?: HiddenRole.NEUTRAL
        } else {
            HiddenRole.NEUTRAL
        }
        val weights = DiceWeights.forProfile(request.profile, role)
        val total = DiceWeights.total(weights)
        val mixed = mix(entropy.nextLong(), request.gesture)
        val pick = java.lang.Math.floorMod(mixed, total.toLong()).toInt()
        var cumulative = 0
        var face = 6
        for (index in weights.indices) {
            cumulative += weights[index]
            if (pick < cumulative) {
                face = index + 1
                break
            }
        }
        return DiceRollResult(
            face = face,
            profile = request.profile,
            weights = weights,
            auditId = java.lang.Long.toHexString(mixed),
        )
    }

    private fun mix(entropy: Long, gesture: GestureFeatures): Long {
        var hash = FNV_OFFSET
        hash = mixLong(hash, entropy)
        hash = mixInt(hash, (gesture.pathLength * 10f).toInt())
        hash = mixInt(hash, (gesture.peakSpeed * 100f).toInt())
        hash = mixInt(hash, (gesture.averageSpeed * 100f).toInt())
        hash = mixInt(hash, gesture.directionChanges)
        hash = mixLong(hash, gesture.durationMs)
        hash = mixInt(hash, (gesture.intensity * 1_000f).toInt())
        return hash
    }

    private fun mixLong(hash: Long, value: Long): Long {
        var result = hash
        for (shift in 0 until 64 step 8) {
            result = (result xor ((value ushr shift) and 0xff)) * FNV_PRIME
        }
        return result
    }

    private fun mixInt(hash: Long, value: Int): Long {
        var result = hash
        for (shift in 0 until 32 step 8) {
            result = (result xor ((value ushr shift) and 0xff).toLong()) * FNV_PRIME
        }
        return result
    }

    private companion object {
        const val FNV_OFFSET: Long = -0x340d631b7bdddcdbL
        const val FNV_PRIME: Long = 0x00000100000001B3L
    }
}
