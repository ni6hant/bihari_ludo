package com.bihariludo.app.ui.debug

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bihariludo.app.ui.DebugUiState
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.app.ui.GameViewModel
import com.bihariludo.app.ui.label
import com.bihariludo.app.ui.game.DieFace
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.BonusType
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.RuleSettings
import kotlin.math.roundToInt

/**
 * Developer-only sandbox. It can change rules, pieces, turn state and dice values
 * mid-game. Every mutation is kept in memory and is never written to the normal
 * saved-game snapshot.
 */
@Composable
fun DebugMenu(state: GameUiState, viewModel: GameViewModel) {
    val game = state.game ?: return
    val debug = state.debug
    var selectedPlayerId by remember(game.gameId) { mutableIntStateOf(game.activePlayerId) }
    var selectedPieceIndex by remember(game.gameId) { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = viewModel::closeDebugMenu,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .safeDrawingPadding()
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Debug game menu", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text(
                            "Sandbox only · changes are in memory and are not saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = viewModel::closeDebugMenu) { Text("Close") }
                }
                if (debug.active) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    ) {
                        Text(
                            "DEBUG SESSION ACTIVE" + (debug.message?.let { " · $it" } ?: ""),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DiceSection(state, viewModel)
                    TurnSection(game, state, viewModel)
                    PieceSection(game, selectedPlayerId, selectedPieceIndex, viewModel) { playerId, pieceIndex ->
                        selectedPlayerId = playerId
                        selectedPieceIndex = pieceIndex
                    }
                    RulesSection(game, viewModel)
                    StateSection(game, debug, viewModel)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun DiceSection(state: GameUiState, viewModel: GameViewModel) {
    val forced = state.debug.forcedFace
    DebugCard("Dice") {
        Text("Force the next value", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            (1..6).forEach { face ->
                val selected = forced == face
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                        )
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { viewModel.debugSetForcedFace(face) }
                        .padding(5.dp),
                ) {
                    DieFace(face = face, highlightFace = null, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = viewModel::debugRollNow, enabled = state.canRoll) {
                Text(if (forced == null) "Roll random now" else "Roll $forced now")
            }
            OutlinedButton(onClick = { viewModel.debugSetForcedFace(null) }) { Text("Clear force") }
        }
        Text(
            if (forced == null) "Current mode: random outcome" else "Current mode: forced $forced",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TurnSection(game: GameState, state: GameUiState, viewModel: GameViewModel) {
    DebugCard("Turn and bonuses") {
        Text("Active player", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            game.players.forEach { player ->
                FilterChip(
                    selected = player.id == game.activePlayerId,
                    onClick = { viewModel.debugSetActivePlayer(player.id) },
                    label = { Text(player.name) },
                )
            }
        }
        DebugButtonRow {
            OutlinedButton(onClick = viewModel::debugNextPlayer) { Text("Next player") }
            OutlinedButton(onClick = viewModel::debugGrantExtraRoll) { Text("+ Extra roll") }
            OutlinedButton(onClick = { viewModel.debugQueueBonus(BonusType.HOME_EE) }) { Text("+ Home-ee") }
            OutlinedButton(onClick = { viewModel.debugQueueBonus(BonusType.CUT_TEE) }) { Text("+ Cut-tee") }
            OutlinedButton(onClick = viewModel::debugClearFrozen) { Text("Clear frozen") }
            OutlinedButton(onClick = viewModel::debugResetTurnPhase) { Text("Reset phase") }
        }
        Text("Opening attempts", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = game.turn.openingAttemptActive,
                onClick = {
                    viewModel.debugSetOpeningAttempts(
                        !game.turn.openingAttemptActive,
                        game.turn.openingAttemptsRemaining.coerceAtLeast(1),
                    )
                },
                label = { Text("Opening active") },
            )
            (0..3).forEach { attempts ->
                FilterChip(
                    selected = game.turn.openingAttemptsRemaining == attempts,
                    onClick = { viewModel.debugSetOpeningAttempts(attempts > 0, attempts) },
                    label = { Text("$attempts") },
                )
            }
        }
        Text("Add dice values to the tray", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..6).forEach { face ->
                OutlinedButton(onClick = { viewModel.debugAddToken(face) }) { Text("+$face") }
            }
            OutlinedButton(onClick = viewModel::debugClearTokens) { Text("Clear") }
        }
        Text(
            "Tokens: ${game.turn.tokens.joinToString { it.face.toString() }.ifBlank { "none" }} · " +
                "extra ${game.turn.extraRollsAvailable} · queued bonuses ${game.turn.pendingBonuses.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.debug.forcedFace != null) {
            Text(
                "Forced value is active for both board shakes and the roll button.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PieceSection(
    game: GameState,
    selectedPlayerId: Int,
    selectedPieceIndex: Int,
    viewModel: GameViewModel,
    onSelect: (Int, Int) -> Unit,
) {
    val player = game.players.firstOrNull { it.id == selectedPlayerId } ?: game.players.first()
    val piece = player.pieces.firstOrNull { it.index == selectedPieceIndex } ?: player.pieces.first()
    DebugCard("Pieces") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            game.players.forEach { candidate ->
                FilterChip(
                    selected = candidate.id == player.id,
                    onClick = { onSelect(candidate.id, 0) },
                    label = { Text(candidate.name) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            player.pieces.forEach { candidate ->
                FilterChip(
                    selected = candidate.index == piece.index,
                    onClick = { onSelect(player.id, candidate.index) },
                    label = { Text("Gotti ${candidate.index + 1}") },
                )
            }
        }
        val progressText = when {
            piece.progress < 0 -> "In base"
            piece.progress <= 50 -> "Track progress ${piece.progress}"
            piece.progress < 57 -> "Home lane ${piece.progress - 51 + 1}"
            else -> "Home"
        }
        Text(
            "${player.name} · gotti ${piece.index + 1} · $progressText",
            fontWeight = FontWeight.Bold,
            color = player.color.ludoColor(isDarkTheme()),
        )
        Slider(
            value = if (piece.progress < 0) 0f else piece.progress.toFloat(),
            onValueChange = { value ->
                viewModel.debugSetPieceProgress(player.id, piece.index, value.roundToInt())
            },
            valueRange = 0f..57f,
            steps = 56,
        )
        val pakkiProgress = (
            BoardTopology.pakkiIndex(player.color) -
                BoardTopology.startIndex(player.color) +
                BoardTopology.RING_SIZE
            ) % BoardTopology.RING_SIZE
        DebugButtonRow {
            OutlinedButton(onClick = { viewModel.debugSetPieceProgress(player.id, piece.index, -1) }) { Text("Base") }
            OutlinedButton(onClick = { viewModel.debugSetPieceProgress(player.id, piece.index, 0) }) { Text("Spawn") }
            OutlinedButton(onClick = { viewModel.debugSetPieceProgress(player.id, piece.index, pakkiProgress) }) { Text("Pakki") }
            OutlinedButton(onClick = { viewModel.debugSetPieceProgress(player.id, piece.index, 51) }) { Text("Home lane") }
            OutlinedButton(onClick = { viewModel.debugSetPieceProgress(player.id, piece.index, 57) }) { Text("Home") }
            OutlinedButton(onClick = { viewModel.debugStepPiece(player.id, piece.index, -1) }) { Text("−1") }
            OutlinedButton(onClick = { viewModel.debugStepPiece(player.id, piece.index, 1) }) { Text("+1") }
        }
        Text(
            "Pakki is the safe/rest star eight cells behind spawn ($pakkiProgress steps ahead on the ring). Base pieces are not on the board.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RulesSection(game: GameState, viewModel: GameViewModel) {
    val settings = game.settings
    DebugCard("Rule settings mid-game") {
        Text("Dice profile", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DiceProfile.entries.forEach { profile ->
                FilterChip(
                    selected = settings.diceProfile == profile,
                    onClick = { viewModel.debugUpdateSettings { it.copy(diceProfile = profile) } },
                    label = { Text(profile.name.lowercase().replace('_', ' ')) },
                )
            }
        }
        DebugSwitch("Double stacks", settings.allowDoubleStack) { value ->
            viewModel.debugUpdateSettings { it.copy(allowDoubleStack = value) }
        }
        DebugSwitch("Triple stacks", settings.allowTripleStack) { value ->
            viewModel.debugUpdateSettings { it.copy(allowTripleStack = value) }
        }
        DebugSwitch("Quad stacks", settings.allowQuadStack) { value ->
            viewModel.debugUpdateSettings { it.copy(allowQuadStack = value) }
        }
        DebugSwitch("Lower stacks may pass", settings.allowLowerRankPass) { value ->
            viewModel.debugUpdateSettings { it.copy(allowLowerRankPass = value) }
        }
        DebugSwitch("Three sixes forfeit", settings.threeSixesEnabled) { value ->
            viewModel.debugUpdateSettings { it.copy(threeSixesEnabled = value) }
        }
        DebugSwitch("Home-ee bonus", settings.homeBonusEnabled) { value ->
            viewModel.debugUpdateSettings { it.copy(homeBonusEnabled = value) }
        }
        DebugSwitch("Cut-tee bonus", settings.cutBonusEnabled) { value ->
            viewModel.debugUpdateSettings { it.copy(cutBonusEnabled = value) }
        }
        DebugSwitch("Freeze capturing piece", settings.freezeKiller) { value ->
            viewModel.debugUpdateSettings { it.copy(freezeKiller = value) }
        }
    }
}

@Composable
private fun StateSection(game: GameState, debug: DebugUiState, viewModel: GameViewModel) {
    DebugCard("Internal state") {
        Text("Active: ${game.activePlayer.name} (${game.activePlayerId})")
        Text("Phase: ${game.turn.phase} · tokens ${game.turn.tokens.size} · extra ${game.turn.extraRollsAvailable}")
        Text(
            "Six streak ${game.turn.consecutiveSixes} · baseline ${game.turn.baseline != null} · " +
                "queued bonuses ${game.turn.pendingBonuses.size} · frozen ${game.turn.frozenPieceKeys.size}",
        )
        Text("Roll history: ${game.rollHistory.size} · event sequence: ${game.eventSequence}")
        if (debug.hiddenRoles.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Hidden Advantage assignment (debug disclosure)", fontWeight = FontWeight.Bold)
            debug.hiddenRoles.forEach { role ->
                Text("${role.name}: ${role.role.label()}", color = role.color.ludoColor(isDarkTheme()))
            }
        }
        if (debug.validationErrors.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                "Validation warnings (debug state may intentionally violate locked settings):",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
            )
            debug.validationErrors.forEach { error ->
                Text("• $error", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.debugDeclareWinner(game.activePlayerId) }) {
                Text("Declare ${game.activePlayer.name} winner")
            }
            OutlinedButton(onClick = viewModel::leaveGame) { Text("Discard debug session") }
        }
    }
}

@Composable
private fun DebugCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun DebugSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun DebugButtonRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
private fun isDarkTheme(): Boolean = androidx.compose.foundation.isSystemInDarkTheme()
