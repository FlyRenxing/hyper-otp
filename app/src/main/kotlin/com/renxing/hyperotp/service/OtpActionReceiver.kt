package com.renxing.hyperotp.service

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.renxing.hyperotp.HyperOtpApp
import com.renxing.hyperotp.core.HyperIslandOtpNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OtpActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            HyperIslandOtpNotifier.OTP_NOTIFICATION_ID,
        )

        when (intent.action) {
            ACTION_COPY_OTP -> {
                val code = intent.getStringExtra(EXTRA_CODE)?.takeIf { it.isNotBlank() } ?: return
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("Verification Code", code))
                Toast.makeText(context, "已复制验证码 $code", Toast.LENGTH_SHORT).show()

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val prefs = (context.applicationContext as HyperOtpApp).preferences
                        prefs.markCodeCopied(code)
                        val settings = prefs.getSnapshot()
                        if (settings.dismissAfterCopy) {
                            HyperIslandOtpNotifier.showCopiedConfirmation(context, code, settings.islandMode)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_DISMISS_OTP -> {
                HyperIslandOtpNotifier.cancelOtpIsland(context, notificationId)
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "com.renxing.hyperotp.ACTION_COPY_OTP"
        const val ACTION_DISMISS_OTP = "com.renxing.hyperotp.ACTION_DISMISS_OTP"
        const val EXTRA_CODE = "extra_code"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
