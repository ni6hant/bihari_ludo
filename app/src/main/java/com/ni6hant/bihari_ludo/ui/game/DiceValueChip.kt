package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Box as LayoutBox
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.ni6hant.bihari_ludo.ui.GameUiState
import com.bihariludo.engine.DiceToken

/**
 * One earned dice value, shown large in the active base. The player drags
 * this value directly onto a gotti to spend it there — values may be used in
 * any order, so a 6 need not be spent before a later 4. Dropping reports the
 * drop point in root coordinates; the board resolves which gotti it landed on.
 */
@Composable
internal fun DiceValueChip(
    state: GameUiState,
    token: DiceToken,
    accent: Color,
    onDragEnd: (tokenId: Int, rootPoint: Offset) -> Unit,
    contentRotation: Float,
    size: Dp = 42.dp,
    onDraggingChanged: (Int?) -> Unit = {},
) {
    val hasAction = state.legalActions.any { it.tokenId == token.id }
    // While a six chain is open the values are only a preview: they are dimmed,
    // not clickable, and never draggable until the rolls are complete.
    val chainOpen = (state.game?.turn?.consecutiveSixes ?: 0) > 0
    val interactive = hasAction
    val selected = state.selectedTokenId == token.id
    val needsDecision = hasAction && state.legalActions.size > 1
    // A quick wobble when this value needs a decision, so it is obvious the
    // game is waiting for the player. No fading: the chip stays solid.
    val wobble by rememberInfiniteTransition(label = "value-wobble").animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 95),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "value-wobble-angle",
    )
    var dragOffset by remember(token.id) { mutableStateOf(Offset.Zero) }
    var dragging by remember(token.id) { mutableStateOf(false) }
    var rootTopLeft by remember(token.id) { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(size)
            .testTag("dice_value_${token.id}")
            .onGloballyPositioned { rootTopLeft = it.positionInRoot() }
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
                rotationZ = if (needsDecision) wobble else 0f
                shadowElevation = if (dragging) 12f else 0f
            }
            .alpha(
                when {
                    chainOpen -> 0.30f
                    hasAction || selected -> 1f
                    else -> 0.55f
                },
            )
            .shadow(if (dragging) 8.dp else 1.dp, shape)
            .clip(shape)
            // Always an ivory die face, never the dark app surface: the value
            // number is dark, so a themed dark background made it invisible.
            .background(if (hasAction || selected) Color(0xFFF3E9D6) else MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (selected) 4.dp else 2.dp,
                color = when {
                    selected -> Color.Black
                    hasAction -> accent
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                },
                shape = shape,
            )
            .semantics {
                contentDescription = "Dice value ${token.face}" +
                    when {
                        chainOpen -> ", roll again before using it"
                        hasAction -> ", drag onto a gotti or tap a gotti to use it"
                        else -> ", no legal move"
                    }
                this.selected = selected
            }
            .pointerInput(token.id, interactive) {
                if (!interactive) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragging = true
                        dragOffset = Offset.Zero
                        onDraggingChanged(token.id)
                    },
                    onDragEnd = {
                        dragging = false
                        val center = rootTopLeft + Offset(size.toPx() / 2f, size.toPx() / 2f) + dragOffset
                        val endPoint = center
                        dragOffset = Offset.Zero
                        onDraggingChanged(null)
                        onDragEnd(token.id, endPoint)
                    },
                    onDragCancel = {
                        dragging = false
                        dragOffset = Offset.Zero
                        onDraggingChanged(null)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffset += dragAmount
                    },
                )
            }
            .padding(3.dp),
    ) {
        LayoutBox(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = contentRotation },
            contentAlignment = Alignment.Center,
        ) {
            // Preview slots show the number only — no dice dots. The
            // underline distinguishes 6 from a rotated 9.
            Text(
                token.face.toString(),
                fontSize = (size.value * 0.58f).sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF241C1A),
                textDecoration = TextDecoration.Underline,
            )
        }
    }
}
