package com.slora.ai.domain

import com.slora.ai.data.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test
    fun includesNameAndPersonality() {
        val text = PromptBuilder.systemInstruction(AppSettings(assistantName = "Nova", personality = Personality.CODING), emptyList())
        assertTrue(text.contains("You are Nova"))
        assertTrue(text.contains("idiomatic code"))
    }

    @Test
    fun includesMemoryOnlyWhenProvided() {
        val withMemory = PromptBuilder.systemInstruction(AppSettings(), listOf("Likes tea"))
        val without = PromptBuilder.systemInstruction(AppSettings(), emptyList())
        assertTrue(withMemory.contains("Likes tea"))
        assertFalse(without.contains("Things the user asked you"))
    }

    @Test
    fun customPersonalityUsesUserText() {
        val text = PromptBuilder.systemInstruction(
            AppSettings(personality = Personality.CUSTOM, customInstructions = "Talk like a pirate"),
            emptyList(),
        )
        assertTrue(text.contains("Talk like a pirate"))
    }
}
