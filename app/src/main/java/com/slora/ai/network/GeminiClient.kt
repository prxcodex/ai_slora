package com.slora.ai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/**
 * Streams text from the Gemini REST API (server-sent events).
 * The key is sent in the x-goog-api-key header, never in the URL.
 * Cancelling the collecting coroutine cancels the HTTP call.
 */
class GeminiClient(private val http: OkHttpClient, private val keyProvider: () -> String?) {

    fun streamText(
        model: String,
        systemInstruction: String?,
        turns: List<ChatTurn>,
        timeoutSeconds: Int,
    ): Flow<String> = flow {
        val key = keyProvider()?.takeIf { it.isNotBlank() }
            ?: throw GeminiException(GeminiError.NO_KEY, "No API key saved.")

        val timeout = timeoutSeconds.coerceIn(GeminiModels.MIN_TIMEOUT_SECONDS, GeminiModels.MAX_TIMEOUT_SECONDS).toLong()
        val client = http.newBuilder()
            .callTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .build()

        val body = GeminiRequestBuilder.build(systemInstruction, turns).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("${GeminiModels.BASE_URL}/models/$model:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key)
            .header("Accept", "text/event-stream")
            .post(body)
            .build()

        val call = client.newCall(request)
        val handle = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
        try {
            val response = withContext(Dispatchers.IO) { call.execute() }
            response.use { resp ->
                if (!resp.isSuccessful) {
                    throw GeminiErrorParser.fromHttp(resp.code, resp.body?.string().orEmpty())
                }
                val source = resp.body?.source() ?: throw GeminiException(GeminiError.SERVER, "Empty response from Gemini.")
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = withContext(Dispatchers.IO) { source.readUtf8Line() } ?: break
                    if (!line.startsWith("data:")) continue
                    val text = GeminiRequestBuilder.extractText(line.removePrefix("data:").trim())
                    if (text.isNotEmpty()) emit(text)
                }
            }
        } catch (e: GeminiException) {
            throw e
        } catch (e: InterruptedIOException) {
            currentCoroutineContext().ensureActive()
            throw GeminiException(GeminiError.TIMEOUT, "The request timed out.")
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw GeminiException(GeminiError.NETWORK, "Network error: ${e.message ?: "unknown"}")
        } finally {
            handle?.dispose()
        }
    }.flowOn(Dispatchers.IO)
}
