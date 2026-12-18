package com.bihariludo.app.ui

import com.bihariludo.app.dice.DiceWeights
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.RuleSettings

data class RuleLine(val title: String, val detail: String, val enabled: Boolean)

fun RuleSettings.ruleLines(): List<RuleLine> = listOf(
    RuleLine(
        "Base entry",
        "Only a 6 brings a gotti out. That 6 is consumed: the gotti starts on the first square and does not also advance six.",
        true,
    ),
    RuleLine(
        "Double stacks",
        "Two same-colour pieces form a stack; only even values move it.",
        allowDoubleStack,
    ),
    RuleLine(
        "Triple stacks",
        "Three-piece stacks move only on values divisible by three.",
        allowTripleStack,
    ),
    RuleLine(
        "Quadruple stacks",
        "Four-piece stacks move only on values divisible by four.",
        allowQuadStack,
    ),
    RuleLine(
        "Allow lower stacks to pass",
        "OFF (default): a higher opposing stack blocks lower formations and singles. Exact landing is still handled separately.",
        allowLowerRankPass,
    ),
    RuleLine(
        "Three sixes forfeit the turn",
        "The third consecutive six voids every move, capture and home/bonus effect in that six sequence.",
        threeSixesEnabled,
    ),
    RuleLine(
        "Home-ee bonus",
        "Bringing a piece home queues one bonus run after the current dice sequence.",
        homeBonusEnabled,
    ),
    RuleLine(
        "Cut-tee bonus",
        "Capturing queues a bonus run. A stacked formation cutting an opposing stack earns a double run (for example 2-vs-2).",
        cutBonusEnabled,
    ),
    RuleLine(
        "Freeze the capturing piece",
        "The formation that made the capture cannot move again for the rest of the turn, including bonus runs.",
        freezeKiller,
    ),
)

fun DiceProfile.description(): String = when (this) {
    DiceProfile.BALANCED -> "Equal weight for every face. This is the default."
    DiceProfile.RED_SIX -> "A modest provisional bias toward 6; the six is marked in red."
    DiceProfile.RED_ONE -> "A modest provisional bias toward 1; the one is marked in red."
    DiceProfile.HIDDEN_ADVANTAGE -> "One player secretly gets more sixes and one gets fewer. The assignment is revealed only after the game."
}

fun DiceProfile.weightNote(): String = when (this) {
    DiceProfile.BALANCED -> "Weights: 100 for each face."
    DiceProfile.RED_SIX -> "Provisional six weight: ${DiceWeights.RED_SIX_SIX} (others ${DiceWeights.BASE})."
    DiceProfile.RED_ONE -> "Provisional one weight: ${DiceWeights.RED_ONE_ONE} (others ${DiceWeights.BASE})."
    DiceProfile.HIDDEN_ADVANTAGE ->
        "Provisional six weight: ${DiceWeights.HIDDEN_ADVANTAGED_SIX} advantaged, ${DiceWeights.BASE} neutral, ${DiceWeights.HIDDEN_DISADVANTAGED_SIX} disadvantaged."
}
