package com.creamini.core.data.repo

import com.creamini.core.data.db.AiAnnotationEntity
import com.creamini.core.data.db.CalendarEventEntity
import com.creamini.core.data.db.ChineseTokenizer
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.DraftRecoveryEntity
import com.creamini.core.data.db.FolderEntity
import com.creamini.core.data.db.ItemLinkEntity
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.db.NoteEntity
import com.creamini.core.data.db.NoteTagCrossRef
import com.creamini.core.data.db.NoteTemplateEntity
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.data.db.SearchHistoryEntity
import com.creamini.core.data.db.SearchIndexMetaEntity
import com.creamini.core.data.db.SubtaskEntity
import com.creamini.core.data.db.TagEntity
import com.creamini.core.data.db.TodoEntity
import com.creamini.core.data.db.TodoListEntity
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.reminder.EventReminderCalculator
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.lunar.RecurrenceCalculator
import com.creamini.core.model.AiAnnotation
import com.creamini.core.model.CalendarEvent
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.Folder
import com.creamini.core.model.FolderScope
import com.creamini.core.model.ItemLink
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.Note
import com.creamini.core.model.NoteTemplate
import com.creamini.core.model.NoteType
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.Reminder
import com.creamini.core.model.ReminderTargetType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.SearchFilter
import com.creamini.core.model.SearchResultItem
import com.creamini.core.model.Subtask
import com.creamini.core.model.Tag
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoListGroup
import com.creamini.core.model.TodoPriority
import com.creamini.core.model.newUuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepository @Inject constructor(
    private val db: CreaminiDatabase,
    private val reminderScheduler: ReminderScheduler,
    private val bodyStorage: NoteBodyStorage
) {
    fun observeMemos(): Flow<List<Note>> = db.noteDao().observeActiveMemos().map { list ->
        list.map { it.toDomain(db.tagDao().getTagsForNote(it.id)) }
    }

    fun observeAiChats(): Flow<List<Note>> = db.noteDao().observeActiveAiChats().map { list ->
        list.map { it.toDomain(db.tagDao().getTagsForNote(it.id)) }
    }

    fun observeArchived(): Flow<List<Note>> = db.noteDao().observeArchived().map { list ->
        list.map { it.toDomain(db.tagDao().getTagsForNote(it.id)) }
    }

    fun observeTrash(): Flow<List<Note>> = db.noteDao().observeTrash().map { list ->
        list.map { it.toDomain(db.tagDao().getTagsForNote(it.id)) }
    }

    fun observePrivateNotes(): Flow<List<Note>> = db.noteDao().observePrivateNotes().map { list ->
        list.map { it.toDomain(db.tagDao().getTagsForNote(it.id)) }
    }

    fun observeNote(id: String): Flow<Note?> = db.noteDao().observeById(id).map { entity ->
        entity?.let {
            val tags = db.tagDao().getTagsForNote(it.id)
            val hydratedRaw = withContext(Dispatchers.IO) { bodyStorage.resolveContent(it.contentRaw) }
            it.toDomain(tags, resolvedContentRaw = hydratedRaw)
        }
    }

    fun observeNotesInRange(startMillis: Long, endMillis: Long): Flow<List<Note>> =
        db.noteDao().observeNotesInDateRange(startMillis, endMillis).map { list ->
            list.map { it.toDomain(emptyList()) }
        }

    suspend fun getNote(id: String): Note? = db.noteDao().getById(id)?.let { entity ->
        val tags = db.tagDao().getTagsForNote(entity.id)
        val hydratedRaw = withContext(Dispatchers.IO) { bodyStorage.resolveContent(entity.contentRaw) }
        entity.toDomain(tags, resolvedContentRaw = hydratedRaw)
    }

    suspend fun findDuplicateByHash(contentRaw: String, type: NoteType): Note? {
        val actualRaw = if (NoteBodyStorage.isPointer(contentRaw)) {
            withContext(Dispatchers.IO) { bodyStorage.resolveContent(contentRaw) }
        } else {
            contentRaw
        }
        val hash = RichDocConverter.sha256(actualRaw)
        return db.noteDao().findByHash(hash, type.name)?.toDomain(emptyList())
    }

    suspend fun saveNote(note: Note): Note = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = db.noteDao().getById(note.id)
        val effectiveSortOrder = if (existing == null && note.type == NoteType.AI_CHAT && note.sortOrder == 0) {
            (db.noteDao().getMinAiChatSortOrder() ?: 0) - 1
        } else {
            note.sortOrder
        }
        val actualRaw = if (NoteBodyStorage.isPointer(note.contentRaw)) {
            bodyStorage.resolveContent(note.contentRaw)
        } else {
            note.contentRaw
        }
        val fullPlain = RichDocConverter.extractPlainText(note.type, actualRaw)
        val hash = RichDocConverter.sha256(actualRaw)
        val prepared = bodyStorage.prepareNoteForDb(note.id, actualRaw, fullPlain)
        val richBlocks = if (note.type == NoteType.MEMO_RICH) RichDocConverter.decode(actualRaw).blocks else emptyList()
        val thumb = richBlocks.filterIsInstance<RichBlock.ImageBlock>().firstOrNull()?.localPath
            ?: richBlocks.filterIsInstance<RichBlock.SketchBlock>().firstOrNull()?.previewPath
            ?: note.thumbnailPath
        val entity = NoteEntity(
            id = note.id,
            type = note.type.name,
            title = note.title,
            contentRaw = prepared.dbContentRaw,
            plainText = prepared.dbPlainText,
            folderId = note.folderId,
            colorKey = note.colorKey.name,
            aiModelTag = note.aiModelTag,
            readProgress = note.readProgress,
            lastReadAnchor = note.lastReadAnchor,
            isPinned = note.isPinned,
            isStarred = note.isStarred,
            isArchived = note.isArchived,
            isPrivate = note.isPrivate,
            isConflictCopy = note.isConflictCopy,
            sortOrder = effectiveSortOrder,
            contentHash = hash,
            thumbnailPath = thumb,
            hasImage = richBlocks.any { it is RichBlock.ImageBlock } || note.hasImage,
            hasAudio = richBlocks.any { it is RichBlock.AudioBlock } || note.hasAudio,
            hasSketch = richBlocks.any { it is RichBlock.SketchBlock } || note.hasSketch,
            hasAttachment = richBlocks.any { it is RichBlock.FileAttachmentBlock } || note.hasAttachment,
            createdAt = note.createdAt,
            updatedAt = now,
            deletedAt = note.deletedAt
        )
        db.noteDao().upsert(entity)
        indexNoteForSearch(entity)
        db.draftRecoveryDao().clear(note.id)
        bodyStorage.deleteDraftBodyFile(note.id)
        entity.toDomain(
            tags = note.tags.map { TagEntity(it.id, it.name, it.createdAt, it.updatedAt) },
            resolvedContentRaw = actualRaw
        )
    }

    suspend fun saveDraftRecovery(noteId: String, type: NoteType, title: String, contentRaw: String) =
        withContext(Dispatchers.IO) {
            val dbContentRaw = bodyStorage.prepareDraftForDb(noteId, contentRaw)
            db.draftRecoveryDao().save(
                DraftRecoveryEntity(noteId, type.name, title, dbContentRaw, System.currentTimeMillis())
            )
        }

    suspend fun getLatestCrashDraft(): DraftRecoveryEntity? = withContext(Dispatchers.IO) {
        db.draftRecoveryDao().getLatest()?.let { draft ->
            if (NoteBodyStorage.isPointer(draft.contentRaw)) {
                draft.copy(contentRaw = bodyStorage.resolveContent(draft.contentRaw))
            } else {
                draft
            }
        }
    }

    suspend fun clearDraft(noteId: String) = withContext(Dispatchers.IO) {
        db.draftRecoveryDao().clear(noteId)
        bodyStorage.deleteDraftBodyFile(noteId)
    }

    suspend fun updateReadProgress(noteId: String, progress: Float, anchor: String?) {
        db.noteDao().updateReadProgress(noteId, progress.coerceIn(0f, 1f), anchor)
    }

    suspend fun setPinned(ids: List<String>, pinned: Boolean) {
        db.noteDao().setPinned(ids, pinned, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }

    suspend fun setStarred(id: String, starred: Boolean) = db.noteDao().setStarred(id, starred, System.currentTimeMillis())

    suspend fun setArchived(ids: List<String>, archived: Boolean) {
        db.noteDao().setArchived(ids, archived, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }

    suspend fun setPrivate(ids: List<String>, isPrivate: Boolean) {
        db.noteDao().setPrivate(ids, isPrivate, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }

    suspend fun moveToFolder(ids: List<String>, folderId: String?) {
        db.noteDao().moveToFolder(ids, folderId, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }

    suspend fun setColor(id: String, colorKey: CardColorKey) {
        db.noteDao().setColor(id, colorKey.name, System.currentTimeMillis())
        db.noteDao().getById(id)?.let { indexNoteForSearch(it) }
    }

    suspend fun setSortOrders(orderedIds: List<String>) {
        orderedIds.forEachIndexed { idx, id -> db.noteDao().setSortOrder(id, idx) }
    }

    suspend fun softDelete(ids: List<String>) {
        db.noteDao().softDelete(ids, System.currentTimeMillis())
        ids.forEach { id ->
            db.searchDao().deleteByKey("MEMO:$id")
            db.searchDao().deleteByKey("AI_CHAT:$id")
        }
    }

    suspend fun restoreFromTrash(ids: List<String>) {
        db.noteDao().restoreFromTrash(ids, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }

    suspend fun hardDelete(ids: List<String>) = withContext(Dispatchers.IO) {
        db.noteDao().hardDelete(ids)
        ids.forEach { id ->
            bodyStorage.deleteNoteBodyFile(id)
            bodyStorage.deleteDraftBodyFile(id)
            db.mediaAssetDao().deleteForNote(id)
            db.searchDao().deleteByKey("MEMO:$id")
            db.searchDao().deleteByKey("AI_CHAT:$id")
        }
    }

    suspend fun purgeExpiredTrash(days: Int = 30): Int = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        val expiredIds = db.noteDao().getAllRaw()
            .filter { it.deletedAt != null && it.deletedAt < cutoff }
            .map { it.id }
        val purged = db.noteDao().purgeExpiredTrash(cutoff)
        expiredIds.forEach { id ->
            bodyStorage.deleteNoteBodyFile(id)
            bodyStorage.deleteDraftBodyFile(id)
        }
        purged
    }

    suspend fun wipeAllPrivateNotes() = withContext(Dispatchers.IO) {
        val privateIds = db.noteDao().getAllRaw()
            .filter { it.isPrivate }
            .map { it.id }
        db.noteDao().deleteAllPrivateNotes()
        db.searchDao().deletePrivateMeta()
        privateIds.forEach { id ->
            bodyStorage.deleteNoteBodyFile(id)
            bodyStorage.deleteDraftBodyFile(id)
        }
    }

    // Folders & Tags
    fun observeFolders(scope: FolderScope): Flow<List<Folder>> =
        db.folderDao().observeByScope(scope.name).map { list ->
            list.map { Folder(it.id, it.name, FolderScope.valueOf(it.scope), it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt) }
        }

    suspend fun upsertFolder(folder: Folder) {
        db.folderDao().upsert(
            FolderEntity(folder.id, folder.name, folder.scope.name, folder.sortOrder, folder.createdAt, System.currentTimeMillis(), folder.deletedAt)
        )
    }

    suspend fun deleteFolder(id: String) = db.folderDao().softDelete(id, System.currentTimeMillis())

    fun observeTags(): Flow<List<Tag>> = db.tagDao().observeAll().map { list ->
        list.map { Tag(it.id, it.name, it.createdAt, it.updatedAt) }
    }

    suspend fun getOrCreateTag(rawName: String): Tag {
        val clean = rawName.trim().removePrefix("#").take(32)
        val existing = db.tagDao().findByName(clean)
        if (existing != null) return Tag(existing.id, existing.name, existing.createdAt, existing.updatedAt)
        val now = System.currentTimeMillis()
        val created = TagEntity(newUuid(), clean, now, now)
        db.tagDao().upsert(created)
        return Tag(created.id, created.name, created.createdAt, created.updatedAt)
    }

    suspend fun attachTagToNotes(noteIds: List<String>, tagId: String) {
        noteIds.forEach { id ->
            db.tagDao().attachTagToNote(NoteTagCrossRef(id, tagId))
            db.noteDao().getById(id)?.let { indexNoteForSearch(it) }
        }
    }

    suspend fun detachTagFromNote(noteId: String, tagId: String) {
        db.tagDao().detachTagFromNote(noteId, tagId)
        db.noteDao().getById(noteId)?.let { indexNoteForSearch(it) }
    }

    // Templates
    fun observeTemplates(): Flow<List<NoteTemplate>> = db.noteTemplateDao().observeAll().map { list ->
        list.map {
            NoteTemplate(
                it.id, it.name, it.description, NoteType.valueOf(it.noteType),
                it.titleTemplate, it.contentRaw, it.isBuiltIn, it.createdAt, it.updatedAt
            )
        }
    }

    suspend fun ensureBuiltInTemplates() {
        val builtIns = RichDocConverter.builtInTemplates().map {
            NoteTemplateEntity(it.id, it.name, it.description, it.noteType.name, it.titleTemplate, it.contentRaw, true, it.createdAt, it.updatedAt)
        }
        db.noteTemplateDao().insertAllIfAbsent(builtIns)
    }

    suspend fun saveCustomTemplate(template: NoteTemplate) {
        db.noteTemplateDao().upsert(
            NoteTemplateEntity(
                template.id, template.name, template.description, template.noteType.name,
                template.titleTemplate, template.contentRaw, false, template.createdAt, System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomTemplate(id: String) = db.noteTemplateDao().deleteCustomById(id)

    // AI Annotations
    fun observeTotalAnnotationCount(): Flow<Int> = db.aiAnnotationDao().observeTotalCount()

    fun observeAnnotations(noteId: String): Flow<List<AiAnnotation>> =
        db.aiAnnotationDao().observeForNote(noteId).map { list ->
            list.map {
                AiAnnotation(it.id, it.noteId, it.quoteText, it.prefixContext, it.suffixContext, it.startOffset, it.highlightColorKey, it.comment, it.createdAt, it.updatedAt)
            }
        }

    suspend fun upsertAnnotation(ann: AiAnnotation) {
        db.aiAnnotationDao().upsert(
            AiAnnotationEntity(ann.id, ann.noteId, ann.quoteText, ann.prefixContext, ann.suffixContext, ann.startOffset, ann.highlightColorKey, ann.comment, ann.createdAt, System.currentTimeMillis())
        )
    }

    suspend fun deleteAnnotation(id: String) = db.aiAnnotationDao().deleteById(id)

    // Memo Reminders
    suspend fun setMemoReminder(note: Note, triggerAtMillis: Long) {
        val now = System.currentTimeMillis()
        val entity = ReminderEntity(
            id = "rem_memo_${note.id}",
            targetType = ReminderTargetType.MEMO.name,
            targetId = note.id,
            title = note.title.ifBlank { "备忘录提醒" },
            body = note.plainText.take(100),
            triggerAtMillis = triggerAtMillis,
            offsetMinutes = 0,
            isFired = false,
            isDismissed = false,
            createdAt = now,
            updatedAt = now
        )
        db.reminderDao().upsert(entity)
        reminderScheduler.schedule(entity)
    }

    // Cross-module links
    fun observeLinksFor(type: LinkItemType, id: String): Flow<List<ItemLink>> =
        db.itemLinkDao().observeLinksFor(type.name, id).map { list ->
            list.map {
                ItemLink(it.id, LinkItemType.valueOf(it.sourceType), it.sourceId, LinkItemType.valueOf(it.targetType), it.targetId, it.createdAt)
            }
        }

    suspend fun linkItems(sourceType: LinkItemType, sourceId: String, targetType: LinkItemType, targetId: String) {
        db.itemLinkDao().upsert(
            ItemLinkEntity(newUuid(), sourceType.name, sourceId, targetType.name, targetId, System.currentTimeMillis())
        )
    }

    suspend fun unlink(linkId: String) = db.itemLinkDao().deleteById(linkId)

    private suspend fun indexNoteForSearch(note: NoteEntity) {
        val itemType = if (note.type == NoteType.AI_CHAT.name) LinkItemType.AI_CHAT.name else LinkItemType.MEMO.name
        val key = "$itemType:${note.id}"
        if (note.deletedAt != null) {
            db.searchDao().deleteByKey(key)
            return
        }
        val tagNames = db.tagDao().getTagsForNote(note.id).joinToString(" ") { it.name }
        val effectivePlain = resolveNotePlainTextForIndex(note, bodyStorage)
        val combinedBody = buildString {
            if (tagNames.isNotBlank()) append(tagNames).append(' ')
            if (!note.aiModelTag.isNullOrBlank()) append(note.aiModelTag).append(' ')
            append(effectivePlain.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS))
        }.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS + 512)
        db.searchDao().replaceIndexItem(
            SearchIndexMetaEntity(
                itemKey = key,
                itemType = itemType,
                itemId = note.id,
                isPrivate = note.isPrivate,
                titleTokens = ChineseTokenizer.tokenizeForIndex(note.title),
                bodyTokens = ChineseTokenizer.tokenizeForIndex(combinedBody),
                titleRaw = note.title,
                snippetSource = effectivePlain.take(400),
                colorKey = note.colorKey,
                aiModelTag = note.aiModelTag,
                timestampMillis = note.updatedAt
            )
        )
    }

    private fun NoteEntity.toDomain(
        tags: List<TagEntity>,
        resolvedContentRaw: String = contentRaw
    ): Note = Note(
        id = id,
        type = runCatching { NoteType.valueOf(type) }.getOrDefault(NoteType.MEMO_RICH),
        title = title,
        contentRaw = resolvedContentRaw,
        plainText = plainText,
        folderId = folderId,
        colorKey = runCatching { CardColorKey.valueOf(colorKey) }.getOrDefault(CardColorKey.DEFAULT),
        aiModelTag = aiModelTag,
        readProgress = readProgress,
        lastReadAnchor = lastReadAnchor,
        isPinned = isPinned,
        isStarred = isStarred,
        isArchived = isArchived,
        isPrivate = isPrivate,
        isConflictCopy = isConflictCopy,
        sortOrder = sortOrder,
        contentHash = contentHash,
        tags = tags.map { Tag(it.id, it.name, it.createdAt, it.updatedAt) },
        thumbnailPath = thumbnailPath,
        hasImage = hasImage,
        hasAudio = hasAudio,
        hasSketch = hasSketch,
        hasAttachment = hasAttachment,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )
}

@Singleton
class TodoRepository @Inject constructor(
    private val db: CreaminiDatabase,
    private val reminderScheduler: ReminderScheduler,
    private val json: Json
) {
    fun observeLists(): Flow<List<TodoListGroup>> = db.todoDao().observeLists().map { list ->
        list.map {
            TodoListGroup(it.id, it.name, runCatching { CardColorKey.valueOf(it.colorKey) }.getOrDefault(CardColorKey.DEFAULT), it.iconKey, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
        }
    }

    fun observeTodos(): Flow<List<TodoItem>> = db.todoDao().observeAllActive().map { list ->
        list.map { entity ->
            val subs = db.todoDao().getSubtasks(entity.id).map { Subtask(it.id, it.todoId, it.title, it.isCompleted, it.sortOrder) }
            val tags = db.tagDao().getTagsForTodo(entity.id).map { Tag(it.id, it.name, it.createdAt, it.updatedAt) }
            entity.toDomain(subs, tags)
        }
    }

    suspend fun upsertList(group: TodoListGroup) {
        db.todoDao().upsertList(
            TodoListEntity(group.id, group.name, group.colorKey.name, group.iconKey, group.sortOrder, group.createdAt, System.currentTimeMillis(), group.deletedAt)
        )
    }

    suspend fun deleteList(id: String) = db.todoDao().softDeleteList(id, System.currentTimeMillis())

    suspend fun upsertTodo(item: TodoItem): TodoItem {
        val now = System.currentTimeMillis()
        val entity = TodoEntity(
            id = item.id,
            listId = item.listId,
            title = item.title,
            notes = item.notes,
            priority = item.priority.level,
            dueAtMillis = item.dueAtMillis,
            hasDueTime = item.hasDueTime,
            reminderAtMillis = item.reminderAtMillis,
            recurrenceJson = item.recurrence?.let { json.encodeToString(it) },
            isCompleted = item.isCompleted,
            completedAtMillis = item.completedAtMillis,
            sortOrder = item.sortOrder,
            createdAt = item.createdAt,
            updatedAt = now,
            deletedAt = item.deletedAt
        )
        db.todoDao().upsertTodo(entity)
        item.subtasks.forEach { s ->
            db.todoDao().upsertSubtask(SubtaskEntity(s.id, item.id, s.title, s.isCompleted, s.sortOrder))
        }
        syncTodoReminder(entity)
        indexTodoForSearch(entity)
        return item.copy(updatedAt = now)
    }

    suspend fun toggleCompleted(item: TodoItem) {
        val now = System.currentTimeMillis()
        val nextCompleted = !item.isCompleted
        upsertTodo(item.copy(isCompleted = nextCompleted, completedAtMillis = if (nextCompleted) now else null))
        val recurrence = item.recurrence
        val dueAtMillis = item.dueAtMillis
        if (nextCompleted && recurrence != null && dueAtMillis != null) {
            val nextDue = RecurrenceCalculator.nextOccurrenceMillis(dueAtMillis, recurrence, ZoneId.systemDefault())
            if (nextDue != null) {
                val delta = item.reminderAtMillis?.let { it - dueAtMillis }
                upsertTodo(
                    item.copy(
                        id = newUuid(),
                        dueAtMillis = nextDue,
                        reminderAtMillis = delta?.let { nextDue + it },
                        isCompleted = false,
                        completedAtMillis = null,
                        subtasks = item.subtasks.map { it.copy(id = newUuid(), isCompleted = false) },
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun toggleSubtask(subtask: Subtask) {
        db.todoDao().upsertSubtask(SubtaskEntity(subtask.id, subtask.todoId, subtask.title, !subtask.isCompleted, subtask.sortOrder))
        db.todoDao().getById(subtask.todoId)?.let { indexTodoForSearch(it) }
    }

    suspend fun addSubtask(todoId: String, title: String) {
        val existing = db.todoDao().getSubtasks(todoId)
        db.todoDao().upsertSubtask(SubtaskEntity(newUuid(), todoId, title.trim(), false, existing.size))
        db.todoDao().getById(todoId)?.let { indexTodoForSearch(it) }
    }

    suspend fun deleteSubtask(subtaskId: String) = db.todoDao().deleteSubtask(subtaskId)

    suspend fun snoozeTodo(item: TodoItem, newDueMillis: Long) {
        val due = item.dueAtMillis
        val rem = item.reminderAtMillis
        val delta = if (due != null && rem != null) rem - due else null
        upsertTodo(item.copy(dueAtMillis = newDueMillis, reminderAtMillis = delta?.let { newDueMillis + it }))
    }

    suspend fun reorderTodos(orderedIds: List<String>) {
        orderedIds.forEachIndexed { idx, id -> db.todoDao().updateSortOrder(id, idx) }
    }

    suspend fun deleteTodo(id: String) {
        db.todoDao().softDeleteTodo(id, System.currentTimeMillis())
        db.reminderDao().deleteForTarget(ReminderTargetType.TODO.name, id)
        reminderScheduler.cancel("rem_todo_$id")
        db.searchDao().deleteByKey("TODO:$id")
    }

    private suspend fun syncTodoReminder(entity: TodoEntity) {
        val remId = "rem_todo_${entity.id}"
        if (entity.isCompleted || entity.deletedAt != null || entity.reminderAtMillis == null) {
            db.reminderDao().deleteForTarget(ReminderTargetType.TODO.name, entity.id)
            reminderScheduler.cancel(remId)
            return
        }
        val rem = ReminderEntity(
            id = remId,
            targetType = ReminderTargetType.TODO.name,
            targetId = entity.id,
            title = entity.title,
            body = entity.notes.take(100),
            triggerAtMillis = entity.reminderAtMillis,
            offsetMinutes = 0,
            isFired = false,
            isDismissed = false,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
        db.reminderDao().upsert(rem)
        reminderScheduler.schedule(rem)
    }

    private suspend fun indexTodoForSearch(entity: TodoEntity) {
        val key = "TODO:${entity.id}"
        if (entity.deletedAt != null) {
            db.searchDao().deleteByKey(key)
            return
        }
        val subtasksText = db.todoDao().getSubtasks(entity.id).joinToString(" ") { it.title }
        val combinedBody = listOf(entity.notes, subtasksText)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
        db.searchDao().replaceIndexItem(
            SearchIndexMetaEntity(
                itemKey = key,
                itemType = LinkItemType.TODO.name,
                itemId = entity.id,
                isPrivate = false,
                titleTokens = ChineseTokenizer.tokenizeForIndex(entity.title),
                bodyTokens = ChineseTokenizer.tokenizeForIndex(combinedBody),
                titleRaw = entity.title,
                snippetSource = entity.notes.ifBlank { subtasksText }.take(240),
                colorKey = CardColorKey.DEFAULT.name,
                aiModelTag = null,
                timestampMillis = entity.dueAtMillis ?: entity.updatedAt
            )
        )
    }

    private fun TodoEntity.toDomain(subtasks: List<Subtask>, tags: List<Tag>): TodoItem = TodoItem(
        id = id,
        listId = listId,
        title = title,
        notes = notes,
        priority = TodoPriority.entries.firstOrNull { it.level == priority } ?: TodoPriority.NONE,
        dueAtMillis = dueAtMillis,
        hasDueTime = hasDueTime,
        reminderAtMillis = reminderAtMillis,
        recurrence = recurrenceJson?.let { runCatching { json.decodeFromString<RecurrenceRule>(it) }.getOrNull() },
        isCompleted = isCompleted,
        completedAtMillis = completedAtMillis,
        sortOrder = sortOrder,
        subtasks = subtasks,
        tags = tags,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )
}

@Singleton
class CalendarRepository @Inject constructor(
    private val db: CreaminiDatabase,
    private val reminderScheduler: ReminderScheduler,
    private val json: Json
) {
    fun observeEvents(): Flow<List<CalendarEvent>> = db.calendarEventDao().observeAllActive().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun upsertEvent(event: CalendarEvent): CalendarEvent {
        val now = System.currentTimeMillis()
        val entity = CalendarEventEntity(
            id = event.id,
            title = event.title,
            description = event.description,
            location = event.location,
            colorKey = event.colorKey.name,
            isAllDay = event.isAllDay,
            startAtMillis = event.startAtMillis,
            endAtMillis = event.endAtMillis,
            timezoneId = event.timezoneId,
            reminderOffsetMinutes = event.reminderOffsetMinutes,
            recurrenceJson = event.recurrence?.let { json.encodeToString(it) },
            createdAt = event.createdAt,
            updatedAt = now,
            deletedAt = event.deletedAt
        )
        db.calendarEventDao().upsert(entity)
        syncEventReminder(entity)
        indexEventForSearch(entity)
        return event.copy(updatedAt = now)
    }

    suspend fun deleteEvent(id: String) {
        db.calendarEventDao().softDelete(id, System.currentTimeMillis())
        db.reminderDao().deleteForTarget(ReminderTargetType.EVENT.name, id)
        reminderScheduler.cancel("rem_event_$id")
        db.searchDao().deleteByKey("EVENT:$id")
    }

    private suspend fun syncEventReminder(entity: CalendarEventEntity) {
        val remId = "rem_event_${entity.id}"
        val offset = entity.reminderOffsetMinutes
        if (entity.deletedAt != null || offset == null) {
            db.reminderDao().deleteForTarget(ReminderTargetType.EVENT.name, entity.id)
            reminderScheduler.cancel(remId)
            return
        }
        val rule = entity.recurrenceJson?.let {
            runCatching { json.decodeFromString<RecurrenceRule>(it) }.getOrNull()
        }
        val triggerAt = EventReminderCalculator.computeNextTriggerMillis(
            event = entity,
            recurrence = rule,
            nowMillis = System.currentTimeMillis()
        )
        if (triggerAt == null) {
            db.reminderDao().deleteForTarget(ReminderTargetType.EVENT.name, entity.id)
            reminderScheduler.cancel(remId)
            return
        }
        val rem = ReminderEntity(
            id = remId,
            targetType = ReminderTargetType.EVENT.name,
            targetId = entity.id,
            title = entity.title,
            body = entity.location.ifBlank { entity.description.take(100) },
            triggerAtMillis = triggerAt,
            offsetMinutes = offset,
            isFired = false,
            isDismissed = false,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
        db.reminderDao().upsert(rem)
        reminderScheduler.schedule(rem)
    }

    private suspend fun indexEventForSearch(entity: CalendarEventEntity) {
        val key = "EVENT:${entity.id}"
        if (entity.deletedAt != null) {
            db.searchDao().deleteByKey(key)
            return
        }
        db.searchDao().replaceIndexItem(
            SearchIndexMetaEntity(
                itemKey = key,
                itemType = LinkItemType.EVENT.name,
                itemId = entity.id,
                isPrivate = false,
                titleTokens = ChineseTokenizer.tokenizeForIndex(entity.title),
                bodyTokens = ChineseTokenizer.tokenizeForIndex(
                    "${entity.location} ${entity.description}".take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
                ),
                titleRaw = entity.title,
                snippetSource = "${entity.location} ${entity.description}".trim().take(240),
                colorKey = entity.colorKey,
                aiModelTag = null,
                timestampMillis = entity.startAtMillis
            )
        )
    }

    private fun CalendarEventEntity.toDomain(): CalendarEvent = CalendarEvent(
        id = id,
        title = title,
        description = description,
        location = location,
        colorKey = runCatching { CardColorKey.valueOf(colorKey) }.getOrDefault(CardColorKey.AMBER),
        isAllDay = isAllDay,
        startAtMillis = startAtMillis,
        endAtMillis = endAtMillis,
        timezoneId = timezoneId,
        reminderOffsetMinutes = reminderOffsetMinutes,
        recurrence = recurrenceJson?.let { runCatching { json.decodeFromString<RecurrenceRule>(it) }.getOrNull() },
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt
    )
}

internal fun resolveNotePlainText(note: NoteEntity): String {
    if (note.plainText.isNotBlank()) return note.plainText
    if (note.contentRaw.isBlank() || NoteBodyStorage.isPointer(note.contentRaw)) return ""
    val type = runCatching { NoteType.valueOf(note.type) }.getOrDefault(NoteType.MEMO_RICH)
    return RichDocConverter.extractPlainText(type, note.contentRaw)
}

internal fun resolveNotePlainTextForIndex(note: NoteEntity, bodyStorage: NoteBodyStorage): String {
    if (note.plainText.isNotBlank()) {
        return note.plainText.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
    }
    if (note.contentRaw.isBlank()) return ""
    val raw = if (NoteBodyStorage.isPointer(note.contentRaw)) {
        bodyStorage.resolveContent(note.contentRaw)
    } else {
        note.contentRaw
    }
    if (raw.isBlank()) return ""
    val type = runCatching { NoteType.valueOf(note.type) }.getOrDefault(NoteType.MEMO_RICH)
    return RichDocConverter.extractPlainText(type, raw.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS * 2))
        .take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
}

/**
 * Pure matching, relevance ranking, and smart snippet extraction engine powering [SearchRepository].
 *
 * Handles single-char Chinese, multi-char Chinese, space/punctuation-separated CJK phrases
 * (e.g. "测试笔记" matches "测试 笔记" and "测试-笔记"), English prefixes, mid-word substrings
 * ("lin" matches "Kotlin"), symbols ("C++", "v0.1.3"), mixed CJK+ASCII, and multi-term queries.
 */
object SearchMatchEngine {
    private val SOFT_SEPARATOR_REGEX = Regex("[\\s\\-_·—–:：,，、。/|()（）\\[\\]【】]+")

    data class MatchEvaluation(
        val score: Int,
        val snippet: String
    )

    fun collapseSeparators(text: String): String =
        SOFT_SEPARATOR_REGEX.replace(text.lowercase(), "")

    fun evaluate(
        rawQuery: String,
        title: String,
        body: String,
        tags: List<String> = emptyList(),
        auxFields: List<String> = emptyList(),
        snippetPrefixFallback: String? = null
    ): MatchEvaluation? {
        val trimmedQuery = rawQuery.trim()
        if (trimmedQuery.isEmpty()) return null

        val normalizedQuery = trimmedQuery.lowercase()
        val terms = normalizedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }.distinct()
        if (terms.isEmpty()) return null
        val collapsedQuery = collapseSeparators(normalizedQuery)
        val useCollapsed = collapsedQuery.length >= 2

        val titleLower = title.lowercase()
        val bodyLower = body.lowercase()
        val tagsLower = tags.joinToString(" ") { t ->
            val l = t.lowercase()
            "$l #$l"
        }
        val auxLower = auxFields.joinToString(" ").lowercase()
        val allTermsMatch = terms.all { term ->
            titleLower.contains(term) ||
                auxLower.contains(term) ||
                tagsLower.contains(term) ||
                bodyLower.contains(term)
        }
        val titleCollapsed = if (useCollapsed) collapseSeparators(titleLower) else ""
        val auxAndTagsCollapsed = if (useCollapsed) collapseSeparators("$auxLower $tagsLower") else ""
        val bodyCollapsed by lazy(LazyThreadSafetyMode.NONE) {
            if (useCollapsed) collapseSeparators(bodyLower) else ""
        }
        val collapsedMatch = useCollapsed && (
            titleCollapsed.contains(collapsedQuery) ||
                auxAndTagsCollapsed.contains(collapsedQuery) ||
                bodyCollapsed.contains(collapsedQuery) ||
                "$titleCollapsed$auxAndTagsCollapsed$bodyCollapsed".contains(collapsedQuery)
            )

        if (!allTermsMatch && !collapsedMatch) return null

        val titleTrimmedLower = titleLower.trim()
        val titleMatchesAllTerms = terms.all { titleLower.contains(it) }
        val titleMatchedTermCount = terms.count { titleLower.contains(it) }
        val auxOrTagMatched = (auxLower.contains(normalizedQuery) || tagsLower.contains(normalizedQuery)) ||
            (terms.all { auxLower.contains(it) || tagsLower.contains(it) }) ||
            (useCollapsed && auxAndTagsCollapsed.contains(collapsedQuery))
        val bodyContainsFull = bodyLower.contains(normalizedQuery) ||
            (useCollapsed && bodyCollapsed.contains(collapsedQuery))

        val score = when {
            titleTrimmedLower == normalizedQuery ||
                (useCollapsed && titleCollapsed.isNotEmpty() && titleCollapsed == collapsedQuery) -> 1000

            titleTrimmedLower.startsWith(normalizedQuery) ||
                (useCollapsed && titleCollapsed.startsWith(collapsedQuery)) -> 850

            titleLower.contains(normalizedQuery) ||
                (useCollapsed && titleCollapsed.contains(collapsedQuery)) -> 700

            titleMatchesAllTerms -> 600

            titleMatchedTermCount > 0 -> 500 + (titleMatchedTermCount * 50 / terms.size)

            auxOrTagMatched -> 420

            bodyContainsFull -> 320

            else -> 220
        }

        val snippet = buildSmartSnippet(
            rawQuery = trimmedQuery,
            terms = terms,
            collapsedQuery = if (useCollapsed) collapsedQuery else "",
            body = body,
            tags = tags,
            auxFields = auxFields,
            snippetPrefixFallback = snippetPrefixFallback
        )
        return MatchEvaluation(score = score, snippet = snippet)
    }

    private fun buildSmartSnippet(
        rawQuery: String,
        terms: List<String>,
        collapsedQuery: String,
        body: String,
        tags: List<String>,
        auxFields: List<String>,
        snippetPrefixFallback: String?
    ): String {
        // Fast path for huge multi-MB externalized notes: avoid regex-normalizing the entire body
        // when we can locate the match directly and normalize only a small surrounding window.
        if (body.length > 50_000) {
            val directIdx = body.indexOf(rawQuery, ignoreCase = true)
            if (directIdx >= 0) {
                return windowAroundRawBody(body, directIdx, rawQuery.length)
            }
            var earliestRawIdx = Int.MAX_VALUE
            var earliestRawLen = 0
            for (term in terms) {
                val idx = body.indexOf(term, ignoreCase = true)
                if (idx >= 0 && idx < earliestRawIdx) {
                    earliestRawIdx = idx
                    earliestRawLen = term.length
                }
            }
            if (earliestRawIdx != Int.MAX_VALUE) {
                return windowAroundRawBody(body, earliestRawIdx, earliestRawLen)
            }
        }

        val cleanBody = body.replace(Regex("\\s+"), " ").trim()
        if (cleanBody.isNotEmpty()) {
            // 1. Direct full-query match in body
            val fullIdx = cleanBody.indexOf(rawQuery, ignoreCase = true)
            if (fullIdx >= 0) {
                return windowAround(cleanBody, fullIdx, rawQuery.length)
            }
            // 2. Earliest matching split term in body
            var earliestIdx = Int.MAX_VALUE
            var earliestLen = 0
            for (term in terms) {
                val idx = cleanBody.indexOf(term, ignoreCase = true)
                if (idx >= 0 && idx < earliestIdx) {
                    earliestIdx = idx
                    earliestLen = term.length
                }
            }
            if (earliestIdx != Int.MAX_VALUE) {
                return windowAround(cleanBody, earliestIdx, earliestLen)
            }
            // 3. Separator-collapsed phrase match inside body
            if (collapsedQuery.isNotEmpty()) {
                val range = findCollapsedRangeInSource(cleanBody, collapsedQuery)
                if (range != null) {
                    return windowAround(cleanBody, range.first, range.last - range.first + 1)
                }
            }
        }

        // 4. Match came from tag / subtask / location / model or title — show clear context
        val matchedTag = tags.firstOrNull { tag ->
            val tLower = tag.lowercase()
            tLower.contains(rawQuery.lowercase()) ||
                terms.any { term -> tLower.contains(term.removePrefix("#")) } ||
                (collapsedQuery.isNotEmpty() && collapseSeparators(tLower).contains(collapsedQuery))
        }
        val matchedAux = auxFields.firstOrNull { aux ->
            val aLower = aux.lowercase()
            aLower.contains(rawQuery.lowercase()) ||
                terms.any { aLower.contains(it) } ||
                (collapsedQuery.isNotEmpty() && collapseSeparators(aLower).contains(collapsedQuery))
        }

        val contextLabel = when {
            matchedTag != null -> "#$matchedTag"
            matchedAux != null -> matchedAux.trim()
            !snippetPrefixFallback.isNullOrBlank() -> snippetPrefixFallback.trim()
            else -> null
        }

        return when {
            contextLabel != null && cleanBody.isNotEmpty() -> {
                if (cleanBody.startsWith(contextLabel, ignoreCase = true)) {
                    cleanBody.take(120)
                } else {
                    "$contextLabel · ${cleanBody.take(96)}"
                }
            }
            contextLabel != null -> contextLabel.take(120)
            else -> cleanBody.take(120)
        }
    }

    private fun windowAround(text: String, matchStart: Int, matchLen: Int): String {
        val start = (matchStart - 28).coerceAtLeast(0)
        val end = (matchStart + matchLen + 72).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return "$prefix${text.substring(start, end)}$suffix"
    }

    private fun windowAroundRawBody(body: String, rawStart: Int, rawLen: Int): String {
        val sliceStart = (rawStart - 120).coerceAtLeast(0)
        val sliceEnd = (rawStart + rawLen + 180).coerceAtMost(body.length)
        val leadingText = body.substring(sliceStart, rawStart).replace(Regex("\\s+"), " ")
        val matchedText = body.substring(rawStart, (rawStart + rawLen).coerceAtMost(body.length))
            .replace(Regex("\\s+"), " ")
        val trailingText = body.substring((rawStart + rawLen).coerceAtMost(body.length), sliceEnd)
            .replace(Regex("\\s+"), " ")
        val keptBefore = if (leadingText.length > 28) leadingText.takeLast(28) else leadingText.trimStart()
        val keptAfter = if (trailingText.length > 72) trailingText.take(72) else trailingText.trimEnd()
        val hasPrefix = sliceStart > 0 || leadingText.length > 28
        val hasSuffix = sliceEnd < body.length || trailingText.length > 72
        return buildString {
            if (hasPrefix) append('…')
            append(keptBefore)
            append(matchedText)
            append(keptAfter)
            if (hasSuffix) append('…')
        }
    }

    /**
     * Finds the inclusive `[start, end]` character index range in [source] whose separator-collapsed
     * text matches [collapsedQuery] (case-insensitively).
     */
    fun findCollapsedRangeInSource(source: String, collapsedQuery: String): IntRange? {
        if (collapsedQuery.isEmpty() || source.isEmpty()) return null
        val collapsedChars = StringBuilder(source.length)
        val indexMap = IntArray(source.length)
        var mappedLen = 0
        for (i in source.indices) {
            val ch = source[i]
            if (!isSoftSeparatorChar(ch)) {
                collapsedChars.append(ch.lowercaseChar())
                indexMap[mappedLen++] = i
            }
        }
        val idx = collapsedChars.indexOf(collapsedQuery)
        if (idx < 0 || idx + collapsedQuery.length - 1 >= mappedLen) return null
        return indexMap[idx]..indexMap[idx + collapsedQuery.length - 1]
    }

    private fun isSoftSeparatorChar(ch: Char): Boolean {
        if (ch.isWhitespace()) return true
        return ch in "-_·—–:：,，、。/|()（）[]【】"
    }
}

@Singleton
class SearchRepository @Inject constructor(
    private val db: CreaminiDatabase,
    private val bodyStorage: NoteBodyStorage
) {
    fun observeHistory(): Flow<List<String>> = db.searchDao().observeHistory().map { list -> list.map { it.query } }

    suspend fun saveHistory(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            db.searchDao().saveHistory(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun clearHistory() = db.searchDao().clearHistory()

    /**
     * Rebuilds `search_index_meta` (and Room's FTS4 virtual table via triggers) from all live
     * non-deleted Notes, Todos, and Calendar Events. Safe to call at startup, after backup restore,
     * and after WebDAV sync.
     */
    suspend fun rebuildSearchIndex() = withContext(Dispatchers.IO) {
        val allTagsById = db.tagDao().getAll().associateBy { it.id }
        val noteTagsByNoteId = db.tagDao().getAllNoteTags().groupBy({ it.noteId }, { it.tagId })
        val subtasksByTodoId = db.todoDao().getAllSubtasks().groupBy { it.todoId }
        val todoListColorById = db.todoDao().getAllLists().associate { it.id to it.colorKey }

        val metaItems = mutableListOf<SearchIndexMetaEntity>()

        for (note in db.noteDao().getAllRaw()) {
            if (note.deletedAt != null) continue
            val itemType = if (note.type == NoteType.AI_CHAT.name) LinkItemType.AI_CHAT.name else LinkItemType.MEMO.name
            val tagNames = noteTagsByNoteId[note.id].orEmpty()
                .mapNotNull { allTagsById[it]?.name }
                .joinToString(" ")
            val plain = resolveNotePlainTextForIndex(note, bodyStorage)
            val combinedBody = buildString {
                if (tagNames.isNotBlank()) append(tagNames).append(' ')
                if (!note.aiModelTag.isNullOrBlank()) append(note.aiModelTag).append(' ')
                append(plain.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS))
            }.take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS + 512)
            metaItems.add(
                SearchIndexMetaEntity(
                    itemKey = "$itemType:${note.id}",
                    itemType = itemType,
                    itemId = note.id,
                    isPrivate = note.isPrivate,
                    titleTokens = ChineseTokenizer.tokenizeForIndex(note.title),
                    bodyTokens = ChineseTokenizer.tokenizeForIndex(combinedBody),
                    titleRaw = note.title,
                    snippetSource = plain.take(400),
                    colorKey = note.colorKey,
                    aiModelTag = note.aiModelTag,
                    timestampMillis = note.updatedAt
                )
            )
        }

        for (todo in db.todoDao().getAllRaw()) {
            if (todo.deletedAt != null) continue
            val subtasksText = subtasksByTodoId[todo.id].orEmpty().joinToString(" ") { it.title }
            val combinedBody = listOf(todo.notes, subtasksText)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
            val colorKey = todo.listId?.let { todoListColorById[it] } ?: CardColorKey.DEFAULT.name
            metaItems.add(
                SearchIndexMetaEntity(
                    itemKey = "TODO:${todo.id}",
                    itemType = LinkItemType.TODO.name,
                    itemId = todo.id,
                    isPrivate = false,
                    titleTokens = ChineseTokenizer.tokenizeForIndex(todo.title),
                    bodyTokens = ChineseTokenizer.tokenizeForIndex(combinedBody),
                    titleRaw = todo.title,
                    snippetSource = todo.notes.ifBlank { subtasksText }.take(240),
                    colorKey = colorKey,
                    aiModelTag = null,
                    timestampMillis = todo.dueAtMillis ?: todo.updatedAt
                )
            )
        }

        for (event in db.calendarEventDao().getAllRaw()) {
            if (event.deletedAt != null) continue
            metaItems.add(
                SearchIndexMetaEntity(
                    itemKey = "EVENT:${event.id}",
                    itemType = LinkItemType.EVENT.name,
                    itemId = event.id,
                    isPrivate = false,
                    titleTokens = ChineseTokenizer.tokenizeForIndex(event.title),
                    bodyTokens = ChineseTokenizer.tokenizeForIndex(
                        "${event.location} ${event.description}".take(NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)
                    ),
                    titleRaw = event.title,
                    snippetSource = "${event.location} ${event.description}".trim().take(240),
                    colorKey = event.colorKey,
                    aiModelTag = null,
                    timestampMillis = event.startAtMillis
                )
            )
        }

        db.searchDao().replaceAllMeta(metaItems)
    }

    /**
     * Live, zero-miss global search across Memos, AI Chats, Todos, and Calendar Events.
     * Always executes on [Dispatchers.IO], strictly enforces [searchPrivateOnly] vault isolation,
     * and ranks exact/prefix/substring title hits above body hits.
     */
    suspend fun search(filter: SearchFilter, searchPrivateOnly: Boolean = false): List<SearchResultItem> =
        withContext(Dispatchers.IO) {
            val rawQuery = filter.query.trim()
            if (rawQuery.isEmpty() || filter.targetTypes.isEmpty()) return@withContext emptyList()

            val colorFilter = filter.colorKey
            val aiModelFilter = filter.aiModelTag?.trim()?.takeIf { it.isNotEmpty() }
            val fromMillisFilter = filter.fromMillis
            val toMillisFilter = filter.toMillis
            val folderFilter = filter.folderId
            val hasMediaFilter = filter.onlyWithImages || filter.onlyWithAudio ||
                filter.onlyWithSketch || filter.onlyWithAttachment

            val wantNotes = LinkItemType.MEMO in filter.targetTypes || LinkItemType.AI_CHAT in filter.targetTypes
            val wantTodos = !searchPrivateOnly && LinkItemType.TODO in filter.targetTypes &&
                aiModelFilter == null && folderFilter == null && !hasMediaFilter
            val wantEvents = !searchPrivateOnly && LinkItemType.EVENT in filter.targetTypes &&
                aiModelFilter == null && folderFilter == null && filter.tagIds.isEmpty() && !hasMediaFilter

            val allTagsById = if (wantNotes || wantTodos) {
                db.tagDao().getAll().associateBy { it.id }
            } else {
                emptyMap()
            }

            data class ScoredHit(val score: Int, val item: SearchResultItem)
            val hits = mutableListOf<ScoredHit>()

            if (wantNotes) {
                val noteTagsByNoteId = db.tagDao().getAllNoteTags().groupBy({ it.noteId }, { it.tagId })
                val notes = db.noteDao().getAllRaw()
                for (note in notes) {
                    if (note.deletedAt != null) continue
                    if (note.isPrivate != searchPrivateOnly) continue

                    val itemType = if (note.type == NoteType.AI_CHAT.name) {
                        LinkItemType.AI_CHAT
                    } else {
                        LinkItemType.MEMO
                    }
                    if (itemType !in filter.targetTypes) continue
                    if (colorFilter != null && note.colorKey != colorFilter.name) continue
                    if (aiModelFilter != null &&
                        (note.aiModelTag == null || !note.aiModelTag.equals(aiModelFilter, ignoreCase = true))
                    ) {
                        continue
                    }
                    if (folderFilter != null && note.folderId != folderFilter) continue
                    if (fromMillisFilter != null && note.updatedAt < fromMillisFilter) continue
                    if (toMillisFilter != null && note.updatedAt > toMillisFilter) continue
                    if (filter.onlyWithImages && !note.hasImage) continue
                    if (filter.onlyWithAudio && !note.hasAudio) continue
                    if (filter.onlyWithSketch && !note.hasSketch) continue
                    if (filter.onlyWithAttachment && !note.hasAttachment) continue

                    val attachedTagIds = noteTagsByNoteId[note.id].orEmpty()
                    if (filter.tagIds.isNotEmpty() && filter.tagIds.none { it in attachedTagIds }) {
                        continue
                    }
                    val attachedTagNames = attachedTagIds.mapNotNull { allTagsById[it]?.name }
                    val plainBody = resolveNoteSearchBody(note)
                    val aux = listOfNotNull(note.aiModelTag?.takeIf { it.isNotBlank() })

                    val evaluation = SearchMatchEngine.evaluate(
                        rawQuery = rawQuery,
                        title = note.title,
                        body = plainBody,
                        tags = attachedTagNames,
                        auxFields = aux
                    ) ?: continue

                    hits.add(
                        ScoredHit(
                            score = evaluation.score,
                            item = SearchResultItem(
                                itemType = itemType,
                                itemId = note.id,
                                title = note.title.trim(),
                                snippet = evaluation.snippet,
                                colorKey = runCatching { CardColorKey.valueOf(note.colorKey) }
                                    .getOrDefault(CardColorKey.DEFAULT),
                                aiModelTag = note.aiModelTag,
                                timestampMillis = note.updatedAt
                            )
                        )
                    )
                }
            }

            if (wantTodos) {
                val todoListsById = db.todoDao().getAllLists().associateBy { it.id }
                val subtasksByTodoId = db.todoDao().getAllSubtasks().groupBy { it.todoId }
                val todoTagsByTodoId = db.tagDao().getAllTodoTags().groupBy({ it.todoId }, { it.tagId })
                val todos = db.todoDao().getAllRaw()
                for (todo in todos) {
                    if (todo.deletedAt != null) continue
                    val listColorKey = todo.listId?.let { todoListsById[it]?.colorKey } ?: CardColorKey.DEFAULT.name
                    if (colorFilter != null && listColorKey != colorFilter.name) continue
                    val ts = todo.dueAtMillis ?: todo.updatedAt
                    if (fromMillisFilter != null && ts < fromMillisFilter) continue
                    if (toMillisFilter != null && ts > toMillisFilter) continue

                    val attachedTagIds = todoTagsByTodoId[todo.id].orEmpty()
                    if (filter.tagIds.isNotEmpty() && filter.tagIds.none { it in attachedTagIds }) {
                        continue
                    }
                    val attachedTagNames = attachedTagIds.mapNotNull { allTagsById[it]?.name }
                    val subtaskTitles = subtasksByTodoId[todo.id].orEmpty().map { it.title }
                    val formattedSubtasks = subtaskTitles.map { "☑ $it" }

                    val evaluation = SearchMatchEngine.evaluate(
                        rawQuery = rawQuery,
                        title = todo.title,
                        body = todo.notes,
                        tags = attachedTagNames,
                        auxFields = formattedSubtasks
                    ) ?: continue

                    hits.add(
                        ScoredHit(
                            score = evaluation.score,
                            item = SearchResultItem(
                                itemType = LinkItemType.TODO,
                                itemId = todo.id,
                                title = todo.title.trim(),
                                snippet = evaluation.snippet,
                                colorKey = runCatching { CardColorKey.valueOf(listColorKey) }
                                    .getOrDefault(CardColorKey.DEFAULT),
                                aiModelTag = null,
                                timestampMillis = ts
                            )
                        )
                    )
                }
            }

            if (wantEvents) {
                val events = db.calendarEventDao().getAllRaw()
                for (event in events) {
                    if (event.deletedAt != null) continue
                    if (colorFilter != null && event.colorKey != colorFilter.name) continue
                    if (fromMillisFilter != null && event.startAtMillis < fromMillisFilter) continue
                    if (toMillisFilter != null && event.startAtMillis > toMillisFilter) continue

                    val aux = listOfNotNull(event.location.takeIf { it.isNotBlank() })
                    val evaluation = SearchMatchEngine.evaluate(
                        rawQuery = rawQuery,
                        title = event.title,
                        body = event.description,
                        auxFields = aux,
                        snippetPrefixFallback = event.location.takeIf { it.isNotBlank() }
                    ) ?: continue

                    hits.add(
                        ScoredHit(
                            score = evaluation.score,
                            item = SearchResultItem(
                                itemType = LinkItemType.EVENT,
                                itemId = event.id,
                                title = event.title.trim(),
                                snippet = evaluation.snippet,
                                colorKey = runCatching { CardColorKey.valueOf(event.colorKey) }
                                    .getOrDefault(CardColorKey.AMBER),
                                aiModelTag = null,
                                timestampMillis = event.startAtMillis
                            )
                        )
                    )
                }
            }

            hits.sortedWith(
                compareByDescending<ScoredHit> { it.score }
                    .thenByDescending { it.item.timestampMillis }
            ).take(200).map { it.item }
        }

    private fun resolveNoteSearchBody(note: NoteEntity): String {
        if (NoteBodyStorage.isPointer(note.contentRaw)) {
            val resolved = bodyStorage.resolveContent(note.contentRaw)
            if (resolved.isNotBlank()) {
                return if (note.type == NoteType.MEMO_RICH.name) {
                    RichDocConverter.extractPlainText(NoteType.MEMO_RICH, resolved)
                } else {
                    resolved
                }
            }
            return note.plainText
        }
        return resolveNotePlainText(note)
    }
}
