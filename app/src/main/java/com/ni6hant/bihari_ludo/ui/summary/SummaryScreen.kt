package com.ni6hant.bihari_ludo.ui.summary

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bihariludo.engine.PlayerColor
import com.ni6hant.bihari_ludo.R
import com.ni6hant.bihari_ludo.ui.GameSummary
import com.ni6hant.bihari_ludo.ui.info
import com.ni6hant.bihari_ludo.ui.label
import com.ni6hant.bihari_ludo.ui.components.RulePictogram
import com.ni6hant.bihari_ludo.ui.ruleLines
import com.ni6hant.bihari_ludo.ui.shortLabel
import com.ni6hant.bihari_ludo.ui.game.DieFace
import com.ni6hant.bihari_ludo.ui.theme.ludoColor

@Composable
fun SummaryScreen(
    summary: GameSummary,
    onNewGame: () -> Unit,
    modifier: Modifier = Modifier,
    soundEnabled: Boolean = true,
    volume: Float = 0.7f,
) {
    BackHandler(onBack = onNewGame)
    val dark = isSystemInDarkTheme()
    val winnerColor = summary.winnerColor.ludoColor(dark)
    val context = LocalContext.current
    // The winning gotti's own fanfare: the game screen is replaced by this
    // summary in the same frame, so it never gets to play the home sound.
    DisposableEffect(soundEnabled) {
        var released = false
        val player = if (soundEnabled) {
            // The winner's own jingle (each colour has a different melody).
            val winRes = when (summary.winnerColor) {
                PlayerColor.RED -> R.raw.win_red
                PlayerColor.GREEN -> R.raw.win_green
                PlayerColor.YELLOW -> R.raw.win_yellow
                PlayerColor.BLUE -> R.raw.win_blue
            }
            MediaPlayer.create(context, winRes)
        } else {
            null
        }
        player?.setVolume(volume, volume)
        player?.setOnCompletionListener {
            it.release()
            released = true
        }
        player?.start()
        onDispose {
            if (!released) player?.release()
        }
    }
    Box(modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(winnerColor, MaterialTheme.colorScheme.primary),
                    ),
                )
                .padding(22.dp),
        ) {
            Column {
                Text(
                    "GAME OVER",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                )
                Text(
                    "${summary.winnerName} wins!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Text(
                    "${summary.totalRolls} rolls · ${summary.voidedRolls} voided by three sixes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                )
            }
        }

        if (summary.placements.size > 1) {
            SectionCard("Final standings", "First to bring all four gottis in wins; the last one in comes last") {
                summary.placements.forEach { placement ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "#${placement.rank}",
                            Modifier.width(34.dp),
                            fontWeight = FontWeight.Black,
                            color = if (placement.rank == 1) winnerColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(placement.color.ludoColor(dark)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            placement.name,
                            Modifier.weight(1f),
                            fontWeight = if (placement.rank == 1) FontWeight.Bold else FontWeight.Medium,
                        )
                        if (placement.rank == 1) Text("Winner", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (summary.funStats.isNotEmpty()) {
            SectionCard("Fun stats", "Bragging rights from this game") {
                summary.funStats.forEach { stat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        stat.holderColor?.let { color ->
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color.ludoColor(dark)),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                stat.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(stat.holder, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            stat.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (summary.achievements.any { it.achievements.isNotEmpty() }) {
            SectionCard("Medals", "Fun awards earned during the game") {
                summary.achievements.filter { it.achievements.isNotEmpty() }.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(entry.color.ludoColor(dark)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            entry.name,
                            Modifier.width(78.dp),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Column(Modifier.weight(1f)) {
                            entry.achievements.forEach { achievement ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    com.ni6hant.bihari_ludo.ui.game.MedalDot(achievement, entry.color.ludoColor(dark), 14.dp)
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        achievement.info().title,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (summary.hiddenProfileUsed) {
            SectionCard("Hidden Advantage revealed", "Only shown after the game") {
                if (summary.hiddenDisclosure.isEmpty()) {
                    Text("No assignment was recorded.")
                } else {
                    summary.hiddenDisclosure.forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(entry.color.ludoColor(dark)),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(entry.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(entry.role.label(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text(
                    "Hidden Advantage is intentionally asymmetric. Its provisional weights are documented in the rules sheet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionCard("Dice outcomes", "Recorded faces, including voided sequences") {
            val max = summary.faceCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
            summary.faceCounts.forEachIndexed { index, count ->
                val face = index + 1
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DieFace(face = face, highlightFace = null, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(count.toFloat() / max)
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(count.toString(), modifier = Modifier.width(38.dp))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            summary.playerRolls.forEach { stats ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(stats.color.ludoColor(dark)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stats.name, Modifier.weight(1f))
                    Text(
                        "${stats.rolls} rolls · ${stats.sixes} sixes · ${stats.voided} voided",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionCard("Rules used", "Settings were locked for this game") {
            Text(
                "Dice profile: ${summary.settings.diceProfile.shortLabel}",
                fontWeight = FontWeight.SemiBold,
            )
            summary.settings.ruleLines().forEach { line ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Text(
                        if (line.enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .width(34.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    RulePictogram(line.icon, Modifier.size(30.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(line.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            line.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Text(
            "Gesture motion contributes to the roll together with secure entropy. Dice profiles are not physical-dice randomness.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = onNewGame,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("New game", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(18.dp))
    }
        // Win party across the top: purely decorative, never blocks the list.
        com.ni6hant.bihari_ludo.ui.components.PartyConfetti(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(320.dp),
            seed = summary.totalRolls.toLong(),
            durationMillis = 3_200,
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
