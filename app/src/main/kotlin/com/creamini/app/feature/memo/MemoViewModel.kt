package com.creamini.app.feature.memo

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.markdown.LinkPreviewFetcher
import com.creamini.core.data.markdown.MarkdownImportUtils
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.Folder
import com.creamini.core.model.FolderScope
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteLayoutMode
import com.creamini.core.model.NoteSortOrder
import com.creamini.core.model.NoteTemplate
import com.creamini.core.model.NoteType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.SketchDocument
import com.creamini.core.model.Tag
import com.creamini.core.model.TodoItem
import com.creamini.core.model.newUuid
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

data class MemoListUiState(
    val memos: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val templates: List<NoteTemplate> = emptyList(),
    val archivedNotes: List<Note> = emptyList(),
    val trashNotes: List<Note> = emptyList(),
    val selectedFolderId: String? = null,
    val selectedTagId: String? = null,
    val onlyStarred: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val layoutMode: NoteLayoutMode = NoteLayoutMode.STAGGERED_GRID,
    val sortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
    val hasCrashDraft: Boolean = false
)

@HiltViewModel
class MemoViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noteRepo: NoteRepository,
    private val todoRepo: TodoRepository,
    private val prefsRepo: PreferencesRepository,
    val mediaStorage: MediaStorageManager,
    private val linkPreviewFetcher: LinkPreviewFetcher
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val selectedTagId = MutableStateFlow<String?>(null)
    private val onlyStarred = MutableStateFlow(false)
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val hasCrashDraft = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            hasCrashDraft.value = runCatching { noteRepo.getLatestCrashDraft() != null }.getOrDefault(false)
        }
    }

    val listState: StateFlow<MemoListUiState> = combine(
        noteRepo.observeMemos().catch { emit(emptyList()) },
        noteRepo.observeFolders(FolderScope.MEMO).catch { emit(emptyList()) },
        noteRepo.observeTags().catch { emit(emptyList()) },
        noteRepo.observeTemplates().catch { emit(emptyList()) },
        prefsRepo.preferencesFlow
    ) { memos, folders, tags, templates, prefs ->
        MemoListUiState(
            memos = memos,
            folders = folders,
            tags = tags,
            templates = templates,
            layoutMode = prefs.noteLayoutMode,
            sortOrder = prefs.noteSortOrder
        )
    }.combine(
        combine(selectedFolderId, selectedTagId, onlyStarred, selectedIds, hasCrashDraft) { f, t, s, sel, draft ->
            FilterTuple(f, t, s, sel, draft)
        }
    ) { base, filter ->
        val filtered = base.memos
            .filter { n -> filter.folderId == null || n.folderId == filter.folderId }
            .filter { n -> filter.tagId == null || n.tags.any { it.id == filter.tagId } }
            .filter { n -> !filter.onlyStarred || n.isStarred }
            .let { list ->
                val comparator: Comparator<Note> = when (base.sortOrder) {
                    NoteSortOrder.UPDATED_DESC -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt }
                    NoteSortOrder.CREATED_DESC -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.createdAt }
                    NoteSortOrder.TITLE_ASC -> compareByDescending<Note> { it.isPinned }.thenBy { it.title.lowercase() }
                    NoteSortOrder.MANUAL -> compareByDescending<Note> { it.isPinned }.thenBy { it.sortOrder }
                }
                list.sortedWith(comparator)
            }
        base.copy(
            memos = filtered,
            selectedFolderId = filter.folderId,
            selectedTagId = filter.tagId,
            onlyStarred = filter.onlyStarred,
            selectedIds = filter.selectedIds,
            hasCrashDraft = filter.hasCrashDraft
        )
    }.combine(
        combine(
            noteRepo.observeArchived().catch { emit(emptyList()) },
            noteRepo.observeTrash().catch { emit(emptyList()) }
        ) { a, tr -> a to tr }
    ) { state, (archived, trash) ->
        state.copy(archivedNotes = archived, trashNotes = trash)
    }.catch {
        emit(MemoListUiState())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MemoListUiState())

    private data class FilterTuple(
        val folderId: String?,
        val tagId: String?,
        val onlyStarred: Boolean,
        val selectedIds: Set<String>,
        val hasCrashDraft: Boolean
    )

    fun selectFolder(id: String?) { selectedFolderId.value = id }
    fun selectTag(id: String?) { selectedTagId.value = id }
    fun toggleStarredFilter() { onlyStarred.value = !onlyStarred.value }

    fun toggleSelection(id: String) {
        selectedIds.value = if (id in selectedIds.value) selectedIds.value - id else selectedIds.value + id
    }

    fun clearSelection() { selectedIds.value = emptySet() }

    fun toggleLayoutMode() {
        viewModelScope.launch {
            prefsRepo.update {
                val next = if (it.noteLayoutMode == NoteLayoutMode.STAGGERED_GRID) NoteLayoutMode.SINGLE_LIST else NoteLayoutMode.STAGGERED_GRID
                it.copy(noteLayoutMode = next)
            }
        }
    }

    fun setSortOrder(order: NoteSortOrder) {
        viewModelScope.launch { prefsRepo.update { it.copy(noteSortOrder = order) } }
    }

    fun createFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { noteRepo.upsertFolder(Folder(name = clean, scope = FolderScope.MEMO)) }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch {
            noteRepo.deleteFolder(id)
            if (selectedFolderId.value == id) selectedFolderId.value = null
        }
    }

    suspend fun createBlankMemo(type: NoteType = NoteType.MEMO_RICH): Note {
        val raw = if (type == NoteType.MEMO_RICH) RichDocConverter.encode(RichDocument()) else ""
        return noteRepo.saveNote(
            Note(
                id = newUuid(),
                type = type,
                title = "",
                contentRaw = raw,
                folderId = selectedFolderId.value
            )
        )
    }

    suspend fun createFromTemplate(template: NoteTemplate): Note {
        return noteRepo.saveNote(
            Note(
                id = newUuid(),
                type = template.noteType,
                title = template.titleTemplate,
                contentRaw = template.contentRaw,
                folderId = selectedFolderId.value
            )
        )
    }

    suspend fun recoverCrashDraft(): Note? {
        val draft = noteRepo.getLatestCrashDraft() ?: return null
        val existing = noteRepo.getNote(draft.noteId)
        val type = runCatching { NoteType.valueOf(draft.noteType) }.getOrDefault(NoteType.MEMO_RICH)
        val restored = (existing ?: Note(id = draft.noteId, type = type)).copy(
            title = draft.title,
            contentRaw = draft.contentRaw
        )
        noteRepo.clearDraft(draft.noteId)
        hasCrashDraft.value = false
        return noteRepo.saveNote(restored)
    }

    fun dismissCrashDraft() {
        viewModelScope.launch {
            noteRepo.getLatestCrashDraft()?.let { noteRepo.clearDraft(it.noteId) }
            hasCrashDraft.value = false
        }
    }

    fun batchPin(pinned: Boolean) {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            noteRepo.setPinned(ids, pinned)
            clearSelection()
        }
    }

    fun batchArchive(archived: Boolean) {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            noteRepo.setArchived(ids, archived)
            clearSelection()
        }
    }

    fun batchMoveToFolder(folderId: String?) {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            noteRepo.moveToFolder(ids, folderId)
            clearSelection()
        }
    }

    fun batchMoveToPrivate() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            noteRepo.setPrivate(ids, true)
            clearSelection()
        }
    }

    fun batchAttachTag(tagName: String) {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty() || tagName.isBlank()) return
        viewModelScope.launch {
            val tag = noteRepo.getOrCreateTag(tagName)
            noteRepo.attachTagToNotes(ids, tag.id)
            clearSelection()
        }
    }

    fun batchDelete() {
        val ids = selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            noteRepo.softDelete(ids)
            clearSelection()
        }
    }

    fun restoreFromTrash(ids: List<String>) {
        viewModelScope.launch { noteRepo.restoreFromTrash(ids) }
    }

    fun hardDelete(ids: List<String>) {
        viewModelScope.launch { noteRepo.hardDelete(ids) }
    }

    fun unarchive(id: String) {
        viewModelScope.launch { noteRepo.setArchived(listOf(id), false) }
    }

    // Editor helpers
    fun observeNote(id: String) = noteRepo.observeNote(id)
    fun observeLinksFor(id: String) = noteRepo.observeLinksFor(LinkItemType.MEMO, id)

    fun saveNote(note: Note) {
        viewModelScope.launch { noteRepo.saveNote(note) }
    }

    fun saveDraft(noteId: String, type: NoteType, title: String, contentRaw: String) {
        viewModelScope.launch { noteRepo.saveDraftRecovery(noteId, type, title, contentRaw) }
    }

    fun setNoteColor(id: String, color: CardColorKey) {
        viewModelScope.launch { noteRepo.setColor(id, color) }
    }

    fun setNoteStarred(id: String, starred: Boolean) {
        viewModelScope.launch { noteRepo.setStarred(id, starred) }
    }

    fun setNotePinned(id: String, pinned: Boolean) {
        viewModelScope.launch { noteRepo.setPinned(listOf(id), pinned) }
    }

    fun setNotePrivate(id: String, isPrivate: Boolean) {
        viewModelScope.launch { noteRepo.setPrivate(listOf(id), isPrivate) }
    }

    fun setNoteReminder(note: Note, triggerAtMillis: Long) {
        viewModelScope.launch { noteRepo.setMemoReminder(note, triggerAtMillis) }
    }

    fun addTagToNote(noteId: String, tagName: String) {
        viewModelScope.launch {
            val tag = noteRepo.getOrCreateTag(tagName)
            noteRepo.attachTagToNotes(listOf(noteId), tag.id)
        }
    }

    fun removeTagFromNote(noteId: String, tagId: String) {
        viewModelScope.launch { noteRepo.detachTagFromNote(noteId, tagId) }
    }

    fun saveAsTemplate(note: Note, templateName: String) {
        viewModelScope.launch {
            noteRepo.saveCustomTemplate(
                NoteTemplate(
                    name = templateName.trim().ifBlank { note.title.ifBlank { "自定义模板" } },
                    noteType = note.type,
                    titleTemplate = note.title,
                    contentRaw = note.contentRaw,
                    isBuiltIn = false
                )
            )
        }
    }

    fun deleteCustomTemplate(id: String) {
        viewModelScope.launch { noteRepo.deleteCustomTemplate(id) }
    }

    suspend fun importImageBlock(noteId: String, uri: Uri): RichBlock.ImageBlock {
        val compress = prefsRepo.current().compressInsertedImages
        val asset = mediaStorage.importImage(noteId, uri, compress)
        return RichBlock.ImageBlock(assetId = asset.id, localPath = asset.localPath)
    }

    suspend fun saveAudioBlock(noteId: String, audioPath: String, durationMs: Long): RichBlock.AudioBlock {
        val asset = mediaStorage.saveAudioAsset(noteId, File(audioPath), "语音记录", durationMs)
        return RichBlock.AudioBlock(
            assetId = asset.id,
            localPath = asset.localPath,
            title = asset.originalName,
            durationMs = durationMs
        )
    }

    suspend fun saveSketchBlock(
        noteId: String,
        sketchDoc: SketchDocument,
        bitmap: Bitmap,
        existingAssetId: String? = null
    ): RichBlock.SketchBlock {
        val asset = mediaStorage.saveSketch(noteId, sketchDoc, bitmap, existingAssetId)
        return RichBlock.SketchBlock(
            assetId = asset.id,
            previewPath = asset.localPath,
            vectorJsonPath = asset.sketchVectorPath.orEmpty()
        )
    }

    suspend fun createLinkCardBlock(url: String): RichBlock.LinkCardBlock {
        val allow = prefsRepo.current().fetchLinkPreviewsOnline
        val meta = linkPreviewFetcher.fetch(url.trim(), allow)
        return RichBlock.LinkCardBlock(
            url = meta.url,
            title = meta.title,
            description = meta.description,
            faviconUrl = meta.faviconUrl
        )
    }

    suspend fun importFileAttachmentBlock(noteId: String, uri: Uri): RichBlock.FileAttachmentBlock {
        var name = "attachment"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val asset = mediaStorage.importGenericFile(noteId, uri, name, mime)
        return RichBlock.FileAttachmentBlock(
            assetId = asset.id,
            localPath = asset.localPath,
            fileName = asset.originalName,
            mimeType = asset.mimeType,
            sizeBytes = asset.sizeBytes
        )
    }

    fun convertChecklistLineToTodo(noteId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val todo = todoRepo.upsertTodo(TodoItem(title = text.trim()))
            noteRepo.linkItems(LinkItemType.MEMO, noteId, LinkItemType.TODO, todo.id)
        }
    }

    suspend fun importMarkdownMemo(uri: Uri): Note? = withContext(Dispatchers.IO) {
        runCatching {
            val maxBytes = 25 * 1024 * 1024
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return@use null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@runCatching null
            val text = MarkdownImportUtils.decodeTextBytes(bytes)
            if (text.isBlank()) return@runCatching null
            val title = MarkdownImportUtils.extractTitle(text, uri.lastPathSegment)
            noteRepo.saveNote(
                Note(id = newUuid(), type = NoteType.MEMO_MD, title = title, contentRaw = text, folderId = selectedFolderId.value)
            )
        }.getOrNull()
    }
}
