package com.creamini.app.feature.aichat

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.creamini.app.export.NoteExporter
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.designsystem.components.AiModelBadge
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiConfirmDialog
import com.creamini.core.designsystem.components.CreaminiEmptyState
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.AiAnnotation
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ItemLink
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// AI Chat Archive List Screen
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiChatListScreen(
    viewModel: AiChatViewModel,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier,
    triggerImport: Boolean = false,
    onConsumedTriggerImport: () -> Unit = {}
) {
    val s = CreaminiThemeTokens.strings
    val state by viewModel.listState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    val itemSpacingPx = remember(density) { with(density) { 10.dp.toPx() } }
    val autoScrollThresholdPx = remember(density) { with(density) { 72.dp.toPx() } }

    var localChats by remember { mutableStateOf(state.chats) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }
    var lastDragEndMillis by remember { mutableLongStateOf(0L) }
    var pendingPersistedOrder by remember { mutableStateOf<List<String>?>(null) }

    LaunchedEffect(state.selectedModelFilter, state.selectedFolderId) {
        pendingPersistedOrder = null
    }

    LaunchedEffect(pendingPersistedOrder) {
        if (pendingPersistedOrder != null) {
            delay(850L)
            pendingPersistedOrder = null
            if (draggingId == null) {
                localChats = state.chats
            }
        }
    }

    LaunchedEffect(state.chats, draggingId) {
        if (draggingId != null) return@LaunchedEffect
        val pending = pendingPersistedOrder
        if (pending != null) {
            if (state.chats.map { it.id } == pending) {
                pendingPersistedOrder = null
                localChats = state.chats
            }
        } else {
            localChats = state.chats
        }
    }

    fun performSwapIfNeeded() {
        val activeId = draggingId ?: return
        val currentIdx = draggingIndex
        if (currentIdx !in localChats.indices) return
        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val draggedInfo = visibleItems.firstOrNull { it.key == activeId } ?: return
        if (draggedInfo.index != currentIdx) return

        val currentCenterY = draggedInfo.offset + draggedInfo.size / 2f + dragOffsetY

        if (currentIdx > 0) {
            val prevKey = localChats[currentIdx - 1].id
            val prevInfo = visibleItems.firstOrNull { it.key == prevKey }
            if (prevInfo != null) {
                val prevCenterY = prevInfo.offset + prevInfo.size / 2f
                if (currentCenterY < prevCenterY) {
                    val firstIdx = listState.firstVisibleItemIndex
                    val firstOff = listState.firstVisibleItemScrollOffset
                    val updated = localChats.toMutableList()
                    val moved = updated.removeAt(currentIdx)
                    updated.add(currentIdx - 1, moved)
                    localChats = updated
                    draggingIndex = currentIdx - 1
                    dragOffsetY += (prevInfo.size + itemSpacingPx)
                    didReorderDuringDrag = true
                    if (currentIdx - 1 == 0 || currentIdx == 0) {
                        listState.requestScrollToItem(firstIdx, firstOff)
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    return
                }
            }
        }

        if (currentIdx < localChats.lastIndex) {
            val nextKey = localChats[currentIdx + 1].id
            val nextInfo = visibleItems.firstOrNull { it.key == nextKey }
            if (nextInfo != null) {
                val nextCenterY = nextInfo.offset + nextInfo.size / 2f
                if (currentCenterY > nextCenterY) {
                    val firstIdx = listState.firstVisibleItemIndex
                    val firstOff = listState.firstVisibleItemScrollOffset
                    val updated = localChats.toMutableList()
                    val moved = updated.removeAt(currentIdx)
                    updated.add(currentIdx + 1, moved)
                    localChats = updated
                    draggingIndex = currentIdx + 1
                    dragOffsetY -= (nextInfo.size + itemSpacingPx)
                    didReorderDuringDrag = true
                    if (currentIdx == 0) {
                        listState.requestScrollToItem(firstIdx, firstOff)
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    // Smooth auto-scroll while dragging near top or bottom edges of the list
    LaunchedEffect(draggingId) {
        if (draggingId == null) return@LaunchedEffect
        while (isActive && draggingId != null) {
            val viewportHeight = listState.layoutInfo.viewportSize.height.toFloat()
            val y = dragPointerY
            val scrollDelta = when {
                y < autoScrollThresholdPx && listState.canScrollBackward -> {
                    val ratio = ((autoScrollThresholdPx - y) / autoScrollThresholdPx).coerceIn(0f, 1f)
                    -(6f + 16f * ratio)
                }
                y > viewportHeight - autoScrollThresholdPx && listState.canScrollForward -> {
                    val ratio = ((y - (viewportHeight - autoScrollThresholdPx)) / autoScrollThresholdPx).coerceIn(0f, 1f)
                    (6f + 16f * ratio)
                }
                else -> 0f
            }
            if (scrollDelta != 0f) {
                val consumed = listState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    dragOffsetY += consumed
                    performSwapIfNeeded()
                }
            }
            delay(16L)
        }
    }

    var showImportSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showCustomTagsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(triggerImport) {
        if (triggerImport) {
            showImportSheet = true
            onConsumedTriggerImport()
        }
    }

    LaunchedEffect(state.importStatusMessage) {
        if (!state.importStatusMessage.isNullOrBlank()) {
            delay(4500L)
            viewModel.clearImportStatus()
        }
    }

    val openFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importSingleOrMultipleUris(uris)
        }
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importFolderTree(treeUri)
        }
    }

    val modelFilters = remember(state.allModelOptions) {
        state.allModelOptions.filterNot { it.equals("Other", ignoreCase = true) } +
            state.allModelOptions.filter { it.equals("Other", ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.tr("AI 聊天档案", "AI Chat Archive"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    HighlightedTextBadge(
                        text = s.tr("${state.chats.size} 篇", "${state.chats.size}")
                    )
                }
                Text(
                    text = if (localChats.size >= 2) {
                        s.tr(
                            "离线 Markdown 批注 · 长按卡片可上下拖拽排序",
                            "Offline Markdown chats · Long-press any card to reorder"
                        )
                    } else {
                        s.tr("离线 Markdown 对话与阅读批注", "Offline Markdown chats & reading notes")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = { showImportSheet = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(s.tr("导入", "Import"), fontWeight = FontWeight.SemiBold)
            }
        }

        // Status banner for import / excerpt feedback
        AnimatedVisibility(
            visible = !state.importStatusMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val msg = state.importStatusMessage.orEmpty()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.clearImportStatus() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = s.tr("关闭提示", "Dismiss"),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Horizontal AI Model filter pill row + Custom Tag manager chip
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "model_all") {
                FilterChip(
                    selected = state.selectedModelFilter == null,
                    onClick = { viewModel.selectModelFilter(null) },
                    label = { Text(s.all) },
                    shape = CircleShape
                )
            }
            items(modelFilters, key = { "model_$it" }) { model ->
                val selected = state.selectedModelFilter.equals(model, ignoreCase = true)
                val dotColor = aiModelAccentColor(model)
                FilterChip(
                    selected = selected,
                    onClick = {
                        viewModel.selectModelFilter(if (selected) null else model)
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    },
                    label = { Text(model) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = dotColor.copy(alpha = 0.16f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
            item(key = "model_custom_add") {
                AssistChip(
                    onClick = { showCustomTagsDialog = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(s.tr("自定义标签", "Custom Tag")) },
                    shape = CircleShape
                )
            }
        }

        // Horizontal Folder chips & "+ 文件夹"
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "folder_all") {
                FilterChip(
                    selected = state.selectedFolderId == null,
                    onClick = { viewModel.selectFolder(null) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(s.tr("全部文件夹", "All Folders")) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
            items(state.folders, key = { "folder_${it.id}" }) { folder ->
                val selected = state.selectedFolderId == folder.id
                FilterChip(
                    selected = selected,
                    onClick = {
                        viewModel.selectFolder(if (selected) null else folder.id)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
            item(key = "folder_add") {
                AssistChip(
                    onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(s.tr("+ 文件夹", "+ Folder")) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Main Chat Archive List
        if (localChats.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CreaminiEmptyState(
                    title = s.tr("暂无 AI 聊天记录", "No AI Chats Yet"),
                    subtitle = s.tr(
                        "支持离线渲染代码块、LaTeX 公式、Mermaid 图表与思考过程折叠，快导入你的 .md 对话吧",
                        "Offline rendering for code blocks, LaTeX math, Mermaid diagrams, and collapsible thinking blocks. Import your .md conversations now."
                    ),
                    icon = Icons.Default.Forum,
                    actionLabel = s.tr("导入或新建 AI 记录", "Import or New AI Chat"),
                    onActionClick = { showImportSheet = true }
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                if (localChats.size < 2) return@detectDragGesturesAfterLongPress
                                val pointerInContentY = offset.y - listState.layoutInfo.beforeContentPadding
                                val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    pointerInContentY >= item.offset && pointerInContentY <= item.offset + item.size
                                }
                                val hitKey = hit?.key as? String ?: return@detectDragGesturesAfterLongPress
                                val idx = localChats.indexOfFirst { it.id == hitKey }
                                if (idx < 0) return@detectDragGesturesAfterLongPress

                                draggingId = hitKey
                                draggingIndex = idx
                                dragOffsetY = 0f
                                dragPointerY = offset.y
                                didReorderDuringDrag = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                performAiChatDragTick(context)
                            },
                            onDrag = { change, dragAmount ->
                                if (draggingId == null) return@detectDragGesturesAfterLongPress
                                change.consume()
                                dragOffsetY += dragAmount.y
                                dragPointerY = change.position.y
                                performSwapIfNeeded()
                            },
                            onDragEnd = {
                                val shouldPersist = didReorderDuringDrag
                                val orderedIds = localChats.map { it.id }
                                draggingId = null
                                draggingIndex = -1
                                dragOffsetY = 0f
                                didReorderDuringDrag = false
                                lastDragEndMillis = System.currentTimeMillis()
                                if (shouldPersist && orderedIds.size >= 2) {
                                    pendingPersistedOrder = orderedIds
                                    viewModel.reorderChats(orderedIds)
                                }
                            },
                            onDragCancel = {
                                draggingId = null
                                draggingIndex = -1
                                dragOffsetY = 0f
                                didReorderDuringDrag = false
                                lastDragEndMillis = System.currentTimeMillis()
                                localChats = state.chats
                            }
                        )
                    },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(localChats, key = { _, chat -> chat.id }) { index, chat ->
                    val isDragging = draggingId == chat.id
                    val cardModifier = if (isDragging) {
                        Modifier
                            .zIndex(10f)
                            .graphicsLayer {
                                translationY = dragOffsetY
                                scaleX = 1.03f
                                scaleY = 1.03f
                            }
                    } else {
                        Modifier.animateItem()
                    }

                    AiChatArchiveCard(
                        chat = chat,
                        isDragging = isDragging,
                        canMoveToTop = index > 0,
                        onOpen = {
                            if (draggingId == null && System.currentTimeMillis() - lastDragEndMillis > 250L) {
                                onOpenChat(chat.id)
                            }
                        },
                        onMoveToTop = {
                            val reordered = listOf(chat) + localChats.filterNot { it.id == chat.id }
                            localChats = reordered
                            pendingPersistedOrder = reordered.map { it.id }
                            viewModel.moveChatToTop(chat.id)
                        },
                        onMoveToPrivate = { viewModel.moveToPrivate(chat.id, true) },
                        onDelete = { viewModel.deleteChat(chat.id) },
                        modifier = cardModifier
                    )
                }
            }
        }
    }

    // Manage Custom AI Tags Dialog
    if (showCustomTagsDialog) {
        ManageCustomAiTagsDialog(
            customModels = state.customModels,
            allModelOptions = state.allModelOptions,
            selectedFilter = state.selectedModelFilter,
            onAddTag = { viewModel.addCustomModel(it) },
            onRemoveTag = { viewModel.removeCustomModel(it) },
            onSelectFilter = { tag ->
                viewModel.selectModelFilter(tag)
                showCustomTagsDialog = false
            },
            onDismiss = { showCustomTagsDialog = false }
        )
    }

    // Import Bottom Sheet
    if (showImportSheet) {
        ImportAiChatBottomSheet(
            onDismiss = { showImportSheet = false },
            onPickMarkdownFiles = {
                showImportSheet = false
                openFilesLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onPickFolderTree = {
                showImportSheet = false
                openFolderLauncher.launch(null)
            },
            onCreateFromClipboard = {
                showImportSheet = false
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clipText = runCatching {
                    cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                }.getOrDefault("")
                if (clipText.isBlank()) {
                    Toast.makeText(
                        context,
                        s.tr("剪贴板为空，请先复制 AI 对话内容", "Clipboard is empty. Copy an AI conversation first."),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    scope.launch {
                        val created = viewModel.createFromClipboard(clipText)
                        if (created != null) {
                            onOpenChat(created.id)
                        }
                    }
                }
            },
            onCreateBlank = {
                showImportSheet = false
                scope.launch {
                    val created = viewModel.createBlankAiChat()
                    onOpenChat(created.id)
                }
            }
        )
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("新建 AI 记录文件夹", "New AI Chat Folder"), fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(s.tr("文件夹名称", "Folder Name")) },
                    placeholder = { Text(s.tr("例如：论文研读、编程问答", "e.g. Papers, Coding Q&A")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(newFolderName)
                        showNewFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text(s.create, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(s.cancel)
                }
            }
        )
    }

    // Duplicate Import Confirmation Dialog
    val dupPrompt = state.duplicatePrompt
    if (dupPrompt != null) {
        AlertDialog(
            onDismissRequest = { viewModel.resolveDuplicate(overwrite = false, keepBoth = false) },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("检测到重复文件", "Duplicate File Detected"), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.tr(
                            "文件「${dupPrompt.fileName}」的内容与现有记录「${dupPrompt.existingNote.title}」完全一致。",
                            "\"${dupPrompt.fileName}\" has the exact same content as existing chat \"${dupPrompt.existingNote.title}\"."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AiModelBadge(modelName = dupPrompt.incomingModel)
                    Text(
                        text = s.tr("请选择处理方式：", "Choose how to handle this:"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { viewModel.resolveDuplicate(overwrite = false, keepBoth = false) }) {
                        Text(s.skip, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { viewModel.resolveDuplicate(overwrite = false, keepBoth = true) }) {
                        Text(s.tr("保留副本", "Keep Both"))
                    }
                    Button(
                        onClick = { viewModel.resolveDuplicate(overwrite = true, keepBoth = false) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(s.tr("覆盖更新", "Overwrite"))
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageCustomAiTagsDialog(
    customModels: List<String>,
    allModelOptions: List<String>,
    selectedFilter: String?,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    var tagInput by remember { mutableStateOf("") }
    val quickSuggestions = remember(allModelOptions) {
        val existingLower = allModelOptions.map { it.lowercase() }.toSet()
        listOf("Qwen", "GLM", "Doubao", "Perplexity", "Llama", "Mistral")
            .filterNot { it.lowercase() in existingLower }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = s.tr("自定义 AI 模型标签", "Custom AI Model Tags"),
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { if (it.length <= 24) tagInput = it },
                        label = { Text(s.tr("新标签名称", "New Tag Name")) },
                        placeholder = { Text("Qwen / GLM / Doubao / Llama") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            val clean = tagInput.trim().take(24)
                            if (clean.isNotEmpty()) {
                                onAddTag(clean)
                                tagInput = ""
                            }
                        },
                        enabled = tagInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Text(s.add)
                    }
                }

                if (customModels.isNotEmpty()) {
                    Text(
                        text = s.tr("我的自定义标签（点击筛选）", "My Custom Tags (tap to filter)"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customModels.forEach { tag ->
                            val isSelected = selectedFilter.equals(tag, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectFilter(tag) },
                                label = { Text(tag) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = s.delete,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onRemoveTag(tag) }
                                    )
                                },
                                shape = CircleShape
                            )
                        }
                    }
                } else {
                    Text(
                        text = s.tr(
                            "暂无自定义标签，可手动输入或点选下方常用模型快速添加。",
                            "No custom tags yet. Enter one above or tap a quick suggestion below."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (quickSuggestions.isNotEmpty()) {
                    Text(
                        text = s.tr("快速添加常用模型", "Quick Add Popular Models"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickSuggestions.forEach { suggestion ->
                            AssistChip(
                                onClick = { onAddTag(suggestion) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text(suggestion) },
                                shape = CircleShape
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(s.done, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun AiChatArchiveCard(
    chat: Note,
    isDragging: Boolean,
    canMoveToTop: Boolean,
    onOpen: () -> Unit,
    onMoveToTop: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val extColors = CreaminiThemeTokens.colors
    val activeHl = extColors.activeHighlight
    var menuExpanded by remember { mutableStateOf(false) }
    val charCount = remember(chat.plainText, chat.contentRaw, s.isEn) {
        formatCharCount(
            NoteBodyStorage.estimatePlainCharCount(chat.contentRaw, chat.plainText),
            s.isEn
        )
    }
    val progress = chat.readProgress.coerceIn(0f, 1f)
    val progressPercent = (progress * 100f).roundToInt()

    val baseTint = extColors.cardColors(chat.colorKey).tint
    val dragContainerColor = if (isDragging) {
        lerp(baseTint, MaterialTheme.colorScheme.primaryContainer, 0.22f)
    } else {
        null
    }

    CreaminiCard(
        colorKey = chat.colorKey,
        onClick = onOpen,
        containerColor = dragContainerColor,
        borderColor = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        shadowElevation = if (isDragging) 8.dp else 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = chat.title.ifBlank { s.tr("未命名 AI 对话", "Untitled AI Chat") },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = s.tr("更多操作", "More actions"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (canMoveToTop) {
                        DropdownMenuItem(
                            text = { Text(s.tr("移到最前", "Move to Top")) },
                            leadingIcon = { Icon(Icons.Default.VerticalAlignTop, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMoveToTop()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(s.tr("移入私密空间", "Move to Private Vault")) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMoveToPrivate()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }

        val snippet = remember(chat.plainText) {
            chat.plainText.replace(Regex("\\s+"), " ").trim().take(110)
        }
        if (snippet.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiModelBadge(modelName = chat.aiModelTag?.ifBlank { "Other" } ?: "Other")
            Text(
                text = charCount,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatChatTimestamp(chat.updatedAt, s.isEn),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            if (progressPercent > 0) {
                Box(
                    modifier = Modifier
                        .background(activeHl.softBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "$progressPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = activeHl.ink
                    )
                }
            } else {
                Text(
                    text = "0%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportAiChatBottomSheet(
    onDismiss: () -> Unit,
    onPickMarkdownFiles: () -> Unit,
    onPickFolderTree: () -> Unit,
    onCreateFromClipboard: () -> Unit,
    onCreateBlank: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = s.tr("导入或新建 AI 记录", "Import or Create AI Chat"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = s.tr("所有解析与排版均完全在本地离线完成", "All parsing and rendering runs 100% locally offline"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))

            ImportOptionRow(
                icon = Icons.Default.FileOpen,
                title = s.tr("选择 .md 文件（支持多选）", "Select .md Files (Multi-select)"),
                subtitle = s.tr(
                    "自动检测 UTF-8 / GB18030 编码、标题与 AI 模型",
                    "Auto-detects UTF-8 / GB18030 encoding, title, and AI model"
                ),
                onClick = onPickMarkdownFiles
            )
            ImportOptionRow(
                icon = Icons.Default.FolderOpen,
                title = s.tr("批量导入整个文件夹", "Batch Import Folder"),
                subtitle = s.tr(
                    "递归扫描所选目录中的全部 .md / .markdown 文件",
                    "Recursively scans all .md / .markdown files in the folder"
                ),
                onClick = onPickFolderTree
            )
            ImportOptionRow(
                icon = Icons.Default.ContentPaste,
                title = s.tr("从剪贴板新建 AI 记录", "Create from Clipboard"),
                subtitle = s.tr(
                    "将当前复制的对话文本快速归档为 Markdown 记录",
                    "Quickly archive copied conversation text as Markdown"
                ),
                onClick = onCreateFromClipboard
            )
            ImportOptionRow(
                icon = Icons.Default.Description,
                title = s.tr("新建空白 Markdown 对话", "New Blank Markdown Chat"),
                subtitle = s.tr(
                    "创建包含 User / Assistant 结构的新文档",
                    "Start a new document with User / Assistant structure"
                ),
                onClick = onCreateBlank
            )
        }
    }
}

@Composable
private fun ImportOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// AI Chat Reader & Markdown Source Editor Screen
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiChatReaderScreen(
    noteId: String,
    preferences: AppPreferences,
    themeCssVars: Map<String, Any>,
    viewModel: AiChatViewModel,
    onBack: () -> Unit,
    onNavigateToItem: (LinkItemType, String) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val isEnglish = CreaminiThemeTokens.isEnglish
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noteFlow = remember(noteId) { viewModel.observeNote(noteId) }
    val annotationsFlow = remember(noteId) { viewModel.observeAnnotations(noteId) }
    val linksFlow = remember(noteId) { viewModel.observeLinks(noteId) }
    val note by noteFlow.collectAsState(initial = null)
    val annotations by annotationsFlow.collectAsState(initial = emptyList())
    val links by linksFlow.collectAsState(initial = emptyList())
    val listState by viewModel.listState.collectAsState()

    val webController = remember(noteId) { MarkdownWebController() }
    var isEditMode by remember(noteId) { mutableStateOf(false) }
    var showSearchBar by remember(noteId) { mutableStateOf(false) }
    var searchQuery by remember(noteId) { mutableStateOf("") }
    var findCurrent by remember(noteId) { mutableIntStateOf(0) }
    var findTotal by remember(noteId) { mutableIntStateOf(0) }

    var tocHeadings by remember(noteId) { mutableStateOf<List<TocHeading>>(emptyList()) }
    var hasRoles by remember(noteId) { mutableStateOf(false) }
    var roleFilter by remember(noteId) { mutableStateOf("all") }
    var activeHeadingId by remember(noteId) { mutableStateOf<String?>(null) }

    var selectedText by remember(noteId) { mutableStateOf<TextSelectionPayload?>(null) }
    var selectionClearJob by remember(noteId) { mutableStateOf<Job?>(null) }
    var showTocSheet by remember(noteId) { mutableStateOf(false) }
    var showAnnotationsSheet by remember(noteId) { mutableStateOf(false) }
    var focusedAnnotationId by remember(noteId) { mutableStateOf<String?>(null) }
    var zoomedMermaidSvg by remember(noteId) { mutableStateOf<String?>(null) }
    var viewingImage by remember(noteId) { mutableStateOf<AiMarkdownImagePayload?>(null) }

    // Comment & annotation dialogs
    var pendingCommentSelection by remember { mutableStateOf<TextSelectionPayload?>(null) }
    val latestPendingCommentSelection by rememberUpdatedState(pendingCommentSelection)
    var commentDraft by remember { mutableStateOf("") }
    var commentColorKey by remember { mutableStateOf(preferences.highlightColorKey.name.lowercase()) }
    var editingAnnotation by remember { mutableStateOf<AiAnnotation?>(null) }
    var editAnnotationComment by remember { mutableStateOf("") }

    fun dismissSelectionImmediately() {
        selectionClearJob?.cancel()
        selectionClearJob = null
        selectedText = null
        webController.clearSelection()
    }

    // Meta / overflow dialogs
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var showLinksDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Source Edit Mode state (unified continuous editor with automatic inline Base64 folding)
    var editTitle by remember(noteId) { mutableStateOf("") }
    var sourceFontSizeSp by remember(noteId) { mutableFloatStateOf(14f) }
    var sourceEditorFlushCallback by remember(noteId) { mutableStateOf<(() -> Unit)?>(null) }
    var editModeLightboxImages by remember(noteId) { mutableStateOf<List<FoldedInlineAsset>>(emptyList()) }

    // Capture initial progress once when the note first loads
    var capturedInitialProgress by remember(noteId) { mutableStateOf<Float?>(null) }
    LaunchedEffect(note?.id) {
        val current = note ?: return@LaunchedEffect
        if (capturedInitialProgress == null) {
            capturedInitialProgress = current.readProgress
        }
    }

    val effectiveCssVars = remember(themeCssVars, preferences.bodyFontSizeSp, preferences.lineHeightMultiplier) {
        buildMap<String, Any> {
            putAll(themeCssVars)
            putIfAbsent("--font-size", "${preferences.bodyFontSizeSp.toInt()}px")
            putIfAbsent("--line-height", preferences.lineHeightMultiplier.toString())
        }
    }

    fun flushEditsIfNeeded() {
        if (!isEditMode) return
        sourceEditorFlushCallback?.invoke()
    }

    val latestFlush by rememberUpdatedState { flushEditsIfNeeded() }
    DisposableEffect(Unit) {
        onDispose { latestFlush() }
    }

    val currentNote = note
    if (currentNote == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(s.tr("加载中…", "Loading…")) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    s.tr("正在打开 AI 聊天记录…", "Opening AI chat…"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        flushEditsIfNeeded()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showMetaDialog = true }
                    ) {
                        Text(
                            text = currentNote.title.ifBlank { s.tr("未命名 AI 对话", "Untitled AI Chat") },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiModelBadge(
                                modelName = currentNote.aiModelTag?.ifBlank { "Other" } ?: "Other"
                            )
                            if (links.isNotEmpty()) {
                                Surface(
                                    onClick = { showLinksDialog = true },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Link,
                                            contentDescription = null,
                                            modifier = Modifier.size(11.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${links.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    // Reader <-> Markdown Source toggle
                    IconButton(
                        onClick = {
                            if (isEditMode) {
                                flushEditsIfNeeded()
                                isEditMode = false
                                sourceEditorFlushCallback = null
                                editModeLightboxImages = emptyList()
                            } else {
                                editTitle = currentNote.title
                                dismissSelectionImmediately()
                                if (showSearchBar) {
                                    webController.clearFind()
                                    showSearchBar = false
                                }
                                isEditMode = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isEditMode) Icons.AutoMirrored.Filled.MenuBook else Icons.Default.Code,
                            contentDescription = if (isEditMode) {
                                s.tr("切换到阅读排版", "Switch to Reader View")
                            } else {
                                s.tr("切换到 Markdown 源码编辑", "Switch to Markdown Source")
                            },
                            tint = if (isEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // TOC Outline
                    IconButton(
                        onClick = { showTocSheet = true },
                        enabled = !isEditMode
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = s.tr("目录大纲", "Table of Contents")
                        )
                    }

                    // In-page Search
                    IconButton(
                        onClick = {
                            if (isEditMode) return@IconButton
                            if (showSearchBar) {
                                webController.clearFind()
                                searchQuery = ""
                                findCurrent = 0
                                findTotal = 0
                                showSearchBar = false
                            } else {
                                showSearchBar = true
                            }
                        },
                        enabled = !isEditMode
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = s.tr("页内查找", "Find in Page"),
                            tint = if (showSearchBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Annotations Drawer
                    IconButton(onClick = {
                        focusedAnnotationId = null
                        showAnnotationsSheet = true
                    }) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.BookmarkBorder,
                                contentDescription = s.tr("高亮与批注", "Highlights & Notes")
                            )
                            if (annotations.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }

                    // Overflow Menu
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = s.tr("更多选项", "More options"))
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.tr("编辑标题与 AI 模型", "Edit Title & AI Model")) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showMetaDialog = true
                                }
                            )
                            if (links.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(s.tr("查看关联内容 (${links.size})", "Linked Items (${links.size})")) },
                                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showLinksDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentNote.isPrivate) {
                                            s.tr("移出私密空间", "Remove from Private Vault")
                                        } else {
                                            s.tr("移入私密空间", "Move to Private Vault")
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (currentNote.isPrivate) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.moveToPrivate(currentNote.id, !currentNote.isPrivate)
                                    Toast.makeText(
                                        context,
                                        if (currentNote.isPrivate) {
                                            s.tr("已移出私密空间", "Removed from Private Vault")
                                        } else {
                                            s.tr("已移入私密空间", "Moved to Private Vault")
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = { Text(s.tr("导出 .md", "Export .md")) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    flushEditsIfNeeded()
                                    NoteExporter.shareMarkdownFile(context, currentNote)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("导出 PDF / 打印", "Export PDF / Print")) },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    flushEditsIfNeeded()
                                    NoteExporter.printOrExportPdf(
                                        context = context,
                                        note = currentNote,
                                        paperThemeCssVars = effectiveCssVars,
                                        markdownSettings = preferences.markdownSettings,
                                        annotations = annotations,
                                        isEnglish = isEnglish
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("复制纯文本", "Copy Plain Text")) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    NoteExporter.copyPlainText(context, currentNote)
                                    Toast.makeText(
                                        context,
                                        s.tr("已复制纯文本", "Plain text copied"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Subtle role filter segmented row when hasRoles == true in Reader mode
            AnimatedVisibility(visible = !isEditMode && hasRoles) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val options = listOf(
                        "all" to s.all,
                        "user" to s.tr("仅看提问", "Prompts"),
                        "assistant" to s.tr("仅看 AI 回复", "AI Replies")
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        options.forEachIndexed { idx, (key, label) ->
                            SegmentedButton(
                                selected = roleFilter == key,
                                onClick = {
                                    roleFilter = key
                                    webController.setRoleFilter(key)
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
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
                }
            }

            // In-page search bar
            AnimatedVisibility(visible = !isEditMode && showSearchBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { q ->
                                searchQuery = q
                                webController.findInPage(q)
                            },
                            placeholder = {
                                Text(
                                    s.tr("在当前对话中查找…", "Find in conversation…"),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (findTotal > 0) {
                            HighlightedTextBadge(text = "$findCurrent / $findTotal")
                        } else {
                            Text(
                                text = "0 / 0",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { webController.prevMatch() },
                            enabled = findTotal > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = s.tr("上一个匹配", "Previous match"))
                        }
                        IconButton(
                            onClick = { webController.nextMatch() },
                            enabled = findTotal > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = s.tr("下一个匹配", "Next match"))
                        }
                        IconButton(
                            onClick = {
                                webController.clearFind()
                                searchQuery = ""
                                findCurrent = 0
                                findTotal = 0
                                showSearchBar = false
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = s.tr("关闭查找", "Close search"))
                        }
                    }
                }
            }

            // Main content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (!isEditMode) {
                    OfflineMarkdownReaderWebView(
                        markdown = currentNote.contentRaw,
                        annotations = annotations,
                        themeCssVars = effectiveCssVars,
                        initialScrollProgress = capturedInitialProgress ?: currentNote.readProgress,
                        controller = webController,
                        modifier = Modifier.fillMaxSize(),
                        markdownSettings = preferences.markdownSettings,
                        isEnglish = isEnglish,
                        onTocReady = { headings, roles ->
                            tocHeadings = headings
                            hasRoles = roles
                        },
                        onScrollProgress = { prog, anchor ->
                            activeHeadingId = anchor
                            viewModel.updateReadProgress(noteId, prog, anchor)
                        },
                        onFindResult = { cur, tot ->
                            findCurrent = cur
                            findTotal = tot
                        },
                        onSelectionChanged = { payload ->
                            if (payload != null) {
                                selectionClearJob?.cancel()
                                selectionClearJob = null
                                selectedText = payload
                            } else if (latestPendingCommentSelection == null && selectedText != null) {
                                // Grace window prevents Android WebView focus-loss from dropping taps on the floating action bar
                                selectionClearJob?.cancel()
                                selectionClearJob = scope.launch {
                                    delay(450L)
                                    if (latestPendingCommentSelection == null) {
                                        selectedText = null
                                    }
                                    selectionClearJob = null
                                }
                            }
                        },
                        onAnnotationClicked = { annId ->
                            focusedAnnotationId = annId
                            showAnnotationsSheet = true
                        },
                        onMermaidZoom = { svgHtml ->
                            zoomedMermaidSvg = svgHtml
                        },
                        onCodeFontScaleChanged = { scale ->
                            viewModel.updateCodeFontScale(scale)
                        },
                        onImageClicked = { payload ->
                            editModeLightboxImages = emptyList()
                            viewingImage = payload
                        }
                    )

                    // Floating bottom selection action bar
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selectedText != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        val sel = selectedText
                        if (sel != null) {
                            SelectionActionFloatingBar(
                                preferredHighlightKey = preferences.highlightColorKey,
                                onQuickHighlight = { colorKey ->
                                    viewModel.addAnnotation(
                                        noteId = currentNote.id,
                                        quoteText = sel.text,
                                        prefixCtx = sel.prefix,
                                        suffixCtx = sel.suffix,
                                        startOffset = sel.startOffset,
                                        colorKey = colorKey,
                                        comment = ""
                                    )
                                    dismissSelectionImmediately()
                                    Toast.makeText(
                                        context,
                                        s.tr("已添加高亮", "Highlight added"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onAnnotate = {
                                    selectionClearJob?.cancel()
                                    selectionClearJob = null
                                    pendingCommentSelection = sel
                                    commentDraft = ""
                                    commentColorKey = preferences.highlightColorKey.name.lowercase()
                                },
                                onExcerptToMemo = {
                                    viewModel.excerptToMemo(currentNote, sel.text)
                                    dismissSelectionImmediately()
                                    Toast.makeText(
                                        context,
                                        s.tr("已摘录生成新备忘录", "Excerpt saved as a new memo"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onExcerptToTodo = {
                                    viewModel.excerptToTodo(currentNote, sel.text)
                                    dismissSelectionImmediately()
                                    Toast.makeText(
                                        context,
                                        s.tr("已转为待办任务", "Converted to todo"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Excerpt", sel.text))
                                    dismissSelectionImmediately()
                                    Toast.makeText(
                                        context,
                                        s.tr("已复制选中文本", "Selection copied"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }
                    }
                } else {
                    // Unified Continuous Markdown Source Editor with automatic inline Base64 folding
                    val latestCurrentNote by rememberUpdatedState(currentNote)
                    AiMarkdownSourceEditor(
                        noteId = currentNote.id,
                        title = editTitle,
                        onTitleChange = { editTitle = it },
                        rawMarkdown = currentNote.contentRaw,
                        isEnglish = isEnglish,
                        sourceFontSizeSp = sourceFontSizeSp,
                        onSourceFontSizeChange = { sourceFontSizeSp = it },
                        onPreviewFoldedImages = { imageAssets, initialIdx ->
                            val target = imageAssets.getOrNull(initialIdx) ?: return@AiMarkdownSourceEditor
                            editModeLightboxImages = imageAssets
                            viewingImage = AiMarkdownImagePayload(
                                index = initialIdx,
                                totalCount = imageAssets.size,
                                src = target.originalDataUri,
                                alt = target.altHint.ifBlank {
                                    if (isEnglish) "Image ${target.index} (${target.token})"
                                    else "图 ${target.index}（${target.token}）"
                                }
                            )
                        },
                        onSave = { updatedTitle, fullMarkdown ->
                            val active = latestCurrentNote
                            viewModel.saveAiChat(
                                active.copy(
                                    title = updatedTitle.trim().ifBlank { active.title },
                                    contentRaw = fullMarkdown
                                )
                            )
                        },
                        registerFlushCallback = { callback -> sourceEditorFlushCallback = callback },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    // TOC Outline ModalBottomSheet
    if (showTocSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = s.tr("目录大纲 (${tocHeadings.size})", "Outline (${tocHeadings.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                if (tocHeadings.isEmpty()) {
                    Text(
                        text = s.tr("当前文档未检测到 H1–H4 标题", "No H1–H4 headings found in this document."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(tocHeadings, key = { it.id }) { heading ->
                            val isActive = heading.id == activeHeadingId
                            val indentDp = ((heading.level - 1).coerceIn(0, 3) * 16).dp
                            Surface(
                                onClick = {
                                    webController.scrollToHeading(heading.id)
                                    activeHeadingId = heading.id
                                    showTocSheet = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    Color.Transparent
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp + indentDp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "H${heading.level}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = heading.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (heading.level <= 2 || isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (heading.role.isNotBlank()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = if (heading.role == "user") s.tr("提问", "User") else "AI",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Annotations ModalBottomSheet
    if (showAnnotationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAnnotationsSheet = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = s.tr("高亮与批注 (${annotations.size})", "Highlights & Notes (${annotations.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                if (annotations.isEmpty()) {
                    Text(
                        text = s.tr(
                            "在阅读模式下长按选中任意段落，即可添加高亮或批注",
                            "Long-press to select any text in Reader mode to highlight or add a note."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(annotations, key = { it.id }) { ann ->
                            val isFocused = ann.id == focusedAnnotationId
                            val hlColor = annotationHighlightColor(ann.highlightColorKey)
                            Surface(
                                onClick = {
                                    focusedAnnotationId = ann.id
                                    showAnnotationsSheet = false
                                    if (!isEditMode) {
                                        webController.scrollToAnnotation(ann.id)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isFocused) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (isFocused) 1.5.dp else 1.dp,
                                    color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(hlColor)
                                        )
                                        Text(
                                            text = formatChatTimestamp(ann.updatedAt, isEnglish),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                editingAnnotation = ann
                                                editAnnotationComment = ann.comment
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = s.tr("编辑批注", "Edit note"),
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteAnnotation(ann.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = s.tr("删除高亮", "Delete highlight"),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (isEnglish) "\"${ann.quoteText}\"" else "“${ann.quoteText}”",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(hlColor.copy(alpha = 0.28f))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                    if (ann.comment.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = ann.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Comment Dialog for current text selection (all 6 highlight colors, user's preferred first)
    val selForComment = pendingCommentSelection
    if (selForComment != null) {
        val orderedKeys = remember(preferences.highlightColorKey) {
            orderedHighlightKeys(preferences.highlightColorKey)
        }
        AlertDialog(
            onDismissRequest = {
                pendingCommentSelection = null
                dismissSelectionImmediately()
            },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("添加高亮批注", "Add Highlight Note"), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEnglish) "\"${selForComment.text.take(160)}\"" else "“${selForComment.text.take(160)}”",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        orderedKeys.forEach { hlKey ->
                            val keyName = hlKey.name.lowercase()
                            val swatch = CreaminiThemeTokens.colors.highlightPalette(hlKey).swatch
                            val active = commentColorKey.equals(keyName, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable { commentColorKey = keyName },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (swatch.luminance() > 0.55f) Color(0xFF2B241B) else Color.White
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        label = { Text(s.tr("批注内容", "Annotation")) },
                        placeholder = { Text(s.tr("记录你的思考或补充说明…", "Write your thoughts or notes…")) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAnnotation(
                            noteId = currentNote.id,
                            quoteText = selForComment.text,
                            prefixCtx = selForComment.prefix,
                            suffixCtx = selForComment.suffix,
                            startOffset = selForComment.startOffset,
                            colorKey = commentColorKey,
                            comment = commentDraft.trim()
                        )
                        pendingCommentSelection = null
                        dismissSelectionImmediately()
                        Toast.makeText(
                            context,
                            s.tr("已保存高亮批注", "Highlight note saved"),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.tr("保存批注", "Save Note"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingCommentSelection = null
                        dismissSelectionImmediately()
                    }
                ) {
                    Text(s.cancel)
                }
            }
        )
    }

    // Edit existing annotation comment dialog
    val annToEdit = editingAnnotation
    if (annToEdit != null) {
        AlertDialog(
            onDismissRequest = { editingAnnotation = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("编辑批注", "Edit Note"), fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = editAnnotationComment,
                    onValueChange = { editAnnotationComment = it },
                    label = { Text(s.tr("批注内容", "Annotation")) },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateAnnotationComment(annToEdit, editAnnotationComment.trim())
                        editingAnnotation = null
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingAnnotation = null }) {
                    Text(s.cancel)
                }
            }
        )
    }

    // Edit Title & AI Model Tag Dialog (with all built-in + custom tags & inline "+ Custom Tag")
    if (showMetaDialog) {
        var metaTitle by remember(currentNote.id, showMetaDialog) { mutableStateOf(currentNote.title) }
        var metaModel by remember(currentNote.id, showMetaDialog) {
            mutableStateOf(currentNote.aiModelTag?.ifBlank { "Other" } ?: "Other")
        }
        var customTagDraft by remember(currentNote.id, showMetaDialog) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showMetaDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("标题与 AI 模型标签", "Title & AI Model Tag"), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = metaTitle,
                        onValueChange = { metaTitle = it },
                        label = { Text(s.tr("标题", "Title")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = s.tr("选择 AI 模型", "Select AI Model"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listState.allModelOptions.forEach { option ->
                            FilterChip(
                                selected = metaModel.equals(option, ignoreCase = true),
                                onClick = { metaModel = option },
                                label = { Text(option) },
                                shape = CircleShape
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customTagDraft,
                            onValueChange = { if (it.length <= 24) customTagDraft = it },
                            label = { Text(s.tr("+ 自定义标签", "+ Custom Tag")) },
                            placeholder = { Text("Qwen / GLM / Perplexity") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val clean = customTagDraft.trim().take(24)
                                if (clean.isNotEmpty()) {
                                    viewModel.addCustomModel(clean)
                                    metaModel = clean
                                    customTagDraft = ""
                                }
                            },
                            enabled = customTagDraft.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = s.add, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pendingCustom = customTagDraft.trim().take(24)
                        if (pendingCustom.isNotEmpty()) {
                            viewModel.addCustomModel(pendingCustom)
                            metaModel = pendingCustom
                        }
                        val updatedTitle = metaTitle.trim().ifBlank { currentNote.title }
                        val updatedModel = metaModel.trim().ifBlank { "Other" }
                        viewModel.saveAiChat(
                            currentNote.copy(
                                title = updatedTitle,
                                aiModelTag = updatedModel
                            )
                        )
                        editTitle = updatedTitle
                        showMetaDialog = false
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMetaDialog = false }) {
                    Text(s.cancel)
                }
            }
        )
    }

    // Linked Items Dialog
    if (showLinksDialog) {
        AlertDialog(
            onDismissRequest = { showLinksDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(s.tr("关联内容 (${links.size})", "Linked Items (${links.size})"), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    links.forEach { link: ItemLink ->
                        val (otherType, otherId) = if (link.sourceType == LinkItemType.AI_CHAT && link.sourceId == noteId) {
                            link.targetType to link.targetId
                        } else {
                            link.sourceType to link.sourceId
                        }
                        val typeLabel = when (otherType) {
                            LinkItemType.MEMO -> s.tabMemo
                            LinkItemType.AI_CHAT -> s.tabAiChat
                            LinkItemType.TODO -> s.tabTodo
                            LinkItemType.EVENT -> s.tr("日历日程", "Calendar Event")
                        }
                        Surface(
                            onClick = {
                                showLinksDialog = false
                                onNavigateToItem(otherType, otherId)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "$typeLabel · ${otherId.take(8)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLinksDialog = false }) {
                    Text(s.close)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirm) {
        val displayTitle = currentNote.title.ifBlank { s.tr("未命名 AI 对话", "Untitled AI Chat") }
        CreaminiConfirmDialog(
            title = s.tr("删除这条 AI 记录？", "Delete this AI Chat?"),
            message = s.tr(
                "「$displayTitle」将被移入回收站，可在回收站中恢复。",
                "\"$displayTitle\" will be moved to Trash and can be restored within 30 days."
            ),
            confirmText = s.tr("移入回收站", "Move to Trash"),
            dismissText = s.cancel,
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteChat(currentNote.id)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    // Fullscreen Pinch-to-Zoom Mermaid Diagram Viewer Dialog
    val mermaidSvg = zoomedMermaidSvg
    if (mermaidSvg != null) {
        MermaidZoomViewerDialog(
            svgHtml = mermaidSvg,
            isDark = CreaminiThemeTokens.colors.isDark,
            onDismiss = { zoomedMermaidSvg = null }
        )
    }

    // Fullscreen Pinch-to-Zoom Image Lightbox Dialog (works for both Reader images and Edit-Mode folded images)
    val activeImage = viewingImage
    if (activeImage != null) {
        AiImageLightboxDialog(
            image = activeImage,
            onNavigateToIndex = { targetIdx ->
                if (editModeLightboxImages.isNotEmpty()) {
                    val target = editModeLightboxImages.getOrNull(targetIdx)
                    if (target != null) {
                        viewingImage = AiMarkdownImagePayload(
                            index = targetIdx,
                            totalCount = editModeLightboxImages.size,
                            src = target.originalDataUri,
                            alt = target.altHint.ifBlank {
                                if (isEnglish) "Image ${target.index} (${target.token})"
                                else "图 ${target.index}（${target.token}）"
                            }
                        )
                    }
                } else {
                    webController.requestImageAtIndex(targetIdx)
                }
            },
            onDismiss = {
                viewingImage = null
                editModeLightboxImages = emptyList()
            }
        )
    }
}

@Composable
private fun SelectionActionFloatingBar(
    preferredHighlightKey: HighlightColorKey,
    onQuickHighlight: (String) -> Unit,
    onAnnotate: () -> Unit,
    onExcerptToMemo: () -> Unit,
    onExcerptToTodo: () -> Unit,
    onCopy: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val colors = CreaminiThemeTokens.colors
    val orderedKeys = remember(preferredHighlightKey) { orderedHighlightKeys(preferredHighlightKey) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            orderedKeys.forEachIndexed { idx, hlKey ->
                val palette = colors.highlightPalette(hlKey)
                val isPreferred = idx == 0
                Box(
                    modifier = Modifier
                        .size(if (isPreferred) 28.dp else 24.dp)
                        .clip(CircleShape)
                        .background(palette.swatch)
                        .border(
                            width = if (isPreferred) 2.dp else 1.dp,
                            color = if (isPreferred) MaterialTheme.colorScheme.onSurface else palette.border.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                        .clickable { onQuickHighlight(hlKey.name.lowercase()) }
                )
            }

            VerticalDivider(
                modifier = Modifier.height(22.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            SelectionActionChip(
                icon = Icons.Default.Edit,
                label = s.tr("批注", "Note"),
                onClick = onAnnotate
            )
            SelectionActionChip(
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                label = s.tr("摘录→备忘录", "To Memo"),
                onClick = onExcerptToMemo
            )
            SelectionActionChip(
                icon = Icons.Default.TaskAlt,
                label = s.tr("转待办", "To Todo"),
                onClick = onExcerptToTodo
            )
            SelectionActionChip(
                icon = Icons.Default.ContentCopy,
                label = s.tr("复制", "Copy"),
                onClick = onCopy
            )
        }
    }
}

@Composable
private fun SelectionActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun MarkdownQuickSymbolBar(
    onInsert: (String) -> Unit
) {
    val symbols = listOf(
        "# " to "# ",
        "## " to "## ",
        "**bold**" to "**bold**",
        "```" to "```",
        "$$" to "$$",
        "- [ ] " to "- [ ] ",
        "<details>" to "<details>"
    )
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(symbols, key = { it.first }) { (label, token) ->
                Surface(
                    onClick = { onInsert(token) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

internal fun buildMarkdownTokenInsertion(
    selected: String,
    token: String,
    isEn: Boolean
): Pair<String, Int> {
    return when (token) {
        "**bold**" -> {
            val inner = selected.ifEmpty { if (isEn) "bold text" else "粗体文本" }
            "**$inner**" to (2 + inner.length)
        }
        "```" -> {
            val inner = selected.ifEmpty { "" }
            val block = "\n```\n$inner\n```\n"
            block to (5 + inner.length)
        }
        "$$" -> {
            val inner = selected.ifEmpty { "" }
            val block = "\n$$\n$inner\n$$\n"
            block to (4 + inner.length)
        }
        "<details>" -> {
            val inner = selected.ifEmpty { "" }
            val summaryTitle = if (isEn) "Details" else "折叠内容"
            val prefix = "\n<details>\n<summary>$summaryTitle</summary>\n\n"
            val block = "$prefix$inner\n\n</details>\n"
            block to (prefix.length + inner.length)
        }
        else -> {
            token to token.length
        }
    }
}

internal fun insertMarkdownToken(current: TextFieldValue, token: String, isEn: Boolean): TextFieldValue {
    val text = current.text
    val start = current.selection.min.coerceIn(0, text.length)
    val end = current.selection.max.coerceIn(0, text.length)
    val selected = text.substring(start, end)
    val (inserted, cursorOffset) = buildMarkdownTokenInsertion(selected, token, isEn)

    val newText = text.substring(0, start) + inserted + text.substring(end)
    val newCursor = (start + cursorOffset).coerceIn(0, newText.length)
    return TextFieldValue(
        text = newText,
        selection = TextRange(newCursor)
    )
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun MermaidZoomViewerDialog(
    svgHtml: String,
    isDark: Boolean,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val bgHex = if (isDark) "#141417" else "#FFFBEF"

    val wrappedHtml = remember(svgHtml, bgHex) {
        """
        <!doctype html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
        <style>
          html, body {
            margin: 0; padding: 16px; width: 100%; height: 100%;
            box-sizing: border-box;
            background: $bgHex;
            display: flex; align-items: center; justify-content: center;
            overflow: hidden;
          }
          svg {
            max-width: 100%;
            max-height: 100%;
            height: auto;
          }
        </style>
        </head>
        <body>$svgHtml</body>
        </html>
        """.trimIndent()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (isDark) Color(0xFF141417) else Color(0xFFFFFBEF)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.tr("Mermaid 图表预览 · 双指缩放拖动", "Mermaid Diagram · Pinch to Zoom & Pan"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                    IconButton(onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = s.tr("重置缩放", "Reset zoom"))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.close)
                    }
                }

                // Pinch-to-Zoom Canvas with WebView rendering the SVG
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(0.5f, 5f)
                                scale = nextScale
                                offset += pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = false
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    blockNetworkLoads = true
                                }
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                setOnTouchListener { _, _ -> true }
                                loadDataWithBaseURL(null, wrappedHtml, "text/html", "utf-8", null)
                            }
                        },
                        update = { webView ->
                            if (webView.tag != wrappedHtml) {
                                webView.tag = wrappedHtml
                                webView.loadDataWithBaseURL(null, wrappedHtml, "text/html", "utf-8", null)
                            }
                        },
                        onRelease = { webView ->
                            webView.destroy()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }

                // Bottom quick zoom controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = { scale = (scale - 0.25f).coerceIn(0.5f, 5f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = s.tr("缩小", "Zoom out"))
                            }
                            Text(
                                text = "${(scale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = { scale = (scale + 0.25f).coerceIn(0.5f, 5f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = s.tr("放大", "Zoom in"))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Formatting & Color Helpers
// ---------------------------------------------------------------------------

private fun performAiChatDragTick(context: Context) {
    runCatching {
        val effect = VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE)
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

private fun orderedHighlightKeys(preferred: HighlightColorKey): List<HighlightColorKey> {
    return listOf(preferred) + HighlightColorKey.entries.filterNot { it == preferred }
}

private fun formatCharCount(length: Int, isEn: Boolean): String {
    return if (isEn) {
        when {
            length >= 1000 -> String.format(Locale.US, "%.1fk chars", length / 1000f)
            else -> "$length chars"
        }
    } else {
        when {
            length >= 1000 -> String.format(Locale.US, "%.1fk 字", length / 1000f)
            else -> "$length 字"
        }
    }
}

private fun formatChatTimestamp(millis: Long, isEn: Boolean): String {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    return when (dt.toLocalDate()) {
        today -> dt.format(DateTimeFormatter.ofPattern(if (isEn) "'Today' HH:mm" else "'今天' HH:mm"))
        today.minusDays(1) -> dt.format(DateTimeFormatter.ofPattern(if (isEn) "'Yesterday' HH:mm" else "'昨天' HH:mm"))
        else -> if (dt.year == today.year) {
            dt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        } else {
            dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        }
    }
}

private fun aiModelAccentColor(model: String): Color {
    val normalized = model.lowercase()
    return when {
        normalized.contains("gemini") -> Color(0xFF4285F4)
        normalized.contains("chatgpt") || normalized.contains("gpt") || normalized.contains("openai") -> Color(0xFF10A37F)
        normalized.contains("claude") -> Color(0xFFD97757)
        normalized.contains("deepseek") -> Color(0xFF4D6BFE)
        normalized.contains("kimi") -> Color(0xFF7C5CBF)
        normalized.contains("grok") -> Color(0xFF64748B)
        else -> Color(0xFFB8791E)
    }
}

@Composable
private fun annotationHighlightColor(colorKey: String): Color {
    val key = when (colorKey.lowercase()) {
        "pink" -> HighlightColorKey.PINK
        "red" -> HighlightColorKey.RED
        "green" -> HighlightColorKey.GREEN
        "blue" -> HighlightColorKey.BLUE
        "purple" -> HighlightColorKey.PURPLE
        else -> HighlightColorKey.YELLOW
    }
    return CreaminiThemeTokens.colors.highlightPalette(key).swatch
}
