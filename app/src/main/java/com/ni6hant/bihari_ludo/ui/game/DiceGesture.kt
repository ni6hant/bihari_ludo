package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ni6hant.bihari_ludo.audio.DiceAudioController
import com.ni6hant.bihari_ludo.dice.GestureConfig
import com.ni6hant.bihari_ludo.dice.GestureFeatures
import com.ni6hant.bihari_ludo.dice.GestureNormalization
import com.ni6hant.bihari_ludo.dice.GestureNormalizer
import com.ni6hant.bihari_ludo.dice.GestureRejection
import com.ni6hant.bihari_ludo.dice.MotionSample

@Composable
fun rememberDiceGestureConfig(): GestureConfig {
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            GestureConfig(
                minPathLength = 36.dp.toPx(),
                minSamples = 3,
                maxDurationMs = 1_800,
                minPeakSpeed = 0.18.dp.toPx(),
                // A small quick flick rolls too.
                flickMinPathLength = 10.dp.toPx(),
                flickMinPeakSpeed = 0.35.dp.toPx(),
            )
        }
    }
}

/**
 * Shared shake/drag detector used by the dice container and by the whole board.
 * Board-wide gestures do not consume pointer events, so piece taps still work.
 */
@Composable
fun Modifier.diceGestureInput(
    enabled: Boolean,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    config: GestureConfig,
    audio: DiceAudioController,
    consumeChanges: Boolean,
    silentShortGestures: Boolean = false,
    onGestureStart: () -> Unit = {},
    onDelta: (Offset) -> Unit = {},
    onGestureEnd: () -> Unit = {},
    onRoll: (GestureFeatures) -> Unit,
    onInvalid: (String) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentSound by rememberUpdatedState(soundEnabled)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentRoll by rememberUpdatedState(onRoll)
    val currentInvalid by rememberUpdatedState(onInvalid)
    val currentStart by rememberUpdatedState(onGestureStart)
    val currentDelta by rememberUpdatedState(onDelta)
    val currentEnd by rememberUpdatedState(onGestureEnd)

    return this.pointerInput(enabled, consumeChanges, silentShortGestures, config) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val samples = mutableListOf(MotionSample(down.uptimeMillis, down.position.x, down.position.y))
            var lastPosition = down.position
            var moved = false
            var rattleStarted = false
            var lastHaptic = 0L
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.positionChanged()) {
                        if (!moved) {
                            moved = true
                            currentStart()
                        }
                        val delta = change.position - lastPosition
                        lastPosition = change.position
                        samples += MotionSample(change.uptimeMillis, change.position.x, change.position.y)
                        currentDelta(delta)
                        val intensity = (delta.getDistance() / 26f).coerceIn(0.05f, 1f)
                        if (currentSound) {
                            rattleStarted = true
                            audio.startOrUpdateRattle(intensity)
                        }
                        if (currentHaptics && change.uptimeMillis - lastHaptic > 90) {
                            lastHaptic = change.uptimeMillis
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        if (consumeChanges) change.consume()
                    }
                    if (!change.pressed) {
                        samples += MotionSample(change.uptimeMillis, change.position.x, change.position.y)
                        break
                    }
                }
            } finally {
                if (rattleStarted) audio.stopRattle()
                if (moved) currentEnd()
            }
            when (val result = GestureNormalizer.normalize(samples, config)) {
                is GestureNormalization.Accepted -> currentRoll(result.features)
                is GestureNormalization.Rejected -> {
                    if (!silentShortGestures ||
                        (result.reason != GestureRejection.TOO_SHORT &&
                            result.reason != GestureRejection.TOO_FEW_SAMPLES &&
                            result.reason != GestureRejection.ZERO_DURATION)
                    ) {
                        currentInvalid(result.reason.message())
                    }
                }
            }
        }
    }
}

internal fun GestureRejection.message(): String = when (this) {
    GestureRejection.TOO_FEW_SAMPLES, GestureRejection.ZERO_DURATION -> "Use a quick shake or drag."
    GestureRejection.TOO_SHORT -> "Shake or drag farther."
    GestureRejection.TOO_SLOW -> "Move faster to roll."
    GestureRejection.TOO_LONG -> "Too slow. Try a quick shake."
}
