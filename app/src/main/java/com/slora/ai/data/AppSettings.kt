package com.slora.ai.data

import com.slora.ai.domain.Personality
import com.slora.ai.domain.ThemeMode

data class AppSettings(
    val assistantName: String = "SLORA",
    val personality: Personality = Personality.FRIENDLY,
    val customInstructions: String = "",
    val formal: Boolean = false,
    val accentIndex: Int = 0,
    val avatarIndex: Int = 0,
    val customAvatarUri: String? = null,
    val voiceName: String = "Kore",
    val voiceLanguage: String = "auto",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val timeoutSeconds: Int = 60,
    val greetingEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val memoryEnabled: Boolean = false,
    val phoneControlEnabled: Boolean = false,
    val confirmSensitive: Boolean = true,
    val maxActionsPerTask: Int = 10,
    val actionTimeoutSeconds: Int = 10,
)
