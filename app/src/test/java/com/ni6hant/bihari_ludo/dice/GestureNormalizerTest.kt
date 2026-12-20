package com.ni6hant.bihari_ludo.dice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureNormalizerTest {
    private val config = GestureConfig(
        minPathLength = 60f,
        minSamples = 3,
        maxDurationMs = 1_000,
        minPeakSpeed = 0.2f,
    )

    @Test
    fun smallAndLargeRapidGesturesAreAccepted() {
        val small = GestureNormalizer.normalize(samples(0f, 30f, 60f, 90f), config)
        val large = GestureNormalizer.normalize(samples(0f, 100f, 200f, 300f), config)
        assertTrue(small is GestureNormalization.Accepted)
        assertTrue(large is GestureNormalization.Accepted)
        assertTrue(
            (large as GestureNormalization.Accepted).features.intensity >
                (small as GestureNormalization.Accepted).features.intensity,
        )
    }

    @Test
    fun smallQuickFlickIsAcceptedButShortSlowDragIsNot() {
        // 20px in 10ms steps: well below minPathLength (60) but a real flick.
        val flick = GestureNormalizer.normalize(
            listOf(MotionSample(0, 0f, 0f), MotionSample(10, 20f, 0f), MotionSample(20, 40f, 0f)),
            config,
        )
        assertTrue(flick is GestureNormalization.Accepted)
        // Same distance, much slower: still rejected as too short.
        val slow = GestureNormalizer.normalize(
            listOf(MotionSample(0, 0f, 0f), MotionSample(300, 20f, 0f), MotionSample(600, 40f, 0f)),
            config,
        )
        assertEquals(GestureNormalization.Rejected(GestureRejection.TOO_SHORT), slow)
    }

    @Test
    fun tapAndTinyJitterAreRejected() {
        val tap = GestureNormalizer.normalize(
            listOf(MotionSample(0, 10f, 10f), MotionSample(40, 10f, 10f), MotionSample(80, 10f, 10f)),
            config,
        )
        assertEquals(GestureNormalization.Rejected(GestureRejection.TOO_SHORT), tap)
    }

    @Test
    fun tooFewSamplesAndSlowDriftAreRejected() {
        val few = GestureNormalizer.normalize(
            listOf(MotionSample(0, 0f, 0f), MotionSample(50, 100f, 0f)),
            config,
        )
        assertEquals(GestureNormalization.Rejected(GestureRejection.TOO_FEW_SAMPLES), few)
        val slow = GestureNormalizer.normalize(
            listOf(MotionSample(0, 0f, 0f), MotionSample(400, 40f, 0f), MotionSample(800, 80f, 0f)),
            config,
        )
        assertEquals(GestureNormalization.Rejected(GestureRejection.TOO_SLOW), slow)
    }

    @Test
    fun longGestureIsRejected() {
        val long = GestureNormalizer.normalize(
            listOf(MotionSample(0, 0f, 0f), MotionSample(600, 100f, 0f), MotionSample(1_200, 200f, 0f)),
            config,
        )
        assertEquals(GestureNormalization.Rejected(GestureRejection.TOO_LONG), long)
    }

    @Test
    fun shakeRecordsDirectionChanges() {
        val shake = GestureNormalizer.normalize(
            listOf(
                MotionSample(0, 0f, 0f),
                MotionSample(50, 100f, 0f),
                MotionSample(100, 0f, 0f),
                MotionSample(150, 100f, 0f),
            ),
            config,
        )
        assertTrue(shake is GestureNormalization.Accepted)
        assertTrue((shake as GestureNormalization.Accepted).features.directionChanges >= 2)
        assertEquals(300f, shake.features.pathLength, 0.01f)
    }

    private fun samples(vararg x: Float): List<MotionSample> =
        x.mapIndexed { index, value -> MotionSample(index * 50L, value, 0f) }
}
