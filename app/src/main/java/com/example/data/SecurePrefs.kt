package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores non-sensitive settings in SharedPreferences and encrypts the Gemini API key
 * using an Android Keystore AES-256-GCM key (zero third-party crypto dependency needed).
 */
class SecurePrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            prefs.edit()
                .remove(KEY_API_CIPHER)
                .remove(KEY_API_IV)
                .apply()
        } else {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            prefs.edit()
                .putString(KEY_API_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_API_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
        }
        refresh()
    }

    fun getApiKey(): String {
        val cipherTextB64 = prefs.getString(KEY_API_CIPHER, null) ?: return ""
        val ivB64 = prefs.getString(KEY_API_IV, null) ?: return ""
        return try {
            val cipherBytes = Base64.decode(cipherTextB64, Base64.NO_WRAP)
            val ivBytes = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, ivBytes))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun hasApiKey(): Boolean = !prefs.getString(KEY_API_CIPHER, null).isNullOrEmpty()

    fun setAssistantName(name: String) {
        prefs.edit().putString(KEY_ASSISTANT_NAME, name.trim().ifEmpty { "UV.ai" }).apply()
        refresh()
    }

    fun setUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
        refresh()
    }

    fun setActiveCharacter(characterId: CharacterId) {
        prefs.edit().putString(KEY_ACTIVE_CHARACTER, characterId.name).apply()
        refresh()
    }

    fun updateCharacter(
        id: CharacterId,
        name: String? = null,
        voice: String? = null,
        accentHex: Long? = null,
        secondaryHex: Long? = null
    ) {
        val editor = prefs.edit()
        if (name != null) {
            editor.putString("char_${id.name}_name", name.trim().ifEmpty { id.defaultName })
        }
        if (voice != null) {
            editor.putString("char_${id.name}_voice", voice.trim().ifEmpty { id.defaultVoice })
        }
        if (accentHex != null) {
            editor.putLong("char_${id.name}_accent", accentHex)
        }
        if (secondaryHex != null) {
            editor.putLong("char_${id.name}_secondary", secondaryHex)
        }
        editor.apply()
        refresh()
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD, enabled).apply()
        refresh()
    }

    fun setGeminiModel(model: String) {
        val normalized = model.trim().let {
            if (it.isEmpty()) "models/gemini-live-1"
            else if (it.startsWith("models/")) it else "models/$it"
        }
        prefs.edit().putString(KEY_GEMINI_MODEL, normalized).apply()
        refresh()
    }

    fun setGithubRepo(repo: String) {
        prefs.edit().putString(KEY_GITHUB_REPO, repo.trim()).apply()
        refresh()
    }

    fun setEmotionMode(mode: EmotionMode) {
        prefs.edit().putString(KEY_EMOTION_MODE, mode.name).apply()
        refresh()
    }

    fun setPreferredLanguage(language: String) {
        prefs.edit().putString(KEY_PREFERRED_LANG, language.trim()).apply()
        refresh()
    }

    fun findCharacterByVoiceName(spoken: String): CharacterId? {
        val normalized = spoken.trim().lowercase()
        val current = _settings.value.characters
        // Check user-edited names first
        current.entries.firstOrNull { (_, profile) ->
            normalized.contains(profile.name.lowercase())
        }?.key?.let { return it }
        // Fallback to built-in aliases (UV, Radha, Keshvi, Devanagari, Gujarati)
        return CharacterId.fromNameOrId(normalized)
    }

    private fun readSettings(): AppSettings {
        val activeRaw = prefs.getString(KEY_ACTIVE_CHARACTER, CharacterId.UV.name)
        val activeId = CharacterId.entries.firstOrNull { it.name == activeRaw } ?: CharacterId.UV
        val emotionRaw = prefs.getString(KEY_EMOTION_MODE, EmotionMode.NORMAL.name)
        val emotion = EmotionMode.entries.firstOrNull { it.name == emotionRaw } ?: EmotionMode.NORMAL
        val characters = CharacterId.entries.associateWith { id ->
            CharacterProfile(
                id = id,
                name = prefs.getString("char_${id.name}_name", id.defaultName) ?: id.defaultName,
                voice = prefs.getString("char_${id.name}_voice", id.defaultVoice) ?: id.defaultVoice,
                accentHex = prefs.getLong("char_${id.name}_accent", id.defaultPrimaryHex),
                secondaryHex = prefs.getLong("char_${id.name}_secondary", id.defaultSecondaryHex)
            )
        }
        return AppSettings(
            assistantName = prefs.getString(KEY_ASSISTANT_NAME, "UV.ai") ?: "UV.ai",
            userName = prefs.getString(KEY_USER_NAME, "") ?: "",
            activeCharacterId = activeId,
            emotionMode = emotion,
            characters = characters,
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, false),
            geminiModel = prefs.getString(KEY_GEMINI_MODEL, "models/gemini-live-1")
                ?: "models/gemini-live-1",
            githubRepo = prefs.getString(KEY_GITHUB_REPO, "") ?: "",
            preferredLanguage = prefs.getString(KEY_PREFERRED_LANG, "ગુજરાતી / Gujlish / Hindi / English")
                ?: "ગુજરાતી / Gujlish / Hindi / English",
            hasApiKey = hasApiKey()
        )
    }

    private fun refresh() {
        _settings.value = readSettings()
    }

    companion object {
        private const val PREFS_NAME = "uv_ai_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "uv_ai_gemini_api_key_aes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_API_CIPHER = "enc_api_key"
        private const val KEY_API_IV = "enc_api_iv"
        private const val KEY_ASSISTANT_NAME = "assistant_name"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_ACTIVE_CHARACTER = "active_character"
        private const val KEY_EMOTION_MODE = "emotion_mode"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_PREFERRED_LANG = "preferred_language"
    }
}
