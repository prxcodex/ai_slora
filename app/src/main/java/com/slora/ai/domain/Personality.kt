package com.slora.ai.domain

enum class Personality(val label: String, val instructions: String) {
    FRIENDLY("Friendly assistant", "Be warm, encouraging, and easy to talk to."),
    PROFESSIONAL("Professional assistant", "Be precise, concise, and businesslike. Prefer structured answers."),
    CODING("Coding assistant", "Focus on correct, idiomatic code. Explain trade-offs briefly and show complete snippets."),
    CREATIVE("Creative assistant", "Be imaginative and expressive while staying helpful. Offer alternative ideas."),
    PERSONAL("Personal assistant", "Help with planning, reminders, reflection, and everyday tasks. Be practical and considerate."),
    CUSTOM("Custom", "");

    companion object {
        fun fromName(name: String?): Personality = entries.firstOrNull { it.name == name } ?: FRIENDLY
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
