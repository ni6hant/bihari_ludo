package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PlayerColor

/**
 * Builds the post-game projection. It deliberately refuses to run before the game
 * is over, so a hidden assignment cannot leak through this path during play.
 */
object GameSummaryFactory {
    fun build(state: GameState): GameSummary {
        require(state.phase == GamePhase.GAME_OVER) { "Summary is only available after the game" }
        val winner = state.winnerPlayerId?.let { id -> state.players.firstOrNull { it.id == id } }
        val faceCounts = MutableList(6) { 0 }
        state.rollHistory.forEach { record ->
            if (record.face in 1..6) faceCounts[record.face - 1]++
        }
        val playerRolls = state.players.map { player ->
            val rolls = state.rollHistory.filter { it.playerId == player.id }
            PlayerRollStats(
                playerId = player.id,
                name = player.name,
                color = player.color,
                rolls = rolls.size,
                sixes = rolls.count { it.face == 6 },
                voided = rolls.count { it.voidedByThreeSixes },
            )
        }
        val assignment = state.hiddenAssignment
        val disclosure = if (state.settings.diceProfile == DiceProfile.HIDDEN_ADVANTAGE && assignment != null) {
            assignment.entries.map { entry ->
                val player = state.players.first { it.id == entry.playerId }
                HiddenDisclosure(player.id, player.name, player.color, entry.role)
            }
        } else {
            emptyList()
        }
        return GameSummary(
            winnerName = winner?.name ?: "No winner",
            winnerColor = winner?.color ?: PlayerColor.RED,
            settings = state.settings,
            hiddenProfileUsed = state.settings.diceProfile == DiceProfile.HIDDEN_ADVANTAGE,
            hiddenDisclosure = disclosure,
            totalRolls = state.rollHistory.size,
            voidedRolls = state.rollHistory.count { it.voidedByThreeSixes },
            faceCounts = faceCounts,
            playerRolls = playerRolls,
            placements = state.ranking.mapIndexed { index, id ->
                val player = state.player(id)
                Placement(index + 1, player.name, player.color)
            },
        )
    }
}
