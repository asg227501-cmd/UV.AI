package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppNotificationItem
import com.example.data.AppSettings
import com.example.data.CharacterId
import com.example.data.CharacterProfile
import com.example.data.ChatMessageEntity
import com.example.data.ChatRole
import com.example.data.EmotionMode
import com.example.data.OrbState
import com.example.ui.MainUiState
import com.example.ui.components.AnimatedVoiceOrb
import com.example.ui.components.DualAudioLevelMeters
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NotificationsSheet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainScreen(
    uiState: MainUiState,
    settings: AppSettings,
    messages: List<ChatMessageEntity>,
    notifications: List<AppNotificationItem>,
    isWakeWordRunning: Boolean,
    onSelectCharacter: (CharacterId) -> Unit,
    onSelectEmotion: (EmotionMode) -> Unit,
    onToggleSession: () -> Unit,
    onToggleMute: () -> Unit,
    onTextChanged: (String) -> Unit,
    onSendText: () -> Unit,
    onClearChat: () -> Unit,
    onMarkNotificationsRead: () -> Unit,
    onClearNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val activeProfile = settings.activeCharacter
    val unreadCount = remember(notifications) { notifications.count { it.isUnread } }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LiquidGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .align(Alignment.Center)
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Floating iPhone Liquid Glass Top Header
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    strong = true,
                    tintAlpha = 0.10f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = settings.assistantName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                if (isWakeWordRunning) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = Color.White,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Hearing,
                                                contentDescription = "Wake mode active",
                                                tint = Color.Black,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "WAKE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${activeProfile.name} • ${settings.emotionMode.gujaratiLabel} • ગુજરાતી",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.testTag("clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.action_clear_chat),
                                    tint = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    showNotificationsSheet = true
                                    onMarkNotificationsRead()
                                },
                                modifier = Modifier.testTag("notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge(containerColor = Color.White) {
                                                Text(
                                                    text = unreadCount.coerceAtMost(9).toString(),
                                                    color = Color.Black
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = stringResource(R.string.action_notifications),
                                        tint = TextSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.action_settings),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Character Switcher Liquid Glass Capsules
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CharacterId.entries.forEach { id ->
                        val profile = settings.characters[id] ?: return@forEach
                        val isSelected = id == settings.activeCharacterId
                        GlassCharacterPill(
                            profile = profile,
                            selected = isSelected,
                            onClick = { onSelectCharacter(id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("character_pill_${id.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Emotion Mode Selector (Normal / Angry / Girlfriend / Funny)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmotionMode.entries.forEach { mode ->
                        val selected = mode == settings.emotionMode
                        GlassEmotionChip(
                            mode = mode,
                            selected = selected,
                            onClick = { onSelectEmotion(mode) },
                            modifier = Modifier.testTag("emotion_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                // Pure Monochrome Liquid Glass Voice Orb
                AnimatedVoiceOrb(
                    orbState = uiState.orbState,
                    emotionMode = settings.emotionMode,
                    micLevel = uiState.micLevel,
                    speakerLevel = uiState.speakerLevel,
                    onClick = onToggleSession,
                    size = 172.dp
                )

                // Frosted Glass Status Banner
                LiquidGlassSurface(
                    shape = RoundedCornerShape(99.dp),
                    cornerRadius = 99.dp,
                    tintAlpha = if (uiState.isStatusError) 0.22f else 0.10f,
                    strong = uiState.orbState == OrbState.SPEAKING || uiState.orbState == OrbState.LISTENING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        uiState.orbState == OrbState.SPEAKING -> Color.White
                                        uiState.orbState == OrbState.LISTENING -> Color(0xFFE5E5EA)
                                        uiState.orbState == OrbState.CONNECTING -> Color(0xFFA1A1AA)
                                        else -> Color(0xFF71717A)
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.statusBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Real-time Liquid Glass Mic & Speaker Meters
                DualAudioLevelMeters(
                    micLevel = uiState.micLevel,
                    speakerLevel = uiState.speakerLevel,
                    isMuted = uiState.isMuted
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Frosted Liquid Glass Chat Transcript Panel
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    tintAlpha = 0.08f,
                    borderAlpha = 0.30f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "નમસ્તે! હું ${activeProfile.name} છું",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "મૂડ: ${settings.emotionMode.gujaratiLabel} • ગુજરાતી, Gujlish, Hindi અથવા English માં કંઈ પણ પૂછો!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_transcript_list")
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                GlassTranscriptBubble(message = msg)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Floating iPhone Liquid Glass Bottom Composer Dock
                LiquidGlassSurface(
                    shape = RoundedCornerShape(32.dp),
                    cornerRadius = 32.dp,
                    strong = true,
                    tintAlpha = 0.13f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.textInput,
                            onValueChange = onTextChanged,
                            placeholder = {
                                Text(
                                    text = "${activeProfile.name} ને કંઈ પણ પૂછો…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                cursorColor = Color.White,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            trailingIcon = {
                                IconButton(
                                    onClick = onSendText,
                                    modifier = Modifier.testTag("send_text_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.cd_send_text),
                                        tint = if (uiState.textInput.isNotBlank()) Color.White else TextMuted
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSendText() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_text_input")
                        )

                        // Mute Glass Orb Button (min 48.dp touch target)
                        Surface(
                            shape = CircleShape,
                            color = if (uiState.isMuted) Color.White else Color(0x28FFFFFF),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = if (uiState.isMuted) 0.9f else 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("mute_button")
                                .clickable(onClick = onToggleMute)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (uiState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_mute),
                                    tint = if (uiState.isMuted) Color.Black else Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        // Primary Start / Stop Button (High-Contrast White / Obsidian)
                        val activeCall = uiState.isSessionActive || uiState.orbState == OrbState.CONNECTING
                        Surface(
                            shape = CircleShape,
                            color = if (activeCall) Color(0xFF1E1E24) else Color.White,
                            border = BorderStroke(1.2.dp, Color.White),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("start_stop_button")
                                .clickable(onClick = onToggleSession)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (activeCall) Icons.Rounded.CallEnd else Icons.Rounded.Call,
                                    contentDescription = stringResource(R.string.cd_start_stop),
                                    tint = if (activeCall) Color.White else Color.Black,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsSheet(
            notifications = notifications,
            onDismiss = { showNotificationsSheet = false },
            onClearAll = onClearNotifications
        )
    }
}

@Composable
private fun GlassCharacterPill(
    profile: CharacterProfile,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = Color.White,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        LiquidGlassSurface(
            shape = RoundedCornerShape(99.dp),
            cornerRadius = 99.dp,
            tintAlpha = 0.08f,
            borderAlpha = 0.28f,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GlassEmotionChip(
    mode: EmotionMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (mode) {
        EmotionMode.NORMAL -> Icons.Rounded.Mood
        EmotionMode.ANGRY -> Icons.Rounded.LocalFireDepartment
        EmotionMode.GIRLFRIEND -> Icons.Rounded.Favorite
        EmotionMode.FUNNY -> Icons.Rounded.SentimentVerySatisfied
    }
    if (selected) {
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = Color.White,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = mode.label, tint = Color.Black, modifier = Modifier.size(15.dp))
                Text(
                    text = "${mode.gujaratiLabel} • ${mode.label}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.Black
                )
            }
        }
    } else {
        LiquidGlassSurface(
            shape = RoundedCornerShape(99.dp),
            cornerRadius = 99.dp,
            tintAlpha = 0.07f,
            borderAlpha = 0.24f,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = mode.label, tint = TextSecondary, modifier = Modifier.size(15.dp))
                Text(
                    text = mode.gujaratiLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun GlassTranscriptBubble(message: ChatMessageEntity) {
    val role = runCatching { ChatRole.valueOf(message.role) }.getOrDefault(ChatRole.SYSTEM)
    val isUser = role == ChatRole.USER
    val isTool = role == ChatRole.TOOL

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
                color = Color.White,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = message.speakerName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF4A4A52)
                    )
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Black
                    )
                }
            }
        } else {
            LiquidGlassSurface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp),
                cornerRadius = 18.dp,
                tintAlpha = if (isTool) 0.14f else 0.10f,
                borderAlpha = if (isTool) 0.42f else 0.28f,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isTool) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = "Tool result",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = message.speakerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}
