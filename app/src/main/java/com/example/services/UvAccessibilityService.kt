package com.example.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.UvApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PendingAccessibilityAction {
    WHATSAPP_SEND,
    WHATSAPP_VOICE_CALL,
    WHATSAPP_VIDEO_CALL,
    YOUTUBE_OPEN_FIRST_NON_AD
}

data class ArmedCommand(
    val action: PendingAccessibilityAction,
    val armedAtMillis: Long = System.currentTimeMillis(),
    val ttlMillis: Long = 15_000L
) {
    fun isValid(): Boolean = (System.currentTimeMillis() - armedAtMillis) <= ttlMillis
}

/**
 * Performs UI actions ONLY immediately after an explicit voice command arms a short-lived token.
 * Supports: WhatsApp Send, WhatsApp Voice/Video Call, opening first non-ad YouTube video, scrolling.
 */
class UvAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        (application as? UvApplication)?.container?.repository
            ?.log("INFO", "Accessibility", "UvAccessibilityService connected")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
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
        val cmd = pendingCommand ?: return
        if (!cmd.isValid()) {
            pendingCommand = null
            return
        }
        val pkg = event?.packageName?.toString() ?: return
        val root = rootInActiveWindow ?: return

        val handled = when (cmd.action) {
            PendingAccessibilityAction.WHATSAPP_SEND -> {
                if (pkg.startsWith("com.whatsapp")) {
                    tryClickWhatsAppSend(root)
                } else false
            }
            PendingAccessibilityAction.WHATSAPP_VOICE_CALL -> {
                if (pkg.startsWith("com.whatsapp")) {
                    tryClickByDescOrId(
                        root,
                        ids = listOf("com.whatsapp:id/menuitem_call", "com.whatsapp.w4b:id/menuitem_call"),
                        descKeywords = listOf("voice call", "audio call", "call")
                    )
                } else false
            }
            PendingAccessibilityAction.WHATSAPP_VIDEO_CALL -> {
                if (pkg.startsWith("com.whatsapp")) {
                    tryClickByDescOrId(
                        root,
                        ids = listOf("com.whatsapp:id/menuitem_video_call", "com.whatsapp.w4b:id/menuitem_video_call"),
                        descKeywords = listOf("video call")
                    )
                } else false
            }
            PendingAccessibilityAction.YOUTUBE_OPEN_FIRST_NON_AD -> {
                if (pkg == "com.google.android.youtube") {
                    tryOpenFirstNonAdYouTubeVideo(root)
                } else false
            }
        }

        if (handled) {
            val doneAction = cmd.action
            pendingCommand = null
            lastActionConfirmation = "${doneAction.name} executed at ${System.currentTimeMillis()}"
            (application as? UvApplication)?.container?.repository
                ?.log("TOOL", "Accessibility", "Executed $doneAction on $pkg")
        }
    }

    private fun tryClickWhatsAppSend(root: AccessibilityNodeInfo): Boolean {
        return tryClickByDescOrId(
            root,
            ids = listOf("com.whatsapp:id/send", "com.whatsapp.w4b:id/send"),
            descKeywords = listOf("send", "भेजें")
        )
    }

    private fun tryClickByDescOrId(
        root: AccessibilityNodeInfo,
        ids: List<String>,
        descKeywords: List<String>
    ): Boolean {
        for (id in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) {
                for (node in nodes) {
                    if (node.isEnabled && node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true
                    }
                }
            }
        }
        return findAndClickRecursive(root) { node ->
            val desc = node.contentDescription?.toString()?.lowercase() ?: return@findAndClickRecursive false
            // Exclude "voice message" / "record" when looking for Send
            if (descKeywords.contains("send") && desc.contains("voice")) return@findAndClickRecursive false
            if (descKeywords.contains("voice call") && desc.contains("video")) return@findAndClickRecursive false
            descKeywords.any { kw -> desc == kw || desc.startsWith(kw) }
        }
    }

    private fun tryOpenFirstNonAdYouTubeVideo(root: AccessibilityNodeInfo): Boolean {
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root) { node ->
            if (node.isClickable) {
                val desc = node.contentDescription?.toString()?.lowercase() ?: ""
                val text = node.text?.toString()?.lowercase() ?: ""
                val combined = "$desc $text"
                val isAd = combined.contains("sponsored") ||
                    combined.contains("ad ·") ||
                    combined.contains("advertisement") ||
                    combined.contains("विज्ञापन") ||
                    combined.contains("install app") ||
                    combined.contains("visit site")
                val looksLikeVideo = (desc.contains("minutes") || desc.contains("seconds") ||
                    desc.contains("views") || desc.contains("ago") || desc.contains("play video")) &&
                    !combined.contains("shorts")
                if (looksLikeVideo && !isAd && !hasAdDescendant(node)) {
                    candidates.add(node)
                }
            }
        }
        val first = candidates.firstOrNull() ?: return false
        return first.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun hasAdDescendant(node: AccessibilityNodeInfo): Boolean {
        var foundAd = false
        collectNodes(node) { child ->
            if (foundAd) return@collectNodes
            val label = "${child.text ?: ""} ${child.contentDescription ?: ""}".lowercase()
            if (label.contains("sponsored") || label.contains("ad ·") || label.contains("विज्ञापन")) {
                foundAd = true
            }
        }
        return foundAd
    }

    private fun findAndClickRecursive(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (node == null) return false
        if (predicate(node)) {
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                parent = parent.parent
            }
        }
        for (i in 0 until node.childCount) {
            if (findAndClickRecursive(node.getChild(i), predicate)) return true
        }
        return false
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, visitor: (AccessibilityNodeInfo) -> Unit) {
        if (node == null) return
        visitor(node)
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), visitor)
        }
    }

    fun performScroll(scrollDown: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels * 0.5f
        val startY = if (scrollDown) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
        val endY = if (scrollDown) metrics.heightPixels * 0.26f else metrics.heightPixels * 0.74f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 320))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        private var instance: UvAccessibilityService? = null

        @Volatile
        private var pendingCommand: ArmedCommand? = null

        @Volatile
        var lastActionConfirmation: String? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun armCommand(action: PendingAccessibilityAction, ttlMillis: Long = 15_000L) {
            pendingCommand = ArmedCommand(action = action, ttlMillis = ttlMillis)
        }

        fun clearCommand() {
            pendingCommand = null
        }

        fun scroll(scrollDown: Boolean): Boolean {
            return instance?.performScroll(scrollDown) ?: false
        }

        fun isServiceEnabled(context: Context): Boolean {
            if (_isConnected.value && instance != null) return true
            val expected = "${context.packageName}/${UvAccessibilityService::class.java.canonicalName}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }
    }
}
