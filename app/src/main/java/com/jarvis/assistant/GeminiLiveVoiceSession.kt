package com.jarvis.assistant

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency, full-duplex Gemini Live audio session.
 * The microphone is opened only after the user explicitly starts Live Voice.
 */
internal class GeminiLiveVoiceSession(
    private val context: Context,
    private val apiKey: String,
    private val preferredLanguage: String,
    private val onStatus: (String) -> Unit,
    private val onTranscript: (String) -> Unit
) {
    companion object {
        // Current generally available Live voice model; the older 2.5 preview is near retirement.
        private const val MODEL = "gemini-3.8-live"
        private const val INPUT_RATE = 16_000
        private const val OUTPUT_RATE = 24_000
        private const val FRAME_SAMPLES = 320 // 20 ms at 16 kHz
    }

    private val running = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val playbackQueue = LinkedBlockingQueue<ByteArray>()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile private var socket: WebSocket? = null
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var player: AudioTrack? = null
    @Volatile private var captureThread: Thread? = null
    @Volatile private var playbackThread: Thread? = null
    @Volatile private var echoCanceler: AcousticEchoCanceler? = null
    @Volatile private var noiseSuppressor: NoiseSuppressor? = null
    @Volatile private var gainControl: AutomaticGainControl? = null
    @Volatile private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    @Volatile private var focusRequest: AudioFocusRequest? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        onStatus("Connecting to Jarvis Live…")
        try {
            previousAudioMode = audioManager.mode
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            requestAudioFocus()

            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val request = Request.Builder()
                .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$encodedKey")
                .build()

            socket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val languageInstruction = when (preferredLanguage.lowercase(Locale.ROOT)) {
                        "hindi" -> "Speak naturally in Hindi. You may understand Hinglish and respond in natural Hindi/Hinglish."
                        "english" -> "Speak naturally in English."
                        "bengali" -> "Speak naturally in Bengali."
                        "spanish" -> "Speak naturally in Spanish."
                        "french" -> "Speak naturally in French."
                        "german" -> "Speak naturally in German."
                        "japanese" -> "Speak naturally in Japanese."
                        "arabic" -> "Speak naturally in Arabic."
                        else -> "Detect the user's language and reply in that same language, including natural Hinglish when appropriate."
                    }
                    val instruction = """
                        You are Jarvis, a fast, capable, friendly voice assistant.
                        $languageInstruction
                        Keep spoken answers clear and conversational. Start with the direct answer.
                        Ask one short clarification only when truly necessary.
                        Listen continuously and let the user interrupt you naturally.
                        If the user says stop, stop speaking immediately. If the user asks to end voice chat, acknowledge briefly and wait.
                        Never claim you performed a phone action unless the app confirms it.
                    """.trimIndent()

                    val setup = JSONObject()
                        .put("model", "models/$MODEL")
                        .put("generationConfig", JSONObject()
                            .put("responseModalities", JSONArray().put("AUDIO"))
                            .put("speechConfig", JSONObject().put("voiceConfig",
                                JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Aoede")))))
                        .put("systemInstruction", JSONObject().put("parts",
                            JSONArray().put(JSONObject().put("text", instruction))))
                        .put("inputAudioTranscription", JSONObject())
                        .put("outputAudioTranscription", JSONObject())
                    if (!webSocket.send(JSONObject().put("setup", setup).toString())) {
                        stopWithStatus("Could not start voice chat: setup message was not sent.")
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val root = JSONObject(text)
                        if (root.has("setupComplete")) {
                            startAudioOutput()
                            startAudioCapture(webSocket)
                            onStatus("Live Voice is ready. Speak naturally.")
                        }

                        if (root.has("goAway")) {
                            onStatus("Refreshing the live connection soon…")
                        }

                        val serverContent = root.optJSONObject("serverContent")
                        if (serverContent != null) {
                            if (serverContent.optBoolean("interrupted")) flushAudio()

                            val inputText = serverContent.optJSONObject("inputTranscription")
                                ?.optString("text").orEmpty()
                            val outputText = serverContent.optJSONObject("outputTranscription")
                                ?.optString("text").orEmpty()
                            if (inputText.isNotBlank()) onTranscript("You: $inputText")
                            if (outputText.isNotBlank()) onTranscript("Jarvis: $outputText")

                            val parts = serverContent.optJSONObject("modelTurn")?.optJSONArray("parts")
                            if (parts != null) {
                                for (i in 0 until parts.length()) {
                                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                                    val encoded = inline.optString("data")
                                    if (encoded.isNotBlank()) {
                                        val pcm = Base64.decode(encoded, Base64.DEFAULT)
                                        if (pcm.isNotEmpty()) playbackQueue.offer(pcm)
                                    }
                                }
                            }
                            if (serverContent.optBoolean("turnComplete")) {
                                onStatus("Listening…")
                            }
                        }

                        val inputTranscript = root.optJSONObject("inputTranscription")?.optString("text").orEmpty()
                        val outputTranscript = root.optJSONObject("outputTranscription")?.optString("text").orEmpty()
                        if (inputTranscript.isNotBlank()) onTranscript("You: $inputTranscript")
                        if (outputTranscript.isNotBlank()) onTranscript("Jarvis: $outputTranscript")
                    } catch (error: Exception) {
                        onStatus("Live audio issue: ${error.message ?: "unknown error"}")
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    val detail = t.message ?: response?.message ?: "network error"
                    val code = response?.code?.let { " (HTTP $it)" }.orEmpty()
                    stopWithStatus("Voice chat connection failed$code: $detail")
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    stopWithStatus("Voice chat disconnected.")
                }
            })
        } catch (error: Exception) {
            stopWithStatus("Could not start Live Voice: ${error.message ?: "audio setup error"}")
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build())
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS) onStatus("Audio focus lost.")
                }
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun startAudioOutput() {
        try {
            val minBuffer = AudioTrack.getMinBufferSize(
                OUTPUT_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            require(minBuffer > 0) { "Audio output is not supported on this device." }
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
                .setBufferSizeInBytes(maxOf(minBuffer * 2, OUTPUT_RATE / 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            player = track
            track.play()

            playbackThread = Thread {
                while (running.get()) {
                    try {
                        val chunk = playbackQueue.poll(250, TimeUnit.MILLISECONDS) ?: continue
                        var offset = 0
                        while (running.get() && offset < chunk.size) {
                            val written = track.write(chunk, offset, chunk.size - offset, AudioTrack.WRITE_BLOCKING)
                            if (written <= 0) break
                            offset += written
                        }
                    } catch (_: InterruptedException) {
                        break
                    } catch (error: Exception) {
                        if (running.get()) onStatus("Audio playback issue: ${error.message ?: "playback error"}")
                    }
                }
            }.apply { name = "Jarvis-Live-Audio-Playback"; start() }
        } catch (error: Exception) {
            onStatus("Audio playback could not start: ${error.message ?: "audio error"}")
            stopWithStatus("Live Voice stopped because audio output failed.")
        }
    }

    private fun startAudioCapture(webSocket: WebSocket) {
        val minBuffer = AudioRecord.getMinBufferSize(
            INPUT_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            stopWithStatus("This device does not support the required microphone format.")
            return
        }

        try {
            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer * 3, FRAME_SAMPLES * 2 * 10)
            )
            check(audioRecord.state == AudioRecord.STATE_INITIALIZED) { "Microphone could not be initialized." }
            recorder = audioRecord

            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(audioRecord.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(audioRecord.audioSessionId)?.apply { enabled = true }
            }
            if (AutomaticGainControl.isAvailable()) {
                gainControl = AutomaticGainControl.create(audioRecord.audioSessionId)?.apply { enabled = true }
            }

            audioRecord.startRecording()
            check(audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone did not start." }

            captureThread = Thread {
                val samples = ShortArray(FRAME_SAMPLES)
                while (running.get() && audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val count = audioRecord.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
                    if (count <= 0) continue
                    val pcm = ByteArray(count * 2)
                    for (i in 0 until count) {
                        val sample = samples[i].toInt()
                        pcm[i * 2] = (sample and 0xff).toByte()
                        pcm[i * 2 + 1] = ((sample shr 8) and 0xff).toByte()
                    }
                    val audio = JSONObject()
                        .put("mimeType", "audio/pcm;rate=16000")
                        .put("data", Base64.encodeToString(pcm, Base64.NO_WRAP))
                    if (!webSocket.send(JSONObject()
                            .put("realtimeInput", JSONObject().put("audio", audio)).toString())) {
                        break
                    }
                }
            }.apply { name = "Jarvis-Live-Microphone"; start() }
        } catch (error: Exception) {
            stopWithStatus("Microphone could not start: ${error.message ?: "audio error"}")
        }
    }

    private fun flushAudio() {
        playbackQueue.clear()
        try {
            player?.pause()
            player?.flush()
            player?.play()
        } catch (_: Exception) { }
    }

    private fun stopWithStatus(message: String) {
        if (!running.getAndSet(false)) return
        cleanup()
        onStatus(message)
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try { socket?.close(1000, "User ended live voice") } catch (_: Exception) { }
        cleanup()
        onStatus("Live voice stopped.")
    }

    private fun cleanup() {
        try { recorder?.stop() } catch (_: Exception) { }
        try { recorder?.release() } catch (_: Exception) { }
        recorder = null

        try { echoCanceler?.release() } catch (_: Exception) { }
        try { noiseSuppressor?.release() } catch (_: Exception) { }
        try { gainControl?.release() } catch (_: Exception) { }
        echoCanceler = null
        noiseSuppressor = null
        gainControl = null

        playbackQueue.clear()
        try { player?.pause() } catch (_: Exception) { }
        try { player?.flush() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null

        captureThread?.interrupt()
        playbackThread?.interrupt()
        captureThread = null
        playbackThread = null
        socket = null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) { }
        try { audioManager.mode = previousAudioMode } catch (_: Exception) { }
    }
}
