package com.slora.ai.network

import org.json.JSONObject

enum class GeminiError {
    NO_KEY, INVALID_KEY, RATE_LIMITED, SAFETY_BLOCKED, BAD_REQUEST, SERVER, NETWORK, TIMEOUT, UNKNOWN
}

class GeminiException(val kind: GeminiError, message: String) : Exception(message)

object GeminiErrorParser {
    fun kindFor(httpCode: Int, message: String): GeminiError = when (httpCode) {
        400 -> if (message.contains("API key", ignoreCase = true)) GeminiError.INVALID_KEY else GeminiError.BAD_REQUEST
        401, 403 -> GeminiError.INVALID_KEY
        404 -> GeminiError.BAD_REQUEST
        429 -> GeminiError.RATE_LIMITED
        in 500..599 -> GeminiError.SERVER
        else -> GeminiError.UNKNOWN
    }

    fun fromHttp(httpCode: Int, body: String): GeminiException {
        val message = runCatching { JSONObject(body).getJSONObject("error").getString("message") }
            .getOrDefault("HTTP $httpCode")
        return GeminiException(kindFor(httpCode, message), message)
    }
}
