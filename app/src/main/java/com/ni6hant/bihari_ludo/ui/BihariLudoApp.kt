package com.ni6hant.bihari_ludo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ni6hant.bihari_ludo.BuildConfig
import com.ni6hant.bihari_ludo.ui.debug.DebugMenu
import com.ni6hant.bihari_ludo.ui.game.GameBackground
import com.ni6hant.bihari_ludo.ui.game.GameScreen
import com.ni6hant.bihari_ludo.ui.setup.SetupScreen
import com.ni6hant.bihari_ludo.ui.summary.SummaryScreen
import com.ni6hant.bihari_ludo.ui.theme.BihariLudoTheme

@Composable
fun BihariLudoApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BihariLudoTheme {
        val background = GameBackground.fromId(state.background)
        Box(Modifier.fillMaxSize()) {
            // The chosen table photo fills the open space behind everything,
            // dimmed so board, gottis and text keep their contrast.
            background.resId?.let { resId ->
                Image(
                    painter = painterResource(resId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)))
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (background.resId != null) Color.Transparent else MaterialTheme.colorScheme.background,
            ) {
                Box(Modifier.fillMaxSize()) {
                    when (state.screen) {
                        AppScreen.SETUP -> SetupScreen(
                            state = state,
                            onPlayerCountChange = viewModel::setPlayerCount,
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
                            onValueDropped = viewModel::onValueDropped,
                            onPieceTapped = viewModel::onPieceTapped,
                            onShowRules = { viewModel.showRules(true) },
                            onLeave = viewModel::leaveGame,
                            onSettings = { viewModel.showSettings(true) },
                            onDebug = viewModel::openDebugMenu,
                        )
                        AppScreen.SUMMARY -> {
                            val summary = state.summary
                            if (summary != null) {
                                SummaryScreen(
                                    summary = summary,
                                    onNewGame = viewModel::newGameFromSummary,
                                    soundEnabled = state.soundEnabled,
                                    volume = state.volume,
                                )
                            }
                        }
                    }

                    if (state.showSettings) {
                        GameSettingsDialog(
                            state = state,
                            onDismiss = { viewModel.showSettings(false) },
                            onVolumeChange = viewModel::setVolume,
                            onHapticsChange = viewModel::setHapticsEnabled,
                            onBackgroundChange = viewModel::setBackground,
                        )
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
}
