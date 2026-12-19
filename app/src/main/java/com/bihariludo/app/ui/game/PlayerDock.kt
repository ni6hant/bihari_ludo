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

/**
 * Turn controls anchored to the active player's side. Top/bottom seats use a
 * horizontal dock (the top one mirrors its non-interactive labels); left/right
 * seats use a narrow vertical dock so interactive value targets stay in real
 * layout bounds rather than relying on rotated hit testing.
 */
@Composable
fun PlayerDock(
    state: GameUiState,
    game: GameState,
    onTokenSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = game.activePlayer
    val side = player.color.side()
    val color = player.color.ludoColor(isSystemInDarkTheme())
    val dockModifier = modifier
        .testTag("player_dock_${player.id}")
        .semantics {
            contentDescription = "${player.name}'s turn dock, facing ${side.label}. ${game.turn.message}"
        }
    when (side) {
        PlayerSide.LEFT, PlayerSide.RIGHT -> SideDock(
            state = state,
            game = game,
            side = side,
            color = color,
            onTokenSelected = onTokenSelected,
            modifier = dockModifier,
        )
        PlayerSide.TOP, PlayerSide.BOTTOM -> HorizontalDock(
            state = state,
            game = game,
            flipped = side == PlayerSide.TOP,
            color = color,
            onTokenSelected = onTokenSelected,
            modifier = dockModifier,
        )
    }
}

@Composable
private fun HorizontalDock(
    state: GameUiState,
    game: GameState,
    flipped: Boolean,
    color: Color,
    onTokenSelected: (Int) -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.width(300.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(2.dp, color),
        shadowElevation = 10.dp,
    ) {
        Column(Modifier.padding(8.dp)) {
            DockHeader(game, color, flipped)
            Spacer(Modifier.height(5.dp))
            Column(Modifier.fillMaxWidth()) {
                StatusStrip(game, state, color, if (flipped) 180f else 0f)
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tokens = game.turn.tokens
                    if (tokens.isEmpty()) {
                        DockEmptyValues(state, rotation = if (flipped) 180f else 0f)
                    } else {
                        tokens.forEach { token ->
                            DiceValueChip(
                                state = state,
                                token = token,
                                accent = color,
                                onTokenSelected = onTokenSelected,
                                contentRotation = if (flipped) 180f else 0f,
                            )
                        }
                    }
                }
                DockHint(state, rotation = if (flipped) 180f else 0f)
            }
        }
    }
}

@Composable
private fun SideDock(
    state: GameUiState,
    game: GameState,
    side: PlayerSide,
    color: Color,
    onTokenSelected: (Int) -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.width(150.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(2.dp, color),
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RotatedSeatLabel(game, side, color)
            Spacer(Modifier.height(5.dp))
            val tokens = game.turn.tokens
            if (tokens.isEmpty()) {
                DockEmptyValues(state, compact = true)
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 78.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    tokens.forEach { token ->
                        DiceValueChip(
                            state = state,
                            token = token,
                            accent = color,
                            onTokenSelected = onTokenSelected,
                            contentRotation = side.rotationZ,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            StatusColumn(game, state, color)
            DockHint(state)
        }
    }
}

@Composable
private fun RotatedSeatLabel(game: GameState, side: PlayerSide, color: Color) {
    val player = game.activePlayer
    Box(
        modifier = Modifier
            .width(26.dp)
            .height(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .requiredWidth(112.dp)
                .rotate(side.rotationZ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                player.name,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                "▶ YOUR TURN",
                color = color,
                fontWeight = FontWeight.Black,
                fontSize = 8.sp,
            )
        }
    }
}

@Composable
private fun DockHeader(game: GameState, color: Color, flipped: Boolean) {
    val player = game.activePlayer
    Row(
        modifier = Modifier.graphicsLayer { rotationZ = if (flipped) 180f else 0f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DieFace(
            face = game.turn.lastRoll,
            highlightFace = null,
            modifier = Modifier.size(26.dp),
            background = Color.White,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            player.name,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        Text(
            "YOUR TURN",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = color,
        )
    }
}

