package com.jarvis.assistant

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.AudioManager
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground-only, real-time Gemini Live audio session.
 * The microphone is opened only after the user explicitly starts Live Voice.
 */
internal class GeminiLiveVoiceSession(
    private val apiKey: String,
    private val preferredLanguage: String,
    private val onStatus: (String) -> Unit,
    private val onTranscript: (String) -> Unit
) {
    companion object {
        private const val MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"
        private const val INPUT_RATE = 16_000
        private const val OUTPUT_RATE = 24_000
    }

    private val running = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile private var socket: WebSocket? = null
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var player: AudioTrack? = null
    @Volatile private var captureThread: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        onStatus("Connecting to Gemini Live…")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val request = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$encodedKey")
            .build()

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = JSONObject()
                    .put("model", "models/$MODEL")
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", org.json.JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig",
                            JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Aoede")))))
                    .put("systemInstruction", JSONObject().put("parts",
                        org.json.JSONArray().put(JSONObject().put("text",
                            "You are Jarvis, a helpful voice assistant. Speak naturally and briefly. " +
                            (when (preferredLanguage) {
                                "Hindi" -> "Reply in Hindi. "
                                "English" -> "Reply in English. "
                                "Bengali" -> "Reply in Bengali. "
                                "Spanish" -> "Reply in Spanish. "
                                "French" -> "Reply in French. "
                                "German" -> "Reply in German. "
                                "Japanese" -> "Reply in Japanese. "
                                "Arabic" -> "Reply in Arabic. "
                                else -> "Detect the user's spoken language and reply in that language. "
                            }) +
                            "Let the user interrupt you at any time."))))
                    .put("inputAudioTranscription", JSONObject())
                    .put("outputAudioTranscription", JSONObject())
                webSocket.send(JSONObject().put("setup", setup).toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.has("setupComplete")) {
                        startAudioOutput()
                        startAudioCapture(webSocket)
                        onStatus("Live voice active — speak naturally.")
                    }

                    val serverContent = root.optJSONObject("serverContent")
                    if (serverContent != null) {
                        if (serverContent.optBoolean("interrupted")) flushAudio()
                        val inputText = serverContent.optJSONObject("inputTranscription")?.optString("text").orEmpty()
                        val outputText = serverContent.optJSONObject("outputTranscription")?.optString("text").orEmpty()
                        if (inputText.isNotBlank()) onTranscript("You: $inputText")
                        if (outputText.isNotBlank()) onTranscript("Jarvis: $outputText")

                        val parts = serverContent.optJSONObject("modelTurn")?.optJSONArray("parts")
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                                val encoded = inline.optString("data")
                                if (encoded.isNotBlank()) {
                                    val pcm = Base64.decode(encoded, Base64.DEFAULT)
                                    player?.write(pcm, 0, pcm.size)
                                }
                            }
                        }
                    }
                    val inputTranscript = root.optJSONObject("inputTranscription")?.optString("text").orEmpty()
                    val outputTranscript = root.optJSONObject("outputTranscription")?.optString("text").orEmpty()
                    if (inputTranscript.isNotBlank()) onTranscript("You: $inputTranscript")
                    if (outputTranscript.isNotBlank()) onTranscript("Jarvis: $outputTranscript")
                } catch (error: Exception) {
                    onStatus("Live audio message error: ${error.message ?: "unknown error"}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onStatus("Live voice connection failed: ${t.message ?: "network error"}")
                stop()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onStatus("Live voice disconnected.")
                stop()
            }
        })
    }

    private fun startAudioOutput() {
        try {
            val minBuffer = AudioTrack.getMinBufferSize(
                OUTPUT_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(OUTPUT_RATE)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OUTPUT_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
                .setBufferSizeInBytes(minBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            player = track
            track.play()
        } catch (error: Exception) {
            onStatus("Audio playback could not start: ${error.message ?: "audio error"}")
        }
    }

    private fun startAudioCapture(webSocket: WebSocket) {
        val minBuffer = AudioRecord.getMinBufferSize(
            INPUT_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            onStatus("This device does not support the required microphone format.")
            stop()
            return
        }

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            INPUT_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, 6400)
        )
        recorder = audioRecord
        audioRecord.startRecording()

        captureThread = Thread {
            val samples = ShortArray(1600) // about 100 ms at 16 kHz
            val bytes = ByteArray(samples.size * 2)
            while (running.get() && audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val count = audioRecord.read(samples, 0, samples.size)
                if (count <= 0) continue
                for (i in 0 until count) {
                    val value = samples[i].toInt()
                    bytes[i * 2] = (value and 0xff).toByte()
                    bytes[i * 2 + 1] = ((value shr 8) and 0xff).toByte()
                }
                val pcm = bytes.copyOf(count * 2)
                val audio = JSONObject()
                    .put("mimeType", "audio/pcm;rate=16000")
                    .put("data", Base64.encodeToString(pcm, Base64.NO_WRAP))
                val sent = webSocket.send(JSONObject()
                    .put("realtimeInput", JSONObject().put("audio", audio)).toString())
                if (!sent) break
            }
        }.apply {
            name = "Jarvis-Live-Microphone"
            start()
        }
    }

    private fun flushAudio() {
        try {
            player?.pause()
            player?.flush()
            player?.play()
        } catch (_: Exception) { }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try { socket?.close(1000, "User ended live voice") } catch (_: Exception) { }
        socket = null
        try { recorder?.stop() } catch (_: Exception) { }
        try { recorder?.release() } catch (_: Exception) { }
        recorder = null
        try { player?.pause() } catch (_: Exception) { }
        try { player?.flush() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
        captureThread = null
        onStatus("Live voice stopped.")
    }
}
