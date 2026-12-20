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
internal fun RulesCard(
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
                "Two pieces move as a formation by half the value; only even values.",
                RuleIcon.STACK_DOUBLE,
                settings.allowDoubleStack,
            ) { onChange { it.copy(allowDoubleStack = value(it.allowDoubleStack)) } }
            SettingSwitch(
                "Triple stacks (3)",
                "Three pieces move by a third of the value; it must be divisible by three.",
                RuleIcon.STACK_TRIPLE,
                settings.allowTripleStack,
            ) { onChange { it.copy(allowTripleStack = value(it.allowTripleStack)) } }
            SettingSwitch(
                "Quadruple stacks (4)",
                "Four pieces move by a quarter of the value; it must be divisible by four.",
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
                "Use every roll",
                "ON by default. Every earned value must be used; an unusable one voids the turn like three sixes.",
                RuleIcon.USE_ALL,
                settings.requireAllValuesUsed,
            ) { onChange { it.copy(requireAllValuesUsed = value(it.requireAllValuesUsed)) } }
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
internal fun DiceProfileCard(selected: DiceProfile, onSelect: (DiceProfile) -> Unit) {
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
internal fun AudioCard(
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
