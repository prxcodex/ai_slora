package com.slora.ai.network

import org.json.JSONArray
import org.json.JSONObject

sealed interface ChatPart {
    data class Text(val text: String) : ChatPart
    data class Inline(val mimeType: String, val base64: String) : ChatPart
}

data class ChatTurn(val role: String, val parts: List<ChatPart>)

/** Pure JSON building and parsing so it can be unit tested on the JVM. */
object GeminiRequestBuilder {

    fun build(systemInstruction: String?, turns: List<ChatTurn>, temperature: Double = 0.7): JSONObject {
        val root = JSONObject()
        if (!systemInstruction.isNullOrBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
            )
        }
        val contents = JSONArray()
        turns.forEach { turn ->
            val parts = JSONArray()
            turn.parts.forEach { part ->
                parts.put(
                    when (part) {
                        is ChatPart.Text -> JSONObject().put("text", part.text)
                        is ChatPart.Inline -> JSONObject().put(
                            "inlineData",
                            JSONObject().put("mimeType", part.mimeType).put("data", part.base64),
                        )
                    },
                )
            }
            contents.put(JSONObject().put("role", turn.role).put("parts", parts))
        }
        root.put("contents", contents)
        root.put("generationConfig", JSONObject().put("temperature", temperature))
        return root
    }

    /** Extracts text from one server-sent-event payload. Throws [GeminiException] for error payloads. */
    fun extractText(payload: String): String {
        if (payload.isBlank() || payload == "[DONE]") return ""
        val json = runCatching { JSONObject(payload) }.getOrElse { return "" }
        json.optJSONObject("error")?.let { err ->
            throw GeminiException(GeminiErrorParser.kindFor(err.optInt("code", 500), err.optString("message")), err.optString("message", "Gemini error"))
        }
        json.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotEmpty() }?.let {
            throw GeminiException(GeminiError.SAFETY_BLOCKED, "Blocked: $it")
        }
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val candidate = candidates.optJSONObject(0) ?: return ""
        if (candidate.optString("finishReason") == "SAFETY") {
            throw GeminiException(GeminiError.SAFETY_BLOCKED, "The response was blocked by safety filters.")
        }
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            parts.optJSONObject(i)?.optString("text")?.let { sb.append(it) }
        }
        return sb.toString()
    }
}
