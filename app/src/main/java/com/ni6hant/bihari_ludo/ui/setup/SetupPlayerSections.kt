package com.ni6hant.bihari_ludo.ui.setup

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ni6hant.bihari_ludo.ui.GameUiState
import com.ni6hant.bihari_ludo.ui.PlayerSetup
import com.ni6hant.bihari_ludo.ui.components.PlayerCountGlyph
import com.ni6hant.bihari_ludo.ui.components.RuleIcon
import com.ni6hant.bihari_ludo.ui.components.RulePictogram
import com.ni6hant.bihari_ludo.ui.description
import com.ni6hant.bihari_ludo.ui.shortLabel
import com.ni6hant.bihari_ludo.ui.weightNote
import com.ni6hant.bihari_ludo.ui.game.DieFace
import com.ni6hant.bihari_ludo.ui.theme.LudoBlue
import com.ni6hant.bihari_ludo.ui.theme.LudoGreen
import com.ni6hant.bihari_ludo.ui.theme.LudoRed
import com.ni6hant.bihari_ludo.ui.theme.LudoYellow
import com.ni6hant.bihari_ludo.ui.theme.displayName
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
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
internal fun PlayersCard(colors: List<PlayerColor>, dark: Boolean) {
    SectionCard(
        title = "Player colours",
        subtitle = "Fixed for the selected player count. Turn order follows Red → Blue → Yellow → Green.",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            colors.forEach { color ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .testTag("player_color_${color.name}")
                            .clip(CircleShape)
                            .background(color.ludoColor(dark))
                            .border(2.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        color.displayName(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
