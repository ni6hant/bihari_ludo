package com.ni6hant.bihari_ludo.ui.game

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ni6hant.bihari_ludo.audio.DiceAudioController
import com.ni6hant.bihari_ludo.dice.GestureFeatures
import com.ni6hant.bihari_ludo.ui.GameUiState
import com.ni6hant.bihari_ludo.ui.theme.displayName
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerState

@Composable
fun GameScreen(
    state: GameUiState,
    onRoll: (GestureFeatures) -> Unit,
    onInvalidGesture: (String) -> Unit,
    onValueDropped: (Int, PieceKey) -> Unit,
    onPieceTapped: (PieceKey) -> Unit,
    onShowRules: () -> Unit,
    onLeave: () -> Unit,
    onSettings: () -> Unit = {},
    onDebug: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val game = state.game ?: return
    val dark = isSystemInDarkTheme()
    val activeColor = game.activePlayer.color.ludoColor(dark)
    val context = LocalContext.current
    val audio = remember { DiceAudioController(context.applicationContext) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showLeaveDialog by remember { mutableStateOf(false) }
    // Edge protection while dragging gottis: the system back gesture cannot be
    // disabled by an app, so it is intercepted instead. Locked (default) shows
    // a small "swipe twice" toast; a second back within 2s opens the dialog.
    var backLocked by remember { mutableStateOf(true) }
    var lastBackAt by remember { mutableStateOf(0L) }
    BackHandler {
        if (!backLocked) {
            showLeaveDialog = true
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackAt < 2_000) {
                showLeaveDialog = true
            } else {
                Toast.makeText(context, "Swipe twice for back button", Toast.LENGTH_SHORT).show()
            }
            lastBackAt = now
        }
    }

    LaunchedEffect(state.volume) { audio.setVolume(state.volume) }
    LaunchedEffect(state.soundEnabled) { if (!state.soundEnabled) audio.stopRattle() }
    // One slight tap per animated gotti step.
    LaunchedEffect(state.moveTrail?.visibleSteps, state.moveTrail?.pieceKeys) {
        val trail = state.moveTrail
        if (state.soundEnabled && trail != null && trail.visibleSteps > 0) audio.playTap()
    }
    LaunchedEffect(state.returningGottis.map { it.id }) {
        if (state.soundEnabled && state.returningGottis.isNotEmpty()) audio.playReturn()
    }
    LaunchedEffect(state.threeSixesNotice?.id) {
        if (state.soundEnabled && state.threeSixesNotice != null) audio.playFail()
    }
    // Centre celebration sounds: knife on elimination, chime on home arrival.
    LaunchedEffect(state.celebration?.id) {
        val event = state.celebration ?: return@LaunchedEffect
        if (!state.soundEnabled) return@LaunchedEffect
        when (event.type) {
            com.ni6hant.bihari_ludo.ui.CelebrationType.CAPTURE -> audio.playKnife()
            com.ni6hant.bihari_ludo.ui.CelebrationType.HOME -> audio.playParty()
        }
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
                    game.activePlayer.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = activeColor,
                )
            }
            if (com.ni6hant.bihari_ludo.BuildConfig.DEBUG) {
                TextButton(onClick = onDebug) { Text("Debug") }
            }
            TextButton(
                onClick = { backLocked = !backLocked },
                modifier = Modifier.semantics {
                    contentDescription = if (backLocked) "Back gesture locked" else "Back gesture unlocked"
                },
            ) {
                Text(if (backLocked) "Unlock" else "Lock", fontSize = 12.sp)
            }
            TextButton(
                onClick = onSettings,
                modifier = Modifier.semantics { contentDescription = "Settings" },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
            ) {
                com.ni6hant.bihari_ludo.ui.components.SettingsGearIcon(Modifier.size(18.dp))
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
                    rank = game.rankOf(player.id),
                    destroyedFaces = if (state.destroyedForPlayerId == player.id) {
                        state.destroyedValues
                    } else {
                        emptyList()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                // Keeps edge swipes on the board (dragging gottis) from being
                // taken as the system back gesture where Android allows it.
                .systemGestureExclusion(),
            contentAlignment = Alignment.Center,
        ) {
            LudoBoard(
                state = game,
                legalActions = state.legalActions,
                selectedTokenId = state.selectedTokenId,
                onPieceTapped = onPieceTapped,
                modifier = Modifier.fillMaxSize(),
                moveTrail = state.moveTrail,
                blockedPath = state.blockedPath,
                celebration = state.celebration,
                returningGottis = state.returningGottis,
                threeSixesNotice = state.threeSixesNotice,
                fadedLastRoll = state.fadedLastRoll,
                rollReminder = state.rollReminder,
                onValueDropped = onValueDropped,
                baseConsole = { color, consoleModifier, onValueDragEnd, onTokenDragChanged ->
                    BaseDiceConsole(
                        state = state,
                        game = game,
                        audio = audio,
                        color = color,
                        seat = color.side(),
                        onRoll = onRoll,
                        onInvalid = onInvalidGesture,
                        onValueDragEnd = onValueDragEnd,
                        onTokenDragChanged = onTokenDragChanged,
                        modifier = consoleModifier,
                    )
                },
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

@Composable
private fun KillDeathCounter(kills: Int, deaths: Int, tint: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KillIcon(tint)
        Text(
            kills.toString(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(3.dp))
        DeathIcon()
        Text(
            deaths.toString(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A player-coloured gotti with a slash through it: gottis eliminated. */
@Composable
private fun KillIcon(tint: Color) {
    Canvas(Modifier.size(11.dp)) {
        val r = size.minDimension / 2f
        drawCircle(tint, radius = r, center = center)
        drawLine(
            Color.White,
            Offset(center.x - r * 0.6f, center.y + r * 0.6f),
            Offset(center.x + r * 0.6f, center.y - r * 0.6f),
            strokeWidth = size.width * 0.18f,
            cap = StrokeCap.Round,
        )
    }
}

/** A cracked outline: this player's gottis were eliminated. */
@Composable
private fun DeathIcon() {
    Canvas(Modifier.size(11.dp)) {
        val muted = Color(0xFFB0A79E)
        val stroke = size.width * 0.13f
        drawCircle(
            muted,
            radius = size.minDimension / 2f - stroke / 2,
            style = Stroke(width = stroke),
        )
        drawLine(
            muted,
            Offset(size.width * 0.30f, size.height * 0.30f),
            Offset(size.width * 0.70f, size.height * 0.70f),
            strokeWidth = stroke,
        )
        drawLine(
            muted,
            Offset(size.width * 0.70f, size.height * 0.30f),
            Offset(size.width * 0.30f, size.height * 0.70f),
            strokeWidth = stroke,
        )
    }
}

@Composable
private fun PlayerBadge(
    player: PlayerState,
    active: Boolean,
    destroyedFaces: List<Int>,
    modifier: Modifier = Modifier,
    rank: Int? = null,
) {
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
                } else if (rank != null) {
                    Spacer(Modifier.width(4.dp))
                    Text("#$rank", fontSize = 9.sp, fontWeight = FontWeight.Black, color = color)
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KillDeathCounter(kills = player.kills, deaths = player.deaths, tint = color)
            }
            if (destroyedFaces.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    destroyedFaces.forEach { face ->
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFB3261E)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                face.toString(),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}
