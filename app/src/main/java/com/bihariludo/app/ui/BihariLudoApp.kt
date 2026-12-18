package com.bihariludo.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bihariludo.app.BuildConfig
import com.bihariludo.app.ui.debug.DebugMenu
import com.bihariludo.app.ui.game.GameScreen
import com.bihariludo.app.ui.setup.SetupScreen
import com.bihariludo.app.ui.summary.SummaryScreen
import com.bihariludo.app.ui.theme.BihariLudoTheme

@Composable
fun BihariLudoApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BihariLudoTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                when (state.screen) {
                    AppScreen.SETUP -> SetupScreen(
                        state = state,
                        onPlayerCountChange = viewModel::setPlayerCount,
                        onPlayerNameChange = viewModel::setPlayerName,
                        onPlayerColorChange = viewModel::setPlayerColor,
                        onSettingsChange = viewModel::updateSettings,
                        onSoundChange = viewModel::setSoundEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onVolumeChange = viewModel::setVolume,
                        onStart = viewModel::startGame,
                    )
                    AppScreen.GAME -> GameScreen(
                        state = state,
                        onRoll = viewModel::rollDice,
                        onInvalidGesture = viewModel::reportGestureInvalid,
                        onTokenSelected = viewModel::selectToken,
                        onPieceTapped = viewModel::onPieceTapped,
                        onShowRules = { viewModel.showRules(true) },
                        onLeave = viewModel::leaveGame,
                        onDebug = viewModel::openDebugMenu,
                    )
                    AppScreen.SUMMARY -> {
                        val summary = state.summary
                        if (summary != null) {
                            SummaryScreen(summary = summary, onNewGame = viewModel::newGameFromSummary)
                        }
                    }
                }

                if (state.showRules) {
                    RulesAndSettingsDialog(
                        state = state,
                        onDismiss = { viewModel.showRules(false) },
                        onSoundChange = viewModel::setSoundEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onVolumeChange = viewModel::setVolume,
                    )
                }

                if (state.screen == AppScreen.SETUP) {
                    state.resumePrompt?.let { prompt ->
                        ResumeDialog(
                            prompt = prompt,
                            onResume = viewModel::resumeSavedGame,
                            onDiscard = viewModel::discardSavedGame,
                        )
                    }
                }

                if (BuildConfig.DEBUG && state.debug.menuOpen) {
                    DebugMenu(state = state, viewModel = viewModel)
                }
            }
        }
    }
}
