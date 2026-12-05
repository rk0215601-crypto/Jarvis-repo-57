package com.jarvis.assistant

import android.content.Context
import android.content.Intent

/**
 * Opens an app already installed on the device.
 * Only launches an app after the user explicitly asks Jarvis to open it.
 */
internal object InstalledAppLauncher {
    fun open(context: Context, requestedName: String): String {
        val query = requestedName.trim().lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (query.isBlank()) return "App ka naam batao. Example: Open YouTube."

        return try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = context.packageManager.queryIntentActivities(launcherIntent, 0)
            val candidate = matches
                .mapNotNull { info ->
                    val label = info.loadLabel(context.packageManager)?.toString()?.trim().orEmpty()
                    if (label.isBlank() || info.activityInfo.packageName == context.packageName) null
                    else Triple(label, info.activityInfo.packageName, info.activityInfo.name)
                }
                .distinctBy { it.second }
                .sortedBy { it.first.length }
                .firstOrNull { (label, _, _) ->
                    val normalized = label.lowercase()
                        .replace(Regex("[^a-z0-9 ]"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    normalized == query || normalized.startsWith(query) ||
                        query.startsWith(normalized) || normalized.contains(query)
                }

            if (candidate == null) {
                "Mujhe '$requestedName' app nahi mili. App install hai to uska exact naam bolo."
            } else {
                val (label, packageName, activityName) = candidate
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                    ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(packageName, activityName)
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                "$label open kar raha hoon."
            }
        } catch (error: Exception) {
            "App open nahi ho payi: ${error.message ?: "Android ne launch rok diya."}"
        }
    }
}
