package com.creamini.app.feature.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creamini.core.designsystem.components.AiModelBadge
import com.creamini.core.designsystem.components.CardColorPickerRow
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiConfirmDialog
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.SectionHeader
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.lunar.ChineseHolidayProvider
import com.creamini.core.lunar.HolidayBadgeType
import com.creamini.core.lunar.RecurrenceCalculator
import com.creamini.core.model.CalendarEvent
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoPriority
import com.creamini.core.model.newUuid
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

internal const val DEFAULT_HOUR_HEIGHT_DP = 60f
internal const val MIN_HOUR_HEIGHT_DP = 32f
internal const val MAX_HOUR_HEIGHT_DP = 120f
internal val TIME_GUTTER_WIDTH_DP = 52.dp
private val CALENDAR_DAY_ROW_HEIGHT = 54.dp

private const val MONTH_PAGER_COUNT = 2400
private const val MONTH_PAGER_CENTER = 1200
private const val WEEK_PAGER_COUNT = 5200
private const val WEEK_PAGER_CENTER = 2600
private const val DAY_PAGER_COUNT = 7300
private const val DAY_PAGER_CENTER = 3650

internal data class EventEditorLaunch(
    val existingEvent: CalendarEvent? = null,
    val initialDate: LocalDate = LocalDate.now(),
    val initialHour: Int = 9
)

// ---------------------------------------------------------------------------
// Main Calendar Screen
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onOpenMemo: (String, Boolean) -> Unit,
    onOpenTodoTab: () -> Unit,
    triggerNewEvent: Boolean,
    onConsumedNewEvent: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDayDetail: (LocalDate) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var editorLaunch by remember { mutableStateOf<EventEditorLaunch?>(null) }
    var editingTodoId by remember { mutableStateOf<String?>(null) }
    var timelineHourHeightDp by remember { mutableFloatStateOf(DEFAULT_HOUR_HEIGHT_DP) }

    // Held above pagers so cell recomposition between tap 1 and tap 2 never drops double-tap state
    val doubleTapDetector = remember { DayDoubleTapDetector() }
    val haptic = LocalHapticFeedback.current
    val latestOnOpenDayDetail by rememberUpdatedState(onOpenDayDetail)
    val handleDayCellTap: (LocalDate) -> Unit = remember(viewModel, doubleTapDetector, haptic) {
        { date ->
            viewModel.selectDate(date)
            if (doubleTapDetector.onTap(date)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnOpenDayDetail(date)
            }
        }
    }

    val editingTodo = remember(editingTodoId, state.allTodos, state.selectedDayTodos) {
        val id = editingTodoId ?: return@remember null
        state.allTodos.firstOrNull { it.id == id } ?: state.selectedDayTodos.firstOrNull { it.id == id }
    }

    LaunchedEffect(triggerNewEvent) {
        if (triggerNewEvent) {
            val defaultHour = (LocalTime.now().hour + 1).coerceIn(8, 22)
            editorLaunch = EventEditorLaunch(
                existingEvent = null,
                initialDate = state.selectedDate,
                initialHour = defaultHour
            )
            onConsumedNewEvent()
        }
    }

    val isWeekStepMode = state.viewMode == CalendarViewMode.MONTH_WEEK_AGENDA && state.isWeekCollapsed

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CalendarHeaderBar(
            state = state,
            isWeekStepMode = isWeekStepMode,
            onPrevPeriod = {
                doubleTapDetector.reset()
                if (isWeekStepMode) viewModel.shiftWeek(-1) else viewModel.shiftMonth(-1)
            },
            onNextPeriod = {
                doubleTapDetector.reset()
                if (isWeekStepMode) viewModel.shiftWeek(1) else viewModel.shiftMonth(1)
            },
            onJumpToday = {
                doubleTapDetector.reset()
                viewModel.jumpToToday()
            },
            onViewModeChange = {
                doubleTapDetector.reset()
                viewModel.setViewMode(it)
            },
            onToggleNotesOverlay = { viewModel.toggleNotesOverlay() }
        )

        when (state.viewMode) {
            CalendarViewMode.MONTH_WEEK_AGENDA -> {
                MonthWeekAgendaContent(
                    state = state,
                    onSelectDate = { viewModel.selectDate(it) },
                    onDayCellTap = handleDayCellTap,
                    onOpenDayDetail = { latestOnOpenDayDetail(state.selectedDate) },
                    onSelectMonth = { viewModel.selectMonth(it) },
                    onSetWeekCollapsed = { viewModel.setWeekCollapsed(it) },
                    onEditEvent = { ev -> editorLaunch = EventEditorLaunch(existingEvent = ev) },
                    onNewEvent = {
                        val defaultHour = (LocalTime.now().hour + 1).coerceIn(8, 22)
                        editorLaunch = EventEditorLaunch(
                            existingEvent = null,
                            initialDate = state.selectedDate,
                            initialHour = defaultHour
                        )
                    },
                    onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                    onEditTodo = { todo -> editingTodoId = todo.id },
                    onOpenTodoTab = onOpenTodoTab,
                    onOpenMemo = onOpenMemo,
                    modifier = Modifier.weight(1f)
                )
            }

            CalendarViewMode.DAY_TIMELINE -> {
                DayTimelineContent(
                    state = state,
                    hourHeightDp = timelineHourHeightDp,
                    onHourHeightChange = { timelineHourHeightDp = it.coerceIn(MIN_HOUR_HEIGHT_DP, MAX_HOUR_HEIGHT_DP) },
                    onSelectDate = { viewModel.selectDate(it) },
                    onEditEvent = { ev -> editorLaunch = EventEditorLaunch(existingEvent = ev) },
                    onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                    onEditTodo = { todo -> editingTodoId = todo.id },
                    onTapEmptySlot = { date, hour ->
                        editorLaunch = EventEditorLaunch(
                            existingEvent = null,
                            initialDate = date,
                            initialHour = hour
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            CalendarViewMode.WEEK_TIMELINE -> {
                WeekTimelineContent(
                    state = state,
                    hourHeightDp = timelineHourHeightDp,
                    onHourHeightChange = { timelineHourHeightDp = it.coerceIn(MIN_HOUR_HEIGHT_DP, MAX_HOUR_HEIGHT_DP) },
                    onSelectDate = { viewModel.selectDate(it) },
                    onDayHeaderTap = handleDayCellTap,
                    onEditEvent = { ev -> editorLaunch = EventEditorLaunch(existingEvent = ev) },
                    onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                    onEditTodo = { todo -> editingTodoId = todo.id },
                    onTapEmptySlot = { date, hour ->
                        editorLaunch = EventEditorLaunch(
                            existingEvent = null,
                            initialDate = date,
                            initialHour = hour
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val launch = editorLaunch
    if (launch != null) {
        EventEditorSheet(
            existingEvent = launch.existingEvent,
            initialDate = launch.initialDate,
            initialHour = launch.initialHour,
            use24HourClock = state.use24HourClock,
            weekStartsOnMonday = state.weekStartsOnMonday,
            customHolidayJson = state.customHolidayJson,
            onDismiss = { editorLaunch = null },
            onSave = { event ->
                viewModel.saveEvent(event)
                editorLaunch = null
            },
            onDelete = { id ->
                viewModel.deleteEvent(id)
                editorLaunch = null
            }
        )
    }

    val activeTodo = editingTodo
    if (activeTodo != null) {
        CalendarTodoQuickEditSheet(
            todo = activeTodo,
            use24HourClock = state.use24HourClock,
            weekStartsOnMonday = state.weekStartsOnMonday,
            customHolidayJson = state.customHolidayJson,
            onDismiss = { editingTodoId = null },
            onSave = { updated ->
                viewModel.updateTodo(updated)
                editingTodoId = null
            },
            onDelete = { id ->
                viewModel.deleteTodo(id)
                editingTodoId = null
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Top Header Bar
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarHeaderBar(
    state: CalendarUiState,
    isWeekStepMode: Boolean,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToday: () -> Unit,
    onViewModeChange: (CalendarViewMode) -> Unit,
    onToggleNotesOverlay: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val isSelectedToday = state.selectedDate == LocalDate.now()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevPeriod, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = if (isWeekStepMode) {
                            s.tr("上一周", "Previous week")
                        } else {
                            s.tr("上个月", "Previous month")
                        }
                    )
                }
                Text(
                    text = formatMonthHeader(state.visibleMonth, s),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onNextPeriod, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = if (isWeekStepMode) {
                            s.tr("下一周", "Next week")
                        } else {
                            s.tr("下个月", "Next month")
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onJumpToday,
                    shape = CircleShape,
                    color = if (isSelectedToday) hl.softBg else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isSelectedToday) hl.ink else MaterialTheme.colorScheme.onPrimaryContainer,
                    border = if (isSelectedToday) BorderStroke(1.dp, hl.border.copy(alpha = 0.55f)) else null
                ) {
                    Text(
                        text = s.today,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf(
                    CalendarViewMode.MONTH_WEEK_AGENDA to s.tr("月/周", "Month"),
                    CalendarViewMode.DAY_TIMELINE to s.tr("日轴", "Day"),
                    CalendarViewMode.WEEK_TIMELINE to s.tr("周轴", "Week")
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = state.viewMode == mode,
                            onClick = { onViewModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            icon = {}
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }

                FilterChip(
                    selected = state.showNotesOverlay,
                    onClick = onToggleNotesOverlay,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(s.tr("显示记录", "Notes"), style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared Pager ↔ State Bidirectional Synchronization (Zero Feedback Loops)
// ---------------------------------------------------------------------------

@Composable
private fun SyncPagerWithState(
    pagerState: PagerState,
    targetPage: Int,
    onUserSettledPage: (Int) -> Unit
) {
    val latestTargetPage by rememberUpdatedState(targetPage)
    val latestOnUserSettled by rememberUpdatedState(onUserSettledPage)
    var userDragged by remember(pagerState) { mutableStateOf(false) }

    LaunchedEffect(pagerState.interactionSource) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                userDragged = true
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (!scrolling && userDragged) {
                    userDragged = false
                    val settled = pagerState.settledPage
                    if (settled != latestTargetPage) {
                        latestOnUserSettled(settled)
                    }
                }
            }
    }

    LaunchedEffect(targetPage) {
        if (targetPage != pagerState.currentPage) {
            if (abs(targetPage - pagerState.currentPage) <= 36) {
                pagerState.animateScrollToPage(targetPage)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Mode 1: Month / Week Collapsible Grid + Unified Agenda
// ---------------------------------------------------------------------------

@Composable
private fun MonthWeekAgendaContent(
    state: CalendarUiState,
    onSelectDate: (LocalDate) -> Unit,
    onDayCellTap: (LocalDate) -> Unit,
    onOpenDayDetail: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onSetWeekCollapsed: (Boolean) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onNewEvent: () -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onOpenTodoTab: () -> Unit,
    onOpenMemo: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    val weekdayLabels = remember(state.weekStartsOnMonday, s.isEn) {
        if (s.isEn) {
            if (state.weekStartsOnMonday) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        } else {
            if (state.weekStartsOnMonday) listOf("一", "二", "三", "四", "五", "六", "日")
            else listOf("日", "一", "二", "三", "四", "五", "六")
        }
    }

    // Continuous 1:1 expand/collapse progress: 0f = single week row, 1f = full 6-row month grid
    val expandProgress = remember { Animatable(if (state.isWeekCollapsed) 0f else 1f) }
    var isVerticalDragging by remember { mutableStateOf(false) }
    val collapsibleHeightPx = with(density) { (CALENDAR_DAY_ROW_HEIGHT * 5).toPx() }
    val settleSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    LaunchedEffect(state.isWeekCollapsed) {
        if (!isVerticalDragging) {
            val target = if (state.isWeekCollapsed) 0f else 1f
            if (abs(expandProgress.value - target) > 0.001f) {
                expandProgress.animateTo(target, animationSpec = settleSpring)
            }
        }
    }

    val verticalDraggableState = rememberDraggableState { deltaY ->
        coroutineScope.launch {
            val next = (expandProgress.value + deltaY / collapsibleHeightPx).coerceIn(0f, 1f)
            expandProgress.snapTo(next)
        }
    }

    val progress = expandProgress.value
    val isSettledExpanded = !isVerticalDragging && !expandProgress.isRunning && progress >= 0.999f
    val isSettledCollapsed = !isVerticalDragging && !expandProgress.isRunning && progress <= 0.001f

    val handlePillColor by animateColorAsState(
        targetValue = if (isVerticalDragging) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(150),
        label = "dragHandleColor"
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Collapsible + Horizontally Pageable Calendar Grid Surface
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    state = verticalDraggableState,
                    orientation = Orientation.Vertical,
                    onDragStarted = {
                        isVerticalDragging = true
                    },
                    onDragStopped = { velocityY ->
                        isVerticalDragging = false
                        coroutineScope.launch {
                            val velocityThreshold = with(density) { 400.dp.toPx() }
                            val target = when {
                                velocityY > velocityThreshold -> 1f
                                velocityY < -velocityThreshold -> 0f
                                else -> if (expandProgress.value >= 0.5f) 1f else 0f
                            }
                            expandProgress.animateTo(
                                targetValue = target,
                                animationSpec = settleSpring,
                                initialVelocity = (velocityY / collapsibleHeightPx).coerceIn(-6f, 6f)
                            )
                            onSetWeekCollapsed(target == 0f)
                        }
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                // Weekday Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    weekdayLabels.forEachIndexed { idx, label ->
                        val isWeekend = if (state.weekStartsOnMonday) {
                            idx == 5 || idx == 6
                        } else {
                            idx == 0 || idx == 6
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = if (isWeekend) {
                                CreaminiThemeTokens.colors.holidayRed.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Settled Expanded Month HorizontalPager / Settled Collapsed Week HorizontalPager /
                // Smooth Continuous-Interpolation Transition Grid
                when {
                    isSettledExpanded -> {
                        CalendarMonthPagerGrid(
                            state = state,
                            today = today,
                            onDayTap = onDayCellTap,
                            onSelectMonth = onSelectMonth
                        )
                    }

                    isSettledCollapsed -> {
                        key(state.weekStartsOnMonday) {
                            CalendarWeekPagerStrip(
                                state = state,
                                today = today,
                                onSelectDate = onSelectDate,
                                onDayTap = onDayCellTap
                            )
                        }
                    }

                    else -> {
                        TransitioningMonthGrid(
                            state = state,
                            today = today,
                            expandProgress = progress,
                            onDayTap = onDayCellTap
                        )
                    }
                }

                // Gesture Drag Handle Pill (also smoothly tappable with spring)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val targetCollapsed = expandProgress.targetValue >= 0.5f
                            val targetProgress = if (targetCollapsed) 0f else 1f
                            coroutineScope.launch {
                                expandProgress.animateTo(
                                    targetValue = targetProgress,
                                    animationSpec = settleSpring
                                )
                                onSetWeekCollapsed(targetCollapsed)
                            }
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (isVerticalDragging) 46.dp else 38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(handlePillColor)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Selected Date Lunar & Holiday Summary Bar (tap to open full-screen day detail)
        SelectedDateSummaryBar(
            date = state.selectedDate,
            customHolidayJson = state.customHolidayJson,
            eventCount = state.selectedDayEvents.size,
            todoCount = state.selectedDayTodos.size,
            onOpenDayDetail = onOpenDayDetail
        )

        // Unified Scrollable Agenda List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Section 1: Day Events
            item(key = "sec_events") {
                SectionHeader(
                    title = s.tr(
                        "当日日程 (${state.selectedDayEvents.size})",
                        "Events (${state.selectedDayEvents.size})"
                    ),
                    actionLabel = s.tr("+ 新建日程", "+ New Event"),
                    onActionClick = onNewEvent
                )
            }
            if (state.selectedDayEvents.isEmpty()) {
                item(key = "empty_events") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        Text(
                            text = s.tr("当日暂无日程安排", "No events scheduled for this day"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            } else {
                items(
                    items = state.selectedDayEvents,
                    key = { "ev_${it.event.id}_${it.startMillis}" }
                ) { occ ->
                    AgendaEventCard(
                        occurrence = occ,
                        use24HourClock = state.use24HourClock,
                        onClick = { onEditEvent(occ.event) },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            // Section 2: Day Todos
            item(key = "sec_todos") {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = s.tr(
                        "当日待办 (${state.selectedDayTodos.size})",
                        "Todos (${state.selectedDayTodos.size})"
                    ),
                    actionLabel = s.tr("待办列表", "All Todos"),
                    onActionClick = onOpenTodoTab
                )
            }
            if (state.selectedDayTodos.isEmpty()) {
                item(key = "empty_todos") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        Text(
                            text = s.tr("当日暂无截止待办", "No todos due on this day"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            } else {
                items(
                    items = state.selectedDayTodos,
                    key = { "todo_${it.id}" }
                ) { todo ->
                    AgendaTodoCard(
                        todo = todo,
                        use24HourClock = state.use24HourClock,
                        onToggle = { onToggleTodo(todo) },
                        onClick = { onEditTodo(todo) },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            // Section 3: Optional Notes & AI Chats Overlay
            if (state.showNotesOverlay) {
                item(key = "sec_notes") {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(
                        title = s.tr(
                            "当日备忘录与 AI 记录 (${state.selectedDayNotes.size})",
                            "Memos & AI Chats (${state.selectedDayNotes.size})"
                        )
                    )
                }
                if (state.selectedDayNotes.isEmpty()) {
                    item(key = "empty_notes") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Text(
                                text = s.tr(
                                    "当日暂无新增或更新的备忘录与 AI 记录",
                                    "No memos or AI chats created or updated on this day"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = state.selectedDayNotes,
                        key = { "note_${it.id}" }
                    ) { note ->
                        AgendaNoteCard(
                            note = note,
                            onClick = { onOpenMemo(note.id, note.type == NoteType.AI_CHAT) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthPagerGrid(
    state: CalendarUiState,
    today: LocalDate,
    onDayTap: (LocalDate) -> Unit,
    onSelectMonth: (YearMonth) -> Unit
) {
    val anchorMonth = remember { YearMonth.now() }
    val targetPage = remember(state.visibleMonth, anchorMonth) {
        (MONTH_PAGER_CENTER + ChronoUnit.MONTHS.between(anchorMonth, state.visibleMonth).toInt())
            .coerceIn(0, MONTH_PAGER_COUNT - 1)
    }
    val monthPagerState = rememberPagerState(initialPage = targetPage) { MONTH_PAGER_COUNT }

    SyncPagerWithState(
        pagerState = monthPagerState,
        targetPage = targetPage,
        onUserSettledPage = { settledPage ->
            val settledMonth = anchorMonth.plusMonths((settledPage - MONTH_PAGER_CENTER).toLong())
            onSelectMonth(settledMonth)
        }
    )

    HorizontalPager(
        state = monthPagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(CALENDAR_DAY_ROW_HEIGHT * 6)
    ) { page ->
        val pageMonth = remember(page, anchorMonth) {
            anchorMonth.plusMonths((page - MONTH_PAGER_CENTER).toLong())
        }
        val weeks = remember(pageMonth, state.weekStartsOnMonday) {
            buildMonthWeeks(pageMonth, state.weekStartsOnMonday)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        CalendarDayCell(
                            date = date,
                            isInVisibleMonth = YearMonth.from(date) == pageMonth,
                            isSelected = date == state.selectedDate,
                            isToday = date == today,
                            customHolidayJson = state.customHolidayJson,
                            events = state.monthEventMarkers[date].orEmpty(),
                            todos = state.monthTodoMarkers[date].orEmpty(),
                            onClick = { onDayTap(date) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarWeekPagerStrip(
    state: CalendarUiState,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onDayTap: (LocalDate) -> Unit
) {
    val anchorWeekStart = remember(state.weekStartsOnMonday) {
        startOfWeek(today, state.weekStartsOnMonday)
    }
    val targetPage = remember(state.selectedDate, anchorWeekStart, state.weekStartsOnMonday) {
        val selectedWeekStart = startOfWeek(state.selectedDate, state.weekStartsOnMonday)
        (WEEK_PAGER_CENTER + ChronoUnit.WEEKS.between(anchorWeekStart, selectedWeekStart).toInt())
            .coerceIn(0, WEEK_PAGER_COUNT - 1)
    }
    val weekPagerState = rememberPagerState(initialPage = targetPage) { WEEK_PAGER_COUNT }
    val latestSelectedDate by rememberUpdatedState(state.selectedDate)

    SyncPagerWithState(
        pagerState = weekPagerState,
        targetPage = targetPage,
        onUserSettledPage = { settledPage ->
            val settledWeekStart = anchorWeekStart.plusWeeks((settledPage - WEEK_PAGER_CENTER).toLong())
            val settledWeekEnd = settledWeekStart.plusDays(6)
            if (latestSelectedDate.isBefore(settledWeekStart) || latestSelectedDate.isAfter(settledWeekEnd)) {
                val offset = dayOffsetInWeek(latestSelectedDate, state.weekStartsOnMonday)
                onSelectDate(settledWeekStart.plusDays(offset.toLong()))
            }
        }
    )

    HorizontalPager(
        state = weekPagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(CALENDAR_DAY_ROW_HEIGHT)
    ) { page ->
        val weekStart = remember(page, anchorWeekStart) {
            anchorWeekStart.plusWeeks((page - WEEK_PAGER_CENTER).toLong())
        }
        val weekDays = remember(weekStart) {
            List(7) { weekStart.plusDays(it.toLong()) }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDays.forEach { date ->
                CalendarDayCell(
                    date = date,
                    isInVisibleMonth = true,
                    isSelected = date == state.selectedDate,
                    isToday = date == today,
                    customHolidayJson = state.customHolidayJson,
                    events = state.monthEventMarkers[date].orEmpty(),
                    todos = state.monthTodoMarkers[date].orEmpty(),
                    onClick = { onDayTap(date) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TransitioningMonthGrid(
    state: CalendarUiState,
    today: LocalDate,
    expandProgress: Float,
    onDayTap: (LocalDate) -> Unit
) {
    val weeks = remember(state.visibleMonth, state.weekStartsOnMonday) {
        buildMonthWeeks(state.visibleMonth, state.weekStartsOnMonday)
    }
    val selectedRowIndex = remember(weeks, state.selectedDate) {
        weeks.indexOfFirst { row -> row.any { it == state.selectedDate } }.coerceAtLeast(0)
    }
    val clampedProgress = expandProgress.coerceIn(0f, 1f)
    val nonSelectedAlpha = ((clampedProgress - 0.15f) / 0.85f).coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        weeks.forEachIndexed { rowIdx, week ->
            val isSelectedRow = rowIdx == selectedRowIndex
            val rowHeight = if (isSelectedRow) {
                CALENDAR_DAY_ROW_HEIGHT
            } else {
                CALENDAR_DAY_ROW_HEIGHT * clampedProgress
            }
            if (rowHeight > 0.5.dp) {
                val rowAlpha = if (isSelectedRow) 1f else nonSelectedAlpha
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .requiredHeight(CALENDAR_DAY_ROW_HEIGHT)
                            .graphicsLayer { alpha = rowAlpha }
                    ) {
                        week.forEach { date ->
                            val isInMonth = YearMonth.from(date) == state.visibleMonth
                            val alphaOverride = if (isSelectedRow && !isInMonth) {
                                1f - 0.64f * clampedProgress
                            } else {
                                null
                            }
                            CalendarDayCell(
                                date = date,
                                isInVisibleMonth = isInMonth,
                                monthAlphaOverride = alphaOverride,
                                isSelected = date == state.selectedDate,
                                isToday = date == today,
                                customHolidayJson = state.customHolidayJson,
                                events = state.monthEventMarkers[date].orEmpty(),
                                todos = state.monthTodoMarkers[date].orEmpty(),
                                onClick = { onDayTap(date) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isInVisibleMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    customHolidayJson: String?,
    events: List<CalendarEvent>,
    todos: List<TodoItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    monthAlphaOverride: Float? = null
) {
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight
    val lunar = remember(date) { safeSolarToLunar(date) }
    val holiday = remember(date, customHolidayJson) {
        ChineseHolidayProvider.getHolidayInfo(date, customHolidayJson)
    }
    val hasSpecialLunar = lunar != null &&
        (!lunar.festival.isNullOrBlank() || !lunar.solarTerm.isNullOrBlank())
    val alpha = monthAlphaOverride ?: if (isInVisibleMonth) 1f else 0.36f
    val hasOpenTodo = todos.any { !it.isCompleted }
    val hasAnyTodo = todos.isNotEmpty()

    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isToday -> hl.softBg
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "dayCellBg"
    )
    val dayTextColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary
            isToday -> hl.ink
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
        },
        animationSpec = tween(180),
        label = "dayCellText"
    )
    val subTextColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
            hasSpecialLunar || (s.isEn && holiday.name.isNotBlank()) -> ext.holidayRed.copy(alpha = alpha)
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
        },
        animationSpec = tween(180),
        label = "dayCellSubText"
    )
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "dayCellScale"
    )

    Box(
        modifier = modifier
            .height(CALENDAR_DAY_ROW_HEIGHT)
            .padding(2.dp)
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.dp, hl.border.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp)
    ) {
        // Top-right Holiday / Workday micro badge
        if (holiday.badge != HolidayBadgeType.NONE) {
            val isHol = holiday.badge == HolidayBadgeType.HOLIDAY
            val badgeBg = if (isHol) ext.holidayRed else ext.workdayBadge
            Text(
                text = if (s.isEn) {
                    if (isHol) "H" else "W"
                } else {
                    if (isHol) "休" else "班"
                },
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeBg.copy(alpha = alpha))
                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                color = dayTextColor
            )
            if (!s.isEn && lunar != null) {
                Text(
                    text = lunar.displayLabel,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = subTextColor
                )
            } else if (s.isEn && holiday.name.isNotBlank()) {
                Text(
                    text = holiday.name,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = subTextColor
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(5.5.dp)
            ) {
                val maxEventDots = if (hasAnyTodo) 2 else 3
                events.take(maxEventDots).forEach { ev ->
                    val dotColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        ext.cardColors(ev.colorKey).strip
                    }
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = alpha))
                    )
                }
                if (hasAnyTodo) {
                    val todoDotColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else if (hasOpenTodo) {
                        hl.border
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    }
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .then(
                                if (hasOpenTodo) {
                                    Modifier.background(todoDotColor.copy(alpha = alpha))
                                } else {
                                    Modifier.border(1.dp, todoDotColor.copy(alpha = alpha), RoundedCornerShape(1.5.dp))
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedDateSummaryBar(
    date: LocalDate,
    customHolidayJson: String?,
    eventCount: Int,
    todoCount: Int,
    onOpenDayDetail: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val lunar = remember(date) { safeSolarToLunar(date) }
    val holiday = remember(date, customHolidayJson) {
        ChineseHolidayProvider.getHolidayInfo(date, customHolidayJson)
    }
    val badges = remember(lunar, holiday) {
        listOfNotNull(
            holiday.name.takeIf { it.isNotBlank() },
            lunar?.festival?.takeIf { it.isNotBlank() },
            lunar?.solarTerm?.takeIf { it.isNotBlank() }
        ).distinct()
    }
    val summaryPrimary = remember(date, lunar, s.isEn) {
        if (s.isEn) {
            date.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.ENGLISH))
        } else if (lunar != null) {
            "农历${lunar.ganZhiYear}年${lunar.lunarMonthName}${lunar.lunarDayName} · 属${lunar.zodiac}"
        } else {
            "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
        }
    }
    val totalItems = eventCount + todoCount

    Surface(
        onClick = onOpenDayDetail,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = summaryPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (totalItems > 0) {
                HighlightedTextBadge(
                    text = s.tr("${totalItems}项安排", "$totalItems items")
                )
            }
            if (!s.isEn) {
                badges.take(2).forEach { label ->
                    Surface(
                        shape = CircleShape,
                        color = CreaminiThemeTokens.colors.holidayRed.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CreaminiThemeTokens.colors.holidayRed,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Default.OpenInFull,
                contentDescription = s.tr("全屏查看当日日程与待办", "Open full-screen day schedule"),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
internal fun AgendaEventCard(
    occurrence: EventOccurrence,
    use24HourClock: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val event = occurrence.event
    val timeLabel = remember(occurrence, use24HourClock, s.isEn) {
        if (event.isAllDay) {
            s.tr("全天", "All day")
        } else {
            "${formatTimeMillis(occurrence.startMillis, use24HourClock)} – ${formatTimeMillis(occurrence.endMillis, use24HourClock)}"
        }
    }

    CreaminiCard(
        colorKey = event.colorKey,
        showAccentStrip = true,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (event.isAllDay) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = hl.softBg,
                    border = BorderStroke(0.75.dp, hl.border.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = hl.ink,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (event.recurrence != null) {
                Icon(
                    imageVector = Icons.Default.Repeat,
                    contentDescription = s.tr("重复日程", "Recurring event"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (event.reminderOffsetMinutes != null) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = s.tr("提醒", "Reminder"),
                    tint = hl.ink,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = event.title.ifBlank { s.tr("未命名日程", "Untitled Event") },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (event.location.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = event.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun AgendaTodoCard(
    todo: TodoItem,
    use24HourClock: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val haptic = LocalHapticFeedback.current
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val priorityColor = when (todo.priority) {
        TodoPriority.HIGH -> CreaminiThemeTokens.colors.holidayRed
        TodoPriority.MEDIUM -> CreaminiThemeTokens.colors.warning
        TodoPriority.LOW -> MaterialTheme.colorScheme.primary
        TodoPriority.NONE -> Color.Transparent
    }
    CreaminiCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = todo.isCompleted,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = todo.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (todo.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (todo.notes.isNotBlank()) {
                    Text(
                        text = todo.notes.replace(Regex("\\s+"), " ").trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dueMillis = todo.dueAtMillis
                    if (todo.hasDueTime && dueMillis != null) {
                        Text(
                            text = formatTimeMillis(dueMillis, use24HourClock),
                            style = MaterialTheme.typography.labelSmall,
                            color = hl.ink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (todo.reminderAtMillis != null) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = s.tr("提醒", "Reminder"),
                            tint = hl.ink,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    todo.recurrence?.let { rule ->
                        Text(
                            text = formatRecurrenceLabel(rule, s),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (todo.priority != TodoPriority.NONE) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(priorityColor)
                )
            }
        }
    }
}

@Composable
internal fun AgendaNoteCard(
    note: Note,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    CreaminiCard(
        colorKey = note.colorKey,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = note.title.ifBlank { s.untitled },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (note.type == NoteType.AI_CHAT) {
                AiModelBadge(modelName = note.aiModelTag ?: "AI")
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = s.tabMemo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        val preview = note.plainText.replace(Regex("\\s+"), " ").trim().take(90)
        if (preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Mode 2: Day Timeline (00:00 - 24:00, HorizontalPager + pinch-to-zoom 32..120dp/hr)
// ---------------------------------------------------------------------------

@Composable
private fun DayTimelineContent(
    state: CalendarUiState,
    hourHeightDp: Float,
    onHourHeightChange: (Float) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onTapEmptySlot: (LocalDate, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val hourDp = hourHeightDp.dp
    var isPinching by remember { mutableStateOf(false) }

    val anchorDay = remember { LocalDate.now() }
    val targetPage = remember(state.selectedDate, anchorDay) {
        (DAY_PAGER_CENTER + ChronoUnit.DAYS.between(anchorDay, state.selectedDate).toInt())
            .coerceIn(0, DAY_PAGER_COUNT - 1)
    }
    val dayPagerState = rememberPagerState(initialPage = targetPage) { DAY_PAGER_COUNT }

    SyncPagerWithState(
        pagerState = dayPagerState,
        targetPage = targetPage,
        onUserSettledPage = { settledPage ->
            val settledDate = anchorDay.plusDays((settledPage - DAY_PAGER_CENTER).toLong())
            onSelectDate(settledDate)
        }
    )

    val displayedDate = remember(dayPagerState.currentPage, anchorDay) {
        anchorDay.plusDays((dayPagerState.currentPage - DAY_PAGER_CENTER).toLong())
    }

    val allDayEvents = remember(
        displayedDate,
        state.eventsByDate,
        state.allEvents,
        state.precomputedStartDate,
        state.precomputedEndDate
    ) {
        resolveOccurrencesForDate(state, displayedDate, zone).filter { it.event.isAllDay }
    }

    LaunchedEffect(Unit) {
        val targetPx = with(density) { (DEFAULT_HOUR_HEIGHT_DP.dp * 7.5f).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    val dayTitle = remember(displayedDate, s.isEn) {
        if (s.isEn) {
            "${weekdayLabel(displayedDate.dayOfWeek, s)}, ${displayedDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))}"
        } else {
            "${displayedDate.monthValue}月${displayedDate.dayOfMonth}日 ${weekdayLabel(displayedDate.dayOfWeek, s)}"
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Day switcher strip
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectDate(state.selectedDate.minusDays(1)) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = s.tr("前一天", "Previous day"))
                }
                Text(
                    text = dayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onSelectDate(state.selectedDate.plusDays(1)) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = s.tr("后一天", "Next day"))
                }
            }
        }

        // All-day events bar
        if (allDayEvents.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allDayEvents.forEach { occ ->
                        val marker = CreaminiThemeTokens.colors.cardColors(occ.event.colorKey)
                        Surface(
                            onClick = { onEditEvent(occ.event) },
                            shape = RoundedCornerShape(8.dp),
                            color = marker.tint,
                            border = BorderStroke(1.dp, marker.strip),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${s.tr("全天", "All day")} · ${occ.event.title.ifBlank { s.tr("未命名日程", "Untitled Event") }}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Scrollable + Two-Finger Pinch-to-Zoom + 1:1 Finger-Tracking HorizontalPager 24-hour grid
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .twoFingerPinchZoom(
                    currentValue = hourHeightDp,
                    minValue = MIN_HOUR_HEIGHT_DP,
                    maxValue = MAX_HOUR_HEIGHT_DP,
                    onValueChange = onHourHeightChange,
                    onPinchingChange = { isPinching = it }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 80.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    TimelineHourGutter(
                        hourHeightDp = hourDp,
                        use24HourClock = state.use24HourClock
                    )

                    HorizontalPager(
                        state = dayPagerState,
                        userScrollEnabled = !isPinching,
                        modifier = Modifier
                            .weight(1f)
                            .height(hourDp * 24)
                    ) { page ->
                        val pageDate = remember(page, anchorDay) {
                            anchorDay.plusDays((page - DAY_PAGER_CENTER).toLong())
                        }
                        val pageTimedEvents = remember(
                            pageDate,
                            state.eventsByDate,
                            state.allEvents,
                            state.precomputedStartDate,
                            state.precomputedEndDate
                        ) {
                            resolveOccurrencesForDate(state, pageDate, zone).filter { !it.event.isAllDay }
                        }
                        val pageTimedTodos = remember(
                            pageDate,
                            state.monthTodoMarkers,
                            state.allTodos,
                            state.showTimedTodosOnTimeline,
                            state.precomputedStartDate,
                            state.precomputedEndDate
                        ) {
                            resolveTimedTodosForDate(state, pageDate, zone)
                        }
                        val laidOut = remember(pageTimedEvents, pageTimedTodos, pageDate) {
                            layoutTimelineSlotsForDay(
                                pageTimedEvents,
                                pageTimedTodos,
                                pageDate,
                                defaultTodoDurationMin = 35
                            )
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val colWidth = maxWidth

                            Column(modifier = Modifier.fillMaxSize()) {
                                for (hour in 0 until 24) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(hourDp)
                                            .clickable { onTapEmptySlot(pageDate, hour) }
                                    ) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.align(Alignment.TopStart)
                                        )
                                    }
                                }
                            }

                            laidOut.forEach { block ->
                                when (val slot = block.item) {
                                    is TimelineSlotItem.EventSlot -> {
                                        TimelineEventBlockView(
                                            block = block,
                                            occurrence = slot.occurrence,
                                            hourHeightDp = hourDp,
                                            columnWidth = colWidth,
                                            use24HourClock = state.use24HourClock,
                                            compact = false,
                                            onClick = { onEditEvent(slot.occurrence.event) }
                                        )
                                    }
                                    is TimelineSlotItem.TodoSlot -> {
                                        TimelineTodoBlockView(
                                            block = block,
                                            todo = slot.todo,
                                            hourHeightDp = hourDp,
                                            columnWidth = colWidth,
                                            use24HourClock = state.use24HourClock,
                                            compact = false,
                                            onToggle = { onToggleTodo(slot.todo) },
                                            onClick = { onEditTodo(slot.todo) }
                                        )
                                    }
                                }
                            }

                            if (pageDate == today) {
                                CurrentTimeLineIndicator(hourHeightDp = hourDp)
                            }
                        }
                    }
                }
            }

            TimelineZoomPill(
                hourHeightDp = hourHeightDp,
                visible = isPinching || abs(hourHeightDp - DEFAULT_HOUR_HEIGHT_DP) > 1.5f,
                onReset = { onHourHeightChange(DEFAULT_HOUR_HEIGHT_DP) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Mode 3: Week Timeline (7 columns x 24 hours, HorizontalPager + pinch-to-zoom)
// ---------------------------------------------------------------------------

@Composable
private fun WeekTimelineContent(
    state: CalendarUiState,
    hourHeightDp: Float,
    onHourHeightChange: (Float) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onDayHeaderTap: (LocalDate) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onTapEmptySlot: (LocalDate, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val hourDp = hourHeightDp.dp
    var isPinching by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val targetPx = with(density) { (DEFAULT_HOUR_HEIGHT_DP.dp * 7.5f).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    key(state.weekStartsOnMonday) {
        val anchorWeekStart = remember(state.weekStartsOnMonday) {
            startOfWeek(today, state.weekStartsOnMonday)
        }
        val targetPage = remember(state.selectedDate, anchorWeekStart, state.weekStartsOnMonday) {
            val selectedWeekStart = startOfWeek(state.selectedDate, state.weekStartsOnMonday)
            (WEEK_PAGER_CENTER + ChronoUnit.WEEKS.between(anchorWeekStart, selectedWeekStart).toInt())
                .coerceIn(0, WEEK_PAGER_COUNT - 1)
        }
        val weekPagerState = rememberPagerState(initialPage = targetPage) { WEEK_PAGER_COUNT }
        val latestSelectedDate by rememberUpdatedState(state.selectedDate)

        SyncPagerWithState(
            pagerState = weekPagerState,
            targetPage = targetPage,
            onUserSettledPage = { settledPage ->
                val settledWeekStart = anchorWeekStart.plusWeeks((settledPage - WEEK_PAGER_CENTER).toLong())
                val settledWeekEnd = settledWeekStart.plusDays(6)
                if (latestSelectedDate.isBefore(settledWeekStart) || latestSelectedDate.isAfter(settledWeekEnd)) {
                    val offset = dayOffsetInWeek(latestSelectedDate, state.weekStartsOnMonday)
                    onSelectDate(settledWeekStart.plusDays(offset.toLong()))
                }
            }
        )

        val displayedWeekDays = remember(weekPagerState.currentPage, anchorWeekStart) {
            val weekStart = anchorWeekStart.plusWeeks((weekPagerState.currentPage - WEEK_PAGER_CENTER).toLong())
            List(7) { weekStart.plusDays(it.toLong()) }
        }

        Column(modifier = modifier.fillMaxSize()) {
            // Week 7-day header strip
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.width(TIME_GUTTER_WIDTH_DP),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconButton(
                            onClick = { onSelectDate(state.selectedDate.minusWeeks(1)) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = s.tr("上一周", "Previous week"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onSelectDate(state.selectedDate.plusWeeks(1)) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = s.tr("下一周", "Next week"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    displayedWeekDays.forEach { d ->
                        val isSel = d == state.selectedDate
                        val isToday = d == today
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSel -> MaterialTheme.colorScheme.primary
                                        isToday -> hl.softBg
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onDayHeaderTap(d) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = shortWeekdayLabel(d.dayOfWeek, s),
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isSel -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> hl.ink
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = d.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isSel -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> hl.ink
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Scrollable + Two-Finger Pinch-to-Zoom + 1:1 Finger-Tracking HorizontalPager 7-column 24-hour grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .twoFingerPinchZoom(
                        currentValue = hourHeightDp,
                        minValue = MIN_HOUR_HEIGHT_DP,
                        maxValue = MAX_HOUR_HEIGHT_DP,
                        onValueChange = onHourHeightChange,
                        onPinchingChange = { isPinching = it }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(bottom = 80.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        TimelineHourGutter(
                            hourHeightDp = hourDp,
                            use24HourClock = state.use24HourClock
                        )

                        HorizontalPager(
                            state = weekPagerState,
                            userScrollEnabled = !isPinching,
                            modifier = Modifier
                                .weight(1f)
                                .height(hourDp * 24)
                        ) { page ->
                            val pageWeekStart = remember(page, anchorWeekStart) {
                                anchorWeekStart.plusWeeks((page - WEEK_PAGER_CENTER).toLong())
                            }
                            val pageWeekDays = remember(pageWeekStart) {
                                List(7) { pageWeekStart.plusDays(it.toLong()) }
                            }

                            Row(modifier = Modifier.fillMaxSize()) {
                                pageWeekDays.forEach { day ->
                                    val dayTimed = remember(
                                        day,
                                        state.eventsByDate,
                                        state.allEvents,
                                        state.precomputedStartDate,
                                        state.precomputedEndDate
                                    ) {
                                        resolveOccurrencesForDate(state, day, zone).filter { !it.event.isAllDay }
                                    }
                                    val dayTodos = remember(
                                        day,
                                        state.monthTodoMarkers,
                                        state.allTodos,
                                        state.showTimedTodosOnTimeline,
                                        state.precomputedStartDate,
                                        state.precomputedEndDate
                                    ) {
                                        resolveTimedTodosForDate(state, day, zone)
                                    }
                                    val laidOut = remember(dayTimed, dayTodos, day) {
                                        layoutTimelineSlotsForDay(
                                            dayTimed,
                                            dayTodos,
                                            day,
                                            defaultTodoDurationMin = 40
                                        )
                                    }

                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .border(
                                                width = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                            )
                                    ) {
                                        val colWidth = maxWidth

                                        Column(modifier = Modifier.fillMaxSize()) {
                                            for (hour in 0 until 24) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(hourDp)
                                                        .clickable { onTapEmptySlot(day, hour) }
                                                ) {
                                                    HorizontalDivider(
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                        modifier = Modifier.align(Alignment.TopStart)
                                                    )
                                                }
                                            }
                                        }

                                        laidOut.forEach { block ->
                                            when (val slot = block.item) {
                                                is TimelineSlotItem.EventSlot -> {
                                                    TimelineEventBlockView(
                                                        block = block,
                                                        occurrence = slot.occurrence,
                                                        hourHeightDp = hourDp,
                                                        columnWidth = colWidth,
                                                        use24HourClock = state.use24HourClock,
                                                        compact = true,
                                                        onClick = { onEditEvent(slot.occurrence.event) }
                                                    )
                                                }
                                                is TimelineSlotItem.TodoSlot -> {
                                                    TimelineTodoBlockView(
                                                        block = block,
                                                        todo = slot.todo,
                                                        hourHeightDp = hourDp,
                                                        columnWidth = colWidth,
                                                        use24HourClock = state.use24HourClock,
                                                        compact = true,
                                                        onToggle = { onToggleTodo(slot.todo) },
                                                        onClick = { onEditTodo(slot.todo) }
                                                    )
                                                }
                                            }
                                        }

                                        if (day == today) {
                                            CurrentTimeLineIndicator(hourHeightDp = hourDp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                TimelineZoomPill(
                    hourHeightDp = hourHeightDp,
                    visible = isPinching || abs(hourHeightDp - DEFAULT_HOUR_HEIGHT_DP) > 1.5f,
                    onReset = { onHourHeightChange(DEFAULT_HOUR_HEIGHT_DP) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                )
            }
        }
    }
}

/**
 * Resolves all event occurrences intersecting [date], hitting the precomputed +/- 1 month map in O(1)
 * and falling back to on-demand expansion only if a fast multi-month fling exceeds the window.
 */
internal fun resolveOccurrencesForDate(
    state: CalendarUiState,
    date: LocalDate,
    zone: ZoneId
): List<EventOccurrence> {
    if (!date.isBefore(state.precomputedStartDate) && !date.isAfter(state.precomputedEndDate)) {
        return state.eventsByDate[date].orEmpty()
    }
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    val result = mutableListOf<EventOccurrence>()
    for (ev in state.allEvents) {
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            ev.startAtMillis,
            ev.endAtMillis,
            ev.recurrence,
            dayStart,
            dayEnd,
            zone
        )
        for ((s, e) in expanded) {
            if (s <= dayEnd && e >= dayStart) {
                result.add(EventOccurrence(ev, s, e))
            }
        }
    }
    return result.sortedBy { it.startMillis }
}

internal fun resolveTimedTodosForDate(
    state: CalendarUiState,
    date: LocalDate,
    zone: ZoneId
): List<TodoItem> {
    if (!state.showTimedTodosOnTimeline) return emptyList()
    if (!date.isBefore(state.precomputedStartDate) && !date.isAfter(state.precomputedEndDate)) {
        return state.monthTodoMarkers[date].orEmpty().filter { it.dueAtMillis != null && it.hasDueTime }
    }
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    return state.allTodos.filter { todo ->
        val due = todo.dueAtMillis ?: return@filter false
        todo.hasDueTime && due in dayStart..dayEnd
    }.sortedBy { it.dueAtMillis }
}

/**
 * Two-finger pinch-to-zoom modifier that inspects [PointerEventPass.Initial] and ONLY consumes
 * pointer events when 2+ pointers are pressed, leaving single-finger [verticalScroll],
 * [HorizontalPager] swipes, and child click targets 100% untouched.
 */
@Composable
internal fun Modifier.twoFingerPinchZoom(
    currentValue: Float,
    minValue: Float,
    maxValue: Float,
    onValueChange: (Float) -> Unit,
    onPinchingChange: (Boolean) -> Unit
): Modifier {
    val latestValue by rememberUpdatedState(currentValue)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnPinch by rememberUpdatedState(onPinchingChange)
    return this.pointerInput(minValue, maxValue) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinching = false
            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                    if (!pinching) {
                        pinching = true
                        latestOnPinch(true)
                    }
                    val zoom = event.calculateZoom()
                    if (zoom != 1f && zoom.isFinite()) {
                        latestOnChange((latestValue * zoom).coerceIn(minValue, maxValue))
                    }
                    event.changes.forEach { change ->
                        if (change.positionChanged()) {
                            change.consume()
                        }
                    }
                } else if (pinching) {
                    pinching = false
                    latestOnPinch(false)
                }
            } while (event.changes.any { it.pressed })
            if (pinching) {
                latestOnPinch(false)
            }
        }
    }
}

@Composable
internal fun TimelineZoomPill(
    hourHeightDp: Float,
    visible: Boolean,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val scale = hourHeightDp / DEFAULT_HOUR_HEIGHT_DP
    val scaleLabel = String.format(Locale.US, "%.1fx", scale)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            onClick = onReset,
            shape = CircleShape,
            color = hl.softBg.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, hl.border.copy(alpha = 0.75f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = null,
                    tint = hl.ink,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$scaleLabel · ${s.reset}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = hl.ink
                )
            }
        }
    }
}

@Composable
internal fun TimelineHourGutter(
    hourHeightDp: Dp,
    use24HourClock: Boolean
) {
    Column(
        modifier = Modifier
            .width(TIME_GUTTER_WIDTH_DP)
            .height(hourHeightDp * 24)
    ) {
        for (hour in 0 until 24) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(hourHeightDp),
                contentAlignment = Alignment.TopEnd
            ) {
                Text(
                    text = formatHourLabel(hour, use24HourClock),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp, top = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun CurrentTimeLineIndicator(hourHeightDp: Dp) {
    val now = LocalTime.now()
    val minutes = now.hour * 60 + now.minute
    val yOffset = hourHeightDp * (minutes / 60f)
    val accent = CreaminiThemeTokens.colors.holidayRed

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = yOffset - 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.5.dp)
                .background(accent)
        )
    }
}

internal sealed interface TimelineSlotItem {
    data class EventSlot(val occurrence: EventOccurrence) : TimelineSlotItem
    data class TodoSlot(val todo: TodoItem, val dueMillis: Long) : TimelineSlotItem
}

internal data class LaidOutTimelineBlock(
    val item: TimelineSlotItem,
    val startMinute: Int,
    val endMinute: Int,
    val colIndex: Int,
    val totalCols: Int
)

internal fun layoutTimelineSlotsForDay(
    events: List<EventOccurrence>,
    timedTodos: List<TodoItem>,
    date: LocalDate,
    defaultTodoDurationMin: Int = 35
): List<LaidOutTimelineBlock> {
    if (events.isEmpty() && timedTodos.isEmpty()) return emptyList()
    val zone = ZoneId.systemDefault()
    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    data class Span(val item: TimelineSlotItem, val startMin: Int, val endMin: Int)

    val eventSpans = events.map { occ ->
        val clampedStart = occ.startMillis.coerceIn(dayStart, dayEnd)
        val clampedEnd = occ.endMillis.coerceIn(clampedStart, dayEnd)
        val startMin = ((clampedStart - dayStart) / 60_000L).toInt().coerceIn(0, 1435)
        val rawEnd = ((clampedEnd - dayStart) / 60_000L).toInt().coerceIn(startMin + 1, 1440)
        val visualEnd = rawEnd.coerceAtLeast((startMin + 28).coerceAtMost(1440))
        Span(TimelineSlotItem.EventSlot(occ), startMin, visualEnd)
    }

    val todoSpans = timedTodos.mapNotNull { todo ->
        val due = todo.dueAtMillis ?: return@mapNotNull null
        if (due !in dayStart until dayEnd) return@mapNotNull null
        val startMin = ((due - dayStart) / 60_000L).toInt().coerceIn(0, 1435)
        val endMin = (startMin + defaultTodoDurationMin).coerceAtMost(1440)
        Span(TimelineSlotItem.TodoSlot(todo, due), startMin, endMin)
    }

    val spans = (eventSpans + todoSpans)
        .sortedWith(compareBy<Span> { it.startMin }.thenByDescending { it.endMin })

    val result = mutableListOf<LaidOutTimelineBlock>()
    var cluster = mutableListOf<Span>()
    var clusterMaxEnd = -1

    fun flushCluster() {
        if (cluster.isEmpty()) return
        val colEnds = mutableListOf<Int>()
        val assignments = mutableListOf<Pair<Span, Int>>()
        for (item in cluster) {
            var placedCol = -1
            for (c in colEnds.indices) {
                if (colEnds[c] <= item.startMin) {
                    placedCol = c
                    colEnds[c] = item.endMin
                    break
                }
            }
            if (placedCol == -1) {
                placedCol = colEnds.size
                colEnds.add(item.endMin)
            }
            assignments.add(item to placedCol)
        }
        val totalCols = colEnds.size.coerceAtLeast(1)
        assignments.forEach { (span, col) ->
            result.add(
                LaidOutTimelineBlock(
                    item = span.item,
                    startMinute = span.startMin,
                    endMinute = span.endMin,
                    colIndex = col,
                    totalCols = totalCols
                )
            )
        }
        cluster = mutableListOf()
        clusterMaxEnd = -1
    }

    for (span in spans) {
        if (cluster.isEmpty() || span.startMin < clusterMaxEnd) {
            cluster.add(span)
            clusterMaxEnd = maxOf(clusterMaxEnd, span.endMin)
        } else {
            flushCluster()
            cluster.add(span)
            clusterMaxEnd = span.endMin
        }
    }
    flushCluster()
    return result
}

@Composable
internal fun TimelineEventBlockView(
    block: LaidOutTimelineBlock,
    occurrence: EventOccurrence,
    hourHeightDp: Dp,
    columnWidth: Dp,
    use24HourClock: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val marker = CreaminiThemeTokens.colors.cardColors(occurrence.event.colorKey)
    val slotWidth = columnWidth / block.totalCols
    val xOffset = slotWidth * block.colIndex
    val yOffset = hourHeightDp * (block.startMinute / 60f)
    val heightDp = (hourHeightDp * ((block.endMinute - block.startMinute) / 60f)).coerceAtLeast(24.dp)

    Box(
        modifier = Modifier
            .offset(x = xOffset + 1.dp, y = yOffset + 1.dp)
            .width((slotWidth - 2.dp).coerceAtLeast(18.dp))
            .height((heightDp - 2.dp).coerceAtLeast(22.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(marker.tint)
            .border(1.dp, marker.strip.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(if (compact) 2.5.dp else 4.dp)
                    .fillMaxHeight()
                    .background(marker.strip)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = if (compact) 3.dp else 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = occurrence.event.title.ifBlank { s.tr("日程", "Event") },
                    fontSize = if (compact) 10.sp else 12.sp,
                    lineHeight = if (compact) 12.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (heightDp > 42.dp) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact && heightDp >= 44.dp) {
                    Text(
                        text = "${formatTimeMillis(occurrence.startMillis, use24HourClock)} – ${formatTimeMillis(occurrence.endMillis, use24HourClock)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Distinct dashed-border pill card rendered on Day & Week timelines for timed Todos,
 * with live interactive completion toggle and tap-to-reschedule/edit.
 */
@Composable
internal fun TimelineTodoBlockView(
    block: LaidOutTimelineBlock,
    todo: TodoItem,
    hourHeightDp: Dp,
    columnWidth: Dp,
    use24HourClock: Boolean,
    compact: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight
    val accentColor = when (todo.priority) {
        TodoPriority.HIGH -> ext.holidayRed
        TodoPriority.MEDIUM -> ext.warning
        TodoPriority.LOW -> MaterialTheme.colorScheme.primary
        TodoPriority.NONE -> hl.border
    }
    val bgColor = if (todo.isCompleted) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        hl.softBg.copy(alpha = 0.55f)
    }
    val slotWidth = columnWidth / block.totalCols
    val xOffset = slotWidth * block.colIndex
    val yOffset = hourHeightDp * (block.startMinute / 60f)
    val heightDp = (hourHeightDp * ((block.endMinute - block.startMinute) / 60f))
        .coerceAtLeast(if (compact) 22.dp else 30.dp)
    val cornerRadiusDp = 10.dp

    Box(
        modifier = Modifier
            .offset(x = xOffset + 1.dp, y = yOffset + 1.dp)
            .width((slotWidth - 2.dp).coerceAtLeast(18.dp))
            .height((heightDp - 2.dp).coerceAtLeast(if (compact) 20.dp else 28.dp))
            .clip(RoundedCornerShape(cornerRadiusDp))
            .background(bgColor)
            .drawBehind {
                val strokePx = 1.2.dp.toPx()
                val radiusPx = cornerRadiusDp.toPx()
                drawRoundRect(
                    color = accentColor.copy(alpha = if (todo.isCompleted) 0.45f else 0.9f),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 3.dp else 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Live interactive mini circular checkbox
            Box(
                modifier = Modifier
                    .size(if (compact) 11.dp else 17.dp)
                    .clip(CircleShape)
                    .background(if (todo.isCompleted) accentColor else MaterialTheme.colorScheme.surface)
                    .border(1.3.dp, accentColor, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (todo.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 8.dp else 11.dp)
                    )
                }
            }

            Text(
                text = todo.title,
                fontSize = if (compact) 9.5.sp else 12.sp,
                lineHeight = if (compact) 11.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                color = if (todo.isCompleted) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (!compact && todo.dueAtMillis != null) {
                Text(
                    text = formatTimeMillis(todo.dueAtMillis!!, use24HourClock),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = hl.ink
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Calendar Unified Todo Quick Edit & Reschedule Sheet (Synced live with TodoRepository)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CalendarTodoQuickEditSheet(
    todo: TodoItem?,
    use24HourClock: Boolean,
    weekStartsOnMonday: Boolean,
    customHolidayJson: String?,
    onDismiss: () -> Unit,
    onSave: (TodoItem) -> Unit,
    onDelete: (String) -> Unit,
    initialDate: LocalDate = LocalDate.now()
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val zone = remember { ZoneId.systemDefault() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = todo == null
    val sheetKey = todo?.id ?: "new_${initialDate.toEpochDay()}"
    val defaultDueAtMillis = remember(todo?.id, initialDate, zone) {
        todo?.dueAtMillis ?: buildPrefilledDueMillisForDay(initialDate, hasTime = false, zone = zone)
    }

    var title by remember(sheetKey) { mutableStateOf(todo?.title.orEmpty()) }
    var notes by remember(sheetKey) { mutableStateOf(todo?.notes.orEmpty()) }
    var priority by remember(sheetKey) { mutableStateOf(todo?.priority ?: TodoPriority.NONE) }
    var isCompleted by remember(sheetKey) { mutableStateOf(todo?.isCompleted ?: false) }
    var dueAtMillis by remember(sheetKey) { mutableStateOf<Long?>(defaultDueAtMillis) }
    var hasDueTime by remember(sheetKey) { mutableStateOf(todo?.hasDueTime ?: false) }
    var reminderOffsetMinutes by remember(sheetKey) {
        mutableStateOf(
            if (todo != null) {
                inferReminderOffsetMinutes(todo.dueAtMillis, todo.hasDueTime, todo.reminderAtMillis, zone)
            } else {
                null
            }
        )
    }
    var reminderAtMillis by remember(sheetKey) { mutableStateOf(todo?.reminderAtMillis) }
    var recurrence by remember(sheetKey) { mutableStateOf(todo?.recurrence) }
    var showSchedulePicker by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    val scheduleSummary = remember(dueAtMillis, hasDueTime, use24HourClock, s.isEn) {
        val due = dueAtMillis
        if (due == null) {
            s.tr("未设置日期", "No date")
        } else {
            val zdt = Instant.ofEpochMilli(due).atZone(zone)
            val dStr = formatShortDateWithRelative(zdt.toLocalDate(), s)
            if (hasDueTime) "$dStr ${formatClockTime(zdt.hour, zdt.minute, use24HourClock)}" else dStr
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.TaskAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isNew) s.tr("新建待办", "New Todo") else s.tr("编辑待办", "Edit Todo"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (todo != null) {
                    TextButton(onClick = { showConfirmDelete = true }) {
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(s.tr("待办标题", "Title")) },
                placeholder = { Text(s.tr("例如：提交周报、买牛奶", "e.g. Submit report, Buy milk")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.tr("备注", "Notes")) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (todo != null) {
                // Completion toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.tr("标记为已完成", "Mark as completed"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = isCompleted, onCheckedChange = { isCompleted = it })
                }
            }

            // Unified Schedule Picker Trigger Card
            Surface(
                onClick = { showSchedulePicker = true },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, hl.border.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.tr("日期、时间、提醒与重复", "Date, Time, Reminder & Repeat"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        HighlightedTextBadge(text = scheduleSummary)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.tr("提醒", "Reminder")}: ${formatReminderOffsetLabel(reminderOffsetMinutes, s)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${s.tr("重复", "Repeat")}: ${formatRecurrenceLabel(recurrence, s)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Priority selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = s.tr("优先级", "Priority"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TodoPriority.NONE to s.tr("无", "None"),
                        TodoPriority.LOW to s.tr("低", "Low"),
                        TodoPriority.MEDIUM to s.tr("中", "Medium"),
                        TodoPriority.HIGH to s.tr("高", "High")
                    ).forEach { (p, label) ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        if (cleanTitle.isEmpty()) return@Button
                        val effectiveHasTime = if (dueAtMillis == null) false else hasDueTime
                        val effectiveReminder = if (dueAtMillis == null) null else reminderAtMillis
                        val result = if (todo != null) {
                            todo.copy(
                                title = cleanTitle,
                                notes = notes.trim(),
                                priority = priority,
                                isCompleted = isCompleted,
                                completedAtMillis = if (isCompleted) (todo.completedAtMillis ?: System.currentTimeMillis()) else null,
                                dueAtMillis = dueAtMillis,
                                hasDueTime = effectiveHasTime,
                                reminderAtMillis = effectiveReminder,
                                recurrence = recurrence
                            )
                        } else {
                            TodoItem(
                                title = cleanTitle,
                                notes = notes.trim(),
                                priority = priority,
                                dueAtMillis = dueAtMillis,
                                hasDueTime = effectiveHasTime,
                                reminderAtMillis = effectiveReminder,
                                recurrence = recurrence
                            )
                        }
                        onSave(result)
                    },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(
                        text = if (isNew) s.tr("创建待办", "Create Todo") else s.tr("保存修改", "Save Changes"),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showSchedulePicker) {
        val currentZdt = dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(zone) }
        CreaminiSchedulePickerSheet(
            title = s.tr("调整待办日程", "Schedule Todo"),
            initialDate = currentZdt?.toLocalDate(),
            initialHasTime = hasDueTime,
            initialHour = if (hasDueTime && currentZdt != null) currentZdt.hour else 9,
            initialMinute = if (hasDueTime && currentZdt != null) currentZdt.minute else 0,
            initialReminderOffsetMinutes = reminderOffsetMinutes,
            initialRecurrence = recurrence,
            weekStartsOnMonday = weekStartsOnMonday,
            use24HourClock = use24HourClock,
            customHolidayJson = customHolidayJson,
            onDismiss = { showSchedulePicker = false },
            onConfirm = { result ->
                dueAtMillis = result.dueAtMillis
                hasDueTime = result.hasTime
                reminderOffsetMinutes = result.reminderOffsetMinutes
                reminderAtMillis = result.reminderAtMillis
                recurrence = result.recurrence
                showSchedulePicker = false
            }
        )
    }

    if (showConfirmDelete && todo != null) {
        CreaminiConfirmDialog(
            title = s.tr("删除这条待办？", "Delete this todo?"),
            message = s.tr("「${todo.title}」将被移除，无法撤销。", "\"${todo.title}\" will be permanently removed."),
            confirmText = s.delete,
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                showConfirmDelete = false
                onDelete(todo.id)
            },
            onDismiss = { showConfirmDelete = false }
        )
    }
}

// ---------------------------------------------------------------------------
// Event Editor Sheet (Create / Edit CalendarEvent)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorSheet(
    existingEvent: CalendarEvent?,
    initialDate: LocalDate,
    initialHour: Int,
    use24HourClock: Boolean,
    weekStartsOnMonday: Boolean = true,
    customHolidayJson: String? = null,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit,
    onDelete: (String) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val zone = remember { ZoneId.systemDefault() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initStartDt = remember(existingEvent, initialDate, initialHour) {
        if (existingEvent != null) {
            Instant.ofEpochMilli(existingEvent.startAtMillis).atZone(zone)
        } else {
            initialDate.atTime(initialHour.coerceIn(0, 23), 0).atZone(zone)
        }
    }
    val initEndDt = remember(existingEvent, initialDate, initialHour) {
        if (existingEvent != null) {
            Instant.ofEpochMilli(existingEvent.endAtMillis).atZone(zone)
        } else {
            initialDate.atTime((initialHour + 1).coerceIn(1, 23), 0).atZone(zone)
        }
    }

    var title by remember(existingEvent) { mutableStateOf(existingEvent?.title.orEmpty()) }
    var isAllDay by remember(existingEvent) { mutableStateOf(existingEvent?.isAllDay ?: false) }
    var startDate by remember(existingEvent) { mutableStateOf(initStartDt.toLocalDate()) }
    var startHour by remember(existingEvent) { mutableIntStateOf(initStartDt.hour) }
    var startMinute by remember(existingEvent) { mutableIntStateOf(initStartDt.minute) }
    var endDate by remember(existingEvent) {
        val rawEnd = initEndDt.toLocalDate()
        val startLocal = initStartDt.toLocalDate()
        mutableStateOf(if (rawEnd.isBefore(startLocal)) startLocal else rawEnd)
    }
    var endHour by remember(existingEvent) { mutableIntStateOf(initEndDt.hour) }
    var endMinute by remember(existingEvent) { mutableIntStateOf(initEndDt.minute) }
    var location by remember(existingEvent) { mutableStateOf(existingEvent?.location.orEmpty()) }
    var description by remember(existingEvent) { mutableStateOf(existingEvent?.description.orEmpty()) }
    var colorKey by remember(existingEvent) { mutableStateOf(existingEvent?.colorKey ?: CardColorKey.AMBER) }
    var reminderOffsetMinutes by remember(existingEvent) {
        mutableStateOf<Int?>(if (existingEvent != null) existingEvent.reminderOffsetMinutes else 15)
    }
    var recurrenceOption by remember(existingEvent) {
        mutableStateOf(CreaminiRecurrencePreset.fromRule(existingEvent?.recurrence))
    }
    var pickingDateForStart by remember { mutableStateOf<Boolean?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (existingEvent == null) s.tr("新建日程", "New Event") else s.tr("编辑日程", "Edit Event"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(s.cancel)
                }
            }

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(s.tr("日程标题", "Event Title")) },
                placeholder = { Text(s.tr("例如：团队周会、体检预约", "e.g. Team Sync, Dentist")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // All-day Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = s.tr("全天日程", "All-day Event"),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = isAllDay,
                    onCheckedChange = { isAllDay = it }
                )
            }

            // Start & End Date + Time Steppers (tapping date opens Mini Lunar Picker!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DateStepperRow(
                        label = s.tr("开始日期", "Start Date"),
                        date = startDate,
                        onDateChange = { next ->
                            startDate = next
                            if (endDate.isBefore(next)) endDate = next
                        },
                        onTapDate = { pickingDateForStart = true }
                    )
                    if (!isAllDay) {
                        TimeStepperRow(
                            label = s.tr("开始时间", "Start Time"),
                            hour = startHour,
                            minute = startMinute,
                            use24HourClock = use24HourClock,
                            onChange = { h, m ->
                                startHour = h
                                startMinute = m
                                if (endDate == startDate && (endHour * 60 + endMinute) <= (h * 60 + m)) {
                                    val bumped = (h * 60 + m + 60).coerceAtMost(23 * 60 + 59)
                                    endHour = bumped / 60
                                    endMinute = bumped % 60
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    DateStepperRow(
                        label = s.tr("结束日期", "End Date"),
                        date = endDate,
                        onDateChange = { next ->
                            endDate = if (next.isBefore(startDate)) startDate else next
                        },
                        onTapDate = { pickingDateForStart = false }
                    )
                    if (!isAllDay) {
                        TimeStepperRow(
                            label = s.tr("结束时间", "End Time"),
                            hour = endHour,
                            minute = endMinute,
                            use24HourClock = use24HourClock,
                            onChange = { h, m ->
                                endHour = h
                                endMinute = m
                            }
                        )
                    }
                }
            }

            // Location
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text(s.tr("地点（可选）", "Location (optional)")) },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(s.tr("备注说明（可选）", "Notes (optional)")) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // CardColorKey 7-color row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.tr("日程颜色", "Event Color"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CardColorPickerRow(
                    selectedKey = colorKey,
                    onColorSelected = { colorKey = it }
                )
            }

            // Reminder Offset Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.tr("提醒时间", "Reminder"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CREAMINI_REMINDER_OFFSETS.forEach { offsetMin ->
                        FilterChip(
                            selected = reminderOffsetMinutes == offsetMin,
                            onClick = { reminderOffsetMinutes = offsetMin },
                            label = {
                                Text(
                                    text = formatReminderOffsetLabel(offsetMin, s),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Recurrence Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.tr("重复规则", "Repeat"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CreaminiRecurrencePreset.entries.forEach { opt ->
                        FilterChip(
                            selected = recurrenceOption == opt,
                            onClick = { recurrenceOption = opt },
                            label = { Text(opt.label(s), style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Save & Delete Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingEvent != null) {
                    OutlinedButton(
                        onClick = { onDelete(existingEvent.id) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                }

                Button(
                    onClick = {
                        val startMillis = if (isAllDay) {
                            startDate.atStartOfDay(zone).toInstant().toEpochMilli()
                        } else {
                            startDate.atTime(startHour, startMinute).atZone(zone).toInstant().toEpochMilli()
                        }
                        val rawEndMillis = if (isAllDay) {
                            endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                        } else {
                            endDate.atTime(endHour, endMinute).atZone(zone).toInstant().toEpochMilli()
                        }
                        val safeEndMillis = if (rawEndMillis <= startMillis) {
                            startMillis + 3_600_000L
                        } else {
                            rawEndMillis
                        }

                        val rule = buildRecurrenceRule(recurrenceOption, startDate)

                        val finalEvent = (existingEvent ?: CalendarEvent(
                            id = newUuid(),
                            title = "",
                            startAtMillis = startMillis,
                            endAtMillis = safeEndMillis
                        )).copy(
                            title = title.trim().ifBlank { s.tr("未命名日程", "Untitled Event") },
                            description = description.trim(),
                            location = location.trim(),
                            colorKey = colorKey,
                            isAllDay = isAllDay,
                            startAtMillis = startMillis,
                            endAtMillis = safeEndMillis,
                            timezoneId = zone.id,
                            reminderOffsetMinutes = reminderOffsetMinutes,
                            recurrence = rule
                        )
                        onSave(finalEvent)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (existingEvent == null) s.tr("创建日程", "Create Event") else s.tr("保存修改", "Save Changes"),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    val isStartPick = pickingDateForStart
    if (isStartPick != null) {
        CreaminiSchedulePickerSheet(
            title = if (isStartPick) s.tr("选择开始日期", "Pick Start Date") else s.tr("选择结束日期", "Pick End Date"),
            initialDate = if (isStartPick) startDate else endDate,
            weekStartsOnMonday = weekStartsOnMonday,
            use24HourClock = use24HourClock,
            customHolidayJson = customHolidayJson,
            allowClearDate = false,
            showTimeSection = false,
            showReminderAndRecurrence = false,
            onDismiss = { pickingDateForStart = null },
            onConfirm = { res ->
                val picked = res.date
                if (picked != null) {
                    if (isStartPick) {
                        startDate = picked
                        if (endDate.isBefore(picked)) endDate = picked
                    } else {
                        endDate = if (picked.isBefore(startDate)) startDate else picked
                    }
                }
                pickingDateForStart = null
            }
        )
    }
}

@Composable
private fun DateStepperRow(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    onTapDate: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val dateLabel = remember(date, s.isEn) {
        if (s.isEn) {
            date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH))
        } else {
            "${date.year}年${date.monthValue}月${date.dayOfMonth}日 (${shortWeekdayLabel(date.dayOfWeek, s)})"
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { onDateChange(date.minusDays(1)) }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ChevronLeft, contentDescription = s.tr("前一天", "Previous day"))
        }
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onTapDate)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
        IconButton(onClick = { onDateChange(date.plusDays(1)) }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ChevronRight, contentDescription = s.tr("后一天", "Next day"))
        }
    }
}

@Composable
private fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    use24HourClock: Boolean,
    onChange: (Int, Int) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChange((hour + 23) % 24, minute) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = s.tr("减1小时", "-1 hour"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = formatHourShort(hour, use24HourClock, s),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onChange((hour + 1) % 24, minute) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = s.tr("加1小时", "+1 hour"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(":", fontWeight = FontWeight.Bold)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChange(hour, (minute + 59) % 60) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = s.tr("减1分钟", "-1 min"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%02d", minute),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onChange(hour, (minute + 1) % 60) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = s.tr("加1分钟", "+1 min"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Compact quick minute jumps (-5m / +5m / :00 / :30) alongside 1-minute precision
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            fun shiftBy(deltaMin: Int) {
                val total = ((hour * 60 + minute + deltaMin) % 1440 + 1440) % 1440
                onChange(total / 60, total % 60)
            }
            listOf(
                "-5m" to { shiftBy(-5) },
                "+5m" to { shiftBy(5) },
                ":00" to { onChange(hour, 0) },
                ":30" to { onChange(hour, 30) }
            ).forEach { (chipLabel, action) ->
                Surface(
                    onClick = action,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Date & Time Utilities
// ---------------------------------------------------------------------------

private fun dayOffsetInWeek(date: LocalDate, weekStartsOnMonday: Boolean): Int =
    if (weekStartsOnMonday) date.dayOfWeek.value - 1 else date.dayOfWeek.value % 7

private fun startOfWeek(date: LocalDate, weekStartsOnMonday: Boolean): LocalDate =
    date.minusDays(dayOffsetInWeek(date, weekStartsOnMonday).toLong())

private fun buildMonthWeeks(month: YearMonth, weekStartsOnMonday: Boolean): List<List<LocalDate>> {
    val firstDay = month.atDay(1)
    val firstColOffset = dayOffsetInWeek(firstDay, weekStartsOnMonday)
    val gridStart = firstDay.minusDays(firstColOffset.toLong())

    return List(6) { w ->
        List(7) { d -> gridStart.plusDays((w * 7 + d).toLong()) }
    }
}

internal fun formatTimeMillis(millis: Long, use24HourClock: Boolean): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    val pattern = if (use24HourClock) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}

internal fun formatHourLabel(hour: Int, use24HourClock: Boolean): String {
    return if (use24HourClock) {
        String.format(Locale.US, "%02d:00", hour)
    } else {
        when {
            hour == 0 -> "12 AM"
            hour < 12 -> "$hour AM"
            hour == 12 -> "12 PM"
            else -> "${hour - 12} PM"
        }
    }
}

private fun formatHourShort(hour: Int, use24HourClock: Boolean, s: CreaminiStrings): String {
    return if (use24HourClock) {
        if (s.isEn) String.format(Locale.US, "%02d", hour) else String.format(Locale.US, "%02d时", hour)
    } else {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        if (s.isEn) {
            val amPm = if (hour < 12) "AM" else "PM"
            "$h12 $amPm"
        } else {
            val prefix = if (hour < 12) "上午" else "下午"
            "$prefix$h12"
        }
    }
}

internal fun weekdayLabel(dayOfWeek: DayOfWeek, s: CreaminiStrings): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> s.tr("星期一", "Monday")
    DayOfWeek.TUESDAY -> s.tr("星期二", "Tuesday")
    DayOfWeek.WEDNESDAY -> s.tr("星期三", "Wednesday")
    DayOfWeek.THURSDAY -> s.tr("星期四", "Thursday")
    DayOfWeek.FRIDAY -> s.tr("星期五", "Friday")
    DayOfWeek.SATURDAY -> s.tr("星期六", "Saturday")
    DayOfWeek.SUNDAY -> s.tr("星期日", "Sunday")
}

internal fun shortWeekdayLabel(dayOfWeek: DayOfWeek, s: CreaminiStrings): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> s.tr("周一", "Mon")
    DayOfWeek.TUESDAY -> s.tr("周二", "Tue")
    DayOfWeek.WEDNESDAY -> s.tr("周三", "Wed")
    DayOfWeek.THURSDAY -> s.tr("周四", "Thu")
    DayOfWeek.FRIDAY -> s.tr("周五", "Fri")
    DayOfWeek.SATURDAY -> s.tr("周六", "Sat")
    DayOfWeek.SUNDAY -> s.tr("周日", "Sun")
}
