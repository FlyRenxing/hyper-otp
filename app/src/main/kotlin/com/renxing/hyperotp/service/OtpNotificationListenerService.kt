package com.renxing.hyperotp.service

import android.app.Notification
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.renxing.hyperotp.HyperOtpApp
import com.renxing.hyperotp.core.HyperIslandOtpNotifier
import com.renxing.hyperotp.core.VerificationCodeExtractor
import com.renxing.hyperotp.data.OtpRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OtpNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastKey: String? = null

    @Volatile
    private var lastTimestampMs: Long = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        Log.i(TAG, "Notification listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        Log.w(TAG, "Notification listener disconnected")
    }

    override fun onDestroy() {
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        // Skip ongoing silent foreground service banners
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val combinedBody = extractNotificationBody(extras)
        val combinedText = listOf(title, combinedBody)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (combinedText.isBlank()) return

        serviceScope.launch {
            val prefs = (application as HyperOtpApp).preferences
            val settings = prefs.getSnapshot()
            if (!settings.serviceEnabled) return@launch
            if (pkg !in settings.monitoredPackages) return@launch

            val extracted = VerificationCodeExtractor.extract(
                text = combinedText,
                fallbackSender = title.takeIf { it.isNotBlank() },
            ) ?: return@launch

            val now = System.currentTimeMillis()
            val dedupeKey = "$pkg:${extracted.code}"
            if (dedupeKey == lastKey && (now - lastTimestampMs) < DEDUPE_WINDOW_MS) {
                return@launch
            }
            lastKey = dedupeKey
            lastTimestampMs = now

            val appName = resolveAppLabel(pkg)
            val senderLabel = extracted.senderLabel?.take(16) ?: appName
            val snippet = combinedBody.ifBlank { title }.replace('\n', ' ').trim().take(120)

            var autoCopied = false
            if (settings.autoCopyEnabled) {
                copyToClipboard(extracted.code)
                autoCopied = true
            }

            prefs.addOtpRecord(
                OtpRecord(
                    id = now,
                    code = extracted.code,
                    senderLabel = senderLabel,
                    sourceAppName = appName,
                    sourcePackage = pkg,
                    snippet = snippet,
                    timestampMs = now,
                    copied = autoCopied,
                ),
            )

            HyperIslandOtpNotifier.showOtpIsland(
                context = this@OtpNotificationListenerService,
                code = extracted.code,
                senderLabel = senderLabel,
                sourceAppName = appName,
                snippet = snippet,
                autoCopied = autoCopied,
                settings = settings,
            )
        }
    }

    private fun extractNotificationBody(extras: Bundle): String {
        val parts = linkedSetOf<String>()

        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }

        // Handle Android MessagingStyle notifications (used by OpenBubbles & modern messaging apps)
        @Suppress("DEPRECATION")
        val rawMessages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
        } else {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.filterIsInstance<Bundle>()?.toTypedArray()
        }
        rawMessages?.lastOrNull()?.let { msgBundle ->
            msgBundle.getCharSequence("text")?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        }

        // Also check EXTRA_TEXT_LINES (InboxStyle)
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.lastOrNull()?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }

        return parts.joinToString("\n")
    }

    private fun copyToClipboard(code: String) {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Verification Code", code))
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    companion object {
        private const val TAG = "HyperOtpListener"
        private const val DEDUPE_WINDOW_MS = 15_000L

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun requestRebindService(context: Context) {
            runCatching {
                requestRebind(ComponentName(context, OtpNotificationListenerService::class.java))
            }
        }
    }
}
