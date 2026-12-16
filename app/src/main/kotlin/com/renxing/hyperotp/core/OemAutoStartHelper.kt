package com.renxing.hyperotp.core

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

enum class DeviceBrand(
    val displayName: String,
    val romDisplayName: String,
    val autoStartTip: String,
) {
    XIAOMI(
        displayName = "小米 / Redmi / POCO",
        romDisplayName = "HyperOS / MIUI",
        autoStartTip = "请在「应用管理 → 自启动」中允许灵动验证码自启动，并将省电策略设为无限制",
    ),
    HUAWEI(
        displayName = "华为",
        romDisplayName = "HarmonyOS / EMUI",
        autoStartTip = "请在「应用启动管理」中关闭自动管理，并开启「允许自启动」与「允许后台活动」",
    ),
    HONOR(
        displayName = "荣耀",
        romDisplayName = "MagicOS",
        autoStartTip = "请在「应用启动管理」中关闭自动管理，开启「允许自启动」和「允许后台活动」",
    ),
    OPPO(
        displayName = "OPPO / 一加 / 真我",
        romDisplayName = "ColorOS / OxygenOS / Realme UI",
        autoStartTip = "请在「应用管理 → 允许自启动」中开启自启动，并在耗电管理中允许完全后台行为",
    ),
    VIVO(
        displayName = "vivo / iQOO",
        romDisplayName = "OriginOS / FuntouchOS",
        autoStartTip = "请在「i 管家 → 应用管理 → 权限管理 → 自启动」中允许灵动验证码自启动",
    ),
    SAMSUNG(
        displayName = "三星",
        romDisplayName = "One UI",
        autoStartTip = "请在「电池 → 后台使用限制」中将灵动验证码移出休眠应用并设为不受限制",
    ),
    MEIZU(
        displayName = "魅族",
        romDisplayName = "Flyme",
        autoStartTip = "请在「手机管家 → 权限管理 → 后台管理」中设为允许后台运行与自启动",
    ),
    LENOVO(
        displayName = "联想 / 摩托罗拉",
        romDisplayName = "ZUI / MyUX",
        autoStartTip = "请在系统应用权限或电池管理中允许后台自启动与无限制耗电",
    ),
    NUBIA(
        displayName = "努比亚 / 红魔",
        romDisplayName = "MyOS / RedMagic OS",
        autoStartTip = "请在「手机管家 → 自启动管理」中允许自启动并关闭后台清理限制",
    ),
    ASUS(
        displayName = "华硕",
        romDisplayName = "ZenUI / ROG UI",
        autoStartTip = "请在「智能管家 → 自启动管理」中允许灵动验证码自启动",
    ),
    GENERIC(
        displayName = "原生 Android / 其他品牌",
        romDisplayName = "Android",
        autoStartTip = "请在系统「应用信息 → 电池」中设为不受限制，以保证开机后稳定监听通知",
    ),
}

object OemAutoStartHelper {

    fun detectBrand(): DeviceBrand {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val combined = "$manufacturer $brand"

        return when {
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") || combined.contains("blackshark") -> DeviceBrand.XIAOMI
            combined.contains("honor") -> DeviceBrand.HONOR
            combined.contains("huawei") -> DeviceBrand.HUAWEI
            combined.contains("oppo") || combined.contains("oneplus") || combined.contains("realme") -> DeviceBrand.OPPO
            combined.contains("vivo") || combined.contains("iqoo") -> DeviceBrand.VIVO
            combined.contains("samsung") -> DeviceBrand.SAMSUNG
            combined.contains("meizu") -> DeviceBrand.MEIZU
            combined.contains("lenovo") || combined.contains("motorola") -> DeviceBrand.LENOVO
            combined.contains("nubia") || combined.contains("zte") -> DeviceBrand.NUBIA
            combined.contains("asus") -> DeviceBrand.ASUS
            else -> DeviceBrand.GENERIC
        }
    }

    fun detectRomVersion(): String {
        val brand = detectBrand()
        val propCandidates = when (brand) {
            DeviceBrand.XIAOMI -> listOf("ro.mi.os.version.incremental", "ro.miui.ui.version.name")
            DeviceBrand.HUAWEI -> listOf("hw_sc.build.platform.version", "ro.build.version.emui")
            DeviceBrand.HONOR -> listOf("ro.build.version.magic", "ro.build.version.emui")
            DeviceBrand.OPPO -> listOf("ro.build.version.oplusrom", "ro.build.version.opporom", "ro.rom.version")
            DeviceBrand.VIVO -> listOf("ro.vivo.os.build.display.id", "ro.vivo.os.version")
            DeviceBrand.MEIZU -> listOf("ro.build.display.id")
            DeviceBrand.SAMSUNG -> listOf("ro.build.version.oneui")
            else -> emptyList()
        }
        for (key in propCandidates) {
            val value = getSystemProperty(key).trim()
            if (value.isNotEmpty()) {
                return if (brand == DeviceBrand.SAMSUNG && value.all { it.isDigit() } && value.length >= 5) {
                    val major = value.toInt() / 10000
                    val minor = (value.toInt() % 10000) / 100
                    "One UI $major.$minor"
                } else {
                    value
                }
            }
        }
        return "${brand.romDisplayName} · ${Build.DISPLAY}".take(42)
    }

    fun hasDedicatedAutoStartPage(context: Context): Boolean {
        return getCandidateIntents(context, detectBrand()).any { isResolvable(context, it) }
    }

    /**
     * Opens the manufacturer-specific Auto-Start / App Launch management page.
     * Falls back cleanly to the app's system details page if none of the OEM activities exist.
     */
    fun openAutoStartSettings(context: Context): Boolean {
        val brand = detectBrand()
        for (intent in getCandidateIntents(context, brand)) {
            if (isResolvable(context, intent)) {
                val started = runCatching { context.startActivity(intent) }.isSuccess
                if (started) return true
            }
        }
        openAppDetailsSettings(context)
        return false
    }

    fun openAppDetailsSettings(context: Context) {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    private fun getCandidateIntents(context: Context, brand: DeviceBrand): List<Intent> {
        val components: List<Pair<String, String>> = when (brand) {
            DeviceBrand.XIAOMI -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
                "com.miui.securitycenter" to "com.miui.permcenter.permissions.PermissionsEditorActivity",
            )

            DeviceBrand.HONOR -> listOf(
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            )

            DeviceBrand.HUAWEI -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
            )

            DeviceBrand.OPPO -> listOf(
                "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
                "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
                "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
            )

            DeviceBrand.VIVO -> listOf(
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManagerActivity",
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            )

            DeviceBrand.SAMSUNG -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
                "com.samsung.android.sm_cn" to "com.samsung.android.sm.battery.ui.BatteryActivity",
                "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            )

            DeviceBrand.MEIZU -> listOf(
                "com.meizu.safe" to "com.meizu.safe.permission.SmartBGActivity",
                "com.meizu.safe" to "com.meizu.safe.security.SHOW_APPSEC",
            )

            DeviceBrand.LENOVO -> listOf(
                "com.lenovo.security" to "com.lenovo.security.purebackground.PureBackgroundActivity",
                "com.zui.safecenter" to "com.zui.safecenter.permission.AutoStartActivity",
            )

            DeviceBrand.NUBIA -> listOf(
                "cn.nubia.security2" to "cn.nubia.security.appmanage.selfstart.ui.SelfStartActivity",
            )

            DeviceBrand.ASUS -> listOf(
                "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity",
                "com.asus.mobilemanager" to "com.asus.mobilemanager.powersaver.PowerSaverSettings",
            )

            DeviceBrand.GENERIC -> emptyList()
        }

        return components.map { (pkg, cls) ->
            Intent().apply {
                component = ComponentName(pkg, cls)
                putExtra("extra_pkgname", context.packageName)
                putExtra("packageName", context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    private fun isResolvable(context: Context, intent: Intent): Boolean {
        val pm = context.packageManager
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved != null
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
