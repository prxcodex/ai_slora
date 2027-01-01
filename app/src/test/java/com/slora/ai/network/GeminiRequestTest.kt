package com.slora.ai.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiRequestTest {
    @Test
    fun buildsSystemInstructionAndRoles() {
        val body = GeminiRequestBuilder.build(
            "Be kind.",
            listOf(
                ChatTurn("user", listOf(ChatPart.Text("Hi"))),
                ChatTurn("model", listOf(ChatPart.Text("Hello"))),
            ),
        )
        assertEquals("Be kind.", body.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val contents = body.getJSONArray("contents")
        assertEquals(2, contents.length())
        assertEquals("model", contents.getJSONObject(1).getString("role"))
    }

    @Test
    fun inlineDataIsEncodedWithCamelCaseKeys() {
        val body = GeminiRequestBuilder.build(null, listOf(ChatTurn("user", listOf(ChatPart.Inline("image/jpeg", "AAA")))))
        val inline = body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData")
        assertEquals("image/jpeg", inline.getString("mimeType"))
        assertEquals("AAA", inline.getString("data"))
    }

    @Test
    fun extractsTextFromStreamChunk() {
        val payload = """{"candidates":[{"content":{"role":"model","parts":[{"text":"Hel"},{"text":"lo"}]}}]}"""
        assertEquals("Hello", GeminiRequestBuilder.extractText(payload))
    }

    @Test
    fun emptyOrDoneChunksYieldNothing() {
        assertEquals("", GeminiRequestBuilder.extractText(""))
        assertEquals("", GeminiRequestBuilder.extractText("[DONE]"))
    }

    @Test
    fun errorPayloadBecomesTypedException() {
        val ex = assertThrows(GeminiException::class.java) {
            GeminiRequestBuilder.extractText("""{"error":{"code":429,"message":"quota exceeded"}}""")
        }
        assertEquals(GeminiError.RATE_LIMITED, ex.kind)
    }

    @Test
    fun safetyFinishReasonIsReported() {
        val payload = """{"candidates":[{"finishReason":"SAFETY","content":{"parts":[]}}]}"""
        val ex = assertThrows(GeminiException::class.java) { GeminiRequestBuilder.extractText(payload) }
        assertEquals(GeminiError.SAFETY_BLOCKED, ex.kind)
    }

    @Test
    fun httpStatusesMapToErrorKinds() {
        assertEquals(GeminiError.INVALID_KEY, GeminiErrorParser.kindFor(400, "API key not valid. Please pass a valid key."))
        assertEquals(GeminiError.BAD_REQUEST, GeminiErrorParser.kindFor(400, "Invalid JSON"))
        assertEquals(GeminiError.INVALID_KEY, GeminiErrorParser.kindFor(403, "denied"))
        assertEquals(GeminiError.RATE_LIMITED, GeminiErrorParser.kindFor(429, "slow down"))
        assertEquals(GeminiError.SERVER, GeminiErrorParser.kindFor(503, "busy"))
    }

    @Test
    fun httpErrorBodyIsParsed() {
        val ex = GeminiErrorParser.fromHttp(500, JSONObject().put("error", JSONObject().put("message", "boom")).toString())
        assertEquals(GeminiError.SERVER, ex.kind)
        assertTrue(ex.message!!.contains("boom"))
    }
}
