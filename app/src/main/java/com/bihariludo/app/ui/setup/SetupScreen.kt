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
private fun PlayerCountCard(count: Int, onChange: (Int) -> Unit) {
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
private fun PlayersCard(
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

@Composable
private fun RulesCard(
    settings: RuleSettings,
    onChange: ((RuleSettings) -> RuleSettings) -> Unit,
) {
    SectionCard(
        title = "Bihari rules",
        subtitle = "Defaults are shown. Settings lock when the game starts.",
    ) {
        Column {
            SettingSwitch(
                "Double stacks (2)",
                "Two pieces move as a formation; only even values.",
                RuleIcon.STACK_DOUBLE,
                settings.allowDoubleStack,
            ) { onChange { it.copy(allowDoubleStack = value(it.allowDoubleStack)) } }
            SettingSwitch(
                "Triple stacks (3)",
                "Three pieces move only on values divisible by three.",
                RuleIcon.STACK_TRIPLE,
                settings.allowTripleStack,
            ) { onChange { it.copy(allowTripleStack = value(it.allowTripleStack)) } }
            SettingSwitch(
                "Quadruple stacks (4)",
                "Four pieces move only on values divisible by four.",
                RuleIcon.STACK_QUAD,
                settings.allowQuadStack,
            ) { onChange { it.copy(allowQuadStack = value(it.allowQuadStack)) } }
            SettingSwitch(
                "Allow lower stacks to pass",
                "OFF by default. Higher opposing stacks block lower formations unless enabled.",
                RuleIcon.PASS,
                settings.allowLowerRankPass,
            ) { onChange { it.copy(allowLowerRankPass = value(it.allowLowerRankPass)) } }
            SettingSwitch(
                "Three sixes forfeit the turn",
                "Rolls back the complete six sequence, including captures and home/bonus effects.",
                RuleIcon.THREE_SIXES,
                settings.threeSixesEnabled,
            ) { onChange { it.copy(threeSixesEnabled = value(it.threeSixesEnabled)) } }
            SettingSwitch(
                "Home-ee bonus",
                "Reaching home queues a bonus run.",
                RuleIcon.HOME_EE,
                settings.homeBonusEnabled,
            ) { onChange { it.copy(homeBonusEnabled = value(it.homeBonusEnabled)) } }
            SettingSwitch(
                "Cut-tee bonus",
                "Capturing queues a bonus run.",
                RuleIcon.CUT_TEE,
                settings.cutBonusEnabled,
            ) { onChange { it.copy(cutBonusEnabled = value(it.cutBonusEnabled)) } }
            SettingSwitch(
                "Freeze the capturing piece",
                "The formation that captured cannot move again this turn.",
                RuleIcon.FREEZE,
                settings.freezeKiller,
            ) { onChange { it.copy(freezeKiller = value(it.freezeKiller)) } }
        }
    }
}

private fun value(current: Boolean): Boolean = !current

@Composable
private fun SettingSwitch(
    title: String,
    detail: String,
    icon: RuleIcon,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = { onToggle() }, role = Role.Switch)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RulePictogram(icon, Modifier.size(36.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun DiceProfileCard(selected: DiceProfile, onSelect: (DiceProfile) -> Unit) {
    SectionCard(
        title = "Dice profile",
        subtitle = "Balanced is the default. Bias weights are provisional constants.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DiceProfile.entries.forEach { profile ->
                val isSelected = profile == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface,
                        )
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                            RoundedCornerShape(16.dp),
                        )
                        .selectable(selected = isSelected, onClick = { onSelect(profile) }, role = Role.RadioButton)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    ProfileDie(profile, Modifier.size(42.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile.shortLabel, fontWeight = FontWeight.Bold)
                        Text(
                            profile.description(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isSelected) {
                            Text(
                                profile.weightNote(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDie(profile: DiceProfile, modifier: Modifier = Modifier) {
    val face = when (profile) {
        DiceProfile.BALANCED -> 6
        DiceProfile.RED_SIX -> 6
        DiceProfile.RED_ONE -> 1
        DiceProfile.HIDDEN_ADVANTAGE -> null
    }
    val highlight = when (profile) {
        DiceProfile.RED_SIX -> 6
        DiceProfile.RED_ONE -> 1
        else -> null
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        DieFace(
            face = face,
            highlightFace = highlight,
            modifier = Modifier.fillMaxSize(),
            background = Color.White,
        )
        if (profile == DiceProfile.HIDDEN_ADVANTAGE) {
            Text(
                "?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = Color(0xFF241C1A),
            )
        }
    }
}

@Composable
private fun AudioCard(
    sound: Boolean,
    haptics: Boolean,
    volume: Float,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
) {
    SectionCard(title = "Sound and touch", subtitle = "Gameplay never depends on audio or haptics") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = sound, onValueChange = onSoundChange, role = Role.Switch)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RulePictogram(RuleIcon.SOUND, Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("Dice rattle sound", Modifier.weight(1f))
            Switch(checked = sound, onCheckedChange = null)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = haptics, onValueChange = onHapticsChange, role = Role.Switch)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RulePictogram(RuleIcon.HAPTICS, Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("Haptic feedback", Modifier.weight(1f))
            Switch(checked = haptics, onCheckedChange = null)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Rattle volume ${(volume * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodySmall,
        )
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            enabled = sound,
            valueRange = 0f..1f,
            steps = 9,
            modifier = Modifier.semantics { contentDescription = "Rattle volume" },
        )
    }
}

@Composable
private fun SectionCard(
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
