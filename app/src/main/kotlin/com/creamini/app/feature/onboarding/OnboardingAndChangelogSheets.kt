package com.creamini.app.feature.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TaskAlt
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.creamini.app.AppInspirationStats
import com.creamini.app.DailyActivityPoint
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.designsystem.components.AiModelBadge
import com.creamini.core.designsystem.components.CreaminiAppIcon
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.CardColorKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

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
                    CreaminiAppIcon(size = 52.dp)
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
 * v0.1.2 What's New dialog — concise, warm bilingual release notes.
 */
@Composable
fun WhatsNewChangelogDialog(onDismiss: () -> Unit) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight

    val items = listOf(
        ChangelogItem(
            emoji = "🍦",
            title = s.tr("鲜打香草奶霜主题重塑", "Whipped Vanilla Cream Redesign"),
            body = s.tr(
                "告别偏黄底色，全面调优奶白与燕麦层次，并柔化三套主题卡片与边框质感。",
                "Farewell to yellow-tinted backgrounds — rebalanced cream & oat layers with softer cards and borders across all three themes."
            )
        ),
        ChangelogItem(
            emoji = "🫧",
            title = s.tr("丝滑跟手交互全面升级", "Silky Finger-Tracking Gestures"),
            body = s.tr(
                "日历月/周跟手平移翻页、连续跟手展开/收起、日/周轴与迷你选择器跟手滑，及全应用流式重排与柔和转场。",
                "Finger-tracking calendar month/week paging, continuous drag collapse/expand, scrubbing day/week timelines and mini pickers, plus fluid list reordering and gentle transitions app-wide."
            )
        ),
        ChangelogItem(
            emoji = "🧠",
            title = s.tr("全格式 AI 思考折叠与代码块双指缩放", "Universal AI Thinking Folding & Code Pinch-Zoom"),
            body = s.tr(
                "识别各类 AI 导出的思考过程并丝滑折叠；代码块内双指捏合全局缩放字号并自动记住。",
                "Detects thinking traces from every AI export and folds them smoothly; pinch inside code blocks to zoom code font size globally with automatic memory."
            )
        ),
        ChangelogItem(
            emoji = "✨",
            title = s.tr("Markdown 杂志级排版美化", "Editorial Markdown Aesthetics"),
            body = s.tr(
                "引号改为纯字体高亮（无气泡框）、克制编辑级 8 类代码语法配色、极简表格、AI 对话分层与美化任务清单。",
                "Quotes become pure typographic highlights (no bubbles), restrained editorial 8-tone code syntax colors, minimal tables, layered AI chats, and refined task lists."
            )
        ),
        ChangelogItem(
            emoji = "🎉",
            title = s.tr("Creamini 彩蛋升级", "Upgraded Creamini Easter Egg"),
            body = s.tr(
                "点击爆出柔和彩纸与纯色不透明治愈气泡，长按触发手机实体震动，统计页焕新为真实 App 图标。",
                "Taps burst soft confetti and opaque pastel healing bubbles, long-press triggers real haptic vibration, and the stats page now shows the real app icon."
            )
        ),
        ChangelogItem(
            emoji = "🛡️",
            title = s.tr("无损继承 v0.1.1 数据", "Lossless Upgrade from v0.1.1"),
            body = s.tr(
                "所有备忘录、AI 记录、待办、日程、批注与个性化设置自动保留。",
                "Every memo, AI chat, todo, event, annotation and personalization setting is preserved automatically."
            )
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(
                    text = "Creamini v0.1.2",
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
 * Creamini 创作手账 / Insights Easter Egg modal.
 * Uses 100% opaque surface containers with hairline borders and zero muddy translucent shadows.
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
    val ext = CreaminiThemeTokens.colors
    val cardBg = if (ext.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val heroBg = if (ext.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    val greeting = remember(s.isEn) {
        val hour = LocalTime.now().hour
        when {
            hour < 11 -> s.tr("晨光微暖 · 你的灵感创作手账", "Warm Morning · Your Creative Journal")
            hour < 18 -> s.tr("午后静谧 · 你的灵感创作手账", "Quiet Afternoon · Your Creative Journal")
            else -> s.tr("夜色温柔 · 你的灵感创作手账", "Gentle Evening · Your Creative Journal")
        }
    }

    val totalTodos = stats.completedTodos + stats.activeTodos
    val todoCompletionRatio = if (totalTodos > 0) {
        stats.completedTodos.toFloat() / totalTodos.toFloat()
    } else {
        0f
    }
    val todoCompletionPct = (todoCompletionRatio * 100f).toInt()
    val formattedChars = remember(stats.totalCharacters, s.isEn) {
        formatInsightCharacters(stats.totalCharacters, s.isEn)
    }

    val activityPoints = remember(stats.last7DaysActivity) {
        if (stats.last7DaysActivity.size == 7) {
            stats.last7DaysActivity
        } else {
            val today = LocalDate.now()
            (6 downTo 0).map { offset ->
                DailyActivityPoint(date = today.minusDays(offset.toLong()), count = 0)
            }
        }
    }
    val weekTotalEntries = remember(activityPoints) { activityPoints.sumOf { it.count } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                // Scrollable journal insights content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Top Brand Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CreaminiAppIcon(size = 64.dp)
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
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = cardBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = BorderStroke(0.85.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = s.tr(
                                        "已轻触 Creamini $tapCount 次 ✨",
                                        "Tapped Creamini $tapCount times ✨"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 2. Hero Summary Banner (Total Characters + Streak & Active Days)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = heroBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.85.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.1f)) {
                                Text(
                                    text = s.tr("累计记录字数", "Characters Written"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formattedChars,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = s.tr("字里行间皆是星光", "Every word kept warm"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .width(1.dp)
                                    .height(48.dp)
                                    .background(borderColor)
                            )

                            Column(
                                modifier = Modifier.weight(0.9f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = s.tr("连续活跃", "Active Streak"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = s.tr("${stats.streakDays} 天", "${stats.streakDays} days"),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = s.tr(
                                        "累计活跃 ${stats.activeDaysTotal} 天",
                                        "${stats.activeDaysTotal} active days"
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 3. 2x2 Core Metric Grid (100% opaque, crisp hairline borders, zero muddy shadows)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InspirationStatTile(
                                icon = Icons.AutoMirrored.Filled.Notes,
                                label = s.tr("备忘录", "Memos"),
                                value = "${stats.totalMemos}",
                                subDetail = s.tr("${stats.starredMemos} 篇星标", "${stats.starredMemos} starred"),
                                containerColor = cardBg,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f)
                            )
                            InspirationStatTile(
                                icon = Icons.Default.Forum,
                                label = s.tr("AI 档案", "AI Archive"),
                                value = "${stats.totalAiChats}",
                                subDetail = s.tr("${stats.totalAnnotations} 条批注", "${stats.totalAnnotations} notes"),
                                containerColor = cardBg,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InspirationStatTile(
                                icon = Icons.Default.TaskAlt,
                                label = s.tr("待办完成", "Todos Done"),
                                value = "${stats.completedTodos}",
                                subDetail = if (totalTodos > 0) {
                                    s.tr("完成率 $todoCompletionPct% · 共 $totalTodos 项", "$todoCompletionPct% of $totalTodos")
                                } else {
                                    s.tr("共 0 项待办", "0 todos")
                                },
                                containerColor = cardBg,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f)
                            )
                            InspirationStatTile(
                                icon = Icons.Default.Event,
                                label = s.tr("日程规划", "Calendar"),
                                value = "${stats.totalEvents}",
                                subDetail = s.tr("已安排日程", "Scheduled"),
                                containerColor = cardBg,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 4. 7-Day Writing Rhythm Strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.85.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.tr("近 7 天记录节奏", "7-Day Writing Rhythm"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = s.tr("共 $weekTotalEntries 次动态", "$weekTotalEntries updates"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val baseTileBg = if (ext.isDark) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                            val accentPrimary = MaterialTheme.colorScheme.primary

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activityPoints.forEachIndexed { idx, point ->
                                    val isToday = idx == activityPoints.lastIndex
                                    val tileColor = when {
                                        point.count <= 0 -> baseTileBg
                                        point.count == 1 -> lerp(baseTileBg, accentPrimary, 0.28f)
                                        point.count == 2 -> lerp(baseTileBg, accentPrimary, 0.58f)
                                        else -> accentPrimary
                                    }
                                    val tileTextColor = when {
                                        point.count >= 3 -> MaterialTheme.colorScheme.onPrimary
                                        point.count > 0 -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tileColor)
                                                .then(
                                                    if (isToday) {
                                                        Modifier.border(
                                                            1.5.dp,
                                                            accentPrimary,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                    } else if (point.count <= 0) {
                                                        Modifier.border(
                                                            0.75.dp,
                                                            borderColor,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (point.count > 0) "${point.count}" else "·",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                fontWeight = if (point.count > 0 || isToday) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = tileTextColor
                                            )
                                        }
                                        Text(
                                            text = shortWeekdayLabel(point.date.dayOfWeek, s.isEn),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isToday) {
                                                accentPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Todo Completion Progress Bar
                    if (totalTodos > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = cardBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = BorderStroke(0.85.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.tr("待办完成进度", "Todo Completion"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${stats.completedTodos} / $totalTodos · $todoCompletionPct%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                val trackColor = if (ext.isDark) {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(trackColor)
                                ) {
                                    if (todoCompletionRatio > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(todoCompletionRatio.coerceIn(0.04f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6. AI Model Distribution
                    if (stats.topAiModels.isNotEmpty()) {
                        val maxModelCount = stats.topAiModels.maxOf { it.second }.coerceAtLeast(1)
                        val trackColor = if (ext.isDark) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = cardBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = BorderStroke(0.85.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = s.tr("常用 AI 模型分布", "Top AI Models"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                stats.topAiModels.forEach { (model, count) ->
                                    val fraction = (count.toFloat() / maxModelCount.toFloat()).coerceIn(0.08f, 1f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AiModelBadge(modelName = model)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(trackColor)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fraction)
                                                    .fillMaxHeight()
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.widthIn(min = 20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Action Footer
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenChangelog,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = s.tr("查看 v$versionName 更新说明", "What's New in v$versionName"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = s.tr("关闭", "Close"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspirationStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    subDetail: String,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.85.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subDetail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatInsightCharacters(count: Int, isEn: Boolean): String {
    val safe = count.coerceAtLeast(0)
    return if (isEn) {
        when {
            safe >= 100_000 -> String.format(Locale.US, "%.0fk chars", safe / 1000f)
            safe >= 1000 -> String.format(Locale.US, "%.1fk chars", safe / 1000f)
            else -> "$safe chars"
        }
    } else {
        when {
            safe >= 100_000 -> String.format(Locale.US, "%.0fk 字", safe / 1000f)
            safe >= 1000 -> String.format(Locale.US, "%.1fk 字", safe / 1000f)
            else -> "$safe 字"
        }
    }
}

private fun shortWeekdayLabel(dayOfWeek: DayOfWeek, isEn: Boolean): String = if (isEn) {
    when (dayOfWeek) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }
} else {
    when (dayOfWeek) {
        DayOfWeek.MONDAY -> "一"
        DayOfWeek.TUESDAY -> "二"
        DayOfWeek.WEDNESDAY -> "三"
        DayOfWeek.THURSDAY -> "四"
        DayOfWeek.FRIDAY -> "五"
        DayOfWeek.SATURDAY -> "六"
        DayOfWeek.SUNDAY -> "日"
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
