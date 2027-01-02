package com.creamini.app.feature.aichat

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.markdown.MarkdownImportUtils
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.designsystem.i18n.resolveIsEnglish
import com.creamini.core.model.AiAnnotation
import com.creamini.core.model.AiModelPresets
import com.creamini.core.model.Folder
import com.creamini.core.model.FolderScope
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.TodoItem
import com.creamini.core.model.newUuid
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject

data class DuplicateImportPrompt(
    val fileName: String,
    val existingNote: Note,
    val incomingTitle: String,
    val incomingContent: String,
    val incomingModel: String
)

data class AiChatListUiState(
    val chats: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val availableModels: List<String> = emptyList(),
    val customModels: List<String> = emptyList(),
    val allModelOptions: List<String> = AiModelPresets.DEFAULT_MODELS,
    val selectedModelFilter: String? = null,
    val selectedFolderId: String? = null,
    val duplicatePrompt: DuplicateImportPrompt? = null,
    val importStatusMessage: String? = null
)

@HiltViewModel
class AiChatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noteRepo: NoteRepository,
    private val todoRepo: TodoRepository,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    private val selectedModel = MutableStateFlow<String?>(null)
    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val duplicatePrompt = MutableStateFlow<DuplicateImportPrompt?>(null)
    private val importStatusMessage = MutableStateFlow<String?>(null)

    val listState: StateFlow<AiChatListUiState> = combine(
        noteRepo.observeAiChats(),
        noteRepo.observeFolders(FolderScope.AI_CHAT),
        prefsRepo.preferencesFlow,
        combine(selectedModel, selectedFolderId) { m, f -> m to f },
        combine(duplicatePrompt, importStatusMessage) { d, msg -> d to msg }
    ) { chats, folders, prefs, (model, folderId), (dup, msg) ->
        val noteModels = chats
            .mapNotNull { it.aiModelTag?.trim()?.takeIf { s -> s.isNotBlank() } }
            .distinct()
            .sorted()
        val customModels = prefs.customAiModels
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        val allOptions = (AiModelPresets.DEFAULT_MODELS + customModels + noteModels)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        val filtered = chats
            .filter { model == null || it.aiModelTag.equals(model, ignoreCase = true) }
            .filter { folderId == null || it.folderId == folderId }
        AiChatListUiState(
            chats = filtered,
            folders = folders,
            availableModels = noteModels,
            customModels = customModels,
            allModelOptions = allOptions,
            selectedModelFilter = model,
            selectedFolderId = folderId,
            duplicatePrompt = dup,
            importStatusMessage = msg
        )
    }.catch {
        emit(AiChatListUiState())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiChatListUiState())

    private suspend fun isEnglish(): Boolean {
        val prefs = prefsRepo.current()
        val locales = context.resources.configuration.locales
        val sysLang = if (!locales.isEmpty) locales.get(0).language else Locale.getDefault().language
        return resolveIsEnglish(prefs.language, sysLang)
    }

    private suspend fun tr(zh: String, en: String): String = if (isEnglish()) en else zh

    fun selectModelFilter(model: String?) { selectedModel.value = model }
    fun selectFolder(id: String?) { selectedFolderId.value = id }
    fun clearImportStatus() { importStatusMessage.value = null }

    fun addCustomModel(name: String) {
        val clean = name.trim().take(24)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.update { prefs ->
                val exists = prefs.customAiModels.any { it.equals(clean, ignoreCase = true) } ||
                    AiModelPresets.DEFAULT_MODELS.any { it.equals(clean, ignoreCase = true) }
                if (exists) {
                    prefs
                } else {
                    prefs.copy(customAiModels = (prefs.customAiModels + clean).distinctBy { it.lowercase() })
                }
            }
        }
    }

    fun removeCustomModel(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        if (selectedModel.value.equals(clean, ignoreCase = true)) {
            selectedModel.value = null
        }
        viewModelScope.launch {
            prefsRepo.update { prefs ->
                prefs.copy(
                    customAiModels = prefs.customAiModels.filterNot { it.equals(clean, ignoreCase = true) }
                )
            }
        }
    }

    fun createFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { noteRepo.upsertFolder(Folder(name = clean, scope = FolderScope.AI_CHAT)) }
    }

    fun importSingleOrMultipleUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var imported = 0
            var skippedDup = 0
            var tooLarge = 0
            var failed = 0
            for (uri in uris) {
                when (importSingleUriInternal(uri, askOnDuplicate = uris.size == 1)) {
                    ImportOutcome.IMPORTED -> imported++
                    ImportOutcome.DUPLICATE_SKIPPED -> skippedDup++
                    ImportOutcome.TOO_LARGE -> tooLarge++
                    ImportOutcome.AWAITING_CONFIRM -> return@launch
                    ImportOutcome.FAILED -> failed++
                }
            }
            importStatusMessage.value = when {
                uris.size == 1 && tooLarge == 1 -> tr(
                    zh = "文件过大（超过 25 MB），建议拆分后导入",
                    en = "File is too large (over 25 MB). Please split it before importing."
                )
                uris.size == 1 && failed == 1 -> tr(
                    zh = "导入失败：无法读取文件或内容为空",
                    en = "Import failed: unable to read file or file is empty"
                )
                else -> {
                    val zhParts = buildList {
                        add("成功 $imported 篇")
                        if (skippedDup > 0) add("跳过重复 $skippedDup 篇")
                        if (tooLarge > 0) add("超过 25 MB 跳过 $tooLarge 篇")
                        if (failed > 0) add("失败 $failed 篇")
                    }
                    val enParts = buildList {
                        add("$imported imported")
                        if (skippedDup > 0) add("$skippedDup duplicates skipped")
                        if (tooLarge > 0) add("$tooLarge skipped (>25 MB)")
                        if (failed > 0) add("$failed failed")
                    }
                    tr(
                        zh = "导入完成：${zhParts.joinToString("，")}",
                        en = "Import complete: ${enParts.joinToString(", ")}"
                    )
                }
            }
        }
    }

    fun importFolderTree(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mdUris = mutableListOf<Uri>()
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                collectMarkdownFromTree(treeUri, rootDocId, mdUris)
                var imported = 0
                var dupCount = 0
                var tooLargeCount = 0
                var failedCount = 0
                for (u in mdUris) {
                    when (importSingleUriInternal(u, askOnDuplicate = false)) {
                        ImportOutcome.IMPORTED -> imported++
                        ImportOutcome.DUPLICATE_SKIPPED -> dupCount++
                        ImportOutcome.TOO_LARGE -> tooLargeCount++
                        ImportOutcome.FAILED -> failedCount++
                        ImportOutcome.AWAITING_CONFIRM -> Unit
                    }
                }
                val zhExtra = buildList {
                    if (dupCount > 0) add("跳过重复 $dupCount 篇")
                    if (tooLargeCount > 0) add("超 25 MB 跳过 $tooLargeCount 篇")
                    if (failedCount > 0) add("失败 $failedCount 篇")
                }
                val enExtra = buildList {
                    if (dupCount > 0) add("$dupCount duplicates skipped")
                    if (tooLargeCount > 0) add("$tooLargeCount >25 MB skipped")
                    if (failedCount > 0) add("$failedCount failed")
                }
                importStatusMessage.value = tr(
                    zh = "文件夹扫描完成：导入 $imported 篇 .md" + if (zhExtra.isNotEmpty()) "（${zhExtra.joinToString("，")}）" else "",
                    en = "Folder scan complete: $imported .md imported" + if (enExtra.isNotEmpty()) " (${enExtra.joinToString(", ")})" else ""
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                importStatusMessage.value = tr(
                    zh = "文件夹导入失败：${err.localizedMessage ?: "无法访问所选目录"}",
                    en = "Folder import failed: ${err.localizedMessage ?: "Unable to read folder"}"
                )
            }
        }
    }

    private fun collectMarkdownFromTree(treeUri: Uri, parentDocId: String, out: MutableList<Uri>) {
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: ""
                    val mime = cursor.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        collectMarkdownFromTree(treeUri, docId, out)
                    } else if (name.endsWith(".md", ignoreCase = true) || name.endsWith(".markdown", ignoreCase = true)) {
                        out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    }
                }
            }
        }
    }

    private enum class ImportOutcome { IMPORTED, DUPLICATE_SKIPPED, TOO_LARGE, AWAITING_CONFIRM, FAILED }

    private sealed interface LimitedReadResult {
        data class Success(val bytes: ByteArray) : LimitedReadResult
        data object TooLarge : LimitedReadResult
    }

    private fun readBytesLimited(input: InputStream, maxBytes: Int = MAX_IMPORT_BYTES): LimitedReadResult {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return LimitedReadResult.TooLarge
            out.write(buffer, 0, read)
        }
        return LimitedReadResult.Success(out.toByteArray())
    }

    private suspend fun importSingleUriInternal(uri: Uri, askOnDuplicate: Boolean): ImportOutcome =
        withContext(Dispatchers.IO) {
            runCatching {
                val readResult = context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBytesLimited(stream, MAX_IMPORT_BYTES)
                } ?: return@runCatching ImportOutcome.FAILED

                val bytes = when (readResult) {
                    is LimitedReadResult.TooLarge -> return@runCatching ImportOutcome.TOO_LARGE
                    is LimitedReadResult.Success -> readResult.bytes
                }

                val fileName = resolveFileName(uri)
                val content = MarkdownImportUtils.decodeTextBytes(bytes)
                if (content.isBlank()) return@runCatching ImportOutcome.FAILED

                val title = MarkdownImportUtils.extractTitle(content, fileName)
                val model = MarkdownImportUtils.detectAiModel(content, fileName)
                val existing = noteRepo.findDuplicateByHash(content, NoteType.AI_CHAT)

                if (existing != null) {
                    if (askOnDuplicate) {
                        duplicatePrompt.value = DuplicateImportPrompt(fileName, existing, title, content, model)
                        return@runCatching ImportOutcome.AWAITING_CONFIRM
                    }
                    return@runCatching ImportOutcome.DUPLICATE_SKIPPED
                }

                noteRepo.saveNote(
                    Note(
                        id = newUuid(),
                        type = NoteType.AI_CHAT,
                        title = title,
                        contentRaw = content,
                        folderId = selectedFolderId.value,
                        aiModelTag = model
                    )
                )
                ImportOutcome.IMPORTED
            }.getOrElse { err ->
                if (err is CancellationException) throw err
                ImportOutcome.FAILED
            }
        }

    fun resolveDuplicate(overwrite: Boolean, keepBoth: Boolean) {
        val prompt = duplicatePrompt.value ?: return
        duplicatePrompt.value = null
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    when {
                        overwrite -> {
                            noteRepo.saveNote(
                                prompt.existingNote.copy(
                                    title = prompt.incomingTitle,
                                    contentRaw = prompt.incomingContent,
                                    aiModelTag = prompt.incomingModel
                                )
                            )
                            tr(
                                zh = "已覆盖更新：${prompt.incomingTitle}",
                                en = "Overwritten: ${prompt.incomingTitle}"
                            )
                        }
                        keepBoth -> {
                            val copySuffix = tr(" (副本)", " (Copy)")
                            noteRepo.saveNote(
                                Note(
                                    id = newUuid(),
                                    type = NoteType.AI_CHAT,
                                    title = "${prompt.incomingTitle}$copySuffix",
                                    contentRaw = prompt.incomingContent,
                                    folderId = selectedFolderId.value,
                                    aiModelTag = prompt.incomingModel
                                )
                            )
                            tr(
                                zh = "已保留副本导入",
                                en = "Imported as a copy"
                            )
                        }
                        else -> tr(
                            zh = "已跳过重复文件",
                            en = "Skipped duplicate file"
                        )
                    }
                }
            }.onSuccess { message ->
                importStatusMessage.value = message
            }.onFailure { err ->
                if (err is CancellationException) throw err
                importStatusMessage.value = tr(
                    zh = "保存导入记录失败：${err.localizedMessage ?: "未知错误"}",
                    en = "Failed to save imported chat: ${err.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    suspend fun createFromClipboard(text: String): Note? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return runCatching {
            withContext(Dispatchers.IO) {
                val byteLen = clean.toByteArray(Charsets.UTF_8).size
                if (byteLen > MAX_IMPORT_BYTES) {
                    importStatusMessage.value = tr(
                        zh = "剪贴板内容过大（超过 25 MB），建议拆分后导入",
                        en = "Clipboard content is too large (over 25 MB). Please split it before importing."
                    )
                    return@withContext null
                }
                noteRepo.saveNote(
                    Note(
                        id = newUuid(),
                        type = NoteType.AI_CHAT,
                        title = MarkdownImportUtils.extractTitle(clean),
                        contentRaw = clean,
                        folderId = selectedFolderId.value,
                        aiModelTag = MarkdownImportUtils.detectAiModel(clean)
                    )
                )
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            importStatusMessage.value = tr(
                zh = "剪贴板导入失败：${err.localizedMessage ?: "未知错误"}",
                en = "Clipboard import failed: ${err.localizedMessage ?: "Unknown error"}"
            )
            null
        }
    }

    suspend fun createBlankAiChat(): Note {
        val defaultTitle = tr("新 AI 聊天记录", "New AI Chat")
        return noteRepo.saveNote(
            Note(
                id = newUuid(),
                type = NoteType.AI_CHAT,
                title = defaultTitle,
                contentRaw = "## User\n\n\n## Assistant\n\n",
                folderId = selectedFolderId.value,
                aiModelTag = "Gemini"
            )
        )
    }

    // Reader & annotation helpers
    fun observeNote(id: String) = noteRepo.observeNote(id)
    fun observeAnnotations(noteId: String) = noteRepo.observeAnnotations(noteId)
    fun observeLinks(noteId: String) = noteRepo.observeLinksFor(LinkItemType.AI_CHAT, noteId)

    fun saveAiChat(note: Note) {
        viewModelScope.launch { noteRepo.saveNote(note) }
    }

    fun updateReadProgress(noteId: String, progress: Float, anchor: String?) {
        viewModelScope.launch { noteRepo.updateReadProgress(noteId, progress, anchor) }
    }

    fun updateCodeFontScale(scale: Float) {
        val clamped = ((scale.coerceIn(0.65f, 1.85f)) * 20f).toInt() / 20f
        viewModelScope.launch {
            prefsRepo.update { prefs ->
                if (kotlin.math.abs(prefs.markdownSettings.codeFontScale - clamped) < 0.005f) {
                    prefs
                } else {
                    prefs.copy(
                        markdownSettings = prefs.markdownSettings.copy(codeFontScale = clamped)
                    )
                }
            }
        }
    }

    fun addAnnotation(
        noteId: String,
        quoteText: String,
        prefixCtx: String,
        suffixCtx: String,
        startOffset: Int,
        colorKey: String,
        comment: String
    ) {
        val cleanQuote = quoteText.trim()
        if (cleanQuote.isEmpty()) return
        val safeColor = colorKey.trim().lowercase().ifBlank { "yellow" }
        viewModelScope.launch {
            noteRepo.upsertAnnotation(
                AiAnnotation(
                    noteId = noteId,
                    quoteText = cleanQuote,
                    prefixContext = prefixCtx,
                    suffixContext = suffixCtx,
                    startOffset = startOffset.coerceAtLeast(0),
                    highlightColorKey = safeColor,
                    comment = comment
                )
            )
        }
    }

    fun updateAnnotationComment(annotation: AiAnnotation, newComment: String) {
        viewModelScope.launch { noteRepo.upsertAnnotation(annotation.copy(comment = newComment)) }
    }

    fun deleteAnnotation(id: String) {
        viewModelScope.launch { noteRepo.deleteAnnotation(id) }
    }

    fun excerptToMemo(sourceChat: Note, excerpt: String) {
        viewModelScope.launch {
            val sourceLine = tr(
                zh = "摘录自 AI 聊天记录：《${sourceChat.title}》",
                en = "Excerpted from AI Chat: \"${sourceChat.title}\""
            )
            val memoTitle = tr(
                zh = "摘录 · ${sourceChat.title.take(28)}",
                en = "Excerpt · ${sourceChat.title.take(28)}"
            )
            val doc = RichDocument(
                blocks = listOf(
                    RichBlock.Quote(text = excerpt.trim()),
                    RichBlock.Paragraph(text = sourceLine)
                )
            )
            val created = noteRepo.saveNote(
                Note(
                    id = newUuid(),
                    type = NoteType.MEMO_RICH,
                    title = memoTitle,
                    contentRaw = RichDocConverter.encode(doc)
                )
            )
            noteRepo.linkItems(LinkItemType.AI_CHAT, sourceChat.id, LinkItemType.MEMO, created.id)
            importStatusMessage.value = tr(
                zh = "已一键摘录生成新备忘录",
                en = "Excerpt saved as a new memo"
            )
        }
    }

    fun excerptToTodo(sourceChat: Note, excerpt: String) {
        viewModelScope.launch {
            val fallbackTitle = tr("AI 摘录待办", "AI Excerpt Todo")
            val created = todoRepo.upsertTodo(
                TodoItem(
                    title = excerpt.trim().lines().firstOrNull()?.take(80) ?: fallbackTitle,
                    notes = excerpt.trim()
                )
            )
            noteRepo.linkItems(LinkItemType.AI_CHAT, sourceChat.id, LinkItemType.TODO, created.id)
            importStatusMessage.value = tr(
                zh = "已一键转为待办任务",
                en = "Converted to todo item"
            )
        }
    }

    fun reorderChats(reorderedVisibleIds: List<String>) {
        if (reorderedVisibleIds.size < 2) return
        viewModelScope.launch {
            val allChats = noteRepo.observeAiChats().first()
            val visibleSet = reorderedVisibleIds.toSet()
            val replacementIter = reorderedVisibleIds.iterator()
            val finalFullIds = allChats.map { chat ->
                if (chat.id in visibleSet && replacementIter.hasNext()) {
                    replacementIter.next()
                } else {
                    chat.id
                }
            }
            val existingFinal = finalFullIds.toSet()
            val remaining = reorderedVisibleIds.filterNot { it in existingFinal }
            noteRepo.setSortOrders(finalFullIds + remaining)
        }
    }

    fun moveChatToTop(noteId: String) {
        viewModelScope.launch {
            val allChats = noteRepo.observeAiChats().first()
            val target = allChats.firstOrNull { it.id == noteId } ?: return@launch
            val reordered = listOf(target.id) + allChats.filterNot { it.id == noteId }.map { it.id }
            noteRepo.setSortOrders(reordered)
        }
    }

    fun deleteChat(id: String) {
        viewModelScope.launch { noteRepo.softDelete(listOf(id)) }
    }

    fun moveToPrivate(id: String, isPrivate: Boolean) {
        viewModelScope.launch { noteRepo.setPrivate(listOf(id), isPrivate) }
    }

    private fun resolveFileName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return runCatching {
            uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "chat.md"
    }

    private companion object {
        const val MAX_IMPORT_BYTES = 25 * 1024 * 1024
    }
}
