package com.bihariludo.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bihariludo.app.data.AppPreferences
import com.bihariludo.app.data.GameRepository
import com.bihariludo.app.data.SnapshotDecodeResult
import com.bihariludo.app.data.UserPreferences
import com.bihariludo.app.debug.DebugGameOps
import com.bihariludo.app.dice.DefaultDiceOutcomeProvider
import com.bihariludo.app.dice.DiceRollRequest
import com.bihariludo.app.dice.EntropySource
import com.bihariludo.app.dice.GestureFeatures
import com.bihariludo.app.dice.HiddenAssignmentFactory
import com.bihariludo.app.dice.SecureEntropySource
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.BonusType
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.DiceToken
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PendingBonus
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RollMetadata
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import com.bihariludo.engine.TurnPhase
import com.bihariludo.engine.TurnState
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = GameEngine()
    private val repository = GameRepository(application.filesDir)
    private val preferenceStore = AppPreferences(application)
    private val entropy: EntropySource = SecureEntropySource()
    private val diceOutcomeProvider = DefaultDiceOutcomeProvider(entropy)
    private val saveChannel = Channel<GameState?>(Channel.CONFLATED)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState = _uiState.asStateFlow()

    private var preferences = UserPreferences()
    private var currentGame: GameState? = null
    private var savedGame: GameState? = null
    private var autoJob: Job? = null

    init {
        preferences = preferenceStore.load()
        _uiState.update {
            it.copy(
                soundEnabled = preferences.soundEnabled,
                hapticsEnabled = preferences.hapticsEnabled,
                volume = preferences.volume,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            for (state in saveChannel) {
                try {
                    if (state == null) repository.deleteSavedGame() else repository.save(state)
                } catch (_: Exception) {
                    _uiState.update {
                        it.copy(diceHint = "Could not save the game locally. Gameplay continues.")
                    }
                }
            }
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repository.load() }
            if (currentGame == null && _uiState.value.resumePrompt == null) {
                when (loaded) {
                    is SnapshotDecodeResult.Valid -> {
                        savedGame = loaded.state
                        _uiState.update {
                            it.copy(
                                resumePrompt = ResumePrompt(
                                    canResume = true,
                                    message = "A saved game was found. Resume it or discard it?",
                                ),
                            )
                        }
                    }
                    is SnapshotDecodeResult.Invalid -> {
                        _uiState.update {
                            it.copy(
                                resumePrompt = ResumePrompt(
                                    canResume = false,
                                    message = "A saved game could not be restored (${loaded.reason}). It was preserved for diagnosis. Start a new game.",
                                ),
                            )
                        }
                    }
                    null -> Unit
                }
            }
        }
    }

    fun setPlayerCount(count: Int) {
        if (count !in 2..4) return
        val colors = defaultColors(count)
        val old = _uiState.value.setup.players
        val players = (0 until count).map { index ->
            PlayerSetup(
                name = old.getOrNull(index)?.name ?: "Player ${index + 1}",
                color = colors[index],
            )
        }
        _uiState.update { it.copy(setup = it.setup.copy(playerCount = count, players = players)) }
    }

    fun setPlayerName(index: Int, name: String) {
        _uiState.update { state ->
            if (index !in state.setup.players.indices) state
            else state.copy(
                setup = state.setup.copy(
                    players = state.setup.players.mapIndexed { i, player ->
                        if (i == index) player.copy(name = name) else player
                    },
                ),
            )
        }
    }

    fun setPlayerColor(index: Int, color: com.bihariludo.engine.PlayerColor) {
        _uiState.update { state ->
            if (index !in state.setup.players.indices) return@update state
            if (state.setup.players.any { it.color == color && it != state.setup.players[index] }) return@update state
            state.copy(
                setup = state.setup.copy(
                    players = state.setup.players.mapIndexed { i, player ->
                        if (i == index) player.copy(color = color) else player
                    },
                ),
            )
        }
    }

    fun updateSettings(transform: (RuleSettings) -> RuleSettings) {
        _uiState.update {
            it.copy(setup = it.setup.copy(settings = transform(it.setup.settings)))
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        updatePreferences(preferences.copy(soundEnabled = enabled))
    }

    fun setHapticsEnabled(enabled: Boolean) {
        updatePreferences(preferences.copy(hapticsEnabled = enabled))
    }

    fun setVolume(volume: Float) {
        updatePreferences(preferences.copy(volume = volume.coerceIn(0f, 1f)))
    }

    fun startGame() {
        val setup = _uiState.value.setup
        if (setup.players.map { it.color }.distinct().size != setup.players.size) {
            setHint("Choose a different colour for every player.")
            return
        }
        val seated = setup.players.sortedBy { BoardTopology.turnOrder.indexOf(it.color) }
        val hidden = HiddenAssignmentFactory.create(
            playerIds = seated.indices.toList(),
            profile = setup.settings.diceProfile,
            entropy = entropy,
        )
        val transition = engine.newGame(
            NewGameConfig(
                gameId = UUID.randomUUID().toString(),
                createdAtEpochMillis = System.currentTimeMillis(),
                players = seated.map { PlayerConfig(it.name.ifBlank { "Player" }, it.color) },
                settings = setup.settings,
                hiddenAssignment = hidden,
            ),
        )
        when (transition) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> {
                savedGame = null
                currentGame = transition.state
                persist(transition.state)
                _uiState.update { it.copy(resumePrompt = null) }
                openGame(transition.state)
            }
        }
    }

    fun resumeSavedGame() {
        val state = savedGame ?: return
        savedGame = null
        currentGame = state
        _uiState.update { it.copy(resumePrompt = null) }
        openGame(state)
    }

    fun discardSavedGame() {
        savedGame = null
        saveChannel.trySend(null)
        _uiState.update { it.copy(resumePrompt = null) }
    }

    fun rollDice(features: GestureFeatures) {
        val state = currentGame ?: return
        cancelAutoApply()
        if (!canRoll(state)) {
            setHint("Wait for the current value to be used.")
            return
        }
        val result = diceOutcomeProvider.roll(
            DiceRollRequest(
                playerId = state.activePlayerId,
                profile = state.settings.diceProfile,
                hiddenAssignment = state.hiddenAssignment,
                gesture = features,
            ),
        )
        val debug = _uiState.value.debug
        val forced = debug.forcedFace.takeIf { debug.active }
        val transition = engine.roll(
            state,
            forced ?: result.face,
            RollMetadata(
                gestureIntensity = features.intensity.toDouble(),
                gestureDurationMs = features.durationMs,
                auditId = if (forced != null) "debug-forced-$forced" else result.auditId,
            ),
        )
        when (transition) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> updateGame(transition.state)
        }
    }

    fun reportGestureInvalid(message: String) {
        setHint(message)
    }

    fun selectToken(tokenId: Int) {
        val state = currentGame ?: return
        if (state.turn.tokens.none { it.id == tokenId }) return
        cancelAutoApply()
        _uiState.update {
            it.copy(
                selectedTokenId = if (it.selectedTokenId == tokenId) null else tokenId,
                diceHint = null,
            )
        }
    }

    fun onPieceTapped(pieceKey: PieceKey) {
        val state = currentGame ?: return
        val piece = state.players.flatMap { it.pieces }.firstOrNull { it.key == pieceKey } ?: return
        val actions = _uiState.value.legalActions
        val selected = _uiState.value.selectedTokenId
        if (selected != null) {
            val action = actions.firstOrNull { it.tokenId == selected && it.matches(piece) }
            if (action == null) {
                setHint("That piece cannot use the selected value.")
            } else {
                cancelAutoApply()
                applyActionInternal(action)
            }
            return
        }
        val matching = actions.filter { it.matches(piece) }
        when {
            matching.size == 1 -> {
                cancelAutoApply()
                applyActionInternal(matching.single())
            }
            matching.size > 1 -> {
                _uiState.update {
                    it.copy(
                        selectedTokenId = matching.first().tokenId,
                        diceHint = "Value ${matching.first().face} selected. Tap a highlighted piece.",
                    )
                }
            }
            else -> setHint("No legal move for that piece with the current values.")
        }
    }

    fun showRules(show: Boolean) {
        _uiState.update { it.copy(showRules = show) }
    }

    fun leaveGame() {
        val state = currentGame ?: return
        cancelAutoApply()
        if (_uiState.value.debug.active) {
            currentGame = null
            _uiState.update {
                it.copy(
                    screen = AppScreen.SETUP,
                    game = null,
                    legalActions = emptyList(),
                    selectedTokenId = null,
                    canRoll = false,
                    summary = null,
                    resumePrompt = null,
                    debug = DebugUiState(),
                )
            }
            return
        }
        persist(state)
        savedGame = state
        currentGame = null
        _uiState.update {
            it.copy(
                screen = AppScreen.SETUP,
                game = null,
                legalActions = emptyList(),
                selectedTokenId = null,
                canRoll = false,
                summary = null,
                resumePrompt = ResumePrompt(true, "Game saved. Resume it when you are ready."),
                debug = DebugUiState(),
            )
        }
    }

    fun newGameFromSummary() {
        cancelAutoApply()
        currentGame = null
        _uiState.update {
            it.copy(
                screen = AppScreen.SETUP,
                game = null,
                summary = null,
                legalActions = emptyList(),
                selectedTokenId = null,
                canRoll = false,
                debug = DebugUiState(),
            )
        }
    }

    fun openDebugMenu() {
        val state = currentGame ?: return
        _uiState.update {
            it.copy(
                debug = it.debug.copy(
                    menuOpen = true,
                    validationErrors = engine.validateState(state),
                    hiddenRoles = debugHiddenRoles(state),
                ),
            )
        }
    }

    fun closeDebugMenu() {
        _uiState.update { it.copy(debug = it.debug.copy(menuOpen = false)) }
    }

    fun debugSetForcedFace(face: Int?) {
        if (face != null && face !in 1..6) return
        _uiState.update {
            it.copy(
                debug = it.debug.copy(
                    active = true,
                    forcedFace = face,
                    message = if (face == null) "Dice outcome is random again." else "Next rolls use $face.",
                ),
            )
        }
    }

    fun debugRollNow() {
        val state = currentGame ?: return
        if (!canRoll(state)) {
            _uiState.update {
                it.copy(debug = it.debug.copy(active = true, message = "Cannot roll in the current phase."))
            }
            return
        }
        cancelAutoApply()
        val forced = _uiState.value.debug.forcedFace
        val actual = forced ?: diceOutcomeProvider.roll(
            DiceRollRequest(
                playerId = state.activePlayerId,
                profile = state.settings.diceProfile,
                hiddenAssignment = state.hiddenAssignment,
                gesture = DEBUG_GESTURE,
            ),
        ).face
        when (val transition = engine.roll(
            state,
            actual,
            RollMetadata(
                gestureIntensity = 0.5,
                gestureDurationMs = 200,
                auditId = if (forced != null) "debug-forced-$actual" else "debug-random-$actual",
            ),
        )) {
            is Transition.Rejected ->
                _uiState.update { it.copy(debug = it.debug.copy(active = true, message = transition.reason)) }
            is Transition.Applied -> applyDebugState(transition.state, "Debug rolled $actual.")
        }
    }

    fun debugSetActivePlayer(playerId: Int) {
        val state = currentGame ?: return
        val player = state.players.firstOrNull { it.id == playerId } ?: return
        mutateDebug("Active player: ${player.name}") { current ->
            val opening = !player.openingPrivilegeConsumed && player.pieces.all { it.status == PieceStatus.BASE }
            current.copy(
                activePlayerId = playerId,
                turn = TurnState(
                    playerId = playerId,
                    phase = TurnPhase.AWAITING_ROLL,
                    openingAttemptActive = opening,
                    openingAttemptsRemaining = if (opening) 3 else 0,
                    message = "${player.name}'s turn",
                ),
            )
        }
    }

    fun debugNextPlayer() {
        val state = currentGame ?: return
        val index = state.players.indexOfFirst { it.id == state.activePlayerId }
        val next = state.players[(index + 1) % state.players.size]
        debugSetActivePlayer(next.id)
    }

    fun debugSetPieceProgress(playerId: Int, pieceIndex: Int, progress: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId && it.pieces.any { piece -> piece.index == pieceIndex } }) return
        mutateDebug("Piece $pieceIndex of player $playerId set to ${progressLabel(progress)}") {
            DebugGameOps.setPieceProgress(it, playerId, pieceIndex, progress.coerceIn(-1, 57))
        }
    }

    fun debugStepPiece(playerId: Int, pieceIndex: Int, delta: Int) {
        val state = currentGame ?: return
        val piece = state.player(playerId).pieces.firstOrNull { it.index == pieceIndex } ?: return
        val next = when {
            piece.progress < 0 && delta > 0 -> 0
            piece.progress < 0 -> -1
            else -> (piece.progress + delta).coerceIn(-1, 57)
        }
        debugSetPieceProgress(playerId, pieceIndex, next)
    }

    fun debugUpdateSettings(transform: (RuleSettings) -> RuleSettings) {
        mutateDebug("Rule settings changed in debug mode.") { state ->
            val settings = transform(state.settings)
            val assignment = when {
                settings.diceProfile != DiceProfile.HIDDEN_ADVANTAGE -> null
                state.hiddenAssignment != null -> state.hiddenAssignment
                else -> HiddenAssignmentFactory.create(
                    state.players.map { it.id },
                    DiceProfile.HIDDEN_ADVANTAGE,
                    entropy,
                )
            }
            DebugGameOps.rebuildStacks(
                state.copy(
                    settings = settings,
                    hiddenAssignment = assignment,
                    turn = state.turn.copy(baseline = null, consecutiveSixes = 0),
                ),
            )
        }
    }

    fun debugAddToken(face: Int) {
        if (face !in 1..6) return
        mutateDebug("Added dice value $face.") { state ->
            state.copy(
                turn = state.turn.copy(
                    tokens = state.turn.tokens + DiceToken(state.turn.nextTokenId, face),
                    nextTokenId = state.turn.nextTokenId + 1,
                    phase = TurnPhase.AWAITING_ALLOCATION,
                ),
            )
        }
    }

    fun debugClearTokens() {
        mutateDebug("Cleared dice values.") {
            it.copy(turn = it.turn.copy(tokens = emptyList()))
        }
    }

    fun debugGrantExtraRoll() {
        mutateDebug("Granted an extra roll.") {
            it.copy(turn = it.turn.copy(extraRollsAvailable = it.turn.extraRollsAvailable + 1))
        }
    }

    fun debugQueueBonus(type: BonusType) {
        mutateDebug("Queued a ${if (type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"} bonus.") { state ->
            state.copy(
                turn = state.turn.copy(
                    pendingBonuses = state.turn.pendingBonuses + PendingBonus(
                        state.turn.nextBonusId,
                        type,
                        state.activePlayerId,
                    ),
                    nextBonusId = state.turn.nextBonusId + 1,
                ),
            )
        }
    }

    fun debugClearFrozen() {
        mutateDebug("Cleared frozen pieces.") {
            it.copy(turn = it.turn.copy(frozenPieceKeys = emptySet()))
        }
    }

    fun debugSetOpeningAttempts(active: Boolean, attempts: Int) {
        mutateDebug("Opening attempts: ${if (active) attempts else 0}.") { state ->
            state.copy(
                players = state.players.map {
                    if (it.id == state.activePlayerId) {
                        it.copy(openingPrivilegeConsumed = !active)
                    } else it
                },
                turn = state.turn.copy(
                    openingAttemptActive = active,
                    openingAttemptsRemaining = attempts.coerceIn(0, 3),
                    phase = TurnPhase.AWAITING_ROLL,
                ),
            )
        }
    }

    fun debugResetTurnPhase() {
        mutateDebug("Turn phase reset to roll.") {
            it.copy(
                turn = it.turn.copy(
                    phase = TurnPhase.AWAITING_ROLL,
                    baseline = null,
                    consecutiveSixes = 0,
                ),
            )
        }
    }

    fun debugDeclareWinner(playerId: Int) {
        val state = currentGame ?: return
        val winner = state.players.firstOrNull { it.id == playerId } ?: return
        mutateDebug("Debug winner: ${winner.name}.") { current ->
            DebugGameOps.rebuildStacks(
                current.copy(
                    players = current.players.map { player ->
                        if (player.id != playerId) player
                        else player.copy(
                            pieces = player.pieces.map {
                                it.copy(status = PieceStatus.HOME, progress = 57, stackId = null)
                            },
                        )
                    },
                    phase = GamePhase.GAME_OVER,
                    winnerPlayerId = playerId,
                    turn = current.turn.copy(phase = TurnPhase.GAME_OVER, message = "${winner.name} wins!"),
                ),
            )
        }
    }

    private fun mutateDebug(message: String, transform: (GameState) -> GameState) {
        val state = currentGame ?: return
        cancelAutoApply()
        applyDebugState(transform(state), message)
    }

    private fun applyDebugState(state: GameState, message: String) {
        currentGame = state
        val actions = engine.legalActions(state)
        val errors = engine.validateState(state)
        val roles = debugHiddenRoles(state)
        val summary = if (state.phase == GamePhase.GAME_OVER) GameSummaryFactory.build(state) else null
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = state.copy(hiddenAssignment = null),
                legalActions = actions,
                selectedTokenId = it.selectedTokenId?.takeIf { tokenId ->
                    state.turn.tokens.any { token -> token.id == tokenId }
                },
                canRoll = canRoll(state),
                autoApplyPending = false,
                summary = summary,
                diceHint = null,
                debug = it.debug.copy(
                    active = true,
                    message = message,
                    validationErrors = errors,
                    hiddenRoles = roles,
                ),
            )
        }
    }

    private fun debugHiddenRoles(state: GameState): List<HiddenDisclosure> =
        state.hiddenAssignment?.entries?.map { entry ->
            val player = state.player(entry.playerId)
            HiddenDisclosure(player.id, player.name, player.color, entry.role)
        } ?: emptyList()

    private fun progressLabel(progress: Int): String = when {
        progress < 0 -> "base"
        progress <= BoardTopology.LAST_RING_PROGRESS -> "track $progress"
        progress < BoardTopology.HOME_PROGRESS -> "home lane ${progress - BoardTopology.HOME_PATH_START + 1}"
        else -> "home"
    }

    private fun updatePreferences(value: UserPreferences) {
        preferences = value
        preferenceStore.save(value)
        _uiState.update {
            it.copy(
                soundEnabled = value.soundEnabled,
                hapticsEnabled = value.hapticsEnabled,
                volume = value.volume,
            )
        }
    }

    private fun openGame(state: GameState) {
        val actions = engine.legalActions(state)
        val summary = if (state.phase == GamePhase.GAME_OVER) GameSummaryFactory.build(state) else null
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = state.copy(hiddenAssignment = null),
                legalActions = actions,
                selectedTokenId = null,
                canRoll = canRoll(state),
                autoApplyPending = false,
                diceHint = null,
                summary = summary,
                debug = DebugUiState(),
            )
        }
        if (state.phase == GamePhase.PLAYING) maybeAutoApply(state, actions)
    }

    private fun updateGame(state: GameState) {
        currentGame = state
        persist(state)
        val actions = engine.legalActions(state)
        val summary = if (state.phase == GamePhase.GAME_OVER) GameSummaryFactory.build(state) else null
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = state.copy(hiddenAssignment = null),
                legalActions = actions,
                selectedTokenId = it.selectedTokenId?.takeIf { tokenId ->
                    state.turn.tokens.any { token -> token.id == tokenId } &&
                        actions.any { action -> action.tokenId == tokenId }
                },
                canRoll = canRoll(state),
                autoApplyPending = false,
                summary = summary,
                diceHint = null,
            )
        }
        if (state.phase == GamePhase.PLAYING) maybeAutoApply(state, actions)
    }

    private fun applyActionInternal(action: LegalAction) {
        val state = currentGame ?: return
        when (val transition = engine.applyAction(state, action)) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> updateGame(transition.state)
        }
    }

    private fun maybeAutoApply(state: GameState, actions: List<LegalAction>) {
        if (_uiState.value.debug.active) return
        if (actions.size != 1) return
        if (state.phase != GamePhase.PLAYING) return
        if (state.turn.tokens.isEmpty()) return
        val action = actions.single()
        autoJob?.cancel()
        _uiState.update { it.copy(autoApplyPending = true) }
        autoJob = viewModelScope.launch {
            delay(600)
            autoJob = null
            val latest = currentGame ?: return@launch
            if (engine.legalActions(latest).contains(action)) {
                applyActionInternal(action)
            }
        }
    }

    private fun cancelAutoApply() {
        autoJob?.cancel()
        autoJob = null
        if (_uiState.value.autoApplyPending) {
            _uiState.update { it.copy(autoApplyPending = false) }
        }
    }

    private fun canRoll(state: GameState): Boolean =
        state.phase == GamePhase.PLAYING &&
            (state.turn.phase == TurnPhase.AWAITING_ROLL ||
                (state.turn.phase == TurnPhase.AWAITING_ALLOCATION && state.turn.extraRollsAvailable > 0))

    private fun persist(state: GameState) {
        if (_uiState.value.debug.active) return
        saveChannel.trySend(state)
    }

    private fun setHint(message: String) {
        _uiState.update { it.copy(diceHint = message) }
    }

    private fun LegalAction.matches(piece: com.bihariludo.engine.PieceState): Boolean {
        if (kind == LegalActionKind.ENTER_BASE) {
            val owner = primaryPieceKey.playerId
            return piece.status == PieceStatus.BASE && piece.ownerId == owner
        }
        return piece.key in targetPieceKeys
    }

    override fun onCleared() {
        autoJob?.cancel()
        saveChannel.close()
        super.onCleared()
    }

    private companion object {
        val DEBUG_GESTURE = GestureFeatures(
            pathLength = 120f,
            displacement = 120f,
            durationMs = 200,
            peakSpeed = 1f,
            averageSpeed = 0.6f,
            directionChanges = 1,
            intensity = 0.5f,
        )
    }
}

fun HiddenRole.label(): String = when (this) {
    HiddenRole.ADVANTAGED -> "Advantaged (higher six chance)"
    HiddenRole.DISADVANTAGED -> "Disadvantaged (lower six chance)"
    HiddenRole.NEUTRAL -> "Neutral"
}
