package com.bihariludo.app.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.engine.DiceToken

/**
 * One earned dice value. When several allocations are possible the value blinks
 * slowly so the player knows a decision is required.
 */
@Composable
internal fun DiceValueChip(
    state: GameUiState,
    token: DiceToken,
    accent: Color,
    onTokenSelected: (Int) -> Unit,
    contentRotation: Float,
    size: Dp = 42.dp,
) {
    val selected = state.selectedTokenId == token.id
    val hasAction = state.legalActions.any { it.tokenId == token.id }
    val needsDecision = hasAction && state.legalActions.size > 1
    val blink = rememberInfiniteTransition(label = "value-blink").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "value-blink-alpha",
    )
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .alpha(if (needsDecision) blink.value else if (hasAction) 1f else 0.55f)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = shape,
            )
            .clickable { onTokenSelected(token.id) }
            .semantics {
                contentDescription = "Dice value ${token.face}" +
                    if (hasAction) "" else ", no legal move"
                this.selected = selected
            }
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = contentRotation },
        ) {
            DieFace(
                face = token.face,
                highlightFace = null,
                modifier = Modifier.fillMaxWidth(),
                background = Color.White,
                pipColor = Color(0xFF241C1A),
            )
            if (size >= 24.dp) {
                Text(
                    token.face.toString(),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
    }
}
