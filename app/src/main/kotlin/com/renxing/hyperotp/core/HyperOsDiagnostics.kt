package com.renxing.hyperotp.core

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.renxing.hyperotp.service.OtpNotificationListenerService
import io.github.d4viddf.hyperisland_kit.HyperIslandNotification

data class DeviceDiagnostics(
    val hyperOsVersion: String,
    val androidVersion: String,
    val isLiveUpdatesSupported: Boolean,
    val canPostPromotedNotifications: Boolean,
    val isIslandFeatureEnabled: Boolean,
    val canShowFocusNotification: Boolean?,
    val isNotificationListenerEnabled: Boolean,
    val isPostNotificationGranted: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
)

object HyperOsDiagnostics {

    private const val FOCUS_PROVIDER_URI = "content://miui.statusbar.notification.public"

    fun inspect(context: Context): DeviceDiagnostics {
        val osIncremental = getSystemProperty("ro.mi.os.version.incremental")
            .ifBlank { getSystemProperty("ro.miui.ui.version.name") }
            .ifBlank { Build.DISPLAY }

        val islandProp = getSystemProperty("persist.sys.feature.island") == "1" ||
            runCatching { HyperIslandNotification.isSupported(context) }.getOrDefault(false)

        val liveUpdatesSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
        val canPostPromoted = canPostPromotedNotifications(context)

        return DeviceDiagnostics(
            hyperOsVersion = osIncremental,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            isLiveUpdatesSupported = liveUpdatesSupported,
            canPostPromotedNotifications = canPostPromoted,
            isIslandFeatureEnabled = islandProp,
            canShowFocusNotification = queryCanShowFocus(context),
            isNotificationListenerEnabled = isNotificationListenerEnabled(context),
            isPostNotificationGranted = isPostNotificationGranted(context),
            isBatteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
        )
    }

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (enabledPackages.contains(context.packageName)) return true
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val target = ComponentName(context, OtpNotificationListenerService::class.java).flattenToString()
        return flat.split(':').any { it.equals(target, ignoreCase = true) || it.startsWith("${context.packageName}/") }
    }

    fun isPostNotificationGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun queryCanShowFocus(context: Context): Boolean? {
        return runCatching {
            val extras = Bundle().apply {
                putString("package", context.packageName)
            }
            val result = context.contentResolver.call(
                Uri.parse(FOCUS_PROVIDER_URI),
                "canShowFocus",
                null,
                extras,
            )
            result?.getBoolean("canShowFocus")
        }.getOrNull()
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openPromotedNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { context.startActivity(intent) }.isSuccess
            if (opened) return
        }
        openAppNotificationSettings(context)
    }

    fun openXiaomiAutoStartSettings(context: Context) {
        val miuiIntent = Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(miuiIntent) }.isSuccess
        if (!opened) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    @SuppressLint("PrivateApi")
    private fun getSystemProperty(key: String): String {
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getDeclaredMethod("get", String::class.java, String::class.java)
            method.invoke(null, key, "") as? String ?: ""
        }.getOrDefault("")
    }
}
