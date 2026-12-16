package com.renxing.hyperotp.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.renxing.hyperotp.HyperOtpApp
import com.renxing.hyperotp.core.HyperOsDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Rebinds [OtpNotificationListenerService] automatically after device reboot or app upgrade
 * when the in-app auto-start switch is enabled.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? HyperOtpApp ?: return@launch
                val settings = app.preferences.getSnapshot()
                if (!settings.serviceEnabled || !settings.autoStartOnBoot) {
                    Log.i(TAG, "Skip boot rebind: serviceEnabled=${settings.serviceEnabled}, autoStartOnBoot=${settings.autoStartOnBoot}")
                    return@launch
                }
                if (HyperOsDiagnostics.isNotificationListenerEnabled(context)) {
                    OtpNotificationListenerService.requestRebindService(context)
                    Log.i(TAG, "Requested NotificationListenerService rebind on $action")
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "HyperOtpBoot"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )

        fun setComponentEnabled(context: Context, enabled: Boolean) {
            val component = ComponentName(context, BootCompletedReceiver::class.java)
            val state = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                context.packageManager.setComponentEnabledSetting(
                    component,
                    state,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
