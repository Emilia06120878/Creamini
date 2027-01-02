package com.creamini.app.feature.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.creamini.app.feature.onboarding.WhatsNewChangelogDialog
import com.creamini.app.feature.vault.PinBiometricGateScreen
import com.creamini.core.data.crash.CrashLogStore
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiConfirmDialog
import com.creamini.core.designsystem.components.HighlightColorPickerRow
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.designsystem.theme.MARKDOWN_HEADING_COLOR_PRESETS
import com.creamini.core.designsystem.theme.normalizeHexColor
import com.creamini.core.designsystem.theme.resolveMarkdownHeadingColors
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.FontPreset
import com.creamini.core.model.LaunchTab
import com.creamini.core.model.LockTimeoutOption
import com.creamini.core.model.SyncMode
import com.creamini.core.model.ThemeMode
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class SettingsSection {
    HUB,
    APPEARANCE,
    MARKDOWN,
    GENERAL,
    PRIVACY,
    SYNC_BACKUP,
    DIAGNOSTICS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var sectionName by rememberSaveable { mutableStateOf(SettingsSection.HUB.name) }
    val section = remember(sectionName) { SettingsSection.valueOf(sectionName) }

    var showChangelog by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = section != SettingsSection.HUB) {
        sectionName = SettingsSection.HUB.name
    }

    LaunchedEffect(feedback.message) {
        val msg = feedback.message
        if (!msg.isNullOrBlank()) {
            viewModel.clearMessage()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = settingsSectionTitle(s, section),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (section == SettingsSection.HUB) onBack()
                            else sectionName = SettingsSection.HUB.name
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        AnimatedContent(
            targetState = section,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            transitionSpec = {
                val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
                if (targetState.ordinal > initialState.ordinal) {
                    (slideInHorizontally(animationSpec = slideSpec) { it / 3 } + fadeIn(animationSpec = tween(240))) togetherWith
                        (slideOutHorizontally(animationSpec = slideSpec) { -it / 4 } + fadeOut(animationSpec = tween(200)))
                } else {
                    (slideInHorizontally(animationSpec = slideSpec) { -it / 3 } + fadeIn(animationSpec = tween(240))) togetherWith
                        (slideOutHorizontally(animationSpec = slideSpec) { it / 4 } + fadeOut(animationSpec = tween(200)))
                }
            },
            label = "settingsSectionTransition"
        ) { target ->
            when (target) {
                SettingsSection.HUB -> SettingsHubPage(
                    viewModel = viewModel,
                    prefs = prefs,
                    healthReady = feedback.reminderHealth,
                    onSelect = { sectionName = it.name },
                    onOpenChangelog = { showChangelog = true }
                )

                SettingsSection.APPEARANCE -> AppearancePage(
                    viewModel = viewModel,
                    prefs = prefs
                )

                SettingsSection.MARKDOWN -> MarkdownPage(
                    viewModel = viewModel,
                    prefs = prefs
                )

                SettingsSection.GENERAL -> GeneralPage(
                    viewModel = viewModel,
                    prefs = prefs,
                    onOpenArchive = onOpenArchive,
                    onOpenTrash = onOpenTrash
                )

                SettingsSection.PRIVACY -> PrivacyPage(
                    viewModel = viewModel,
                    prefs = prefs,
                    onOpenVault = onOpenVault
                )

                SettingsSection.SYNC_BACKUP -> SyncBackupPage(
                    viewModel = viewModel,
                    prefs = prefs,
                    isBusy = feedback.isBusy
                )

                SettingsSection.DIAGNOSTICS -> DiagnosticsPage(
                    viewModel = viewModel,
                    prefs = prefs
                )
            }
        }
    }

    if (showChangelog) {
        WhatsNewChangelogDialog(onDismiss = { showChangelog = false })
    }
}

// ===========================================================================
// Level 1 — Settings Hub
// ===========================================================================

@Composable
private fun SettingsHubPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences,
    healthReady: com.creamini.core.data.reminder.ReminderHealthStatus?,
    onSelect: (SettingsSection) -> Unit,
    onOpenChangelog: () -> Unit
) {
    val s = CreaminiThemeTokens.strings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        SettingsGroupCard {
            HubCategoryRow(
                icon = Icons.Default.Palette,
                title = s.tr("外观与排版", "Appearance & Typography"),
                summary = "${s.themeName(prefs.themeMode)} · ${s.highlightColorName(prefs.highlightColorKey)} · ${languageSummary(s, prefs.language)}",
                onClick = { onSelect(SettingsSection.APPEARANCE) }
            )
            HairlineDivider()
            HubCategoryRow(
                icon = Icons.Default.Code,
                title = s.tr("Markdown 与阅读", "Markdown & Reading"),
                summary = markdownSummary(s, prefs),
                onClick = { onSelect(SettingsSection.MARKDOWN) }
            )
            HairlineDivider()
            HubCategoryRow(
                icon = Icons.Default.Settings,
                title = s.tr("常规、日历与待办", "General, Calendar & Todos"),
                summary = s.tr("启动页：", "Launch: ") + launchTabSummary(s, prefs.launchTab) +
                    (if (prefs.openMemoInReadMode) s.tr(" · 阅读模式", " · Read mode") else ""),
                onClick = { onSelect(SettingsSection.GENERAL) }
            )
            HairlineDivider()
            HubCategoryRow(
                icon = Icons.Default.Shield,
                title = s.tr("隐私与私密空间", "Privacy & Vault"),
                summary = (if (prefs.appLockEnabled) s.tr("应用锁已开启", "App Lock on") else s.tr("应用锁未开启", "App Lock off")) +
                    (if (prefs.biometricEnabled) s.tr(" · 生物识别", " · Biometrics") else "") +
                    (if (prefs.blurInRecents) s.tr(" · 后台模糊", " · Recents blur") else ""),
                onClick = { onSelect(SettingsSection.PRIVACY) }
            )
            HairlineDivider()
            HubCategoryRow(
                icon = Icons.Default.Sync,
                title = s.tr("云同步与本地备份", "Sync & Local Backup"),
                summary = (if (prefs.webDavEnabled) s.tr("WebDAV 自动同步已开启", "WebDAV auto-sync on")
                else if (prefs.webDavUrl.isNotBlank()) s.tr("WebDAV 已配置", "WebDAV configured")
                else s.tr("未开启云同步", "Cloud sync off")) +
                    (if (prefs.autoBackupEnabled) s.tr(" · 自动备份", " · Auto backup") else ""),
                onClick = { onSelect(SettingsSection.SYNC_BACKUP) }
            )
            HairlineDivider()
            HubCategoryRow(
                icon = Icons.Default.Info,
                title = s.tr("提醒健康与存储", "Reminders & Storage"),
                summary = if (healthReady != null) {
                    val batteryAllowed = if (healthReady.isHonorOrHuaweiRom) {
                        healthReady.isBatteryEffectivelyAllowed
                    } else {
                        healthReady.ignoringBatteryOptimizations
                    }
                    s.tr("电池状态：", "Battery: ") + (if (batteryAllowed) s.tr("已放行 ✓", "Allowed ✓") else s.tr("待检查", "Check needed")) +
                        (if (healthReady.notificationsGranted) " · " + s.tr("通知正常", "Notifications OK") else " · " + s.tr("通知未开", "Notifications off"))
                } else {
                    s.tr("通知、闹钟、电池与存储空间状态", "Notification, alarm, battery & storage status")
                },
                onClick = { onSelect(SettingsSection.DIAGNOSTICS) }
            )
        }

        Spacer(Modifier.height(18.dp))

        CreaminiCard(
            modifier = Modifier.fillMaxWidth(),
            colorKey = CardColorKey.DEFAULT,
            showAccentStrip = false,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            onClick = onOpenChangelog,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Creamini v${com.creamini.app.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HighlightedTextBadge(text = "v${com.creamini.app.BuildConfig.VERSION_NAME}")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = s.tr("版本与更新说明 · 点击查看新特性", "Version & What's New · Tap to view release notes"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun HubCategoryRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    val hl = CreaminiThemeTokens.colors.activeHighlight
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(hl.softBg.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = hl.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ===========================================================================
// Level 2 — APPEARANCE
// ===========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences
) {
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current
    val quoteHl = CreaminiThemeTokens.colors.highlightPalette(prefs.highlightColorKey)

    val fontPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importCustomFont(it) }
    }

    Column(modifier = SubPageModifier()) {
        Text(s.tr("主题外观", "Theme"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniThemeCard(
                        label = s.themeName(ThemeMode.CREAM),
                        bg = Color(0xFFFAF6F0),
                        surface = Color(0xFFFFFEFA),
                        accent = Color(0xFFBF7E45),
                        text = Color(0xFF2E2620),
                        selected = prefs.themeMode == ThemeMode.CREAM,
                        onClick = { viewModel.updatePrefs { it.copy(themeMode = ThemeMode.CREAM) } },
                        modifier = Modifier.weight(1f)
                    )
                    MiniThemeCard(
                        label = s.themeName(ThemeMode.LIGHT),
                        bg = Color(0xFFF7F8FA),
                        surface = Color(0xFFFFFFFF),
                        accent = Color(0xFF4A6FA5),
                        text = Color(0xFF181C24),
                        selected = prefs.themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.updatePrefs { it.copy(themeMode = ThemeMode.LIGHT) } },
                        modifier = Modifier.weight(1f)
                    )
                    MiniThemeCard(
                        label = s.themeName(ThemeMode.DARK),
                        bg = Color(0xFF131316),
                        surface = Color(0xFF1C1C21),
                        accent = Color(0xFFDFB16B),
                        text = Color(0xFFECEEF2),
                        selected = prefs.themeMode == ThemeMode.DARK,
                        onClick = { viewModel.updatePrefs { it.copy(themeMode = ThemeMode.DARK) } },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                FollowSystemCard(
                    selected = prefs.themeMode == ThemeMode.SYSTEM,
                    onClick = { viewModel.updatePrefs { it.copy(themeMode = ThemeMode.SYSTEM) } }
                )

                if (prefs.themeMode == ThemeMode.SYSTEM) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.tr("日间主题选择", "Daytime theme"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = prefs.dayThemePreference == DayThemePreference.CREAM,
                                onClick = { viewModel.updatePrefs { it.copy(dayThemePreference = DayThemePreference.CREAM) } },
                                label = { Text(s.themeName(ThemeMode.CREAM)) }
                            )
                            FilterChip(
                                selected = prefs.dayThemePreference == DayThemePreference.LIGHT,
                                onClick = { viewModel.updatePrefs { it.copy(dayThemePreference = DayThemePreference.LIGHT) } },
                                label = { Text(s.themeName(ThemeMode.LIGHT)) }
                            )
                        }
                    }
                }
            }
        }

        SubPageSpacer()

        // 6-color highlight palette & app accent sync
        Text(s.tr("引号高亮与强调色", "Quote Highlight & Accent Color"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = s.highlightColorName(prefs.highlightColorKey),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                HighlightColorPickerRow(
                    selectedKey = prefs.highlightColorKey,
                    onColorSelected = { key ->
                        viewModel.updatePrefs { it.copy(highlightColorKey = key) }
                    }
                )
            }

            HairlineDivider()
            SwitchRow(
                title = s.tr("同步为全 App 主题强调色", "Sync Highlight Color Across App UI"),
                subtitle = s.tr("关闭时仅用于引号高亮与阅读荧光笔；开启后同步按钮、徽章与 Tab 强调色", "When off, applies only to quote highlights & reader highlighter; when on, syncs buttons, badges & tabs"),
                checked = prefs.applyHighlightAsAppAccent,
                onCheckedChange = { checked ->
                    viewModel.updatePrefs { it.copy(applyHighlightAsAppAccent = checked) }
                }
            )

            HairlineDivider()
            Box(modifier = Modifier.padding(14.dp)) {
                Column {
                    Text(
                        text = s.tr("实时预览", "Live Preview"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HighlightedTextBadge(text = s.tr("高光灵感", "Highlighted Idea"))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(
                                text = s.tr("主题按钮", "Accent Button"),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = s.tr("在书页的字里行间，标记那些让你心动的句子。", "In the quiet lines of a page, mark the sentences that move you."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = s.tr("“每一个认真记下的瞬间，都是生活发光的证据。”", "\"Every moment written down with care is proof that life glows.\""),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = quoteHl.quoteInk
                    )
                }
            }
        }

        SubPageSpacer()

        Text(s.tr("字体与阅读", "Typography"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("字体风格", "Font Style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = prefs.fontPreset == FontPreset.SYSTEM_SANS,
                        onClick = { viewModel.updatePrefs { it.copy(fontPreset = FontPreset.SYSTEM_SANS) } },
                        label = { Text(s.tr("系统默认 · 无衬线", "System Sans")) }
                    )
                    FilterChip(
                        selected = prefs.fontPreset == FontPreset.SYSTEM_SERIF,
                        onClick = { viewModel.updatePrefs { it.copy(fontPreset = FontPreset.SYSTEM_SERIF) } },
                        label = { Text(s.tr("人文衬线", "Literary Serif")) }
                    )
                    FilterChip(
                        selected = prefs.fontPreset == FontPreset.BUNDLED_LITERARY,
                        onClick = { viewModel.updatePrefs { it.copy(fontPreset = FontPreset.BUNDLED_LITERARY) } },
                        label = { Text(s.tr("书卷文学体", "Book Serif")) }
                    )
                    prefs.customFonts.forEach { fontInfo ->
                        FilterChip(
                            selected = prefs.fontPreset == FontPreset.CUSTOM && prefs.selectedCustomFontId == fontInfo.id,
                            onClick = {
                                viewModel.updatePrefs {
                                    it.copy(fontPreset = FontPreset.CUSTOM, selectedCustomFontId = fontInfo.id)
                                }
                            },
                            label = { Text(fontInfo.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { fontPickerLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.tr("导入本地字体 (.ttf / .otf)", "Import Font (.ttf / .otf)"), style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(12.dp))
                HairlineDivider()

                var fontSizeSlider by remember { mutableFloatStateOf(prefs.bodyFontSizeSp) }
                LaunchedEffect(prefs.bodyFontSizeSp) { fontSizeSlider = prefs.bodyFontSizeSp }
                Spacer(Modifier.height(10.dp))
                SliderHeaderRow(s.tr("正文字号", "Body Font Size"), String.format(Locale.US, "%.1f sp", fontSizeSlider))
                Slider(
                    value = fontSizeSlider.coerceIn(13f, 22f),
                    onValueChange = { fontSizeSlider = it },
                    valueRange = 13f..22f,
                    steps = 17,
                    onValueChangeFinished = {
                        viewModel.updatePrefs { p -> p.copy(bodyFontSizeSp = (fontSizeSlider * 2).roundToInt() / 2f) }
                    }
                )

                Spacer(Modifier.height(6.dp))
                var lineHeightSlider by remember { mutableFloatStateOf(prefs.lineHeightMultiplier) }
                LaunchedEffect(prefs.lineHeightMultiplier) { lineHeightSlider = prefs.lineHeightMultiplier }
                SliderHeaderRow(s.tr("行距", "Line Height"), String.format(Locale.US, "%.2fx", lineHeightSlider))
                Slider(
                    value = lineHeightSlider.coerceIn(1.2f, 2.0f),
                    onValueChange = { lineHeightSlider = it },
                    valueRange = 1.2f..2.0f,
                    steps = 15,
                    onValueChangeFinished = {
                        viewModel.updatePrefs { p -> p.copy(lineHeightMultiplier = (lineHeightSlider * 100).roundToInt() / 100f) }
                    }
                )

                Spacer(Modifier.height(8.dp))
                val previewFont = when (prefs.fontPreset) {
                    FontPreset.SYSTEM_SERIF, FontPreset.BUNDLED_LITERARY -> FontFamily.Serif
                    else -> FontFamily.SansSerif
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = s.tr("在奶黄色的午后，写下此刻灵感", "Write down inspiration on a creamy afternoon"),
                            fontSize = (fontSizeSlider * 1.12f).sp,
                            lineHeight = (fontSizeSlider * 1.12f * lineHeightSlider).sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = previewFont,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s.tr(
                                "无论是零碎的备忘、清晨的灵感，还是与 AI 的长谈，都能在这里被妥帖安放。",
                                "Scattered memos, morning ideas, or long AI conversations — all neatly kept right here."
                            ),
                            fontSize = fontSizeSlider.sp,
                            lineHeight = (fontSizeSlider * lineHeightSlider).sp,
                            fontFamily = previewFont,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            HairlineDivider()
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("语言 / Language", "Language / 语言"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.language == AppLanguage.SYSTEM,
                        onClick = { viewModel.setLanguage(AppLanguage.SYSTEM) },
                        label = { Text(s.tr("跟随系统", "System")) }
                    )
                    FilterChip(
                        selected = prefs.language == AppLanguage.ZH,
                        onClick = { viewModel.setLanguage(AppLanguage.ZH) },
                        label = { Text("简体中文") }
                    )
                    FilterChip(
                        selected = prefs.language == AppLanguage.EN,
                        onClick = { viewModel.setLanguage(AppLanguage.EN) },
                        label = { Text("English") }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniThemeCard(
    label: String,
    bg: Color,
    surface: Color,
    accent: Color,
    text: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .padding(6.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.width(24.dp).height(5.dp).clip(CircleShape).background(text.copy(alpha = 0.75f)))
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(surface)
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(surface)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun FollowSystemCard(selected: Boolean, onClick: () -> Unit) {
    val s = CreaminiThemeTokens.strings
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .width(68.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            Box(modifier = Modifier.weight(1f).height(30.dp).background(Color(0xFFFAF6F0)))
            Box(modifier = Modifier.weight(1f).height(30.dp).background(Color(0xFF131316)))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(s.themeName(ThemeMode.SYSTEM) + " / Follow System", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                s.tr("白天使用日间偏好主题，夜间自动切换深色", "Day theme by day, Dark theme at night"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ===========================================================================
// Level 2 — MARKDOWN
// ===========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences
) {
    val s = CreaminiThemeTokens.strings
    val extColors = CreaminiThemeTokens.colors
    val hl = extColors.activeHighlight
    val md = prefs.markdownSettings
    var scaleSlider by remember { mutableFloatStateOf(md.codeFontScale) }
    LaunchedEffect(md.codeFontScale) { scaleSlider = md.codeFontScale }

    var selectedHeadingLevel by rememberSaveable { mutableIntStateOf(1) }

    fun updateMd(transform: (com.creamini.core.model.MarkdownRenderSettings) -> com.creamini.core.model.MarkdownRenderSettings) {
        viewModel.updatePrefs { it.copy(markdownSettings = transform(it.markdownSettings)) }
    }

    Column(modifier = SubPageModifier()) {
        SettingsGroupCard {
            SwitchRow(
                title = s.tr("引号内高亮", "Highlight Quoted Text"),
                subtitle = s.tr("将引号「“…”」中的文字直接染成所选高亮色（纯文字着色，无气泡底框）", "Colors text inside quotes in your highlight ink (text-only, no background box)"),
                checked = md.highlightQuotedText,
                onCheckedChange = { checked -> updateMd { it.copy(highlightQuotedText = checked) } }
            )

            if (md.highlightQuotedText) {
                HairlineDivider()
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Column {
                        Text(s.tr("引号高亮预览", "Quote Highlight Preview"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = s.tr("记录者常说：", "As writers say: "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "“重要的灵感总在不经意间闪现”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = extColors.highlightPalette(prefs.highlightColorKey).quoteInk
                                )
                            }
                        }
                    }
                }
            }

            HairlineDivider()
            SwitchRow(
                title = s.tr("代码块自动换行", "Wrap Code Lines"),
                subtitle = s.tr("长代码行在屏幕边缘自动折行，无需左右滑动", "Wrap long lines instead of horizontal scrolling in code blocks"),
                checked = md.codeWrapLines,
                onCheckedChange = { checked -> updateMd { it.copy(codeWrapLines = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("显示代码行号", "Show Code Line Numbers"),
                subtitle = s.tr("在代码块左侧显示行号，便于交流与定位", "Display line numbers along the left gutter of code blocks"),
                checked = md.showCodeLineNumbers,
                onCheckedChange = { checked -> updateMd { it.copy(showCodeLineNumbers = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("启用 LaTeX 数学公式渲染", "Enable LaTeX Math"),
                subtitle = s.tr("关闭后 LaTeX 公式将以原始文本展示，加载更轻量", "When off, math formulas render as plain LaTeX text"),
                checked = md.enableLatex,
                onCheckedChange = { checked -> updateMd { it.copy(enableLatex = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("启用 Mermaid 图表渲染", "Enable Mermaid Diagrams"),
                subtitle = s.tr("关闭后 Mermaid 流程图代码将保持代码块样式", "When off, Mermaid diagrams stay as plain code blocks"),
                checked = md.enableMermaid,
                onCheckedChange = { checked -> updateMd { it.copy(enableMermaid = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("默认折叠 AI 思考过程", "Fold Thinking Blocks by Default"),
                subtitle = s.tr("自动收起 AI 的推理思考段落，阅读回答正文更清爽", "Collapse AI reasoning blocks so the final answer stands out"),
                checked = md.defaultFoldThinking,
                onCheckedChange = { checked -> updateMd { it.copy(defaultFoldThinking = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("将引用块 > 识别为思考内容", "Treat Blockquotes (>) as Thinking Blocks"),
                subtitle = s.tr(
                    "将 Markdown 中行首 > 开头的引用段落自动折叠为思考卡片",
                    "Auto-fold Markdown leading > blockquote paragraphs into collapsible thinking cards"
                ),
                checked = md.treatBlockquoteAsThinking,
                onCheckedChange = { checked -> updateMd { it.copy(treatBlockquoteAsThinking = checked) } }
            )
            HairlineDivider()

            // Code Block Font Scale
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.tr("代码块字号缩放", "Code Block Font Scale"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedTextBadge(text = "${(scaleSlider * 100).roundToInt()}%")
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            viewModel.updatePrefs {
                                it.copy(markdownSettings = it.markdownSettings.copy(codeFontScale = 1.0f))
                            }
                        },
                        enabled = prefs.markdownSettings.codeFontScale != 1.0f
                    ) {
                        Text(s.tr("重置 100%", "Reset 100%"), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(
                    text = s.tr("可调范围 65% – 185%，与代码块内双指捏合缩放实时同步", "65%–185% range, synced live with two-finger pinch zoom in code blocks"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = scaleSlider.coerceIn(0.65f, 1.85f),
                    onValueChange = { scaleSlider = it },
                    valueRange = 0.65f..1.85f,
                    steps = 23,
                    onValueChangeFinished = {
                        val snapped = ((scaleSlider * 20f).roundToInt() / 20f).coerceIn(0.65f, 1.85f)
                        scaleSlider = snapped
                        viewModel.updatePrefs {
                            it.copy(markdownSettings = it.markdownSettings.copy(codeFontScale = snapped))
                        }
                    }
                )
            }
        }

        SubPageSpacer()

        Text(
            text = s.tr("多级标题分色强调", "Colored Markdown Headings"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
        )
        SettingsGroupCard {
            SwitchRow(
                title = s.tr("多级标题分色强调", "Multi-Level Heading Colors"),
                subtitle = s.tr(
                    "为 H1–H6 不同级别标题分别上色，层次一目了然",
                    "Give H1–H6 headings distinct accent colors for clear hierarchy"
                ),
                checked = md.coloredHeadings,
                onCheckedChange = { checked -> updateMd { it.copy(coloredHeadings = checked) } }
            )

            if (md.coloredHeadings) {
                val resolvedTheme = extColors.resolvedTheme
                val resolvedHeadingHexMap = remember(resolvedTheme, md.headingColors) {
                    resolveMarkdownHeadingColors(
                        resolved = resolvedTheme,
                        coloredHeadings = true,
                        customHeadingColors = md.headingColors
                    )
                }
                val fallbackInk = MaterialTheme.colorScheme.onSurface
                val activeLevel = selectedHeadingLevel.coerceIn(1, 6)
                val currentHex = resolvedHeadingHexMap.getValue(activeLevel)
                val currentColor = parseComposeColorOrFallback(currentHex, fallbackInk)
                val isLevelCustomized = normalizeHexColor(md.headingColors[activeLevel]) != null
                var hexInput by remember(activeLevel, currentHex) { mutableStateOf(currentHex) }
                val normalizedInput = normalizeHexColor(hexInput)
                val isHexInputInvalid = hexInput.isNotBlank() && normalizedInput == null

                HairlineDivider()

                // Live H1–H6 Hierarchy Preview Card
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = s.tr("层级实时预览（点击可快速选中对应级别）", "Live Hierarchy Preview (tap a level to customize)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val previewLabels = listOf(
                        1 to Triple(s.tr("H1 一级标题", "H1 Heading Level 1"), 19.sp, FontWeight.Bold),
                        2 to Triple(s.tr("H2 二级标题", "H2 Heading Level 2"), 17.sp, FontWeight.Bold),
                        3 to Triple(s.tr("H3 三级标题", "H3 Heading Level 3"), 15.5.sp, FontWeight.SemiBold),
                        4 to Triple(s.tr("H4 四级标题", "H4 Heading Level 4"), 14.5.sp, FontWeight.SemiBold),
                        5 to Triple(s.tr("H5 五级标题", "H5 Heading Level 5"), 13.5.sp, FontWeight.SemiBold),
                        6 to Triple(s.tr("H6 六级标题", "H6 Heading Level 6"), 12.5.sp, FontWeight.Medium)
                    )
                    val previewShape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(previewShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, previewShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        previewLabels.forEach { (level, spec) ->
                            val (labelText, fontSizeSp, weight) = spec
                            val levelHex = resolvedHeadingHexMap.getValue(level)
                            val levelColor = parseComposeColorOrFallback(levelHex, fallbackInk)
                            val isSelected = level == activeLevel
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedHeadingLevel = level }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (level == 2) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(16.dp)
                                            .clip(CircleShape)
                                            .background(levelColor.copy(alpha = 0.72f))
                                    )
                                    Spacer(Modifier.width(7.dp))
                                }
                                Text(
                                    text = labelText,
                                    color = levelColor,
                                    fontSize = fontSizeSp,
                                    fontWeight = weight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = levelHex,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }

                HairlineDivider()

                // Interactive H1–H6 Customizer
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.tr("自定义各级标题颜色", "Customize Heading Colors"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { updateMd { it.copy(headingColors = emptyMap()) } },
                            enabled = md.headingColors.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = s.tr("全部恢复默认", "Reset All"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // 6 tactile level selector chips (H1..H6)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..6).forEach { level ->
                            val isSelected = level == activeLevel
                            val dotColor = parseComposeColorOrFallback(
                                resolvedHeadingHexMap.getValue(level),
                                fallbackInk
                            )
                            val chipShape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(chipShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.75.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = chipShape
                                    )
                                    .clickable { selectedHeadingLevel = level },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "H$level",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Selected level status row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(currentColor)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "H$activeLevel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = currentHex,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isLevelCustomized) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isLevelCustomized) s.tr("自定义", "Custom") else s.tr("默认", "Default"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLevelCustomized) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (isLevelCustomized) {
                            TextButton(
                                onClick = {
                                    updateMd { it.copy(headingColors = it.headingColors - activeLevel) }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = s.tr("恢复默认", "Reset"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 12 curated heading color swatches in a crisp 2-row FlowRow
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        maxItemsInEachRow = 6,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MARKDOWN_HEADING_COLOR_PRESETS.forEach { preset ->
                            val swatchColor = parseComposeColorOrFallback(preset.hex, fallbackInk)
                            val isActiveMatch = preset.hex.equals(currentHex, ignoreCase = true)
                            val checkTint = if (swatchColor.luminance() > 0.45f) Color(0xFF2B241B) else Color.White
                            val presetDesc = if (s.isEn) preset.labelEn else preset.labelZh
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isActiveMatch) {
                                            Modifier.border(1.75.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        } else {
                                            Modifier.border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                        }
                                    )
                                    .padding(if (isActiveMatch) 2.5.dp else 1.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .clickable {
                                        updateMd { it.copy(headingColors = it.headingColors + (activeLevel to preset.hex)) }
                                    }
                                    .semantics { contentDescription = presetDesc },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isActiveMatch) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = checkTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Custom hex input row (#RRGGBB)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val previewInputColor = normalizedInput?.let {
                            parseComposeColorOrFallback(it, fallbackInk)
                        } ?: MaterialTheme.colorScheme.outlineVariant
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                if (raw.length <= 9) hexInput = raw
                            },
                            label = { Text(s.tr("自定义色值", "Custom Hex")) },
                            placeholder = { Text("#RRGGBB") },
                            singleLine = true,
                            isError = isHexInputInvalid,
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(previewInputColor)
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                normalizedInput?.let { validHex ->
                                    hexInput = validHex
                                    updateMd { it.copy(headingColors = it.headingColors + (activeLevel to validHex)) }
                                }
                            },
                            enabled = normalizedInput != null && !normalizedInput.equals(currentHex, ignoreCase = true),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(s.tr("应用", "Apply"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (isHexInputInvalid) {
                        Text(
                            text = s.tr("请输入 6 位十六进制色值，如 #A85D2A", "Enter a 6-digit hex color, e.g. #A85D2A"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

private fun parseComposeColorOrFallback(hex: String, fallback: Color): Color {
    val normalized = normalizeHexColor(hex) ?: return fallback
    val rgb = normalized.substring(1).toIntOrNull(16) ?: return fallback
    return Color(0xFF000000L or rgb.toLong())
}

// ===========================================================================
// Level 2 — GENERAL
// ===========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneralPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val s = CreaminiThemeTokens.strings

    val holidayPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importCustomHolidayJson(it) }
    }

    Column(modifier = SubPageModifier()) {
        SettingsGroupCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("启动默认页", "Default Launch Tab"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val options = listOf(
                        LaunchTab.MEMO to s.tabMemo,
                        LaunchTab.AI_CHAT to s.tabAiChat,
                        LaunchTab.TODO to s.tabTodo,
                        LaunchTab.CALENDAR to s.tabCalendar,
                        LaunchTab.LAST_USED to s.tr("上次打开", "Last Used")
                    )
                    options.forEach { (tab, label) ->
                        FilterChip(
                            selected = prefs.launchTab == tab,
                            onClick = { viewModel.updatePrefs { it.copy(launchTab = tab) } },
                            label = { Text(label) }
                        )
                    }
                }
            }

            HairlineDivider()
            SwitchRow(
                title = s.tr("默认阅读模式（防误触）", "Open Memos in Read Mode"),
                subtitle = s.tr("打开已有备忘录时默认防误触阅读，点击编辑再修改", "Prevent accidental edits when opening existing memos"),
                checked = prefs.openMemoInReadMode,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(openMemoInReadMode = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("插入图片自动压缩", "Compress Inserted Images"),
                subtitle = s.tr("默认关闭以保留原图画质；开启可节省空间与同步流量", "Off by default to preserve original quality; enable to save space"),
                checked = prefs.compressInsertedImages,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(compressInsertedImages = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("链接预览抓取 (OpenGraph)", "Online Link Preview"),
                subtitle = s.tr("开启后插入链接会联网获取标题与摘要；关闭则不外发请求保护隐私", "Fetch link titles/thumbnails online; turn off for strict privacy"),
                checked = prefs.fetchLinkPreviewsOnline,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(fetchLinkPreviewsOnline = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("勾选清单自动沉底", "Auto-sink Checked Checklist Items"),
                subtitle = s.tr("备忘录中勾选的待办项自动移到清单底部", "Move checked items to the bottom of memo checklists"),
                checked = prefs.autoSinkCheckedMemoTodos,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(autoSinkCheckedMemoTodos = checked) } }
            )
        }

        SubPageSpacer()
        Text(s.tr("日历与待办显示", "Calendar & Todos"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("周起始日", "Week Starts On"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.weekStartsOnMonday,
                        onClick = { viewModel.updatePrefs { it.copy(weekStartsOnMonday = true) } },
                        label = { Text(s.tr("周一", "Monday")) }
                    )
                    FilterChip(
                        selected = !prefs.weekStartsOnMonday,
                        onClick = { viewModel.updatePrefs { it.copy(weekStartsOnMonday = false) } },
                        label = { Text(s.tr("周日", "Sunday")) }
                    )
                }
            }
            HairlineDivider()
            SwitchRow(
                title = s.tr("24 小时制", "24-Hour Clock"),
                subtitle = s.tr("关闭后使用 12 小时 AM / PM 格式显示时间", "Use 12-hour AM/PM time format when turned off"),
                checked = prefs.use24HourClock,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(use24HourClock = checked) } }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("日历时间轴显示具体时刻待办", "Show Timed Todos on Calendar Timeline"),
                subtitle = s.tr("在时间轴对应时段展示带具体时间的待办事项", "Display timed todo items inside day timeline slots"),
                checked = prefs.calendarShowTimedTodosOnTimeline,
                onCheckedChange = { checked ->
                    viewModel.updatePrefs { it.copy(calendarShowTimedTodosOnTimeline = checked) }
                }
            )
            HairlineDivider()
            ActionRow(
                title = s.tr("导入自定义节假日 JSON", "Import Custom Holiday JSON"),
                subtitle = if (prefs.customHolidayJson.isNullOrBlank()) {
                    s.tr("使用内置节假日，或导入你自己的 JSON 表", "Built-in holidays active — tap to import your own JSON")
                } else {
                    s.tr("已启用自定义节假日表（点击重新导入）", "Custom holiday JSON active — tap to re-import")
                },
                trailingText = s.tr("导入", "Import"),
                onClick = { holidayPickerLauncher.launch(arrayOf("*/*")) }
            )
            if (!prefs.customHolidayJson.isNullOrBlank()) {
                HairlineDivider()
                ActionRow(
                    title = s.tr("恢复内置节假日表", "Reset to Built-in Holidays"),
                    titleColor = MaterialTheme.colorScheme.primary,
                    onClick = { viewModel.updatePrefs { it.copy(customHolidayJson = null) } }
                )
            }
        }

        SubPageSpacer()
        SettingsGroupCard {
            ActionRow(
                title = s.tr("归档箱", "Archive"),
                subtitle = s.tr("查看已归档的备忘录", "View archived memos"),
                onClick = onOpenArchive
            )
            HairlineDivider()
            ActionRow(
                title = s.tr("30 天回收站", "30-Day Trash"),
                subtitle = s.tr("恢复或彻底删除最近删除的内容", "Restore or permanently delete recently removed items"),
                onClick = onOpenTrash
            )
        }
    }
}

// ===========================================================================
// Level 2 — PRIVACY
// ===========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacyPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences,
    onOpenVault: () -> Unit
) {
    val s = CreaminiThemeTokens.strings

    var showPinSetupDialog by rememberSaveable { mutableStateOf(false) }
    var showResetVaultConfirm by rememberSaveable { mutableStateOf(false) }

    Column(modifier = SubPageModifier()) {
        SettingsGroupCard {
            ActionRow(
                title = s.tr("进入私密空间", "Enter Private Vault"),
                subtitle = s.tr("独立 PIN / 生物识别保护 · 防截屏 · 不参与全局搜索", "PIN / biometric protected · Screenshot blocked · Hidden from search"),
                icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = onOpenVault
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("应用锁 (App Lock)", "App Lock"),
                subtitle = if (prefs.appLockEnabled) s.tr("启动应用时需要验证身份", "Require verification when opening the app")
                else s.tr("开启后可设置 6 位数字 PIN 码", "Set a 6-digit PIN to protect app launch"),
                checked = prefs.appLockEnabled,
                onCheckedChange = { enable ->
                    if (enable) {
                        if (viewModel.securityManager.hasPinConfigured()) {
                            viewModel.updatePrefs { it.copy(appLockEnabled = true) }
                        } else {
                            showPinSetupDialog = true
                        }
                    } else {
                        viewModel.updatePrefs { it.copy(appLockEnabled = false) }
                        viewModel.securityManager.unlockApp()
                    }
                }
            )
            HairlineDivider()
            val biometricAvailable = remember { viewModel.securityManager.canUseBiometrics() }
            SwitchRow(
                title = s.tr("生物识别解锁（指纹 / 面容）", "Biometric Unlock (Fingerprint / Face)"),
                subtitle = if (biometricAvailable) s.tr("优先使用生物识别快速解锁", "Use fingerprint or face unlock first")
                else s.tr("当前设备未检测到已录入的生物识别", "No enrolled biometrics detected on this device"),
                checked = prefs.biometricEnabled,
                enabled = biometricAvailable || prefs.biometricEnabled,
                onCheckedChange = { checked -> viewModel.updatePrefs { it.copy(biometricEnabled = checked) } }
            )
            HairlineDivider()
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("自动锁定时间", "Auto-lock Timeout"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LockTimeoutOption.entries.forEach { option ->
                        FilterChip(
                            selected = prefs.lockTimeout == option,
                            onClick = { viewModel.updatePrefs { it.copy(lockTimeout = option) } },
                            label = {
                                Text(
                                    when (option) {
                                        LockTimeoutOption.IMMEDIATE -> s.tr("立即", "Immediately")
                                        LockTimeoutOption.ONE_MINUTE -> s.tr("1 分钟", "1 min")
                                        LockTimeoutOption.FIVE_MINUTES -> s.tr("5 分钟", "5 min")
                                        LockTimeoutOption.FIFTEEN_MINUTES -> s.tr("15 分钟", "15 min")
                                    }
                                )
                            }
                        )
                    }
                }
            }
            HairlineDivider()
            SwitchRow(
                title = s.tr("后台多任务界面模糊", "Blur in Recents"),
                subtitle = s.tr("切到后台多任务时遮挡内容，并启用防截屏保护", "Hide content in recents thumbnails and block screenshots"),
                checked = prefs.blurInRecents,
                onCheckedChange = { checked -> viewModel.setBlurInRecents(checked) }
            )
            HairlineDivider()
            ActionRow(
                title = s.tr("忘记 PIN / 重置私密空间", "Forgot PIN / Reset Private Vault"),
                subtitle = s.tr("永久删除私密空间内笔记并清除 PIN（普通笔记不受影响）", "Permanently wipe private notes and clear PIN (regular notes unaffected)"),
                titleColor = MaterialTheme.colorScheme.error,
                icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { showResetVaultConfirm = true }
            )
        }
    }

    if (showPinSetupDialog) {
        Dialog(
            onDismissRequest = { showPinSetupDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PinBiometricGateScreen(
                    title = s.tr("设置应用锁 PIN", "Set App Lock PIN"),
                    subtitle = s.tr("请设置 6 位数字密码，用于启动应用时解锁", "Choose a 6-digit PIN required to open Creamini"),
                    securityManager = viewModel.securityManager,
                    biometricAllowed = false,
                    onUnlocked = {
                        viewModel.securityManager.unlockApp()
                        viewModel.updatePrefs { it.copy(appLockEnabled = true) }
                        showPinSetupDialog = false
                    },
                    onCancel = { showPinSetupDialog = false }
                )
            }
        }
    }

    if (showResetVaultConfirm) {
        CreaminiConfirmDialog(
            title = s.tr("重置私密空间与 PIN？", "Reset Private Vault & PIN?"),
            message = s.tr(
                "此操作将永久删除私密空间内的所有笔记并清除 PIN 密码（普通备忘录、待办与日历不受影响），此操作不可撤销。",
                "This permanently deletes all private notes and clears your PIN. Regular memos, todos and events are unaffected and this cannot be undone."
            ),
            confirmText = s.tr("确认清空并重置", "Confirm Reset"),
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                showResetVaultConfirm = false
                viewModel.resetPrivateVaultOnForgottenPin()
            },
            onDismiss = { showResetVaultConfirm = false }
        )
    }
}

// ===========================================================================
// Level 2 — SYNC & LOCAL BACKUP
// ===========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyncBackupPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences,
    isBusy: Boolean
) {
    val s = CreaminiThemeTokens.strings

    var url by remember(prefs.webDavUrl) { mutableStateOf(prefs.webDavUrl) }
    var username by remember(prefs.webDavUsername) { mutableStateOf(prefs.webDavUsername) }
    var password by remember { mutableStateOf(viewModel.securityManager.getWebDavPassword()) }
    var remoteDir by remember(prefs.webDavRemoteDir) { mutableStateOf(prefs.webDavRemoteDir) }
    var syncMode by remember(prefs.webDavSyncMode) { mutableStateOf(prefs.webDavSyncMode) }
    var e2ePass by remember { mutableStateOf(viewModel.securityManager.getSyncE2ePassphrase()) }
    var passwordVisible by remember { mutableStateOf(false) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportFullLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { viewModel.exportFullBackup(it) }
    }
    val restoreFullLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pendingRestoreUri = it }
    }
    val exportMarkdownLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { viewModel.exportPureMarkdownBundle(it) }
    }

    Column(modifier = SubPageModifier()) {
        Text(s.tr("WebDAV 云同步", "WebDAV Cloud Sync"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("快速填入服务商", "Quick Fill Server"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = url == "https://dav.jianguoyun.com/dav/",
                        onClick = { url = "https://dav.jianguoyun.com/dav/" },
                        label = { Text(s.tr("坚果云", "Nutstore")) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { url = "https://cloud.example.com/remote.php/dav/" },
                        label = { Text("Nextcloud") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { url = "http://192.168.1.100:5005/" },
                        label = { Text(s.tr("NAS 局域网示例", "NAS LAN example")) }
                    )
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(s.tr("服务器地址 (Server URL)", "Server URL")) },
                    placeholder = { Text("https://dav.jianguoyun.com/dav/") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(s.tr("账号 (Username)", "Username")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(s.tr("应用专用密码 (App Password)", "App Password")) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) s.tr("隐藏密码", "Hide password") else s.tr("显示密码", "Show password")
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = remoteDir,
                    onValueChange = { remoteDir = it },
                    label = { Text(s.tr("远端目录 (Remote Dir)", "Remote Directory")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                Text(s.tr("同步方式", "Sync Mode"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = syncMode == SyncMode.PLAINTEXT_READABLE,
                        onClick = { syncMode = SyncMode.PLAINTEXT_READABLE },
                        label = { Text(s.tr("明文 .md 目录（推荐）", "Readable .md Folder (Recommended)")) }
                    )
                    FilterChip(
                        selected = syncMode == SyncMode.E2E_ENCRYPTED,
                        onClick = { syncMode = SyncMode.E2E_ENCRYPTED },
                        label = { Text(s.tr("AES-256-GCM 端到端加密", "AES-256-GCM E2E Encryption")) }
                    )
                }
                if (syncMode == SyncMode.E2E_ENCRYPTED) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = e2ePass,
                        onValueChange = { e2ePass = it },
                        label = { Text(s.tr("端到端加密口令", "E2E Passphrase")) },
                        supportingText = { Text(s.tr("所有设备需使用同一口令，遗失将无法解密", "Must match on all devices; cannot be recovered if lost")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { viewModel.saveWebDavSettings(url, username, password, remoteDir, syncMode, e2ePass) },
                    enabled = url.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.tr("保存配置", "Save Settings"), fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.testWebDavConnection() },
                        enabled = !isBusy && url.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Text(s.tr("测试连接", "Test Connection"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.saveWebDavSettings(url, username, password, remoteDir, syncMode, e2ePass)
                            viewModel.syncWebDavNow()
                        },
                        enabled = !isBusy && url.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Text(s.tr("立即同步", "Sync Now"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Text(
                    text = s.tr("上次同步：", "Last sync: ") + if (prefs.lastSyncTimestamp > 0L) {
                        Instant.ofEpochMilli(prefs.lastSyncTimestamp).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    } else {
                        s.tr("从未同步", "Never synced")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            HairlineDivider()
            SwitchRow(
                title = s.tr("自动云同步", "Auto-Sync"),
                subtitle = s.tr("按设定间隔在后台自动同步到 WebDAV", "Sync to WebDAV periodically in the background"),
                checked = prefs.webDavEnabled,
                onCheckedChange = { checked ->
                    viewModel.toggleWebDavAutoSync(checked, prefs.webDavWifiOnly, prefs.webDavIntervalMinutes)
                }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("仅在 Wi-Fi 下同步", "Wi-Fi Only"),
                subtitle = s.tr("避免使用移动数据流量同步", "Do not sync over mobile data"),
                checked = prefs.webDavWifiOnly,
                onCheckedChange = { checked ->
                    viewModel.toggleWebDavAutoSync(prefs.webDavEnabled, checked, prefs.webDavIntervalMinutes)
                }
            )
            HairlineDivider()
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("自动同步间隔", "Sync Interval"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(30L to "30m", 60L to "1h", 180L to "3h", 360L to "6h").forEach { (minutes, label) ->
                        FilterChip(
                            selected = prefs.webDavIntervalMinutes == minutes,
                            onClick = { viewModel.toggleWebDavAutoSync(prefs.webDavEnabled, prefs.webDavWifiOnly, minutes) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        SubPageSpacer()
        Text(s.tr("本地备份与导出", "Local Backup & Export"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                HairlineDivider()
            }
            ActionRow(
                title = s.tr("导出全量 .zip 备份", "Export Full .zip Backup"),
                subtitle = s.tr("包含数据库、图片、语音与手绘的完整备份包", "Complete archive including database and media"),
                trailingText = s.tr("导出", "Export"),
                onClick = {
                    val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now())
                    exportFullLauncher.launch("creamini_full_backup_$stamp.zip")
                }
            )
            HairlineDivider()
            ActionRow(
                title = s.tr("从 .zip 恢复数据", "Restore from .zip"),
                subtitle = s.tr("从本地备份压缩包还原笔记与媒体资源", "Restore notes and media from a backup archive"),
                trailingText = s.tr("选择文件", "Select"),
                onClick = { restoreFullLauncher.launch(arrayOf("*/*")) }
            )
            HairlineDivider()
            ActionRow(
                title = s.tr("批量导出纯净 .md 压缩包", "Export Pure Markdown Bundle"),
                subtitle = s.tr("将全部笔记导出为可直接阅读的 Markdown 文件包", "Export all notes as readable Markdown files in a ZIP"),
                trailingText = s.tr("导出", "Export"),
                onClick = {
                    val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now())
                    exportMarkdownLauncher.launch("creamini_markdown_$stamp.zip")
                }
            )
            HairlineDivider()
            SwitchRow(
                title = s.tr("定时本地自动备份", "Daily Rolling Auto-Backup"),
                subtitle = s.tr("每天自动在应用私有目录生成一份 .zip 备份", "Create a daily .zip backup in private app storage"),
                checked = prefs.autoBackupEnabled,
                onCheckedChange = { checked -> viewModel.toggleAutoBackup(checked, prefs.autoBackupKeepCount) }
            )
            HairlineDivider()
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(s.tr("保留最近备份份数", "Keep Recent Backups"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { count ->
                        FilterChip(
                            selected = prefs.autoBackupKeepCount == count,
                            onClick = { viewModel.toggleAutoBackup(prefs.autoBackupEnabled, count) },
                            label = { Text(s.tr("$count 份", "$count")) }
                        )
                    }
                }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        CreaminiConfirmDialog(
            title = s.tr("从备份恢复数据？", "Restore from Backup?"),
            message = s.tr(
                "将读取所选备份文件并还原其中的笔记、待办、日历与媒体内容。建议先导出一份当前全量备份以防万一。",
                "Notes, todos, events and media from the archive will be restored. Consider exporting a backup of your current data first."
            ),
            confirmText = s.tr("开始恢复", "Start Restore"),
            dismissText = s.cancel,
            isDestructive = false,
            onConfirm = {
                pendingRestoreUri = null
                viewModel.restoreFullBackup(uri)
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }
}

// ===========================================================================
// Level 2 — DIAGNOSTICS (Honor MagicOS adapted)
// ===========================================================================

@Composable
private fun DiagnosticsPage(
    viewModel: SettingsViewModel,
    prefs: AppPreferences
) {
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val feedback by viewModel.feedback.collectAsState()
    val health = feedback.reminderHealth
    val okColor = CreaminiThemeTokens.colors.success
    var lastCrashLog by remember { mutableStateOf(runCatching { CrashLogStore.readLastCrash(context) }.getOrNull()) }

    LaunchedEffect(Unit) { viewModel.refreshDiagnostics() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDiagnostics()
                lastCrashLog = runCatching { CrashLogStore.readLastCrash(context) }.getOrNull()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshDiagnostics()
    }

    Column(modifier = SubPageModifier()) {
        val crashText = lastCrashLog
        if (!crashText.isNullOrBlank()) {
            Text(
                text = s.tr("崩溃诊断日志", "Crash Diagnostic Log"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
            )
            SettingsGroupCard {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = s.tr(
                            "检测到上次异常退出记录，可一键复制完整堆栈用于排查（仅保存在本机）。",
                            "A recent crash record was captured locally. Copy the full stack trace for troubleshooting."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val previewLines = remember(crashText) {
                        val lines = crashText.lines()
                        if (lines.size > 20) {
                            lines.take(20).joinToString("\n") + "\n…"
                        } else {
                            crashText
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = previewLines,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Creamini Crash Log", crashText))
                                Toast.makeText(
                                    context,
                                    s.tr("已复制崩溃诊断日志", "Crash log copied"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.tr("复制日志", "Copy Log"), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                CrashLogStore.clearLastCrash(context)
                                lastCrashLog = null
                                Toast.makeText(
                                    context,
                                    s.tr("已清除崩溃日志", "Crash log cleared"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.tr("清除", "Clear"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            SubPageSpacer()
        }

        Text(s.tr("提醒健康检查", "Reminder Health"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = health?.deviceManufacturer?.let { s.tr("当前设备：$it", "Device: $it") } ?: s.tr("正在检查系统状态…", "Checking system status…"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { viewModel.refreshDiagnostics() },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.tr("刷新", "Refresh"), style = MaterialTheme.typography.labelMedium)
                }
            }

            if (health == null) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                }
            } else {
                HairlineDivider()

                // Notifications
                StatusLine(
                    title = s.tr("通知权限", "Notifications"),
                    subtitle = if (health.notificationsGranted) s.tr("已开启", "Granted") else s.tr("未开启，提醒可能无法显示", "Not granted — reminders may not appear"),
                    granted = health.notificationsGranted,
                    okColor = okColor
                )
                if (!health.notificationsGranted) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openNotificationSettings(context)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(s.tr("一键申请", "Request"), style = MaterialTheme.typography.labelMedium) }

                        TextButton(onClick = { openNotificationSettings(context) }) {
                            Text(s.tr("系统通知设置", "Notification Settings"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HairlineDivider()

                // Exact alarms
                StatusLine(
                    title = s.tr("精确闹钟权限", "Exact Alarms"),
                    subtitle = if (health.exactAlarmGranted) s.tr("已开启", "Granted") else s.tr("未开启，提醒可能不准时", "Not granted — alarms may be delayed"),
                    granted = health.exactAlarmGranted,
                    okColor = okColor
                )
                if (!health.exactAlarmGranted) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
                        OutlinedButton(
                            onClick = {
                                startIntentSafely(
                                    context,
                                    viewModel.reminderScheduler.buildExactAlarmSettingsIntent(),
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(s.tr("前往开启精确闹钟", "Allow Exact Alarms"), style = MaterialTheme.typography.labelMedium) }
                    }
                }

                HairlineDivider()

                // Battery whitelist — clean AOSP status on standard ROMs; full helper on Honor / Huawei
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (health.isHonorOrHuaweiRom) {
                        val effectiveBatteryOk = health.isBatteryEffectivelyAllowed || prefs.batteryOptimizationManuallyConfirmed
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.tr("电池优化白名单", "Battery Optimization Exemption"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (effectiveBatteryOk) s.tr("已放行 ✓ 后台提醒受保护", "Allowed ✓ Background reminders protected") else s.tr("待放行 — 建议完成下方设置", "Pending — complete steps below"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (effectiveBatteryOk) okColor else MaterialTheme.colorScheme.error
                                )
                            }
                            StatusDotPill(granted = effectiveBatteryOk)
                        }

                        Spacer(Modifier.height(10.dp))
                        SubStatusRow(
                            label = s.tr("系统 AOSP 电池白名单接口", "AOSP Battery API Status"),
                            value = if (health.ignoringBatteryOptimizations) s.tr("已豁免", "Exempted") else s.tr("未豁免", "Not exempted"),
                            active = health.ignoringBatteryOptimizations,
                            okColor = okColor
                        )
                        SubStatusRow(
                            label = s.tr("用户手动确认（系统管家）", "Manual Phone Manager Confirmation"),
                            value = if (health.batteryManuallyConfirmed || prefs.batteryOptimizationManuallyConfirmed) s.tr("已确认", "Confirmed") else s.tr("未确认", "Not confirmed"),
                            active = health.batteryManuallyConfirmed || prefs.batteryOptimizationManuallyConfirmed,
                            okColor = okColor
                        )

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.tr(
                                "荣耀 / 华为 MagicOS 会在系统「应用启动管理」单独控制自启动，开启后上方系统 AOSP 接口不一定变绿。只要你在系统管家已允许，打开下方确认开关即可恢复正常状态显示。",
                                "On Honor / Huawei MagicOS, App Launch Management controls background start separately, so the AOSP API above may stay false even after allowing it. Once allowed in Phone Manager, flip the confirmation switch below."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        )
                    } else {
                        val batteryOk = health.ignoringBatteryOptimizations
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.tr("电池优化白名单", "Battery Optimization Exemption"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (batteryOk) s.tr("已放行 ✓ 后台提醒受保护", "Allowed ✓ Background reminders protected") else s.tr("待放行 — 建议完成下方设置", "Pending — complete steps below"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (batteryOk) okColor else MaterialTheme.colorScheme.error
                                )
                            }
                            StatusDotPill(granted = batteryOk)
                        }

                        Spacer(Modifier.height(10.dp))
                        SubStatusRow(
                            label = s.tr("系统电池白名单状态", "AOSP Battery Exemption"),
                            value = if (batteryOk) s.tr("已豁免", "Exempted") else s.tr("未豁免", "Not exempted"),
                            active = batteryOk,
                            okColor = okColor
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            startIntentSafely(
                                context,
                                viewModel.reminderScheduler.buildBatteryOptimizationRequestIntent(),
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.tr("一键申请忽略电池优化", "Request Battery Exemption"), style = MaterialTheme.typography.labelLarge)
                    }

                    if (health.isHonorOrHuaweiRom) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                startIntentSafely(context, viewModel.reminderScheduler.buildOemBackgroundLaunchIntent())
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.tr("打开系统应用启动管理", "Open App Launch Settings"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                if (health.isHonorOrHuaweiRom) {
                    HairlineDivider()
                    SwitchRow(
                        title = s.tr("我已在荣耀/系统管家中允许后台运行", "Confirmed in Phone Manager"),
                        subtitle = s.tr("手动确认后电池状态立即显示为已放行", "Confirming marks battery status as allowed"),
                        checked = prefs.batteryOptimizationManuallyConfirmed,
                        onCheckedChange = { checked -> viewModel.setBatteryManuallyConfirmed(checked) }
                    )
                }
            }

            HairlineDivider()

            // 5-second real test reminder diagnostics helper
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                OutlinedButton(
                    onClick = { viewModel.sendTestReminder() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.tr("发送 5 秒后测试提醒", "Send 5s Test Reminder"), style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    text = s.tr("点击后 5 秒将收到一条真实测试通知，可随时验证定时提醒是否准时送达", "Schedules a real test notification to arrive in 5 seconds so you can verify timed delivery"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        SubPageSpacer()

        val storage = feedback.storageStats
        var backupBytes by remember { mutableLongStateOf(0L) }
        LaunchedEffect(storage, feedback.message) {
            backupBytes = withContext(Dispatchers.IO) {
                File(context.filesDir, "auto_backups").listFiles { f -> f.isFile && f.extension == "zip" }
                    ?.sumOf { it.length() } ?: 0L
            }
        }

        Text(s.tr("存储空间", "Storage"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
        SettingsGroupCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (storage != null) {
                    StorageRow(s.tr("图片", "Images"), formatBytes(storage.imageBytes))
                    StorageRow(s.tr("语音", "Audio"), formatBytes(storage.audioBytes))
                    StorageRow(s.tr("手绘", "Sketches"), formatBytes(storage.sketchBytes))
                    StorageRow(s.tr("附件", "Attachments"), formatBytes(storage.fileBytes))
                    StorageRow(s.tr("本地备份", "Local Backups"), formatBytes(backupBytes))
                    HairlineDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StorageRow(
                        s.tr("总占用", "Total"),
                        formatBytes(storage.imageBytes + storage.audioBytes + storage.sketchBytes + storage.fileBytes + backupBytes),
                        bold = true
                    )
                    if (storage.orphanFileCount > 0 || storage.orphanBytes > 0) {
                        Text(
                            text = s.tr(
                                "检测到 ${storage.orphanFileCount} 个孤立文件（约 ${formatBytes(storage.orphanBytes)}）",
                                "${storage.orphanFileCount} orphan files found (~${formatBytes(storage.orphanBytes)})"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                    }
                } else {
                    Text(s.tr("正在统计存储占用…", "Calculating storage usage…"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { viewModel.cleanOrphanMedia() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.tr("清理孤立缓存文件", "Clean Orphan Cache Files"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

// ===========================================================================
// Shared UI primitives & helpers
// ===========================================================================

@Composable
private fun SubPageModifier(): Modifier =
    Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp)

@Composable
private fun SubPageSpacer() {
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    CreaminiCard(
        modifier = Modifier.fillMaxWidth(),
        colorKey = CardColorKey.DEFAULT,
        showAccentStrip = false,
        containerColor = MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(0.dp),
        content = content
    )
}

@Composable
private fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun SliderHeaderRow(label: String, valueText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp)
            )
        } else {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StatusLine(title: String, subtitle: String, granted: Boolean, okColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (granted) okColor else MaterialTheme.colorScheme.error)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
            )
        }
        StatusDotPill(granted = granted)
    }
}

@Composable
private fun StatusDotPill(granted: Boolean) {
    val s = CreaminiThemeTokens.strings
    val okColor = CreaminiThemeTokens.colors.success
    val fg = if (granted) okColor else CreaminiThemeTokens.colors.warning
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fg.copy(alpha = 0.13f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (granted) s.tr("正常 ✓", "OK ✓") else s.tr("待处理", "Action"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
private fun SubStatusRow(label: String, value: String, active: Boolean, okColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (active) okColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun settingsSectionTitle(s: CreaminiStrings, section: SettingsSection): String = when (section) {
    SettingsSection.HUB -> s.settings
    SettingsSection.APPEARANCE -> s.tr("外观与排版", "Appearance & Typography")
    SettingsSection.MARKDOWN -> s.tr("Markdown 与阅读", "Markdown & Reading")
    SettingsSection.GENERAL -> s.tr("常规、日历与待办", "General, Calendar & Todos")
    SettingsSection.PRIVACY -> s.tr("隐私与私密空间", "Privacy & Vault")
    SettingsSection.SYNC_BACKUP -> s.tr("云同步与本地备份", "Sync & Local Backup")
    SettingsSection.DIAGNOSTICS -> s.tr("提醒健康与存储", "Reminders & Storage")
}

private fun languageSummary(s: CreaminiStrings, lang: AppLanguage): String = when (lang) {
    AppLanguage.SYSTEM -> s.tr("跟随系统", "System")
    AppLanguage.ZH -> "简体中文"
    AppLanguage.EN -> "English"
}

private fun launchTabSummary(s: CreaminiStrings, tab: LaunchTab): String = when (tab) {
    LaunchTab.MEMO -> s.tabMemo
    LaunchTab.AI_CHAT -> s.tabAiChat
    LaunchTab.TODO -> s.tabTodo
    LaunchTab.CALENDAR -> s.tabCalendar
    LaunchTab.LAST_USED -> s.tr("上次打开", "Last Used")
}

private fun markdownSummary(s: CreaminiStrings, prefs: AppPreferences): String {
    val md = prefs.markdownSettings
    val active = buildList {
        if (md.highlightQuotedText) add(s.tr("引号高亮", "Quotes"))
        if (md.coloredHeadings) add(s.tr("标题分色", "Headings"))
        if (md.codeWrapLines) add(s.tr("代码换行", "Wrap"))
        if (md.showCodeLineNumbers) add(s.tr("代码行号", "Line #"))
        if (md.enableLatex) add("LaTeX")
        if (md.enableMermaid) add("Mermaid")
        if (md.defaultFoldThinking) add(s.tr("折叠思考", "Fold AI"))
    }
    return if (active.isEmpty()) s.tr("全部扩展项已关闭", "All extensions off") else active.joinToString(" · ")
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return when {
        kb < 1.0 -> "${bytes} B"
        kb < 1024.0 -> String.format(Locale.US, "%.1f KB", kb)
        kb < 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f MB", kb / 1024.0)
        else -> String.format(Locale.US, "%.2f GB", kb / (1024.0 * 1024.0))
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
