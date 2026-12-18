package com.bihariludo.app.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bihariludo.app.audio.DiceAudioController
import com.bihariludo.app.dice.GestureFeatures
import kotlin.math.abs
import kotlin.math.min

/**
 * Gesture-first dice container. Its colour identifies the active player, and the
 * whole board also accepts shake/drag input through [diceGestureInput].
 */
@Composable
fun DiceContainer(
    enabled: Boolean,
    lastRoll: Int?,
    highlightFace: Int?,
    playerColor: Color,
    playerName: String,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    audio: DiceAudioController,
    onRoll: (GestureFeatures) -> Unit,
    onInvalid: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = rememberDiceGestureConfig()
    val density = LocalDensity.current
    val maxDrag = with(density) { 54.dp.toPx() }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }

    val targetX = if (dragging) dragOffset.x else 0f
    val targetY = if (dragging) dragOffset.y else 0f
    val animatedX by animateFloatAsState(targetX, spring(dampingRatio = 0.55f, stiffness = 600f), label = "dice-x")
    val animatedY by animateFloatAsState(targetY, spring(dampingRatio = 0.55f, stiffness = 600f), label = "dice-y")
    val displayX = if (dragging) dragOffset.x else animatedX
    val displayY = if (dragging) dragOffset.y else animatedY
    val tumbleFace = if (dragging) {
        (((abs(dragOffset.x) + abs(dragOffset.y)) / 22f).toInt() % 6) + 1
    } else {
        lastRoll
    }
    val dieBackground = lerp(Color.White, playerColor, 0.45f)
    val pipColor = if (dieBackground.luminance() > 0.45f) Color(0xFF2A2100) else Color.White

    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .size(126.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .graphicsLayer {
                translationX = displayX
                translationY = displayY
                rotationZ = (displayX / 22f).coerceIn(-14f, 14f)
                rotationX = (-displayY / 28f).coerceIn(-12f, 12f)
                val wobble = min(0.10f, (abs(displayX) + abs(displayY)) / 1_400f)
                scaleX = 1f + wobble
                scaleY = 1f + wobble
            }
            .testTag("dice_container")
            .semantics {
                contentDescription = if (enabled) {
                    "Dice container for $playerName. Shake or drag quickly to roll."
                } else {
                    "Dice container for $playerName, waiting"
                }
                if (!enabled) disabled()
            }
            .diceGestureInput(
                enabled = enabled,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                config = config,
                audio = audio,
                consumeChanges = true,
                onGestureStart = {
                    dragging = true
                    dragOffset = Offset.Zero
                },
                onDelta = { delta ->
                    dragOffset = Offset(
                        (dragOffset.x + delta.x).coerceIn(-maxDrag, maxDrag),
                        (dragOffset.y + delta.y).coerceIn(-maxDrag, maxDrag),
                    )
                },
                onGestureEnd = { dragging = false },
                onRoll = onRoll,
                onInvalid = onInvalid,
            )
            .padding(4.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        playerColor.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ),
            )
            .border(1.5.dp, playerColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.Center) {
                DieFace(
                    face = tumbleFace,
                    highlightFace = highlightFace,
                    modifier = Modifier.size(62.dp),
                    background = dieBackground,
                    pipColor = pipColor,
                )
                if (tumbleFace == null) {
                    Text(
                        "?",
                        color = pipColor,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            Text(
                text = if (enabled) "SHAKE / DRAG" else "WAIT",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun DieFace(
    face: Int?,
    highlightFace: Int?,
    modifier: Modifier = Modifier,
    background: Color = Color.White,
    pipColor: Color = Color(0xFF241C1A),
) {
    val accent = Color(0xFFD32F2F)
    Canvas(modifier) {
        val side = min(size.width, size.height)
        val origin = Offset((size.width - side) / 2f, (size.height - side) / 2f)
        drawRoundRect(
            color = background,
            topLeft = origin,
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.18f),
        )
        if (face == null) {
            return@Canvas
        }
        val pipRadius = side * 0.075f
        val low = side * 0.27f
        val mid = side * 0.5f
        val high = side * 0.73f
        val positions = when (face) {
            1 -> listOf(mid to mid)
            2 -> listOf(low to low, high to high)
            3 -> listOf(low to low, mid to mid, high to high)
            4 -> listOf(low to low, high to low, low to high, high to high)
            5 -> listOf(low to low, high to low, mid to mid, low to high, high to high)
            else -> listOf(
                low to low, low to mid, low to high,
                high to low, high to mid, high to high,
            )
        }
        val color = if (highlightFace == face) accent else pipColor
        positions.forEach { (x, y) ->
            drawCircle(color, pipRadius, origin + Offset(x, y))
        }
    }
}
