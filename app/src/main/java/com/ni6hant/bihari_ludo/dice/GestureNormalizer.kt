package com.ni6hant.bihari_ludo.dice

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/** One pointer sample in screen pixels, using a monotonic millisecond clock. */
data class MotionSample(
    val timestampMillis: Long,
    val x: Float,
    val y: Float,
)

/**
 * Thresholds are supplied by the UI in pixels so the pure normalizer stays
 * independent of Android density. Defaults are deliberately conservative for
 * JVM tests; the app overrides them from dp values.
 */
data class GestureConfig(
    val minPathLength: Float = 120f,
    val minSamples: Int = 3,
    val maxDurationMs: Long = 1_800,
    val minPeakSpeed: Float = 0.35f,
    /** A short but fast flick is accepted even below [minPathLength]. */
    val flickMinPathLength: Float = 40f,
    val flickMinPeakSpeed: Float = 0.7f,
)

enum class GestureRejection {
    TOO_FEW_SAMPLES,
    ZERO_DURATION,
    TOO_SHORT,
    TOO_SLOW,
    TOO_LONG,
}

data class GestureFeatures(
    val pathLength: Float,
    val displacement: Float,
    val durationMs: Long,
    val peakSpeed: Float,
    val averageSpeed: Float,
    val directionChanges: Int,
    /** 0..1 interaction intensity used for animation/audio, not as a face mapping. */
    val intensity: Float,
)

sealed interface GestureNormalization {
    data class Accepted(val features: GestureFeatures) : GestureNormalization
    data class Rejected(val reason: GestureRejection) : GestureNormalization
}

/**
 * Converts raw pointer motion into bounded, testable features. A tap is not a
 * roll, and neither a tiny jitter nor a slow drift is accepted as a shake.
 */
object GestureNormalizer {
    fun normalize(
        samples: List<MotionSample>,
        config: GestureConfig = GestureConfig(),
    ): GestureNormalization {
        if (samples.size < config.minSamples) {
            return GestureNormalization.Rejected(GestureRejection.TOO_FEW_SAMPLES)
        }
        val duration = samples.last().timestampMillis - samples.first().timestampMillis
        if (duration <= 0) {
            return GestureNormalization.Rejected(GestureRejection.ZERO_DURATION)
        }
        if (duration > config.maxDurationMs) {
            return GestureNormalization.Rejected(GestureRejection.TOO_LONG)
        }

        var path = 0f
        var peakSpeed = 0f
        var directionChanges = 0
        var previousAngle: Float? = null
        for (index in 1 until samples.size) {
            val a = samples[index - 1]
            val b = samples[index]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val segment = hypot(dx, dy)
            path += segment
            val dt = (b.timestampMillis - a.timestampMillis).coerceAtLeast(1)
            peakSpeed = maxOf(peakSpeed, segment / dt.toFloat())
            if (segment > 1f) {
                val angle = atan2(dy, dx)
                val previous = previousAngle
                if (previous != null && angularDistance(previous, angle) > Math.PI.toFloat() / 3f) {
                    directionChanges++
                }
                previousAngle = angle
            }
        }
        // A quick flick counts even when it is short; taps and tiny jitter do not.
        val isFlick = path >= config.flickMinPathLength && peakSpeed >= config.flickMinPeakSpeed
        if (path < config.minPathLength && !isFlick) {
            return GestureNormalization.Rejected(GestureRejection.TOO_SHORT)
        }
        if (peakSpeed < config.minPeakSpeed) {
            return GestureNormalization.Rejected(GestureRejection.TOO_SLOW)
        }
        val displacement = hypot(
            samples.last().x - samples.first().x,
            samples.last().y - samples.first().y,
        )
        val intensity = (
            (path / (config.minPathLength * 4f)).coerceIn(0f, 1f) * 0.6f +
                (peakSpeed / (config.minPeakSpeed * 6f)).coerceIn(0f, 1f) * 0.4f
            ).coerceIn(0f, 1f)
        return GestureNormalization.Accepted(
            GestureFeatures(
                pathLength = path,
                displacement = displacement,
                durationMs = duration,
                peakSpeed = peakSpeed,
                averageSpeed = path / duration.toFloat(),
                directionChanges = directionChanges,
                intensity = intensity,
            ),
        )
    }

    private fun angularDistance(a: Float, b: Float): Float {
        val raw = kotlin.math.abs(a - b) % (2 * Math.PI.toFloat())
        return min(raw, 2 * Math.PI.toFloat() - raw)
    }
}
