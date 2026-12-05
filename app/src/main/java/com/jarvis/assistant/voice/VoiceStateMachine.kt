package com.jarvis.assistant.voice

import android.util.Log

/**
 * Coordinates the voice conversation lifecycle.
 *
 * Adapted from the MIT-licensed AI Assistant for Android project:
 * https://github.com/souravanand001/ai-assistant-android
 *
 * This controller is intentionally separate from the current Activity.
 * Wire its callbacks to the app's speech recognizer and TextToSpeech engine
 * after validating the integration on a real device.
 */
class VoiceStateMachine(
    private val handsFree: Boolean,
    private val callback: StateCallback
) {
    interface StateCallback {
        fun onListening()
        fun onProcessing()
        fun onBotSpeaking()
        fun onIdle()
        fun stopTtsPlayback()
        fun onMicReady(ready: Boolean)
    }

    private var state: VoiceState = VoiceState.IDLE
    private var lastTtsStartTime: Long = 0L

    @Synchronized
    fun currentState(): VoiceState = state

    @Synchronized
    fun startListening() {
        if (state != VoiceState.IDLE) return
        state = VoiceState.LISTENING
        callback.onMicReady(true)
        callback.onListening()
        log("IDLE -> LISTENING")
    }

    @Synchronized
    fun stopListening() {
        if (state == VoiceState.IDLE) return
        state = VoiceState.IDLE
        callback.onMicReady(false)
        callback.onIdle()
        log("Stopped -> IDLE")
    }

    /**
     * Call when voice activity is detected. If the assistant is speaking,
     * a short echo-protection window avoids treating speaker echo as input.
     */
    @Synchronized
    fun onSpeechDetected() {
        when (state) {
            VoiceState.BOT_SPEAKING -> {
                val elapsed = System.currentTimeMillis() - lastTtsStartTime
                if (elapsed < ECHO_GUARD_MS) return

                callback.stopTtsPlayback()
                state = VoiceState.LISTENING
                callback.onMicReady(true)
                callback.onListening()
                log("BOT_SPEAKING -> LISTENING (interrupted)")
            }
            VoiceState.LISTENING -> Unit
            else -> Unit
        }
    }

    @Synchronized
    fun onSpeechFinished() {
        if (state != VoiceState.LISTENING) return
        state = VoiceState.PROCESSING
        callback.onMicReady(false)
        callback.onProcessing()
        log("LISTENING -> PROCESSING")
    }

    @Synchronized
    fun onTtsStarted() {
        lastTtsStartTime = System.currentTimeMillis()
        if (state != VoiceState.PROCESSING && state != VoiceState.LISTENING) return
        state = VoiceState.BOT_SPEAKING
        callback.onBotSpeaking()
        log("-> BOT_SPEAKING")
    }

    @Synchronized
    fun onTtsFinished() {
        if (state != VoiceState.BOT_SPEAKING) return
        if (handsFree) {
            state = VoiceState.LISTENING
            callback.onMicReady(true)
            callback.onListening()
            log("BOT_SPEAKING -> LISTENING (hands-free)")
        } else {
            state = VoiceState.IDLE
            callback.onMicReady(false)
            callback.onIdle()
            log("BOT_SPEAKING -> IDLE")
        }
    }

    private fun log(message: String) {
        Log.d(TAG, message)
    }

    private companion object {
        const val TAG = "JarvisVoiceState"
        const val ECHO_GUARD_MS = 300L
    }
}
