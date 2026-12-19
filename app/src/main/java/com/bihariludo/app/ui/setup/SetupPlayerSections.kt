package com.bihariludo.app.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bihariludo.app.ui.GameUiState
import com.bihariludo.app.ui.PlayerSetup
import com.bihariludo.app.ui.components.PlayerCountGlyph
import com.bihariludo.app.ui.components.RuleIcon
import com.bihariludo.app.ui.components.RulePictogram
import com.bihariludo.app.ui.description
import com.bihariludo.app.ui.shortLabel
import com.bihariludo.app.ui.weightNote
import com.bihariludo.app.ui.game.DieFace
import com.bihariludo.app.ui.theme.LudoBlue
import com.bihariludo.app.ui.theme.LudoGreen
import com.bihariludo.app.ui.theme.LudoRed
import com.bihariludo.app.ui.theme.LudoYellow
import com.bihariludo.app.ui.theme.displayName
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.RuleSettings
import kotlin.math.roundToInt

@Composable
internal fun PlayerCountCard(count: Int, onChange: (Int) -> Unit) {
    SectionCard(
        title = "Players",
        subtitle = "Local pass-and-play on this device",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (2..4).forEach { value ->
                FilterChip(
                    selected = count == value,
                    onClick = { onChange(value) },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "$value players" },
                    label = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerCountGlyph(value, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("$value players", maxLines = 1)
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun PlayersCard(
    players: List<PlayerSetup>,
    onChangeColor: (Int, PlayerColor) -> Unit,
    onColorPreset: (List<PlayerColor>) -> Unit,
    dark: Boolean,
) {
    SectionCard(
        title = "Player colours",
        subtitle = "Distinct colours required. Turn order is always Red → Blue → Yellow → Green.",
    ) {
        if (players.size == 3) {
            Text("Choose the three colours", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                THREE_PLAYER_PALETTES.forEach { palette ->
                    val selected = players.map { it.color }.toSet() == palette.toSet()
                    FilterChip(
                        selected = selected,
                        onClick = { onColorPreset(palette) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                palette.forEach { color ->
                                    Box(
                                        Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(color.ludoColor(dark)),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                }
                                Spacer(Modifier.width(3.dp))
                                Text(palette.joinToString("") { it.name.first().toString() })
                            }
                        },
                    )
                }
            }
            Text(
                "Seats: " + players.joinToString(" · ") { it.color.displayName() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            players.forEachIndexed { index, player ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Player ${index + 1}: ${player.color.displayName()}",
                        fontWeight = FontWeight.SemiBold,
                        color = player.color.ludoColor(dark),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoardTopology.turnOrder.forEach { color ->
                            val usedElsewhere = players.indices.any { other ->
                                other != index && players[other].color == color
                            }
                            FilterChip(
                                selected = player.color == color,
                                enabled = !usedElsewhere,
                                onClick = { onChangeColor(index, color) },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(color.ludoColor(dark)),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(color.displayName(), fontSize = 12.sp)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val THREE_PLAYER_PALETTES = listOf(
    listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.YELLOW),
    listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN),
    listOf(PlayerColor.RED, PlayerColor.YELLOW, PlayerColor.GREEN),
)

