package com.slora.ai.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import com.slora.ai.network.GeminiModels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * Gemini Live API session over WebSocket: 16 kHz PCM mic up, 24 kHz PCM voice down.
 * The mic is open only between start() and stop(). Barge-in is handled by the server's
 * voice-activity detection, which sends "interrupted"; we then flush queued playback.
 *
 * STATUS: implemented from the official WebSocket reference, not yet verified on a device.
 * Push-to-talk is the fallback when this session cannot connect.
 */
@SuppressLint("MissingPermission")
class LiveVoiceSession(
    private val http: OkHttpClient,
    private val apiKey: () -> String?,
    private val scope: CoroutineScope,
    private val listener: Listener,
) {
    interface Listener {
        fun onStatus(status: Status)
        fun onInputText(fragment: String)
        fun onOutputText(fragment: String)
        fun onError(message: String)
    }

    enum class Status { CONNECTING, LISTENING, SPEAKING, ENDED }

    private var socket: WebSocket? = null
    private var recordJob: Job? = null
    private var playJob: Job? = null
    private var record: AudioRecord? = null
    private var track: AudioTrack? = null
    private val playQueue = Channel<ByteArray>(Channel.UNLIMITED)
    private var ended = false

    fun start(voiceName: String, systemInstruction: String) {
        val key = apiKey()?.takeIf { it.isNotBlank() }
        if (key == null) {
            listener.onError("Add your Gemini API key in Settings first.")
            return
        }
        listener.onStatus(Status.CONNECTING)
        // The WebSocket endpoint takes the key as a query parameter, per Google's Live API docs.
        val request = Request.Builder().url("${GeminiModels.LIVE_WS_URL}?key=$key").build()
        val client = http.newBuilder().pingInterval(20, TimeUnit.SECONDS).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setupMessage(voiceName, systemInstruction).toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) = handle(text)

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = handle(bytes.utf8())

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!ended) listener.onError(failureMessage(response, t))
                stop()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                stop()
            }
        })
    }

    fun stop() {
        if (ended) return
        ended = true
        recordJob?.cancel()
        recordJob = null
        record?.let {
            runCatching { it.stop() }
            it.release()
        }
        record = null
        playJob?.cancel()
        playJob = null
        drainQueue()
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
        val s = socket
        socket = null
        s?.close(1000, "session ended")
        listener.onStatus(Status.ENDED)
    }

    private fun handle(raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        if (msg.has("setupComplete")) {
            startPlayback()
            startMic()
            listener.onStatus(Status.LISTENING)
            return
        }
        msg.optJSONObject("serverContent")?.let { handleContent(it) }
        msg.optJSONObject("error")?.let { listener.onError(it.optString("message", "Live session error.")) }
    }

    private fun handleContent(sc: JSONObject) {
        if (sc.optBoolean("interrupted")) {
            drainQueue()
            track?.let {
                it.pause()
                it.flush()
                it.play()
            }
            listener.onStatus(Status.LISTENING)
        }
        sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
            listener.onInputText(it)
        }
        sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
            listener.onOutputText(it)
        }
        sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
            for (i in 0 until parts.length()) {
                val data = parts.optJSONObject(i)?.optJSONObject("inlineData")?.optString("data").orEmpty()
                if (data.isNotEmpty()) {
                    playQueue.trySend(Base64.decode(data, Base64.DEFAULT))
                    listener.onStatus(Status.SPEAKING)
                }
            }
        }
        if (sc.optBoolean("turnComplete")) listener.onStatus(Status.LISTENING)
    }

    private fun startMic() {
        val minBuf = AudioRecord.getMinBufferSize(IN_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            IN_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            max(minBuf, CHUNK_BYTES * 2),
        )
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            listener.onError("Microphone is unavailable right now.")
            stop()
            return
        }
        record = rec
        rec.startRecording()
        recordJob = scope.launch(Dispatchers.IO) {
            val buf = ByteArray(CHUNK_BYTES)
            while (isActive && !ended) {
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) {
                    socket?.send(audioMessage(buf, n).toString())
                }
            }
        }
    }

    private fun startPlayback() {
        val minBuf = AudioTrack.getMinBufferSize(OUT_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(OUT_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBuf, OUT_RATE))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        t.play()
        playJob = scope.launch(Dispatchers.IO) {
            for (chunk in playQueue) {
                t.write(chunk, 0, chunk.size)
            }
        }
    }

    private fun drainQueue() {
        while (playQueue.tryReceive().isSuccess) {
            // discard queued audio on barge-in or teardown
        }
    }

    private fun setupMessage(voiceName: String, systemInstruction: String): JSONObject = JSONObject().put(
        "setup",
        JSONObject()
            .put("model", "models/${GeminiModels.LIVE_MODEL}")
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName)),
                        ),
                    ),
            )
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
            )
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject()),
    )

    private fun audioMessage(buf: ByteArray, n: Int): JSONObject = JSONObject().put(
        "realtimeInput",
        JSONObject().put(
            "audio",
            JSONObject()
                .put("data", Base64.encodeToString(buf, 0, n, Base64.NO_WRAP))
                .put("mimeType", "audio/pcm;rate=$IN_RATE"),
        ),
    )

    private fun failureMessage(response: Response?, t: Throwable): String = when (response?.code) {
        401, 403 -> "Live voice was refused. Check your API key and that Live access is available to it."
        else -> "Live voice connection failed (${t.message ?: "unknown"}). Use push-to-talk instead."
    }

    private companion object {
        const val IN_RATE = 16_000
        const val OUT_RATE = 24_000
        const val CHUNK_BYTES = 3_200 // 100 ms of 16 kHz mono 16-bit PCM
    }
}
