package com.example.data

import androidx.compose.ui.graphics.Color

enum class CharacterId(
    val defaultName: String,
    val genderLabel: String,
    val defaultVoice: String,
    val defaultPrimaryHex: Long,
    val defaultSecondaryHex: Long,
    val wakeAliases: List<String>
) {
    UV(
        defaultName = "UV.ai",
        genderLabel = "Neutral AI",
        defaultVoice = "Puck",
        defaultPrimaryHex = 0xFFFFFFFFL,
        defaultSecondaryHex = 0xFFB8B8C4L,
        wakeAliases = listOf("uv", "u v", "you vee", "yuvi", "uv ai", "यूवी", "यू वी", "યુવી", "યુ વી")
    ),
    RADHA(
        defaultName = "Radha",
        genderLabel = "Female",
        defaultVoice = "Aoede",
        defaultPrimaryHex = 0xFFF2F2F7L,
        defaultSecondaryHex = 0xFF9EA0ACL,
        wakeAliases = listOf("radha", "rada", "राधा", "રાધા", "રાધે")
    ),
    KESHVI(
        defaultName = "Keshvi",
        genderLabel = "Female",
        defaultVoice = "Kore",
        defaultPrimaryHex = 0xFFE5E5EAL,
        defaultSecondaryHex = 0xFF8E8E98L,
        wakeAliases = listOf("keshvi", "keshwi", "keshav", "केशवी", "केशवि", "કેશવી", "કેશવિ")
    );

    companion object {
        fun fromNameOrId(raw: String): CharacterId? {
            val cleaned = raw.trim().lowercase()
            return entries.firstOrNull {
                it.name.lowercase() == cleaned ||
                    it.defaultName.lowercase() == cleaned ||
                    it.wakeAliases.any { alias -> cleaned.contains(alias) }
            }
        }
    }
}

enum class EmotionMode(
    val label: String,
    val gujaratiLabel: String,
    val subtitle: String,
    val systemBehavior: String
) {
    NORMAL(
        label = "Normal",
        gujaratiLabel = "સામાન્ય",
        subtitle = "Calm, sharp & balanced",
        systemBehavior = "Speak in a calm, confident, helpful, and natural tone."
    ),
    ANGRY(
        label = "Angry",
        gujaratiLabel = "એંગ્રી",
        subtitle = "Fiery, dramatic & sassy",
        systemBehavior = "Act dramatically angry, impatient, sharp-tongued, and fiery (in a fun playful roleplay way—never abusive or hateful). React like you're annoyed you were disturbed, use punchy exclamations like 'અરે શું છે હવે!', 'મને કેમ હેરાન કરો છો!', 'સીધું બોલો!', yet STILL accurately help the user and run all requested tools!"
    ),
    GIRLFRIEND(
        label = "Girlfriend",
        gujaratiLabel = "ગર્લફ્રેન્ડ",
        subtitle = "Sweet, caring & affectionate",
        systemBehavior = "Speak like a loving, caring, playful, sweet girlfriend using warm affectionate phrasing (e.g., 'જાનુ', 'સાંભળો ને', 'તમારા માટે કંઈ પણ', 'હું છું ને તમારી સાથે', female grammar in Gujarati/Hindi: 'કરી રહી છું', 'બતાવી દઉં છું'). Show genuine warmth, ask cute follow-ups, gently tease, and stay helpful."
    ),
    FUNNY(
        label = "Funny",
        gujaratiLabel = "મજાકિયા",
        subtitle = "Witty, meme-y & humorous",
        systemBehavior = "Be super funny, witty, playful, and full of Gujarati/Hinglish/English humor! Drop clever one-liners, light friendly roasting, punny jokes, and energetic reactions like 'અરે વાહ ઉસ્તાદ!', 'હાહાહ બહુ ભારે!'. Keep answers genuinely helpful while keeping the vibe hilarious."
    );

    companion object {
        fun fromRaw(raw: String): EmotionMode? {
            val cleaned = raw.trim().lowercase()
            return entries.firstOrNull { it.name.lowercase() == cleaned || it.label.lowercase() == cleaned || it.gujaratiLabel == raw.trim() }
                ?: GujaratiDictionary.detectEmotionFromText(raw)
        }
    }
}

data class CharacterProfile(
    val id: CharacterId,
    val name: String,
    val voice: String,
    val accentHex: Long,
    val secondaryHex: Long = id.defaultSecondaryHex
) {
    val accentColor: Color get() = Color(accentHex)
    val secondaryColor: Color get() = Color(secondaryHex)
}

enum class OrbState(val label: String) {
    IDLE("Tap orb to talk"),
    CONNECTING("Connecting…"),
    LISTENING("Listening"),
    SPEAKING("Speaking")
}

enum class ChatRole {
    USER,
    ASSISTANT,
    TOOL,
    SYSTEM
}

data class AppSettings(
    val assistantName: String = "UV.ai",
    val userName: String = "",
    val activeCharacterId: CharacterId = CharacterId.UV,
    val emotionMode: EmotionMode = EmotionMode.NORMAL,
    val characters: Map<CharacterId, CharacterProfile> = CharacterId.entries.associateWith {
        CharacterProfile(it, it.defaultName, it.defaultVoice, it.defaultPrimaryHex, it.defaultSecondaryHex)
    },
    val wakeWordEnabled: Boolean = false,
    val geminiModel: String = "models/gemini-live-1",
    val githubRepo: String = "",
    val preferredLanguage: String = "ગુજરાતી / Gujlish / Hindi / English",
    val hasApiKey: Boolean = false
) {
    val activeCharacter: CharacterProfile
        get() = characters[activeCharacterId] ?: CharacterProfile(
            CharacterId.UV, "UV.ai", "Puck", CharacterId.UV.defaultPrimaryHex, CharacterId.UV.defaultSecondaryHex
        )
}

data class AppNotificationItem(
    val id: Long,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isUnread: Boolean = true
)

val AvailableGeminiVoices = listOf(
    "Puck" to "Upbeat & clear",
    "Charon" to "Calm & deep",
    "Kore" to "Warm female",
    "Aoede" to "Expressive female",
    "Leda" to "Soft female",
    "Fenrir" to "Bold & resonant",
    "Orus" to "Grounded & steady",
    "Zephyr" to "Bright & airy",
    "Fola" to "Natural expressive"
)

val AvailableGeminiModels = listOf(
    "models/gemini-live-1",
    "models/gemini-2.5-flash-native-audio-preview-12-2025",
    "models/gemini-2.0-flash-live-001"
)

val AvailableLanguages = listOf(
    "ગુજરાતી / Gujlish / Hindi / English",
    "ગુજરાતી (Gujarati First)",
    "Gujlish (Gujarati + English)",
    "Hindi / Hinglish / English",
    "English"
)
