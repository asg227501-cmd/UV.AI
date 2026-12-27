package com.example.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AppSettings
import com.example.data.AvailableGeminiModels
import com.example.data.AvailableGeminiVoices
import com.example.data.AvailableLanguages
import com.example.data.CharacterId
import com.example.data.EmotionMode
import com.example.data.GujaratiDictionary
import com.example.services.UvAccessibilityService
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AccentColorOptions
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHighest
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBackground
import com.example.update.UpdateCheckResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    memoriesCount: Int,
    scheduledCount: Int,
    logsCount: Int,
    isWakeRunning: Boolean,
    currentVersion: String,
    updateState: UpdateCheckResult,
    onBack: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onUpdateAssistantName: (String) -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateModel: (String) -> Unit,
    onUpdateLanguage: (String) -> Unit,
    onSelectEmotion: (EmotionMode) -> Unit,
    onUpdateCharacter: (CharacterId, String?, String?, Long?) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onUpdateGithubRepo: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadVerifyUpdate: (String, String) -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenLogs: () -> Unit
) {
    val context = LocalContext.current
    val accent = settings.activeCharacter.accentColor

    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var assistantNameDraft by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var userNameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    var repoDraft by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }
    var modelDraft by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var permRefreshKey by remember { mutableIntStateOf(0) }

    val multiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permRefreshKey++
    }

    val audioPermForWake = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        permRefreshKey++
        if (granted[Manifest.permission.RECORD_AUDIO] == true) {
            onToggleWakeWord(true)
        }
    }

    LiquidGlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Gemini API Key (Encrypted)
                item {
                    SettingsSectionCard(title = "Gemini Live API Key", icon = Icons.Rounded.Key, accent = accent) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (settings.hasApiKey) StatusSuccess else StatusWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (settings.hasApiKey) {
                                    "Key stored encrypted (Android Keystore AES-256-GCM)"
                                } else {
                                    "No key saved yet — enter your Gemini API key below"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (settings.hasApiKey) StatusSuccess else StatusWarning
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            placeholder = {
                                Text(if (settings.hasApiKey) "Enter new key to replace…" else "AIzaSy…")
                            },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            colors = textFieldColors(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (apiKeyDraft.isNotBlank()) {
                                        onSaveApiKey(apiKeyDraft)
                                        apiKeyDraft = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF050810)),
                                modifier = Modifier.testTag("save_api_key_button")
                            ) {
                                Text("Encrypt & Save")
                            }
                            if (settings.hasApiKey) {
                                OutlinedButton(
                                    onClick = { onSaveApiKey("") },
                                    modifier = Modifier.testTag("clear_api_key_button")
                                ) {
                                    Text("Clear Key")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Live Model", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AvailableGeminiModels.forEach { m ->
                                FilterChip(
                                    selected = settings.geminiModel == m,
                                    onClick = {
                                        modelDraft = m
                                        onUpdateModel(m)
                                    },
                                    label = { Text(m.removePrefix("models/"), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // 2. Identity & Profile
                item {
                    SettingsSectionCard(title = "Identity", icon = Icons.Rounded.VerifiedUser, accent = accent) {
                        OutlinedTextField(
                            value = assistantNameDraft,
                            onValueChange = {
                                assistantNameDraft = it
                                onUpdateAssistantName(it)
                            },
                            label = { Text("Assistant Name") },
                            singleLine = true,
                            colors = textFieldColors(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assistant_name_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = userNameDraft,
                            onValueChange = {
                                userNameDraft = it
                                onUpdateUserName(it)
                            },
                            label = { Text("Your Name") },
                            placeholder = { Text("How should UV.ai address you?") },
                            singleLine = true,
                            colors = textFieldColors(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_name_input")
                        )
                    }
                }

                // 2b. Emotion Mood Mode (Angry / Girlfriend / Funny / Normal)
                item {
                    SettingsSectionCard(title = "Emotion Mode (ઇમોશન)", icon = Icons.Rounded.Mood, accent = accent) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EmotionMode.entries.forEach { mode ->
                                val selected = mode == settings.emotionMode
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) Color.White else Color(0x18FFFFFF),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = if (selected) 0.9f else 0.25f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectEmotion(mode) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "${mode.gujaratiLabel} • ${mode.label}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (selected) Color.Black else Color.White
                                            )
                                            Text(
                                                text = mode.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) Color(0xFF3A3A40) else TextSecondary
                                            )
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = Color.Black, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2c. Gujarati Voice Language & Built-in Smart Dictionary
                item {
                    var showDictionary by remember { mutableStateOf(false) }
                    SettingsSectionCard(title = "Gujarati & Languages", icon = Icons.Rounded.Translate, accent = accent) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AvailableLanguages.forEach { lang ->
                                FilterChip(
                                    selected = settings.preferredLanguage == lang,
                                    onClick = { onUpdateLanguage(lang) },
                                    label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${GujaratiDictionary.glossaryEntries.size} Gujarati/Gujlish dictionary phrases loaded",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(onClick = { showDictionary = !showDictionary }) {
                                Text(if (showDictionary) "Hide" else "View")
                            }
                        }
                        if (showDictionary) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GujaratiDictionary.glossaryEntries.forEach { (phrase, meaning) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x16FFFFFF),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(phrase, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            Text(meaning, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Characters (UV.ai, Radha, Keshvi)
                item {
                    SettingsSectionCard(title = "Characters & Voices", icon = Icons.Rounded.CheckCircle, accent = accent) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CharacterId.entries.forEach { id ->
                                val profile = settings.characters[id] ?: return@forEach
                                var charName by remember(profile.name) { mutableStateOf(profile.name) }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = SurfaceHighest,
                                    border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(profile.accentColor)
                                                )
                                                Text(
                                                    text = "${id.defaultName} (${id.genderLabel})",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary
                                                )
                                            }
                                            Text(
                                                text = profile.voice,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = profile.accentColor
                                            )
                                        }
                                        OutlinedTextField(
                                            value = charName,
                                            onValueChange = {
                                                charName = it
                                                onUpdateCharacter(id, it, null, null)
                                            },
                                            label = { Text("Display & Wake Name") },
                                            singleLine = true,
                                            colors = textFieldColors(profile.accentColor),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text("Gemini Voice", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AvailableGeminiVoices.forEach { (voiceName, _) ->
                                                FilterChip(
                                                    selected = profile.voice == voiceName,
                                                    onClick = { onUpdateCharacter(id, null, voiceName, null) },
                                                    label = { Text(voiceName, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                        Text("Accent Color", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            AccentColorOptions.forEach { (hex, label) ->
                                                val swatchColor = Color(hex)
                                                val isPicked = profile.accentHex == hex
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .then(
                                                            if (isPicked) Modifier.border(2.5.dp, Color.White, CircleShape)
                                                            else Modifier
                                                        )
                                                        .clickable(onClickLabel = label) {
                                                            onUpdateCharacter(id, null, null, hex)
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Wake Up Mode
                item {
                    SettingsSectionCard(title = "Wake Up Mode", icon = Icons.Rounded.Security, accent = accent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Listen for UV, Radha, or Keshvi", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (isWakeRunning) "Foreground service running with visible notification"
                                    else "Starts a persistent foreground listener with a notification",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isWakeRunning) StatusSuccess else TextSecondary
                                )
                            }
                            Switch(
                                checked = settings.wakeWordEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        val needed = buildList {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                                add(Manifest.permission.RECORD_AUDIO)
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        if (needed.isNotEmpty()) {
                                            audioPermForWake.launch(needed.toTypedArray())
                                        } else {
                                            onToggleWakeWord(true)
                                        }
                                    } else {
                                        onToggleWakeWord(false)
                                    }
                                },
                                modifier = Modifier.testTag("wake_word_switch")
                            )
                        }
                    }
                }

                // 5. Data & Diagnostics Navigation
                item {
                    SettingsSectionCard(title = "Phone Data & Tools", icon = Icons.Rounded.Memory, accent = accent) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsNavRow(
                                title = "Remembered Facts",
                                subtitle = "$memoriesCount fact(s) stored locally",
                                icon = Icons.Rounded.Memory,
                                accent = accent,
                                onClick = onOpenMemories,
                                testTag = "open_memories_row"
                            )
                            SettingsNavRow(
                                title = "Scheduled WhatsApp Messages",
                                subtitle = "$scheduledCount scheduled record(s)",
                                icon = Icons.Rounded.ScheduleSend,
                                accent = accent,
                                onClick = onOpenSchedules,
                                testTag = "open_schedules_row"
                            )
                            SettingsNavRow(
                                title = "Logs Viewer",
                                subtitle = "$logsCount event log(s)",
                                icon = Icons.Rounded.Terminal,
                                accent = accent,
                                onClick = onOpenLogs,
                                testTag = "open_logs_row"
                            )
                        }
                    }
                }

                // 6. Permissions Status
                item {
                    // Touch permRefreshKey to force re-evaluation after runtime prompts
                    val ignored = permRefreshKey
                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                    val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    } else true
                    val hasA11y = UvAccessibilityService.isServiceEnabled(context)
                    val hasExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        (context.getSystemService(AlarmManager::class.java))?.canScheduleExactAlarms() == true
                    } else true
                    val hasInstallPkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.packageManager.canRequestPackageInstalls()
                    } else true

                    SettingsSectionCard(title = "Permissions Status", icon = Icons.Rounded.Security, accent = accent) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PermissionRow("Microphone", "Live voice & Wake Up Mode", hasMic) {
                                multiPermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                            PermissionRow("Location (GPS)", "Live weather via Open-Meteo", hasLoc) {
                                multiPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }
                            PermissionRow("Contacts", "WhatsApp name lookup", hasContacts) {
                                multiPermLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                            }
                            PermissionRow("Camera (Torch)", "Flashlight control", hasCamera) {
                                multiPermLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            }
                            PermissionRow("Notifications", "Wake mode & scheduled alerts", hasNotif) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    multiPermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                }
                            }
                            PermissionRow("Accessibility Service", "Post-command Send, Call, YouTube & Scroll", hasA11y) {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                            PermissionRow("Exact Alarms", "Scheduled WhatsApp timing", hasExactAlarm) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }
                            }
                            PermissionRow("Install Updates", "Verified GitHub APK updates", hasInstallPkgs) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. In-App Update Check (GitHub Releases + Signature Verification)
                item {
                    SettingsSectionCard(title = "In-App Updates (GitHub)", icon = Icons.Rounded.SystemUpdate, accent = accent) {
                        Text(
                            text = "Installed version: v$currentVersion",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = repoDraft,
                            onValueChange = {
                                repoDraft = it
                                onUpdateGithubRepo(it)
                            },
                            label = { Text("GitHub Repository (owner/repo)") },
                            placeholder = { Text("username/uv-ai-android") },
                            singleLine = true,
                            colors = textFieldColors(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_repo_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onCheckUpdates,
                                enabled = updateState !is UpdateCheckResult.Checking && updateState !is UpdateCheckResult.Downloading,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF050810)),
                                modifier = Modifier.testTag("check_updates_button")
                            ) {
                                Text("Check Releases")
                            }
                            if (updateState is UpdateCheckResult.Checking) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        when (updateState) {
                            is UpdateCheckResult.UpToDate -> {
                                Text(
                                    text = "Up to date (v${updateState.currentVersion})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusSuccess
                                )
                            }
                            is UpdateCheckResult.UpdateAvailable -> {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = SurfaceHighest,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "New version v${updateState.latestVersion} available",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = accent
                                        )
                                        Text(
                                            text = updateState.releaseNotes.take(280),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        Button(
                                            onClick = { onDownloadVerifyUpdate(updateState.apkDownloadUrl, updateState.latestVersion) }
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Download & Verify Signature")
                                        }
                                    }
                                }
                            }
                            is UpdateCheckResult.Downloading -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Downloading APK (${updateState.progress}%)…", style = MaterialTheme.typography.bodySmall)
                                    LinearProgressIndicator(
                                        progress = { updateState.progress / 100f },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = accent
                                    )
                                }
                            }
                            is UpdateCheckResult.VerifiedAndReady -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "SHA-256 signature verified for v${updateState.latestVersion}!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusSuccess
                                    )
                                    Button(onClick = onInstallUpdate) {
                                        Text("Install Verified Update")
                                    }
                                }
                            }
                            is UpdateCheckResult.Error -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                                    Text(updateState.message, style = MaterialTheme.typography.bodySmall, color = StatusError)
                                }
                            }
                            UpdateCheckResult.Idle, UpdateCheckResult.Checking -> {}
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        cornerRadius = 22.dp,
        tintAlpha = 0.10f,
        borderAlpha = 0.30f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
        }
    }
}

@Composable
private fun PermissionRow(
    name: String,
    purpose: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(purpose, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (granted) {
            Text(
                text = "GRANTED",
                style = MaterialTheme.typography.labelSmall,
                color = StatusSuccess,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            TextButton(onClick = onGrant) {
                Text("Enable")
            }
        }
    }
}

@Composable
private fun textFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = OutlineSubtle,
    focusedContainerColor = SurfaceElevated,
    unfocusedContainerColor = SurfaceElevated,
    cursorColor = accent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = accent
)
