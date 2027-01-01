package com.slora.ai.domain

/** Gemini prebuilt voice names. Confirm the current list in the Live API docs before release. */
data class VoiceOption(val name: String, val label: String, val female: Boolean)

object Voices {
    val all: List<VoiceOption> = listOf(
        VoiceOption("Kore", "Kore", female = true),
        VoiceOption("Aoede", "Aoede", female = true),
        VoiceOption("Leda", "Leda", female = true),
        VoiceOption("Zephyr", "Zephyr", female = true),
        VoiceOption("Puck", "Puck", female = false),
        VoiceOption("Charon", "Charon", female = false),
        VoiceOption("Fenrir", "Fenrir", female = false),
        VoiceOption("Orus", "Orus", female = false),
    )

    fun byName(name: String): VoiceOption = all.firstOrNull { it.name == name } ?: all.first()
}
