package com.ni6hant.bihari_ludo.dice

import java.security.SecureRandom

/** Testable entropy boundary. Production uses the platform secure source. */
fun interface EntropySource {
    fun nextLong(): Long
}

class SecureEntropySource(
    private val random: SecureRandom = SecureRandom(),
) : EntropySource {
    override fun nextLong(): Long = random.nextLong()
}

/**
 * SplitMix64 for deterministic tests. Never use this for live gameplay.
 */
class SeededEntropySource(seed: Long) : EntropySource {
    private var state: Long = seed

    override fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}

fun EntropySource.nextInt(bound: Int): Int {
    require(bound > 0)
    return java.lang.Math.floorMod(nextLong(), bound.toLong()).toInt()
}
