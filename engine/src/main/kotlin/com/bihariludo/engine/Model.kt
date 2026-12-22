package com.bihariludo.engine

/** The four standard Ludo colours, in clockwise board order. */
enum class PlayerColor { RED, GREEN, YELLOW, BLUE }

enum class DiceProfile { BALANCED, RED_SIX, RED_ONE, HIDDEN_ADVANTAGE }

enum class HiddenRole { ADVANTAGED, DISADVANTAGED, NEUTRAL }

/** One-time medals a player can earn during a game. */
enum class Achievement {
    FIRST_BLOOD,
    FIRST_HOMIE,
    SAVED,
    HIGH_ROLLER,
    BAD_LUCK,
    TRIPLE_TROUBLE,
    EARLY_BIRD,
    SERIAL_KILLER,
    PUNCHING_BAG,
    SIX_ADDICT,
    CLOSE_CALL,
    UNTOUCHABLE,
    EK_VILLAIN,
    ZERO,
    KHEL_KHEL_MEIN,
    HATTRICK,
    JACKPOT,
    KISMAT_CONNECTION,
    SWADES,
    GHAR_WAPSI,
    CHAK_DE_INDIA,
    DHAMAAL,
    SINGHAM,
    MARD_KO_DARD_NAHI_HOTA,
    WELCOME,
    BADLA,
    KARAN_ARJUN,
    JAANI_DUSHMAN,
    GARAM_MASALA,
    DUSHMAN,
    PHIR_HERA_PHERI,
    ANDAZ_APNA_APNA,
    THANK_YOU,
}

data class HiddenRoleEntry(val playerId: Int, val role: HiddenRole)

/**
 * Secret Hidden Advantage assignment. The app must keep this out of player-facing
 * state and ordinary logs until the game is over (SEC-003).
 */
data class HiddenAssignment(val entries: List<HiddenRoleEntry>) {
    fun roleFor(playerId: Int): HiddenRole =
        entries.firstOrNull { it.playerId == playerId }?.role ?: HiddenRole.NEUTRAL
}

/**
 * Rules selected before a game and locked for its duration.
 *
 * Stack sizes default to enabled so the full Bihari stack mechanics are available.
 * Lower-rank passing defaults OFF. Home-ee, Cut-tee and killer freeze default ON.
 * Balanced dice is the default profile.
 */
data class RuleSettings(
    /** One switch for all formations: doubles, triples and quadruples. */
    val allowStacking: Boolean = true,
    val allowLowerRankPass: Boolean = false,
    val threeSixesEnabled: Boolean = true,
    val homeBonusEnabled: Boolean = true,
    val cutBonusEnabled: Boolean = true,
    val freezeKiller: Boolean = true,
    val diceProfile: DiceProfile = DiceProfile.BALANCED,
    /**
     * When ON (default), every earned value must be used on a gotti. If a
     * remaining value has no legal move the whole turn is null and void
     * (moves rolled back, turn passed), like three sixes. When OFF, unused
     * values are simply discarded and extra rolls continue.
     */
    val requireAllValuesUsed: Boolean = true,
) {
    fun isStackSizeEnabled(size: Int): Boolean = size == 1 || allowStacking
}

data class PieceKey(val playerId: Int, val pieceIndex: Int)

enum class PieceStatus { BASE, TRACK, HOME_PATH, HOME }

data class PieceState(
    val ownerId: Int,
    val index: Int,
    val status: PieceStatus = PieceStatus.BASE,
    /** -1 in base, 0..50 ring, 51..55 home lane, 56 home. */
    val progress: Int = -1,
    val stackId: Int? = null,
) {
    val key: PieceKey get() = PieceKey(ownerId, index)
}

data class PlayerState(
    val id: Int,
    val name: String,
    val color: PlayerColor,
    val pieces: List<PieceState>,
    /**
     * Opening-phase flag: set when the opening six first brings a gotti out.
     * Until then the player gets three opening rolls on each turn; after it,
     * elimination of every gotti back to base never restores them (FR-013).
     */
    val openingPrivilegeConsumed: Boolean = false,
    /** Gottis this player has eliminated (shown on the player badge). */
    val kills: Int = 0,
    /** Times this player's gottis have been eliminated (shown on the player badge). */
    val deaths: Int = 0,
    /** Medals earned this game, in earning order. */
    val achievements: List<Achievement> = emptyList(),
) {
    val piecesHome: Int get() = pieces.count { it.status == PieceStatus.HOME }
}

/** A same-owner formation of two to four pieces on one ring cell. */
data class StackState(
    val id: Int,
    val ownerId: Int,
    val cell: Int,
    val pieceKeys: List<PieceKey>,
) {
    val rank: Int get() = pieceKeys.size
}

data class DiceToken(val id: Int, val face: Int)

enum class BonusType { HOME_EE, CUT_TEE }

data class PendingBonus(val id: Int, val type: BonusType, val earnedByPlayerId: Int)

enum class TurnPhase { AWAITING_ROLL, AWAITING_ALLOCATION, GAME_OVER }

/**
 * Snapshot taken immediately before the first six of a consecutive-six streak.
 * Three sixes restore this gameplay snapshot. Opening-privilege consumption is
 * deliberately preserved when restoring because that privilege never resets.
 */
data class TurnBaseline(
    val players: List<PlayerState>,
    val stacks: List<StackState>,
    val tokens: List<DiceToken>,
    val nextTokenId: Int,
    val extraRollsAvailable: Int,
    val pendingBonuses: List<PendingBonus>,
    val nextBonusId: Int,
    val frozenPieceKeys: Set<PieceKey>,
    val consecutiveSixes: Int,
    val openingAttemptsRemaining: Int,
    val openingAttemptActive: Boolean,
    val rollHistorySize: Int,
    val captures: List<CaptureRecord> = emptyList(),
)

data class TurnState(
    val playerId: Int,
    val phase: TurnPhase = TurnPhase.AWAITING_ROLL,
    val consecutiveSixes: Int = 0,
    val baseline: TurnBaseline? = null,
    val tokens: List<DiceToken> = emptyList(),
    val nextTokenId: Int = 1,
    val extraRollsAvailable: Int = 0,
    val pendingBonuses: List<PendingBonus> = emptyList(),
    val nextBonusId: Int = 1,
    val frozenPieceKeys: Set<PieceKey> = emptySet(),
    val openingAttemptsRemaining: Int = 0,
    val openingAttemptActive: Boolean = false,
    val lastRoll: Int? = null,
    val message: String = "",
    /**
     * Snapshot taken before the first roll of this turn. Restored when an
     * earned value cannot be used and [RuleSettings.requireAllValuesUsed] is
     * ON: the whole turn is null and void and the player is skipped.
     */
    val turnBaseline: TurnBaseline? = null,
)

enum class GamePhase { PLAYING, GAME_OVER }

/** One elimination, kept for rivalry achievements and shown nowhere during play. */
data class CaptureRecord(
    val killerId: Int,
    val victimId: Int,
    val victimPiece: PieceKey,
)

enum class GameEventType {
    GAME_STARTED,
    ROLL,
    MOVE,
    CAPTURE,
    STACK_STAMPED,
    HOME,
    BONUS_QUEUED,
    BONUS_STARTED,
    THREE_SIXES,
    OPENING,
    TURN_PASSED,
    GAME_OVER,
    ACHIEVEMENT,
    INFO,
}

data class GameEventRecord(
    val sequence: Int,
    val type: GameEventType,
    val playerId: Int?,
    val message: String,
)

/**
 * Local, player-safe roll metadata. It never records the Hidden Advantage
 * assignment; that is only disclosed from GameState after completion.
 */
data class DiceRollRecord(
    val sequence: Int,
    val playerId: Int,
    val face: Int,
    val profile: DiceProfile,
    val gestureIntensity: Double,
    val gestureDurationMs: Long,
    val auditId: String,
    val voidedByThreeSixes: Boolean = false,
)

data class GameState(
    val stateVersion: Int = 8,
    val gameId: String,
    val createdAtEpochMillis: Long,
    val players: List<PlayerState>,
    val activePlayerId: Int,
    val settings: RuleSettings,
    val stacks: List<StackState> = emptyList(),
    val turn: TurnState,
    val hiddenAssignment: HiddenAssignment? = null,
    val phase: GamePhase = GamePhase.PLAYING,
    val winnerPlayerId: Int? = null,
    /**
     * Player ids in finishing order. The first entry is the winner; the last
     * unfinished player is appended last when the game ends. Empty while no
     * one has finished.
     */
    val ranking: List<Int> = emptyList(),
    val eventSequence: Int = 0,
    val events: List<GameEventRecord> = emptyList(),
    val rollHistory: List<DiceRollRecord> = emptyList(),
    /** Every elimination this game, oldest first, for rivalry medals. */
    val captures: List<CaptureRecord> = emptyList(),
) {
    val activePlayer: PlayerState
        get() = players.first { it.id == activePlayerId }

    fun player(id: Int): PlayerState = players.first { it.id == id }

    fun rankOf(playerId: Int): Int? = ranking.indexOf(playerId).takeIf { it >= 0 }?.plus(1)
}

data class PlayerConfig(val name: String, val color: PlayerColor)

data class NewGameConfig(
    val gameId: String,
    val createdAtEpochMillis: Long,
    val players: List<PlayerConfig>,
    val settings: RuleSettings = RuleSettings(),
    val hiddenAssignment: HiddenAssignment? = null,
)

enum class LegalActionKind { ENTER_BASE, MOVE }

/**
 * One legal allocation of an available dice token. A stack produces one action,
 * not one per member. The engine revalidates the action before applying it.
 */
data class LegalAction(
    val tokenId: Int,
    val face: Int,
    val kind: LegalActionKind,
    val targetPieceKeys: Set<PieceKey>,
    val stackId: Int? = null,
    val fromProgress: Int,
    val toProgress: Int,
) {
    val primaryPieceKey: PieceKey
        get() = targetPieceKeys.minWith(compareBy({ it.playerId }, { it.pieceIndex }))
}

sealed interface Transition {
    data class Applied(val state: GameState) : Transition
    data class Rejected(val reason: String) : Transition
}

data class RollMetadata(
    val gestureIntensity: Double = 0.0,
    val gestureDurationMs: Long = 0L,
    val auditId: String = "",
)
