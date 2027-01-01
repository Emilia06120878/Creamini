package com.creamini.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE scope = :scope AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeByScope(scope: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllActive(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("UPDATE folders SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tags: List<TagEntity>)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        SELECT t.* FROM tags t
        INNER JOIN note_tags nt ON nt.tagId = t.id
        WHERE nt.noteId = :noteId
        ORDER BY t.name ASC
        """
    )
    suspend fun getTagsForNote(noteId: String): List<TagEntity>

    @Query("SELECT * FROM note_tags")
    suspend fun getAllNoteTags(): List<NoteTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTagToNote(ref: NoteTagCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTagsToNotes(refs: List<NoteTagCrossRef>)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun detachTagFromNote(noteId: String, tagId: String)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun clearTagsForNote(noteId: String)

    @Query(
        """
        SELECT t.* FROM tags t
        INNER JOIN todo_tags tt ON tt.tagId = t.id
        WHERE tt.todoId = :todoId
        ORDER BY t.name ASC
        """
    )
    suspend fun getTagsForTodo(todoId: String): List<TagEntity>

    @Query("SELECT * FROM todo_tags")
    suspend fun getAllTodoTags(): List<TodoTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTagToTodo(ref: TodoTagCrossRef)

    @Query("DELETE FROM todo_tags WHERE todoId = :todoId")
    suspend fun clearTagsForTodo(todoId: String)
}

@Dao
interface NoteDao {
    @Query(
        """
        SELECT * FROM notes
        WHERE type IN ('MEMO_RICH', 'MEMO_MD')
          AND isPrivate = 0 AND isArchived = 0 AND deletedAt IS NULL
        ORDER BY isPinned DESC, updatedAt DESC
        """
    )
    fun observeActiveMemos(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT * FROM notes
        WHERE type = 'AI_CHAT'
          AND isPrivate = 0 AND isArchived = 0 AND deletedAt IS NULL
        ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC
        """
    )
    fun observeActiveAiChats(): Flow<List<NoteEntity>>

    @Query("SELECT MIN(sortOrder) FROM notes WHERE type = 'AI_CHAT' AND deletedAt IS NULL")
    suspend fun getMinAiChatSortOrder(): Int?

    @Query(
        """
        SELECT * FROM notes
        WHERE isPrivate = 0 AND isArchived = 1 AND deletedAt IS NULL
        ORDER BY updatedAt DESC
        """
    )
    fun observeArchived(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT * FROM notes
        WHERE deletedAt IS NOT NULL
        ORDER BY deletedAt DESC
        """
    )
    fun observeTrash(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT * FROM notes
        WHERE isPrivate = 1 AND deletedAt IS NULL
        ORDER BY isPinned DESC, updatedAt DESC
        """
    )
    fun observePrivateNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE contentHash = :hash AND type = :type AND deletedAt IS NULL LIMIT 1")
    suspend fun findByHash(hash: String, type: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllRaw(): List<NoteEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE isPrivate = 0 AND deletedAt IS NULL
          AND ((createdAt BETWEEN :startMillis AND :endMillis) OR (updatedAt BETWEEN :startMillis AND :endMillis))
        ORDER BY updatedAt DESC
        """
    )
    fun observeNotesInDateRange(startMillis: Long, endMillis: Long): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("UPDATE notes SET readProgress = :progress, lastReadAnchor = :anchor WHERE id = :id")
    suspend fun updateReadProgress(id: String, progress: Float, anchor: String?)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPinned(ids: List<String>, pinned: Boolean, now: Long)

    @Query("UPDATE notes SET isStarred = :starred, updatedAt = :now WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean, now: Long)

    @Query("UPDATE notes SET isArchived = :archived, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setArchived(ids: List<String>, archived: Boolean, now: Long)

    @Query("UPDATE notes SET isPrivate = :isPrivate, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPrivate(ids: List<String>, isPrivate: Boolean, now: Long)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun moveToFolder(ids: List<String>, folderId: String?, now: Long)

    @Query("UPDATE notes SET colorKey = :colorKey, updatedAt = :now WHERE id = :id")
    suspend fun setColor(id: String, colorKey: String, now: Long)

    @Query("UPDATE notes SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: String, sortOrder: Int)

    @Query("UPDATE notes SET deletedAt = :now, updatedAt = :now WHERE id IN (:ids)")
    suspend fun softDelete(ids: List<String>, now: Long)

    @Query("UPDATE notes SET deletedAt = NULL, updatedAt = :now WHERE id IN (:ids)")
    suspend fun restoreFromTrash(ids: List<String>, now: Long)

    @Query("DELETE FROM notes WHERE id IN (:ids)")
    suspend fun hardDelete(ids: List<String>)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long): Int

    @Query("DELETE FROM notes WHERE isPrivate = 1")
    suspend fun deleteAllPrivateNotes()
}

@Dao
interface AiAnnotationDao {
    @Query("SELECT * FROM ai_annotations WHERE noteId = :noteId ORDER BY startOffset ASC, createdAt ASC")
    fun observeForNote(noteId: String): Flow<List<AiAnnotationEntity>>

    @Query("SELECT * FROM ai_annotations WHERE noteId = :noteId ORDER BY startOffset ASC, createdAt ASC")
    suspend fun getForNote(noteId: String): List<AiAnnotationEntity>

    @Query("SELECT * FROM ai_annotations")
    suspend fun getAll(): List<AiAnnotationEntity>

    @Query("SELECT COUNT(*) FROM ai_annotations")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(annotation: AiAnnotationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(annotations: List<AiAnnotationEntity>)

    @Query("DELETE FROM ai_annotations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MediaAssetDao {
    @Query("SELECT * FROM media_assets WHERE noteId = :noteId ORDER BY createdAt ASC")
    fun observeForNote(noteId: String): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE noteId = :noteId")
    suspend fun getForNote(noteId: String): List<MediaAssetEntity>

    @Query("SELECT * FROM media_assets")
    suspend fun getAll(): List<MediaAssetEntity>

    @Query("SELECT COUNT(*) FROM media_assets WHERE sha256 = :sha256")
    suspend fun countBySha256(sha256: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(asset: MediaAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(assets: List<MediaAssetEntity>)

    @Query("DELETE FROM media_assets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media_assets WHERE noteId = :noteId")
    suspend fun deleteForNote(noteId: String)
}

@Dao
interface NoteTemplateDao {
    @Query("SELECT * FROM note_templates ORDER BY isBuiltIn DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteTemplateEntity>>

    @Query("SELECT * FROM note_templates")
    suspend fun getAll(): List<NoteTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: NoteTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIfAbsent(templates: List<NoteTemplateEntity>)

    @Query("DELETE FROM note_templates WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String)
}

@Dao
interface DraftRecoveryDao {
    @Query("SELECT * FROM draft_recovery ORDER BY savedAt DESC LIMIT 1")
    suspend fun getLatest(): DraftRecoveryEntity?

    @Query("SELECT * FROM draft_recovery WHERE noteId = :noteId LIMIT 1")
    suspend fun getByNoteId(noteId: String): DraftRecoveryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(draft: DraftRecoveryEntity)

    @Query("DELETE FROM draft_recovery WHERE noteId = :noteId")
    suspend fun clear(noteId: String)

    @Query("DELETE FROM draft_recovery")
    suspend fun clearAll()
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo_lists WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeLists(): Flow<List<TodoListEntity>>

    @Query("SELECT * FROM todo_lists WHERE deletedAt IS NULL")
    suspend fun getAllLists(): List<TodoListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertList(list: TodoListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLists(lists: List<TodoListEntity>)

    @Query("UPDATE todo_lists SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteList(id: String, now: Long)

    @Query("SELECT * FROM todos WHERE deletedAt IS NULL ORDER BY isCompleted ASC, sortOrder ASC, dueAtMillis ASC, updatedAt DESC")
    fun observeAllActive(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos WHERE deletedAt IS NULL AND isCompleted = 0 AND dueAtMillis IS NOT NULL AND dueAtMillis <= :endOfDayMillis ORDER BY priority DESC, dueAtMillis ASC")
    suspend fun getTodayDueTodos(endOfDayMillis: Long): List<TodoEntity>

    @Query("SELECT * FROM todos WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TodoEntity?

    @Query("SELECT * FROM todos")
    suspend fun getAllRaw(): List<TodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(todo: TodoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodos(todos: List<TodoEntity>)

    @Query("UPDATE todos SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int)

    @Query("UPDATE todos SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteTodo(id: String, now: Long)

    @Query("SELECT * FROM subtasks WHERE todoId = :todoId ORDER BY sortOrder ASC")
    fun observeSubtasks(todoId: String): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE todoId = :todoId ORDER BY sortOrder ASC")
    suspend fun getSubtasks(todoId: String): List<SubtaskEntity>

    @Query("SELECT * FROM subtasks")
    suspend fun getAllSubtasks(): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(subtask: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteSubtask(id: String)
}

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events WHERE deletedAt IS NULL ORDER BY startAtMillis ASC")
    fun observeAllActive(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE deletedAt IS NULL")
    suspend fun getAllActive(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events")
    suspend fun getAllRaw(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CalendarEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: CalendarEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<CalendarEventEntity>)

    @Query("UPDATE calendar_events SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE isFired = 0 AND isDismissed = 0 ORDER BY triggerAtMillis ASC")
    suspend fun getPendingReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE targetType = :targetType AND targetId = :targetId ORDER BY triggerAtMillis ASC")
    fun observeForTarget(targetType: String, targetId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reminders: List<ReminderEntity>)

    @Query("UPDATE reminders SET isFired = 1, updatedAt = :now WHERE id = :id")
    suspend fun markFired(id: String, now: Long)

    @Query("UPDATE reminders SET isFired = 1, updatedAt = :now WHERE id = :id AND isFired = 0 AND isDismissed = 0")
    suspend fun markFiredIfPending(id: String, now: Long): Int

    @Query("UPDATE reminders SET isDismissed = 1, updatedAt = :now WHERE id = :id")
    suspend fun markDismissed(id: String, now: Long)

    @Query("UPDATE reminders SET triggerAtMillis = :newTrigger, isFired = 0, updatedAt = :now WHERE id = :id")
    suspend fun snooze(id: String, newTrigger: Long, now: Long)

    @Query("DELETE FROM reminders WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun deleteForTarget(targetType: String, targetId: String)
}

@Dao
interface ItemLinkDao {
    @Query(
        """
        SELECT * FROM item_links
        WHERE (sourceType = :type AND sourceId = :id)
           OR (targetType = :type AND targetId = :id)
        ORDER BY createdAt DESC
        """
    )
    fun observeLinksFor(type: String, id: String): Flow<List<ItemLinkEntity>>

    @Query("SELECT * FROM item_links")
    suspend fun getAll(): List<ItemLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: ItemLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(links: List<ItemLinkEntity>)

    @Query("DELETE FROM item_links WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SearchDao {
    @Query("DELETE FROM search_index_meta WHERE itemKey = :itemKey")
    suspend fun deleteByKey(itemKey: String)

    @Query("DELETE FROM search_index_meta WHERE isPrivate = 1")
    suspend fun deletePrivateMeta()

    @Query("DELETE FROM search_index_meta")
    suspend fun clearAllMeta()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(meta: SearchIndexMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetaAll(items: List<SearchIndexMetaEntity>)

    @Transaction
    suspend fun replaceIndexItem(meta: SearchIndexMetaEntity) {
        deleteByKey(meta.itemKey)
        insertMeta(meta)
    }

    @Transaction
    suspend fun replaceAllMeta(items: List<SearchIndexMetaEntity>) {
        clearAllMeta()
        if (items.isNotEmpty()) {
            insertMetaAll(items)
        }
    }

    @Query(
        """
        SELECT m.* FROM search_index_meta m
        JOIN search_index_fts f ON m.rowId = f.rowid
        WHERE search_index_fts MATCH :ftsQuery
          AND m.isPrivate = :includePrivateOnly
        ORDER BY m.timestampMillis DESC
        LIMIT 200
        """
    )
    suspend fun searchFts(ftsQuery: String, includePrivateOnly: Boolean = false): List<SearchIndexMetaEntity>

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
    fun observeHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHistory(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteHistory(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearHistory()
}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state")
    suspend fun getAll(): List<SyncStateEntity>

    @Query("SELECT * FROM sync_state WHERE entityKey = :key LIMIT 1")
    suspend fun get(key: String): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: SyncStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(states: List<SyncStateEntity>)

    @Query("DELETE FROM sync_state")
    suspend fun clearAll()
}
