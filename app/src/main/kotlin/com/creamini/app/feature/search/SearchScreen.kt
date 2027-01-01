package com.creamini.app.feature.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.creamini.core.data.repo.SearchMatchEngine
import com.creamini.core.designsystem.components.AiModelBadge
import com.creamini.core.designsystem.components.CardColorPickerRow
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.CreaminiEmptyState
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.SectionHeader
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.SearchResultItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenNote: (String, Boolean) -> Unit,
    onOpenTodoTab: () -> Unit,
    onOpenCalendarTab: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val state by viewModel.uiState.collectAsState()
    val contextFocusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    val typeLabels = listOf(
        LinkItemType.MEMO to s.tabMemo,
        LinkItemType.AI_CHAT to s.tabAiChat,
        LinkItemType.TODO to s.tabTodo,
        LinkItemType.EVENT to s.tr("日程", "Events")
    )

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val activeFilterCount = run {
        var count = 0
        if (state.filter.targetTypes.size < LinkItemType.entries.size) count++
        if (state.filter.aiModelTag != null) count++
        if (state.filter.colorKey != null) count++
        if (state.filter.folderId != null) count++
        count += state.filter.tagIds.size
        if (state.filter.onlyWithImages) count++
        if (state.filter.onlyWithAudio) count++
        if (state.filter.onlyWithSketch) count++
        if (state.filter.onlyWithAttachment) count++
        count
    }

    fun openResult(item: SearchResultItem) {
        viewModel.submitQuery()
        when (item.itemType) {
            LinkItemType.MEMO -> onOpenNote(item.itemId, false)
            LinkItemType.AI_CHAT -> onOpenNote(item.itemId, true)
            LinkItemType.TODO -> onOpenTodoTab()
            LinkItemType.EVENT -> onOpenCalendarTab()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp)
                    .padding(top = 12.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                    Spacer(Modifier.width(4.dp))
                    OutlinedTextField(
                        value = state.filter.query,
                        onValueChange = { viewModel.updateQuery(it) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        placeholder = {
                            Text(
                                s.tr("搜索备忘录、AI 对话、待办、日程…", "Search memos, AI chats, todos, events…"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.filter.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateQuery("") }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = s.tr("清空关键词", "Clear search"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            viewModel.submitQuery()
                            contextFocusManager.clearFocus()
                        })
                    )
                    IconButton(onClick = { filtersExpanded = !filtersExpanded }) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = s.tr("筛选条件", "Filters"),
                            tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Always-visible type strip + quick filter toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    typeLabels.forEach { (type, label) ->
                        FilterChip(
                            selected = type in state.filter.targetTypes,
                            onClick = { viewModel.toggleType(type) },
                            label = { Text(label) }
                        )
                    }
                    if (!filtersExpanded) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .width(1.dp)
                                .height(20.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        FilterChip(
                            selected = state.filter.aiModelTag != null || activeFilterCount > 0,
                            onClick = { filtersExpanded = true },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        if (activeFilterCount > 0) {
                                            s.tr("更多筛选", "More Filters")
                                        } else {
                                            s.tr("模型 / 颜色 / 文件夹筛选", "Model / Color / Folder")
                                        }
                                    )
                                    if (activeFilterCount > 0) {
                                        HighlightedTextBadge(text = "$activeFilterCount")
                                    }
                                }
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = filtersExpanded) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 1.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            FilterGroupLabel(s.tr("类型", "Type"))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                typeLabels.forEach { (type, label) ->
                                    FilterChip(
                                        selected = type in state.filter.targetTypes,
                                        onClick = { viewModel.toggleType(type) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            FilterGroupLabel(s.tr("AI 模型", "AI Model"))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.filter.aiModelTag == null,
                                    onClick = { viewModel.setAiModelFilter(null) },
                                    label = { Text(s.all) }
                                )
                                state.availableAiModels.forEach { model ->
                                    val isSelected = state.filter.aiModelTag.equals(model, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            viewModel.setAiModelFilter(if (isSelected) null else model)
                                        },
                                        label = { Text(model) }
                                    )
                                }
                            }

                            FilterGroupLabel(s.tr("颜色标记", "Card Color"))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilterChip(
                                    selected = state.filter.colorKey == null,
                                    onClick = { viewModel.setColorFilter(null) },
                                    label = { Text(s.tr("不限", "Any")) }
                                )
                                CardColorPickerRow(
                                    selectedKey = state.filter.colorKey ?: CardColorKey.DEFAULT,
                                    onColorSelected = { key ->
                                        viewModel.setColorFilter(if (state.filter.colorKey == key) null else key)
                                    }
                                )
                            }

                            if (state.folders.isNotEmpty()) {
                                FilterGroupLabel(s.tr("文件夹", "Folder"))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = state.filter.folderId == null,
                                        onClick = { viewModel.setFolderFilter(null) },
                                        label = { Text(s.tr("全部文件夹", "All Folders")) }
                                    )
                                    state.folders.forEach { folder ->
                                        FilterChip(
                                            selected = state.filter.folderId == folder.id,
                                            onClick = {
                                                viewModel.setFolderFilter(
                                                    if (state.filter.folderId == folder.id) null else folder.id
                                                )
                                            },
                                            label = { Text(folder.name) }
                                        )
                                    }
                                }
                            }

                            if (state.tags.isNotEmpty()) {
                                FilterGroupLabel(s.tr("标签", "Tags"))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.tags.forEach { tag ->
                                        FilterChip(
                                            selected = tag.id in state.filter.tagIds,
                                            onClick = { viewModel.toggleTagFilter(tag.id) },
                                            label = { Text("#${tag.name}") }
                                        )
                                    }
                                }
                            }

                            FilterGroupLabel(s.tr("媒体附件", "Media & Attachments"))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = state.filter.onlyWithImages,
                                    onClick = { viewModel.toggleMediaFilter("image") },
                                    label = { Text(s.tr("含图片", "Images")) }
                                )
                                FilterChip(
                                    selected = state.filter.onlyWithAudio,
                                    onClick = { viewModel.toggleMediaFilter("audio") },
                                    label = { Text(s.tr("含语音", "Audio")) }
                                )
                                FilterChip(
                                    selected = state.filter.onlyWithSketch,
                                    onClick = { viewModel.toggleMediaFilter("sketch") },
                                    label = { Text(s.tr("含手绘", "Sketches")) }
                                )
                                FilterChip(
                                    selected = state.filter.onlyWithAttachment,
                                    onClick = { viewModel.toggleMediaFilter("file") },
                                    label = { Text(s.tr("含附件", "Files")) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { viewModel.clearAllFilters() },
                                    enabled = activeFilterCount > 0
                                ) { Text(s.tr("重置全部筛选", "Reset All Filters")) }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (state.filter.query.isBlank()) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    item(key = "history_header") {
                        SectionHeader(
                            title = s.tr("搜索历史", "Search History"),
                            actionLabel = if (state.history.isNotEmpty()) s.tr("清空历史", "Clear") else null,
                            onActionClick = if (state.history.isNotEmpty()) ({ viewModel.clearHistory() }) else null
                        )
                    }
                    item(key = "history_content") {
                        if (state.history.isEmpty()) {
                            Text(
                                text = s.tr("暂无历史记录，输入关键词开始查找吧", "No recent searches yet. Type a keyword to begin."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.history.forEach { term ->
                                    SuggestionChip(
                                        onClick = {
                                            viewModel.updateQuery(term)
                                            viewModel.submitQuery()
                                        },
                                        label = { Text(term, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = SuggestionChipDefaults.suggestionChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                    item(key = "privacy_hint") {
                        Spacer(Modifier.size(20.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = s.tr(
                                        "为保护隐私，搜索结果不会包含私密空间中的内容。",
                                        "For privacy, items inside the Private Vault are excluded from search results."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                // Fixed-height indicator slot prevents any vertical jump/flicker during typing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                ) {
                    if (state.isSearching) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Transparent
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isSearching && state.results.isEmpty()) {
                        Text(
                            text = s.tr("正在搜索…", "Searching…"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        HighlightedTextBadge(
                            text = s.tr(
                                "共找到 ${state.results.size} 条结果",
                                "${state.results.size} ${if (state.results.size == 1) "result" else "results"}"
                            )
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (activeFilterCount > 0) {
                        TextButton(
                            onClick = { viewModel.clearAllFilters() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                s.tr("清除筛选 ($activeFilterCount)", "Clear filters ($activeFilterCount)"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                if (!state.isSearching && state.results.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CreaminiEmptyState(
                            title = s.tr("没有找到匹配内容", "No matching results"),
                            subtitle = s.tr(
                                "试试缩短关键词，或放宽类型、AI 模型与附件筛选条件",
                                "Try a shorter keyword or loosen your type, AI model, or attachment filters."
                            ),
                            icon = Icons.Default.Search,
                            actionLabel = if (activeFilterCount > 0) s.tr("清除筛选条件", "Clear Filters") else null,
                            onActionClick = if (activeFilterCount > 0) ({ viewModel.clearAllFilters() }) else null
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)
                    ) {
                        items(items = state.results, key = { "${it.itemType.name}_${it.itemId}" }) { item ->
                            SearchResultCard(
                                item = item,
                                query = state.filter.query,
                                onClick = { openResult(item) },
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
}

@Composable
private fun FilterGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
    )
}

@Composable
private fun SearchResultCard(
    item: SearchResultItem,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = CreaminiThemeTokens.colors
    val s = CreaminiThemeTokens.strings
    val (typeLabel, badgeBg, badgeFg) = when (item.itemType) {
        LinkItemType.MEMO -> Triple(s.tabMemo, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        LinkItemType.AI_CHAT -> Triple(s.tabAiChat, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        LinkItemType.TODO -> Triple(s.tabTodo, ext.codeBorder.copy(alpha = 0.4f), MaterialTheme.colorScheme.onSurface)
        LinkItemType.EVENT -> Triple(s.tr("日程", "Event"), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    }

    CreaminiCard(
        modifier = modifier.fillMaxWidth(),
        colorKey = item.colorKey,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg,
                    contentColor = badgeFg
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                item.aiModelTag?.let { modelTag ->
                    if (modelTag.isNotBlank()) {
                        AiModelBadge(modelName = modelTag)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatResultTimestamp(item.timestampMillis, s.isEn),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.size(8.dp))
            Text(
                text = highlightedText(
                    source = item.title.ifBlank { s.untitled },
                    query = query,
                    highlightBg = ext.activeHighlight.softBg,
                    highlightInk = ext.activeHighlight.ink
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.snippet.isNotBlank()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = highlightedText(
                        source = item.snippet,
                        query = query,
                        highlightBg = ext.activeHighlight.softBg,
                        highlightInk = ext.activeHighlight.ink
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun highlightedText(
    source: String,
    query: String,
    highlightBg: Color,
    highlightInk: Color
): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || source.isBlank()) return AnnotatedString(source)

    val rawTerms = buildList {
        add(trimmed)
        trimmed.split(Regex("\\s+")).forEach { part ->
            if (part.isNotBlank()) add(part)
        }
    }.distinctBy { it.lowercase() }.sortedByDescending { it.length }

    val intervals = mutableListOf<IntRange>()
    for (term in rawTerms) {
        if (term.isEmpty()) continue
        var start = source.indexOf(term, ignoreCase = true)
        while (start >= 0 && start + term.length <= source.length) {
            intervals.add(start until (start + term.length))
            start = source.indexOf(term, startIndex = start + term.length.coerceAtLeast(1), ignoreCase = true)
        }
    }

    // Fallback: highlight separator-collapsed match (e.g. "测试笔记" highlights "测试 笔记")
    if (intervals.isEmpty()) {
        val collapsed = SearchMatchEngine.collapseSeparators(trimmed)
        if (collapsed.length >= 2) {
            SearchMatchEngine.findCollapsedRangeInSource(source, collapsed)?.let { range ->
                intervals.add(range)
            }
        }
    }

    if (intervals.isEmpty()) return AnnotatedString(source)

    // Merge overlapping intervals so Compose never applies duplicate stacked spans
    val sorted = intervals.sortedBy { it.first }
    val merged = mutableListOf<IntRange>()
    for (range in sorted) {
        val last = merged.lastOrNull()
        if (last == null || range.first > last.last + 1) {
            merged.add(range)
        } else {
            merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
        }
    }

    val style = SpanStyle(
        background = highlightBg,
        color = highlightInk,
        fontWeight = FontWeight.SemiBold
    )
    return buildAnnotatedString {
        append(source)
        for (range in merged) {
            val sIdx = range.first.coerceIn(0, source.length)
            val eIdx = (range.last + 1).coerceIn(sIdx, source.length)
            if (sIdx < eIdx) {
                addStyle(style = style, start = sIdx, end = eIdx)
            }
        }
    }
}

private fun formatResultTimestamp(millis: Long, isEn: Boolean): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        today.minusDays(1) -> if (isEn) "Yesterday" else "昨天"
        else -> date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }
}
