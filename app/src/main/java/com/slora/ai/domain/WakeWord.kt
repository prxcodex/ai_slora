package com.slora.ai.domain

object WakeWord {
    private val phrases = listOf("hey slora", "hey, slora", "হে স্লোরা", "हे स्लोरा", "हेय स्लोरा")

    fun matches(text: String): Boolean {
        val normalized = text.lowercase().replace(Regex("\\s+"), " ").trim()
        return phrases.any { normalized.contains(it) }
    }
}
