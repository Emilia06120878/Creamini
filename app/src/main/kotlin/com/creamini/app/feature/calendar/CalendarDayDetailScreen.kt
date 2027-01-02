package com.creamini.app.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.SectionHeader
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.lunar.ChineseHolidayProvider
import com.creamini.core.lunar.HolidayBadgeType
import com.creamini.core.model.CalendarEvent
import com.creamini.core.model.NoteType
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoPriority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Pure, Unit-Testable Helpers for Double-Tap & Day Detail Logic
// ---------------------------------------------------------------------------

/**
 * Zero-latency double-tap detector for calendar day cells.
 *
 * Held above calendar pagers so recomposition of individual day cells between tap 1 and tap 2
 * never drops the double-tap window, while single taps still select dates immediately with zero delay.
 */
internal class DayDoubleTapDetector(
    private val windowMillis: Long = DEFAULT_DOUBLE_TAP_WINDOW_MILLIS,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private var lastDate: LocalDate? = null
    private var lastTapMillis: Long? = null

    /**
     * Records a tap on [date] at [nowMillis].
     * Returns `true` when [date] matches the previous tap within [windowMillis] and resets
     * internal state so a rapid third tap will not double-trigger navigation.
     */
    fun onTap(date: LocalDate, nowMillis: Long = clock()): Boolean {
        val prevDate = lastDate
        val prevTime = lastTapMillis
        return if (prevDate == date && prevTime != null && (nowMillis - prevTime) in 0L..windowMillis) {
            reset()
            true
        } else {
            lastDate = date
            lastTapMillis = nowMillis
            false
        }
    }

    fun reset() {
        lastDate = null
        lastTapMillis = null
    }

    companion object {
        const val DEFAULT_DOUBLE_TAP_WINDOW_MILLIS = 380L
    }
}

internal fun parseCalendarEpochDay(
    raw: String?,
    fallback: LocalDate = LocalDate.now()
): LocalDate {
    val parsedLong = raw?.trim()?.toLongOrNull() ?: return fallback
    return runCatching { LocalDate.ofEpochDay(parsedLong) }.getOrDefault(fallback)
}

internal fun buildPrefilledDueMillisForDay(
    date: LocalDate,
    hasTime: Boolean = false,
    hour: Int = 9,
    minute: Int = 0,
    zone: ZoneId = ZoneId.systemDefault()
): Long = computeDueAtMillis(
    date = date,
    hasTime = hasTime,
    hour = hour,
    minute = minute,
    zone = zone
) ?: date.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()

internal fun buildPrefilledReminderMillisForDay(
    date: LocalDate,
    hasTime: Boolean,
    hour: Int,
    minute: Int,
    reminderOffsetMinutes: Int?,
    zone: ZoneId = ZoneId.systemDefault()
): Long? = computeReminderAtMillis(
    date = date,
    hasTime = hasTime,
    hour = hour,
    minute = minute,
    reminderOffsetMinutes = reminderOffsetMinutes,
    zone = zone
)

internal fun sortDayEventsForDetail(events: List<EventOccurrence>): List<EventOccurrence> =
    events.sortedWith(
        compareByDescending<EventOccurrence> { it.event.isAllDay }
            .thenBy { it.startMillis }
            .thenBy { it.endMillis }
            .thenBy { it.event.title }
    )

internal data class DayProgressSummary(
    val eventCount: Int,
    val completedTodos: Int,
    val totalTodos: Int
) {
    val remainingTodos: Int get() = (totalTodos - completedTodos).coerceAtLeast(0)
    val completionFraction: Float
        get() = if (totalTodos <= 0) 0f else (completedTodos.toFloat() / totalTodos).coerceIn(0f, 1f)
    val isAllTodosDone: Boolean get() = totalTodos > 0 && completedTodos >= totalTodos
}

internal fun computeDayProgressSummary(
    events: List<EventOccurrence>,
    todos: List<TodoItem>
): DayProgressSummary = DayProgressSummary(
    eventCount = events.size,
    completedTodos = todos.count { it.isCompleted },
    totalTodos = todos.size
)

internal fun nextQuickTodoPriority(current: TodoPriority): TodoPriority = when (current) {
    TodoPriority.NONE -> TodoPriority.LOW
    TodoPriority.LOW -> TodoPriority.MEDIUM
    TodoPriority.MEDIUM -> TodoPriority.HIGH
    TodoPriority.HIGH -> TodoPriority.NONE
}

// ---------------------------------------------------------------------------
// Full-Screen Calendar Day Detail Screen
// ---------------------------------------------------------------------------

private enum class DayDetailTab {
    AGENDA,
    TIMELINE
}

private sealed interface DayDetailTodoSheetLaunch {
    data class Create(val date: LocalDate) : DayDetailTodoSheetLaunch
    data class Edit(val todoId: String) : DayDetailTodoSheetLaunch
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDayDetailScreen(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
    onOpenMemo: (String, Boolean) -> Unit,
    onOpenTodoTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight
    val haptic = LocalHapticFeedback.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }

    var detailTabName by rememberSaveable { mutableStateOf(DayDetailTab.AGENDA.name) }
    val detailTab = remember(detailTabName) { DayDetailTab.valueOf(detailTabName) }

    var editorLaunch by remember { mutableStateOf<EventEditorLaunch?>(null) }
    var todoSheetLaunch by remember { mutableStateOf<DayDetailTodoSheetLaunch?>(null) }
    var timelineHourHeightDp by remember { mutableFloatStateOf(DEFAULT_HOUR_HEIGHT_DP) }

    // Inline Quick-Add Todo state (bound to state.selectedDate by default)
    var quickTodoTitle by rememberSaveable { mutableStateOf("") }
    var quickTodoHasTime by rememberSaveable { mutableStateOf(false) }
    var quickTodoHour by rememberSaveable { mutableIntStateOf(9) }
    var quickTodoMinute by rememberSaveable { mutableIntStateOf(0) }
    var quickTodoReminderOffset by rememberSaveable { mutableStateOf<Int?>(null) }
    var quickTodoRecurrence by remember { mutableStateOf<RecurrenceRule?>(null) }
    var quickTodoPriorityName by rememberSaveable { mutableStateOf(TodoPriority.NONE.name) }
    val quickTodoPriority = remember(quickTodoPriorityName) { TodoPriority.valueOf(quickTodoPriorityName) }
    var quickOverrideEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var showQuickSchedulePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedDate) {
        quickOverrideEpochDay = null
    }

    val effectiveQuickTodoDate = remember(state.selectedDate, quickOverrideEpochDay) {
        quickOverrideEpochDay?.let {
            runCatching { LocalDate.ofEpochDay(it) }.getOrNull()
        } ?: state.selectedDate
    }

    fun resetQuickTodoDraft() {
        quickTodoTitle = ""
        quickTodoHasTime = false
        quickTodoHour = 9
        quickTodoMinute = 0
        quickTodoReminderOffset = null
        quickTodoRecurrence = null
        quickTodoPriorityName = TodoPriority.NONE.name
        quickOverrideEpochDay = null
    }

    fun submitQuickTodo() {
        val cleanTitle = quickTodoTitle.trim()
        if (cleanTitle.isEmpty()) return
        val dueMillis = buildPrefilledDueMillisForDay(
            date = effectiveQuickTodoDate,
            hasTime = quickTodoHasTime,
            hour = quickTodoHour,
            minute = quickTodoMinute,
            zone = zone
        )
        val reminderMillis = buildPrefilledReminderMillisForDay(
            date = effectiveQuickTodoDate,
            hasTime = quickTodoHasTime,
            hour = quickTodoHour,
            minute = quickTodoMinute,
            reminderOffsetMinutes = quickTodoReminderOffset,
            zone = zone
        )
        val effectiveRecurrence = quickTodoRecurrence?.let { rec ->
            if (rec.isLunar) {
                buildRecurrenceRule(CreaminiRecurrencePreset.LUNAR_YEARLY, effectiveQuickTodoDate)
            } else {
                rec
            }
        }
        viewModel.quickAddTodo(
            title = cleanTitle,
            priority = quickTodoPriority,
            dueAtMillis = dueMillis,
            hasDueTime = quickTodoHasTime,
            reminderAtMillis = reminderMillis,
            recurrence = effectiveRecurrence
        )
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        resetQuickTodoDraft()
    }

    val sortedEvents = remember(state.selectedDayEvents) {
        sortDayEventsForDetail(state.selectedDayEvents)
    }
    val progressSummary = remember(sortedEvents, state.selectedDayTodos) {
        computeDayProgressSummary(sortedEvents, state.selectedDayTodos)
    }

    val lunar = remember(state.selectedDate) { safeSolarToLunar(state.selectedDate) }
    val holiday = remember(state.selectedDate, state.customHolidayJson) {
        ChineseHolidayProvider.getHolidayInfo(state.selectedDate, state.customHolidayJson)
    }
    val festivalTag = remember(lunar, holiday) {
        holiday.name.takeIf { it.isNotBlank() }
            ?: lunar?.festival?.takeIf { it.isNotBlank() }
            ?: lunar?.solarTerm?.takeIf { it.isNotBlank() }
    }

    val titleText = remember(state.selectedDate, s.isEn) {
        if (s.isEn) {
            val md = state.selectedDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
            "$md · ${shortWeekdayLabel(state.selectedDate.dayOfWeek, s)}"
        } else {
            "${state.selectedDate.monthValue}月${state.selectedDate.dayOfMonth}日 · ${shortWeekdayLabel(state.selectedDate.dayOfWeek, s)}"
        }
    }
    val subtitleText = remember(state.selectedDate, lunar, s.isEn) {
        if (s.isEn) {
            state.selectedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
        } else if (lunar != null) {
            "农历${lunar.lunarMonthName}${lunar.lunarDayName} · ${lunar.ganZhiYear}${lunar.zodiac}年"
        } else {
            "${state.selectedDate.year}年"
        }
    }

    val activeTodoForEdit = remember(todoSheetLaunch, state.allTodos, state.selectedDayTodos) {
        val edit = todoSheetLaunch as? DayDetailTodoSheetLaunch.Edit ?: return@remember null
        state.allTodos.firstOrNull { it.id == edit.todoId }
            ?: state.selectedDayTodos.firstOrNull { it.id == edit.todoId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.back
                        )
                    }
                },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (holiday.badge != HolidayBadgeType.NONE) {
                                val isHol = holiday.badge == HolidayBadgeType.HOLIDAY
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = if (isHol) ext.holidayRed else ext.workdayBadge
                                ) {
                                    Text(
                                        text = if (s.isEn) {
                                            if (isHol) "H" else "W"
                                        } else {
                                            if (isHol) "休" else "班"
                                        },
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!festivalTag.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.holidayRed.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = festivalTag,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ext.holidayRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    AnimatedVisibility(
                        visible = state.selectedDate != today,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180))
                    ) {
                        Surface(
                            onClick = { viewModel.jumpToToday() },
                            shape = CircleShape,
                            color = hl.softBg,
                            border = BorderStroke(0.85.dp, hl.border.copy(alpha = 0.55f)),
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Text(
                                text = s.today,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = hl.ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.shiftDay(-1) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = s.tr("前一天", "Previous day")
                        )
                    }
                    IconButton(
                        onClick = { viewModel.shiftDay(1) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = s.tr("后一天", "Next day")
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { todoSheetLaunch = DayDetailTodoSheetLaunch.Create(state.selectedDate) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TaskAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = s.tr("+ 待办", "+ Todo"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                ExtendedFloatingActionButton(
                    onClick = {
                        val defaultHour = (LocalTime.now().hour + 1).coerceIn(8, 22)
                        editorLaunch = EventEditorLaunch(
                            existingEvent = null,
                            initialDate = state.selectedDate,
                            initialHour = defaultHour
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(Icons.Default.Event, contentDescription = null) },
                    text = {
                        Text(
                            text = s.tr("+ 新建日程", "+ New Event"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            DayDetailSubHeaderStrip(
                activeTab = detailTab,
                onTabChange = { detailTabName = it.name },
                showNotesOverlay = state.showNotesOverlay,
                onToggleNotesOverlay = { viewModel.toggleNotesOverlay() },
                summary = progressSummary,
                notesCount = state.selectedDayNotes.size
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AnimatedContent(
                targetState = detailTab,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                modifier = Modifier.weight(1f),
                label = "dayDetailModeSwitch"
            ) { tab ->
                when (tab) {
                    DayDetailTab.AGENDA -> {
                        DayDetailAgendaContent(
                            state = state,
                            sortedEvents = sortedEvents,
                            summary = progressSummary,
                            quickTodoTitle = quickTodoTitle,
                            onQuickTodoTitleChange = { quickTodoTitle = it },
                            quickTodoDate = effectiveQuickTodoDate,
                            quickTodoHasTime = quickTodoHasTime,
                            quickTodoHour = quickTodoHour,
                            quickTodoMinute = quickTodoMinute,
                            quickTodoReminderOffset = quickTodoReminderOffset,
                            quickTodoRecurrence = quickTodoRecurrence,
                            quickTodoPriority = quickTodoPriority,
                            onCycleQuickPriority = {
                                quickTodoPriorityName = nextQuickTodoPriority(quickTodoPriority).name
                            },
                            onOpenQuickSchedulePicker = { showQuickSchedulePicker = true },
                            onClearQuickOptions = {
                                quickTodoHasTime = false
                                quickTodoReminderOffset = null
                                quickTodoRecurrence = null
                                quickTodoPriorityName = TodoPriority.NONE.name
                                quickOverrideEpochDay = null
                            },
                            onSubmitQuickTodo = ::submitQuickTodo,
                            onNewEvent = {
                                val defaultHour = (LocalTime.now().hour + 1).coerceIn(8, 22)
                                editorLaunch = EventEditorLaunch(
                                    existingEvent = null,
                                    initialDate = state.selectedDate,
                                    initialHour = defaultHour
                                )
                            },
                            onEditEvent = { ev -> editorLaunch = EventEditorLaunch(existingEvent = ev) },
                            onNewDetailedTodo = {
                                todoSheetLaunch = DayDetailTodoSheetLaunch.Create(state.selectedDate)
                            },
                            onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                            onEditTodo = { todo ->
                                todoSheetLaunch = DayDetailTodoSheetLaunch.Edit(todo.id)
                            },
                            onOpenTodoTab = onOpenTodoTab,
                            onOpenMemo = onOpenMemo
                        )
                    }

                    DayDetailTab.TIMELINE -> {
                        DayDetailTimelineContent(
                            state = state,
                            sortedEvents = sortedEvents,
                            hourHeightDp = timelineHourHeightDp,
                            onHourHeightChange = {
                                timelineHourHeightDp = it.coerceIn(MIN_HOUR_HEIGHT_DP, MAX_HOUR_HEIGHT_DP)
                            },
                            onEditEvent = { ev -> editorLaunch = EventEditorLaunch(existingEvent = ev) },
                            onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                            onEditTodo = { todo ->
                                todoSheetLaunch = DayDetailTodoSheetLaunch.Edit(todo.id)
                            },
                            onTapEmptySlot = { hour ->
                                editorLaunch = EventEditorLaunch(
                                    existingEvent = null,
                                    initialDate = state.selectedDate,
                                    initialHour = hour
                                )
                            },
                            onSwitchToAgenda = { detailTabName = DayDetailTab.AGENDA.name }
                        )
                    }
                }
            }
        }
    }

    // Event Create/Edit Sheet
    val activeEventLaunch = editorLaunch
    if (activeEventLaunch != null) {
        EventEditorSheet(
            existingEvent = activeEventLaunch.existingEvent,
            initialDate = activeEventLaunch.initialDate,
            initialHour = activeEventLaunch.initialHour,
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

    // Todo Detailed Create / Edit Sheet
    when (val launch = todoSheetLaunch) {
        is DayDetailTodoSheetLaunch.Create -> {
            CalendarTodoQuickEditSheet(
                todo = null,
                initialDate = launch.date,
                use24HourClock = state.use24HourClock,
                weekStartsOnMonday = state.weekStartsOnMonday,
                customHolidayJson = state.customHolidayJson,
                onDismiss = { todoSheetLaunch = null },
                onSave = { created ->
                    viewModel.updateTodo(created)
                    todoSheetLaunch = null
                },
                onDelete = { todoSheetLaunch = null }
            )
        }

        is DayDetailTodoSheetLaunch.Edit -> {
            val todo = activeTodoForEdit
            if (todo != null) {
                CalendarTodoQuickEditSheet(
                    todo = todo,
                    initialDate = state.selectedDate,
                    use24HourClock = state.use24HourClock,
                    weekStartsOnMonday = state.weekStartsOnMonday,
                    customHolidayJson = state.customHolidayJson,
                    onDismiss = { todoSheetLaunch = null },
                    onSave = { updated ->
                        viewModel.updateTodo(updated)
                        todoSheetLaunch = null
                    },
                    onDelete = { id ->
                        viewModel.deleteTodo(id)
                        todoSheetLaunch = null
                    }
                )
            }
        }

        null -> Unit
    }

    // Inline Quick-Add Todo Schedule Picker
    if (showQuickSchedulePicker) {
        CreaminiSchedulePickerSheet(
            title = s.tr("设置待办时间与提醒", "Todo Time & Reminder"),
            initialDate = effectiveQuickTodoDate,
            initialHasTime = quickTodoHasTime,
            initialHour = quickTodoHour,
            initialMinute = quickTodoMinute,
            initialReminderOffsetMinutes = quickTodoReminderOffset,
            initialRecurrence = quickTodoRecurrence,
            weekStartsOnMonday = state.weekStartsOnMonday,
            use24HourClock = state.use24HourClock,
            customHolidayJson = state.customHolidayJson,
            allowClearDate = false,
            onDismiss = { showQuickSchedulePicker = false },
            onConfirm = { result ->
                val pickedDate = result.date ?: state.selectedDate
                quickOverrideEpochDay = if (pickedDate == state.selectedDate) null else pickedDate.toEpochDay()
                quickTodoHasTime = result.hasTime
                quickTodoHour = result.hour
                quickTodoMinute = result.minute
                quickTodoReminderOffset = result.reminderOffsetMinutes
                quickTodoRecurrence = result.recurrence
                showQuickSchedulePicker = false
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Sub-header: 2-Segment Mode Switcher + Day Summary Chips + Progress Bar
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDetailSubHeaderStrip(
    activeTab: DayDetailTab,
    onTabChange: (DayDetailTab) -> Unit,
    showNotesOverlay: Boolean,
    onToggleNotesOverlay: () -> Unit,
    summary: DayProgressSummary,
    notesCount: Int
) {
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val animatedProgress by animateFloatAsState(
        targetValue = summary.completionFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dayTodoCompletionProgress"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    DayDetailTab.AGENDA to s.tr("日程与待办", "Agenda & Todos"),
                    DayDetailTab.TIMELINE to s.tr("时间轴", "Timeline")
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    tabs.forEachIndexed { idx, (tab, label) ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { onTabChange(tab) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                            icon = {}
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (activeTab == tab) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                FilterChip(
                    selected = showNotesOverlay,
                    onClick = onToggleNotesOverlay,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (showNotesOverlay && notesCount > 0) {
                                s.tr("记录 $notesCount", "Notes $notesCount")
                            } else {
                                s.tr("记录", "Notes")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Compact day summary chips + todo completion progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val summaryChipText = if (summary.totalTodos > 0) {
                    s.tr(
                        "${summary.eventCount} 日程 · ${summary.completedTodos}/${summary.totalTodos} 待办",
                        "${summary.eventCount} Events · ${summary.completedTodos}/${summary.totalTodos} Todos"
                    )
                } else {
                    s.tr(
                        "${summary.eventCount} 日程 · 0 待办",
                        "${summary.eventCount} Events · 0 Todos"
                    )
                }
                HighlightedTextBadge(text = summaryChipText)

                if (summary.totalTodos > 0) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape),
                        color = if (summary.isAllTodosDone) ext.success else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${(summary.completionFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.isAllTodosDone) ext.success else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Mode A: Full-Screen Agenda & Todos Workspace
// ---------------------------------------------------------------------------

@Composable
private fun DayDetailAgendaContent(
    state: CalendarUiState,
    sortedEvents: List<EventOccurrence>,
    summary: DayProgressSummary,
    quickTodoTitle: String,
    onQuickTodoTitleChange: (String) -> Unit,
    quickTodoDate: LocalDate,
    quickTodoHasTime: Boolean,
    quickTodoHour: Int,
    quickTodoMinute: Int,
    quickTodoReminderOffset: Int?,
    quickTodoRecurrence: RecurrenceRule?,
    quickTodoPriority: TodoPriority,
    onCycleQuickPriority: () -> Unit,
    onOpenQuickSchedulePicker: () -> Unit,
    onClearQuickOptions: () -> Unit,
    onSubmitQuickTodo: () -> Unit,
    onNewEvent: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onNewDetailedTodo: () -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onOpenTodoTab: () -> Unit,
    onOpenMemo: (String, Boolean) -> Unit
) {
    val s = CreaminiThemeTokens.strings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section 1: Day Schedules
        item(key = "detail_sec_events") {
            SectionHeader(
                title = s.tr(
                    "当日日程 (${sortedEvents.size})",
                    "Day Schedules (${sortedEvents.size})"
                ),
                actionLabel = s.tr("+ 新建日程", "+ New Event"),
                onActionClick = onNewEvent
            )
        }

        if (sortedEvents.isEmpty()) {
            item(key = "detail_empty_events") {
                DayDetailEmptyActionCard(
                    icon = Icons.Default.Event,
                    title = s.tr("当日暂无日程安排", "No schedules for this day"),
                    subtitle = s.tr("点击为这一天添加一条日程", "Tap to create your first event for this day"),
                    onClick = onNewEvent,
                    modifier = Modifier.animateItem()
                )
            }
        } else {
            items(
                items = sortedEvents,
                key = { "detail_ev_${it.event.id}_${it.startMillis}" }
            ) { occ ->
                AgendaEventCard(
                    occurrence = occ,
                    use24HourClock = state.use24HourClock,
                    onClick = { onEditEvent(occ.event) },
                    modifier = Modifier.animateItem()
                )
            }
        }

        // Section 2: Day Todos + Inline Quick-Add
        item(key = "detail_sec_todos") {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (summary.totalTodos > 0) {
                        s.tr(
                            "当日待办 (${summary.completedTodos}/${summary.totalTodos})",
                            "Day Todos (${summary.completedTodos}/${summary.totalTodos})"
                        )
                    } else {
                        s.tr("当日待办 (0)", "Day Todos (0)")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = s.tr("+ 详细新建", "+ New Todo"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onNewDetailedTodo)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                Text(
                    text = s.tr("全部待办", "All Todos"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenTodoTab)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        item(key = "detail_inline_quick_add") {
            InlineDayTodoQuickAddCard(
                title = quickTodoTitle,
                onTitleChange = onQuickTodoTitleChange,
                selectedDay = state.selectedDate,
                effectiveDate = quickTodoDate,
                hasTime = quickTodoHasTime,
                hour = quickTodoHour,
                minute = quickTodoMinute,
                reminderOffsetMinutes = quickTodoReminderOffset,
                recurrence = quickTodoRecurrence,
                priority = quickTodoPriority,
                use24HourClock = state.use24HourClock,
                onCyclePriority = onCycleQuickPriority,
                onOpenSchedulePicker = onOpenQuickSchedulePicker,
                onClearOptions = onClearQuickOptions,
                onSubmit = onSubmitQuickTodo
            )
        }

        if (state.selectedDayTodos.isEmpty()) {
            item(key = "detail_empty_todos") {
                DayDetailEmptyActionCard(
                    icon = Icons.Default.TaskAlt,
                    title = s.tr("当日暂无待办事项", "No todos due on this day"),
                    subtitle = s.tr("可在上方快速添加，或点击打开完整待办编辑", "Quick-add above, or tap to create a detailed todo"),
                    onClick = onNewDetailedTodo,
                    modifier = Modifier.animateItem()
                )
            }
        } else {
            items(
                items = state.selectedDayTodos,
                key = { "detail_todo_${it.id}" }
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

        // Section 3: Optional Day Notes & AI Chats
        if (state.showNotesOverlay) {
            item(key = "detail_sec_notes") {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = s.tr(
                        "当日记录 (${state.selectedDayNotes.size})",
                        "Memos & AI Chats (${state.selectedDayNotes.size})"
                    )
                )
            }
            if (state.selectedDayNotes.isEmpty()) {
                item(key = "detail_empty_notes") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = state.selectedDayNotes,
                    key = { "detail_note_${it.id}" }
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

@Composable
private fun InlineDayTodoQuickAddCard(
    title: String,
    onTitleChange: (String) -> Unit,
    selectedDay: LocalDate,
    effectiveDate: LocalDate,
    hasTime: Boolean,
    hour: Int,
    minute: Int,
    reminderOffsetMinutes: Int?,
    recurrence: RecurrenceRule?,
    priority: TodoPriority,
    use24HourClock: Boolean,
    onCyclePriority: () -> Unit,
    onOpenSchedulePicker: () -> Unit,
    onClearOptions: () -> Unit,
    onSubmit: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight

    val hasCustomOptions = effectiveDate != selectedDay ||
        hasTime ||
        reminderOffsetMinutes != null ||
        recurrence != null ||
        priority != TodoPriority.NONE

    val schedulePillLabel = remember(
        selectedDay,
        effectiveDate,
        hasTime,
        hour,
        minute,
        reminderOffsetMinutes,
        recurrence,
        use24HourClock,
        s.isEn
    ) {
        val parts = mutableListOf<String>()
        if (effectiveDate != selectedDay) {
            parts.add(formatShortDateWithRelative(effectiveDate, s))
        }
        if (hasTime) {
            parts.add(formatClockTime(hour, minute, use24HourClock))
        }
        if (reminderOffsetMinutes != null) {
            parts.add(formatReminderOffsetLabel(reminderOffsetMinutes, s))
        }
        if (recurrence != null) {
            parts.add(formatRecurrenceLabel(recurrence, s))
        }
        if (parts.isEmpty()) {
            s.tr("时间/提醒", "Time & Alert")
        } else {
            parts.joinToString(" · ")
        }
    }

    val priorityColor = when (priority) {
        TodoPriority.HIGH -> ext.holidayRed
        TodoPriority.MEDIUM -> ext.warning
        TodoPriority.LOW -> MaterialTheme.colorScheme.primary
        TodoPriority.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val priorityLabel = when (priority) {
        TodoPriority.HIGH -> s.tr("高优先级", "High")
        TodoPriority.MEDIUM -> s.tr("中优先级", "Medium")
        TodoPriority.LOW -> s.tr("低优先级", "Low")
        TodoPriority.NONE -> s.tr("优先级", "Priority")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = {
                        Text(
                            text = s.tr("为这一天快速添加一条待办…", "Quick add a todo for this day…"),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier.weight(1f)
                )

                val canAdd = title.isNotBlank()
                Surface(
                    onClick = onSubmit,
                    enabled = canAdd,
                    shape = RoundedCornerShape(12.dp),
                    color = if (canAdd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (canAdd) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = s.add,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val scheduleActive = effectiveDate != selectedDay || hasTime || reminderOffsetMinutes != null || recurrence != null
                Surface(
                    onClick = onOpenSchedulePicker,
                    shape = RoundedCornerShape(10.dp),
                    color = if (scheduleActive) hl.softBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = if (scheduleActive) BorderStroke(0.85.dp, hl.border.copy(alpha = 0.55f)) else null,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (scheduleActive) hl.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = schedulePillLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (scheduleActive) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (scheduleActive) hl.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val priorityActive = priority != TodoPriority.NONE
                Surface(
                    onClick = onCyclePriority,
                    shape = RoundedCornerShape(10.dp),
                    color = if (priorityActive) {
                        priorityColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    border = if (priorityActive) BorderStroke(0.85.dp, priorityColor.copy(alpha = 0.45f)) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = priorityColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = priorityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (priorityActive) FontWeight.SemiBold else FontWeight.Medium,
                            color = priorityColor
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (hasCustomOptions) {
                    IconButton(
                        onClick = onClearOptions,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = s.reset,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDetailEmptyActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Mode B: Full-Screen 24h Day Timeline (Pinch-to-Zoom 32..120 dp/hr)
// ---------------------------------------------------------------------------

@Composable
private fun DayDetailTimelineContent(
    state: CalendarUiState,
    sortedEvents: List<EventOccurrence>,
    hourHeightDp: Float,
    onHourHeightChange: (Float) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onTapEmptySlot: (Int) -> Unit,
    onSwitchToAgenda: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val hourDp = hourHeightDp.dp
    var isPinching by remember { mutableStateOf(false) }

    val allDayEvents = remember(sortedEvents) { sortedEvents.filter { it.event.isAllDay } }
    val timedEvents = remember(sortedEvents) { sortedEvents.filter { !it.event.isAllDay } }
    val timedTodos = remember(
        state.selectedDate,
        state.monthTodoMarkers,
        state.allTodos,
        state.showTimedTodosOnTimeline,
        state.precomputedStartDate,
        state.precomputedEndDate
    ) {
        resolveTimedTodosForDate(state, state.selectedDate, zone)
    }
    val untimedTodosCount = remember(state.selectedDayTodos) {
        state.selectedDayTodos.count { !it.hasDueTime }
    }
    val laidOut = remember(timedEvents, timedTodos, state.selectedDate) {
        layoutTimelineSlotsForDay(
            events = timedEvents,
            timedTodos = timedTodos,
            date = state.selectedDate,
            defaultTodoDurationMin = 35
        )
    }

    LaunchedEffect(state.selectedDate) {
        val earliestTimedHour = timedEvents
            .minOfOrNull { Instant.ofEpochMilli(it.startMillis).atZone(zone).hour }
        val targetHour = when {
            earliestTimedHour != null -> (earliestTimedHour - 1).coerceIn(0, 18).toFloat()
            state.selectedDate == today -> (LocalTime.now().hour - 1).coerceIn(6, 18).toFloat()
            else -> 7.5f
        }
        val targetPx = with(density) { (hourHeightDp.dp * targetHour).roundToPx() }
        scrollState.scrollTo(targetPx)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // All-day events + untimed todos banner
        if (allDayEvents.isNotEmpty() || untimedTodosCount > 0) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    allDayEvents.forEach { occ ->
                        val marker = CreaminiThemeTokens.colors.cardColors(occ.event.colorKey)
                        Surface(
                            onClick = { onEditEvent(occ.event) },
                            shape = RoundedCornerShape(10.dp),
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (untimedTodosCount > 0) {
                        Surface(
                            onClick = onSwitchToAgenda,
                            shape = RoundedCornerShape(10.dp),
                            color = hl.softBg,
                            border = BorderStroke(0.85.dp, hl.border.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TaskAlt,
                                    contentDescription = null,
                                    tint = hl.ink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = s.tr(
                                        "$untimedTodosCount 条全天待办 · 点此切回待办清单",
                                        "$untimedTodosCount untimed todos · Tap to view checklist"
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = hl.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // 24-hour Pinch-to-Zoom Scrollable Timeline Grid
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
                    .padding(bottom = 112.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    TimelineHourGutter(
                        hourHeightDp = hourDp,
                        use24HourClock = state.use24HourClock
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(hourDp * 24)
                    ) {
                        val colWidth = maxWidth

                        Column(modifier = Modifier.fillMaxSize()) {
                            for (hour in 0 until 24) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(hourDp)
                                        .clickable { onTapEmptySlot(hour) }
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

                        if (state.selectedDate == today) {
                            CurrentTimeLineIndicator(hourHeightDp = hourDp)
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
