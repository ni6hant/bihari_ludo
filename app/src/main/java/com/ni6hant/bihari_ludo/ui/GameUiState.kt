package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.RuleSettings

enum class AppScreen { SETUP, GAME, SUMMARY }

data class PlayerSetup(val color: PlayerColor)

fun defaultColors(playerCount: Int): List<PlayerColor> = when (playerCount) {
    2 -> listOf(PlayerColor.RED, PlayerColor.YELLOW)
    else -> BoardTopology.turnOrder.take(playerCount)
}

fun defaultPlayers(playerCount: Int): List<PlayerSetup> =
    defaultColors(playerCount).map { color -> PlayerSetup(color) }

data class SetupState(
    val playerCount: Int = 2,
    val players: List<PlayerSetup> = defaultPlayers(2),
    val settings: RuleSettings = RuleSettings(),
)

data class ResumePrompt(
    val canResume: Boolean,
    val message: String,
)

data class HiddenDisclosure(
    val playerId: Int,
    val name: String,
    val color: PlayerColor,
    val role: HiddenRole,
)

data class PlayerRollStats(
    val playerId: Int,
    val name: String,
    val color: PlayerColor,
    val rolls: Int,
    val sixes: Int,
    val voided: Int,
)

/** One bragging-rights line on the end screen. */
data class FunStat(
    val title: String,
    val holder: String,
    val holderColor: PlayerColor?,
    val detail: String,
)

/** Medal banner shown briefly when a player earns an achievement. */
data class AchievementToast(
    val id: Long,
    val playerName: String,
    val playerColor: PlayerColor,
    val achievement: com.bihariludo.engine.Achievement,
    /** Gottis the medal is about (e.g. the ones that could have been cut). */
    val pieceKeys: Set<com.bihariludo.engine.PieceKey> = emptySet(),
)

/** A player's medals for the end screen. */
data class PlayerAchievements(
    val playerId: Int,
    val name: String,
    val color: PlayerColor,
    val achievements: List<com.bihariludo.engine.Achievement>,
)

data class MoveTrail(
    val playerColor: PlayerColor,
    val pieceKeys: Set<PieceKey>,
    val cells: List<BoardCell>,
    val visibleSteps: Int,
    val face: Int,
)

enum class CelebrationType { CAPTURE, HOME, WIN }

/** Brief centre-board animation + sound cue for an elimination or a home arrival. */
data class BoardCelebration(
    val id: Long,
    val type: CelebrationType,
    val playerColor: PlayerColor,
)

/**
 * An eliminated gotti flying back to its own base square. [fraction] runs
 * 0 (capture square) to 1 (base slot) over about half a second.
 */
data class ReturningGotti(
    val id: Long,
    val key: PieceKey,
    val playerColor: PlayerColor,
    val fromCell: BoardCell,
    val toCell: BoardCell,
    val fraction: Float,
)

/** Loud notice shown in a player's base square when three sixes void the turn. */
data class ThreeSixesNotice(
    val id: Long,
    val playerId: Int,
    val playerColor: PlayerColor,
)

/**
 * Faded reminder of the last rolled value, shown for a few seconds in the
 * roller's base when the roll ended without anything to run.
 */
data class FadedLastRoll(
    val id: Long,
    val playerColor: PlayerColor,
    val face: Int,
)

/**
 * Shown on a gotti the player tried to use while a six chain is still open:
 * the gotti wiggles with a pulsing roll icon until they roll again.
 */
data class RollReminder(
    val id: Long,
    val pieceKey: PieceKey,
    val playerColor: PlayerColor,
)

/** Red line/cross drawn over a path that cannot be taken, with the reason. */
data class BlockedPath(
    val id: Long,
    val cells: List<BoardCell>,
    val blockerCell: BoardCell,
    val reason: String,
)

data class DebugUiState(
    val menuOpen: Boolean = false,
    val active: Boolean = false,
    val forcedFace: Int? = null,
    val message: String? = null,
    val validationErrors: List<String> = emptyList(),
    val hiddenRoles: List<HiddenDisclosure> = emptyList(),
)

data class Placement(
    val rank: Int,
    val name: String,
    val color: PlayerColor,
)

data class GameSummary(
    val winnerName: String,
    val winnerColor: PlayerColor,
    val settings: RuleSettings,
    val hiddenProfileUsed: Boolean,
    val hiddenDisclosure: List<HiddenDisclosure>,
    val totalRolls: Int,
    val voidedRolls: Int,
    val faceCounts: List<Int>,
    val playerRolls: List<PlayerRollStats>,
    /** Finishing order: winner first, last player who never got all gottis in last. */
    val placements: List<Placement> = emptyList(),
    /** Fun superlatives shown on the end screen. */
    val funStats: List<FunStat> = emptyList(),
    /** Medals per player, in finishing order. */
    val achievements: List<PlayerAchievements> = emptyList(),
)

data class GameUiState(
    val screen: AppScreen = AppScreen.SETUP,
    val setup: SetupState = SetupState(),
    /** Player-safe projection: hiddenAssignment is always null here. */
    val game: GameState? = null,
    val legalActions: List<LegalAction> = emptyList(),
    val selectedTokenId: Int? = null,
    val canRoll: Boolean = false,
    val diceHint: String? = null,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val volume: Float = 0.7f,
    val showRules: Boolean = false,
    val resumePrompt: ResumePrompt? = null,
    val summary: GameSummary? = null,
    val debug: DebugUiState = DebugUiState(),
    val destroyedValues: List<Int> = emptyList(),
    val destroyedForPlayerId: Int? = null,
    val moveTrail: MoveTrail? = null,
    val celebration: BoardCelebration? = null,
    val blockedPath: BlockedPath? = null,
    val returningGottis: List<ReturningGotti> = emptyList(),
    val threeSixesNotice: ThreeSixesNotice? = null,
    val fadedLastRoll: FadedLastRoll? = null,
    val rollReminder: RollReminder? = null,
    val achievementToast: AchievementToast? = null,
    val showSettings: Boolean = false,
    /** Undo is offered for five seconds after a move made from a real choice. */
    val canUndo: Boolean = false,
    /** Chosen table background id (see GameBackground). */
    val background: String = "default",
)

val DiceProfile.shortLabel: String
    get() = when (this) {
        DiceProfile.BALANCED -> "Balanced"
        DiceProfile.RED_SIX -> "Red Six"
        DiceProfile.RED_ONE -> "Red One"
        DiceProfile.HIDDEN_ADVANTAGE -> "Hidden Advantage"
    }
