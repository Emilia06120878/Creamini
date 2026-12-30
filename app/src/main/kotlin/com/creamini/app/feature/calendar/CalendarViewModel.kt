package com.creamini.app.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.CalendarRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.lunar.RecurrenceCalculator
import com.creamini.core.model.CalendarEvent
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoPriority
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class CalendarViewMode {
    MONTH_WEEK_AGENDA,
    DAY_TIMELINE,
    WEEK_TIMELINE
}

data class EventOccurrence(
    val event: CalendarEvent,
    val startMillis: Long,
    val endMillis: Long
)

data class CalendarUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH_WEEK_AGENDA,
    val isWeekCollapsed: Boolean = false,
    val weekStartsOnMonday: Boolean = true,
    val use24HourClock: Boolean = true,
    val showNotesOverlay: Boolean = false,
    val showTimedTodosOnTimeline: Boolean = true,
    val customHolidayJson: String? = null,
    val monthEventMarkers: Map<LocalDate, List<CalendarEvent>> = emptyMap(),
    val monthTodoMarkers: Map<LocalDate, List<TodoItem>> = emptyMap(),
    val selectedDayEvents: List<EventOccurrence> = emptyList(),
    val selectedDayTodos: List<TodoItem> = emptyList(),
    val selectedDayNotes: List<Note> = emptyList(),
    val allEvents: List<CalendarEvent> = emptyList(),
    val allTodos: List<TodoItem> = emptyList()
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val calendarRepo: CalendarRepository,
    private val todoRepo: TodoRepository,
    private val noteRepo: NoteRepository,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val visibleMonth = MutableStateFlow(YearMonth.now())
    private val viewMode = MutableStateFlow(CalendarViewMode.MONTH_WEEK_AGENDA)
    private val isWeekCollapsed = MutableStateFlow(false)

    val uiState: StateFlow<CalendarUiState> = combine(
        calendarRepo.observeEvents(),
        todoRepo.observeTodos(),
        combine(noteRepo.observeMemos(), noteRepo.observeAiChats()) { m, a -> m + a },
        prefsRepo.preferencesFlow,
        combine(selectedDate, visibleMonth, viewMode, isWeekCollapsed) { d, ym, mode, collapsed ->
            CalNavTuple(d, ym, mode, collapsed)
        }
    ) { events, todos, allNotes, prefs, nav ->
        val zone = ZoneId.systemDefault()
        val monthStart = nav.visibleMonth.atDay(1).minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthEnd = nav.visibleMonth.atEndOfMonth().plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()

        val markers = mutableMapOf<LocalDate, MutableList<CalendarEvent>>()
        val todoMarkers = mutableMapOf<LocalDate, MutableList<TodoItem>>()
        val dayStart = nav.selectedDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = nav.selectedDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val dayOccurrences = mutableListOf<EventOccurrence>()

        for (ev in events) {
            val expanded = RecurrenceCalculator.expandOccurrencesInRange(
                ev.startAtMillis,
                ev.endAtMillis,
                ev.recurrence,
                monthStart,
                monthEnd,
                zone
            )
            for ((s, e) in expanded) {
                var d = Instant.ofEpochMilli(s).atZone(zone).toLocalDate()
                val endLocal = Instant.ofEpochMilli((e - 1).coerceAtLeast(s)).atZone(zone).toLocalDate()
                while (!d.isAfter(endLocal)) {
                    markers.getOrPut(d) { mutableListOf() }.add(ev)
                    d = d.plusDays(1)
                }
                if (s <= dayEnd && e >= dayStart) {
                    dayOccurrences.add(EventOccurrence(ev, s, e))
                }
            }
        }

        for (todo in todos) {
            val due = todo.dueAtMillis ?: continue
            if (due in monthStart..monthEnd) {
                val dueDate = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
                todoMarkers.getOrPut(dueDate) { mutableListOf() }.add(todo)
            }
        }

        val dayTodos = todos.filter { todo ->
            val due = todo.dueAtMillis ?: return@filter false
            due in dayStart..dayEnd
        }.sortedWith(
            compareBy<TodoItem> { it.isCompleted }
                .thenBy { !it.hasDueTime }
                .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
        )

        val dayNotes = if (prefs.calendarShowNotesOverlay) {
            allNotes.filter { n -> (n.createdAt in dayStart..dayEnd) || (n.updatedAt in dayStart..dayEnd) }
        } else {
            emptyList()
        }

        CalendarUiState(
            selectedDate = nav.selectedDate,
            visibleMonth = nav.visibleMonth,
            viewMode = nav.viewMode,
            isWeekCollapsed = nav.isWeekCollapsed,
            weekStartsOnMonday = prefs.weekStartsOnMonday,
            use24HourClock = prefs.use24HourClock,
            showNotesOverlay = prefs.calendarShowNotesOverlay,
            showTimedTodosOnTimeline = prefs.calendarShowTimedTodosOnTimeline,
            customHolidayJson = prefs.customHolidayJson,
            monthEventMarkers = markers,
            monthTodoMarkers = todoMarkers,
            selectedDayEvents = dayOccurrences.sortedBy { it.startMillis },
            selectedDayTodos = dayTodos,
            selectedDayNotes = dayNotes,
            allEvents = events,
            allTodos = todos
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarUiState())

    private data class CalNavTuple(
        val selectedDate: LocalDate,
        val visibleMonth: YearMonth,
        val viewMode: CalendarViewMode,
        val isWeekCollapsed: Boolean
    )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        visibleMonth.value = YearMonth.from(date)
    }

    fun jumpToToday() = selectDate(LocalDate.now())

    fun shiftMonth(delta: Long) {
        val next = visibleMonth.value.plusMonths(delta)
        visibleMonth.value = next
        selectedDate.value = next.atDay(selectedDate.value.dayOfMonth.coerceAtMost(next.lengthOfMonth()))
    }

    fun shiftWeek(deltaWeeks: Long) {
        val next = selectedDate.value.plusWeeks(deltaWeeks)
        selectedDate.value = next
        visibleMonth.value = YearMonth.from(next)
    }

    fun setViewMode(mode: CalendarViewMode) { viewMode.value = mode }
    fun setWeekCollapsed(collapsed: Boolean) { isWeekCollapsed.value = collapsed }

    fun toggleNotesOverlay() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(calendarShowNotesOverlay = !it.calendarShowNotesOverlay) }
        }
    }

    fun saveEvent(event: CalendarEvent) {
        viewModelScope.launch { calendarRepo.upsertEvent(event) }
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch { calendarRepo.deleteEvent(id) }
    }

    fun toggleTodoCompleted(todo: TodoItem) {
        viewModelScope.launch { todoRepo.toggleCompleted(todo) }
    }

    fun updateTodo(todo: TodoItem) {
        viewModelScope.launch { todoRepo.upsertTodo(todo) }
    }

    fun quickAddTodo(
        title: String,
        notes: String = "",
        priority: TodoPriority = TodoPriority.NONE,
        dueAtMillis: Long? = null,
        hasDueTime: Boolean = false,
        reminderAtMillis: Long? = null,
        recurrence: RecurrenceRule? = null,
        listId: String? = null
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            todoRepo.upsertTodo(
                TodoItem(
                    listId = listId,
                    title = title.trim(),
                    notes = notes.trim(),
                    priority = priority,
                    dueAtMillis = dueAtMillis,
                    hasDueTime = hasDueTime,
                    reminderAtMillis = reminderAtMillis,
                    recurrence = recurrence
                )
            )
        }
    }

    fun deleteTodo(id: String) {
        viewModelScope.launch { todoRepo.deleteTodo(id) }
    }

    fun linkEventToNote(eventId: String, note: Note) {
        val targetType = if (note.type == NoteType.AI_CHAT) LinkItemType.AI_CHAT else LinkItemType.MEMO
        viewModelScope.launch { noteRepo.linkItems(LinkItemType.EVENT, eventId, targetType, note.id) }
    }

    fun observeLinksForEvent(eventId: String) = noteRepo.observeLinksFor(LinkItemType.EVENT, eventId)
}
