package com.creamini.app.feature.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.Subtask
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoListGroup
import com.creamini.core.model.TodoPriority
import com.creamini.core.model.newUuid
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class TodoSmartView {
    TODAY,
    NEXT_7_DAYS,
    INBOX,
    ALL,
    COMPLETED,
    CUSTOM_LIST
}

data class TodoUiState(
    val activeView: TodoSmartView = TodoSmartView.TODAY,
    val selectedListId: String? = null,
    val customLists: List<TodoListGroup> = emptyList(),
    val activeTodos: List<TodoItem> = emptyList(),
    val completedTodos: List<TodoItem> = emptyList(),
    val showCompletedSection: Boolean = false,
    val use24HourClock: Boolean = true,
    val weekStartsOnMonday: Boolean = true,
    val customHolidayJson: String? = null
)

@HiltViewModel
class TodoViewModel @Inject constructor(
    private val todoRepo: TodoRepository,
    private val noteRepo: NoteRepository,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    private val activeView = MutableStateFlow(TodoSmartView.TODAY)
    private val selectedListId = MutableStateFlow<String?>(null)
    private val showCompletedSection = MutableStateFlow(false)

    private data class TodoFilterTuple(
        val activeView: TodoSmartView,
        val selectedListId: String?,
        val showCompletedSection: Boolean
    )

    val uiState: StateFlow<TodoUiState> = combine(
        todoRepo.observeTodos(),
        todoRepo.observeLists(),
        prefsRepo.preferencesFlow,
        combine(activeView, selectedListId, showCompletedSection) { v, id, show ->
            TodoFilterTuple(v, id, show)
        }
    ) { allTodos, lists, prefs, filter ->
        val zone = ZoneId.systemDefault()
        val endOfToday = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val endOf7Days = LocalDate.now().plusDays(8).atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val scoped = when (filter.activeView) {
            TodoSmartView.TODAY -> allTodos.filter { it.dueAtMillis != null && it.dueAtMillis!! <= endOfToday }
            TodoSmartView.NEXT_7_DAYS -> allTodos.filter { it.dueAtMillis != null && it.dueAtMillis!! <= endOf7Days }
            TodoSmartView.INBOX -> allTodos.filter { it.listId == null }
            TodoSmartView.ALL -> allTodos
            TodoSmartView.COMPLETED -> allTodos.filter { it.isCompleted }
            TodoSmartView.CUSTOM_LIST -> allTodos.filter { it.listId == filter.selectedListId }
        }

        val active = scoped.filter { !it.isCompleted }
        val completed = scoped.filter { it.isCompleted }.sortedByDescending { it.completedAtMillis ?: it.updatedAt }

        TodoUiState(
            activeView = filter.activeView,
            selectedListId = filter.selectedListId,
            customLists = lists,
            activeTodos = active,
            completedTodos = completed,
            showCompletedSection = filter.showCompletedSection || filter.activeView == TodoSmartView.COMPLETED,
            use24HourClock = prefs.use24HourClock,
            weekStartsOnMonday = prefs.weekStartsOnMonday,
            customHolidayJson = prefs.customHolidayJson
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodoUiState())

    fun selectSmartView(view: TodoSmartView, customListId: String? = null) {
        activeView.value = view
        selectedListId.value = customListId
    }

    fun toggleCompletedSection() {
        showCompletedSection.value = !showCompletedSection.value
    }

    fun createList(name: String, colorKey: CardColorKey) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { todoRepo.upsertList(TodoListGroup(name = clean, colorKey = colorKey)) }
    }

    fun deleteList(id: String) {
        viewModelScope.launch {
            todoRepo.deleteList(id)
            if (selectedListId.value == id) selectSmartView(TodoSmartView.ALL)
        }
    }

    fun quickAddTodo(
        title: String,
        notes: String = "",
        priority: TodoPriority = TodoPriority.NONE,
        dueAtMillis: Long? = null,
        hasDueTime: Boolean = false,
        reminderAtMillis: Long? = null,
        recurrence: RecurrenceRule? = null,
        listId: String? = selectedListId.value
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

    fun updateTodo(item: TodoItem) {
        viewModelScope.launch { todoRepo.upsertTodo(item) }
    }

    fun toggleCompleted(item: TodoItem) {
        viewModelScope.launch { todoRepo.toggleCompleted(item) }
    }

    fun snoozeToTomorrow(item: TodoItem) {
        val tomorrow9am = LocalDate.now().plusDays(1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        viewModelScope.launch { todoRepo.snoozeTodo(item, tomorrow9am) }
    }

    fun deleteTodo(id: String) {
        viewModelScope.launch { todoRepo.deleteTodo(id) }
    }

    fun addSubtask(todoId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { todoRepo.addSubtask(todoId, title) }
    }

    fun toggleSubtask(subtask: Subtask) {
        viewModelScope.launch { todoRepo.toggleSubtask(subtask) }
    }

    fun deleteSubtask(id: String) {
        viewModelScope.launch { todoRepo.deleteSubtask(id) }
    }

    fun moveTodoOrder(fromIndex: Int, toIndex: Int) {
        val current = uiState.value.activeTodos.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        viewModelScope.launch { todoRepo.reorderTodos(current.map { it.id }) }
    }

    fun upgradeTodoToMemo(item: TodoItem, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val blocks = mutableListOf<RichBlock>()
            if (item.notes.isNotBlank()) blocks.add(RichBlock.Paragraph(text = item.notes))
            item.subtasks.forEach { sub ->
                blocks.add(RichBlock.ChecklistItem(text = sub.title, checked = sub.isCompleted))
            }
            if (blocks.isEmpty()) blocks.add(RichBlock.Paragraph(text = ""))
            val note = noteRepo.saveNote(
                Note(
                    id = newUuid(),
                    type = NoteType.MEMO_RICH,
                    title = item.title,
                    contentRaw = RichDocConverter.encode(RichDocument(blocks = blocks))
                )
            )
            noteRepo.linkItems(LinkItemType.TODO, item.id, LinkItemType.MEMO, note.id)
            onCreated(note.id)
        }
    }

    fun linkTodoToNote(todoId: String, note: Note) {
        val targetType = if (note.type == NoteType.AI_CHAT) LinkItemType.AI_CHAT else LinkItemType.MEMO
        viewModelScope.launch { noteRepo.linkItems(LinkItemType.TODO, todoId, targetType, note.id) }
    }

    fun observeLinksForTodo(todoId: String) = noteRepo.observeLinksFor(LinkItemType.TODO, todoId)
}
