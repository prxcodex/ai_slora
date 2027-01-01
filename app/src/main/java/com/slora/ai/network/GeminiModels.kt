package com.slora.ai.network

/**
 * Model IDs live in one place. Verify against https://ai.google.dev/gemini-api/docs/models
 * before release; the model list changes often.
 */
object GeminiModels {
    /** Flash-Lite text model. Suited to 4 GB devices and the free tier. Switch to "gemini-3.5-flash" for higher quality. */
    const val TEXT_MODEL = "gemini-3.5-flash-lite"

    /** Live API (WebSocket) native-audio model. Preview; availability depends on your key. */
    const val LIVE_MODEL = "gemini-3.1-flash-live-preview"

    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    const val LIVE_WS_URL =
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

    const val MAX_TIMEOUT_SECONDS = 3600
    const val MIN_TIMEOUT_SECONDS = 10
}
