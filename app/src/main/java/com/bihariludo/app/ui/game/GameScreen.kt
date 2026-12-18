package com.bihariludo.app.ui.game

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bihariludo.app.audio.DiceAudioController
import com.bihariludo.app.dice.GestureFeatures
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerState
import com.bihariludo.engine.TurnPhase
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    state: GameUiState,
    onRoll: (GestureFeatures) -> Unit,
    onInvalidGesture: (String) -> Unit,
    onTokenSelected: (Int) -> Unit,
    onPieceTapped: (PieceKey) -> Unit,
    onShowRules: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val game = state.game ?: return
    val dark = isSystemInDarkTheme()
    val activeColor = game.activePlayer.color.ludoColor(dark)
    val context = LocalContext.current
    val audio = remember { DiceAudioController(context.applicationContext) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val maxHover = with(density) { 130.dp.toPx() }
    val gestureConfig = rememberDiceGestureConfig()
    var boardHover by remember { mutableStateOf(Offset.Zero) }
    var boardDragging by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    BackHandler { showLeaveDialog = true }

    LaunchedEffect(state.volume) { audio.setVolume(state.volume) }
    LaunchedEffect(state.soundEnabled) { if (!state.soundEnabled) audio.stopRattle() }
    DisposableEffect(lifecycleOwner, audio) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) audio.stopRattle()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audio.release()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Bihari Ludo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    "${game.activePlayer.name}'s turn · ${game.players.size} players",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = activeColor,
                )
            }
            TextButton(onClick = onShowRules) { Text("Rules") }
            TextButton(onClick = { showLeaveDialog = true }) { Text("Exit") }
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            game.players.forEach { player ->
                PlayerBadge(
                    player = player,
                    active = player.id == game.activePlayerId,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .testTag("board_gesture_area")
                .diceGestureInput(
                    enabled = state.canRoll,
                    soundEnabled = state.soundEnabled,
                    hapticsEnabled = state.hapticsEnabled,
                    config = gestureConfig,
                    audio = audio,
                    consumeChanges = false,
                    silentShortGestures = true,
                    onGestureStart = {
                        boardDragging = true
                        boardHover = Offset.Zero
                    },
                    onDelta = { delta ->
                        boardHover = Offset(
                            (boardHover.x + delta.x).coerceIn(-maxHover, maxHover),
                            (boardHover.y + delta.y).coerceIn(-maxHover, maxHover),
                        )
                    },
                    onGestureEnd = {
                        boardDragging = false
                        boardHover = Offset.Zero
                    },
                    onRoll = onRoll,
                    onInvalid = onInvalidGesture,
                ),
            contentAlignment = Alignment.Center,
        ) {
            LudoBoard(
                state = game,
                legalActions = state.legalActions,
                selectedTokenId = state.selectedTokenId,
                onPieceTapped = onPieceTapped,
                modifier = Modifier.fillMaxSize(),
            )
            if (boardDragging) {
                val face = (((abs(boardHover.x) + abs(boardHover.y)) / 22f).toInt() % 6) + 1
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset {
                            IntOffset(boardHover.x.roundToInt(), boardHover.y.roundToInt())
                        }
                        .size(48.dp)
                        .alpha(0.88f),
                ) {
                    DieFace(
                        face = face,
                        highlightFace = null,
                        modifier = Modifier.fillMaxSize(),
                        background = activeColor,
                        pipColor = if (activeColor.luminance() > 0.45f) Color(0xFF2A2100) else Color.White,
                    )
                }
            }
        }

        DicePanel(
            state = state,
            game = game,
            audio = audio,
            onRoll = onRoll,
            onInvalidGesture = onInvalidGesture,
            onTokenSelected = onTokenSelected,
        )
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave this game?") },
            text = { Text("Your current game is saved locally and can be resumed from the setup screen.") },
            confirmButton = {
                TextButton(onClick = {
                    showLeaveDialog = false
                    onLeave()
                }) { Text("Save & exit") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text("Keep playing") }
            },
        )
    }
}

@Composable
private fun PlayerBadge(player: PlayerState, active: Boolean, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val color = player.color.ludoColor(dark)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) color.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        ),
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    player.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "Home ${player.piecesHome}/4" + if (active) " · TURN" else "",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DicePanel(
    state: GameUiState,
    game: GameState,
    audio: DiceAudioController,
    onRoll: (GestureFeatures) -> Unit,
    onInvalidGesture: (String) -> Unit,
    onTokenSelected: (Int) -> Unit,
) {
    val turn = game.turn
    val activeColor = game.activePlayer.color.ludoColor(isSystemInDarkTheme())
    val highlightFace = when (game.settings.diceProfile) {
        DiceProfile.RED_SIX -> 6
        DiceProfile.RED_ONE -> 1
        else -> null
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DiceContainer(
                    enabled = state.canRoll,
                    lastRoll = turn.lastRoll,
                    highlightFace = highlightFace,
                    playerColor = activeColor,
                    playerName = game.activePlayer.name,
                    soundEnabled = state.soundEnabled,
                    hapticsEnabled = state.hapticsEnabled,
                    audio = audio,
                    onRoll = onRoll,
                    onInvalid = onInvalidGesture,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        turn.message.ifBlank { "Shake the dice box to roll." },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(5.dp))
                    StatusPills(game, state)
                    Spacer(Modifier.height(7.dp))
                    DiceTokenRow(
                        state = state,
                        game = game,
                        onTokenSelected = onTokenSelected,
                    )
                    val hint = state.diceHint
                    if (hint != null) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (turn.tokens.isNotEmpty()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "Select a value, then tap a highlighted piece.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiceTokenRow(
    state: GameUiState,
    game: GameState,
    onTokenSelected: (Int) -> Unit,
) {
    val tokens = game.turn.tokens
    if (tokens.isEmpty()) {
        Text(
            if (state.canRoll) "No values waiting · shake to roll" else "Waiting for the current move",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tokens.forEach { token ->
            val selected = state.selectedTokenId == token.id
            val hasAction = state.legalActions.any { it.tokenId == token.id }
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .alpha(if (hasAction) 1f else 0.55f)
                    .clip(shape)
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = shape,
                    )
                    .clickable { onTokenSelected(token.id) }
                    .semantics {
                        contentDescription = "Dice value ${token.face}" +
                            if (hasAction) "" else ", no legal move"
                        this.selected = selected
                    }
                    .padding(5.dp),
            ) {
                DieFace(
                    face = token.face,
                    highlightFace = null,
                    modifier = Modifier.fillMaxSize(),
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
}

@Composable
private fun StatusPills(game: GameState, state: GameUiState) {
    val pills = buildList {
        if (game.turn.openingAttemptActive) add("Opening ${game.turn.openingAttemptsRemaining} left")
        if (game.turn.extraRollsAvailable > 0) add("Extra roll ×${game.turn.extraRollsAvailable}")
        if (game.turn.pendingBonuses.isNotEmpty()) add("Bonus queued ×${game.turn.pendingBonuses.size}")
        if (game.turn.frozenPieceKeys.isNotEmpty()) add("Frozen ×${game.turn.frozenPieceKeys.size}")
        if (game.settings.threeSixesEnabled && game.turn.consecutiveSixes > 0) {
            add("Six streak ${game.turn.consecutiveSixes}/3")
        }
        if (state.autoApplyPending) add("Auto-playing the only legal move")
        if (game.turn.phase == TurnPhase.AWAITING_ALLOCATION && game.turn.extraRollsAvailable > 0) {
            add("You may use a value or roll again")
        }
    }
    if (pills.isEmpty()) return
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        pills.forEach { text ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            ) {
                Text(
                    text,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
