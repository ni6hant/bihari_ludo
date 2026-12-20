package com.ni6hant.bihari_ludo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ni6hant.bihari_ludo.ui.components.RulePictogram
import kotlin.math.roundToInt

@Composable
fun RulesAndSettingsDialog(
    state: GameUiState,
    onDismiss: () -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
) {
    val settings = state.game?.settings ?: state.setup.settings
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rules & settings") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    "Dice profile: ${settings.diceProfile.shortLabel}",
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    settings.diceProfile.description(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    settings.diceProfile.weightNote(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                settings.ruleLines().forEach { line ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Text(
                            if (line.enabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(32.dp),
                        )
                        RulePictogram(line.icon, Modifier.size(30.dp))
                        Spacer(Modifier.width(7.dp))
                        Column(Modifier.weight(1f)) {
                            Text(line.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                line.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(state.soundEnabled, role = Role.Switch, onValueChange = onSoundChange),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Dice rattle sound", Modifier.weight(1f))
                    Switch(checked = state.soundEnabled, onCheckedChange = null)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(state.hapticsEnabled, role = Role.Switch, onValueChange = onHapticsChange),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Haptic feedback", Modifier.weight(1f))
                    Switch(checked = state.hapticsEnabled, onCheckedChange = null)
                }
                Text("Rattle volume ${(state.volume * 100).roundToInt()}%")
                Slider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    enabled = state.soundEnabled,
                    valueRange = 0f..1f,
                    steps = 9,
                    modifier = Modifier.semantics { contentDescription = "Rattle volume" },
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(
                    "Gesture motion contributes to an outcome mixed with secure platform entropy. This is an interaction mechanic, not a claim of physical-dice randomness.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.game != null) {
                    Text(
                        "Rule settings are locked for this game.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun ResumeDialog(
    prompt: ResumePrompt,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (prompt.canResume) "Saved game found" else "Saved game unavailable") },
        text = { Text(prompt.message) },
        confirmButton = {
            if (prompt.canResume) {
                TextButton(onClick = onResume) { Text("Resume") }
            } else {
                TextButton(onClick = onDiscard) { Text("New game") }
            }
        },
        dismissButton = {
            if (prompt.canResume) {
                TextButton(onClick = onDiscard) { Text("Discard") }
            }
        },
    )
}
