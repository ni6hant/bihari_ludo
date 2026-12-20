package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ni6hant.bihari_ludo.audio.DiceAudioController
import com.ni6hant.bihari_ludo.dice.GestureFeatures
import com.ni6hant.bihari_ludo.ui.GameUiState
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PlayerColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val ConsoleDieColor = Color(0xFFF3E9D6)
private val ConsolePipColor = Color(0xFF2A211B)

private data class FlyingDie(
    val id: Int,
    val direction: Offset,
    val startOffset: Offset = Offset.Zero,
    val offset: Offset = Offset.Zero,
    val face: Int? = null,
    val rotation: Float = 0f,
    val settling: Boolean = true,
    val alpha: Float = 0.95f,
)

/**
 * Turn controls live in the empty centre of the active player's base. Only this
 * die square accepts the shake/drag gesture; on release the die flies out over
 * the board, tumbles and settles. The layout is never rotated, so every hit
 * target remains in real bounds; only glyph content is oriented toward the seat.
 */
@Composable
fun BaseDiceConsole(
    state: GameUiState,
    game: GameState,
    audio: DiceAudioController,
    color: PlayerColor,
    seat: PlayerSide,
    onRoll: (GestureFeatures) -> Unit,
    onInvalid: (String) -> Unit,
    onValueDragEnd: (Int, Offset) -> Unit,
    onTokenDragChanged: (Int?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = color.ludoColor(isSystemInDarkTheme())
    val density = LocalDensity.current
    val gestureConfig = rememberDiceGestureConfig()
    var drag by remember { mutableStateOf(Offset.Zero) }
    var releaseDrag by remember { mutableStateOf(Offset.Zero) }
    var lastDelta by remember { mutableStateOf(Offset.Zero) }
    var dieTopLeft by remember { mutableStateOf(Offset.Zero) }
    var dieSizePx by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var flight by remember { mutableStateOf<FlyingDie?>(null) }
    var flightId by remember { mutableIntStateOf(0) }
    var consoleRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    var consoleSizePx by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val configuration = LocalConfiguration.current
    val rotation = seat.rotationZ
    // Once the roll is over and the player has choices to allocate, the die
    // slowly fades so the earned values are the focus.
    val choicesPending = state.legalActions.isNotEmpty() && game.turn.consecutiveSixes == 0
    val consoleDieAlpha by animateFloatAsState(
        if (choicesPending) 0.15f else 1f,
        tween(durationMillis = 700),
        label = "console-die-alpha",
    )

    LaunchedEffect(color) {
        drag = Offset.Zero
        lastDelta = Offset.Zero
        dragging = false
        flight = null
    }
    LaunchedEffect(game.rollHistory.size) {
        val current = flight ?: return@LaunchedEffect
        if (!current.settling || game.rollHistory.isEmpty()) return@LaunchedEffect
        val finalFace = game.rollHistory.last().face
        val distance = current.direction.getDistance().coerceAtLeast(0.001f)
        val direction = Offset(current.direction.x / distance, current.direction.y / distance)
        // Never let the flying die leave the screen: clamp travel so its
        // centre stays a die-radius inside the display on every axis.
        val desiredTravel = with(density) { 150.dp.toPx() }
        val margin = with(density) { 20.dp.toPx() }
        val centre = Offset(
            consoleRootTopLeft.x + consoleSizePx.width / 2f + current.startOffset.x,
            consoleRootTopLeft.y + consoleSizePx.height / 2f + current.startOffset.y,
        )
        val screenWidth = with(density) { configuration.screenWidthDp.dp.toPx() }
        val screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() }
        var maxTravel = desiredTravel
        if (direction.x > 0.001f) maxTravel = minOf(maxTravel, (screenWidth - margin - centre.x) / direction.x)
        if (direction.x < -0.001f) maxTravel = minOf(maxTravel, (margin - centre.x) / direction.x)
        if (direction.y > 0.001f) maxTravel = minOf(maxTravel, (screenHeight - margin - centre.y) / direction.y)
        if (direction.y < -0.001f) maxTravel = minOf(maxTravel, (margin - centre.y) / direction.y)
        val travel = maxTravel.coerceIn(with(density) { 12.dp.toPx() }, desiredTravel)
        repeat(12) { step ->
            val t = (step + 1) / 12f
            val eased = 1f - (1f - t) * (1f - t)
            flight = flight?.copy(
                offset = current.startOffset + direction * travel * eased,
                face = if (step < 11) ((finalFace + step * 2) % 6) + 1 else finalFace,
                rotation = (1f - eased) * 540f,
            )
            delay(40)
        }
        // Hold the settled face so the last rolled value stays readable, then
        // fade the die away slowly once the player has choices to allocate.
        val choicesPending = state.legalActions.isNotEmpty() && game.turn.consecutiveSixes == 0
        delay(if (choicesPending) 350 else 1_400)
        repeat(8) { step ->
            flight = flight?.copy(alpha = 0.95f * (1f - (step + 1) / 8f))
            delay(65)
        }
        if (flight?.id == current.id) flight = null
    }

    Box(
        modifier.onGloballyPositioned { coords ->
            consoleRootTopLeft = coords.positionInRoot()
            consoleSizePx = coords.size
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(2.dp),
        ) {
            // Pickup area is deliberately larger than the visible die so the
            // player does not need to be precise.
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .testTag("base_dice")
                    .onGloballyPositioned { coords ->
                        dieTopLeft = coords.positionInRoot()
                        dieSizePx = coords.size
                    }
                    .graphicsLayer {
                        translationX = drag.x
                        translationY = drag.y
                    }
                    .semantics {
                        contentDescription = "${color.name.lowercase()} die. Shake or drag from this square to roll."
                    }
                    .diceGestureInput(
                        // A settled-face hold must never swallow the next roll:
                        // shaking again replaces the flying die (see item 9).
                        enabled = state.canRoll,
                        soundEnabled = state.soundEnabled,
                        hapticsEnabled = state.hapticsEnabled,
                        config = gestureConfig,
                        audio = audio,
                        consumeChanges = true,
                        onGestureStart = {
                            dragging = true
                            drag = Offset.Zero
                            releaseDrag = Offset.Zero
                            lastDelta = Offset.Zero
                            flight = null
                        },
                        onDelta = { delta ->
                            lastDelta = delta
                            // The die leaves its base square and follows the
                            // finger anywhere on screen; only the screen edge
                            // stops it.
                            val margin = with(density) { 4.dp.toPx() }
                            val screenWidth = with(density) { configuration.screenWidthDp.dp.toPx() }
                            val screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() }
                            val minX = margin - dieTopLeft.x
                            val maxX = screenWidth - margin - dieSizePx.width - dieTopLeft.x
                            val minY = margin - dieTopLeft.y
                            val maxY = screenHeight - margin - dieSizePx.height - dieTopLeft.y
                            drag = Offset(
                                (drag.x + delta.x).coerceIn(minX, maxX),
                                (drag.y + delta.y).coerceIn(minY, maxY),
                            )
                            releaseDrag = drag
                        },
                        onGestureEnd = {
                            dragging = false
                            drag = Offset.Zero
                        },
                        onRoll = { features ->
                            flightId++
                            flight = FlyingDie(
                                id = flightId,
                                direction = flickDirection(color, lastDelta),
                                startOffset = releaseDrag,
                            )
                            onRoll(features)
                        },
                        onInvalid = onInvalid,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {                    val face = when {
                        dragging -> (((abs(drag.x) + abs(drag.y)) / 7f).toInt() % 6) + 1
                        else -> game.turn.lastRoll
                    }
                    DieFace(
                        face = face,
                        highlightFace = when (game.settings.diceProfile) {
                            DiceProfile.RED_SIX -> 6
                            DiceProfile.RED_ONE -> 1
                            else -> null
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(consoleDieAlpha)
                            .graphicsLayer { rotationZ = rotation },
                        background = ConsoleDieColor,
                        pipColor = ConsolePipColor,
                    )
                    if (face == null) {
                        Text(
                            "?",
                            color = ConsolePipColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .alpha(consoleDieAlpha)
                                .graphicsLayer { rotationZ = rotation },
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            ValueGrid(state, game, accent, rotation, onValueDragEnd, onTokenDragChanged)
            Spacer(Modifier.height(2.dp))
            val hint = state.diceHint
            if (hint != null) {
                Text(
                    hint,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            } else {
                CompactStatus(state, game, accent)
            }
        }

        flight?.let { flying ->
            val scale by animateFloatAsState(
                if (flying.settling) 1f else 1.15f,
                spring(dampingRatio = 0.55f, stiffness = 500f),
                label = "flying-die-scale",
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(flying.offset.x.roundToInt(), flying.offset.y.roundToInt()) }
                    .size(34.dp)
                    .graphicsLayer {
                        rotationZ = flying.rotation
                        scaleX = scale
                        scaleY = scale
                    }
                    .alpha(flying.alpha),
            ) {
                DieFace(
                    face = flying.face,
                    highlightFace = null,
                    modifier = Modifier.fillMaxSize(),
                    background = ConsoleDieColor,
                    pipColor = ConsolePipColor,
                )
            }
        }
    }
}

@Composable
private fun ValueGrid(
    state: GameUiState,
    game: GameState,
    accent: Color,
    rotation: Float,
    onValueDragEnd: (Int, Offset) -> Unit,
    onTokenDragChanged: (Int?) -> Unit = {},
) {
    // Earned values are shown large — up to three across — so the player can
    // read each one and drag it onto a gotti in any order.
    val chipSize = when (game.turn.tokens.size) {
        0, 1 -> 36.dp
        2 -> 32.dp
        3 -> 29.dp
        else -> 25.dp
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        game.turn.tokens.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { token ->
                    DiceValueChip(
                        state = state,
                        token = token,
                        accent = accent,
                        onDragEnd = onValueDragEnd,
                        contentRotation = rotation,
                        size = chipSize,
                        onDraggingChanged = onTokenDragChanged,
                    )
                }
            }
        }
        if (game.turn.tokens.isEmpty()) {
            Spacer(Modifier.size(2.dp))
        }
    }
}

@Composable
private fun CompactStatus(state: GameUiState, game: GameState, accent: Color) {
    val destroyed = if (state.destroyedForPlayerId == game.activePlayerId) {
        state.destroyedValues
    } else {
        emptyList()
    }
    if (destroyed.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            destroyed.take(4).forEach { face ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(Color(0xFFB3261E), RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(face.toString(), color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (game.turn.openingAttemptActive) {
            repeat(3) { index ->
                Box(
                    Modifier
                        .size(5.dp)
                        .background(
                            if (index < game.turn.openingAttemptsRemaining) accent
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            CircleShape,
                        ),
                )
            }
        }
        if (game.turn.extraRollsAvailable > 0) {
            Text("↻${game.turn.extraRollsAvailable}", fontSize = 8.sp, color = accent, fontWeight = FontWeight.Bold)
        }
        if (game.turn.pendingBonuses.isNotEmpty()) {
            Text("★${game.turn.pendingBonuses.size}", fontSize = 8.sp, color = accent, fontWeight = FontWeight.Bold)
        }
        if (game.turn.frozenPieceKeys.isNotEmpty()) {
            Text("❄${game.turn.frozenPieceKeys.size}", fontSize = 8.sp, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

private fun flickDirection(color: PlayerColor, delta: Offset): Offset {
    if (delta.getDistance() > 1f) return delta
    return when (color) {
        PlayerColor.RED -> Offset(1f, -1f)
        PlayerColor.BLUE -> Offset(-1f, -1f)
        PlayerColor.YELLOW -> Offset(-1f, 1f)
        PlayerColor.GREEN -> Offset(1f, 1f)
    }
}
