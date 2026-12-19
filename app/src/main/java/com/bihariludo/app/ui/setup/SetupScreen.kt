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
fun SetupScreen(
    state: GameUiState,
    onPlayerCountChange: (Int) -> Unit,
    onPlayerColorChange: (Int, PlayerColor) -> Unit,
    onColorPreset: (List<PlayerColor>) -> Unit,
    onSettingsChange: ((RuleSettings) -> RuleSettings) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val setup = state.setup
    val dark = isSystemInDarkTheme()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HeroHeader()
        PlayerCountCard(count = setup.playerCount, onChange = onPlayerCountChange)
        PlayersCard(
            players = setup.players,
            onChangeColor = onPlayerColorChange,
            onColorPreset = onColorPreset,
            dark = dark,
        )
        RulesCard(settings = setup.settings, onChange = onSettingsChange)
        DiceProfileCard(
            selected = setup.settings.diceProfile,
            onSelect = { profile -> onSettingsChange { it.copy(diceProfile = profile) } },
        )
        AudioCard(
            sound = state.soundEnabled,
            haptics = state.hapticsEnabled,
            volume = state.volume,
            onSoundChange = onSoundChange,
            onHapticsChange = onHapticsChange,
            onVolumeChange = onVolumeChange,
        )
        state.diceHint?.let { hint ->
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            RulePictogram(
                RuleIcon.PLAY,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text("Start local game", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Text(
            "Offline pass-and-play · 2–4 players · no accounts, ads or network",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 20.dp),
        )
    }
}

@Composable
private fun HeroHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                    ),
                ),
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Bihari Ludo",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                "Stack, stamp, chain values and shake the dice box.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(LudoRed, LudoGreen, LudoYellow, LudoBlue).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}
