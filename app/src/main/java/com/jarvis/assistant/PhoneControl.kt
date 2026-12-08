package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity

/** Executes only explicit, allow-listed navigation/settings commands. */
internal object PhoneControl {
    fun execute(context: Context, raw: String): String? {
        val command = raw.trim().lowercase()
        return try {
            when (command) {
                "go back", "back", "peeche jao", "wapas jao" -> {
                    val activity = context as? ComponentActivity ?: return "Back navigation is unavailable here."
                    activity.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
                    "Going back."
                }
                "go home", "home screen", "home jao", "ghar jao" -> {
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    "Opening the Home screen."
                }
                "open settings", "settings kholo", "settings khol do" -> open(context, Settings.ACTION_SETTINGS, "Opening Android Settings.")
                "open wi-fi settings", "open wifi settings", "wifi settings kholo", "wi-fi settings kholo" -> open(context, Settings.ACTION_WIFI_SETTINGS, "Opening Wi-Fi settings.")
                "open bluetooth settings", "bluetooth settings kholo" -> open(context, Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings.")
                "open display settings", "display settings kholo" -> open(context, Settings.ACTION_DISPLAY_SETTINGS, "Opening Display settings.")
                "open sound settings", "sound settings kholo" -> open(context, Settings.ACTION_SOUND_SETTINGS, "Opening Sound settings.")
                "enable accessibility", "accessibility kholo", "accessibility settings" -> open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS, "Enable Jarvis UI Assistant in Accessibility settings.")
                "start screen sharing", "share screen", "screen share chalu karo" -> {
                    context.startActivity(Intent(context, ScreenShareActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Android will ask you to approve screen sharing."
                }
                "stop screen sharing", "screen share band karo" -> {
                    ScreenCaptureService.stop(context)
                    "Screen sharing stopped."
                }
                else -> null
            }
        } catch (_: Exception) {
            "Android could not open that screen. Try opening it manually in Settings."
        }
    }

    private fun open(context: Context, action: String, message: String): String {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return message
    }
}
