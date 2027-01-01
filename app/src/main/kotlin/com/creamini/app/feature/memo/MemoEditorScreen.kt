package com.creamini.app.feature.memo

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.creamini.app.export.NoteExporter
import com.creamini.app.feature.aichat.MarkdownWebController
import com.creamini.app.feature.aichat.OfflineMarkdownReaderWebView
import com.creamini.app.feature.memo.audio.VoiceRecordingService
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.designsystem.components.CardColorPickerRow
import com.creamini.core.designsystem.components.CreaminiCard
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.components.TagChip
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.toCssThemeVariables
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.ItemLink
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.SketchDocument
import com.creamini.core.model.Tag
import com.creamini.core.model.TextSpanStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MAX_UNDO_STEPS = 50

private data class EditorSnapshot(
    val title: String,
    val blocks: List<RichBlock>,
    val markdownText: String
)

private data class TextMatchLocation(
    val blockIndex: Int, // -1 for title, -2 for markdownText
    val start: Int,
    val end: Int
)

private enum class InlineFormatType {
    BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, HIGHLIGHT
}

private enum class BlockStyleTarget {
    PARAGRAPH, H1, H2, H3, QUOTE, BULLET, ORDERED, CHECKLIST
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoEditorScreen(
    noteId: String,
    preferences: AppPreferences,
    viewModel: MemoViewModel,
    onBack: () -> Unit,
    onNavigateToItem: (LinkItemType, String) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val s = CreaminiThemeTokens.strings
    val extColors = CreaminiThemeTokens.colors
    val isEnglish = CreaminiThemeTokens.isEnglish

    val observedNote by viewModel.observeNote(noteId).collectAsState(initial = null)
    val links by viewModel.observeLinksFor(noteId).collectAsState(initial = emptyList())
    val listState by viewModel.listState.collectAsState()
    val voiceState by VoiceRecordingService.state.collectAsState()

    var initialized by remember(noteId) { mutableStateOf(false) }
    var title by remember(noteId) { mutableStateOf("") }
    var blocks by remember(noteId) { mutableStateOf<List<RichBlock>>(listOf(RichBlock.Paragraph())) }
    var markdownText by remember(noteId) { mutableStateOf("") }
    var isReadMode by remember(noteId) { mutableStateOf(false) }
    var mdPreviewMode by remember(noteId) { mutableStateOf(false) }
    var isDirty by remember(noteId) { mutableStateOf(false) }
    var activeBlockId by remember(noteId) { mutableStateOf<String?>(null) }
    var activeSelection by remember(noteId) { mutableStateOf(TextRange.Zero) }
    var sketchRefreshNonce by remember(noteId) { mutableIntStateOf(0) }

    // Focus management for reliable tap-anywhere-to-write & keyboard popup
    val focusRequesters = remember(noteId) { mutableMapOf<String, FocusRequester>() }
    val mdBodyFocusRequester = remember(noteId) { FocusRequester() }
    var pendingFocusBlockId by remember(noteId) { mutableStateOf<String?>(null) }
    var pendingMoveCursorToEndBlockId by remember(noteId) { mutableStateOf<String?>(null) }
    var focusTriggerNonce by remember(noteId) { mutableIntStateOf(0) }

    LaunchedEffect(blocks) {
        val activeIds = blocks.mapTo(HashSet()) { it.id }
        focusRequesters.keys.retainAll(activeIds)
    }

    LaunchedEffect(pendingFocusBlockId, focusTriggerNonce, blocks, isReadMode) {
        val targetId = pendingFocusBlockId ?: return@LaunchedEffect
        if (isReadMode) return@LaunchedEffect
        if (blocks.none { it.id == targetId }) return@LaunchedEffect
        repeat(6) {
            val requester = focusRequesters[targetId]
            if (requester != null) {
                val focused = runCatching { requester.requestFocus() }.isSuccess
                if (focused) {
                    keyboardController?.show()
                    pendingFocusBlockId = null
                    return@LaunchedEffect
                }
            }
            delay(32L)
        }
        pendingFocusBlockId = null
    }

    fun requestFocusOnBlock(blockId: String, moveCursorToEnd: Boolean = false) {
        activeBlockId = blockId
        if (moveCursorToEnd) {
            pendingMoveCursorToEndBlockId = blockId
        }
        pendingFocusBlockId = blockId
        focusTriggerNonce++
    }

    val undoStack = remember(noteId) { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember(noteId) { mutableStateListOf<EditorSnapshot>() }

    // Find & Replace state
    var showFindReplace by remember(noteId) { mutableStateOf(false) }
    var findQuery by remember(noteId) { mutableStateOf("") }
    var replaceQuery by remember(noteId) { mutableStateOf("") }
    var activeMatchIndex by remember(noteId) { mutableIntStateOf(0) }
    var webFindCurrent by remember(noteId) { mutableIntStateOf(0) }
    var webFindTotal by remember(noteId) { mutableIntStateOf(0) }

    // Dialog states
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showLinksDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showLinkCardInputDialog by remember { mutableStateOf(false) }
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }
    var fullscreenImageCaption by remember { mutableStateOf("") }

    // Sketchpad editing state
    var showSketchDialog by remember { mutableStateOf(false) }
    var sketchInitialDoc by remember { mutableStateOf(SketchDocument()) }
    var editingSketchBlockId by remember { mutableStateOf<String?>(null) }
    var editingSketchAssetId by remember { mutableStateOf<String?>(null) }

    // Camera capture temp file
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Markdown WebView controller
    val mdWebController = remember(noteId) { MarkdownWebController() }

    // Initialize local editor state from Room note once
    LaunchedEffect(observedNote?.id) {
        val note = observedNote ?: return@LaunchedEffect
        if (!initialized) {
            if (!isDirty) {
                title = note.title
                if (note.type == NoteType.MEMO_RICH) {
                    val decoded = RichDocConverter.decode(note.contentRaw)
                    blocks = decoded.blocks.ifEmpty { listOf(RichBlock.Paragraph()) }
                    activeBlockId = blocks.firstOrNull()?.id
                } else {
                    markdownText = note.contentRaw
                }
            }
            val hasContent = title.isNotBlank() ||
                note.plainText.isNotBlank() ||
                (note.type == NoteType.MEMO_MD && markdownText.isNotBlank()) ||
                (note.type == NoteType.MEMO_RICH && blocks.any { !isBlockEmpty(it) })
            isReadMode = preferences.openMemoInReadMode && hasContent && !isDirty
            mdPreviewMode = note.type == NoteType.MEMO_MD && isReadMode
            initialized = true
        }
    }

    val currentNote = observedNote
    val noteType = currentNote?.type ?: NoteType.MEMO_RICH

    fun buildCurrentNoteForSave(): Note? {
        val base = currentNote ?: return null
        val raw = if (base.type == NoteType.MEMO_RICH) {
            RichDocConverter.encode(RichDocument(blocks = blocks))
        } else {
            markdownText
        }
        return base.copy(
            title = title,
            contentRaw = raw,
            plainText = RichDocConverter.extractPlainText(base.type, raw)
        )
    }

    fun pushUndoSnapshot() {
        val snap = EditorSnapshot(title = title, blocks = blocks, markdownText = markdownText)
        if (undoStack.lastOrNull() != snap) {
            undoStack.add(snap)
            if (undoStack.size > MAX_UNDO_STEPS) {
                undoStack.removeAt(0)
            }
        }
        redoStack.clear()
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(EditorSnapshot(title, blocks, markdownText))
        val prev = undoStack.removeAt(undoStack.lastIndex)
        title = prev.title
        blocks = prev.blocks
        markdownText = prev.markdownText
        isDirty = true
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(EditorSnapshot(title, blocks, markdownText))
        val next = redoStack.removeAt(redoStack.lastIndex)
        title = next.title
        blocks = next.blocks
        markdownText = next.markdownText
        isDirty = true
    }

    fun insertBlockAfterActive(newBlock: RichBlock) {
        pushUndoSnapshot()
        val idx = blocks.indexOfFirst { it.id == activeBlockId }
        val mutable = blocks.toMutableList()
        if (idx >= 0 && idx < mutable.size) {
            mutable.add(idx + 1, newBlock)
        } else {
            mutable.add(newBlock)
        }
        // Ensure a trailing paragraph exists if inserting media/divider at the very end
        if (newBlock !is RichBlock.Paragraph && mutable.lastOrNull()?.id == newBlock.id) {
            mutable.add(RichBlock.Paragraph())
        }
        blocks = renumberOrderedLists(mutable)
        activeBlockId = newBlock.id
        isDirty = true
    }

    // 500ms debounced auto-save + crash draft backup (slight draft debounce avoids racing quick Back flush)
    LaunchedEffect(initialized, title, blocks, markdownText, isDirty) {
        if (!initialized || !isDirty) return@LaunchedEffect
        val base = currentNote ?: return@LaunchedEffect
        delay(180L)
        val raw = if (base.type == NoteType.MEMO_RICH) {
            RichDocConverter.encode(RichDocument(blocks = blocks))
        } else {
            markdownText
        }
        viewModel.saveDraft(base.id, base.type, title, raw)
        delay(320L)
        buildCurrentNoteForSave()?.let { toSave ->
            viewModel.saveNote(toSave)
            isDirty = false
        }
    }

    // Flush pending edits (including title-only edits) when leaving screen or switching mode
    val latestFlush by rememberUpdatedState {
        if (initialized) {
            val base = currentNote
            val pending = buildCurrentNoteForSave()
            val hasUnsavedDelta = isDirty || (
                base != null && pending != null && (
                    pending.title != base.title || pending.contentRaw != base.contentRaw
                )
            )
            if (hasUnsavedDelta && pending != null) {
                viewModel.saveNote(pending)
                isDirty = false
            }
        }
    }
    DisposableEffect(noteId) {
        onDispose { latestFlush() }
    }

    // Media & Permission Launchers
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            uris.forEach { uri ->
                runCatching { viewModel.importImageBlock(noteId, uri) }
                    .onSuccess { imgBlock -> insertBlockAfterActive(imgBlock) }
                    .onFailure { Toast.makeText(context, s.tr("图片导入失败", "Failed to import image"), Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            scope.launch {
                runCatching { viewModel.importImageBlock(noteId, uri) }
                    .onSuccess { imgBlock -> insertBlockAfterActive(imgBlock) }
                    .onFailure { Toast.makeText(context, s.tr("照片保存失败", "Failed to save photo"), Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { viewModel.importFileAttachmentBlock(noteId, uri) }
                .onSuccess { fileBlock -> insertBlockAfterActive(fileBlock) }
                .onFailure { Toast.makeText(context, s.tr("附件导入失败", "Failed to import attachment"), Toast.LENGTH_SHORT).show() }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val outFile = viewModel.mediaStorage.newAudioOutputFile()
            VoiceRecordingService.start(context, outFile.absolutePath)
        } else {
            Toast.makeText(
                context,
                s.tr("需要麦克风权限以录制语音备忘", "Microphone permission is required to record voice memos"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Observe completed voice recording and embed AudioBlock
    LaunchedEffect(voiceState.completedFilePath) {
        val completedPath = voiceState.completedFilePath ?: return@LaunchedEffect
        val duration = voiceState.completedDurationMs
        VoiceRecordingService.clearCompleted()
        if (noteType == NoteType.MEMO_RICH) {
            runCatching { viewModel.saveAudioBlock(noteId, completedPath, duration) }
                .onSuccess { audioBlock -> insertBlockAfterActive(audioBlock) }
                .onFailure { Toast.makeText(context, s.tr("保存录音失败", "Failed to save recording"), Toast.LENGTH_SHORT).show() }
        }
    }

    // Compute Find & Replace matches
    val textMatches = remember(findQuery, title, blocks, markdownText, noteType) {
        if (findQuery.isBlank()) emptyList()
        else computeTextMatches(findQuery, noteType, title, blocks, markdownText)
    }
    LaunchedEffect(textMatches.size) {
        if (activeMatchIndex >= textMatches.size) activeMatchIndex = 0
    }
    LaunchedEffect(findQuery, mdPreviewMode, showFindReplace) {
        if (noteType == NoteType.MEMO_MD && mdPreviewMode) {
            if (showFindReplace && findQuery.isNotBlank()) {
                mdWebController.findInPage(findQuery)
            } else {
                mdWebController.clearFind()
            }
        }
    }

    fun replaceOneMatch() {
        if (findQuery.isBlank() || textMatches.isEmpty()) return
        val match = textMatches.getOrNull(activeMatchIndex) ?: return
        pushUndoSnapshot()
        when (match.blockIndex) {
            -1 -> {
                title = title.replaceRange(match.start, match.end, replaceQuery)
            }
            -2 -> {
                markdownText = markdownText.replaceRange(match.start, match.end, replaceQuery)
            }
            else -> {
                val blk = blocks.getOrNull(match.blockIndex) ?: return
                val oldText = blockTextOf(blk) ?: return
                val newText = oldText.replaceRange(match.start, match.end, replaceQuery)
                blocks = blocks.toMutableList().apply {
                    this[match.blockIndex] = withUpdatedBlockText(blk, newText)
                }
            }
        }
        isDirty = true
    }

    fun replaceAllMatches() {
        if (findQuery.isBlank() || textMatches.isEmpty()) return
        pushUndoSnapshot()
        title = title.replace(findQuery, replaceQuery, ignoreCase = true)
        if (noteType == NoteType.MEMO_MD) {
            markdownText = markdownText.replace(findQuery, replaceQuery, ignoreCase = true)
        } else {
            blocks = blocks.map { blk ->
                val txt = blockTextOf(blk)
                if (txt != null) withUpdatedBlockText(blk, txt.replace(findQuery, replaceQuery, ignoreCase = true))
                else blk
            }
        }
        activeMatchIndex = 0
        isDirty = true
    }

    fun applyBlockStyle(target: BlockStyleTarget) {
        val idx = blocks.indexOfFirst { it.id == activeBlockId }.takeIf { it >= 0 } ?: blocks.lastIndex
        if (idx < 0) return
        val current = blocks[idx]
        val text = blockTextOf(current) ?: ""
        val spans = blockSpansOf(current)
        pushUndoSnapshot()
        val replaced: RichBlock = when (target) {
            BlockStyleTarget.PARAGRAPH -> RichBlock.Paragraph(id = current.id, text = text, spans = spans)
            BlockStyleTarget.H1 -> RichBlock.Heading(id = current.id, level = 1, text = text, spans = spans)
            BlockStyleTarget.H2 -> RichBlock.Heading(id = current.id, level = 2, text = text, spans = spans)
            BlockStyleTarget.H3 -> RichBlock.Heading(id = current.id, level = 3, text = text, spans = spans)
            BlockStyleTarget.QUOTE -> RichBlock.Quote(id = current.id, text = text, spans = spans)
            BlockStyleTarget.BULLET -> RichBlock.BulletItem(id = current.id, text = text, spans = spans)
            BlockStyleTarget.ORDERED -> RichBlock.OrderedItem(id = current.id, index = 1, text = text, spans = spans)
            BlockStyleTarget.CHECKLIST -> RichBlock.ChecklistItem(id = current.id, text = text, checked = false, spans = spans)
        }
        blocks = renumberOrderedLists(
            blocks.toMutableList().apply { this[idx] = replaced }
        )
        isDirty = true
    }

    fun toggleInlineFormat(format: InlineFormatType) {
        val idx = blocks.indexOfFirst { it.id == activeBlockId }
        if (idx < 0) return
        val current = blocks[idx]
        val text = blockTextOf(current) ?: return
        if (text.isEmpty()) return
        val rawStart = activeSelection.min.coerceIn(0, text.length)
        val rawEnd = activeSelection.max.coerceIn(0, text.length)
        // If no selection, apply to the whole block text for convenient mobile toggling
        val start = if (rawStart == rawEnd) 0 else rawStart
        val end = if (rawStart == rawEnd) text.length else rawEnd
        if (start >= end) return

        pushUndoSnapshot()
        val updatedSpans = toggleSpanInRange(blockSpansOf(current), start, end, format)
        blocks = blocks.toMutableList().apply {
            this[idx] = withUpdatedBlockSpans(current, updatedSpans)
        }
        isDirty = true
    }

    val resolvedTheme = CreaminiThemeTokens.colors.resolvedTheme
    val cssThemeVars = remember(
        resolvedTheme,
        preferences.bodyFontSizeSp,
        preferences.lineHeightMultiplier,
        preferences.highlightColorKey,
        preferences.applyHighlightAsAppAccent,
        preferences.markdownSettings.coloredHeadings,
        preferences.markdownSettings.headingColors
    ) {
        toCssThemeVariables(
            resolved = resolvedTheme,
            bodyFontSizeSp = preferences.bodyFontSizeSp,
            lineHeightMultiplier = preferences.lineHeightMultiplier,
            highlightColorKey = preferences.highlightColorKey,
            applyHighlightAsAppAccent = preferences.applyHighlightAsAppAccent,
            coloredHeadings = preferences.markdownSettings.coloredHeadings,
            customHeadingColors = preferences.markdownSettings.headingColors
        )
    }

    val folderName = remember(currentNote?.folderId, listState.folders) {
        listState.folders.firstOrNull { it.id == currentNote?.folderId }?.name
    }
    val liveCharCount = remember(title, blocks, markdownText, noteType) {
        val bodyCount = if (noteType == NoteType.MEMO_RICH) {
            blocks.sumOf { (blockTextOf(it) ?: "").count { ch -> !ch.isWhitespace() } }
        } else {
            markdownText.count { !it.isWhitespace() }
        }
        title.count { !it.isWhitespace() } + bodyCount
    }

    fun handleTapRichBlankCanvas() {
        if (isReadMode) {
            isReadMode = false
        }
        val last = blocks.lastOrNull()
        if (last != null && isEditableTextBlock(last)) {
            requestFocusOnBlock(last.id, moveCursorToEnd = true)
        } else {
            val newParagraph = RichBlock.Paragraph()
            pushUndoSnapshot()
            blocks = blocks + newParagraph
            isDirty = true
            requestFocusOnBlock(newParagraph.id, moveCursorToEnd = false)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                title = {
                    val pillBg = if (extColors.isDark) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!folderName.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = folderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Calming live status pill
                        val statusDotColor = when {
                            isReadMode -> MaterialTheme.colorScheme.onSurfaceVariant
                            isDirty -> extColors.warning
                            else -> extColors.success
                        }
                        val statusLabel = when {
                            isReadMode -> s.tr("阅读模式", "Reading")
                            isDirty -> s.tr("编辑中", "Editing")
                            else -> s.tr("已保存", "Saved")
                        }
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor)
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        if (noteType == NoteType.MEMO_MD) {
                            HighlightedTextBadge(text = "MD")
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        keyboardController?.hide()
                        latestFlush()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
                actions = {
                    if (!isReadMode) {
                        val canUndo = undoStack.isNotEmpty()
                        val canRedo = redoStack.isNotEmpty()
                        IconButton(
                            onClick = { performUndo() },
                            enabled = canUndo,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = s.tr("撤销", "Undo"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (canUndo) 1f else 0.30f
                                ),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { performRedo() },
                            enabled = canRedo,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = s.tr("重做", "Redo"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (canRedo) 1f else 0.30f
                                ),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (noteType == NoteType.MEMO_MD) {
                            IconButton(
                                onClick = { mdPreviewMode = !mdPreviewMode },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (mdPreviewMode) Icons.Default.Code else Icons.Default.Visibility,
                                    contentDescription = if (mdPreviewMode) {
                                        s.tr("切换源码", "Source")
                                    } else {
                                        s.tr("实时预览", "Preview")
                                    },
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                latestFlush()
                                keyboardController?.hide()
                                isReadMode = true
                                if (noteType == NoteType.MEMO_MD) mdPreviewMode = true
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Done,
                                contentDescription = s.tr("完成编辑", "Done editing"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                isReadMode = false
                                if (noteType == NoteType.MEMO_MD) {
                                    mdPreviewMode = false
                                } else {
                                    val target = blocks.lastOrNull { isEditableTextBlock(it) } ?: blocks.firstOrNull()
                                    if (target != null && isEditableTextBlock(target)) {
                                        requestFocusOnBlock(target.id, moveCursorToEnd = true)
                                    }
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = s.tr("进入编辑", "Edit"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = s.tr("更多操作", "More options"),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(s.tr("页内查找与替换", "Find & Replace")) },
                                leadingIcon = { Icon(Icons.Default.FindReplace, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showFindReplace = !showFindReplace
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("字数与统计", "Word Count & Stats")) },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showStatsDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("卡片颜色", "Card Color")) },
                                leadingIcon = { Icon(Icons.Default.ColorLens, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showColorDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("标签管理 (${currentNote?.tags?.size ?: 0})", "Tags (${currentNote?.tags?.size ?: 0})")) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showTagsDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("设置提醒", "Set Reminder")) },
                                leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showReminderDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("存为模板", "Save as Template")) },
                                leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showSaveTemplateDialog = true
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentNote?.isPinned == true) s.tr("取消置顶", "Unpin")
                                        else s.tr("置顶笔记", "Pin Memo")
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    currentNote?.let { viewModel.setNotePinned(it.id, !it.isPinned) }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentNote?.isStarred == true) s.tr("取消星标", "Remove Star")
                                        else s.tr("加入星标", "Star Memo")
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (currentNote?.isStarred == true) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    currentNote?.let { viewModel.setNoteStarred(it.id, !it.isStarred) }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (currentNote?.isPrivate == true) s.tr("移出私密空间", "Remove from Private Vault")
                                        else s.tr("移入私密空间", "Move to Private Vault")
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    currentNote?.let {
                                        viewModel.setNotePrivate(it.id, !it.isPrivate)
                                        Toast.makeText(
                                            context,
                                            if (!it.isPrivate) {
                                                s.tr("已移入私密空间", "Moved to Private Vault")
                                            } else {
                                                s.tr("已移出私密空间", "Removed from Private Vault")
                                            },
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(s.tr("关联内容 (${links.size})", "Linked Items (${links.size})")) },
                                leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showLinksDialog = true
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(s.tr("导出与分享", "Export & Share")) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    latestFlush()
                                    showExportDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (isReadMode) {
                FloatingActionButton(
                    onClick = {
                        isReadMode = false
                        if (noteType == NoteType.MEMO_MD) {
                            mdPreviewMode = false
                        } else {
                            val target = blocks.lastOrNull { isEditableTextBlock(it) } ?: blocks.firstOrNull()
                            if (target != null && isEditableTextBlock(target)) {
                                requestFocusOnBlock(target.id, moveCursorToEnd = true)
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Edit, contentDescription = s.edit)
                }
            }
        },
        bottomBar = {
            if (!isReadMode) {
                if (noteType == NoteType.MEMO_RICH) {
                    RichEditorBottomToolbar(
                        activeBlock = blocks.firstOrNull { it.id == activeBlockId },
                        isRecording = voiceState.isRecording,
                        onBlockStyle = { applyBlockStyle(it) },
                        onInsertDivider = { insertBlockAfterActive(RichBlock.Divider()) },
                        onInlineFormat = { toggleInlineFormat(it) },
                        onPickImages = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onTakePhoto = {
                            val file = viewModel.mediaStorage.newCameraTempFile()
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        onToggleVoice = {
                            if (voiceState.isRecording) {
                                VoiceRecordingService.stop(context)
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val outFile = viewModel.mediaStorage.newAudioOutputFile()
                                    VoiceRecordingService.start(context, outFile.absolutePath)
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        onInsertSketch = {
                            editingSketchBlockId = null
                            editingSketchAssetId = null
                            sketchInitialDoc = SketchDocument()
                            showSketchDialog = true
                        },
                        onInsertLinkCard = { showLinkCardInputDialog = true },
                        onInsertFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                        onInsertTable = {
                            insertBlockAfterActive(
                                RichBlock.TableBlock(
                                    headers = listOf(s.tr("列 1", "Col 1"), s.tr("列 2", "Col 2")),
                                    rows = listOf(listOf("", ""))
                                )
                            )
                        }
                    )
                } else {
                    MarkdownEditorBottomToolbar(
                        isPreview = mdPreviewMode,
                        onTogglePreview = { mdPreviewMode = !mdPreviewMode },
                        onInsertSnippet = { snippet ->
                            pushUndoSnapshot()
                            markdownText = if (markdownText.isEmpty() || markdownText.endsWith("\n")) {
                                markdownText + snippet
                            } else {
                                "$markdownText\n$snippet"
                            }
                            isDirty = true
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (currentNote == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Find & Replace expandable bar
            AnimatedVisibility(visible = showFindReplace) {
                FindReplaceBar(
                    findQuery = findQuery,
                    replaceQuery = replaceQuery,
                    canReplace = !isReadMode && !(noteType == NoteType.MEMO_MD && mdPreviewMode),
                    currentMatch = if (noteType == NoteType.MEMO_MD && mdPreviewMode) {
                        webFindCurrent
                    } else if (textMatches.isEmpty()) 0 else activeMatchIndex + 1,
                    totalMatches = if (noteType == NoteType.MEMO_MD && mdPreviewMode) {
                        webFindTotal
                    } else textMatches.size,
                    onFindChange = {
                        findQuery = it
                        activeMatchIndex = 0
                    },
                    onReplaceChange = { replaceQuery = it },
                    onNextMatch = {
                        if (noteType == NoteType.MEMO_MD && mdPreviewMode) {
                            mdWebController.nextMatch()
                        } else if (textMatches.isNotEmpty()) {
                            activeMatchIndex = (activeMatchIndex + 1) % textMatches.size
                        }
                    },
                    onReplaceOne = { replaceOneMatch() },
                    onReplaceAll = { replaceAllMatches() },
                    onClose = {
                        showFindReplace = false
                        findQuery = ""
                        mdWebController.clearFind()
                    }
                )
            }

            // Live voice recording banner
            AnimatedVisibility(visible = voiceState.isRecording) {
                LiveRecordingBanner(
                    elapsedMs = voiceState.elapsedMs,
                    amplitude = voiceState.amplitudeNormalized,
                    onStop = { VoiceRecordingService.stop(context) }
                )
            }

            // Subtle top color accent strip when note has custom color
            if (currentNote.colorKey != CardColorKey.DEFAULT) {
                val stripColor = CreaminiThemeTokens.colors.cardColors(currentNote.colorKey).strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(stripColor)
                )
            }

            // Main Editor / Reader Content
            if (noteType == NoteType.MEMO_MD) {
                MarkdownNoteContent(
                    title = title,
                    markdownText = markdownText,
                    tags = currentNote.tags,
                    updatedAt = currentNote.updatedAt,
                    charCount = liveCharCount,
                    colorKey = currentNote.colorKey,
                    isReadMode = isReadMode,
                    isPreviewMode = mdPreviewMode || isReadMode,
                    cssThemeVars = cssThemeVars,
                    preferences = preferences,
                    controller = mdWebController,
                    bodyFocusRequester = mdBodyFocusRequester,
                    onTitleChange = { newTitle ->
                        pushUndoSnapshot()
                        title = newTitle
                        isDirty = true
                    },
                    onMarkdownChange = { newMd ->
                        pushUndoSnapshot()
                        markdownText = newMd
                        isDirty = true
                    },
                    onTapBlankCanvas = {
                        if (isReadMode) {
                            isReadMode = false
                            mdPreviewMode = false
                        }
                        runCatching { mdBodyFocusRequester.requestFocus() }
                        keyboardController?.show()
                    },
                    onOpenColorPicker = { showColorDialog = true },
                    onOpenTags = { showTagsDialog = true },
                    onFindResult = { cur, tot ->
                        webFindCurrent = cur
                        webFindTotal = tot
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                RichNoteContent(
                    title = title,
                    blocks = blocks,
                    tags = currentNote.tags,
                    updatedAt = currentNote.updatedAt,
                    charCount = liveCharCount,
                    colorKey = currentNote.colorKey,
                    isReadMode = isReadMode,
                    findQuery = if (showFindReplace) findQuery else "",
                    preferences = preferences,
                    sketchRefreshNonce = sketchRefreshNonce,
                    focusRequesterFor = { id -> focusRequesters.getOrPut(id) { FocusRequester() } },
                    moveCursorToEndBlockId = pendingMoveCursorToEndBlockId,
                    onConsumedMoveCursorToEnd = { pendingMoveCursorToEndBlockId = null },
                    onTitleChange = { newTitle ->
                        pushUndoSnapshot()
                        title = newTitle
                        isDirty = true
                    },
                    onEnterEditMode = { blockId ->
                        isReadMode = false
                        if (blockId != null) {
                            requestFocusOnBlock(blockId, moveCursorToEnd = false)
                        } else {
                            activeBlockId = null
                        }
                    },
                    onOpenColorPicker = { showColorDialog = true },
                    onOpenTags = { showTagsDialog = true },
                    onBlockFocused = { blockId -> activeBlockId = blockId },
                    onSelectionChanged = { range -> activeSelection = range },
                    onBlockTextChanged = { idx, newText ->
                        val oldBlock = blocks.getOrNull(idx) ?: return@RichNoteContent
                        if (blockTextOf(oldBlock) == newText) return@RichNoteContent
                        pushUndoSnapshot()
                        // If user pressed Enter in Bullet / Ordered / Checklist, spawn next item seamlessly
                        val isListType = oldBlock is RichBlock.BulletItem ||
                            oldBlock is RichBlock.OrderedItem ||
                            oldBlock is RichBlock.ChecklistItem
                        if (isListType && newText.contains('\n')) {
                            val parts = newText.split('\n', limit = 2)
                            val updatedCurrent = withUpdatedBlockText(oldBlock, parts[0])
                            val nextItem: RichBlock = when (oldBlock) {
                                is RichBlock.BulletItem -> RichBlock.BulletItem(text = parts[1])
                                is RichBlock.OrderedItem -> RichBlock.OrderedItem(index = oldBlock.index + 1, text = parts[1])
                                is RichBlock.ChecklistItem -> RichBlock.ChecklistItem(text = parts[1])
                                else -> RichBlock.Paragraph(text = parts[1])
                            }
                            val mutable = blocks.toMutableList()
                            mutable[idx] = updatedCurrent
                            mutable.add(idx + 1, nextItem)
                            blocks = renumberOrderedLists(mutable)
                            requestFocusOnBlock(nextItem.id, moveCursorToEnd = false)
                        } else {
                            blocks = blocks.toMutableList().apply {
                                this[idx] = withUpdatedBlockText(oldBlock, newText)
                            }
                        }
                        isDirty = true
                    },
                    onToggleChecklist = { idx, checked ->
                        val blk = blocks.getOrNull(idx) as? RichBlock.ChecklistItem ?: return@RichNoteContent
                        pushUndoSnapshot()
                        val mutable = blocks.toMutableList()
                        mutable[idx] = blk.copy(checked = checked)
                        blocks = if (preferences.autoSinkCheckedMemoTodos) {
                            sinkCheckedChecklistItems(mutable)
                        } else {
                            mutable
                        }
                        isDirty = true
                    },
                    onConvertChecklistToTodo = { text ->
                        viewModel.convertChecklistLineToTodo(noteId, text)
                        Toast.makeText(context, s.tr("已转为待办事项", "Converted to todo"), Toast.LENGTH_SHORT).show()
                    },
                    onUpdateImageCaption = { idx, caption ->
                        val blk = blocks.getOrNull(idx) as? RichBlock.ImageBlock ?: return@RichNoteContent
                        blocks = blocks.toMutableList().apply { this[idx] = blk.copy(caption = caption) }
                        isDirty = true
                    },
                    onOpenImageFullscreen = { path, caption ->
                        fullscreenImagePath = path
                        fullscreenImageCaption = caption
                    },
                    onEditSketch = { sketchBlock ->
                        scope.launch {
                            val loadedDoc = viewModel.mediaStorage.loadSketchDocument(sketchBlock.vectorJsonPath)
                            editingSketchBlockId = sketchBlock.id
                            editingSketchAssetId = sketchBlock.assetId
                            sketchInitialDoc = loadedDoc
                            showSketchDialog = true
                        }
                    },
                    onOpenLink = { url ->
                        runCatching { uriHandler.openUri(url) }
                            .onFailure { Toast.makeText(context, s.tr("无法打开链接", "Unable to open link"), Toast.LENGTH_SHORT).show() }
                    },
                    onOpenFileAttachment = { fileBlock ->
                        runCatching {
                            val file = File(fileBlock.localPath)
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, fileBlock.mimeType.ifBlank { "*/*" })
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, fileBlock.fileName))
                        }.onFailure {
                            Toast.makeText(
                                context,
                                s.tr("未找到可打开此附件的应用", "No app found to open this file"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onUpdateTable = { idx, updatedTable ->
                        pushUndoSnapshot()
                        blocks = blocks.toMutableList().apply { this[idx] = updatedTable }
                        isDirty = true
                    },
                    onDeleteBlock = { idx ->
                        pushUndoSnapshot()
                        val mutable = blocks.toMutableList()
                        if (idx in mutable.indices) {
                            mutable.removeAt(idx)
                        }
                        blocks = renumberOrderedLists(mutable.ifEmpty { listOf(RichBlock.Paragraph()) })
                        isDirty = true
                    },
                    onTapBlankCanvas = { handleTapRichBlankCanvas() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Fullscreen Pinch-to-Zoom Image Viewer Dialog
    fullscreenImagePath?.let { imgPath ->
        FullscreenImageViewerDialog(
            imagePath = imgPath,
            caption = fullscreenImageCaption,
            onDismiss = { fullscreenImagePath = null }
        )
    }

    // Sketchpad Dialog (new or re-edit existing vector sketch)
    if (showSketchDialog) {
        SketchpadDialog(
            initialDocument = sketchInitialDoc,
            onDismiss = { showSketchDialog = false },
            onSave = { doc, bitmap ->
                showSketchDialog = false
                scope.launch {
                    runCatching {
                        viewModel.saveSketchBlock(noteId, doc, bitmap, editingSketchAssetId)
                    }.onSuccess { savedSketch ->
                        val targetBlockId = editingSketchBlockId
                        if (targetBlockId != null) {
                            pushUndoSnapshot()
                            blocks = blocks.map { blk ->
                                if (blk.id == targetBlockId) savedSketch.copy(id = targetBlockId) else blk
                            }
                            sketchRefreshNonce++
                            isDirty = true
                        } else {
                            insertBlockAfterActive(savedSketch)
                        }
                    }.onFailure {
                        Toast.makeText(context, s.tr("保存涂鸦失败", "Failed to save sketch"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Link Card Input Dialog
    if (showLinkCardInputDialog) {
        var urlInput by remember { mutableStateOf("https://") }
        var loading by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!loading) showLinkCardInputDialog = false },
            title = { Text(s.tr("插入链接卡片", "Insert Link Card")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !loading && urlInput.trim().length > 4,
                    onClick = {
                        loading = true
                        scope.launch {
                            val normalized = if (urlInput.startsWith("http://") || urlInput.startsWith("https://")) {
                                urlInput.trim()
                            } else {
                                "https://${urlInput.trim()}"
                            }
                            runCatching { viewModel.createLinkCardBlock(normalized) }
                                .onSuccess { card ->
                                    insertBlockAfterActive(card)
                                    showLinkCardInputDialog = false
                                }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        s.tr("创建链接卡片失败", "Failed to create link card"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            loading = false
                        }
                    }
                ) { Text(s.tr("插入", "Insert")) }
            },
            dismissButton = {
                TextButton(
                    enabled = !loading,
                    onClick = { showLinkCardInputDialog = false }
                ) { Text(s.cancel) }
            }
        )
    }

    // Note Stats Dialog
    if (showStatsDialog && currentNote != null) {
        val plain = remember(title, blocks, markdownText, noteType) {
            if (noteType == NoteType.MEMO_RICH) RichDocConverter.toPlainText(RichDocument(blocks = blocks))
            else RichDocConverter.stripMarkdownForPreview(markdownText)
        }
        val stats = remember(title, plain, blocks, noteType) {
            computeNoteStats(title, plain, if (noteType == NoteType.MEMO_RICH) blocks.size else plain.lines().count { it.isNotBlank() })
        }
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            title = { Text(s.tr("字数与文档统计", "Word Count & Stats")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatLine(s.tr("词 / 字数", "Words"), "${stats.wordCount}")
                    StatLine(s.tr("总字符数（不含空白）", "Characters (no spaces)"), "${stats.nonWhitespaceChars}")
                    StatLine(s.tr("总字符数（含空白）", "Characters (with spaces)"), "${stats.totalChars}")
                    StatLine(s.tr("段落 / 区块数", "Paragraphs / Blocks"), "${stats.paragraphCount}")
                    StatLine(
                        s.tr("预计阅读时间", "Reading Time"),
                        s.tr("约 ${stats.estimatedMinutes} 分钟", "~${stats.estimatedMinutes} min")
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    StatLine(s.tr("创建时间", "Created"), fmt.format(Date(currentNote.createdAt)))
                    StatLine(s.tr("最后修改", "Modified"), fmt.format(Date(currentNote.updatedAt)))
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialog = false }) { Text(s.close) }
            }
        )
    }

    // Card Color Picker Dialog
    if (showColorDialog && currentNote != null) {
        AlertDialog(
            onDismissRequest = { showColorDialog = false },
            title = { Text(s.tr("选择卡片颜色", "Choose Card Color")) },
            text = {
                CardColorPickerRow(
                    selectedKey = currentNote.colorKey,
                    onColorSelected = { key ->
                        viewModel.setNoteColor(currentNote.id, key)
                        showColorDialog = false
                    },
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = { showColorDialog = false }) { Text(s.done) }
            }
        )
    }

    // Tags Management Dialog
    if (showTagsDialog && currentNote != null) {
        NoteTagsDialog(
            noteTags = currentNote.tags,
            allTags = listState.tags,
            onAddTag = { name -> viewModel.addTagToNote(currentNote.id, name) },
            onRemoveTag = { tagId -> viewModel.removeTagFromNote(currentNote.id, tagId) },
            onDismiss = { showTagsDialog = false }
        )
    }

    // Set Memo Reminder Dialog
    if (showReminderDialog && currentNote != null) {
        MemoReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSchedule = { triggerAtMillis ->
                latestFlush()
                val toRemind = buildCurrentNoteForSave() ?: currentNote
                viewModel.setNoteReminder(toRemind, triggerAtMillis)
                val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(triggerAtMillis))
                Toast.makeText(
                    context,
                    s.tr("已设置提醒：$fmt", "Reminder set: $fmt"),
                    Toast.LENGTH_SHORT
                ).show()
                showReminderDialog = false
            }
        )
    }

    // Save as Template Dialog
    if (showSaveTemplateDialog && currentNote != null) {
        var tplName by remember { mutableStateOf(title.ifBlank { s.tr("自定义模板", "Custom Template") }) }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text(s.tr("存为自定义模板", "Save as Custom Template")) },
            text = {
                OutlinedTextField(
                    value = tplName,
                    onValueChange = { tplName = it },
                    label = { Text(s.tr("模板名称", "Template Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = tplName.isNotBlank(),
                    onClick = {
                        val snapNote = buildCurrentNoteForSave() ?: currentNote
                        viewModel.saveAsTemplate(snapNote, tplName)
                        Toast.makeText(
                            context,
                            s.tr("已保存模板「${tplName.trim()}」", "Template \"${tplName.trim()}\" saved"),
                            Toast.LENGTH_SHORT
                        ).show()
                        showSaveTemplateDialog = false
                    }
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text(s.cancel) }
            }
        )
    }

    // Linked Items Dialog
    if (showLinksDialog) {
        AlertDialog(
            onDismissRequest = { showLinksDialog = false },
            title = { Text(s.tr("双向关联内容 (${links.size})", "Linked Items (${links.size})")) },
            text = {
                if (links.isEmpty()) {
                    Text(
                        text = s.tr(
                            "暂无关联条目。将清单行转为待办后会自动建立双向关联。",
                            "No linked items yet. Converting a checklist item to a todo creates a two-way link automatically."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        links.forEach { link ->
                            val (otherType, otherId) = resolveOtherSide(link, noteId)
                            CreaminiCard(
                                onClick = {
                                    showLinksDialog = false
                                    onNavigateToItem(otherType, otherId)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${linkItemTypeLabel(otherType, s)} · ${otherId.take(8)}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = s.tr("打开", "Open"),
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLinksDialog = false }) { Text(s.close) }
            }
        )
    }

    // Export Dialog
    if (showExportDialog && currentNote != null) {
        val exportNote = buildCurrentNoteForSave() ?: currentNote
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(s.tr("导出与分享", "Export & Share")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExportActionRow(
                        icon = Icons.Default.ContentCopy,
                        label = s.tr("复制纯文本", "Copy Plain Text"),
                        onClick = {
                            NoteExporter.copyPlainText(context, exportNote)
                            Toast.makeText(context, s.tr("已复制纯文本", "Plain text copied"), Toast.LENGTH_SHORT).show()
                            showExportDialog = false
                        }
                    )
                    ExportActionRow(
                        icon = Icons.Default.Share,
                        label = s.tr("分享纯文本", "Share Plain Text"),
                        onClick = {
                            NoteExporter.sharePlainText(context, exportNote)
                            showExportDialog = false
                        }
                    )
                    ExportActionRow(
                        icon = Icons.Default.Description,
                        label = s.tr("导出 Markdown (.md)", "Export Markdown (.md)"),
                        onClick = {
                            NoteExporter.shareMarkdownFile(context, exportNote)
                            showExportDialog = false
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ExportActionRow(
                        icon = Icons.Default.PictureAsPdf,
                        label = s.tr("导出 PDF / 打印（当前主题）", "Export PDF / Print (Current Theme)"),
                        onClick = {
                            NoteExporter.printOrExportPdf(context, exportNote, cssThemeVars)
                            showExportDialog = false
                        }
                    )
                    ExportActionRow(
                        icon = Icons.Default.PictureAsPdf,
                        label = s.tr("导出 PDF / 打印（纯白纸张）", "Export PDF / Print (White Paper)"),
                        onClick = {
                            val whiteVars = toCssThemeVariables(
                                resolved = ResolvedTheme.LIGHT,
                                bodyFontSizeSp = preferences.bodyFontSizeSp,
                                lineHeightMultiplier = preferences.lineHeightMultiplier,
                                highlightColorKey = preferences.highlightColorKey,
                                applyHighlightAsAppAccent = preferences.applyHighlightAsAppAccent,
                                coloredHeadings = preferences.markdownSettings.coloredHeadings,
                                customHeadingColors = preferences.markdownSettings.headingColors
                            )
                            NoteExporter.printOrExportPdf(context, exportNote, whiteVars)
                            showExportDialog = false
                        }
                    )
                    ExportActionRow(
                        icon = Icons.Default.PictureAsPdf,
                        label = s.tr("导出 PDF / 打印（奶油纸张）", "Export PDF / Print (Cream Paper)"),
                        onClick = {
                            val creamVars = toCssThemeVariables(
                                resolved = ResolvedTheme.CREAM,
                                bodyFontSizeSp = preferences.bodyFontSizeSp,
                                lineHeightMultiplier = preferences.lineHeightMultiplier,
                                highlightColorKey = preferences.highlightColorKey,
                                applyHighlightAsAppAccent = preferences.applyHighlightAsAppAccent,
                                coloredHeadings = preferences.markdownSettings.coloredHeadings,
                                customHeadingColors = preferences.markdownSettings.headingColors
                            )
                            NoteExporter.printOrExportPdf(context, exportNote, creamVars)
                            showExportDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text(s.close) }
            }
        )
    }
}

@Composable
private fun ExportActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FindReplaceBar(
    findQuery: String,
    replaceQuery: String,
    canReplace: Boolean,
    currentMatch: Int,
    totalMatches: Int,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onNextMatch: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = onFindChange,
                    placeholder = { Text(s.tr("查找内容...", "Find..."), style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                if (totalMatches > 0) {
                    HighlightedTextBadge(text = "$currentMatch/$totalMatches")
                } else {
                    Text(
                        text = "$currentMatch/$totalMatches",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onNextMatch, enabled = totalMatches > 0, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = s.tr("下一个", "Next"))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = s.tr("关闭查找", "Close search"))
                }
            }
            if (canReplace) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = onReplaceChange,
                        placeholder = { Text(s.tr("替换为...", "Replace with..."), style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onReplaceOne,
                        enabled = totalMatches > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text(s.tr("替换", "Replace")) }
                    TextButton(
                        onClick = onReplaceAll,
                        enabled = totalMatches > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text(s.tr("全部替换", "All")) }
                }
            }
        }
    }
}

@Composable
private fun LiveRecordingBanner(
    elapsedMs: Long,
    amplitude: Float,
    onStop: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.tr("正在录音 · ${formatDurationMs(elapsedMs)}", "Recording · ${formatDurationMs(elapsedMs)}"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { amplitude.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.2f)
                )
            }
            OutlinedButton(
                onClick = onStop,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.tr("停止并插入", "Stop & Insert"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorMetadataStrip(
    updatedAt: Long,
    charCount: Int,
    colorKey: CardColorKey,
    tags: List<Tag>,
    isReadMode: Boolean,
    onOpenColorPicker: () -> Unit,
    onOpenTags: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val extColors = CreaminiThemeTokens.colors
    val formattedTime = remember(updatedAt, s.isEn) { formatEditorTimestamp(updatedAt, s.isEn) }
    val chipBg = if (extColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val marker = extColors.cardColors(colorKey)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = s.tr("$charCount 字", "$charCount chars"),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )

            Spacer(Modifier.weight(1f))

            // Subtle clickable card color swatch dot
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenColorPicker
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(marker.strip)
            )

            if (tags.isEmpty() && !isReadMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = chipBg,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.clickable(onClick = onOpenTags)
                ) {
                    Text(
                        text = s.tr("+ 标签", "+ Tag"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tags.forEach { tag ->
                    TagChip(
                        tag = tag.name,
                        onClick = if (!isReadMode) onOpenTags else null
                    )
                }
                if (!isReadMode) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable(onClick = onOpenTags)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = s.tr("添加标签", "Add tag"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownNoteContent(
    title: String,
    markdownText: String,
    tags: List<Tag>,
    updatedAt: Long,
    charCount: Int,
    colorKey: CardColorKey,
    isReadMode: Boolean,
    isPreviewMode: Boolean,
    cssThemeVars: Map<String, Any>,
    preferences: AppPreferences,
    controller: MarkdownWebController,
    bodyFocusRequester: FocusRequester,
    onTitleChange: (String) -> Unit,
    onMarkdownChange: (String) -> Unit,
    onTapBlankCanvas: () -> Unit,
    onOpenColorPicker: () -> Unit,
    onOpenTags: () -> Unit,
    onFindResult: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val isEnglish = CreaminiThemeTokens.isEnglish
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (!isPreviewMode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapBlankCanvas
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    readOnly = isReadMode,
                    textStyle = titleStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                s.tr("输入标题...", "Title..."),
                                style = titleStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                EditorMetadataStrip(
                    updatedAt = updatedAt,
                    charCount = charCount,
                    colorKey = colorKey,
                    tags = tags,
                    isReadMode = isReadMode,
                    onOpenColorPicker = onOpenColorPicker,
                    onOpenTags = onOpenTags
                )
                Spacer(Modifier.height(14.dp))
                BasicTextField(
                    value = markdownText,
                    onValueChange = onMarkdownChange,
                    readOnly = isReadMode,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = preferences.bodyFontSizeSp.sp,
                        lineHeight = (preferences.bodyFontSizeSp * preferences.lineHeightMultiplier).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        if (markdownText.isEmpty()) {
                            Text(
                                s.tr("在此编写 Markdown 内容…", "Write Markdown here…"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 420.dp)
                        .focusRequester(bodyFocusRequester)
                )
            }
        } else {
            val fullMarkdown = remember(title, markdownText) {
                if (title.isNotBlank() && !markdownText.trimStart().startsWith("# ")) {
                    "# $title\n\n$markdownText"
                } else {
                    markdownText
                }
            }
            OfflineMarkdownReaderWebView(
                markdown = fullMarkdown,
                annotations = emptyList(),
                themeCssVars = cssThemeVars,
                initialScrollProgress = 0f,
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                markdownSettings = preferences.markdownSettings,
                isEnglish = isEnglish,
                onTocReady = { _, _ -> },
                onScrollProgress = { _, _ -> },
                onFindResult = onFindResult,
                onSelectionChanged = {},
                onAnnotationClicked = {},
                onMermaidZoom = {}
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RichNoteContent(
    title: String,
    blocks: List<RichBlock>,
    tags: List<Tag>,
    updatedAt: Long,
    charCount: Int,
    colorKey: CardColorKey,
    isReadMode: Boolean,
    findQuery: String,
    preferences: AppPreferences,
    sketchRefreshNonce: Int,
    focusRequesterFor: (String) -> FocusRequester,
    moveCursorToEndBlockId: String?,
    onConsumedMoveCursorToEnd: () -> Unit,
    onTitleChange: (String) -> Unit,
    onEnterEditMode: (String?) -> Unit,
    onOpenColorPicker: () -> Unit,
    onOpenTags: () -> Unit,
    onBlockFocused: (String) -> Unit,
    onSelectionChanged: (TextRange) -> Unit,
    onBlockTextChanged: (Int, String) -> Unit,
    onToggleChecklist: (Int, Boolean) -> Unit,
    onConvertChecklistToTodo: (String) -> Unit,
    onUpdateImageCaption: (Int, String) -> Unit,
    onOpenImageFullscreen: (String, String) -> Unit,
    onEditSketch: (RichBlock.SketchBlock) -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenFileAttachment: (RichBlock.FileAttachmentBlock) -> Unit,
    onUpdateTable: (Int, RichBlock.TableBlock) -> Unit,
    onDeleteBlock: (Int) -> Unit,
    onTapBlankCanvas: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val extColors = CreaminiThemeTokens.colors
    val bodySp = preferences.bodyFontSizeSp
    val lineHeightSp = bodySp * preferences.lineHeightMultiplier
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )
    val quoteBg = if (extColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBlankCanvas
            ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Title block
        item(key = "editor_title") {
            if (isReadMode) {
                if (title.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            text = title,
                            style = titleStyle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onEnterEditMode(null) }
                        )
                    }
                }
            } else {
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    textStyle = titleStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                s.tr("输入标题...", "Title..."),
                                style = titleStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Editorial metadata sub-header (date, live char count, card color dot, tags, hairline divider)
        item(key = "editor_metadata") {
            EditorMetadataStrip(
                updatedAt = updatedAt,
                charCount = charCount,
                colorKey = colorKey,
                tags = tags,
                isReadMode = isReadMode,
                onOpenColorPicker = onOpenColorPicker,
                onOpenTags = onOpenTags
            )
        }

        // Rich blocks
        itemsIndexed(blocks, key = { _, blk -> blk.id }) { index, block ->
            when (block) {
                is RichBlock.Paragraph -> {
                    RichTextBlockRow(
                        blockId = block.id,
                        text = block.text,
                        spans = block.spans,
                        placeholder = if (index == 0) {
                            s.tr(
                                "开始记录灵感，或点击下方工具栏添加清单与媒体…",
                                "Start writing, or use the bar below to add lists & media…"
                            )
                        } else {
                            ""
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = bodySp.sp,
                            lineHeight = lineHeightSp.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        isReadMode = isReadMode,
                        findQuery = findQuery,
                        focusRequester = focusRequesterFor(block.id),
                        moveCursorToEnd = moveCursorToEndBlockId == block.id,
                        onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                        minTouchHeightDp = if (index == 0 && !isReadMode) 48 else 0,
                        onEnterEditMode = { onEnterEditMode(block.id) },
                        onFocused = { onBlockFocused(block.id) },
                        onSelectionChanged = onSelectionChanged,
                        onTextChanged = { onBlockTextChanged(index, it) }
                    )
                }

                is RichBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    }.copy(color = MaterialTheme.colorScheme.onBackground)
                    RichTextBlockRow(
                        blockId = block.id,
                        text = block.text,
                        spans = block.spans,
                        placeholder = s.tr("标题 H${block.level}", "Heading H${block.level}"),
                        textStyle = headingStyle,
                        isReadMode = isReadMode,
                        findQuery = findQuery,
                        focusRequester = focusRequesterFor(block.id),
                        moveCursorToEnd = moveCursorToEndBlockId == block.id,
                        onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                        onEnterEditMode = { onEnterEditMode(block.id) },
                        onFocused = { onBlockFocused(block.id) },
                        onSelectionChanged = onSelectionChanged,
                        onTextChanged = { onBlockTextChanged(index, it) }
                    )
                }

                is RichBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(quoteBg)
                            .padding(vertical = 10.dp, horizontal = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 24.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            RichTextBlockRow(
                                blockId = block.id,
                                text = block.text,
                                spans = block.spans,
                                placeholder = s.tr("引用内容...", "Quote..."),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = bodySp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                isReadMode = isReadMode,
                                findQuery = findQuery,
                                focusRequester = focusRequesterFor(block.id),
                                moveCursorToEnd = moveCursorToEndBlockId == block.id,
                                onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                                onEnterEditMode = { onEnterEditMode(block.id) },
                                onFocused = { onBlockFocused(block.id) },
                                onSelectionChanged = onSelectionChanged,
                                onTextChanged = { onBlockTextChanged(index, it) }
                            )
                        }
                    }
                }

                is RichBlock.BulletItem -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = bodySp.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            RichTextBlockRow(
                                blockId = block.id,
                                text = block.text,
                                spans = block.spans,
                                placeholder = s.tr("列表项...", "List item..."),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = bodySp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                isReadMode = isReadMode,
                                findQuery = findQuery,
                                focusRequester = focusRequesterFor(block.id),
                                moveCursorToEnd = moveCursorToEndBlockId == block.id,
                                onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                                onEnterEditMode = { onEnterEditMode(block.id) },
                                onFocused = { onBlockFocused(block.id) },
                                onSelectionChanged = onSelectionChanged,
                                onTextChanged = { onBlockTextChanged(index, it) }
                            )
                        }
                    }
                }

                is RichBlock.OrderedItem -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${block.index}.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = bodySp.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            RichTextBlockRow(
                                blockId = block.id,
                                text = block.text,
                                spans = block.spans,
                                placeholder = s.tr("编号项...", "Numbered item..."),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = bodySp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                isReadMode = isReadMode,
                                findQuery = findQuery,
                                focusRequester = focusRequesterFor(block.id),
                                moveCursorToEnd = moveCursorToEndBlockId == block.id,
                                onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                                onEnterEditMode = { onEnterEditMode(block.id) },
                                onFocused = { onBlockFocused(block.id) },
                                onSelectionChanged = onSelectionChanged,
                                onTextChanged = { onBlockTextChanged(index, it) }
                            )
                        }
                    }
                }

                is RichBlock.ChecklistItem -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = block.checked,
                            onCheckedChange = { onToggleChecklist(index, it) },
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            RichTextBlockRow(
                                blockId = block.id,
                                text = block.text,
                                spans = block.spans,
                                placeholder = s.tr("待办事项...", "Checklist item..."),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = bodySp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    color = if (block.checked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    },
                                    textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                isReadMode = isReadMode,
                                findQuery = findQuery,
                                focusRequester = focusRequesterFor(block.id),
                                moveCursorToEnd = moveCursorToEndBlockId == block.id,
                                onConsumedMoveCursorToEnd = onConsumedMoveCursorToEnd,
                                onEnterEditMode = { onEnterEditMode(block.id) },
                                onFocused = { onBlockFocused(block.id) },
                                onSelectionChanged = onSelectionChanged,
                                onTextChanged = { onBlockTextChanged(index, it) }
                            )
                        }
                        if (block.text.isNotBlank()) {
                            AssistChip(
                                onClick = { onConvertChecklistToTodo(block.text) },
                                label = { Text(s.tr("转待办", "To Todo"), style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.TaskAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }

                is RichBlock.Divider -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        if (!isReadMode) {
                            IconButton(onClick = { onDeleteBlock(index) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = s.tr("删除分割线", "Remove divider"),
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is RichBlock.ImageBlock -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = File(block.localPath),
                                contentDescription = block.caption.ifBlank { s.tr("图片", "Image") },
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenImageFullscreen(block.localPath, block.caption) }
                            )
                            if (!isReadMode) {
                                IconButton(
                                    onClick = { onDeleteBlock(index) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = s.tr("删除图片", "Remove image"), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (!isReadMode) {
                            BasicTextField(
                                value = block.caption,
                                onValueChange = { onUpdateImageCaption(index, it) },
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                decorationBox = { inner ->
                                    if (block.caption.isEmpty()) {
                                        Text(
                                            s.tr("添加图片说明...", "Add image caption..."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    inner()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 4.dp)
                            )
                        } else if (block.caption.isNotBlank()) {
                            Text(
                                text = block.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                            )
                        }
                    }
                }

                is RichBlock.AudioBlock -> {
                    AudioBlockCard(
                        block = block,
                        isReadMode = isReadMode,
                        onDelete = { onDeleteBlock(index) }
                    )
                }

                is RichBlock.SketchBlock -> {
                    val sketchCtx = LocalContext.current
                    val sketchReq = remember(block.previewPath, sketchRefreshNonce) {
                        ImageRequest.Builder(sketchCtx)
                            .data(File(block.previewPath))
                            .memoryCacheKey("${block.previewPath}#$sketchRefreshNonce")
                            .build()
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        CreaminiCard(
                            onClick = { onEditSketch(block) },
                            contentPadding = PaddingValues(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AsyncImage(
                                model = sketchReq,
                                contentDescription = s.tr("手写涂鸦", "Sketch"),
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = s.tr("手写涂鸦 · 点击可继续编辑", "Sketch · Tap to edit"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!isReadMode) {
                            IconButton(
                                onClick = { onDeleteBlock(index) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = s.tr("删除涂鸦", "Remove sketch"), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                is RichBlock.LinkCardBlock -> {
                    CreaminiCard(
                        onClick = { onOpenLink(block.url) },
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!block.faviconUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = block.faviconUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                            } else {
                                Icon(
                                    Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.title?.takeIf { it.isNotBlank() } ?: block.url,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!block.description.isNullOrBlank()) {
                                    Text(
                                        text = block.description!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = block.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isReadMode) {
                                IconButton(onClick = { onDeleteBlock(index) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = s.tr("删除链接", "Remove link"), modifier = Modifier.size(16.dp))
                                }
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = s.tr("打开链接", "Open link"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                is RichBlock.FileAttachmentBlock -> {
                    CreaminiCard(
                        onClick = { onOpenFileAttachment(block) },
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatFileSize(block.sizeBytes)} · ${block.mimeType.substringAfterLast('/')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isReadMode) {
                                IconButton(onClick = { onDeleteBlock(index) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = s.tr("删除附件", "Remove attachment"), modifier = Modifier.size(16.dp))
                                }
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = s.tr("打开附件", "Open file"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                is RichBlock.TableBlock -> {
                    InlineEditableTableBlock(
                        table = block,
                        isReadMode = isReadMode,
                        onTableChange = { onUpdateTable(index, it) },
                        onDelete = { onDeleteBlock(index) }
                    )
                }
            }
        }

        // Zero-ripple generous blank canvas below the last block so tapping anywhere immediately enters writing
        item(key = "editor_bottom_spacer") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isReadMode) 120.dp else 380.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapBlankCanvas
                    )
            )
        }
    }
}

@Composable
private fun RichTextBlockRow(
    blockId: String,
    text: String,
    spans: List<TextSpanStyle>,
    placeholder: String,
    textStyle: TextStyle,
    isReadMode: Boolean,
    findQuery: String,
    focusRequester: FocusRequester,
    moveCursorToEnd: Boolean,
    onConsumedMoveCursorToEnd: () -> Unit,
    minTouchHeightDp: Int = 0,
    onEnterEditMode: () -> Unit,
    onFocused: () -> Unit,
    onSelectionChanged: (TextRange) -> Unit,
    onTextChanged: (String) -> Unit
) {
    val highlightBg = CreaminiThemeTokens.colors.activeHighlight.softBg
    val findHighlightBg = CreaminiThemeTokens.colors.warning.copy(alpha = 0.45f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val uriHandler = LocalUriHandler.current

    if (isReadMode) {
        if (text.isBlank()) return
        val annotated = remember(text, spans, findQuery, highlightBg, findHighlightBg, primaryColor) {
            buildRichAnnotatedString(
                text = text,
                spans = spans,
                highlightColor = highlightBg,
                findQuery = findQuery,
                findHighlightColor = findHighlightBg,
                linkColor = primaryColor,
                enableUrls = true,
                onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } }
            )
        }
        SelectionContainer {
            Text(
                text = annotated,
                style = textStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onEnterEditMode() }
            )
        }
    } else {
        var tfv by remember(blockId) { mutableStateOf(TextFieldValue(text)) }
        if (tfv.text != text) {
            val clampedStart = tfv.selection.start.coerceIn(0, text.length)
            val clampedEnd = tfv.selection.end.coerceIn(0, text.length)
            tfv = tfv.copy(text = text, selection = TextRange(clampedStart, clampedEnd))
        }
        LaunchedEffect(moveCursorToEnd) {
            if (moveCursorToEnd) {
                tfv = tfv.copy(selection = TextRange(tfv.text.length))
                onSelectionChanged(tfv.selection)
                onConsumedMoveCursorToEnd()
            }
        }

        val visualTransformation = remember(spans, findQuery, highlightBg, findHighlightBg, primaryColor) {
            VisualTransformation { input ->
                val styled = buildRichAnnotatedString(
                    text = input.text,
                    spans = spans,
                    highlightColor = highlightBg,
                    findQuery = findQuery,
                    findHighlightColor = findHighlightBg,
                    linkColor = primaryColor,
                    enableUrls = false,
                    onOpenUrl = {}
                )
                TransformedText(styled, OffsetMapping.Identity)
            }
        }

        BasicTextField(
            value = tfv,
            onValueChange = { updated ->
                tfv = updated
                onSelectionChanged(updated.selection)
                if (updated.text != text) {
                    onTextChanged(updated.text)
                }
            },
            textStyle = textStyle,
            visualTransformation = visualTransformation,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                if (text.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                        )
                    )
                }
                inner()
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (minTouchHeightDp > 0) Modifier.defaultMinSize(minHeight = minTouchHeightDp.dp)
                    else Modifier
                )
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onFocused()
                        onSelectionChanged(tfv.selection)
                    }
                }
        )
    }
}

@Composable
private fun AudioBlockCard(
    block: RichBlock.AudioBlock,
    isReadMode: Boolean,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val s = CreaminiThemeTokens.strings
    var mediaPlayer by remember(block.localPath) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(block.localPath) { mutableStateOf(false) }
    var positionMs by remember(block.localPath) { mutableLongStateOf(0L) }
    var totalDurationMs by remember(block.localPath) {
        mutableLongStateOf(block.durationMs.coerceAtLeast(1000L))
    }
    var playbackSpeed by remember(block.localPath) { mutableFloatStateOf(1.0f) }

    DisposableEffect(block.localPath) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isActive && isPlaying) {
            val mp = mediaPlayer
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying) {
                        positionMs = mp.currentPosition.toLong()
                        if (mp.duration > 0) totalDurationMs = mp.duration.toLong()
                    } else {
                        isPlaying = false
                    }
                }
            }
            delay(200L)
        }
    }

    fun togglePlayPause() {
        val file = File(block.localPath)
        if (!file.exists()) {
            Toast.makeText(context, s.tr("音频文件不存在", "Audio file not found"), Toast.LENGTH_SHORT).show()
            return
        }
        val mp = mediaPlayer ?: MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            totalDurationMs = duration.toLong().coerceAtLeast(block.durationMs).coerceAtLeast(1000L)
            setOnCompletionListener {
                isPlaying = false
                positionMs = 0L
                runCatching { seekTo(0) }
            }
        }.also { mediaPlayer = it }

        if (isPlaying) {
            runCatching { mp.pause() }
            isPlaying = false
        } else {
            runCatching {
                mp.playbackParams = mp.playbackParams.setSpeed(playbackSpeed)
                mp.start()
                isPlaying = true
            }.onFailure {
                Toast.makeText(context, s.tr("播放失败", "Playback failed"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun cycleSpeed() {
        playbackSpeed = when (playbackSpeed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        mediaPlayer?.let { mp ->
            runCatching {
                val wasPlaying = mp.isPlaying
                mp.playbackParams = mp.playbackParams.setSpeed(playbackSpeed)
                if (!wasPlaying && mp.isPlaying) mp.pause()
            }
        }
    }

    CreaminiCard(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = { togglePlayPause() },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) s.tr("暂停", "Pause") else s.tr("播放", "Play"),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = block.title.ifBlank { s.tr("语音记录", "Voice Memo") },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatDurationMs(positionMs)} / ${formatDurationMs(totalDurationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                    onValueChange = { newPos ->
                        positionMs = newPos.toLong()
                        runCatching { mediaPlayer?.seekTo(newPos.toInt()) }
                    },
                    valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable { cycleSpeed() }
            ) {
                Text(
                    text = "${playbackSpeed}x",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }

            if (!isReadMode) {
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = s.tr("删除语音", "Remove audio"), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun InlineEditableTableBlock(
    table: RichBlock.TableBlock,
    isReadMode: Boolean,
    onTableChange: (RichBlock.TableBlock) -> Unit,
    onDelete: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val cols = maxOf(table.headers.size, table.rows.maxOfOrNull { it.size } ?: 1, 1)
    val normHeaders = List(cols) { c -> table.headers.getOrElse(c) { "" } }
    val normRows = table.rows.map { r -> List(cols) { c -> r.getOrElse(c) { "" } } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        if (!isReadMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    Icons.Default.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.weight(1f))
                TableMiniAction(s.tr("+行", "+Row")) {
                    onTableChange(table.copy(headers = normHeaders, rows = normRows + listOf(List(cols) { "" })))
                }
                TableMiniAction(s.tr("-行", "-Row"), enabled = normRows.size > 1) {
                    onTableChange(table.copy(headers = normHeaders, rows = normRows.dropLast(1)))
                }
                TableMiniAction(s.tr("+列", "+Col")) {
                    onTableChange(
                        table.copy(
                            headers = normHeaders + s.tr("列 ${cols + 1}", "Col ${cols + 1}"),
                            rows = normRows.map { it + "" }
                        )
                    )
                }
                TableMiniAction(s.tr("-列", "-Col"), enabled = cols > 1) {
                    onTableChange(
                        table.copy(
                            headers = normHeaders.dropLast(1),
                            rows = normRows.map { it.dropLast(1) }
                        )
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.Close, contentDescription = s.tr("删除表格", "Remove table"), modifier = Modifier.size(14.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            // Header row
            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                normHeaders.forEachIndexed { colIdx, cellVal ->
                    TableCellBox(
                        value = cellVal,
                        isHeader = true,
                        isReadMode = isReadMode,
                        onValueChange = { updated ->
                            val newHeaders = normHeaders.toMutableList().apply { this[colIdx] = updated }
                            onTableChange(table.copy(headers = newHeaders, rows = normRows))
                        }
                    )
                }
            }
            // Body rows
            normRows.forEachIndexed { rowIdx, row ->
                Row {
                    row.forEachIndexed { colIdx, cellVal ->
                        TableCellBox(
                            value = cellVal,
                            isHeader = false,
                            isReadMode = isReadMode,
                            onValueChange = { updated ->
                                val newRows = normRows.mapIndexed { rIdx, r ->
                                    if (rIdx == rowIdx) r.toMutableList().apply { this[colIdx] = updated }
                                    else r
                                }
                                onTableChange(table.copy(headers = normHeaders, rows = newRows))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableMiniAction(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun TableCellBox(
    value: String,
    isHeader: Boolean,
    isReadMode: Boolean,
    onValueChange: (String) -> Unit
) {
    val style = MaterialTheme.typography.bodySmall.copy(
        fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface
    )
    Box(
        modifier = Modifier
            .width(116.dp)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        if (isReadMode) {
            Text(text = value.ifBlank { " " }, style = style)
        } else {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = style,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RichEditorBottomToolbar(
    activeBlock: RichBlock?,
    isRecording: Boolean,
    onBlockStyle: (BlockStyleTarget) -> Unit,
    onInsertDivider: () -> Unit,
    onInlineFormat: (InlineFormatType) -> Unit,
    onPickImages: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleVoice: () -> Unit,
    onInsertSketch: () -> Unit,
    onInsertLinkCard: () -> Unit,
    onInsertFile: () -> Unit,
    onInsertTable: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Block styles
                ToolbarTextButton("H1", selected = (activeBlock as? RichBlock.Heading)?.level == 1) {
                    onBlockStyle(BlockStyleTarget.H1)
                }
                ToolbarTextButton("H2", selected = (activeBlock as? RichBlock.Heading)?.level == 2) {
                    onBlockStyle(BlockStyleTarget.H2)
                }
                ToolbarTextButton("H3", selected = (activeBlock as? RichBlock.Heading)?.level == 3) {
                    onBlockStyle(BlockStyleTarget.H3)
                }
                ToolbarTextButton(s.tr("正文", "Body"), selected = activeBlock is RichBlock.Paragraph) {
                    onBlockStyle(BlockStyleTarget.PARAGRAPH)
                }
                ToolbarIconBtn(Icons.Default.FormatQuote, s.tr("引用", "Quote"), selected = activeBlock is RichBlock.Quote) {
                    onBlockStyle(BlockStyleTarget.QUOTE)
                }
                ToolbarIconBtn(
                    Icons.AutoMirrored.Filled.FormatListBulleted,
                    s.tr("无序列表", "Bulleted list"),
                    selected = activeBlock is RichBlock.BulletItem
                ) { onBlockStyle(BlockStyleTarget.BULLET) }
                ToolbarIconBtn(
                    Icons.Default.FormatListNumbered,
                    s.tr("有序列表", "Numbered list"),
                    selected = activeBlock is RichBlock.OrderedItem
                ) { onBlockStyle(BlockStyleTarget.ORDERED) }
                ToolbarIconBtn(
                    Icons.Default.CheckBox,
                    s.tr("待办清单", "Checklist"),
                    selected = activeBlock is RichBlock.ChecklistItem
                ) { onBlockStyle(BlockStyleTarget.CHECKLIST) }
                ToolbarIconBtn(Icons.Default.HorizontalRule, s.tr("分割线", "Divider"), onClick = onInsertDivider)

                ToolbarVerticalDivider()

                // Inline styles
                ToolbarIconBtn(Icons.Default.FormatBold, s.tr("加粗", "Bold")) { onInlineFormat(InlineFormatType.BOLD) }
                ToolbarIconBtn(Icons.Default.FormatItalic, s.tr("斜体", "Italic")) { onInlineFormat(InlineFormatType.ITALIC) }
                ToolbarIconBtn(Icons.Default.FormatUnderlined, s.tr("下划线", "Underline")) { onInlineFormat(InlineFormatType.UNDERLINE) }
                ToolbarIconBtn(Icons.Default.FormatStrikethrough, s.tr("删除线", "Strikethrough")) { onInlineFormat(InlineFormatType.STRIKETHROUGH) }
                ToolbarIconBtn(Icons.Default.Highlight, s.tr("高亮", "Highlight")) { onInlineFormat(InlineFormatType.HIGHLIGHT) }

                ToolbarVerticalDivider()

                // Multimedia insert actions
                ToolbarIconBtn(Icons.Default.Image, s.tr("相册图片", "Insert image"), onClick = onPickImages)
                ToolbarIconBtn(Icons.Default.CameraAlt, s.tr("拍照", "Take photo"), onClick = onTakePhoto)
                ToolbarIconBtn(
                    icon = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isRecording) s.tr("停止录音", "Stop recording") else s.tr("语音录音", "Record audio"),
                    selected = isRecording,
                    tintOverride = if (isRecording) MaterialTheme.colorScheme.error else null,
                    onClick = onToggleVoice
                )
                ToolbarIconBtn(Icons.Default.Brush, s.tr("手写涂鸦", "Sketchpad"), onClick = onInsertSketch)
                ToolbarIconBtn(Icons.Default.Link, s.tr("链接卡片", "Link card"), onClick = onInsertLinkCard)
                ToolbarIconBtn(Icons.Default.AttachFile, s.tr("文件附件", "Attach file"), onClick = onInsertFile)
                ToolbarIconBtn(Icons.Default.TableChart, s.tr("插入表格", "Insert table"), onClick = onInsertTable)
            }
        }
    }
}

@Composable
private fun MarkdownEditorBottomToolbar(
    isPreview: Boolean,
    onTogglePreview: () -> Unit,
    onInsertSnippet: (String) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ToolbarTextButton(
                    if (isPreview) s.tr("源码", "Source") else s.tr("预览", "Preview"),
                    selected = isPreview,
                    onClick = onTogglePreview
                )
                if (!isPreview) {
                    ToolbarVerticalDivider()
                    ToolbarTextButton("#", onClick = { onInsertSnippet("# ") })
                    ToolbarTextButton("##", onClick = { onInsertSnippet("## ") })
                    ToolbarTextButton("B", onClick = { onInsertSnippet(s.tr("**粗体**", "**bold**")) })
                    ToolbarTextButton("I", onClick = { onInsertSnippet(s.tr("*斜体*", "*italic*")) })
                    ToolbarTextButton(s.tr("待办", "Task"), onClick = { onInsertSnippet("- [ ] ") })
                    ToolbarTextButton(s.tr("引用", "Quote"), onClick = { onInsertSnippet("> ") })
                    ToolbarTextButton(s.tr("代码", "Code"), onClick = { onInsertSnippet("```\n\n```") })
                    ToolbarTextButton(s.tr("分割线", "Rule"), onClick = { onInsertSnippet("---\n") })
                }
            }
        }
    }
}

@Composable
private fun ToolbarTextButton(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ToolbarIconBtn(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean = false,
    tintOverride: Color? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tintOverride
                    ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolbarVerticalDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 5.dp)
            .width(1.dp)
            .height(18.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    )
}

@Composable
private fun FullscreenImageViewerDialog(
    imagePath: String,
    caption: String,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        } else {
                            Offset.Zero
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
        ) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = caption.ifBlank { s.tr("大图预览", "Image preview") },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(Icons.Default.Close, contentDescription = s.close, tint = Color.White)
            }

            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteTagsDialog(
    noteTags: List<Tag>,
    allTags: List<Tag>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = CreaminiThemeTokens.strings
    var input by remember { mutableStateOf("") }
    val attachedIds = remember(noteTags) { noteTags.map { it.id }.toSet() }
    val suggestions = remember(allTags, attachedIds) { allTags.filter { it.id !in attachedIds } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.tr("管理标签", "Manage Tags")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text(s.tr("添加新标签", "Add new tag")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = input.isNotBlank(),
                        onClick = {
                            onAddTag(input.trim())
                            input = ""
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = s.add)
                    }
                }

                if (noteTags.isNotEmpty()) {
                    Text(s.tr("已添加标签", "Current Tags"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        noteTags.forEach { tag ->
                            TagChip(
                                tag = tag.name,
                                selected = true,
                                onRemove = { onRemoveTag(tag.id) }
                            )
                        }
                    }
                }

                if (suggestions.isNotEmpty()) {
                    Text(s.tr("已有标签", "Existing Tags"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { tag ->
                            TagChip(
                                tag = tag.name,
                                onClick = { onAddTag(tag.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.done) }
        }
    )
}

@Composable
private fun MemoReminderDialog(
    onDismiss: () -> Unit,
    onSchedule: (Long) -> Unit
) {
    val context = LocalContext.current
    val s = CreaminiThemeTokens.strings
    val now = System.currentTimeMillis()

    val tonightMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
    }
    val tomorrowMorningMillis = remember {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.tr("设置备忘提醒", "Set Memo Reminder")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReminderPresetRow(s.tr("15 分钟后", "In 15 minutes")) { onSchedule(now + 15 * 60_000L) }
                ReminderPresetRow(s.tr("1 小时后", "In 1 hour")) { onSchedule(now + 60 * 60_000L) }
                ReminderPresetRow(s.tr("今晚 20:00", "Tonight at 20:00")) { onSchedule(tonightMillis) }
                ReminderPresetRow(s.tr("明早 09:00", "Tomorrow at 09:00")) { onSchedule(tomorrowMorningMillis) }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ReminderPresetRow(s.tr("自定义日期与时间...", "Custom date & time...")) {
                    val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 2) }
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    val chosen = Calendar.getInstance().apply {
                                        set(year, month, day, hour, minute, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                    if (chosen > System.currentTimeMillis()) {
                                        onSchedule(chosen)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            s.tr("请选择未来的提醒时间", "Please choose a future time"),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                true
                            ).show()
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
private fun ReminderPresetRow(
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

// =========================================================================
// Rich Block & Text Formatting Helpers
// =========================================================================

private val URL_REGEX = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+")

private fun buildRichAnnotatedString(
    text: String,
    spans: List<TextSpanStyle>,
    highlightColor: Color,
    findQuery: String,
    findHighlightColor: Color,
    linkColor: Color,
    enableUrls: Boolean,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    append(text)
    for (span in spans) {
        val s = span.start.coerceIn(0, text.length)
        val e = span.end.coerceIn(0, text.length)
        if (s >= e) continue
        val decs = buildList {
            if (span.underline) add(TextDecoration.Underline)
            if (span.strikethrough) add(TextDecoration.LineThrough)
        }
        val decoration = when (decs.size) {
            0 -> null
            1 -> decs.first()
            else -> TextDecoration.combine(decs)
        }
        addStyle(
            style = SpanStyle(
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
                textDecoration = decoration,
                background = if (!span.highlightColorKey.isNullOrBlank()) highlightColor else Color.Unspecified
            ),
            start = s,
            end = e
        )
    }

    if (enableUrls) {
        URL_REGEX.findAll(text).forEach { m ->
            val url = m.value
            addLink(
                url = LinkAnnotation.Url(
                    url = url,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        )
                    ),
                    linkInteractionListener = { _ -> onOpenUrl(url) }
                ),
                start = m.range.first,
                end = m.range.last + 1
            )
        }
    }

    if (findQuery.isNotBlank()) {
        var idx = text.indexOf(findQuery, startIndex = 0, ignoreCase = true)
        while (idx >= 0) {
            addStyle(
                style = SpanStyle(background = findHighlightColor, fontWeight = FontWeight.SemiBold),
                start = idx,
                end = (idx + findQuery.length).coerceAtMost(text.length)
            )
            idx = text.indexOf(findQuery, startIndex = idx + findQuery.length.coerceAtLeast(1), ignoreCase = true)
        }
    }
}

private fun toggleSpanInRange(
    existing: List<TextSpanStyle>,
    start: Int,
    end: Int,
    format: InlineFormatType
): List<TextSpanStyle> {
    val result = existing.toMutableList()
    val exactIdx = result.indexOfFirst { it.start == start && it.end == end }
    if (exactIdx >= 0) {
        val cur = result[exactIdx]
        val updated = when (format) {
            InlineFormatType.BOLD -> cur.copy(bold = !cur.bold)
            InlineFormatType.ITALIC -> cur.copy(italic = !cur.italic)
            InlineFormatType.UNDERLINE -> cur.copy(underline = !cur.underline)
            InlineFormatType.STRIKETHROUGH -> cur.copy(strikethrough = !cur.strikethrough)
            InlineFormatType.HIGHLIGHT -> cur.copy(
                highlightColorKey = if (cur.highlightColorKey.isNullOrBlank()) "yellow" else null
            )
        }
        val isEmpty = !updated.bold && !updated.italic && !updated.underline &&
            !updated.strikethrough && updated.highlightColorKey.isNullOrBlank() && updated.textColorKey.isNullOrBlank()
        if (isEmpty) result.removeAt(exactIdx) else result[exactIdx] = updated
    } else {
        result.add(
            TextSpanStyle(
                start = start,
                end = end,
                bold = format == InlineFormatType.BOLD,
                italic = format == InlineFormatType.ITALIC,
                underline = format == InlineFormatType.UNDERLINE,
                strikethrough = format == InlineFormatType.STRIKETHROUGH,
                highlightColorKey = if (format == InlineFormatType.HIGHLIGHT) "yellow" else null
            )
        )
    }
    return result
}

private fun isEditableTextBlock(block: RichBlock): Boolean = when (block) {
    is RichBlock.Paragraph,
    is RichBlock.Heading,
    is RichBlock.Quote,
    is RichBlock.BulletItem,
    is RichBlock.OrderedItem,
    is RichBlock.ChecklistItem -> true
    else -> false
}

private fun formatEditorTimestamp(millis: Long, isEn: Boolean): String {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    return if (isEn) {
        val pattern = if (dt.year == today.year) "MMM d · HH:mm" else "MMM d, yyyy · HH:mm"
        dt.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
    } else {
        val pattern = if (dt.year == today.year) "M月d日 HH:mm" else "yyyy年M月d日 HH:mm"
        dt.format(DateTimeFormatter.ofPattern(pattern, Locale.CHINA))
    }
}

private fun blockTextOf(block: RichBlock): String? = when (block) {
    is RichBlock.Paragraph -> block.text
    is RichBlock.Heading -> block.text
    is RichBlock.Quote -> block.text
    is RichBlock.BulletItem -> block.text
    is RichBlock.OrderedItem -> block.text
    is RichBlock.ChecklistItem -> block.text
    else -> null
}

private fun blockSpansOf(block: RichBlock): List<TextSpanStyle> = when (block) {
    is RichBlock.Paragraph -> block.spans
    is RichBlock.Heading -> block.spans
    is RichBlock.Quote -> block.spans
    is RichBlock.BulletItem -> block.spans
    is RichBlock.OrderedItem -> block.spans
    is RichBlock.ChecklistItem -> block.spans
    else -> emptyList()
}

private fun withUpdatedBlockText(block: RichBlock, newText: String): RichBlock {
    val clampedSpans = blockSpansOf(block).mapNotNull { s ->
        val ns = s.start.coerceIn(0, newText.length)
        val ne = s.end.coerceIn(0, newText.length)
        if (ns < ne) s.copy(start = ns, end = ne) else null
    }
    return when (block) {
        is RichBlock.Paragraph -> block.copy(text = newText, spans = clampedSpans)
        is RichBlock.Heading -> block.copy(text = newText, spans = clampedSpans)
        is RichBlock.Quote -> block.copy(text = newText, spans = clampedSpans)
        is RichBlock.BulletItem -> block.copy(text = newText, spans = clampedSpans)
        is RichBlock.OrderedItem -> block.copy(text = newText, spans = clampedSpans)
        is RichBlock.ChecklistItem -> block.copy(text = newText, spans = clampedSpans)
        else -> block
    }
}

private fun withUpdatedBlockSpans(block: RichBlock, spans: List<TextSpanStyle>): RichBlock = when (block) {
    is RichBlock.Paragraph -> block.copy(spans = spans)
    is RichBlock.Heading -> block.copy(spans = spans)
    is RichBlock.Quote -> block.copy(spans = spans)
    is RichBlock.BulletItem -> block.copy(spans = spans)
    is RichBlock.OrderedItem -> block.copy(spans = spans)
    is RichBlock.ChecklistItem -> block.copy(spans = spans)
    else -> block
}

private fun isBlockEmpty(block: RichBlock): Boolean = when (block) {
    is RichBlock.Paragraph -> block.text.isBlank()
    is RichBlock.Heading -> block.text.isBlank()
    is RichBlock.Quote -> block.text.isBlank()
    is RichBlock.BulletItem -> block.text.isBlank()
    is RichBlock.OrderedItem -> block.text.isBlank()
    is RichBlock.ChecklistItem -> block.text.isBlank()
    else -> false
}

private fun renumberOrderedLists(blocks: List<RichBlock>): List<RichBlock> {
    var counter = 0
    return blocks.map { blk ->
        if (blk is RichBlock.OrderedItem) {
            counter++
            blk.copy(index = counter)
        } else {
            counter = 0
            blk
        }
    }
}

/**
 * Sinks checked ChecklistItems to the bottom of each contiguous checklist group.
 */
private fun sinkCheckedChecklistItems(blocks: List<RichBlock>): List<RichBlock> {
    val result = mutableListOf<RichBlock>()
    var i = 0
    while (i < blocks.size) {
        if (blocks[i] is RichBlock.ChecklistItem) {
            val group = mutableListOf<RichBlock.ChecklistItem>()
            while (i < blocks.size && blocks[i] is RichBlock.ChecklistItem) {
                group.add(blocks[i] as RichBlock.ChecklistItem)
                i++
            }
            result.addAll(group.filter { !it.checked })
            result.addAll(group.filter { it.checked })
        } else {
            result.add(blocks[i])
            i++
        }
    }
    return result
}

private fun computeTextMatches(
    query: String,
    noteType: NoteType,
    title: String,
    blocks: List<RichBlock>,
    markdownText: String
): List<TextMatchLocation> {
    if (query.isBlank()) return emptyList()
    val matches = mutableListOf<TextMatchLocation>()
    fun scan(targetIndex: Int, text: String) {
        var idx = text.indexOf(query, startIndex = 0, ignoreCase = true)
        while (idx >= 0) {
            matches.add(TextMatchLocation(targetIndex, idx, idx + query.length))
            idx = text.indexOf(query, startIndex = idx + query.length.coerceAtLeast(1), ignoreCase = true)
        }
    }
    scan(-1, title)
    if (noteType == NoteType.MEMO_MD) {
        scan(-2, markdownText)
    } else {
        blocks.forEachIndexed { i, blk ->
            blockTextOf(blk)?.let { scan(i, it) }
        }
    }
    return matches
}

private data class NoteStats(
    val wordCount: Int,
    val totalChars: Int,
    val nonWhitespaceChars: Int,
    val paragraphCount: Int,
    val estimatedMinutes: Int
)

private fun computeNoteStats(title: String, plainText: String, paragraphCount: Int): NoteStats {
    val combined = if (title.isBlank()) plainText else "$title\n$plainText"
    val cjkCount = combined.count { ch ->
        val code = ch.code
        code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF || code in 0x3040..0x30FF
    }
    val latinWords = Regex("[A-Za-z0-9_]+").findAll(combined).count()
    val words = cjkCount + latinWords
    val nonWs = combined.count { !it.isWhitespace() }
    val minutes = ((words + 249) / 250).coerceAtLeast(1)
    return NoteStats(
        wordCount = words,
        totalChars = combined.length,
        nonWhitespaceChars = nonWs,
        paragraphCount = paragraphCount.coerceAtLeast(1),
        estimatedMinutes = minutes
    )
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "${bytes} B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

private fun resolveOtherSide(link: ItemLink, currentNoteId: String): Pair<LinkItemType, String> {
    return if (link.sourceType == LinkItemType.MEMO && link.sourceId == currentNoteId) {
        link.targetType to link.targetId
    } else {
        link.sourceType to link.sourceId
    }
}

private fun linkItemTypeLabel(type: LinkItemType, s: CreaminiStrings): String = when (type) {
    LinkItemType.MEMO -> s.tabMemo
    LinkItemType.AI_CHAT -> s.tabAiChat
    LinkItemType.TODO -> s.tabTodo
    LinkItemType.EVENT -> s.tr("日程事件", "Event")
}
