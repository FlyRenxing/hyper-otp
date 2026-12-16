package com.renxing.hyperotp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.renxing.hyperotp.core.DeviceBrand
import com.renxing.hyperotp.core.DeviceDiagnostics
import com.renxing.hyperotp.core.HyperIslandOtpNotifier
import com.renxing.hyperotp.core.HyperOsDiagnostics
import com.renxing.hyperotp.data.AppPreferences
import com.renxing.hyperotp.data.HyperOtpSettings
import com.renxing.hyperotp.data.IslandMode
import com.renxing.hyperotp.data.OtpRecord
import com.renxing.hyperotp.service.BootCompletedReceiver
import com.renxing.hyperotp.service.OtpNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.All
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val icon: ImageBitmap?,
)

@Composable
fun HyperOtpRootScreen(
    preferences: AppPreferences,
    refreshTrigger: Int,
    onRequestPostNotification: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = HyperOtpSettings())
    val listenerConnected by OtpNotificationListenerService.isConnected.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var manualRefresh by remember { mutableIntStateOf(0) }
    val diagnostics = remember(refreshTrigger, manualRefresh, listenerConnected) {
        HyperOsDiagnostics.inspect(context)
    }

    val scrollBehavior = MiuixScrollBehavior()

    val titleText = when (selectedTab) {
        0 -> "灵动验证码"
        1 -> "监听应用"
        else -> "偏好设置"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = titleText,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = {
                                OtpNotificationListenerService.requestRebindService(context)
                                manualRefresh++
                                Toast.makeText(context, "已刷新状态并尝试重连服务", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Refresh,
                                contentDescription = "刷新状态",
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = MiuixIcons.Home,
                    label = "首页",
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = MiuixIcons.All,
                    label = "应用",
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = MiuixIcons.Settings,
                    label = "设置",
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            when (selectedTab) {
                0 -> HomeTab(
                    contentPadding = innerPadding,
                    settings = settings,
                    diagnostics = diagnostics,
                    listenerConnected = listenerConnected,
                    onRequestPostNotification = onRequestPostNotification,
                    onTestIsland = {
                        if (!diagnostics.isPostNotificationGranted) {
                            onRequestPostNotification()
                            Toast.makeText(context, "请先授予通知发送权限", Toast.LENGTH_SHORT).show()
                            return@HomeTab
                        }
                        val testCode = Random.nextInt(100000, 999999).toString()
                        val now = System.currentTimeMillis()
                        val snippet = "【OpenBubbles】您的 Apple 账户验证码为：$testCode，5 分钟内有效。"
                        if (settings.autoCopyEnabled) {
                            copyCodeWithToast(context, testCode, showToast = false)
                        }
                        scope.launch {
                            preferences.addOtpRecord(
                                OtpRecord(
                                    id = now,
                                    code = testCode,
                                    senderLabel = "OpenBubbles",
                                    sourceAppName = "OpenBubbles",
                                    sourcePackage = HyperOtpSettings.OPENBUBBLES_PACKAGE,
                                    snippet = snippet,
                                    timestampMs = now,
                                    copied = settings.autoCopyEnabled,
                                ),
                            )
                        }
                        HyperIslandOtpNotifier.showOtpIsland(
                            context = context,
                            code = testCode,
                            senderLabel = "OpenBubbles",
                            sourceAppName = "OpenBubbles",
                            snippet = snippet,
                            autoCopied = settings.autoCopyEnabled,
                            settings = settings,
                        )
                        Toast.makeText(context, "已发送测试验证码 $testCode 至超级岛", Toast.LENGTH_SHORT).show()
                    },
                    onCopyRecord = { record ->
                        copyCodeWithToast(context, record.code, showToast = true)
                        scope.launch { preferences.markCodeCopied(record.code) }
                    },
                    onClearHistory = {
                        scope.launch { preferences.clearHistory() }
                    },
                    onSwitchToApps = { selectedTab = 1 },
                )

                1 -> AppsTab(
                    contentPadding = innerPadding,
                    monitoredPackages = settings.monitoredPackages,
                    onTogglePackage = { pkg, enabled ->
                        scope.launch { preferences.setPackageMonitored(pkg, enabled) }
                    },
                )

                2 -> SettingsTab(
                    contentPadding = innerPadding,
                    settings = settings,
                    diagnostics = diagnostics,
                    onRequestPostNotification = onRequestPostNotification,
                    onToggleService = { scope.launch { preferences.setServiceEnabled(it) } },
                    onToggleAutoStart = { enabled ->
                        BootCompletedReceiver.setComponentEnabled(context, enabled)
                        scope.launch { preferences.setAutoStartOnBoot(enabled) }
                    },
                    onToggleAutoCopy = { scope.launch { preferences.setAutoCopyEnabled(it) } },
                    onToggleIslandFloat = { scope.launch { preferences.setIslandFirstFloat(it) } },
                    onToggleDismissAfterCopy = { scope.launch { preferences.setDismissAfterCopy(it) } },
                    onSelectTimeout = { scope.launch { preferences.setIslandTimeoutSeconds(it) } },
                    onSelectIslandMode = { scope.launch { preferences.setIslandMode(it) } },
                )
            }
        }
    }
}

@Composable
private fun HomeTab(
    contentPadding: PaddingValues,
    settings: HyperOtpSettings,
    diagnostics: DeviceDiagnostics,
    listenerConnected: Boolean,
    onRequestPostNotification: () -> Unit,
    onTestIsland: () -> Unit,
    onCopyRecord: (OtpRecord) -> Unit,
    onClearHistory: () -> Unit,
    onSwitchToApps: () -> Unit,
) {
    val context = LocalContext.current
    val allPermissionsReady = diagnostics.isNotificationListenerEnabled && diagnostics.isPostNotificationGranted

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero status card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val dotColor = when {
                                !settings.serviceEnabled -> Color(0xFF8E8E93)
                                !allPermissionsReady -> Color(0xFFFF9500)
                                listenerConnected -> Color(0xFF1FA968)
                                else -> Color(0xFF267BFF)
                            }
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !settings.serviceEnabled -> "监听已暂停"
                                    !diagnostics.isNotificationListenerEnabled -> "需要授予通知使用权"
                                    !diagnostics.isPostNotificationGranted -> "需要授予通知发送权限"
                                    listenerConnected -> "超级岛监听运行中"
                                    else -> "权限已就绪（等待系统绑定）"
                                },
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${diagnostics.deviceBrand.displayName} · ${diagnostics.romVersion} · ${diagnostics.androidVersion}",
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val isXiaomi = diagnostics.deviceBrand == DeviceBrand.XIAOMI
                        val modeLine = when {
                            !diagnostics.isLiveUpdatesSupported && !isXiaomi ->
                                "当前系统为 ${diagnostics.androidVersion}，将推送高优先级横幅通知 + 一键复制按钮"

                            settings.islandMode == IslandMode.LIVE_UPDATES || !isXiaomi -> if (diagnostics.canPostPromotedNotifications) {
                                "Android 实时更新（Live Updates）：已授权，适配状态栏实时胶囊"
                            } else {
                                "Android 实时更新（Live Updates）：未开启，请点下方按钮授予实时更新权限"
                            }

                            settings.islandMode == IslandMode.HYPER_FOCUS -> when (diagnostics.canShowFocusNotification) {
                                true -> "小米焦点协议（miui.focus.param）：canShowFocus=true"
                                false -> "小米焦点协议未获白名单放行（可切换为「实时更新」模式）"
                                null -> "小米焦点协议模式"
                            }

                            else -> "双通道模式：Live Updates(${if (diagnostics.canPostPromotedNotifications) "已授权" else "未授权"}) + 小米焦点协议"
                        }
                        val needLiveUpdatePermission = diagnostics.isLiveUpdatesSupported &&
                            (!isXiaomi || settings.islandMode != IslandMode.HYPER_FOCUS) &&
                            !diagnostics.canPostPromotedNotifications
                        Text(
                            text = modeLine,
                            fontSize = 12.sp,
                            color = if (needLiveUpdatePermission) {
                                Color(0xFFFF9500)
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isXiaomi = diagnostics.deviceBrand == DeviceBrand.XIAOMI
                    if (!diagnostics.isNotificationListenerEnabled) {
                        TextButton(
                            text = "授权通知监听",
                            onClick = { HyperOsDiagnostics.openNotificationListenerSettings(context) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (!diagnostics.isPostNotificationGranted) {
                        TextButton(
                            text = "授权发通知",
                            onClick = onRequestPostNotification,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (allPermissionsReady &&
                        diagnostics.isLiveUpdatesSupported &&
                        (!isXiaomi || settings.islandMode != IslandMode.HYPER_FOCUS) &&
                        !diagnostics.canPostPromotedNotifications
                    ) {
                        TextButton(
                            text = "开启实时更新",
                            onClick = { HyperOsDiagnostics.openPromotedNotificationSettings(context) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (allPermissionsReady) {
                        TextButton(
                            text = if (diagnostics.isLiveUpdatesSupported || isXiaomi) "发送测试验证码上岛" else "发送测试验证码通知",
                            onClick = onTestIsland,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Quick summary bar
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = "当前监听范围",
                    summary = "已启用 ${settings.monitoredPackages.size} 个应用" +
                        if (HyperOtpSettings.OPENBUBBLES_PACKAGE in settings.monitoredPackages) "（含 OpenBubbles）" else "",
                    onClick = onSwitchToApps,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                BasicComponent(
                    title = "自动复制剪贴板",
                    summary = if (settings.autoCopyEnabled) "已开启 · 收到验证码自动复制并同步上岛" else "未开启 · 收到验证码后在超级岛一键点击复制",
                )
            }
        }

        // Recent OTP records header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTitle(text = "最近提取的验证码（点击即可复制）")
                if (settings.recentCodes.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = MiuixIcons.Delete,
                            contentDescription = "清空历史",
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }

        if (settings.recentCodes.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(20.dp),
                ) {
                    Text(
                        text = "暂无验证码记录",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "当 OpenBubbles 或已选应用收到验证码通知时，会自动提取并弹出小米超级岛；也可以点击上方按钮立即发送模拟验证码测试上岛效果。",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(settings.recentCodes, key = { it.id }) { record ->
                OtpHistoryItemCard(
                    record = record,
                    onClick = { onCopyRecord(record) },
                )
            }
        }
    }
}

@Composable
private fun OtpHistoryItemCard(
    record: OtpRecord,
    onClick: () -> Unit,
) {
    val timeText = remember(record.timestampMs) {
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(record.timestampMs))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = record.code,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    if (record.copied) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x221FA968))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "已复制",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1FA968),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${record.senderLabel} · ${record.sourceAppName} · $timeText",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (record.snippet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = record.snippet,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = MiuixIcons.Copy,
                contentDescription = "复制验证码",
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun AppsTab(
    contentPadding: PaddingValues,
    monitoredPackages: Set<String>,
    onTogglePackage: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var searchValue by remember { mutableStateOf(TextFieldValue("")) }
    var showSystemApps by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        installedApps = loadInstalledApps(context)
        isLoading = false
    }

    val query = searchValue.text.trim().lowercase(Locale.ROOT)
    val filteredApps = remember(installedApps, monitoredPackages, query, showSystemApps) {
        val list = installedApps.filter { app ->
            val isMonitored = app.packageName in monitoredPackages
            val systemOk = showSystemApps || !app.isSystemApp || isMonitored || app.packageName == HyperOtpSettings.OPENBUBBLES_PACKAGE
            val queryOk = query.isEmpty() ||
                app.label.lowercase(Locale.ROOT).contains(query) ||
                app.packageName.lowercase(Locale.ROOT).contains(query)
            systemOk && queryOk
        }
        list.sortedWith(
            compareByDescending<InstalledAppEntry> { it.packageName == HyperOtpSettings.OPENBUBBLES_PACKAGE }
                .thenByDescending { it.packageName in monitoredPackages }
                .thenBy { it.label.lowercase(Locale.ROOT) },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TextField(
                value = searchValue,
                onValueChange = { searchValue = it },
                label = "搜索应用名或包名（如 OpenBubbles / 短信）",
                useLabelAsPlaceholder = true,
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = MiuixIcons.Search,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = showSystemApps,
                    onCheckedChange = { showSystemApps = it },
                    title = "显示系统应用",
                    summary = "开启后可勾选系统短信、小米通知等系统级应用",
                )
            }
        }

        item {
            SmallTitle(text = "已勾选 ${monitoredPackages.size} 个应用（默认监听 OpenBubbles）")
        }

        if (isLoading) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(20.dp),
                ) {
                    Text(
                        text = "正在读取已安装应用列表…",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(20.dp),
                ) {
                    Text(
                        text = "没有找到匹配的应用",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    filteredApps.forEachIndexed { index, app ->
                        val checked = app.packageName in monitoredPackages
                        AppToggleRow(
                            app = app,
                            checked = checked,
                            onCheckedChange = { onTogglePackage(app.packageName, it) },
                        )
                        if (index < filteredApps.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppToggleRow(
    app: InstalledAppEntry,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MiuixTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = app.label.take(1).uppercase(Locale.ROOT),
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsTab(
    contentPadding: PaddingValues,
    settings: HyperOtpSettings,
    diagnostics: DeviceDiagnostics,
    onRequestPostNotification: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleAutoCopy: (Boolean) -> Unit,
    onToggleIslandFloat: (Boolean) -> Unit,
    onToggleDismissAfterCopy: (Boolean) -> Unit,
    onSelectTimeout: (Int) -> Unit,
    onSelectIslandMode: (IslandMode) -> Unit,
) {
    val context = LocalContext.current
    val timeoutOptions = listOf(30, 90, 180, 300)
    val isXiaomi = diagnostics.deviceBrand == DeviceBrand.XIAOMI

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SmallTitle(text = "核心行为") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = settings.serviceEnabled,
                    onCheckedChange = onToggleService,
                    title = "启用验证码监听",
                    summary = "关闭后将暂停解析通知和推送胶囊/通知",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SwitchPreference(
                    checked = settings.autoStartOnBoot,
                    onCheckedChange = onToggleAutoStart,
                    title = "开机自启动",
                    summary = "开机或更新应用后自动重连通知监听服务（建议同时在下方系统自启动管理中放行）",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SwitchPreference(
                    checked = settings.autoCopyEnabled,
                    onCheckedChange = onToggleAutoCopy,
                    title = "收到验证码自动复制",
                    summary = "开启后无需点击按钮，自动写入系统剪贴板并同步弹出提醒",
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SwitchPreference(
                    checked = settings.dismissAfterCopy,
                    onCheckedChange = onToggleDismissAfterCopy,
                    title = "点击复制后自动收起胶囊 / 通知",
                    summary = "复制完成后自动清除或短暂展示「已复制」状态",
                )
            }
        }

        item { SmallTitle(text = "胶囊与通知样式") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                if (isXiaomi) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "上岛协议通道（小米专属）",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "推荐「实时更新」：使用 Android 16/17 官方 Live Updates API，不依赖小米 XMS 私有白名单",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IslandMode.entries.forEach { mode ->
                                val selected = settings.islandMode == mode
                                TextButton(
                                    text = mode.label,
                                    onClick = { onSelectIslandMode(mode) },
                                    colors = if (selected) {
                                        ButtonDefaults.textButtonColorsPrimary()
                                    } else {
                                        ButtonDefaults.textButtonColors()
                                    },
                                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    if (settings.islandMode != IslandMode.LIVE_UPDATES) {
                        SwitchPreference(
                            checked = settings.islandFirstFloat,
                            onCheckedChange = onToggleIslandFloat,
                            title = "收到时自动展开大岛胶囊",
                            summary = "小米焦点/双通道模式下开启 islandFirstFloat",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                } else {
                    BasicComponent(
                        title = "通知展示模式",
                        summary = if (diagnostics.isLiveUpdatesSupported) {
                            "已自动适配 Android 16+ 实时更新（兼容流体云 / 原子岛 / Now Bar / Pixel Live Updates）"
                        } else {
                            "已自动适配 ${diagnostics.deviceBrand.displayName} 高优先级横幅通知 + 一键复制按钮"
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "验证码通知自动消失时长",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        timeoutOptions.forEach { sec ->
                            val selected = settings.islandTimeoutSeconds == sec
                            val label = if (sec < 60) "${sec}秒" else "${sec / 60}分钟"
                            TextButton(
                                text = label,
                                onClick = { onSelectTimeout(sec) },
                                colors = if (selected) {
                                    ButtonDefaults.textButtonColorsPrimary()
                                } else {
                                    ButtonDefaults.textButtonColors()
                                },
                                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        item { SmallTitle(text = "系统权限与全品牌保活") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                if (diagnostics.isLiveUpdatesSupported) {
                    ArrowPreference(
                        title = "实时更新权限（Live Updates）",
                        summary = if (diagnostics.canPostPromotedNotifications) {
                            "已授权（POST_PROMOTED_NOTIFICATIONS）"
                        } else {
                            "未授权（点击前往系统设置开启实时更新）"
                        },
                        onClick = { HyperOsDiagnostics.openPromotedNotificationSettings(context) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                ArrowPreference(
                    title = "通知使用权",
                    summary = if (diagnostics.isNotificationListenerEnabled) "已授权" else "未授权（点击前往系统设置开启）",
                    onClick = { HyperOsDiagnostics.openNotificationListenerSettings(context) },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    title = "通知发送权限",
                    summary = if (diagnostics.isPostNotificationGranted) "已授权（点击管理渠道与横幅）" else "未授权（点击授予权限）",
                    onClick = {
                        if (diagnostics.isPostNotificationGranted) {
                            HyperOsDiagnostics.openAppNotificationSettings(context)
                        } else {
                            onRequestPostNotification()
                        }
                    },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    title = "系统自启动管理（${diagnostics.deviceBrand.displayName}）",
                    summary = diagnostics.deviceBrand.autoStartTip,
                    onClick = { HyperOsDiagnostics.openOemAutoStartSettings(context) },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    title = "后台保活（忽略电池优化）",
                    summary = if (diagnostics.isBatteryOptimizationIgnored) "已设为无限制" else "建议设为无限制，防止后台监听被回收",
                    onClick = { HyperOsDiagnostics.openBatteryOptimizationSettings(context) },
                )
                if (isXiaomi) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    BasicComponent(
                        title = "小米焦点通知白名单状态",
                        summary = when (diagnostics.canShowFocusNotification) {
                            true -> "canShowFocus = true（注：澎湃 OS 4 还会额外校验 XMS 签名）"
                            false -> "canShowFocus = false"
                            null -> "不可用"
                        },
                    )
                }
            }
        }
    }
}

private fun copyCodeWithToast(context: Context, code: String, showToast: Boolean) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("Verification Code", code))
    if (showToast) {
        Toast.makeText(context, "已复制验证码 $code", Toast.LENGTH_SHORT).show()
    }
}

private suspend fun loadInstalledApps(context: Context): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val selfPkg = context.packageName
    val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
    apps.mapNotNull { info ->
        if (info.packageName == selfPkg) return@mapNotNull null
        val hasLauncher = pm.getLaunchIntentForPackage(info.packageName) != null
        val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        if (isSystem && !hasLauncher && info.packageName != HyperOtpSettings.OPENBUBBLES_PACKAGE) {
            return@mapNotNull null
        }
        val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
        val iconBitmap = runCatching { drawableToImageBitmap(pm.getApplicationIcon(info)) }.getOrNull()
        InstalledAppEntry(
            packageName = info.packageName,
            label = label,
            isSystemApp = isSystem,
            icon = iconBitmap,
        )
    }
}

private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}
