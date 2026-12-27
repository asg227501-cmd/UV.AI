package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.UvApplication
import com.example.data.AppLogEntity
import com.example.data.AppNotificationItem
import com.example.data.AppSettings
import com.example.data.CharacterId
import com.example.data.ChatMessageEntity
import com.example.data.ChatRole
import com.example.data.EmotionMode
import com.example.data.MemoryFactEntity
import com.example.data.OrbState
import com.example.data.ScheduledMessageEntity
import com.example.live.AudioIoManager
import com.example.live.GeminiLiveClient
import com.example.live.LiveEvent
import com.example.services.WakeWordForegroundService
import com.example.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val orbState: OrbState = OrbState.IDLE,
    val isSessionActive: Boolean = false,
    val isMuted: Boolean = false,
    val micLevel: Float = 0f,
    val speakerLevel: Float = 0f,
    val statusBanner: String = "Ready — tap the orb to start",
    val isStatusError: Boolean = false,
    val updateState: UpdateCheckResult = UpdateCheckResult.Idle,
    val textInput: String = ""
)

class UvViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as UvApplication
    private val container = app.container
    private val repo = container.repository
    private val prefs = container.prefs
    private val toolExecutor = container.toolExecutor
    private val alarmManager = container.alarmManager
    private val updateChecker = container.updateChecker

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = prefs.settings
    val chatMessages: StateFlow<List<ChatMessageEntity>> = repo.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val memories: StateFlow<List<MemoryFactEntity>> = repo.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val scheduledMessages: StateFlow<List<ScheduledMessageEntity>> = repo.scheduledMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val logs: StateFlow<List<AppLogEntity>> = repo.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notifications: StateFlow<List<AppNotificationItem>> = repo.notifications
    val isWakeServiceRunning: StateFlow<Boolean> = WakeWordForegroundService.isRunning

    // Track streaming transcript message IDs so tokens append smoothly into one bubble
    private var currentInputMsgId: Long? = null
    private val currentInputBuffer = StringBuilder()
    private var currentOutputMsgId: Long? = null
    private val currentOutputBuffer = StringBuilder()
    private var pendingReconnectAfterSwitch = false

    private val liveClient = GeminiLiveClient(
        httpClient = container.httpClient,
        repository = repo,
        onEvent = ::handleLiveEvent
    )

    private val audioIo = AudioIoManager(
        onMicChunk = { chunk -> liveClient.sendAudioChunk(chunk) },
        onMicLevel = { level -> _uiState.update { it.copy(micLevel = level) } },
        onSpeakerLevel = { level -> _uiState.update { it.copy(speakerLevel = level) } },
        onSpeakingStateChanged = { speaking ->
            _uiState.update { state ->
                if (!state.isSessionActive) state
                else state.copy(
                    orbState = if (speaking) OrbState.SPEAKING else OrbState.LISTENING
                )
            }
        }
    )

    init {
        toolExecutor.onCharacterSwitchRequested = { target ->
            viewModelScope.launch {
                val name = settings.value.characters[target]?.name ?: target.defaultName
                repo.postNotification("Character switched", "Now talking to $name")
                _uiState.update { it.copy(statusBanner = "Switched to $name") }
                // Reconnect seamlessly after tool response finishes so Gemini switches voice & persona
                pendingReconnectAfterSwitch = true
            }
        }
        toolExecutor.onEmotionSwitchRequested = { mode ->
            viewModelScope.launch {
                repo.postNotification("Emotion changed", "${mode.label} (${mode.gujaratiLabel})")
                _uiState.update { it.copy(statusBanner = "Mood: ${mode.label} • ${mode.gujaratiLabel}") }
            }
        }
    }

    fun onTextInputChanged(text: String) {
        _uiState.update { it.copy(textInput = text) }
    }

    fun toggleSession() {
        if (_uiState.value.isSessionActive || _uiState.value.orbState == OrbState.CONNECTING) {
            stopSession()
        } else {
            startSession()
        }
    }

    fun startSession() {
        val apiKey = prefs.getApiKey()
        if (apiKey.isBlank()) {
            _uiState.update {
                it.copy(
                    orbState = OrbState.IDLE,
                    isSessionActive = false,
                    statusBanner = "Add your Gemini API key in Settings to connect",
                    isStatusError = true
                )
            }
            repo.postNotification("API key needed", "Open Settings and save your Gemini API key.")
            return
        }

        // Pause Wake Word service so it releases the microphone cleanly
        notifyWakeWordService(WakeWordForegroundService.ACTION_PAUSE)

        resetTurnBuffers()
        _uiState.update {
            it.copy(
                orbState = OrbState.CONNECTING,
                isSessionActive = false,
                statusBanner = "Connecting to ${settings.value.activeCharacter.name}…",
                isStatusError = false
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            val savedMemories = repo.getAllMemories()
            liveClient.connect(apiKey, settings.value, savedMemories)
        }
    }

    fun stopSession() {
        pendingReconnectAfterSwitch = false
        audioIo.stopAll()
        liveClient.disconnect()
        resetTurnBuffers()
        _uiState.update {
            it.copy(
                orbState = OrbState.IDLE,
                isSessionActive = false,
                micLevel = 0f,
                speakerLevel = 0f,
                statusBanner = "Session stopped",
                isStatusError = false
            )
        }
        if (settings.value.wakeWordEnabled) {
            notifyWakeWordService(WakeWordForegroundService.ACTION_RESUME)
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audioIo.setMuted(next)
        _uiState.update {
            it.copy(
                isMuted = next,
                statusBanner = if (next) "Microphone muted" else if (it.isSessionActive) "Listening…" else "Mic unmuted"
            )
        }
    }

    fun sendTypedMessage() {
        val text = _uiState.value.textInput.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(textInput = "") }

        viewModelScope.launch {
            val userLabel = settings.value.userName.ifBlank { "You" }
            repo.addChatMessage(ChatRole.USER, userLabel, text)

            // Allow quick local character switch by typing if disconnected
            if (!_uiState.value.isSessionActive) {
                val apiKey = prefs.getApiKey()
                if (apiKey.isBlank()) {
                    _uiState.update {
                        it.copy(
                            statusBanner = "Add your Gemini API key in Settings to reply live",
                            isStatusError = true
                        )
                    }
                    return@launch
                }
                startSession()
                pendingTypedText = text
            } else {
                liveClient.sendTextMessage(text)
            }
        }
    }

    private var pendingTypedText: String? = null

    fun selectCharacter(characterId: CharacterId) {
        val current = settings.value.activeCharacterId
        prefs.setActiveCharacter(characterId)
        val profile = settings.value.characters[characterId]
        val charName = profile?.name ?: characterId.defaultName
        repo.log("INFO", "Character", "Selected $charName (${profile?.voice})")
        _uiState.update {
            it.copy(
                statusBanner = "Switched to $charName • ${profile?.voice ?: ""}",
                isStatusError = false
            )
        }
        if (current != characterId && _uiState.value.isSessionActive) {
            stopSession()
            startSession()
        }
    }

    fun selectEmotion(emotion: EmotionMode) {
        val current = settings.value.emotionMode
        prefs.setEmotionMode(emotion)
        repo.log("INFO", "Emotion", "Emotion set to ${emotion.label} (${emotion.gujaratiLabel})")
        _uiState.update {
            it.copy(
                statusBanner = "Mood: ${emotion.label} • ${emotion.gujaratiLabel}",
                isStatusError = false
            )
        }
        if (current != emotion && _uiState.value.isSessionActive) {
            // Inform active Gemini Live session immediately without dropping audio
            liveClient.sendTextMessage(
                "[System emotion switch: Immediately switch to ${emotion.label} (${emotion.gujaratiLabel}) mode. ${emotion.systemBehavior}]"
            )
        }
    }

    fun handleWakeIntent(characterName: String?, autoStart: Boolean) {
        if (!characterName.isNullOrBlank()) {
            CharacterId.fromNameOrId(characterName)?.let { prefs.setActiveCharacter(it) }
        }
        if (autoStart && !_uiState.value.isSessionActive) {
            startSession()
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            resetTurnBuffers()
            repo.clearChat()
            _uiState.update { it.copy(statusBanner = "Chat cleared", isStatusError = false) }
        }
    }

    fun saveApiKey(key: String) {
        prefs.saveApiKey(key)
        repo.log("INFO", "Security", if (key.isBlank()) "Gemini API key cleared" else "Gemini API key encrypted & saved via Android Keystore")
        _uiState.update {
            it.copy(
                statusBanner = if (key.isBlank()) "API key removed" else "API key saved encrypted",
                isStatusError = false
            )
        }
    }

    fun updateAssistantName(name: String) = prefs.setAssistantName(name)
    fun updateUserName(name: String) = prefs.setUserName(name)
    fun updateGeminiModel(model: String) = prefs.setGeminiModel(model)
    fun updateGithubRepo(repoSlug: String) = prefs.setGithubRepo(repoSlug)
    fun updatePreferredLanguage(lang: String) = prefs.setPreferredLanguage(lang)

    fun updateCharacter(id: CharacterId, name: String? = null, voice: String? = null, accentHex: Long? = null) {
        prefs.updateCharacter(id, name = name, voice = voice, accentHex = accentHex)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.setWakeWordEnabled(enabled)
        val intent = Intent(app, WakeWordForegroundService::class.java)
        if (enabled) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    app.startForegroundService(intent)
                } else {
                    app.startService(intent)
                }
                _uiState.update { it.copy(statusBanner = "Wake Up Mode active (UV / Radha / Keshvi)", isStatusError = false) }
            } catch (e: Exception) {
                prefs.setWakeWordEnabled(false)
                _uiState.update { it.copy(statusBanner = "Could not start Wake Up Mode: ${e.message}", isStatusError = true) }
            }
        } else {
            app.stopService(intent)
            _uiState.update { it.copy(statusBanner = "Wake Up Mode stopped", isStatusError = false) }
        }
    }

    private fun notifyWakeWordService(action: String) {
        if (!WakeWordForegroundService.isRunning.value) return
        try {
            val intent = Intent(app, WakeWordForegroundService::class.java).apply {
                this.action = action
            }
            app.startService(intent)
        } catch (_: Exception) {
        }
    }

    // Memories
    fun addMemory(key: String, value: String) {
        if (key.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            repo.rememberFact(key, value)
            repo.log("INFO", "Memory", "Saved fact '$key'")
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            repo.deleteMemoryById(id)
        }
    }

    // Scheduled Messages
    fun cancelScheduledMessage(id: Long) {
        viewModelScope.launch {
            alarmManager.cancel(id)
            repo.updateScheduledStatus(id, "CANCELLED")
        }
    }

    fun deleteScheduledMessage(id: Long) {
        viewModelScope.launch {
            alarmManager.cancel(id)
            repo.deleteScheduledMessage(id)
        }
    }

    // Notifications & Logs
    fun markAllNotificationsRead() = repo.markAllNotificationsRead()
    fun clearNotifications() = repo.clearNotifications()
    fun clearLogs() {
        viewModelScope.launch { repo.clearLogs() }
    }

    // GitHub Release Update Check with Signature Verification
    fun getCurrentVersionName(): String = updateChecker.getCurrentVersionName()

    fun checkForUpdates() {
        val repoSlug = settings.value.githubRepo
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateCheckResult.Checking) }
            val result = updateChecker.checkLatestRelease(repoSlug)
            _uiState.update { it.copy(updateState = result) }
        }
    }

    fun downloadAndVerifyUpdate(apkUrl: String, latestVersion: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateCheckResult.Downloading(0)) }
            val result = updateChecker.downloadAndVerifyApk(
                apkUrl = apkUrl,
                latestVersion = latestVersion,
                onProgress = { pct ->
                    _uiState.update { it.copy(updateState = UpdateCheckResult.Downloading(pct)) }
                }
            )
            _uiState.update { it.copy(updateState = result) }
        }
    }

    fun installVerifiedUpdate() {
        val ready = _uiState.value.updateState as? UpdateCheckResult.VerifiedAndReady ?: return
        val res = updateChecker.launchInstaller(ready.apkFile)
        if (res.isFailure) {
            _uiState.update {
                it.copy(updateState = UpdateCheckResult.Error(res.exceptionOrNull()?.message ?: "Install failed"))
            }
        }
    }

    fun resetUpdateState() {
        _uiState.update { it.copy(updateState = UpdateCheckResult.Idle) }
    }

    private fun handleLiveEvent(event: LiveEvent) {
        viewModelScope.launch {
            when (event) {
                is LiveEvent.Connecting -> {
                    _uiState.update {
                        it.copy(
                            orbState = OrbState.CONNECTING,
                            statusBanner = "Connecting to Gemini Live…",
                            isStatusError = false
                        )
                    }
                }
                is LiveEvent.Connected -> {
                    audioIo.startPlayback()
                    val micResult = audioIo.startCapture()
                    val activeName = settings.value.activeCharacter.name
                    val banner = if (micResult.isSuccess) {
                        "$activeName live • ${settings.value.emotionMode.gujaratiLabel} • ગુજરાતી / English"
                    } else {
                        "Connected (text only — grant Microphone permission for voice)"
                    }
                    _uiState.update {
                        it.copy(
                            orbState = OrbState.LISTENING,
                            isSessionActive = true,
                            statusBanner = banner,
                            isStatusError = micResult.isFailure
                        )
                    }
                    pendingTypedText?.let { queued ->
                        pendingTypedText = null
                        liveClient.sendTextMessage(queued)
                    }
                }
                is LiveEvent.Disconnected -> {
                    audioIo.stopAll()
                    resetTurnBuffers()
                    _uiState.update {
                        it.copy(
                            orbState = OrbState.IDLE,
                            isSessionActive = false,
                            micLevel = 0f,
                            speakerLevel = 0f,
                            statusBanner = event.reason ?: "Disconnected",
                            isStatusError = false
                        )
                    }
                    if (settings.value.wakeWordEnabled) {
                        notifyWakeWordService(WakeWordForegroundService.ACTION_RESUME)
                    }
                }
                is LiveEvent.Error -> {
                    audioIo.stopAll()
                    resetTurnBuffers()
                    _uiState.update {
                        it.copy(
                            orbState = OrbState.IDLE,
                            isSessionActive = false,
                            micLevel = 0f,
                            speakerLevel = 0f,
                            statusBanner = event.message,
                            isStatusError = true
                        )
                    }
                    repo.postNotification("Connection error", event.message)
                }
                is LiveEvent.AudioOutput -> {
                    audioIo.enqueueAudio(event.pcm24k)
                }
                is LiveEvent.Interrupted -> {
                    audioIo.interruptPlayback()
                    currentOutputMsgId = null
                    currentOutputBuffer.clear()
                    _uiState.update { it.copy(orbState = OrbState.LISTENING) }
                }
                is LiveEvent.InputTranscript -> {
                    currentInputBuffer.append(event.text)
                    val combined = currentInputBuffer.toString().trim()
                    if (combined.isNotEmpty()) {
                        val userLabel = settings.value.userName.ifBlank { "You" }
                        val id = currentInputMsgId
                        if (id == null) {
                            currentInputMsgId = repo.addChatMessage(ChatRole.USER, userLabel, combined)
                        } else {
                            repo.updateChatMessage(id, combined)
                        }
                    }
                }
                is LiveEvent.OutputTranscript -> {
                    currentOutputBuffer.append(event.text)
                    val combined = currentOutputBuffer.toString().trim()
                    if (combined.isNotEmpty()) {
                        val speaker = settings.value.activeCharacter.name
                        val id = currentOutputMsgId
                        if (id == null) {
                            currentOutputMsgId = repo.addChatMessage(ChatRole.ASSISTANT, speaker, combined)
                        } else {
                            repo.updateChatMessage(id, combined)
                        }
                    }
                }
                is LiveEvent.TurnComplete -> {
                    resetTurnBuffers()
                    if (pendingReconnectAfterSwitch && _uiState.value.isSessionActive) {
                        pendingReconnectAfterSwitch = false
                        stopSession()
                        startSession()
                    }
                }
                is LiveEvent.ToolCallRequest -> {
                    val result = toolExecutor.execute(event.name, event.args)
                    val statusTag = result.optString("status", "ok").uppercase()
                    val summary = when (event.name) {
                        "get_current_time_and_date" -> "${result.optString("time")} • ${result.optString("date")}"
                        "get_battery_level" -> "Battery ${result.optInt("percentage")}% ${if (result.optBoolean("is_charging")) "(charging)" else ""}"
                        "set_torch" -> result.optString("message", result.optString("error"))
                        "get_weather" -> if (result.optBoolean("confirmed")) "${result.optDouble("temperature_c")}°C, ${result.optString("condition")}" else result.optString("error")
                        "get_latest_news" -> "Fetched ${result.optInt("count")} headlines"
                        else -> result.optString("message").ifBlank { result.optString("error").ifBlank { statusTag } }
                    }
                    repo.addChatMessage(ChatRole.TOOL, event.name, "[$statusTag] $summary")
                    liveClient.sendToolResponse(event.id, event.name, result)
                }
            }
        }
    }

    private fun resetTurnBuffers() {
        currentInputMsgId = null
        currentInputBuffer.clear()
        currentOutputMsgId = null
        currentOutputBuffer.clear()
    }

    override fun onCleared() {
        audioIo.stopAll()
        liveClient.disconnect()
        super.onCleared()
    }
}
