package com.creamini.app.feature.memo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiConfirmDialog
import com.creamini.core.designsystem.components.CreaminiEmptyState
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.SectionHeader
import com.creamini.core.designsystem.components.TagChip
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.Folder
import com.creamini.core.model.Note
import com.creamini.core.model.NoteLayoutMode
import com.creamini.core.model.NoteSortOrder
import com.creamini.core.model.NoteTemplate
import com.creamini.core.model.NoteType
import com.creamini.core.model.Tag
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun MemoListScreen(
    viewModel: MemoViewModel,
    onOpenMemo: (String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val activeHl = CreaminiThemeTokens.colors.activeHighlight
    val state by viewModel.listState.collectAsState()
    val scope = rememberCoroutineScope()

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showBatchTagDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val inSelectionMode = state.selectedIds.isNotEmpty()
    val selectedNotes = remember(state.memos, state.selectedIds) {
        state.memos.filter { it.id in state.selectedIds }
    }
    val allSelectedPinned = selectedNotes.isNotEmpty() && selectedNotes.all { it.isPinned }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Multi-select contextual batch action bar
        AnimatedVisibility(visible = inSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Default.Close, contentDescription = s.tr("取消选择", "Clear selection"))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        HighlightedTextBadge(
                            text = s.tr("已选 ${state.selectedIds.size} 项", "${state.selectedIds.size} selected")
                        )
                    }
                    IconButton(onClick = { viewModel.batchPin(!allSelectedPinned) }) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = if (allSelectedPinned) s.tr("取消置顶", "Unpin") else s.tr("置顶", "Pin")
                        )
                    }
                    IconButton(onClick = { showMoveFolderDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = s.tr("移动到文件夹", "Move to folder"))
                    }
                    IconButton(onClick = { showBatchTagDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.Label, contentDescription = s.tr("添加标签", "Add tag"))
                    }
                    IconButton(onClick = { viewModel.batchArchive(true) }) {
                        Icon(Icons.Default.Archive, contentDescription = s.tr("归档", "Archive"))
                    }
                    IconButton(onClick = { viewModel.batchMoveToPrivate() }) {
                        Icon(Icons.Default.Lock, contentDescription = s.tr("移入私密空间", "Move to Private Vault"))
                    }
                    IconButton(onClick = { showBatchDeleteConfirm = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Crash draft recovery banner with active highlight accent
        AnimatedVisibility(visible = state.hasCrashDraft) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .background(activeHl.softBg, RoundedCornerShape(14.dp))
                    .border(BorderStroke(1.dp, activeHl.border.copy(alpha = 0.5f)), RoundedCornerShape(14.dp))
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = activeHl.ink,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.tr("检测到未保存草稿，是否恢复？", "Unsaved draft detected. Restore it?"),
                        style = MaterialTheme.typography.bodySmall,
                        color = activeHl.ink,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = s.tr("立即恢复草稿", "Restore Draft Now"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = activeHl.ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                scope.launch {
                                    val restored = viewModel.recoverCrashDraft()
                                    if (restored != null) onOpenMemo(restored.id)
                                }
                            }
                            .padding(vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = { viewModel.dismissCrashDraft() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = s.close,
                        tint = activeHl.ink.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Horizontal filter row: Folders + Starred + Tags
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.selectedFolderId == null && !state.onlyStarred && state.selectedTagId == null,
                onClick = {
                    viewModel.selectFolder(null)
                    viewModel.selectTag(null)
                    if (state.onlyStarred) viewModel.toggleStarredFilter()
                },
                label = { Text(s.all) }
            )

            FilterChip(
                selected = state.onlyStarred,
                onClick = { viewModel.toggleStarredFilter() },
                label = { Text(s.tr("星标", "Starred")) },
                leadingIcon = {
                    Icon(
                        imageVector = if (state.onlyStarred) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            state.folders.forEach { folder ->
                val selected = state.selectedFolderId == folder.id
                FilterChip(
                    selected = selected,
                    onClick = {
                        viewModel.selectFolder(if (selected) null else folder.id)
                    },
                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = s.tr("删除文件夹", "Delete folder"),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { folderToDelete = folder }
                            )
                        }
                    } else null
                )
            }

            AssistChip(
                onClick = { showNewFolderDialog = true },
                label = { Text(s.tr("+ 新建文件夹", "+ New Folder")) },
                leadingIcon = {
                    Icon(
                        Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            if (state.tags.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .height(20.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                state.tags.forEach { tag ->
                    val selected = state.selectedTagId == tag.id
                    TagChip(
                        tag = tag.name,
                        selected = selected,
                        onClick = { viewModel.selectTag(if (selected) null else tag.id) }
                    )
                }
            }
        }

        // View controls row: count pill, sort dropdown, grid/list toggle, templates/archive/trash menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                HighlightedTextBadge(
                    text = s.tr(
                        "${state.memos.size} 篇备忘",
                        "${state.memos.size} ${if (state.memos.size == 1) "memo" else "memos"}"
                    )
                )
            }

            Box {
                TextButton(
                    onClick = { showSortMenu = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Sort,
                        contentDescription = s.tr("排序", "Sort"),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = sortOrderLabel(state.sortOrder, s),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    NoteSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(sortOrderLabel(order, s)) },
                            trailingIcon = {
                                if (state.sortOrder == order) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                viewModel.setSortOrder(order)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = { viewModel.toggleLayoutMode() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (state.layoutMode == NoteLayoutMode.STAGGERED_GRID) {
                        Icons.AutoMirrored.Filled.ViewList
                    } else {
                        Icons.Default.GridView
                    },
                    contentDescription = s.tr("切换视图", "Toggle layout"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showMoreMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = s.tr("更多", "More"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(s.tr("从模板新建", "New from Template")) },
                        leadingIcon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onOpenTemplates()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(s.tr("归档箱 (${state.archivedNotes.size})", "Archive (${state.archivedNotes.size})")) },
                        leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onOpenArchive()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(s.tr("回收站 (${state.trashNotes.size})", "Trash (${state.trashNotes.size})")) },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onOpenTrash()
                        }
                    )
                }
            }
        }

        // Memo feed
        if (state.memos.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val hasFilter = state.selectedFolderId != null || state.selectedTagId != null || state.onlyStarred
                CreaminiEmptyState(
                    title = if (hasFilter) {
                        s.tr("当前筛选下暂无备忘", "No Memos Match Filters")
                    } else {
                        s.tr("还没有备忘录", "No Memos Yet")
                    },
                    subtitle = if (hasFilter) {
                        s.tr("试试切换文件夹、取消标签或星标筛选", "Try switching folders or clearing tag and star filters.")
                    } else {
                        s.tr("点击右下角新建笔记，或使用模板快速开始记录", "Tap the button below to create a memo, or start from a template.")
                    },
                    icon = Icons.Default.Description,
                    actionLabel = if (hasFilter) {
                        s.tr("清除筛选", "Clear Filters")
                    } else {
                        s.tr("从模板新建", "New from Template")
                    },
                    onActionClick = {
                        if (hasFilter) {
                            viewModel.selectFolder(null)
                            viewModel.selectTag(null)
                            if (state.onlyStarred) viewModel.toggleStarredFilter()
                        } else {
                            onOpenTemplates()
                        }
                    }
                )
            }
        } else {
            when (state.layoutMode) {
                NoteLayoutMode.STAGGERED_GRID -> {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp
                    ) {
                        staggeredItems(state.memos, key = { it.id }) { note ->
                            MemoCardItem(
                                note = note,
                                isSelected = note.id in state.selectedIds,
                                isCompact = true,
                                onClick = {
                                    if (inSelectionMode) viewModel.toggleSelection(note.id)
                                    else onOpenMemo(note.id)
                                },
                                onLongClick = { viewModel.toggleSelection(note.id) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            )
                        }
                    }
                }

                NoteLayoutMode.SINGLE_LIST -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.memos, key = { it.id }) { note ->
                            MemoCardItem(
                                note = note,
                                isSelected = note.id in state.selectedIds,
                                isCompact = false,
                                onClick = {
                                    if (inSelectionMode) viewModel.toggleSelection(note.id)
                                    else onOpenMemo(note.id)
                                },
                                onLongClick = { viewModel.toggleSelection(note.id) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Create Folder Dialog
    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(s.tr("新建文件夹", "New Folder")) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text(s.tr("例如：灵感、工作、读书", "e.g. Ideas, Work, Reading")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(folderName)
                        showNewFolderDialog = false
                    },
                    enabled = folderName.isNotBlank()
                ) {
                    Text(s.create)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(s.cancel) }
            }
        )
    }

    // Delete Folder confirmation
    folderToDelete?.let { folder ->
        CreaminiConfirmDialog(
            title = s.tr("删除文件夹「${folder.name}」？", "Delete folder \"${folder.name}\"?"),
            message = s.tr(
                "文件夹内的备忘录不会被删除，会自动移回未分类列表。",
                "Memos inside will not be deleted and will return to the uncategorized list."
            ),
            confirmText = s.delete,
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.deleteFolder(folder.id)
                folderToDelete = null
            },
            onDismiss = { folderToDelete = null }
        )
    }

    // Batch Move to Folder Dialog
    if (showMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = { Text(s.tr("移动到文件夹", "Move to Folder")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                viewModel.batchMoveToFolder(null)
                                showMoveFolderDialog = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(s.tr("未分类（移出文件夹）", "Uncategorized (Remove from folder)"), style = MaterialTheme.typography.bodyMedium)
                    }
                    state.folders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.batchMoveToFolder(folder.id)
                                    showMoveFolderDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(folder.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveFolderDialog = false }) { Text(s.close) }
            }
        )
    }

    // Batch Add Tag Dialog
    if (showBatchTagDialog) {
        BatchTagDialog(
            existingTags = state.tags,
            onDismiss = { showBatchTagDialog = false },
            onConfirm = { tagName ->
                viewModel.batchAttachTag(tagName)
                showBatchTagDialog = false
            }
        )
    }

    // Batch Delete confirmation
    if (showBatchDeleteConfirm) {
        CreaminiConfirmDialog(
            title = s.tr("移入回收站？", "Move to Trash?"),
            message = s.tr(
                "选中的 ${state.selectedIds.size} 篇备忘将移入回收站，30 天内可随时恢复。",
                "${state.selectedIds.size} selected memos will be moved to Trash and can be restored within 30 days."
            ),
            confirmText = s.delete,
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.batchDelete()
                showBatchDeleteConfirm = false
            },
            onDismiss = { showBatchDeleteConfirm = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoCardItem(
    note: Note,
    isSelected: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    CreaminiCard(
        colorKey = note.colorKey,
        onClick = onClick,
        onLongClick = onLongClick,
        borderColor = borderColor,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                } else Modifier
            )
    ) {
        // Optional thumbnail preview
        if (!note.thumbnailPath.isNullOrBlank()) {
            AsyncImage(
                model = File(note.thumbnailPath!!),
                contentDescription = note.title.ifBlank { s.tr("缩略图", "Thumbnail") },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 116.dp else 148.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.height(8.dp))
        }

        // Conflict badge if sync conflict copy
        if (note.isConflictCopy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CreaminiThemeTokens.colors.warning.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = CreaminiThemeTokens.colors.warning,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = s.tr("冲突副本", "Conflict Copy"),
                    style = MaterialTheme.typography.labelSmall,
                    color = CreaminiThemeTokens.colors.warning,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        // Header row: title + pin / star / selection check
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = note.title.ifBlank { s.untitled },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = s.tr("已选中", "Selected"),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else {
                if (note.isPinned) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = s.tr("置顶", "Pinned"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(14.dp)
                    )
                }
                if (note.isStarred) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = s.tr("星标", "Starred"),
                        tint = CreaminiThemeTokens.colors.warning,
                        modifier = Modifier
                            .padding(start = 3.dp)
                            .size(15.dp)
                    )
                }
            }
        }

        // 3-line plainText preview
        if (note.plainText.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = note.plainText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Tags
        if (note.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val visibleTags = note.tags.take(3)
                visibleTags.forEach { tag ->
                    TagChip(tag = tag.name)
                }
                if (note.tags.size > 3) {
                    Text(
                        text = "+${note.tags.size - 3}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Footer: relative timestamp + media indicators + MD badge
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = formatRelativeTimestamp(note.updatedAt, s.isEn),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (note.type == NoteType.MEMO_MD) {
                    Text(
                        text = "MD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (note.hasImage) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = s.tr("含图片", "Has image"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (note.hasAudio) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = s.tr("含语音", "Has audio"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (note.hasSketch) {
                    Icon(
                        Icons.Default.Brush,
                        contentDescription = s.tr("含涂鸦", "Has sketch"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (note.hasAttachment) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = s.tr("含附件", "Has attachment"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchTagDialog(
    existingTags: List<Tag>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.tr("批量添加标签", "Add Tag to Selected")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(s.tr("输入新标签名", "Enter tag name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existingTags.isNotEmpty()) {
                    Text(
                        text = s.tr("快速选择已有标签", "Existing Tags"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        existingTags.forEach { tag ->
                            TagChip(
                                tag = tag.name,
                                onClick = { onConfirm(tag.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(input.trim()) },
                enabled = input.isNotBlank()
            ) {
                Text(s.add)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    viewModel: MemoViewModel,
    onBack: () -> Unit,
    onOpenNote: (String, Boolean) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val state by viewModel.listState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.tr("归档箱", "Archive"))
                        HighlightedTextBadge(text = "${state.archivedNotes.size}")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                }
            )
        }
    ) { padding ->
        if (state.archivedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CreaminiEmptyState(
                    title = s.tr("归档箱是空的", "Archive is Empty"),
                    subtitle = s.tr(
                        "已归档的备忘录与 AI 对话记录会收纳在这里，随时可以取消归档",
                        "Archived memos and AI chats appear here and can be unarchived anytime."
                    ),
                    icon = Icons.Default.Archive
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.archivedNotes, key = { it.id }) { note ->
                    val isAiChat = note.type == NoteType.AI_CHAT
                    CreaminiCard(
                        colorKey = note.colorKey,
                        onClick = { onOpenNote(note.id, isAiChat) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAiChat) Icons.Default.SmartToy else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = note.title.ifBlank { s.untitled },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (note.plainText.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = note.plainText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatRelativeTimestamp(note.updatedAt, s.isEn),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { viewModel.unarchive(note.id) }) {
                                Icon(
                                    Icons.Default.Unarchive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(s.tr("取消归档", "Unarchive"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: MemoViewModel,
    onBack: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val state by viewModel.listState.collectAsState()
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var noteToHardDelete by remember { mutableStateOf<Note?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.tr("回收站", "Trash"))
                        HighlightedTextBadge(text = "${state.trashNotes.size}")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
                actions = {
                    if (state.trashNotes.isNotEmpty()) {
                        TextButton(onClick = { showEmptyTrashConfirm = true }) {
                            Text(s.tr("清空回收站", "Empty Trash"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.trashNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CreaminiEmptyState(
                    title = s.tr("回收站空空如也", "Trash is Empty"),
                    subtitle = s.tr(
                        "删除的笔记会在此保留 30 天，到期后自动彻底清理",
                        "Deleted notes stay here for 30 days before being permanently removed."
                    ),
                    icon = Icons.Default.DeleteOutline
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.trashNotes, key = { it.id }) { note ->
                    val remainingDays = computeRemainingTrashDays(note.deletedAt ?: note.updatedAt)
                    CreaminiCard(
                        colorKey = note.colorKey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                fadeOutSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title.ifBlank { s.untitled },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (note.plainText.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = note.plainText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (remainingDays > 0) {
                                        s.tr("剩余 $remainingDays 天后自动彻底清除", "Auto-deletes in $remainingDays days")
                                    } else {
                                        s.tr("即将自动彻底清除", "Auto-deleting soon")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            IconButton(onClick = { viewModel.restoreFromTrash(listOf(note.id)) }) {
                                Icon(
                                    Icons.Default.RestoreFromTrash,
                                    contentDescription = s.tr("恢复", "Restore"),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { noteToHardDelete = note }) {
                                Icon(
                                    Icons.Default.DeleteForever,
                                    contentDescription = s.tr("彻底删除", "Delete permanently"),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyTrashConfirm) {
        CreaminiConfirmDialog(
            title = s.tr("清空回收站？", "Empty Trash?"),
            message = s.tr(
                "将永久删除回收站中的全部 ${state.trashNotes.size} 条内容，此操作无法撤销。",
                "Permanently delete all ${state.trashNotes.size} items in Trash? This cannot be undone."
            ),
            confirmText = s.tr("全部彻底删除", "Delete All"),
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.hardDelete(state.trashNotes.map { it.id })
                showEmptyTrashConfirm = false
            },
            onDismiss = { showEmptyTrashConfirm = false }
        )
    }

    noteToHardDelete?.let { note ->
        val displayTitle = note.title.ifBlank { s.untitled }
        CreaminiConfirmDialog(
            title = s.tr("彻底删除「$displayTitle」？", "Delete \"$displayTitle\" permanently?"),
            message = s.tr("永久删除后无法恢复。", "This action cannot be undone."),
            confirmText = s.tr("彻底删除", "Delete Forever"),
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                viewModel.hardDelete(listOf(note.id))
                noteToHardDelete = null
            },
            onDismiss = { noteToHardDelete = null }
        )
    }
}

@Composable
fun TemplatePickerDialog(
    templates: List<NoteTemplate>,
    onDismiss: () -> Unit,
    onSelect: (NoteTemplate) -> Unit,
    onDeleteCustom: (String) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val builtIn = remember(templates) { templates.filter { it.isBuiltIn } }
    val custom = remember(templates) { templates.filter { !it.isBuiltIn } }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = s.tr("选择笔记模板", "Choose a Template"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (custom.isNotEmpty()) {
                    item(key = "header_custom") {
                        SectionHeader(title = s.tr("我的模板 (${custom.size})", "My Templates (${custom.size})"))
                    }
                    items(custom, key = { it.id }) { tpl ->
                        TemplateRowCard(
                            template = tpl,
                            onSelect = { onSelect(tpl) },
                            onDelete = { onDeleteCustom(tpl.id) }
                        )
                    }
                }
                if (builtIn.isNotEmpty()) {
                    item(key = "header_builtin") {
                        SectionHeader(title = s.tr("内置精选模板", "Built-in Templates"))
                    }
                    items(builtIn, key = { it.id }) { tpl ->
                        TemplateRowCard(
                            template = tpl,
                            onSelect = { onSelect(tpl) },
                            onDelete = null
                        )
                    }
                }
                if (templates.isEmpty()) {
                    item(key = "empty_tpl") {
                        Text(
                            text = s.tr(
                                "暂无可用模板，可在编辑器右上角菜单将笔记存为模板。",
                                "No templates available yet. Save any memo as a template from the editor menu."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun TemplateRowCard(
    template: NoteTemplate,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val s = CreaminiThemeTokens.strings
    CreaminiCard(
        onClick = onSelect,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (template.noteType == NoteType.MEMO_MD) {
                        Text(
                            text = "MD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (template.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = template.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = s.tr("删除模板", "Delete template"),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun sortOrderLabel(order: NoteSortOrder, s: CreaminiStrings): String = when (order) {
    NoteSortOrder.UPDATED_DESC -> s.tr("按修改时间", "Modified")
    NoteSortOrder.CREATED_DESC -> s.tr("按创建时间", "Created")
    NoteSortOrder.TITLE_ASC -> s.tr("按标题", "Title")
    NoteSortOrder.MANUAL -> s.tr("手动排序", "Manual")
}

private fun computeRemainingTrashDays(deletedAtMillis: Long): Int {
    val elapsedDays = TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - deletedAtMillis).coerceAtLeast(0L))
    return (30 - elapsedDays).toInt().coerceIn(0, 30)
}

internal fun formatRelativeTimestamp(timestampMillis: Long, isEn: Boolean = false): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestampMillis).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    return when {
        minutes < 1 -> if (isEn) "Just now" else "刚刚"
        minutes < 60 -> if (isEn) "${minutes}m ago" else "${minutes}分钟前"
        hours < 24 -> if (isEn) "${hours}h ago" else "${hours}小时前"
        else -> {
            val calNow = Calendar.getInstance()
            val calTarget = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            val sameYear = calNow.get(Calendar.YEAR) == calTarget.get(Calendar.YEAR)
            val isYesterday = sameYear && calNow.get(Calendar.DAY_OF_YEAR) - calTarget.get(Calendar.DAY_OF_YEAR) == 1
            when {
                isYesterday -> (if (isEn) "Yesterday " else "昨天 ") +
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
                sameYear -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestampMillis))
                else -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestampMillis))
            }
        }
    }
}
