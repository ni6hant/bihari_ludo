package com.bihariludo.app.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bihariludo.app.BuildConfig
import com.bihariludo.app.audio.DiceAudioController
import com.bihariludo.app.dice.GestureFeatures
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.app.ui.theme.displayName
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    state: GameUiState,
    onRoll: (GestureFeatures) -> Unit,
    onInvalidGesture: (String) -> Unit,
    onTokenSelected: (Int) -> Unit,
    onPieceTapped: (PieceKey) -> Unit,
    onShowRules: () -> Unit,
    onLeave: () -> Unit,
    onDebug: () -> Unit = {},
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
    var floatingDie by remember { mutableStateOf<FloatingDie?>(null) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    BackHandler { showLeaveDialog = true }

    LaunchedEffect(state.volume) { audio.setVolume(state.volume) }
    LaunchedEffect(state.soundEnabled) { if (!state.soundEnabled) audio.stopRattle() }
    LaunchedEffect(game.activePlayerId) {
        if (floatingDie != null && floatingDie?.playerId != game.activePlayerId) {
            floatingDie = null
        }
    }
    LaunchedEffect(game.rollHistory.size) {
        val die = floatingDie
        if (die?.settling != true || game.rollHistory.isEmpty()) return@LaunchedEffect
        val finalFace = game.rollHistory.last().face
        val distance = die.velocity.getDistance()
        val direction = if (distance > 0.1f) {
            Offset(die.velocity.x / distance, die.velocity.y / distance)
        } else {
            Offset(0f, 1f)
        }
        val travel = direction * with(density) { 26.dp.toPx() }
        val start = die.offset
        repeat(12) { step ->
            if (floatingDie?.settling != true) return@LaunchedEffect
            val t = (step + 1) / 12f
            val eased = 1f - (1f - t) * (1f - t)
            floatingDie = floatingDie?.copy(
                offset = Offset(
                    (start.x + travel.x * eased).coerceIn(-maxHover, maxHover),
                    (start.y + travel.y * eased).coerceIn(-maxHover, maxHover),
                ),
                face = if (step < 11) ((finalFace + step * 2) % 6) + 1 else finalFace,
                spin = (1f - eased) * 720f,
            )
            delay((26 + step * 4).toLong())
        }
        delay(260)
        if (floatingDie?.settling == true) floatingDie = null
    }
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
            if (BuildConfig.DEBUG) {
                TextButton(onClick = onDebug) { Text("Debug") }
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

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                            boardHover = Offset.Zero
                            floatingDie = null
                        },
                        onDelta = { delta ->
                            boardHover = Offset(
                                (boardHover.x + delta.x).coerceIn(-maxHover, maxHover),
                                (boardHover.y + delta.y).coerceIn(-maxHover, maxHover),
                            )
                            floatingDie = FloatingDie(
                                offset = boardHover,
                                face = (((abs(boardHover.x) + abs(boardHover.y)) / 22f).toInt() % 6) + 1,
                                settling = false,
                                playerId = game.activePlayerId,
                                color = activeColor,
                                spin = (boardHover.x + boardHover.y) / 3f,
                                velocity = delta,
                            )
                        },
                        onGestureEnd = {},
                        onRoll = { features ->
                            floatingDie = floatingDie?.copy(settling = true)
                            onRoll(features)
                        },
                        onInvalid = { message ->
                            floatingDie = null
                            onInvalidGesture(message)
                        },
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
                val die = floatingDie
                if (die != null) {
                    val settleScale by animateFloatAsState(
                        targetValue = if (die.settling) 1f else 1.12f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                        label = "floating-die-scale",
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(die.offset.x.roundToInt(), die.offset.y.roundToInt())
                            }
                            .size(36.dp)
                            .alpha(0.92f)
                            .graphicsLayer {
                                scaleX = settleScale
                                scaleY = settleScale
                                rotationZ = if (die.settling) die.spin else (die.offset.x + die.offset.y) / 6f
                            },
                    ) {
                        DieFace(
                            face = die.face,
                            highlightFace = null,
                            modifier = Modifier.fillMaxSize(),
                            background = die.color,
                            pipColor = if (die.color.luminance() > 0.45f) Color(0xFF2A2100) else Color.White,
                        )
                    }
                }
            }

            val side = game.activePlayer.color.side()
            // Pinwheel placement keeps the dock on the player's side while
            // leaving their own base pieces reachable.
            val dockModifier = when (side) {
                PlayerSide.LEFT -> Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 4.dp)
                PlayerSide.BOTTOM -> Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 4.dp)
                PlayerSide.RIGHT -> Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 4.dp)
                PlayerSide.TOP -> Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 4.dp)
            }
            PlayerDock(
                state = state,
                game = game,
                onTokenSelected = onTokenSelected,
                modifier = dockModifier,
            )
        }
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

private data class FloatingDie(
    val offset: Offset,
    val face: Int?,
    val settling: Boolean,
    val playerId: Int,
    val color: Color,
    val spin: Float,
    val velocity: Offset,
)

@Composable
private fun PlayerBadge(player: PlayerState, active: Boolean, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val color = player.color.ludoColor(dark)
    Surface(
        modifier = modifier.semantics {
            contentDescription = buildString {
                append(player.name)
                append(", ")
                append(player.color.displayName())
                if (active) append(", current turn")
            }
        },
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
                if (active) {
                    Spacer(Modifier.width(4.dp))
                    Text("▶", fontSize = 8.sp, color = color)
                }
            }
        }
    }
}
