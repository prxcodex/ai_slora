package com.slora.ai.domain

import com.slora.ai.network.GeminiError

fun GeminiError.userMessage(): String = when (this) {
    GeminiError.NO_KEY -> "Add your Gemini API key in Settings to start chatting."
    GeminiError.INVALID_KEY -> "Gemini rejected the API key or its access. Check the key in Settings."
    GeminiError.RATE_LIMITED -> "Gemini rate limit reached. Wait a moment, then tap Retry."
    GeminiError.SAFETY_BLOCKED -> "Gemini could not answer this request because of its safety policy."
    GeminiError.BAD_REQUEST -> "Gemini could not process this request. The model may be unavailable for your key."
    GeminiError.SERVER -> "Gemini is having problems right now. Tap Retry in a little while."
    GeminiError.NETWORK -> "No connection to Gemini. Check your internet and tap Retry."
    GeminiError.TIMEOUT -> "The request timed out. You can raise the timeout in Settings."
    GeminiError.UNKNOWN -> "Something went wrong. Tap Retry."
}
