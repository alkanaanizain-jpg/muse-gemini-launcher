package com.museagent.launcher.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.museagent.launcher.MainActivity
import com.museagent.launcher.ai.AgentAction
import com.museagent.launcher.system.AppManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AgentAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AgentAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _geminiLiveActive = MutableStateFlow(false)
        val geminiLiveActive: StateFlow<Boolean> = _geminiLiveActive.asStateFlow()

        @Volatile
        private var pendingGeminiWatchDeadlineMs: Long = 0L

        @Volatile
        private var shouldAutoReturnHome: Boolean = true

        @Volatile
        private var liveButtonClickedForSession: Boolean = false

        fun armGeminiLiveWatch(autoReturn: Boolean) {
            shouldAutoReturnHome = autoReturn
            liveButtonClickedForSession = false
            pendingGeminiWatchDeadlineMs = System.currentTimeMillis() + 18_000L
        }

        fun clearGeminiLiveWatch() {
            pendingGeminiWatchDeadlineMs = 0L
            _geminiLiveActive.value = false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        val now = System.currentTimeMillis()
        val isGeminiWindow = pkg == AppManager.GEMINI_PACKAGE || pkg == AppManager.GOOGLE_APP_PACKAGE
        if (isGeminiWindow && now <= pendingGeminiWatchDeadlineMs) {
            handleGeminiWindow()
        }
    }

    private fun handleGeminiWindow() {
        val root = rootInActiveWindow ?: return

        // If Gemini opened to the chat screen instead of Live mode, look for the Gemini Live button
        if (!liveButtonClickedForSession) {
            val liveHints = listOf(
                "gemini live",
                "go live",
                "start live",
                "live",
                "تحدث مباشرة",
                "مباشر",
                "المحادثة المباشرة"
            )
            val liveNode = findNodeByTextOrDesc(root, liveHints)
            if (liveNode != null) {
                liveButtonClickedForSession = true
                clickNodeOrParent(liveNode)
            }
        }

        // Detect active Gemini Live session controls so we can return to Muse Launcher cleanly
        val activeHints = listOf(
            "end",
            "hold",
            "pause",
            "mute",
            "listening",
            "speaking",
            "إنهاء",
            "إيقاف مؤقت",
            "كتم"
        )
        val isLiveScreen = findNodeByTextOrDesc(root, activeHints) != null || liveButtonClickedForSession
        if (isLiveScreen) {
            _geminiLiveActive.value = true
            if (shouldAutoReturnHome) {
                pendingGeminiWatchDeadlineMs = 0L
                returnToLauncher()
            }
        }
    }

    fun returnToLauncher() {
        val homeHandled = performGlobalAction(GLOBAL_ACTION_HOME)
        if (!homeHandled) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(intent) }
        }
    }

    fun captureScreenSummary(maxNodes: Int = 55): String {
        val root = rootInActiveWindow ?: return "لا توجد نافذة نشطة حالياً."
        val lines = mutableListOf<String>()
        traverseNodes(root, 0, lines, maxNodes)
        return if (lines.isEmpty()) "الشاشة فارغة." else lines.joinToString("\n")
    }

    private fun traverseNodes(
        node: AccessibilityNodeInfo?,
        depth: Int,
        out: MutableList<String>,
        maxNodes: Int
    ) {
        if (node == null || out.size >= maxNodes || depth > 10) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val isActionable = node.isClickable || node.isEditable
        if (text.isNotEmpty() || desc.isNotEmpty() || isActionable) {
            val cls = node.className?.toString()?.substringAfterLast('.') ?: "View"
            val flags = buildString {
                if (node.isClickable) append("[قابل للنقر]")
                if (node.isEditable) append("[حقل كتابة]")
            }
            val label = listOf(text, desc).filter { it.isNotEmpty() }.joinToString(" / ")
            if (label.isNotEmpty() || node.isEditable) {
                out.add("$cls $flags: ${label.take(80)}")
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxNodes) break
            traverseNodes(node.getChild(i), depth + 1, out, maxNodes)
        }
    }

    suspend fun executeActions(actions: List<AgentAction>, appManager: AppManager): String {
        val logs = mutableListOf<String>()
        for (action in actions) {
            when (action) {
                is AgentAction.OpenApp -> {
                    val ok = appManager.launchAppByNameOrPackage(action.appNameOrPackage)
                    logs.add(if (ok) "تم فتح ${action.appNameOrPackage}" else "تعذر إيجاد ${action.appNameOrPackage}")
                    delay(900L)
                }
                is AgentAction.TapText -> {
                    val root = rootInActiveWindow
                    val target = root?.let { findNodeByTextOrDesc(it, listOf(action.targetText)) }
                    val ok = if (target != null) clickNodeOrParent(target) else false
                    logs.add(if (ok) "تم الضغط على ${action.targetText}" else "لم أجد ${action.targetText} على الشاشة")
                    delay(600L)
                }
                is AgentAction.InputText -> {
                    val root = rootInActiveWindow
                    val ok = if (root != null) setTextOnEditable(root, action.targetHintOrId, action.text) else false
                    logs.add(if (ok) "تمت كتابة النص" else "لم أجد حقل كتابة مناسب")
                    delay(500L)
                }
                AgentAction.ScrollDown -> {
                    performSwipe(isDown = true)
                    logs.add("تم التمرير للأسفل")
                    delay(500L)
                }
                AgentAction.ScrollUp -> {
                    performSwipe(isDown = false)
                    logs.add("تم التمرير للأعلى")
                    delay(500L)
                }
                AgentAction.GoBack -> {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    logs.add("رجوع")
                    delay(400L)
                }
                AgentAction.GoHome -> {
                    returnToLauncher()
                    logs.add("عودة للرئيسية")
                    delay(400L)
                }
                is AgentAction.WaitMs -> {
                    delay(action.millis)
                }
                AgentAction.Done -> {
                    break
                }
            }
        }
        return logs.joinToString(" • ")
    }

    private fun findNodeByTextOrDesc(
        root: AccessibilityNodeInfo,
        queries: List<String>
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (queries.any { q ->
                    val ql = q.lowercase()
                    text.contains(ql) || desc.contains(ql)
                }
            ) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var steps = 0
        while (current != null && steps < 5) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            steps++
        }
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) {
            return tapCoordinates(bounds.exactCenterX(), bounds.exactCenterY())
        }
        return false
    }

    private fun setTextOnEditable(
        root: AccessibilityNodeInfo,
        hintFilter: String,
        value: String
    ): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var fallbackEditable: AccessibilityNodeInfo? = null
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable) {
                if (fallbackEditable == null) fallbackEditable = node
                val hint = (node.hintText?.toString().orEmpty() + " " + node.text?.toString().orEmpty() +
                    " " + node.contentDescription?.toString().orEmpty()).lowercase()
                if (hintFilter.isBlank() || hint.contains(hintFilter.lowercase())) {
                    return applyText(node, value)
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return fallbackEditable?.let { applyText(it, value) } ?: false
    }

    private fun applyText(node: AccessibilityNodeInfo, value: String): Boolean {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun tapCoordinates(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun performSwipe(isDown: Boolean) {
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val startY = if (isDown) dm.heightPixels * 0.72f else dm.heightPixels * 0.28f
        val endY = if (isDown) dm.heightPixels * 0.28f else dm.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }
}
