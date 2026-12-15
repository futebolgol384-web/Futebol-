package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.VnxAudioEngine
import com.example.engine.SoundCue
import com.example.ui.match.MatchScreen
import com.example.ui.menus.*
import com.example.ui.theme.VnxSoccerTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.VnxViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            VnxSoccerTheme {
                VnxSoccerRootApp()
            }
        }
    }
}

@Composable
fun VnxSoccerRootApp(viewModel: VnxViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val audioEngine = remember { VnxAudioEngine(context) }

    DisposableEffect(audioEngine) {
        onDispose {
            audioEngine.release()
        }
    }

    LaunchedEffect(uiState.matchSettings) {
        audioEngine.applySettings(uiState.matchSettings)
    }

    LaunchedEffect(uiState.screen, uiState.activeController, uiState.matchSettings.musicEnabled) {
        val controller = uiState.activeController
        if (uiState.screen == AppScreen.IN_MATCH && controller != null) {
            audioEngine.playMatchAmbience(controller.pitchConfig)
        } else {
            audioEngine.playMenuMusic()
        }
    }

    when (uiState.screen) {
        AppScreen.MAIN_MENU -> {
            MainMenuScreen(
                playerCareer = uiState.playerCareer,
                managerCareer = uiState.managerCareer,
                soundEnabled = uiState.matchSettings.soundEnabled || uiState.matchSettings.musicEnabled,
                goldTrophies = uiState.goldTrophies,
                silverTrophies = uiState.silverTrophies,
                bronzeTrophies = uiState.bronzeTrophies,
                onToggleSound = {
                    val currentlyOn = uiState.matchSettings.soundEnabled || uiState.matchSettings.musicEnabled
                    val next = !currentlyOn
                    viewModel.updateMatchSettings(
                        uiState.matchSettings.copy(soundEnabled = next, musicEnabled = next)
                    )
                },
                onNavigate = { screen ->
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.navigateTo(screen)
                },
                onOpenQuickSetup = { mode ->
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.openQuickMatchSetup(mode)
                },
                onStartTraining = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startTrainingMode()
                },
                onStartBeach = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startBeachQuickMatch()
                },
                onStartStreet = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startStreetQuickMatch()
                },
                onStartShootout = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startShootoutQuickMatch()
                },
                onStartGoldenGoal = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startGoldenGoalQuickMatch()
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.QUICK_MATCH_SETUP -> {
            QuickMatchSetupScreen(
                clubs = uiState.clubs,
                initialMode = uiState.preselectedQuickMode,
                onBack = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.navigateTo(AppScreen.MAIN_MENU)
                },
                onKickoff = { home, away, hAway, aAway, stadium, form, ment, tactics, ko, pitchConfig ->
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.startQuickMatch(home, away, hAway, aAway, stadium, form, ment, tactics, ko, pitchConfig)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.TOURNAMENTS -> {
            TournamentsScreen(
                clubs = uiState.clubs,
                activeCup = uiState.activeCup,
                activeLeague = uiState.activeLeague,
                onStartCup = viewModel::startCupTournament,
                onPlayNextCupMatch = viewModel::playCupNextMatch,
                onStartLeague = viewModel::startLeagueSeason,
                onPlayLeagueNextMatch = viewModel::playLeagueNextMatch,
                onSimulateLeagueRound = viewModel::simulateLeagueRound,
                onBack = {
                    audioEngine.playCue(SoundCue.CLICK)
                    viewModel.navigateTo(AppScreen.MAIN_MENU)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.PLAYER_CAREER -> {
            PlayerCareerScreen(
                career = uiState.playerCareer,
                clubs = uiState.clubs,
                onCreateCareer = viewModel::createPlayerCareer,
                onSetTrainingFocus = viewModel::setPlayerTrainingFocus,
                onTrain = viewModel::trainPlayer,
                onPlayMatch = viewModel::playPlayerCareerMatch,
                onSimulateRound = viewModel::simulatePlayerCareerRound,
                onAcceptOffer = viewModel::acceptPlayerOffer,
                onResetCareer = viewModel::resetPlayerCareer,
                onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.MANAGER_CAREER -> {
            ManagerCareerScreen(
                career = uiState.managerCareer,
                clubs = uiState.clubs,
                onCreateCareer = viewModel::createManagerCareer,
                onUpdateTactics = viewModel::updateManagerClubTactics,
                onBuyPlayer = viewModel::buyPlayerInManagerCareer,
                onLoanPlayer = viewModel::loanPlayerInManagerCareer,
                onNegotiateContract = viewModel::negotiatePlayerContract,
                onSellPlayer = viewModel::sellPlayerInManagerCareer,
                onPromoteYouth = viewModel::promoteYouthProspect,
                onPlayMatch = viewModel::playManagerCareerMatch,
                onSimulateRound = viewModel::simulateManagerCareerRound,
                onAcceptJobOffer = viewModel::acceptManagerJobOffer,
                onResetCareer = viewModel::resetManagerCareer,
                onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.SETTINGS -> {
            SettingsScreen(
                controlSettings = uiState.controlSettings,
                matchSettings = uiState.matchSettings,
                onUpdateControls = viewModel::updateControlSettings,
                onUpdateMatch = viewModel::updateMatchSettings,
                onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                modifier = Modifier.fillMaxSize()
            )
        }
        AppScreen.IN_MATCH -> {
            val controller = uiState.activeController
            if (controller != null) {
                MatchScreen(
                    controller = controller,
                    controlSettings = uiState.controlSettings,
                    showMinimap = uiState.matchSettings.showMinimap,
                    audioEngine = audioEngine,
                    onExitMatch = viewModel::onExitMatch,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                viewModel.navigateTo(AppScreen.MAIN_MENU)
            }
        }
    }
}
