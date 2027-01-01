package com.slora.ai.automation

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional accessibility service. Disabled until the user enables it in Android settings.
 * It reads the screen only while a user-started task runs. It never stores screen text,
 * never reads password fields, and never grants permissions or dismisses system dialogs.
 */
class PhoneControlService : AccessibilityService() {

    companion object {
        private const val MAX_NODES = 1500

        @Volatile
        var instance: PhoneControlService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty. SLORA does not monitor or record screen content in the background.
    }

    override fun onInterrupt() {
        // System interruption. Tasks are cancelled by the controller on their own timeouts.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findNode(root) { it.isScrollable } ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return node.performAction(action)
    }

    fun click(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findNode(root) { n ->
            !n.isPassword && n.isVisibleToUser &&
                (n.text?.toString()?.contains(label, ignoreCase = true) == true ||
                    n.contentDescription?.toString()?.contains(label, ignoreCase = true) == true)
        } ?: return false
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) {
            target = target.parent
        }
        return target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    fun openApp(name: String): Boolean {
        val pm = packageManager
        val wanted = name.trim()
        val launchers = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            0,
        )
        val match = launchers.firstOrNull { it.loadLabel(pm).toString().equals(wanted, ignoreCase = true) }
            ?: launchers.firstOrNull { it.loadLabel(pm).toString().contains(wanted, ignoreCase = true) }
            ?: return false
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return true
    }

    /** Breadth-first search with a node cap so a huge window cannot stall the service. */
    private fun findNode(root: AccessibilityNodeInfo, match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (match(node)) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }
}
