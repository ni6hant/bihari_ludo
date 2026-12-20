package com.ni6hant.bihari_ludo.ui

import com.ni6hant.bihari_ludo.dice.DiceWeights
import com.ni6hant.bihari_ludo.ui.components.RuleIcon
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.RuleSettings

data class RuleLine(
    val title: String,
    val detail: String,
    val enabled: Boolean,
    val icon: RuleIcon,
)

fun RuleSettings.ruleLines(): List<RuleLine> = listOf(
    RuleLine(
        "Base entry",
        "Only a 6 brings a gotti out. That 6 is consumed: the gotti starts on the first square and does not also advance six.",
        true,
        RuleIcon.BASE_ENTRY,
    ),
    RuleLine(
        "Double stacks",
        "Two same-colour pieces form a stack. Only even values move it, and it advances by half the value (a 4 moves it 2 squares). Stacks never form on star squares.",
        allowDoubleStack,
        RuleIcon.STACK_DOUBLE,
    ),
    RuleLine(
        "Triple stacks",
        "Three-piece stacks move only on values divisible by three, advancing by a third of the value (a 6 moves it 2 squares).",
        allowTripleStack,
        RuleIcon.STACK_TRIPLE,
    ),
    RuleLine(
        "Quadruple stacks",
        "Four-piece stacks move only on values divisible by four, advancing by a quarter of the value.",
        allowQuadStack,
        RuleIcon.STACK_QUAD,
    ),
    RuleLine(
        "Allow lower stacks to pass",
        "OFF (default): a higher opposing stack blocks lower formations and singles from passing it, shown with a red line and cross. Landing exactly on it is allowed; stacks break on stars and in the final five home squares.",
        allowLowerRankPass,
        RuleIcon.PASS,
    ),
    RuleLine(
        "Six rolls continue",
        "A rolled 6 cannot be used yet: keep rolling until a non-6 ends the chain (or three sixes void it), then assign every value in any order.",
        true,
        RuleIcon.THREE_SIXES,
    ),
    RuleLine(
        "Use every roll",
        "ON (default): all earned values must be used on gottis. If one cannot be used, the whole turn is null and void, like three sixes.",
        requireAllValuesUsed,
        RuleIcon.USE_ALL,
    ),
    RuleLine(
        "Three sixes forfeit the turn",
        "The third consecutive six voids every move, capture and home/bonus effect in that six sequence.",
        threeSixesEnabled,
        RuleIcon.THREE_SIXES,
    ),
    RuleLine(
        "Home-ee bonus",
        "Bringing a piece home queues one bonus run after the current dice sequence.",
        homeBonusEnabled,
        RuleIcon.HOME_EE,
    ),
    RuleLine(
        "Cut-tee bonus",
        "Capturing queues exactly one bonus run, even when a stack eliminates another stack.",
        cutBonusEnabled,
        RuleIcon.CUT_TEE,
    ),
    RuleLine(
        "Freeze the capturing piece",
        "The formation that made the capture cannot move again for the rest of the turn, including bonus runs.",
        freezeKiller,
        RuleIcon.FREEZE,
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
