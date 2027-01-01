package com.creamini.app.feature.todo

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.creamini.app.feature.calendar.CreaminiRecurrencePreset
import com.creamini.app.feature.calendar.CreaminiSchedulePickerSheet
import com.creamini.app.feature.calendar.buildRecurrenceRule
import com.creamini.app.feature.calendar.computeDueAtMillis
import com.creamini.app.feature.calendar.computeReminderAtMillis
import com.creamini.app.feature.calendar.formatClockTime
import com.creamini.app.feature.calendar.formatRecurrenceLabel
import com.creamini.app.feature.calendar.formatReminderOffsetLabel
import com.creamini.app.feature.calendar.formatShortDateWithRelative
import com.creamini.app.feature.calendar.inferReminderOffsetMinutes
import com.creamini.core.designsystem.components.CardColorPickerRow
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiConfirmDialog
import com.creamini.core.designsystem.components.CreaminiEmptyState
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.Subtask
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoListGroup
import com.creamini.core.model.TodoPriority
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TodoScreen(
    viewModel: TodoViewModel,
    onOpenMemo: (String) -> Unit,
    triggerQuickAdd: Boolean = false,
    onConsumedQuickAdd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val s = CreaminiThemeTokens.strings
    val context = LocalContext.current

    var showQuickAdd by rememberSaveable { mutableStateOf(false) }
    var quickAddSession by remember { mutableIntStateOf(0) }
    var editingTodoId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateListDialog by rememberSaveable { mutableStateOf(false) }
    var listMenuTarget by remember { mutableStateOf<TodoListGroup?>(null) }
    var deleteListConfirm by remember { mutableStateOf<TodoListGroup?>(null) }
    var todoToDelete by remember { mutableStateOf<TodoItem?>(null) }
    var reorderMode by rememberSaveable { mutableStateOf(false) }
    var inlineQuickText by rememberSaveable { mutableStateOf("") }

    fun openQuickAdd() {
        quickAddSession++
        showQuickAdd = true
    }

    LaunchedEffect(triggerQuickAdd) {
        if (triggerQuickAdd) {
            openQuickAdd()
            onConsumedQuickAdd()
        }
    }

    val editingTodo = remember(editingTodoId, state.activeTodos, state.completedTodos) {
        val id = editingTodoId ?: return@remember null
        (state.activeTodos + state.completedTodos).firstOrNull { it.id == id }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Smart-view pill bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val smartViews = listOf(
                TodoSmartView.TODAY to s.today,
                TodoSmartView.NEXT_7_DAYS to s.tr("未来7天", "Next 7 Days"),
                TodoSmartView.INBOX to s.tr("收集箱", "Inbox"),
                TodoSmartView.ALL to s.all,
                TodoSmartView.COMPLETED to s.tr("已完成", "Completed")
            )
            smartViews.forEach { (view, label) ->
                FilterChip(
                    selected = state.activeView == view,
                    onClick = { viewModel.selectSmartView(view) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }

            if (state.customLists.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(22.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }

            state.customLists.forEach { list ->
                val selected = state.activeView == TodoSmartView.CUSTOM_LIST && state.selectedListId == list.id
                val dotColor = CreaminiThemeTokens.colors.cardColors(list.colorKey).strip
                Box {
                    SurfacePill(
                        selected = selected,
                        onClick = { viewModel.selectSmartView(TodoSmartView.CUSTOM_LIST, list.id) },
                        onLongClick = { listMenuTarget = list }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = list.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = listMenuTarget?.id == list.id,
                        onDismissRequest = { listMenuTarget = null }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    s.tr("删除清单「${list.name}」", "Delete list \"${list.name}\""),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                listMenuTarget = null
                                deleteListConfirm = list
                            }
                        )
                    }
                }
            }

            FilterChip(
                selected = false,
                onClick = { showCreateListDialog = true },
                label = { Text(s.tr("+ 清单", "+ List")) }
            )
        }

        // Header row: view title + highlighted count badge + reorder toggle + full add sheet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = todoViewTitle(state, s),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            HighlightedTextBadge(
                text = if (state.activeView == TodoSmartView.COMPLETED) {
                    s.tr("${state.completedTodos.size} 项已完成", "${state.completedTodos.size} done")
                } else {
                    s.tr("${state.activeTodos.size} 项未完成", "${state.activeTodos.size} active")
                }
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { reorderMode = !reorderMode }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = if (reorderMode) s.tr("完成排序", "Finish reordering") else s.tr("调整排序", "Reorder"),
                    tint = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { openQuickAdd() },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    s.tr("新建待办", "New Todo"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Inline quick-add bar
        if (state.activeView != TodoSmartView.COMPLETED) {
            OutlinedTextField(
                value = inlineQuickText,
                onValueChange = { inlineQuickText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = {
                    Text(
                        s.tr("快速添加待办，回车保存…", "Quick add a todo, press Enter…"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val text = inlineQuickText.trim()
                    if (text.isNotEmpty()) {
                        val defaultDue = defaultDueForView(state.activeView)
                        viewModel.quickAddTodo(title = text, dueAtMillis = defaultDue)
                        inlineQuickText = ""
                    }
                })
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp)
        ) {
            if (state.activeTodos.isEmpty()) {
                item(key = "active_empty") {
                    CreaminiEmptyState(
                        title = if (state.activeView == TodoSmartView.COMPLETED) {
                            s.tr("还没有已完成的待办", "No completed todos yet")
                        } else {
                            s.tr("当前视图暂无待办", "No todos in this view")
                        },
                        subtitle = if (state.activeView == TodoSmartView.COMPLETED) {
                            s.tr("完成的事项会整理到这里，带来满满成就感", "Completed tasks appear here to celebrate your progress")
                        } else {
                            s.tr(
                                "轻点上方输入框快速添加，或点击「新建待办」设置提醒、重复与清单",
                                "Type above to quick-add, or tap \"New Todo\" to set dates, reminders, and repeats"
                            )
                        },
                        icon = Icons.Default.TaskAlt,
                        actionLabel = if (state.activeView == TodoSmartView.COMPLETED) null else s.tr("新建待办", "New Todo"),
                        onActionClick = if (state.activeView == TodoSmartView.COMPLETED) null else ({ openQuickAdd() })
                    )
                }
            }

            itemsIndexed(
                items = state.activeTodos,
                key = { _, item -> item.id }
            ) { index, todo ->
                TodoSwipeableItem(
                    todo = todo,
                    use24HourClock = state.use24HourClock,
                    reorderMode = reorderMode,
                    canMoveUp = index > 0,
                    canMoveDown = index < state.activeTodos.lastIndex,
                    onMoveUp = { viewModel.moveTodoOrder(index, index - 1) },
                    onMoveDown = { viewModel.moveTodoOrder(index, index + 1) },
                    onToggle = { viewModel.toggleCompleted(todo) },
                    onOpenEdit = { editingTodoId = todo.id },
                    onDeleteRequest = { todoToDelete = todo },
                    onSnooze = {
                        viewModel.snoozeToTomorrow(todo)
                        val snoozeTime = formatClockTime(9, 0, state.use24HourClock)
                        Toast.makeText(
                            context,
                            s.tr("已推迟到明天 $snoozeTime", "Snoozed to tomorrow $snoozeTime"),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colorKey = colorKeyForTodo(todo, state.customLists),
                    modifier = Modifier.animateItem(
                        fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    )
                )
            }

            if (state.completedTodos.isNotEmpty() || state.showCompletedSection) {
                item(key = "completed_header") {
                    val expanded = state.showCompletedSection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.toggleCompletedSection() }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = s.tr("已完成 (${state.completedTodos.size})", "Completed (${state.completedTodos.size})"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.showCompletedSection) {
                    itemsIndexed(
                        items = state.completedTodos,
                        key = { _, item -> "completed_${item.id}" }
                    ) { _, todo ->
                        CreaminiCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                ),
                            showAccentStrip = false,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            onClick = { editingTodoId = todo.id }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TodoCircularCheckbox(
                                    checked = true,
                                    onToggle = { viewModel.toggleCompleted(todo) }
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = todo.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = TextDecoration.LineThrough,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { todoToDelete = todo },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = s.tr("删除已完成待办", "Delete completed todo"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickAdd) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val initialDue = defaultDueForView(state.activeView)
        val initialListId = when (state.activeView) {
            TodoSmartView.INBOX -> null
            TodoSmartView.CUSTOM_LIST -> state.selectedListId
            else -> state.selectedListId
        }
        ModalBottomSheet(
            onDismissRequest = { showQuickAdd = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            key(quickAddSession) {
                val form = remember {
                    TodoFormState(
                        initialTitle = "",
                        initialNotes = "",
                        initialPriority = TodoPriority.NONE,
                        initialDueAt = initialDue,
                        initialHasDueTime = false,
                        initialReminderAt = null,
                        initialRecurrence = null,
                        initialListId = initialListId
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp)
                ) {
                    Text(
                        s.tr("新建待办", "New Todo"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(14.dp))
                    TodoFormFields(
                        form = form,
                        customLists = state.customLists,
                        use24HourClock = state.use24HourClock,
                        weekStartsOnMonday = state.weekStartsOnMonday,
                        customHolidayJson = state.customHolidayJson
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            viewModel.quickAddTodo(
                                title = form.title,
                                notes = form.notes,
                                priority = form.priority,
                                dueAtMillis = form.dueAt,
                                hasDueTime = if (form.dueAt == null) false else form.hasDueTime,
                                reminderAtMillis = if (form.dueAt == null) null else form.reminderAt,
                                recurrence = form.recurrence,
                                listId = form.listId
                            )
                            showQuickAdd = false
                        },
                        enabled = form.title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.tr("添加待办", "Add Todo"), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    val currentEditing = editingTodo
    if (currentEditing != null && editingTodoId != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingTodoId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            TodoEditSheetContent(
                todo = currentEditing,
                customLists = state.customLists,
                use24HourClock = state.use24HourClock,
                weekStartsOnMonday = state.weekStartsOnMonday,
                customHolidayJson = state.customHolidayJson,
                onSave = { updated ->
                    viewModel.updateTodo(updated)
                    editingTodoId = null
                },
                onToggleSubtask = { viewModel.toggleSubtask(it) },
                onAddSubtask = { title -> viewModel.addSubtask(currentEditing.id, title) },
                onDeleteSubtask = { viewModel.deleteSubtask(it) },
                onUpgradeToMemo = {
                    viewModel.upgradeTodoToMemo(currentEditing) { noteId ->
                        editingTodoId = null
                        onOpenMemo(noteId)
                    }
                },
                onDelete = {
                    viewModel.deleteTodo(currentEditing.id)
                    editingTodoId = null
                },
                onDismiss = { editingTodoId = null }
            )
        }
    }

    if (showCreateListDialog) {
        var listName by remember { mutableStateOf("") }
        var listColor by remember { mutableStateOf(CardColorKey.DEFAULT) }
        AlertDialog(
            onDismissRequest = { showCreateListDialog = false },
            title = { Text(s.tr("新建清单", "New List"), fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = listName,
                        onValueChange = { listName = it },
                        label = { Text(s.tr("清单名称", "List Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        s.tr("清单颜色", "List Color"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    CardColorPickerRow(selectedKey = listColor, onColorSelected = { listColor = it })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createList(listName, listColor)
                        showCreateListDialog = false
                    },
                    enabled = listName.isNotBlank()
                ) { Text(s.create) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateListDialog = false }) { Text(s.cancel) }
            }
        )
    }

    deleteListConfirm?.let { target ->
        CreaminiConfirmDialog(
            title = s.tr("删除清单「${target.name}」？", "Delete list \"${target.name}\"?"),
            message = s.tr(
                "清单将被删除，其中的待办事项不会被删除，会保留在全部/收集箱视图中。",
                "The list will be removed. Todos inside it will be kept in All / Inbox."
            ),
            confirmText = s.tr("删除清单", "Delete List"),
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.deleteList(target.id)
                deleteListConfirm = null
            },
            onDismiss = { deleteListConfirm = null }
        )
    }

    todoToDelete?.let { target ->
        CreaminiConfirmDialog(
            title = s.tr("删除这条待办？", "Delete this todo?"),
            message = s.tr("「${target.title}」将被移除，无法撤销。", "\"${target.title}\" will be permanently removed."),
            confirmText = s.delete,
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.deleteTodo(target.id)
                todoToDelete = null
            },
            onDismiss = { todoToDelete = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SurfacePill(
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val borderColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = { content() }
    )
}

private fun todoViewTitle(state: TodoUiState, s: CreaminiStrings): String = when (state.activeView) {
    TodoSmartView.TODAY -> s.today
    TodoSmartView.NEXT_7_DAYS -> s.tr("未来7天", "Next 7 Days")
    TodoSmartView.INBOX -> s.tr("收集箱", "Inbox")
    TodoSmartView.ALL -> s.all
    TodoSmartView.COMPLETED -> s.tr("已完成", "Completed")
    TodoSmartView.CUSTOM_LIST -> state.customLists.firstOrNull { it.id == state.selectedListId }?.name
        ?: s.tr("清单", "List")
}

private fun defaultDueForView(view: TodoSmartView): Long? = when (view) {
    TodoSmartView.TODAY -> LocalDate.now().atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    TodoSmartView.NEXT_7_DAYS -> LocalDate.now().plusDays(1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    else -> null
}

private fun colorKeyForTodo(todo: TodoItem, lists: List<TodoListGroup>): CardColorKey =
    lists.firstOrNull { it.id == todo.listId }?.colorKey ?: CardColorKey.DEFAULT

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoSwipeableItem(
    todo: TodoItem,
    use24HourClock: Boolean,
    reorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: () -> Unit,
    onOpenEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onSnooze: () -> Unit,
    colorKey: CardColorKey,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    if (reorderMode) {
        CreaminiCard(
            modifier = modifier.fillMaxWidth(),
            colorKey = colorKey,
            showAccentStrip = false,
            containerColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TodoCircularCheckbox(checked = todo.isCompleted, onToggle = onToggle)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = todo.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = s.tr("上移", "Move up"))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = s.tr("下移", "Move down"))
                }
            }
        }
        return
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSnooze()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDeleteRequest()
                    false
                }
                SwipeToDismissBoxValue.Settled -> true
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = { TodoSwipeBackground(dismissState) },
        modifier = modifier.fillMaxWidth()
    ) {
        TodoRowCard(
            todo = todo,
            use24HourClock = use24HourClock,
            colorKey = colorKey,
            onToggle = onToggle,
            onClick = onOpenEdit
        )
    }
}

@Composable
private fun TodoSwipeBackground(state: SwipeToDismissBoxState) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val direction = state.dismissDirection
    val (bg, fg, label, icon) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Quad(
            hl.accentContainer,
            hl.onAccentContainer,
            s.tr("推迟到明天", "Snooze to tomorrow"),
            Icons.Default.Schedule
        )

        SwipeToDismissBoxValue.EndToStart -> Quad(
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.onError,
            s.delete,
            Icons.Default.Delete
        )

        SwipeToDismissBoxValue.Settled -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "",
            Icons.Default.Schedule
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(horizontal = 20.dp),
        contentAlignment = if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        if (label.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Text(label, color = fg, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                } else {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = fg, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodoRowCard(
    todo: TodoItem,
    use24HourClock: Boolean,
    colorKey: CardColorKey,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight
    val priorityColor = when (todo.priority) {
        TodoPriority.HIGH -> MaterialTheme.colorScheme.error
        TodoPriority.MEDIUM -> ext.warning
        TodoPriority.LOW -> Color(0xFF5B87B0)
        TodoPriority.NONE -> Color.Transparent
    }
    val doneCount = todo.subtasks.count { it.isCompleted }

    CreaminiCard(
        modifier = Modifier.fillMaxWidth(),
        colorKey = colorKey,
        showAccentStrip = colorKey != CardColorKey.DEFAULT,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.padding(top = 2.dp)) {
                TodoCircularCheckbox(checked = todo.isCompleted, onToggle = onToggle)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = todo.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (todo.priority == TodoPriority.HIGH) {
                        Spacer(Modifier.width(8.dp))
                        HighlightedTextBadge(text = s.tr("高优", "High"))
                    } else if (todo.priority != TodoPriority.NONE) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                    }
                }

                if (todo.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = todo.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val hasBadges = todo.dueAtMillis != null || todo.recurrence != null ||
                    todo.subtasks.isNotEmpty() || todo.reminderAtMillis != null
                if (hasBadges) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val overdue = isTodoOverdue(todo)
                        todo.dueAtMillis?.let { dueMillis ->
                            DueBadge(
                                millis = dueMillis,
                                hasTime = todo.hasDueTime,
                                overdue = overdue,
                                use24HourClock = use24HourClock
                            )
                        }
                        if (todo.reminderAtMillis != null) {
                            SmallTagBadge(
                                text = s.tr("提醒", "Alert"),
                                bg = hl.softBg,
                                fg = hl.ink,
                                icon = {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = s.tr("已设置提醒", "Reminder set"),
                                        tint = hl.ink,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            )
                        }
                        todo.recurrence?.let { rule ->
                            SmallTagBadge(
                                text = formatRecurrenceLabel(rule, s),
                                bg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                fg = MaterialTheme.colorScheme.onSecondaryContainer,
                                icon = {
                                    Icon(
                                        Icons.Default.Repeat,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            )
                        }
                        if (todo.subtasks.isNotEmpty()) {
                            SmallTagBadge(
                                text = "$doneCount/${todo.subtasks.size}",
                                bg = MaterialTheme.colorScheme.surfaceVariant,
                                fg = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoCircularCheckbox(
    checked: Boolean,
    onToggle: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val haptic = LocalHapticFeedback.current
    val bg by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "checkboxBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(180),
        label = "checkboxBorder"
    )
    // Subtle spring bounce on the check circle when todo.isCompleted toggles.
    val circleScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.86f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "checkCircleBounce"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.55f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "checkMarkBounce"
    )

    Box(
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = circleScale
                scaleY = circleScale
            }
            .clip(CircleShape)
            .background(bg)
            .border(1.8.dp, borderColor, CircleShape)
            .semantics { role = Role.Checkbox }
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = s.tr("标记未完成", "Mark incomplete"),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer(scaleX = checkScale, scaleY = checkScale)
            )
        }
    }
}

@Composable
private fun DueBadge(
    millis: Long,
    hasTime: Boolean,
    overdue: Boolean,
    use24HourClock: Boolean
) {
    val s = CreaminiThemeTokens.strings
    SmallTagBadge(
        text = formatDueLabel(millis, hasTime, use24HourClock, s),
        bg = if (overdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
        fg = if (overdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SmallTagBadge(
    text: String,
    bg: Color,
    fg: Color,
    icon: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(3.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

private fun isTodoOverdue(todo: TodoItem): Boolean {
    val due = todo.dueAtMillis ?: return false
    if (todo.isCompleted) return false
    val now = System.currentTimeMillis()
    return if (todo.hasDueTime) {
        due < now
    } else {
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        due < startOfToday
    }
}

private fun formatDueLabel(
    millis: Long,
    hasTime: Boolean,
    use24HourClock: Boolean,
    s: CreaminiStrings
): String {
    val zone = ZoneId.systemDefault()
    val zdt = Instant.ofEpochMilli(millis).atZone(zone)
    val dayLabel = formatShortDateWithRelative(zdt.toLocalDate(), s)
    return if (hasTime) {
        "$dayLabel ${formatClockTime(zdt.hour, zdt.minute, use24HourClock)}"
    } else {
        dayLabel
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodoFormFields(
    form: TodoFormState,
    customLists: List<TodoListGroup>,
    use24HourClock: Boolean,
    weekStartsOnMonday: Boolean,
    customHolidayJson: String?
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    var showSchedulePicker by remember { mutableStateOf(false) }

    val scheduleSummary = remember(form.dueAt, form.hasDueTime, use24HourClock, s.isEn) {
        val due = form.dueAt
        if (due == null) {
            s.tr("点击选择日期与时间", "Tap to pick date & time")
        } else {
            formatDueLabel(due, form.hasDueTime, use24HourClock, s)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = form.title,
            onValueChange = { form.title = it },
            label = { Text(s.tr("标题", "Title")) },
            placeholder = { Text(s.tr("要做什么？", "What needs to be done?")) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = form.notes,
            onValueChange = { form.notes = it },
            label = { Text(s.tr("备注", "Notes")) },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        FormSectionLabel(s.tr("优先级", "Priority"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                TodoPriority.NONE to s.tr("无优先级", "None"),
                TodoPriority.LOW to s.tr("低", "Low"),
                TodoPriority.MEDIUM to s.tr("中", "Medium"),
                TodoPriority.HIGH to s.tr("高", "High")
            ).forEach { (p, label) ->
                FilterChip(selected = form.priority == p, onClick = { form.priority = p }, label = { Text(label) })
            }
        }

        FormSectionLabel(s.tr("日期、时间、提醒与重复", "Schedule, Reminder & Repeat"))
        // Quick one-tap date presets
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val today = LocalDate.now()
            val tomorrow = today.plusDays(1)
            val nextMon = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            DuePresetChip(s.today, isSameDay(form.dueAt, today)) { form.setDate(today) }
            DuePresetChip(s.tomorrow, isSameDay(form.dueAt, tomorrow)) { form.setDate(tomorrow) }
            DuePresetChip(s.tr("下周一", "Next Mon"), isSameDay(form.dueAt, nextMon)) { form.setDate(nextMon) }
            FilterChip(
                selected = false,
                onClick = { showSchedulePicker = true },
                label = { Text(s.tr("月历设置…", "Calendar…")) },
                leadingIcon = {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                }
            )
            if (form.dueAt != null) {
                TextButton(
                    onClick = { form.clearSchedule() },
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) { Text(s.tr("清除", "Clear")) }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Unified Schedule Summary Card (opens CreaminiSchedulePickerSheet with embedded Mini Lunar Calendar)
        Surface(
            onClick = { showSchedulePicker = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
            border = BorderStroke(
                width = 1.dp,
                color = if (form.dueAt != null) hl.border.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.tr("日程安排", "Schedule"),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (form.dueAt != null) {
                        HighlightedTextBadge(text = scheduleSummary)
                    } else {
                        Text(
                            text = scheduleSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = if (form.reminderOffsetMinutes != null) hl.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatReminderOffsetLabel(form.reminderOffsetMinutes, s),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (form.reminderOffsetMinutes != null) hl.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (form.reminderOffsetMinutes != null) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = null,
                            tint = if (form.recurrence != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatRecurrenceLabel(form.recurrence, s),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (form.recurrence != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (form.recurrence != null) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        FormSectionLabel(s.tr("所属清单", "List"))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = form.listId == null,
                onClick = { form.listId = null },
                label = { Text(s.tr("收集箱", "Inbox")) }
            )
            customLists.forEach { list ->
                FilterChip(
                    selected = form.listId == list.id,
                    onClick = { form.listId = list.id },
                    label = { Text(list.name) }
                )
            }
        }
    }

    if (showSchedulePicker) {
        val zone = ZoneId.systemDefault()
        val currentZdt = form.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone) }
        CreaminiSchedulePickerSheet(
            title = s.tr("设置待办日程", "Schedule Todo"),
            initialDate = currentZdt?.toLocalDate(),
            initialHasTime = form.hasDueTime,
            initialHour = if (form.hasDueTime && currentZdt != null) currentZdt.hour else 9,
            initialMinute = if (form.hasDueTime && currentZdt != null) currentZdt.minute else 0,
            initialReminderOffsetMinutes = form.reminderOffsetMinutes,
            initialRecurrence = form.recurrence,
            weekStartsOnMonday = weekStartsOnMonday,
            use24HourClock = use24HourClock,
            customHolidayJson = customHolidayJson,
            onDismiss = { showSchedulePicker = false },
            onConfirm = { result ->
                form.dueAt = result.dueAtMillis
                form.hasDueTime = result.hasTime
                form.reminderOffsetMinutes = result.reminderOffsetMinutes
                form.reminderAt = result.reminderAtMillis
                form.recurrence = result.recurrence
                showSchedulePicker = false
            }
        )
    }
}

@Composable
private fun DuePresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val hl = CreaminiThemeTokens.colors.activeHighlight
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = hl.softBg,
            selectedLabelColor = hl.ink
        )
    )
}

@Composable
private fun FormSectionLabel(text: String) {
    Spacer(Modifier.height(14.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodoEditSheetContent(
    todo: TodoItem,
    customLists: List<TodoListGroup>,
    use24HourClock: Boolean,
    weekStartsOnMonday: Boolean,
    customHolidayJson: String?,
    onSave: (TodoItem) -> Unit,
    onToggleSubtask: (Subtask) -> Unit,
    onAddSubtask: (String) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onUpgradeToMemo: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val form = remember(todo.id) {
        TodoFormState(
            initialTitle = todo.title,
            initialNotes = todo.notes,
            initialPriority = todo.priority,
            initialDueAt = todo.dueAtMillis,
            initialHasDueTime = todo.hasDueTime,
            initialReminderAt = todo.reminderAtMillis,
            initialRecurrence = todo.recurrence,
            initialListId = todo.listId
        )
    }
    var newSubtask by remember(todo.id) { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.tr("编辑待办", "Edit Todo"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { confirmDelete = true }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(8.dp))
            TodoFormFields(
                form = form,
                customLists = customLists,
                use24HourClock = use24HourClock,
                weekStartsOnMonday = weekStartsOnMonday,
                customHolidayJson = customHolidayJson
            )
        }

        item(key = "subtasks_header") {
            Spacer(Modifier.height(16.dp))
            Text(
                text = s.tr(
                    "子任务 (${todo.subtasks.count { it.isCompleted }}/${todo.subtasks.size})",
                    "Subtasks (${todo.subtasks.count { it.isCompleted }}/${todo.subtasks.size})"
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
        }

        itemsIndexed(items = todo.subtasks.sortedBy { it.sortOrder }, key = { _, sub -> sub.id }) { _, sub ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = sub.isCompleted,
                    onCheckedChange = { onToggleSubtask(sub) },
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = sub.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (sub.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDeleteSubtask(sub.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = s.tr("删除子任务", "Delete subtask"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        item(key = "add_subtask") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newSubtask,
                    onValueChange = { newSubtask = it },
                    placeholder = {
                        Text(
                            s.tr("添加子任务…", "Add a subtask…"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newSubtask.isNotBlank()) {
                            onAddSubtask(newSubtask)
                            newSubtask = ""
                        }
                    }),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (newSubtask.isNotBlank()) {
                            onAddSubtask(newSubtask)
                            newSubtask = ""
                        }
                    },
                    enabled = newSubtask.isNotBlank()
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = s.tr("添加子任务", "Add subtask"),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onUpgradeToMemo,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.tr("转为备忘录", "Convert to Memo"))
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    onSave(
                        todo.copy(
                            title = form.title.trim(),
                            notes = form.notes.trim(),
                            priority = form.priority,
                            dueAtMillis = form.dueAt,
                            hasDueTime = if (form.dueAt == null) false else form.hasDueTime,
                            reminderAtMillis = form.reminderAt,
                            recurrence = form.recurrence,
                            listId = form.listId
                        )
                    )
                },
                enabled = form.title.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.tr("保存修改", "Save Changes"), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (confirmDelete) {
        CreaminiConfirmDialog(
            title = s.tr("删除这条待办？", "Delete this todo?"),
            message = s.tr("「${todo.title}」将被移除。", "\"${todo.title}\" will be permanently removed."),
            isDestructive = true,
            confirmText = s.delete,
            dismissText = s.cancel,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

private class TodoFormState(
    initialTitle: String,
    initialNotes: String,
    initialPriority: TodoPriority,
    initialDueAt: Long?,
    initialHasDueTime: Boolean,
    initialReminderAt: Long?,
    initialRecurrence: RecurrenceRule?,
    initialListId: String?
) {
    var title by mutableStateOf(initialTitle)
    var notes by mutableStateOf(initialNotes)
    var priority by mutableStateOf(initialPriority)
    var dueAt by mutableStateOf(initialDueAt)
    var hasDueTime by mutableStateOf(initialHasDueTime)
    var reminderOffsetMinutes by mutableStateOf(
        inferReminderOffsetMinutes(initialDueAt, initialHasDueTime, initialReminderAt)
    )
    var reminderAt by mutableStateOf(initialReminderAt)
    var recurrence by mutableStateOf(initialRecurrence)
    var listId by mutableStateOf(initialListId)

    fun setDate(date: LocalDate) {
        val zone = ZoneId.systemDefault()
        val existingTime = if (hasDueTime && dueAt != null) {
            Instant.ofEpochMilli(dueAt!!).atZone(zone).toLocalTime()
        } else {
            null
        }
        val h = existingTime?.hour ?: 9
        val m = existingTime?.minute ?: 0
        dueAt = computeDueAtMillis(date, hasDueTime, h, m, zone)
        reminderAt = computeReminderAtMillis(date, hasDueTime, h, m, reminderOffsetMinutes, zone)
        val currentRec = recurrence
        if (currentRec != null && currentRec.isLunar) {
            recurrence = buildRecurrenceRule(CreaminiRecurrencePreset.LUNAR_YEARLY, date)
        }
    }

    fun clearSchedule() {
        dueAt = null
        hasDueTime = false
        reminderOffsetMinutes = null
        reminderAt = null
        recurrence = null
    }
}

private fun isSameDay(millis: Long?, date: LocalDate): Boolean {
    if (millis == null) return false
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate() == date
}
