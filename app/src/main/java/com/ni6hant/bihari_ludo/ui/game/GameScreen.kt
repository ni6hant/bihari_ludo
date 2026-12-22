package com.ni6hant.bihari_ludo.ui.game

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.ni6hant.bihari_ludo.ui.info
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
    onUndo: () -> Unit = {},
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
    // disabled by an app, so it is intercepted instead. The first back shows a
    // small "swipe twice" toast; a second back within 2s opens the exit menu.
    var lastBackAt by remember { mutableStateOf(0L) }
    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackAt < 2_000) {
            showLeaveDialog = true
        } else {
            Toast.makeText(context, "Swipe twice for back button", Toast.LENGTH_SHORT).show()
        }
        lastBackAt = now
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
            com.ni6hant.bihari_ludo.ui.CelebrationType.WIN -> audio.playWin(event.playerColor)
        }
    }
    // Medal banner: a funny sting plus an optional spoken line.
    var ttsReady by remember { mutableStateOf(false) }
    val ttsHolder = remember { arrayOfNulls<android.speech.tts.TextToSpeech>(1) }
    DisposableEffect(state.soundEnabled) {
        if (state.soundEnabled) {
            val engine = android.speech.tts.TextToSpeech(context) { status ->
                ttsReady = status == android.speech.tts.TextToSpeech.SUCCESS
            }
            ttsHolder[0] = engine
            onDispose {
                ttsReady = false
                ttsHolder[0] = null
                runCatching { engine.stop() }
                runCatching { engine.shutdown() }
            }
        } else {
            onDispose { }
        }
    }
    LaunchedEffect(state.achievementToast?.id, ttsReady) {
        val toast = state.achievementToast ?: return@LaunchedEffect
        if (!state.soundEnabled) return@LaunchedEffect
        val info = toast.achievement.info()
        // Each achievement has its own jingle; fall back to the shared sting.
        if (!audio.playAchievement(toast.achievement)) {
            when (info.sound) {
                com.ni6hant.bihari_ludo.ui.MedalSound.FANFARE -> audio.playMedalFanfare()
                com.ni6hant.bihari_ludo.ui.MedalSound.POP -> audio.playMedalPop()
                com.ni6hant.bihari_ludo.ui.MedalSound.WAH -> audio.playMedalWah()
            }
        }
        if (ttsReady) {
            runCatching {
                ttsHolder[0]?.speak(
                    "${info.title}! ${info.line}",
                    android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                    null,
                    "medal-${toast.id}",
                )
            }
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
        // Fixed height so appearing buttons (Undo/Debug) never move the board.
        Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Bihari Ludo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    game.activePlayer.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = activeColor,
                    maxLines = 1,
                )
            }
            if (com.ni6hant.bihari_ludo.BuildConfig.DEBUG) {
                TextButton(onClick = onDebug) { Text("Debug") }
            }
            if (state.canUndo) {
                // Offered for five seconds (or until the next roll).
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier.semantics { contentDescription = "Undo last move" },
                ) {
                    Text("↶ Undo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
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
        // Fixed height: medals, counters and destroyed-value rows come and go
        // inside a badge without ever resizing the board below.
        Row(
            Modifier.height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
                savedMedal = state.achievementToast?.takeIf {
                    it.achievement == com.bihariludo.engine.Achievement.SAVED
                },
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
            // Medal banner: floats over the top of the board area, never
            // blocking a tap (no pointer input).
            state.achievementToast?.let { toast ->
                AchievementBanner(
                    toast = toast,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp),
                )
            }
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
    Column(
        modifier = modifier.semantics {
            contentDescription = buildString {
                append(player.name)
                append(", ")
                append(player.color.displayName())
                if (active) append(", current turn")
            }
        },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Name square.
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (active) color.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (active) 2.dp else 1.dp,
                color = if (active) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    Text(
                        if (rank == 1) "Winner 1st" else ordinal(rank),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        color = color,
                    )
                }
            }
        }
        // Dedicated coloured stats square: kills, deaths, medals and the
        // values lost this turn. Its fixed content never resizes the board.
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = color.copy(alpha = if (active) 0.22f else 0.10f),
            border = BorderStroke(1.dp, color.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KillDeathCounter(kills = player.kills, deaths = player.deaths, tint = color)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        player.achievements.take(5).forEach { achievement ->
                            MedalDot(achievement = achievement, tint = color, size = 10.dp)
                        }
                        if (player.achievements.size > 5) {
                            Text(
                                "+${player.achievements.size - 5}",
                                fontSize = 7.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (destroyedFaces.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        destroyedFaces.take(4).forEach { face ->
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFB3261E)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    face.toString(),
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun ordinal(rank: Int): String = when {
    rank % 100 in 11..13 -> "${rank}th"
    rank % 10 == 1 -> "${rank}st"
    rank % 10 == 2 -> "${rank}nd"
    rank % 10 == 3 -> "${rank}rd"
    else -> "${rank}th"
}

/** Tiny gold medal with the achievement glyph, used on badges and banners. */
@Composable
internal fun MedalDot(
    achievement: com.bihariludo.engine.Achievement,
    tint: Color,
    size: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val info = achievement.info()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFFFFC107))
            .border(1.dp, tint, CircleShape)
            .semantics { contentDescription = info.title },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            info.glyph,
            fontSize = (size.value * 0.55f).sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF2A211B),
        )
    }
}

/** Medal banner shown briefly when a player earns an achievement. */
@Composable
internal fun AchievementBanner(
    toast: com.ni6hant.bihari_ludo.ui.AchievementToast,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val accent = toast.playerColor.ludoColor(dark)
    val info = toast.achievement.info()
    // Linger, then fade away slowly. A newer medal gets a new id and restarts this.
    val fade = remember(toast.id) { Animatable(0f) }
    LaunchedEffect(toast.id) {
        fade.animateTo(1f, tween(durationMillis = 220))
        delay(3_600)
        fade.animateTo(0f, tween(durationMillis = 900))
    }
    Surface(
        modifier = modifier.graphicsLayer { alpha = fade.value },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, accent),
        shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MedalDot(achievement = toast.achievement, tint = accent, size = 24.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "${info.title} · ${toast.playerName}",
                    fontWeight = FontWeight.Black,
                    color = accent,
                )
                Text(
                    info.line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
