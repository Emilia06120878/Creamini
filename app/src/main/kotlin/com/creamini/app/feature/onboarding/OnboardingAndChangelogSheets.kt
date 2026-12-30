package com.creamini.app.feature.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.creamini.app.AppInspirationStats
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.CardColorKey

/**
 * Single-page first-launch permission checklist (notifications, exact alarms, battery whitelist
 * with Honor MagicOS manual confirmation). 100% bilingual.
 */
@Composable
fun FirstLaunchPermissionSheet(
    reminderScheduler: ReminderScheduler,
    batteryManuallyConfirmed: Boolean = false,
    onConfirmBatteryManually: (Boolean) -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val colors = CreaminiThemeTokens.colors
    val hl = colors.activeHighlight
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var showOemSection by remember { mutableStateOf(false) }

    val health = remember(refreshTick, batteryManuallyConfirmed) {
        reminderScheduler.checkHealth(batteryManuallyConfirmed = batteryManuallyConfirmed)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshTick++
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(hl.softBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "C",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = hl.ink
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    HighlightedTextBadge(text = s.tr("初次见面", "First Launch"))
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = s.tr("欢迎来到 Creamini", "Welcome to Creamini"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.tr(
                        "让灵感像奶油般温润流淌。开启下面几项权限，能让备忘录、待办与日程提醒准时送达。",
                        "Where thoughts rest warmly like cream. Enable a few permissions so memo, todo, and calendar reminders always arrive on time."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))

                // 1. Notifications
                PermissionCard(
                    icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                    title = s.tr("通知权限", "Notification Permission"),
                    subtitle = s.tr("用于在锁屏和状态栏展示待办与日程提醒", "Display todo, calendar, and memo reminders on lock screen and status bar"),
                    granted = health.notificationsGranted
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (!health.notificationsGranted) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        openNotificationSettings(context)
                                    }
                                } else {
                                    refreshTick++
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (health.notificationsGranted) s.tr("已授权，点击刷新", "Granted · Refresh") else s.tr("开启通知", "Enable Notifications"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        TextButton(onClick = { openNotificationSettings(context) }) {
                            Text(s.tr("系统设置", "Settings"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 2. Exact Alarms
                PermissionCard(
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                    title = s.tr("精确闹钟权限", "Exact Alarm Permission"),
                    subtitle = s.tr("确保提醒在设定的准确分钟准时响起，不被省电策略推迟", "Wake reminders at the exact scheduled minute without Doze delays"),
                    granted = health.exactAlarmGranted
                ) {
                    OutlinedButton(
                        onClick = {
                            val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            startIntentSafely(context, reminderScheduler.buildExactAlarmSettingsIntent(), fallback)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (health.exactAlarmGranted) s.tr("已允许精确闹钟（点击查看）", "Exact Alarms Allowed") else s.tr("允许精确闹钟", "Allow Exact Alarms"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 3. Battery Optimization Whitelist
                PermissionCard(
                    icon = { Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                    title = s.tr("电池优化白名单（荣耀/国产机型特别适配）", "Battery Whitelist (Honor & OEM Ready)"),
                    subtitle = s.tr("防止系统在后台清理 Creamini，保证跨重启的长效提醒", "Keep Creamini alive in the background for dependable reminders"),
                    granted = health.isBatteryEffectivelyAllowed
                ) {
                    Button(
                        onClick = {
                            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            startIntentSafely(context, reminderScheduler.buildBatteryOptimizationRequestIntent(), fallback)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.tr("一键申请忽略电池优化", "Request Battery Exemption"), style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(Modifier.height(6.dp))

                    if (health.isHonorOrHuaweiRom) {
                        Text(
                            text = s.tr("检测到荣耀 / 华为设备（${health.deviceManufacturer}），建议同时检查下方应用启动管理。", "Honor / Huawei device detected (${health.deviceManufacturer}). Check App Launch settings below too."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (health.isHonorOrHuaweiRom || showOemSection) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { startIntentSafely(context, reminderScheduler.buildOemBackgroundLaunchIntent()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.tr("打开应用启动管理", "Open App Launch Settings"), style = MaterialTheme.typography.labelLarge)
                        }

                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(hl.softBg.copy(alpha = 0.55f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = s.tr(
                                    "荣耀 MagicOS 提示：在系统管家中开启自启动后，安卓标准电池接口仍可能显示未放行，这是系统机制差异，并非设置失败。",
                                    "Honor MagicOS tip: enabling App Launch in Phone Manager may not flip Android's standard battery API. That's normal on MagicOS, not a failed setup."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = hl.ink
                            )
                        }
                    } else {
                        TextButton(
                            onClick = { showOemSection = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.tr("国产机型显示更多后台设置", "Show more OEM background settings"),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (showOemSection && !health.isHonorOrHuaweiRom) {
                        TextButton(onClick = { showOemSection = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(s.tr("收起", "Collapse"), style = MaterialTheme.typography.labelSmall)
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = s.tr("我已在系统管家中放行", "I've allowed it in Phone Manager"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (health.batteryManuallyConfirmed) {
                                    s.tr("已手动确认放行，状态已点亮 ✓", "Manually confirmed — marked as allowed ✓")
                                } else {
                                    s.tr("确认后上方状态将立即变绿", "Checking this turns battery status green immediately")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = batteryManuallyConfirmed || health.batteryManuallyConfirmed,
                            onCheckedChange = { checked -> onConfirmBatteryManually(checked) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onComplete,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(s.tr("稍后再说", "Skip"), style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onComplete,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.tr("开始使用 Creamini", "Get Started"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    granted: Boolean,
    actions: @Composable () -> Unit
) {
    CreaminiCard(
        modifier = Modifier.fillMaxWidth(),
        colorKey = CardColorKey.DEFAULT,
        showAccentStrip = false,
        containerColor = MaterialTheme.colorScheme.surface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PermissionStatusBadge(granted = granted)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            actions()
        }
    }
}

@Composable
private fun PermissionStatusBadge(granted: Boolean) {
    val s = CreaminiThemeTokens.strings
    val colors = CreaminiThemeTokens.colors
    val bg = if (granted) colors.success.copy(alpha = 0.14f) else colors.warning.copy(alpha = 0.14f)
    val fg = if (granted) colors.success else colors.warning
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (granted) {
            Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = if (granted) s.tr("已开启", "Granted") else s.tr("待开启", "Pending"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

/**
 * v0.1.1 What's New dialog — concise, warm bilingual release notes.
 */
@Composable
fun WhatsNewChangelogDialog(onDismiss: () -> Unit) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight

    val items = listOf(
        ChangelogItem(
            emoji = "🌐",
            title = s.tr("全应用中英文双语切换", "Full Chinese / English Switching"),
            body = s.tr("彻底修复英文模式下仍残留中文的问题，界面语言随设置即时切换。", "Fixes untranslated Chinese strings remaining in English mode, switching UI language instantly.")
        ),
        ChangelogItem(
            emoji = "🎨",
            title = s.tr("6 色高亮色板与主题联动", "6-Color Highlight Palette + Accent Sync"),
            body = s.tr("奶油黄、樱花粉、绯红、抹茶绿、晴空蓝、丁香紫，可同步为全 App 按钮与 Tab 强调色。", "Cream Yellow, Sakura Pink, Crimson, Matcha, Sky Blue & Lilac — optionally synced to app accent and UI highlights.")
        ),
        ChangelogItem(
            emoji = "⚙️",
            title = s.tr("全新二级分类设置与 Markdown 排版", "Redesigned 2-Level Settings & Markdown Options"),
            body = s.tr("设置页清爽归类；支持引号高亮、代码自动换行与行号、LaTeX 与 Mermaid 开关、思考块默认折叠。", "Clean categorized settings plus quote highlights, code wrapping/line numbers, LaTeX & Mermaid toggles, and folded thinking blocks.")
        ),
        ChangelogItem(
            emoji = "📅",
            title = s.tr("日历手势升级与待办深度同步", "Calendar Gestures & Deeper Todo Sync"),
            body = s.tr("左右滑动切换月/周视图、双指缩放时间轴、内嵌农历日期选择器并与待办日程联动。", "Swipe to switch month/week, pinch-to-zoom timelines, embedded lunar date picker, and seamless todo sync.")
        ),
        ChangelogItem(
            emoji = "🤖",
            title = s.tr("自定义 AI 标签与 Markdown 折叠修复", "Custom AI Tags & Fixed Markdown Folding"),
            body = s.tr("支持自定义 AI 模型标签筛选，并彻底修复 Markdown 标题折叠层级失效的问题。", "Custom AI model tags and a fix for hierarchical Markdown folding not working properly.")
        ),
        ChangelogItem(
            emoji = "🛡️",
            title = s.tr("首次权限引导、荣耀白名单与无损升级", "Permission Onboarding, Honor Whitelist & Lossless Upgrade"),
            body = s.tr("荣耀 MagicOS 电池白名单与手动确认适配，从 v0.1.0 升级完整保留所有旧版数据与设置。", "Honor MagicOS battery exemption support and lossless upgrade preserving all v0.1.0 data and settings.")
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(
                    text = "Creamini v0.1.1",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                HighlightedTextBadge(text = s.tr("焕新版本 · What's New", "Fresh Release · What's New"))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(hl.softBg.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = item.emoji, fontSize = 18.sp, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.tr("知道了", "Got it"), fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

private data class ChangelogItem(
    val emoji: String,
    val title: String,
    val body: String
)

/**
 * Creamini 灵感名片 / Inspiration Card Easter Egg dialog.
 */
@Composable
fun CreaminiInspirationDialog(
    stats: AppInspirationStats,
    versionName: String,
    tapCount: Int,
    onOpenChangelog: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val colors = CreaminiThemeTokens.colors
    val hl = colors.activeHighlight

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(hl.softBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "C",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = hl.ink
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Creamini",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HighlightedTextBadge(text = "v$versionName")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = s.tr("让灵感像奶油般温润流淌", "Where thoughts rest warmly like cream"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InspirationStatTile(
                        label = s.tr("备忘录", "Memos"),
                        value = "${stats.totalMemos}",
                        modifier = Modifier.weight(1f)
                    )
                    InspirationStatTile(
                        label = s.tr("AI 记录", "AI Chats"),
                        value = "${stats.totalAiChats}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InspirationStatTile(
                        label = s.tr("已完成待办", "Completed Todos"),
                        value = "${stats.completedTodos}",
                        modifier = Modifier.weight(1f)
                    )
                    InspirationStatTile(
                        label = s.tr("连续记录", "Active Streak"),
                        value = s.tr("${stats.streakDays} 天", "${stats.streakDays} days"),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = s.tr("已轻触 Creamini $tapCount 次 ✨", "Tapped Creamini $tapCount times ✨"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onOpenChangelog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.tr("查看 v0.1.1 更新说明", "What's New in v0.1.1"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.tr("关闭", "Close"), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun InspirationStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    CreaminiCard(
        modifier = modifier,
        colorKey = CardColorKey.DEFAULT,
        showAccentStrip = false,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HighlightedTextBadge(text = value)
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    startIntentSafely(context, intent)
}

private fun startIntentSafely(context: Context, intent: Intent, fallback: Intent? = null) {
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        if (e is ActivityNotFoundException || e is SecurityException || e is IllegalArgumentException) {
            runCatching {
                if (fallback != null) context.startActivity(fallback)
                else context.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }
}
