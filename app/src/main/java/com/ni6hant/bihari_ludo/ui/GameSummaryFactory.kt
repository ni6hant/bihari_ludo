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
            funStats = funStats(state),
            achievements = state.ranking.map { id ->
                val player = state.player(id)
                PlayerAchievements(player.id, player.name, player.color, player.achievements)
            },
        )
    }

    /**
     * Superlatives for the end screen. Ties share the line, and a category
     * with nothing to brag about is left out.
     */
    private fun funStats(state: GameState): List<FunStat> {
        val rollsFor = { playerId: Int -> state.rollHistory.filter { it.playerId == playerId } }
        fun leaders(title: String, unit: String, values: List<Pair<com.bihariludo.engine.PlayerState, Int>>): FunStat? {
            val max = values.maxOfOrNull { it.second } ?: 0
            if (max <= 0) return null
            val top = values.filter { it.second == max }
            val holder = top.joinToString(" & ") { it.first.name }
            return FunStat(title, holder, top.first().first.color, "$max $unit")
        }

        return listOfNotNull(
            leaders("Top killer", "gottis eliminated", state.players.map { it to it.kills }),
            leaders("Most eliminated", "times cut", state.players.map { it to it.deaths }),
            leaders("Six magnet", "sixes", state.players.map { it to rollsFor(it.id).count { r -> r.face == 6 } }),
            leaders("Void magnet", "rolls voided", state.players.map { it to rollsFor(it.id).count { r -> r.voidedByThreeSixes } }),
            leaders("Busiest roller", "rolls", state.players.map { it to rollsFor(it.id).size }),
            leaders("One magnet", "ones", state.players.map { it to rollsFor(it.id).count { r -> r.face == 1 } }),
        )
    }
}
