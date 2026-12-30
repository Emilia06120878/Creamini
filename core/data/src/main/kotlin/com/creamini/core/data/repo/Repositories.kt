package com.creamini.core.data.repo

import com.creamini.core.data.db.AiAnnotationEntity
import com.creamini.core.data.db.CalendarEventEntity
import com.creamini.core.data.db.ChineseTokenizer
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.DraftRecoveryEntity
import com.creamini.core.data.db.FolderEntity
import com.creamini.core.data.db.ItemLinkEntity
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepository @Inject constructor(
    private val db: CreaminiDatabase,
    private val reminderScheduler: ReminderScheduler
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
        entity?.toDomain(db.tagDao().getTagsForNote(entity.id))
    }

    fun observeNotesInRange(startMillis: Long, endMillis: Long): Flow<List<Note>> =
        db.noteDao().observeNotesInDateRange(startMillis, endMillis).map { list ->
            list.map { it.toDomain(emptyList()) }
        }

    suspend fun getNote(id: String): Note? = db.noteDao().getById(id)?.let {
        it.toDomain(db.tagDao().getTagsForNote(it.id))
    }

    suspend fun findDuplicateByHash(contentRaw: String, type: NoteType): Note? {
        val hash = RichDocConverter.sha256(contentRaw)
        return db.noteDao().findByHash(hash, type.name)?.toDomain(emptyList())
    }

    suspend fun saveNote(note: Note): Note {
        val now = System.currentTimeMillis()
        val existing = db.noteDao().getById(note.id)
        val effectiveSortOrder = if (existing == null && note.type == NoteType.AI_CHAT && note.sortOrder == 0) {
            (db.noteDao().getMinAiChatSortOrder() ?: 0) - 1
        } else {
            note.sortOrder
        }
        val plain = RichDocConverter.extractPlainText(note.type, note.contentRaw)
        val hash = RichDocConverter.sha256(note.contentRaw)
        val richBlocks = if (note.type == NoteType.MEMO_RICH) RichDocConverter.decode(note.contentRaw).blocks else emptyList()
        val thumb = richBlocks.filterIsInstance<RichBlock.ImageBlock>().firstOrNull()?.localPath
            ?: richBlocks.filterIsInstance<RichBlock.SketchBlock>().firstOrNull()?.previewPath
            ?: note.thumbnailPath
        val entity = NoteEntity(
            id = note.id,
            type = note.type.name,
            title = note.title,
            contentRaw = note.contentRaw,
            plainText = plain,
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
        return entity.toDomain(note.tags.map { TagEntity(it.id, it.name, it.createdAt, it.updatedAt) })
    }

    suspend fun saveDraftRecovery(noteId: String, type: NoteType, title: String, contentRaw: String) {
        db.draftRecoveryDao().save(
            DraftRecoveryEntity(noteId, type.name, title, contentRaw, System.currentTimeMillis())
        )
    }

    suspend fun getLatestCrashDraft(): DraftRecoveryEntity? = db.draftRecoveryDao().getLatest()

    suspend fun clearDraft(noteId: String) = db.draftRecoveryDao().clear(noteId)

    suspend fun updateReadProgress(noteId: String, progress: Float, anchor: String?) {
        db.noteDao().updateReadProgress(noteId, progress.coerceIn(0f, 1f), anchor)
    }

    suspend fun setPinned(ids: List<String>, pinned: Boolean) = db.noteDao().setPinned(ids, pinned, System.currentTimeMillis())
    suspend fun setStarred(id: String, starred: Boolean) = db.noteDao().setStarred(id, starred, System.currentTimeMillis())
    suspend fun setArchived(ids: List<String>, archived: Boolean) = db.noteDao().setArchived(ids, archived, System.currentTimeMillis())
    suspend fun setPrivate(ids: List<String>, isPrivate: Boolean) {
        db.noteDao().setPrivate(ids, isPrivate, System.currentTimeMillis())
        ids.forEach { id -> db.noteDao().getById(id)?.let { indexNoteForSearch(it) } }
    }
    suspend fun moveToFolder(ids: List<String>, folderId: String?) = db.noteDao().moveToFolder(ids, folderId, System.currentTimeMillis())
    suspend fun setColor(id: String, colorKey: CardColorKey) = db.noteDao().setColor(id, colorKey.name, System.currentTimeMillis())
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
    suspend fun hardDelete(ids: List<String>) {
        db.noteDao().hardDelete(ids)
        ids.forEach { id ->
            db.mediaAssetDao().deleteForNote(id)
            db.searchDao().deleteByKey("MEMO:$id")
            db.searchDao().deleteByKey("AI_CHAT:$id")
        }
    }
    suspend fun purgeExpiredTrash(days: Int = 30): Int {
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        return db.noteDao().purgeExpiredTrash(cutoff)
    }
    suspend fun wipeAllPrivateNotes() = db.noteDao().deleteAllPrivateNotes()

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
        noteIds.forEach { db.tagDao().attachTagToNote(NoteTagCrossRef(it, tagId)) }
    }

    suspend fun detachTagFromNote(noteId: String, tagId: String) = db.tagDao().detachTagFromNote(noteId, tagId)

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
        db.searchDao().replaceIndexItem(
            SearchIndexMetaEntity(
                itemKey = key,
                itemType = itemType,
                itemId = note.id,
                isPrivate = note.isPrivate,
                titleTokens = ChineseTokenizer.tokenizeForIndex(note.title),
                bodyTokens = ChineseTokenizer.tokenizeForIndex(note.plainText.take(20_000)),
                titleRaw = note.title,
                snippetSource = note.plainText.take(400),
                colorKey = note.colorKey,
                aiModelTag = note.aiModelTag,
                timestampMillis = note.updatedAt
            )
        )
    }

    private fun NoteEntity.toDomain(tags: List<TagEntity>): Note = Note(
        id = id,
        type = runCatching { NoteType.valueOf(type) }.getOrDefault(NoteType.MEMO_RICH),
        title = title,
        contentRaw = contentRaw,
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
    }

    suspend fun addSubtask(todoId: String, title: String) {
        val existing = db.todoDao().getSubtasks(todoId)
        db.todoDao().upsertSubtask(SubtaskEntity(newUuid(), todoId, title.trim(), false, existing.size))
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
        db.searchDao().replaceIndexItem(
            SearchIndexMetaEntity(
                itemKey = key,
                itemType = LinkItemType.TODO.name,
                itemId = entity.id,
                isPrivate = false,
                titleTokens = ChineseTokenizer.tokenizeForIndex(entity.title),
                bodyTokens = ChineseTokenizer.tokenizeForIndex(entity.notes),
                titleRaw = entity.title,
                snippetSource = entity.notes.take(240),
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
        val triggerAt = entity.startAtMillis - offset * 60_000L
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
                bodyTokens = ChineseTokenizer.tokenizeForIndex("${entity.location} ${entity.description}"),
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

@Singleton
class SearchRepository @Inject constructor(
    private val db: CreaminiDatabase
) {
    fun observeHistory(): Flow<List<String>> = db.searchDao().observeHistory().map { list -> list.map { it.query } }

    suspend fun saveHistory(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            db.searchDao().saveHistory(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun clearHistory() = db.searchDao().clearHistory()

    suspend fun search(filter: SearchFilter, searchPrivateOnly: Boolean = false): List<SearchResultItem> {
        val ftsQuery = ChineseTokenizer.buildFtsQuery(filter.query)
        val rawHits = if (ftsQuery.isNotBlank()) {
            db.searchDao().searchFts(ftsQuery, includePrivateOnly = searchPrivateOnly)
        } else {
            emptyList()
        }

        val noteCache = if (rawHits.any { it.itemType == LinkItemType.MEMO.name || it.itemType == LinkItemType.AI_CHAT.name }) {
            db.noteDao().getAllRaw().associateBy { it.id }
        } else {
            emptyMap()
        }
        val noteTagsMap = if (filter.tagIds.isNotEmpty()) {
            db.tagDao().getAllNoteTags().groupBy({ it.noteId }, { it.tagId })
        } else {
            emptyMap()
        }

        val colorFilter = filter.colorKey
        val aiModelFilter = filter.aiModelTag
        val fromMillisFilter = filter.fromMillis
        val toMillisFilter = filter.toMillis
        val folderFilter = filter.folderId

        return rawHits.mapNotNull { hit ->
            val type = runCatching { LinkItemType.valueOf(hit.itemType) }.getOrNull() ?: return@mapNotNull null
            if (type !in filter.targetTypes) return@mapNotNull null
            if (colorFilter != null && hit.colorKey != colorFilter.name) return@mapNotNull null
            if (aiModelFilter != null && hit.aiModelTag != aiModelFilter) return@mapNotNull null
            if (fromMillisFilter != null && hit.timestampMillis < fromMillisFilter) return@mapNotNull null
            if (toMillisFilter != null && hit.timestampMillis > toMillisFilter) return@mapNotNull null

            if (type == LinkItemType.MEMO || type == LinkItemType.AI_CHAT) {
                val note = noteCache[hit.itemId] ?: return@mapNotNull null
                if (folderFilter != null && note.folderId != folderFilter) return@mapNotNull null
                if (filter.tagIds.isNotEmpty()) {
                    val attached = noteTagsMap[note.id].orEmpty().toSet()
                    if (filter.tagIds.none { it in attached }) return@mapNotNull null
                }
                if (filter.onlyWithImages && !note.hasImage) return@mapNotNull null
                if (filter.onlyWithAudio && !note.hasAudio) return@mapNotNull null
                if (filter.onlyWithSketch && !note.hasSketch) return@mapNotNull null
                if (filter.onlyWithAttachment && !note.hasAttachment) return@mapNotNull null
            }

            SearchResultItem(
                itemType = type,
                itemId = hit.itemId,
                title = hit.titleRaw.ifBlank { "(无标题)" },
                snippet = extractMatchSnippet(hit.snippetSource, filter.query),
                colorKey = runCatching { CardColorKey.valueOf(hit.colorKey) }.getOrDefault(CardColorKey.DEFAULT),
                aiModelTag = hit.aiModelTag,
                timestampMillis = hit.timestampMillis
            )
        }
    }

    private fun extractMatchSnippet(source: String, query: String): String {
        if (source.isBlank()) return ""
        val idx = source.indexOf(query.trim(), ignoreCase = true)
        if (idx < 0) return source.take(120)
        val start = (idx - 28).coerceAtLeast(0)
        val end = (idx + query.length + 72).coerceAtMost(source.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < source.length) "…" else ""
        return "$prefix${source.substring(start, end)}$suffix"
    }
}
