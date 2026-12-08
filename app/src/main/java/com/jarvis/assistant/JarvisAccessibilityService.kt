package com.jarvis.assistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * User-enabled accessibility bridge. It does not monitor or act until the user
 * enables the service in Android Settings and explicitly requests an action.
 */
class JarvisAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally do not collect or upload background screen content.
    }

    override fun onInterrupt() = Unit

    fun visibleUiSummary(): String {
        val root = rootInActiveWindow ?: return "No accessible screen is available."
        val lines = mutableListOf<String>()
        collectLabels(root, lines, 0)
        return lines.take(80).joinToString("\n").ifBlank { "No readable labels found." }
    }

    private fun collectLabels(node: AccessibilityNodeInfo, out: MutableList<String>, depth: Int) {
        if (depth > 12 || out.size >= 80) return
        val label = (node.text ?: node.contentDescription)?.toString()?.trim()
        if (!label.isNullOrBlank()) out += label.take(160)
        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { child ->
                collectLabels(child, out, depth + 1)
                child.recycle()
            }
        }
    }

    /** Only taps a visible, uniquely matching label. No destructive action is inferred. */
    fun tapVisibleLabel(label: String): Boolean {
        if (label.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(label)
        val clickable = matches.firstOrNull { it.isVisibleToUser && (it.isClickable || it.parent?.isClickable == true) }
        val target = if (clickable?.isClickable == true) clickable else clickable?.parent
        val success = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        matches.forEach { it.recycle() }
        root.recycle()
        return success
    }
}
