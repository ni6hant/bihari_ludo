package com.bihariludo.app.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.DiceToken
import com.bihariludo.engine.GameState

@Composable
internal fun DiceValueChip(
    state: GameUiState,
    token: DiceToken,
    accent: Color,
    onTokenSelected: (Int) -> Unit,
    contentRotation: Float,
) {
    val selected = state.selectedTokenId == token.id
    val hasAction = state.legalActions.any { it.tokenId == token.id }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .alpha(if (hasAction) 1f else 0.55f)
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
        Box(Modifier.fillMaxWidth().graphicsLayer { rotationZ = contentRotation }) {
            DieFace(
                face = token.face,
                highlightFace = null,
                modifier = Modifier.fillMaxWidth(),
                background = Color.White,
                pipColor = Color(0xFF241C1A),
            )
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

@Composable
internal fun DockEmptyValues(
    state: GameUiState,
    compact: Boolean = false,
    rotation: Float = 0f,
) {
    Text(
        if (state.canRoll) "Shake to roll" else "Wait",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = (if (compact) Modifier.width(130.dp) else Modifier)
            .graphicsLayer { rotationZ = rotation },
    )
}

@Composable
internal fun DockHint(state: GameUiState, rotation: Float = 0f) {
    val hint = state.diceHint ?: return
    Spacer(Modifier.height(3.dp))
    Text(
        hint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.graphicsLayer { rotationZ = rotation },
    )
}

private data class StatusBadge(val symbol: String, val value: String, val description: String)

private fun statusBadges(game: GameState, state: GameUiState): List<StatusBadge> = buildList {
    if (game.turn.openingAttemptActive) {
        add(StatusBadge("6", game.turn.openingAttemptsRemaining.toString(), "opening attempts left"))
    }
    if (game.turn.extraRollsAvailable > 0) {
        add(StatusBadge("↻", "×${game.turn.extraRollsAvailable}", "extra rolls"))
    }
    if (game.turn.pendingBonuses.isNotEmpty()) {
        add(StatusBadge("★", "×${game.turn.pendingBonuses.size}", "bonus runs queued"))
    }
    if (game.turn.frozenPieceKeys.isNotEmpty()) {
        add(StatusBadge("❄", "×${game.turn.frozenPieceKeys.size}", "frozen pieces"))
    }
    if (game.settings.threeSixesEnabled && game.turn.consecutiveSixes > 0) {
        add(StatusBadge("6", "${game.turn.consecutiveSixes}/3", "consecutive sixes"))
    }
    if (state.autoApplyPending) {
        add(StatusBadge("A", "", "auto-playing the only legal move"))
    }
}

@Composable
internal fun StatusStrip(game: GameState, state: GameUiState, accent: Color, rotation: Float = 0f) {
    val badges = statusBadges(game, state)
    if (badges.isEmpty()) return
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .graphicsLayer { rotationZ = rotation },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        badges.forEach { StatusPill(it, accent) }
    }
}

@Composable
internal fun StatusColumn(game: GameState, state: GameUiState, accent: Color) {
    val badges = statusBadges(game, state).take(2)
    if (badges.isEmpty()) return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        badges.forEach { StatusPill(it, accent) }
    }
}

@Composable
private fun StatusPill(badge: StatusBadge, accent: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        modifier = Modifier.semantics {
            contentDescription = "${badge.description}: ${badge.value}".trim()
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(badge.symbol, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = accent)
            if (badge.value.isNotEmpty()) {
                Text(
                    badge.value,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
