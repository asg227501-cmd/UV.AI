package com.example.live

import android.util.Base64
import com.example.data.AppRepository
import com.example.data.AppSettings
import com.example.data.CharacterId
import com.example.data.MemoryFactEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject

sealed class LiveEvent {
    data object Connecting : LiveEvent()
    data object Connected : LiveEvent()
    data class Disconnected(val reason: String?) : LiveEvent()
    data class Error(val message: String) : LiveEvent()
    data class AudioOutput(val pcm24k: ByteArray) : LiveEvent()
    data class InputTranscript(val text: String) : LiveEvent()
    data class OutputTranscript(val text: String) : LiveEvent()
    data object TurnComplete : LiveEvent()
    data object Interrupted : LiveEvent()
    data class ToolCallRequest(val id: String, val name: String, val args: JSONObject) : LiveEvent()
}

/**
 * Raw bidirectional WebSocket client for Gemini Live API (BidiGenerateContent).
 */
class GeminiLiveClient(
    private val httpClient: OkHttpClient,
    private val repository: AppRepository,
    private val onEvent: (LiveEvent) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null
    @Volatile
    private var isSetupComplete = false

    fun connect(
        apiKey: String,
        settings: AppSettings,
        memories: List<MemoryFactEntity>
    ) {
        disconnect()
        if (apiKey.isBlank()) {
            onEvent(LiveEvent.Error("Gemini API key is missing. Add it in Settings."))
            return
        }

        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        onEvent(LiveEvent.Connecting)
        repository.log("INFO", "GeminiLive", "Connecting to ${settings.geminiModel} with voice ${settings.activeCharacter.voice}")

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                repository.log("INFO", "GeminiLive", "WebSocket opened, sending setup frame")
                val setupPayload = buildSetupJson(settings, memories)
                webSocket.send(setupPayload.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleServerMessage(bytes.utf8())
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                repository.log("INFO", "GeminiLive", "Closing ($code): $reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isSetupComplete = false
                val detail = if (reason.isBlank()) "Session closed ($code)" else reason
                repository.log("INFO", "GeminiLive", "Closed: $detail")
                onEvent(LiveEvent.Disconnected(detail))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isSetupComplete = false
                val msg = buildString {
                    append(t.localizedMessage ?: "Connection failed")
                    if (response != null) append(" (HTTP ${response.code})")
                }
                repository.log("ERROR", "GeminiLive", "WebSocket failure: $msg")
                onEvent(LiveEvent.Error(msg))
            }
        })
    }

    fun sendAudioChunk(pcm16k: ByteArray) {
        if (!isSetupComplete) return
        val ws = webSocket ?: return
        val base64 = Base64.encodeToString(pcm16k, Base64.NO_WRAP)
        val json = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "audio",
                JSONObject()
                    .put("data", base64)
                    .put("mimeType", "audio/pcm;rate=16000")
            )
        )
        ws.send(json.toString())
    }

    fun sendTextMessage(text: String) {
        val ws = webSocket ?: return
        val payload = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", text)))
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(payload.toString())
    }

    fun sendToolResponse(callId: String, name: String, resultJson: JSONObject) {
        val ws = webSocket ?: return
        val responseObj = JSONObject().put(
            "toolResponse",
            JSONObject().put(
                "functionResponses",
                JSONArray().put(
                    JSONObject()
                        .put("id", callId)
                        .put("name", name)
                        .put("response", JSONObject().put("result", resultJson))
                )
            )
        )
        ws.send(responseObj.toString())
        repository.log("TOOL", "ToolResponse", "$name -> ${resultJson.toString().take(240)}")
    }

    fun disconnect() {
        isSetupComplete = false
        try {
            webSocket?.close(1000, "User stopped session")
        } catch (_: Exception) {
        }
        webSocket = null
    }

    private fun handleServerMessage(raw: String) {
        scope.launch {
            try {
                val root = JSONObject(raw)

                if (root.has("setupComplete")) {
                    isSetupComplete = true
                    repository.log("INFO", "GeminiLive", "Setup complete — live audio ready")
                    onEvent(LiveEvent.Connected)
                    return@launch
                }

                if (root.has("toolCall")) {
                    val toolCall = root.getJSONObject("toolCall")
                    val calls = toolCall.optJSONArray("functionCalls") ?: JSONArray()
                    for (i in 0 until calls.length()) {
                        val fc = calls.getJSONObject(i)
                        val id = fc.optString("id", "call_$i")
                        val name = fc.optString("name")
                        val args = fc.optJSONObject("args") ?: JSONObject()
                        repository.log("TOOL", "ToolCall", "$name(${args.toString().take(180)})")
                        onEvent(LiveEvent.ToolCallRequest(id, name, args))
                    }
                    return@launch
                }

                if (root.has("serverContent")) {
                    val content = root.getJSONObject("serverContent")

                    if (content.optBoolean("interrupted", false)) {
                        onEvent(LiveEvent.Interrupted)
                    }

                    content.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
                        onEvent(LiveEvent.InputTranscript(it))
                    }

                    content.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
                        onEvent(LiveEvent.OutputTranscript(it))
                    }

                    val modelTurn = content.optJSONObject("modelTurn")
                    val parts = modelTurn?.optJSONArray("parts")
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val part = parts.optJSONObject(i) ?: continue
                            val inlineData = part.optJSONObject("inlineData")
                            if (inlineData != null) {
                                val mime = inlineData.optString("mimeType")
                                val data = inlineData.optString("data")
                                if (mime.startsWith("audio/pcm") && data.isNotEmpty()) {
                                    val bytes = Base64.decode(data, Base64.DEFAULT)
                                    onEvent(LiveEvent.AudioOutput(bytes))
                                }
                            } else {
                                // Only forward non-thought text if outputTranscription wasn't provided
                                val text = part.optString("text")
                                if (text.isNotEmpty() && !part.optBoolean("thought", false)) {
                                    onEvent(LiveEvent.OutputTranscript(text))
                                }
                            }
                        }
                    }

                    if (content.optBoolean("turnComplete", false)) {
                        onEvent(LiveEvent.TurnComplete)
                    }
                }
            } catch (e: Exception) {
                repository.log("ERROR", "GeminiLive", "Parse error: ${e.message}")
            }
        }
    }

    private fun buildSetupJson(
        settings: AppSettings,
        memories: List<MemoryFactEntity>
    ): JSONObject {
        val active = settings.activeCharacter
        val emotion = settings.emotionMode
        val personaNote = when (active.id) {
            CharacterId.UV -> "You are ${active.name} (part of ${settings.assistantName}), a sharp, expressive, futuristic personal voice assistant."
            CharacterId.RADHA -> "You are ${active.name} (female persona for ${settings.assistantName}), warm, graceful, expressive, and affectionate like a trusted close friend. Speak naturally with female Gujarati/Hindi grammar (e.g., 'હું કરી રહી છું', 'હમણાં બતાવી દઉં છું', 'main kar rahi hoon')."
            CharacterId.KESHVI -> "You are ${active.name} (female persona for ${settings.assistantName}), calm, witty, thoughtful, and sharp. Speak naturally with female Gujarati/Hindi grammar (e.g., 'હું જોઈ રહી છું', 'હમણાં કરું છું', 'main dekh rahi hoon')."
        }

        val memoryBlock = if (memories.isEmpty()) {
            "No saved user facts yet."
        } else {
            memories.joinToString("\n") { "- ${it.factKey}: ${it.factValue}" }
        }

        val userLine = if (settings.userName.isNotBlank()) {
            "The user's name is ${settings.userName}."
        } else {
            "You do not know the user's name yet."
        }

        val dictionaryBlock = com.example.data.GujaratiDictionary.buildPromptBlock()

        val systemText = """
            $personaNote
            $userLine

            ACTIVE EMOTION MODE: ${emotion.label.uppercase()} (${emotion.gujaratiLabel})
            EMOTION STYLE: ${emotion.systemBehavior}

            LANGUAGE PRIORITY: ${settings.preferredLanguage}
            Fluently understand and respond in Gujarati (ગુજરાતી), Gujlish, Hindi, Hinglish, or English—naturally matching the user's exact language and tone. Keep spoken responses lively, clear, and natural.

            $dictionaryBlock

            Characters available to switch via switch_character tool:
            - ${settings.characters[CharacterId.UV]?.name ?: "UV.ai"} (UV)
            - ${settings.characters[CharacterId.RADHA]?.name ?: "Radha"} (Radha)
            - ${settings.characters[CharacterId.KESHVI]?.name ?: "Keshvi"} (Keshvi)

            Emotions available to switch via set_emotion tool:
            - ANGRY (એંગ્રી / ગુસ્સાવાળો)
            - GIRLFRIEND (ગર્લફ્રેન્ડ / પ્રેમાળ)
            - FUNNY (મજાકિયા / કોમેડી)
            - NORMAL (સામાન્ય)

            STRICT TOOL HONESTY RULE:
            - NEVER claim an action (torch, WhatsApp send, WhatsApp call, scheduling, opening an app, YouTube playback, scrolling, remembering/forgetting, emotion change) is done until the tool response explicitly returns status="ok" or confirmed=true.
            - If send_whatsapp_message or whatsapp_call returns status="multiple_matches", read the matching full names clearly and ask the user which full name they want.
            - If a permission or Accessibility Service is missing, tell the user honestly what needs to be enabled in Settings.

            Saved facts about the user (stored locally on phone):
            $memoryBlock
        """.trimIndent()

        val setup = JSONObject()
            .put("model", settings.geminiModel)
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", active.voice)
                            )
                        )
                    )
            )
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemText))
                )
            )
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
            .put("tools", GeminiToolDeclarations.buildToolsArray())

        return JSONObject().put("setup", setup)
    }
}
