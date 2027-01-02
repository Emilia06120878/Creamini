package com.creamini.app

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.creamini.app.feature.aichat.AiChatListScreen
import com.creamini.app.feature.aichat.AiChatReaderScreen
import com.creamini.app.feature.aichat.AiChatViewModel
import com.creamini.app.feature.calendar.CalendarDayDetailScreen
import com.creamini.app.feature.calendar.CalendarScreen
import com.creamini.app.feature.calendar.CalendarViewModel
import com.creamini.app.feature.calendar.parseCalendarEpochDay
import com.creamini.app.feature.memo.ArchiveScreen
import com.creamini.app.feature.memo.MemoEditorScreen
import com.creamini.app.feature.memo.MemoListScreen
import com.creamini.app.feature.memo.MemoViewModel
import com.creamini.app.feature.memo.TemplatePickerDialog
import com.creamini.app.feature.memo.TrashScreen
import com.creamini.app.feature.onboarding.CreaminiInspirationDialog
import com.creamini.app.feature.onboarding.FirstLaunchPermissionSheet
import com.creamini.app.feature.onboarding.WhatsNewChangelogDialog
import com.creamini.app.feature.search.SearchScreen
import com.creamini.app.feature.search.SearchViewModel
import com.creamini.app.feature.settings.SettingsScreen
import com.creamini.app.feature.settings.SettingsViewModel
import com.creamini.app.feature.todo.TodoScreen
import com.creamini.app.feature.todo.TodoViewModel
import com.creamini.app.feature.vault.PinBiometricGateScreen
import com.creamini.app.feature.vault.PrivateVaultScreen
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.ThemeQuickSwitchMenu
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiTheme
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.toCssThemeVariables
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.LaunchTab
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.NoteType
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object ShellRoutes {
    const val TAB_MEMO = "tab_memo"
    const val TAB_AI_CHAT = "tab_ai_chat"
    const val TAB_TODO = "tab_todo"
    const val TAB_CALENDAR = "tab_calendar"

    const val MEMO_EDITOR_PATTERN = "memo_editor/{noteId}"
    const val AI_READER_PATTERN = "ai_reader/{noteId}"
    const val CALENDAR_DAY_PATTERN = "calendar_day/{epochDay}"

    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val VAULT = "vault"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"

    val topLevelRoutes = setOf(TAB_MEMO, TAB_AI_CHAT, TAB_TODO, TAB_CALENDAR)

    fun memoEditor(noteId: String) = "memo_editor/$noteId"
    fun aiReader(noteId: String) = "ai_reader/$noteId"
    fun calendarDay(date: LocalDate) = "calendar_day/${date.toEpochDay()}"
}

private val TOP_TABS = listOf(LaunchTab.MEMO, LaunchTab.AI_CHAT, LaunchTab.TODO, LaunchTab.CALENDAR)

private fun tabRoute(tab: LaunchTab): String = when (tab) {
    LaunchTab.AI_CHAT -> ShellRoutes.TAB_AI_CHAT
    LaunchTab.TODO -> ShellRoutes.TAB_TODO
    LaunchTab.CALENDAR -> ShellRoutes.TAB_CALENDAR
    else -> ShellRoutes.TAB_MEMO
}

private fun routeToTab(route: String?): LaunchTab = when (route) {
    ShellRoutes.TAB_AI_CHAT -> LaunchTab.AI_CHAT
    ShellRoutes.TAB_TODO -> LaunchTab.TODO
    ShellRoutes.TAB_CALENDAR -> LaunchTab.CALENDAR
    else -> LaunchTab.MEMO
}

private fun resolveInitialTab(prefs: AppPreferences): LaunchTab {
    val requested = prefs.launchTab
    val tab = if (requested == LaunchTab.LAST_USED) prefs.lastUsedTab else requested
    return if (tab in TOP_TABS) tab else LaunchTab.MEMO
}

@Composable
fun CreaminiAppShell(
    mainViewModel: MainViewModel,
    windowSizeClass: WindowSizeClass,
    onPrivateScreenVisibilityChanged: (Boolean) -> Unit
) {
    val prefs by mainViewModel.preferences.collectAsState()
    val customFontPath = remember(prefs.customFonts, prefs.selectedCustomFontId) {
        prefs.customFonts.firstOrNull { it.id == prefs.selectedCustomFontId }?.filePath
    }

    CreaminiTheme(
        themeMode = prefs.themeMode,
        dayThemePreference = prefs.dayThemePreference,
        highlightColorKey = prefs.highlightColorKey,
        applyHighlightAsAppAccent = prefs.applyHighlightAsAppAccent,
        language = prefs.language,
        fontPreset = prefs.fontPreset,
        customFontFilePath = customFontPath,
        bodyFontSizeSp = prefs.bodyFontSizeSp,
        lineHeightMultiplier = prefs.lineHeightMultiplier
    ) {
        val s = CreaminiThemeTokens.strings
        val colors = CreaminiThemeTokens.colors
        val hl = colors.activeHighlight

        val initialPrefs by produceState<AppPreferences?>(initialValue = null) {
            value = mainViewModel.currentPreferences()
        }
        val startPrefs = initialPrefs
        if (startPrefs == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Creamini",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            return@CreaminiTheme
        }

        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        val memoViewModel: MemoViewModel = hiltViewModel()
        val aiChatViewModel: AiChatViewModel = hiltViewModel()
        val todoViewModel: TodoViewModel = hiltViewModel()
        val calendarViewModel: CalendarViewModel = hiltViewModel()
        val settingsViewModel: SettingsViewModel = hiltViewModel()
        val searchViewModel: SearchViewModel = hiltViewModel()

        val isAppUnlocked by mainViewModel.isAppUnlocked.collectAsState()
        val isAppLocked = prefs.appLockEnabled && !isAppUnlocked
        val inspirationStats by mainViewModel.inspirationStats.collectAsState()

        var showTemplatePicker by rememberSaveable { mutableStateOf(false) }
        var todoQuickAddTrigger by rememberSaveable { mutableStateOf(false) }
        var aiImportTrigger by rememberSaveable { mutableStateOf(false) }
        var calendarNewEventTrigger by rememberSaveable { mutableStateOf(false) }

        var inspirationOpen by remember { mutableStateOf(false) }
        var manualChangelogOpen by remember { mutableStateOf(false) }
        var autoChangelogDismissed by rememberSaveable { mutableStateOf(false) }

        // Easter Egg bubble & confetti state
        var bubbleVisible by remember { mutableStateOf(false) }
        var bubbleText by remember { mutableStateOf("") }
        var bubbleNonce by remember { mutableIntStateOf(0) }
        var confettiBurstId by remember { mutableIntStateOf(0) }
        var creaminiTitleCenter by remember { mutableStateOf<Offset?>(null) }

        LaunchedEffect(bubbleNonce) {
            if (bubbleNonce > 0) {
                delay(2800L)
                bubbleVisible = false
            }
        }

        fun showHealingBubble() {
            bubbleText = pickHealingQuote(
                isEn = s.isEn,
                theme = colors.resolvedTheme,
                seed = bubbleNonce + prefs.easterEggTapCount
            )
            bubbleNonce++
            bubbleVisible = true
        }

        val startRoute = remember { tabRoute(resolveInitialTab(startPrefs)) }

        fun switchTab(tab: LaunchTab) {
            val concrete = if (tab == LaunchTab.LAST_USED || tab !in TOP_TABS) {
                if (prefs.lastUsedTab in TOP_TABS) prefs.lastUsedTab else LaunchTab.MEMO
            } else {
                tab
            }
            navController.navigate(tabRoute(concrete)) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            mainViewModel.recordLastTab(concrete)
        }

        fun openNote(noteId: String, isAiChat: Boolean) {
            if (noteId.isBlank()) return
            navController.navigate(if (isAiChat) ShellRoutes.aiReader(noteId) else ShellRoutes.memoEditor(noteId)) {
                launchSingleTop = true
            }
        }

        fun createAndOpenMemo(type: NoteType) {
            scope.launch {
                val note = memoViewModel.createBlankMemo(type)
                openNote(note.id, isAiChat = false)
            }
        }

        fun handleItemNavigation(type: LinkItemType, id: String) {
            when (type) {
                LinkItemType.MEMO -> openNote(id, isAiChat = false)
                LinkItemType.AI_CHAT -> openNote(id, isAiChat = true)
                LinkItemType.TODO -> switchTab(LaunchTab.TODO)
                LinkItemType.EVENT -> switchTab(LaunchTab.CALENDAR)
            }
        }

        // Collect one-shot nav commands from intents, shortcuts, and widgets
        LaunchedEffect(Unit) {
            mainViewModel.navCommands.collect { command ->
                mainViewModel.clearNavCommandReplay()
                when (command) {
                    is AppNavCommand.OpenNote -> openNote(command.noteId, command.isAiChat)
                    AppNavCommand.CreateNewMemo -> createAndOpenMemo(NoteType.MEMO_RICH)
                    AppNavCommand.CreateNewTodo -> {
                        todoQuickAddTrigger = true
                        switchTab(LaunchTab.TODO)
                    }

                    AppNavCommand.CreateNewEvent -> {
                        calendarNewEventTrigger = true
                        switchTab(LaunchTab.CALENDAR)
                    }

                    AppNavCommand.OpenImportMd -> {
                        aiImportTrigger = true
                        switchTab(LaunchTab.AI_CHAT)
                    }

                    is AppNavCommand.SwitchTab -> switchTab(command.tab)
                    is AppNavCommand.ShowMessage -> snackbarHostState.showSnackbar(command.text)
                }
            }
        }

        // Dynamic FLAG_SECURE tracking: vault route, open private memo/AI chat, or active app-lock gate
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isTabRoute = currentRoute in ShellRoutes.topLevelRoutes
        val currentTab = routeToTab(currentRoute)

        val openNoteIdForPrivacy: String? = when (currentRoute) {
            ShellRoutes.MEMO_EDITOR_PATTERN,
            ShellRoutes.AI_READER_PATTERN -> backStackEntry?.arguments?.getString("noteId")

            else -> null
        }

        val noteIsPrivate by produceState(initialValue = false, currentRoute, openNoteIdForPrivacy) {
            value = false
            val id = openNoteIdForPrivacy ?: return@produceState
            when (currentRoute) {
                ShellRoutes.MEMO_EDITOR_PATTERN -> memoViewModel.observeNote(id).collect { value = it?.isPrivate == true }
                ShellRoutes.AI_READER_PATTERN -> aiChatViewModel.observeNote(id).collect { value = it?.isPrivate == true }
            }
        }

        val privateVisible = isAppLocked || currentRoute == ShellRoutes.VAULT || noteIsPrivate
        LaunchedEffect(privateVisible) {
            onPrivateScreenVisibilityChanged(privateVisible)
        }
        DisposableEffect(Unit) {
            onDispose { onPrivateScreenVisibilityChanged(false) }
        }

        val resolvedTheme = colors.resolvedTheme
        val themeVars = remember(
            resolvedTheme,
            prefs.bodyFontSizeSp,
            prefs.lineHeightMultiplier,
            prefs.highlightColorKey,
            prefs.applyHighlightAsAppAccent,
            prefs.markdownSettings.coloredHeadings,
            prefs.markdownSettings.headingColors
        ) {
            toCssThemeVariables(
                resolved = resolvedTheme,
                bodyFontSizeSp = prefs.bodyFontSizeSp,
                lineHeightMultiplier = prefs.lineHeightMultiplier,
                highlightColorKey = prefs.highlightColorKey,
                applyHighlightAsAppAccent = prefs.applyHighlightAsAppAccent,
                coloredHeadings = prefs.markdownSettings.coloredHeadings,
                customHeadingColors = prefs.markdownSettings.headingColors
            )
        }

        val onEasterSingleTap: () -> Unit = {
            mainViewModel.incrementEasterEggTap()
            confettiBurstId++
            showHealingBubble()
        }
        val onEasterOpenDialog: () -> Unit = {
            mainViewModel.incrementEasterEggTap()
            confettiBurstId++
            bubbleVisible = false
            inspirationOpen = true
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val navGraphContent: @Composable (Modifier) -> Unit = { hostModifier ->
                NavHost(
                    navController = navController,
                    startDestination = startRoute,
                    modifier = hostModifier,
                    enterTransition = {
                        if (initialState.destination.route in ShellRoutes.topLevelRoutes &&
                            targetState.destination.route in ShellRoutes.topLevelRoutes
                        ) {
                            fadeIn(animationSpec = tween(220)) +
                                slideInVertically(animationSpec = tween(220), initialOffsetY = { 14 })
                        } else {
                            fadeIn(animationSpec = tween(240)) +
                                slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    initialOffsetX = { it }
                                )
                        }
                    },
                    exitTransition = {
                        if (initialState.destination.route in ShellRoutes.topLevelRoutes &&
                            targetState.destination.route in ShellRoutes.topLevelRoutes
                        ) {
                            fadeOut(animationSpec = tween(220)) +
                                slideOutVertically(animationSpec = tween(220), targetOffsetY = { -14 })
                        } else {
                            fadeOut(animationSpec = tween(220)) +
                                slideOutHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    targetOffsetX = { -it / 4 }
                                )
                        }
                    },
                    popEnterTransition = {
                        if (initialState.destination.route in ShellRoutes.topLevelRoutes &&
                            targetState.destination.route in ShellRoutes.topLevelRoutes
                        ) {
                            fadeIn(animationSpec = tween(220)) +
                                slideInVertically(animationSpec = tween(220), initialOffsetY = { 14 })
                        } else {
                            fadeIn(animationSpec = tween(240)) +
                                slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    initialOffsetX = { -it / 4 }
                                )
                        }
                    },
                    popExitTransition = {
                        if (initialState.destination.route in ShellRoutes.topLevelRoutes &&
                            targetState.destination.route in ShellRoutes.topLevelRoutes
                        ) {
                            fadeOut(animationSpec = tween(220)) +
                                slideOutVertically(animationSpec = tween(220), targetOffsetY = { -14 })
                        } else {
                            fadeOut(animationSpec = tween(220)) +
                                slideOutHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    targetOffsetX = { it }
                                )
                        }
                    }
                ) {
                    composable(ShellRoutes.TAB_MEMO) {
                        MemoListScreen(
                            viewModel = memoViewModel,
                            onOpenMemo = { id -> openNote(id, isAiChat = false) },
                            onOpenArchive = { navController.navigate(ShellRoutes.ARCHIVE) },
                            onOpenTrash = { navController.navigate(ShellRoutes.TRASH) },
                            onOpenTemplates = { showTemplatePicker = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    composable(ShellRoutes.TAB_AI_CHAT) {
                        AiChatListScreen(
                            viewModel = aiChatViewModel,
                            onOpenChat = { id -> openNote(id, isAiChat = true) },
                            modifier = Modifier.fillMaxSize(),
                            triggerImport = aiImportTrigger,
                            onConsumedTriggerImport = { aiImportTrigger = false }
                        )
                    }
                    composable(ShellRoutes.TAB_TODO) {
                        TodoScreen(
                            viewModel = todoViewModel,
                            onOpenMemo = { id -> openNote(id, isAiChat = false) },
                            triggerQuickAdd = todoQuickAddTrigger,
                            onConsumedQuickAdd = { todoQuickAddTrigger = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    composable(ShellRoutes.TAB_CALENDAR) {
                        CalendarScreen(
                            viewModel = calendarViewModel,
                            onOpenDayDetail = { date ->
                                calendarViewModel.selectDate(date)
                                navController.navigate(ShellRoutes.calendarDay(date)) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenMemo = { id, isAiChat -> openNote(id, isAiChat) },
                            onOpenTodoTab = { switchTab(LaunchTab.TODO) },
                            triggerNewEvent = calendarNewEventTrigger,
                            onConsumedNewEvent = { calendarNewEventTrigger = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    composable(ShellRoutes.CALENDAR_DAY_PATTERN) { entry ->
                        val rawEpochDay = entry.arguments?.getString("epochDay")
                        val initialDate = remember(rawEpochDay) { parseCalendarEpochDay(rawEpochDay) }
                        var appliedInitialDate by rememberSaveable(rawEpochDay) { mutableStateOf(false) }
                        LaunchedEffect(rawEpochDay) {
                            if (!appliedInitialDate) {
                                calendarViewModel.selectDate(initialDate)
                                appliedInitialDate = true
                            }
                        }
                        CalendarDayDetailScreen(
                            viewModel = calendarViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenMemo = { id, isAiChat -> openNote(id, isAiChat) },
                            onOpenTodoTab = { switchTab(LaunchTab.TODO) }
                        )
                    }
                    composable(ShellRoutes.MEMO_EDITOR_PATTERN) { entry ->
                        val noteId = entry.arguments?.getString("noteId").orEmpty()
                        MemoEditorScreen(
                            noteId = noteId,
                            preferences = prefs,
                            viewModel = memoViewModel,
                            onBack = { navController.popBackStack() },
                            onNavigateToItem = { type, id -> handleItemNavigation(type, id) }
                        )
                    }
                    composable(ShellRoutes.AI_READER_PATTERN) { entry ->
                        val noteId = entry.arguments?.getString("noteId").orEmpty()
                        AiChatReaderScreen(
                            noteId = noteId,
                            preferences = prefs,
                            themeCssVars = themeVars,
                            viewModel = aiChatViewModel,
                            onBack = { navController.popBackStack() },
                            onNavigateToItem = { type, id -> handleItemNavigation(type, id) }
                        )
                    }
                    composable(ShellRoutes.SEARCH) {
                        SearchScreen(
                            viewModel = searchViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenNote = { id, isAiChat -> openNote(id, isAiChat) },
                            onOpenTodoTab = { switchTab(LaunchTab.TODO) },
                            onOpenCalendarTab = { switchTab(LaunchTab.CALENDAR) }
                        )
                    }
                    composable(ShellRoutes.SETTINGS) {
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenVault = { navController.navigate(ShellRoutes.VAULT) },
                            onOpenArchive = { navController.navigate(ShellRoutes.ARCHIVE) },
                            onOpenTrash = { navController.navigate(ShellRoutes.TRASH) }
                        )
                    }
                    composable(ShellRoutes.VAULT) {
                        PrivateVaultScreen(
                            biometricAllowed = prefs.biometricEnabled,
                            onBack = { navController.popBackStack() },
                            onOpenNote = { id, isAiChat -> openNote(id, isAiChat) }
                        )
                    }
                    composable(ShellRoutes.ARCHIVE) {
                        ArchiveScreen(
                            viewModel = memoViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenNote = { id, isAiChat -> openNote(id, isAiChat) }
                        )
                    }
                    composable(ShellRoutes.TRASH) {
                        TrashScreen(
                            viewModel = memoViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            if (windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact) {
                CompactShellScaffold(
                    currentTab = currentTab,
                    isTabRoute = isTabRoute,
                    prefs = prefs,
                    s = s,
                    snackbarHostState = snackbarHostState,
                    onTabSelected = { tab -> switchTab(tab) },
                    onOpenSearch = { navController.navigate(ShellRoutes.SEARCH) },
                    onOpenVault = { navController.navigate(ShellRoutes.VAULT) },
                    onOpenSettings = { navController.navigate(ShellRoutes.SETTINGS) },
                    onThemeSelected = { mode -> mainViewModel.setThemeMode(mode) },
                    onMainFabClick = {
                        when (currentTab) {
                            LaunchTab.MEMO -> createAndOpenMemo(NoteType.MEMO_RICH)
                            LaunchTab.AI_CHAT -> {
                                aiImportTrigger = true
                                switchTab(LaunchTab.AI_CHAT)
                            }

                            LaunchTab.TODO -> {
                                todoQuickAddTrigger = true
                                switchTab(LaunchTab.TODO)
                            }

                            LaunchTab.CALENDAR -> {
                                calendarNewEventTrigger = true
                                switchTab(LaunchTab.CALENDAR)
                            }

                            LaunchTab.LAST_USED -> createAndOpenMemo(NoteType.MEMO_RICH)
                        }
                    },
                    onCreateMarkdownMemo = { createAndOpenMemo(NoteType.MEMO_MD) },
                    onOpenTemplates = { showTemplatePicker = true },
                    onEasterSingleTap = onEasterSingleTap,
                    onEasterOpenDialog = onEasterOpenDialog,
                    onTitleCenterPositioned = { creaminiTitleCenter = it },
                    content = navGraphContent
                )
            } else {
                MediumExpandedShell(
                    currentTab = currentTab,
                    currentRoute = currentRoute,
                    isTabRoute = isTabRoute,
                    prefs = prefs,
                    s = s,
                    snackbarHostState = snackbarHostState,
                    onTabSelected = { tab -> switchTab(tab) },
                    onOpenSearch = { navController.navigate(ShellRoutes.SEARCH) },
                    onOpenVault = { navController.navigate(ShellRoutes.VAULT) },
                    onOpenSettings = { navController.navigate(ShellRoutes.SETTINGS) },
                    onThemeSelected = { mode -> mainViewModel.setThemeMode(mode) },
                    onMainFabClick = {
                        when (currentTab) {
                            LaunchTab.MEMO -> createAndOpenMemo(NoteType.MEMO_RICH)
                            LaunchTab.AI_CHAT -> aiImportTrigger = true
                            LaunchTab.TODO -> todoQuickAddTrigger = true
                            LaunchTab.CALENDAR -> calendarNewEventTrigger = true
                            LaunchTab.LAST_USED -> createAndOpenMemo(NoteType.MEMO_RICH)
                        }
                    },
                    onEasterSingleTap = onEasterSingleTap,
                    onEasterOpenDialog = onEasterOpenDialog,
                    onTitleCenterPositioned = { creaminiTitleCenter = it },
                    content = navGraphContent
                )
            }

            // Soft warm floating healing bubble below top bar (100% opaque solidBg, 2.8s auto-dismiss)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 66.dp)
                    .zIndex(15f),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedVisibility(
                    visible = bubbleVisible && !isAppLocked,
                    enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(tween(200)),
                    exit = fadeOut(tween(200)) + slideOutVertically(targetOffsetY = { -it / 3 })
                ) {
                    Surface(
                        onClick = { bubbleVisible = false },
                        shape = RoundedCornerShape(24.dp),
                        color = hl.solidBg,
                        contentColor = hl.ink,
                        shadowElevation = 10.dp,
                        border = BorderStroke(1.dp, hl.border.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = hl.ink, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = bubbleText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = hl.ink
                            )
                        }
                    }
                }
            }

            // Lightweight non-interactive confetti overlay
            val density = LocalDensity.current
            val confettiOrigin = creaminiTitleCenter ?: with(density) { Offset(90.dp.toPx(), 48.dp.toPx()) }
            Box(modifier = Modifier.fillMaxSize().zIndex(14f)) {
                ConfettiBurstOverlay(
                    burstId = confettiBurstId,
                    origin = confettiOrigin,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isAppLocked) {
                BackHandler(enabled = true) { /* Block back while app is locked */ }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(20f),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PinBiometricGateScreen(
                        title = s.tr("解锁 Creamini", "Unlock Creamini"),
                        subtitle = s.tr("应用锁已开启，请验证身份后继续", "App Lock is on. Verify your identity to continue"),
                        securityManager = mainViewModel.securityManager,
                        biometricAllowed = prefs.biometricEnabled,
                        allowResetOnForgot = true,
                        onUnlocked = { mainViewModel.securityManager.unlockApp() },
                        onResetVault = { settingsViewModel.resetPrivateVaultOnForgottenPin() }
                    )
                }
            }

            // Mutually exclusive modal flow: Inspiration -> Manual Changelog -> Templates -> Onboarding -> Auto Changelog
            when {
                inspirationOpen -> {
                    CreaminiInspirationDialog(
                        stats = inspirationStats,
                        versionName = BuildConfig.VERSION_NAME,
                        tapCount = prefs.easterEggTapCount,
                        onOpenChangelog = {
                            inspirationOpen = false
                            manualChangelogOpen = true
                        },
                        onDismiss = { inspirationOpen = false }
                    )
                }

                manualChangelogOpen -> {
                    WhatsNewChangelogDialog(
                        onDismiss = {
                            manualChangelogOpen = false
                            if (prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
                                mainViewModel.markVersionSeen(BuildConfig.VERSION_CODE)
                            }
                        }
                    )
                }

                showTemplatePicker -> {
                    val memoListState by memoViewModel.listState.collectAsState()
                    TemplatePickerDialog(
                        templates = memoListState.templates,
                        onDismiss = { showTemplatePicker = false },
                        onSelect = { template ->
                            showTemplatePicker = false
                            scope.launch {
                                val note = memoViewModel.createFromTemplate(template)
                                openNote(note.id, note.type == NoteType.AI_CHAT)
                            }
                        },
                        onDeleteCustom = { id -> memoViewModel.deleteCustomTemplate(id) }
                    )
                }

                (!prefs.hasCompletedOnboarding && !isAppLocked) -> {
                    Box(modifier = Modifier.fillMaxSize().zIndex(18f)) {
                        FirstLaunchPermissionSheet(
                            reminderScheduler = mainViewModel.reminderScheduler,
                            batteryManuallyConfirmed = prefs.batteryOptimizationManuallyConfirmed,
                            onConfirmBatteryManually = { confirmed ->
                                mainViewModel.setBatteryManuallyConfirmed(confirmed)
                            },
                            onComplete = {
                                bubbleVisible = false
                                val isUpgradeFromV010 = prefs.lastSeenVersionCode in 1 until BuildConfig.VERSION_CODE
                                mainViewModel.completeOnboarding()
                                if (!isUpgradeFromV010) {
                                    // Fresh install: mark current version seen so What's New doesn't immediately follow
                                    mainViewModel.markVersionSeen(BuildConfig.VERSION_CODE)
                                    autoChangelogDismissed = true
                                }
                                // Upgrader keeps lastSeenVersionCode < VERSION_CODE so the next branch shows What's New cleanly.
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                (!isAppLocked && !autoChangelogDismissed && prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE) -> {
                    WhatsNewChangelogDialog(
                        onDismiss = {
                            autoChangelogDismissed = true
                            mainViewModel.markVersionSeen(BuildConfig.VERSION_CODE)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InteractiveCreaminiTitle(
    onSingleTap: () -> Unit,
    onOpenInspiration: () -> Unit,
    onCenterPositioned: (Offset) -> Unit,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var recentTaps by remember { mutableStateOf<List<Long>>(emptyList()) }

    Text(
        text = "Creamini",
        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 13.sp else MaterialTheme.typography.titleLarge.fontSize,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) onCenterPositioned(coords.boundsInRoot().center)
            }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = keyframes {
                                durationMillis = 380
                                0.90f at 80
                                1.08f at 210
                            }
                        )
                    }
                    val now = System.currentTimeMillis()
                    val updated = recentTaps.filter { now - it <= 1200L } + now
                    if (updated.size >= 3) {
                        recentTaps = emptyList()
                        performCrispVibration(context)
                        onOpenInspiration()
                    } else {
                        recentTaps = updated
                        onSingleTap()
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    performCrispVibration(context)
                    onOpenInspiration()
                }
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

private fun performCrispVibration(context: Context) {
    runCatching {
        val effect = VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator?.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator?.hasVibrator() == true) vibrator.vibrate(effect)
        }
    }
}

private data class ConfettiParticle(
    val vxDp: Float,
    val vyDp: Float,
    val sizeDp: Float,
    val initialRotation: Float,
    val spinDegPerSec: Float,
    val shape: Int,
    val color: Color
)

@Composable
private fun ConfettiBurstOverlay(
    burstId: Int,
    origin: Offset,
    modifier: Modifier = Modifier
) {
    if (burstId <= 0) return

    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    val palette = listOf(
        Color(0xFFE7B84B), // warm gold
        Color(0xFFBF7E45), // caramel
        Color(0xFFF28BB4), // sakura pink
        Color(0xFF7CCB92), // matcha green
        Color(0xFF7EB2E6), // sky blue
        Color(0xFFB298E6)  // lilac
    )
    val particles = remember(burstId, origin) {
        val rng = kotlin.random.Random(burstId * 73856093L + origin.x.toLong() * 31L + origin.y.toLong())
        List(32) { index ->
            val angleRad = Math.toRadians((-90.0 + (rng.nextFloat() - 0.5f) * 210.0))
            val speedDp = 240f + rng.nextFloat() * 360f
            ConfettiParticle(
                vxDp = (kotlin.math.cos(angleRad) * speedDp).toFloat(),
                vyDp = (kotlin.math.sin(angleRad) * speedDp).toFloat(),
                sizeDp = 4.5f + rng.nextFloat() * 4.5f,
                initialRotation = rng.nextFloat() * 360f,
                spinDegPerSec = (rng.nextFloat() - 0.5f) * 760f,
                shape = index % 3,
                color = palette[index % palette.size]
            )
        }
    }

    LaunchedEffect(burstId) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1450, easing = LinearEasing))
    }

    Canvas(modifier = modifier) {
        val t = progress.value.coerceIn(0f, 1f)
        if (t < 1f) {
            val sec = t * 1.45f
            val alpha = (1f - t * t).coerceIn(0f, 1f)
            val d = density.density
            val gravityPx = 880f * d

            particles.forEach { p ->
                // Air drag slows horizontal/outward velocity, gravity pulls downward
                val x = origin.x + (p.vxDp * d) * sec * (1f - 0.32f * t)
                val y = origin.y + (p.vyDp * d) * sec * (1f - 0.18f * t) + 0.5f * gravityPx * sec * sec
                val rot = p.initialRotation + p.spinDegPerSec * sec
                val r = p.sizeDp * d
                val color = p.color.copy(alpha = alpha)
                val center = Offset(x, y)

                rotate(degrees = rot, pivot = center) {
                    when (p.shape) {
                        0 -> drawRoundRect(
                            color = color,
                            topLeft = Offset(x - r * 0.85f, y - r * 0.55f),
                            size = Size(r * 1.7f, r * 1.1f),
                            cornerRadius = CornerRadius(r * 0.2f, r * 0.2f)
                        )

                        1 -> drawCircle(
                            color = color,
                            radius = r * 0.7f,
                            center = center
                        )

                        else -> {
                            val starPath = Path()
                            for (i in 0 until 8) {
                                val angle = Math.toRadians((i * 45.0) - 90.0)
                                val radius = if (i % 2 == 0) r * 1.15f else r * 0.42f
                                val px = x + (kotlin.math.cos(angle) * radius).toFloat()
                                val py = y + (kotlin.math.sin(angle) * radius).toFloat()
                                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                            }
                            starPath.close()
                            drawPath(path = starPath, color = color)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactShellScaffold(
    currentTab: LaunchTab,
    isTabRoute: Boolean,
    prefs: AppPreferences,
    s: CreaminiStrings,
    snackbarHostState: SnackbarHostState,
    onTabSelected: (LaunchTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onThemeSelected: (com.creamini.core.model.ThemeMode) -> Unit,
    onMainFabClick: () -> Unit,
    onCreateMarkdownMemo: () -> Unit,
    onOpenTemplates: () -> Unit,
    onEasterSingleTap: () -> Unit,
    onEasterOpenDialog: () -> Unit,
    onTitleCenterPositioned: (Offset) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isTabRoute) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InteractiveCreaminiTitle(
                                onSingleTap = onEasterSingleTap,
                                onOpenInspiration = onEasterOpenDialog,
                                onCenterPositioned = onTitleCenterPositioned
                            )
                            if (currentTab != LaunchTab.MEMO) {
                                Spacer(Modifier.width(6.dp))
                                HighlightedTextBadge(text = tabLabel(s, currentTab))
                            }
                        }
                    },
                    actions = {
                        Box {
                            var showThemeMenu by remember { mutableStateOf(false) }
                            IconButton(
                                onClick = { showThemeMenu = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = s.tr("快速切换主题", "Quick Theme Switch"),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            ThemeQuickSwitchMenu(
                                expanded = showThemeMenu,
                                onDismissRequest = { showThemeMenu = false },
                                selectedMode = prefs.themeMode,
                                onModeSelected = onThemeSelected
                            )
                        }
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = s.search,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenVault,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = s.tr("私密空间", "Private Vault"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = s.settings,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        },
        bottomBar = {
            if (isTabRoute) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    TOP_TABS.forEach { tab ->
                        val selected = currentTab == tab && isTabRoute
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onTabSelected(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tabLabel(s, tab)) },
                            label = { Text(tabLabel(s, tab), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (isTabRoute) {
                Column(horizontalAlignment = Alignment.End) {
                    if (currentTab == LaunchTab.MEMO) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryPillFab(
                                label = "Markdown",
                                icon = Icons.Default.Code,
                                onClick = onCreateMarkdownMemo
                            )
                            SecondaryPillFab(
                                label = s.tr("模板", "Template"),
                                icon = Icons.Default.Dashboard,
                                onClick = onOpenTemplates
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    val (label, icon) = tabFabLabelAndIcon(s, currentTab)
                    ExtendedFloatingActionButton(
                        onClick = onMainFabClick,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(icon, contentDescription = null) },
                        text = { Text(label, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
        }
    ) { innerPadding ->
        content(
            if (isTabRoute) {
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            } else {
                Modifier.fillMaxSize()
            }
        )
    }
}

@Composable
private fun SecondaryPillFab(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MediumExpandedShell(
    currentTab: LaunchTab,
    currentRoute: String?,
    isTabRoute: Boolean,
    prefs: AppPreferences,
    s: CreaminiStrings,
    snackbarHostState: SnackbarHostState,
    onTabSelected: (LaunchTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onThemeSelected: (com.creamini.core.model.ThemeMode) -> Unit,
    onMainFabClick: () -> Unit,
    onEasterSingleTap: () -> Unit,
    onEasterOpenDialog: () -> Unit,
    onTitleCenterPositioned: (Offset) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isTabRoute) Modifier.padding(innerPadding) else Modifier)
        ) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.surface,
                header = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Spacer(Modifier.height(8.dp))
                        InteractiveCreaminiTitle(
                            onSingleTap = onEasterSingleTap,
                            onOpenInspiration = onEasterOpenDialog,
                            onCenterPositioned = onTitleCenterPositioned,
                            compact = true
                        )
                        HighlightedTextBadge(text = "v${BuildConfig.VERSION_NAME}")
                        SmallFloatingActionButton(
                            onClick = onMainFabClick,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = tabFabLabelAndIcon(s, currentTab).first
                            )
                        }
                        Box {
                            var showThemeMenu by remember { mutableStateOf(false) }
                            IconButton(onClick = { showThemeMenu = true }) {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = s.tr("快速切换主题", "Quick Theme Switch"),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            ThemeQuickSwitchMenu(
                                expanded = showThemeMenu,
                                onDismissRequest = { showThemeMenu = false },
                                selectedMode = prefs.themeMode,
                                onModeSelected = onThemeSelected
                            )
                        }
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = s.search,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            ) {
                Spacer(Modifier.height(8.dp))
                TOP_TABS.forEach { tab ->
                    NavigationRailItem(
                        selected = isTabRoute && currentTab == tab,
                        onClick = { onTabSelected(tab) },
                        icon = { Icon(tabIcon(tab), contentDescription = tabLabel(s, tab)) },
                        label = { Text(tabLabel(s, tab), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                Spacer(Modifier.weight(1f))
                NavigationRailItem(
                    selected = currentRoute == ShellRoutes.VAULT,
                    onClick = onOpenVault,
                    icon = { Icon(Icons.Default.Lock, contentDescription = s.tr("私密空间", "Private Vault")) },
                    label = { Text(s.tr("私密", "Vault"), style = MaterialTheme.typography.labelSmall) }
                )
                NavigationRailItem(
                    selected = currentRoute == ShellRoutes.SETTINGS,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Settings, contentDescription = s.settings) },
                    label = { Text(s.settings, style = MaterialTheme.typography.labelSmall) }
                )
                Spacer(Modifier.height(12.dp))
            }

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.8.dp)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 1280.dp)
                        .fillMaxHeight()
                ) {
                    content(Modifier.fillMaxSize())
                }
            }
        }
    }
}

private fun tabFabLabelAndIcon(s: CreaminiStrings, tab: LaunchTab): Pair<String, ImageVector> = when (tab) {
    LaunchTab.MEMO -> s.tr("新建备忘", "New Memo") to Icons.Default.Description
    LaunchTab.AI_CHAT -> s.tr("导入记录", "Import Chat") to Icons.Default.Forum
    LaunchTab.TODO -> s.tr("新建待办", "New Todo") to Icons.Default.TaskAlt
    LaunchTab.CALENDAR -> s.tr("新建日程", "New Event") to Icons.Default.Event
    LaunchTab.LAST_USED -> s.tr("新建备忘", "New Memo") to Icons.Default.Description
}

private fun tabIcon(tab: LaunchTab): ImageVector = when (tab) {
    LaunchTab.MEMO -> Icons.AutoMirrored.Filled.Notes
    LaunchTab.AI_CHAT -> Icons.Default.Forum
    LaunchTab.TODO -> Icons.Default.TaskAlt
    LaunchTab.CALENDAR -> Icons.Default.Event
    LaunchTab.LAST_USED -> Icons.AutoMirrored.Filled.Notes
}

private fun tabLabel(s: CreaminiStrings, tab: LaunchTab): String = when (tab) {
    LaunchTab.MEMO -> s.tabMemo
    LaunchTab.AI_CHAT -> s.tabAiChat
    LaunchTab.TODO -> s.tabTodo
    LaunchTab.CALENDAR -> s.tabCalendar
    LaunchTab.LAST_USED -> s.tabMemo
}

private fun pickHealingQuote(isEn: Boolean, theme: ResolvedTheme, seed: Int): String {
    val hour = LocalTime.now().hour
    val pairs = mutableListOf<Pair<String, String>>()
    when {
        hour < 11 -> pairs.addAll(
            listOf(
                "早安，把晨光收进今天的页面里。" to "Good morning — tuck a little morning light into today's page.",
                "清晨的第一句话，值得被温柔写下。" to "The first thought of the morning deserves gentle words."
            )
        )
        hour < 18 -> pairs.addAll(
            listOf(
                "午后慢一点，灵感会慢慢浮上来。" to "Slow down this afternoon; ideas surface gently.",
                "喝杯温水，给自己一个浅浅的停顿。" to "Have a sip of warm water and take a soft pause."
            )
        )
        else -> pairs.addAll(
            listOf(
                "夜色温柔，今天的你也辛苦了。" to "The night is gentle — you did enough today.",
                "把今天的烦恼折小，放进梦里就好。" to "Fold today's worries small and rest them in dreams."
            )
        )
    }
    if (theme == ResolvedTheme.CREAM) {
        pairs.add("奶油色的纸页，收藏细碎的甜。" to "Cream-colored pages hold little everyday sweetness.")
    } else if (theme == ResolvedTheme.DARK) {
        pairs.add("护眼的微光里，安静地和自己待一会儿。" to "In soft, eye-friendly light, spend a quiet moment with yourself.")
    }
    pairs.add("让灵感像奶油般温润流淌。" to "Let thoughts flow warm and smooth like cream.")
    pairs.add("认真记录的人，总会被生活温柔回应。" to "Those who write things down are met gently by life.")
    pairs.add("小小的灵感，也值得认真收藏。" to "Even the tiniest spark of inspiration is worth keeping.")
    pairs.add("不着急，一页一页慢慢写。" to "No rush — write page by page, at your own pace.")

    val chosen = pairs[kotlin.math.abs(seed) % pairs.size]
    return if (isEn) chosen.second else chosen.first
}
