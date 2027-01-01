package com.slora.ai.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.slora.ai.domain.Personality
import com.slora.ai.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore by preferencesDataStore(name = "slora_settings")

object SettingsKeys {
    val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
    val PERSONALITY = stringPreferencesKey("personality")
    val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
    val FORMAL = booleanPreferencesKey("formal")
    val ACCENT = intPreferencesKey("accent")
    val AVATAR = intPreferencesKey("avatar")
    val CUSTOM_AVATAR_URI = stringPreferencesKey("custom_avatar_uri")
    val VOICE_NAME = stringPreferencesKey("voice_name")
    val VOICE_LANG = stringPreferencesKey("voice_lang")
    val THEME = stringPreferencesKey("theme")
    val AMOLED = booleanPreferencesKey("amoled")
    val TIMEOUT = intPreferencesKey("timeout")
    val GREETING = booleanPreferencesKey("greeting")
    val WAKE_WORD = booleanPreferencesKey("wake_word")
    val MEMORY = booleanPreferencesKey("memory")
    val PHONE_ENABLED = booleanPreferencesKey("phone_enabled")
    val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive")
    val MAX_ACTIONS = intPreferencesKey("max_actions")
    val ACTION_TIMEOUT = intPreferencesKey("action_timeout")
}

/** Non-secret preferences. The API key is stored separately in [SecureKeyStore]. */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }

    suspend fun snapshot(): AppSettings = settings.first()

    suspend fun edit(block: MutablePreferences.() -> Unit) {
        context.settingsStore.edit { it.block() }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        val k = SettingsKeys
        return AppSettings(
            assistantName = this[k.ASSISTANT_NAME]?.trim()?.takeIf { it.isNotEmpty() }?.take(24) ?: d.assistantName,
            personality = Personality.fromName(this[k.PERSONALITY]),
            customInstructions = this[k.CUSTOM_INSTRUCTIONS].orEmpty().take(1000),
            formal = this[k.FORMAL] ?: d.formal,
            accentIndex = (this[k.ACCENT] ?: d.accentIndex).coerceIn(0, 5),
            avatarIndex = (this[k.AVATAR] ?: d.avatarIndex).coerceIn(0, 3),
            customAvatarUri = this[k.CUSTOM_AVATAR_URI]?.takeIf { it.isNotBlank() },
            voiceName = this[k.VOICE_NAME] ?: d.voiceName,
            voiceLanguage = this[k.VOICE_LANG] ?: d.voiceLanguage,
            themeMode = ThemeMode.fromName(this[k.THEME]),
            amoled = this[k.AMOLED] ?: d.amoled,
            timeoutSeconds = (this[k.TIMEOUT] ?: d.timeoutSeconds).coerceIn(10, 3600),
            greetingEnabled = this[k.GREETING] ?: d.greetingEnabled,
            wakeWordEnabled = this[k.WAKE_WORD] ?: d.wakeWordEnabled,
            memoryEnabled = this[k.MEMORY] ?: d.memoryEnabled,
            phoneControlEnabled = this[k.PHONE_ENABLED] ?: d.phoneControlEnabled,
            confirmSensitive = this[k.CONFIRM_SENSITIVE] ?: d.confirmSensitive,
            maxActionsPerTask = (this[k.MAX_ACTIONS] ?: d.maxActionsPerTask).coerceIn(1, 50),
            actionTimeoutSeconds = (this[k.ACTION_TIMEOUT] ?: d.actionTimeoutSeconds).coerceIn(3, 60),
        )
    }
}
