package com.bihariludo.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bihariludo.app.data.AppPreferences
import com.bihariludo.app.data.GameRepository
import com.bihariludo.app.data.GameSaveQueue
import com.bihariludo.app.data.SnapshotDecodeResult
import com.bihariludo.app.data.UserPreferences
import com.bihariludo.app.debug.DebugGameSession
import com.bihariludo.app.ui.game.MovePath
import com.bihariludo.app.ui.theme.displayName
import com.bihariludo.app.dice.DefaultDiceOutcomeProvider
import com.bihariludo.app.dice.DiceRollRequest
import com.bihariludo.app.dice.EntropySource
import com.bihariludo.app.dice.GestureFeatures
import com.bihariludo.app.dice.HiddenAssignmentFactory
import com.bihariludo.app.dice.SecureEntropySource
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.BonusType
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RollMetadata
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    private val debugSession = DebugGameSession(entropy)
    private val setupEditor = SetupEditor()
    private val projector = GameUiProjector(engine)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState = _uiState.asStateFlow()
    private val saveQueue = GameSaveQueue(repository, viewModelScope) { message ->
        _uiState.update { it.copy(diceHint = message) }
    }

    private var preferences = UserPreferences()
    private var currentGame: GameState? = null
    private var savedGame: GameState? = null
    private var autoJob: Job? = null
    private var destroyedJob: Job? = null
    private var moveAnimationJob: Job? = null

    init {
        preferences = preferenceStore.load()
        _uiState.update {
            it.copy(
                soundEnabled = preferences.soundEnabled,
                hapticsEnabled = preferences.hapticsEnabled,
                volume = preferences.volume,
            )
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
        _uiState.update { it.copy(setup = setupEditor.setPlayerCount(it.setup, count)) }
    }

    fun updateSettings(transform: (RuleSettings) -> RuleSettings) {
        _uiState.update { it.copy(setup = setupEditor.updateSettings(it.setup, transform)) }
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
                players = seated.map { PlayerConfig(it.color.displayName(), it.color) },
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
        saveQueue.delete()
        _uiState.update { it.copy(resumePrompt = null) }
    }

    fun rollDice(features: GestureFeatures) {
        val state = currentGame ?: return
        if (_uiState.value.moveTrail != null) return
        cancelAutoApply()
        if (!projector.canRoll(state)) {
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
            is Transition.Applied -> {
                showDestroyed(DestroyedValueDetector.detect(state, transition.state))
                updateGame(transition.state)
            }
        }
    }

    fun reportGestureInvalid(message: String) {
        setHint(message)
    }

    fun selectToken(tokenId: Int) {
        val state = currentGame ?: return
        if (_uiState.value.moveTrail != null) return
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
        if (_uiState.value.moveTrail != null) return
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
        moveAnimationJob?.cancel()
        moveAnimationJob = null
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
        if (!projector.canRoll(state)) {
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
        if (state.players.none { it.id == playerId }) return
        applyDebugMutation(debugSession.setActivePlayer(state, playerId))
    }

    fun debugNextPlayer() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.nextPlayer(state))
    }

    fun debugSetPieceProgress(playerId: Int, pieceIndex: Int, progress: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId && it.pieces.any { piece -> piece.index == pieceIndex } }) return
        applyDebugMutation(debugSession.setPieceProgress(state, playerId, pieceIndex, progress))
    }

    fun debugStepPiece(playerId: Int, pieceIndex: Int, delta: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId && it.pieces.any { piece -> piece.index == pieceIndex } }) return
        applyDebugMutation(debugSession.stepPiece(state, playerId, pieceIndex, delta))
    }

    fun debugUpdateSettings(transform: (RuleSettings) -> RuleSettings) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.updateSettings(state, transform))
    }

    fun debugAddToken(face: Int) {
        if (face !in 1..6) return
        val state = currentGame ?: return
        applyDebugMutation(debugSession.addToken(state, face))
    }

    fun debugClearTokens() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.clearTokens(state))
    }

    fun debugGrantExtraRoll() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.grantExtraRoll(state))
    }

    fun debugQueueBonus(type: BonusType) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.queueBonus(state, type))
    }

    fun debugClearFrozen() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.clearFrozen(state))
    }

    fun debugSetOpeningAttempts(active: Boolean, attempts: Int) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.setOpeningAttempts(state, active, attempts))
    }

    fun debugResetTurnPhase() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.resetTurnPhase(state))
    }

    fun debugDeclareWinner(playerId: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId }) return
        applyDebugMutation(debugSession.declareWinner(state, playerId))
    }

    private fun applyDebugMutation(mutation: DebugGameSession.Mutation) {
        cancelAutoApply()
        applyDebugState(mutation.state, mutation.message)
    }

    private fun applyDebugState(state: GameState, message: String) {
        moveAnimationJob?.cancel()
        moveAnimationJob = null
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
                canRoll = projector.canRoll(state),
                autoApplyPending = false,
                summary = summary,
                diceHint = null,
                moveTrail = null,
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
        destroyedJob?.cancel()
        moveAnimationJob?.cancel()
        moveAnimationJob = null
        val projection = projector.project(state)
        _uiState.update {
            it.copy(
                destroyedValues = emptyList(),
                destroyedForPlayerId = null,
            )
        }
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = projection.playerSafeState,
                legalActions = projection.legalActions,
                selectedTokenId = null,
                canRoll = projection.canRoll,
                autoApplyPending = false,
                diceHint = null,
                summary = projection.summary,
                debug = DebugUiState(),
                moveTrail = null,
            )
        }
        if (state.phase == GamePhase.PLAYING) maybeAutoApply(state, projection.legalActions)
    }

    private fun updateGame(state: GameState) {
        currentGame = state
        persist(state)
        val projection = projector.project(state)
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = projection.playerSafeState,
                legalActions = projection.legalActions,
                selectedTokenId = it.selectedTokenId?.takeIf { tokenId ->
                    state.turn.tokens.any { token -> token.id == tokenId } &&
                        projection.legalActions.any { action -> action.tokenId == tokenId }
                },
                canRoll = projection.canRoll,
                autoApplyPending = false,
                summary = projection.summary,
                diceHint = null,
            )
        }
        if (state.phase == GamePhase.PLAYING) maybeAutoApply(state, projection.legalActions)
    }

    private fun applyActionInternal(action: LegalAction) {
        val state = currentGame ?: return
        if (moveAnimationJob?.isActive == true) return
        if (_uiState.value.debug.active) {
            commitAction(state, action)
            return
        }
        val path = MovePath.cells(state.activePlayer.color, action.fromProgress, action.toProgress)
        if (path.isEmpty()) {
            commitAction(state, action)
            return
        }
        val trail = MoveTrail(
            playerColor = state.activePlayer.color,
            pieceKeys = action.targetPieceKeys,
            cells = path,
            visibleSteps = 1,
            face = action.face,
        )
        _uiState.update {
            it.copy(
                moveTrail = trail,
                canRoll = false,
                autoApplyPending = false,
                selectedTokenId = null,
            )
        }
        moveAnimationJob = viewModelScope.launch {
            for (index in path.indices) {
                if (currentGame != state) return@launch
                _uiState.update {
                    it.copy(moveTrail = it.moveTrail?.copy(visibleSteps = index + 1))
                }
                delay(if (path.size == 1) 90 else 140)
            }
            if (currentGame != state) return@launch
            _uiState.update { it.copy(moveTrail = null) }
            commitAction(state, action)
            moveAnimationJob = null
        }
    }

    private fun commitAction(state: GameState, action: LegalAction) {
        when (val transition = engine.applyAction(state, action)) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> {
                showDestroyed(DestroyedValueDetector.detect(state, transition.state, action.tokenId))
                updateGame(transition.state)
            }
        }
    }

    private fun maybeAutoApply(state: GameState, actions: List<LegalAction>) {
        if (_uiState.value.debug.active) return
        if (_uiState.value.moveTrail != null) return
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

    private fun showDestroyed(values: DestroyedDiceValues?) {
        if (values == null) return
        destroyedJob?.cancel()
        _uiState.update {
            it.copy(
                destroyedValues = values.faces,
                destroyedForPlayerId = values.playerId,
            )
        }
        destroyedJob = viewModelScope.launch {
            delay(3_500)
            _uiState.update { it.copy(destroyedValues = emptyList(), destroyedForPlayerId = null) }
        }
    }

    private fun persist(state: GameState) {
        if (_uiState.value.debug.active) return
        saveQueue.save(state)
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
        destroyedJob?.cancel()
        moveAnimationJob?.cancel()
        saveQueue.close()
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
