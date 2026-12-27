package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.services.WakeWordForegroundService
import com.example.ui.UvViewModel
import com.example.ui.screens.LogsViewerScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.SchedulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.UvAiTheme

class MainActivity : ComponentActivity() {

    private val viewModel: UvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWakeIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
            val memories by viewModel.memories.collectAsStateWithLifecycle()
            val schedules by viewModel.scheduledMessages.collectAsStateWithLifecycle()
            val logs by viewModel.logs.collectAsStateWithLifecycle()
            val notifications by viewModel.notifications.collectAsStateWithLifecycle()
            val isWakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()

            val active = settings.activeCharacter

            val micPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) {
                viewModel.toggleSession()
            }

            UvAiTheme(
                accentColor = active.accentColor,
                secondaryAccent = active.secondaryColor
            ) {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MAIN
                ) {
                    composable(ROUTE_MAIN) {
                        MainScreen(
                            uiState = uiState,
                            settings = settings,
                            messages = messages,
                            notifications = notifications,
                            isWakeWordRunning = isWakeRunning,
                            onSelectCharacter = viewModel::selectCharacter,
                            onSelectEmotion = viewModel::selectEmotion,
                            onToggleSession = {
                                if (!uiState.isSessionActive &&
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.RECORD_AUDIO
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.toggleSession()
                                }
                            },
                            onToggleMute = viewModel::toggleMute,
                            onTextChanged = viewModel::onTextInputChanged,
                            onSendText = viewModel::sendTypedMessage,
                            onClearChat = viewModel::clearChat,
                            onMarkNotificationsRead = viewModel::markAllNotificationsRead,
                            onClearNotifications = viewModel::clearNotifications,
                            onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            memoriesCount = memories.size,
                            scheduledCount = schedules.count { it.status == "SCHEDULED" },
                            logsCount = logs.size,
                            isWakeRunning = isWakeRunning,
                            currentVersion = viewModel.getCurrentVersionName(),
                            updateState = uiState.updateState,
                            onBack = { navController.popBackStack() },
                            onSaveApiKey = viewModel::saveApiKey,
                            onUpdateAssistantName = viewModel::updateAssistantName,
                            onUpdateUserName = viewModel::updateUserName,
                            onUpdateModel = viewModel::updateGeminiModel,
                            onUpdateLanguage = viewModel::updatePreferredLanguage,
                            onSelectEmotion = viewModel::selectEmotion,
                            onUpdateCharacter = viewModel::updateCharacter,
                            onToggleWakeWord = viewModel::setWakeWordEnabled,
                            onUpdateGithubRepo = viewModel::updateGithubRepo,
                            onCheckUpdates = viewModel::checkForUpdates,
                            onDownloadVerifyUpdate = viewModel::downloadAndVerifyUpdate,
                            onInstallUpdate = viewModel::installVerifiedUpdate,
                            onOpenMemories = { navController.navigate(ROUTE_MEMORIES) },
                            onOpenSchedules = { navController.navigate(ROUTE_SCHEDULES) },
                            onOpenLogs = { navController.navigate(ROUTE_LOGS) }
                        )
                    }

                    composable(ROUTE_MEMORIES) {
                        MemoriesScreen(
                            memories = memories,
                            onBack = { navController.popBackStack() },
                            onAddMemory = viewModel::addMemory,
                            onDeleteMemory = viewModel::deleteMemory
                        )
                    }

                    composable(ROUTE_SCHEDULES) {
                        SchedulesScreen(
                            schedules = schedules,
                            onBack = { navController.popBackStack() },
                            onCancelSchedule = viewModel::cancelScheduledMessage,
                            onDeleteSchedule = viewModel::deleteScheduledMessage
                        )
                    }

                    composable(ROUTE_LOGS) {
                        LogsViewerScreen(
                            logs = logs,
                            onBack = { navController.popBackStack() },
                            onClearLogs = viewModel::clearLogs
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent == null) return
        val autoStart = intent.getBooleanExtra(WakeWordForegroundService.EXTRA_AUTO_START_LIVE, false)
        val charName = intent.getStringExtra(WakeWordForegroundService.EXTRA_WAKE_CHARACTER)
        if (autoStart || !charName.isNullOrBlank()) {
            viewModel.handleWakeIntent(charName, autoStart)
            intent.removeExtra(WakeWordForegroundService.EXTRA_AUTO_START_LIVE)
            intent.removeExtra(WakeWordForegroundService.EXTRA_WAKE_CHARACTER)
        }
    }

    companion object {
        const val ROUTE_MAIN = "main"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_MEMORIES = "memories"
        const val ROUTE_SCHEDULES = "schedules"
        const val ROUTE_LOGS = "logs"
    }
}
