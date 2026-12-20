package com.ni6hant.bihari_ludo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ni6hant.bihari_ludo.ui.game.GameBackground
import kotlin.math.roundToInt

/**
 * In-game settings opened by the gear symbol: volume, vibration and the
 * table background (the product owner's own captures).
 */
@Composable
fun GameSettingsDialog(
    state: GameUiState,
    onDismiss: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onBackgroundChange: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Volume ${(state.volume * 100).roundToInt()}%")
                Slider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    modifier = Modifier.semantics { contentDescription = "Volume" },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Vibration")
                    Switch(
                        checked = state.hapticsEnabled,
                        onCheckedChange = onHapticsChange,
                        modifier = Modifier.semantics { contentDescription = "Vibration" },
                    )
                }
                Text("Background", style = MaterialTheme.typography.titleSmall)
                GameBackground.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { background ->
                            FilterChip(
                                selected = state.background == background.id,
                                onClick = { onBackgroundChange(background.id) },
                                label = { Text(background.label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
