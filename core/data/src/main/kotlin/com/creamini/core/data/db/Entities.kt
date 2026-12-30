package com.creamini.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val scope: String, // MEMO, AI_CHAT
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["type", "isPrivate", "isArchived", "deletedAt"]),
        Index(value = ["folderId"]),
        Index(value = ["aiModelTag"]),
        Index(value = ["contentHash"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val type: String, // MEMO_RICH, MEMO_MD, AI_CHAT
    val title: String,
    val contentRaw: String,
    val plainText: String,
    val folderId: String? = null,
    val colorKey: String = "DEFAULT",
    val aiModelTag: String? = null,
    val readProgress: Float = 0f,
    val lastReadAnchor: String? = null,
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isPrivate: Boolean = false,
    val isConflictCopy: Boolean = false,
    val sortOrder: Int = 0,
    val contentHash: String = "",
    val thumbnailPath: String? = null,
    val hasImage: Boolean = false,
    val hasAudio: Boolean = false,
    val hasSketch: Boolean = false,
    val hasAttachment: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tagId"],
    indices = [Index(value = ["tagId"])]
)
data class NoteTagCrossRef(
    val noteId: String,
    val tagId: String
)

/**
 * Unified full-text search index across Memos, AI Chats, Todos, and Calendar Events.
 * Stores pre-tokenized CJK bigrams + ASCII words for instant substring lookup.
 * Note: Private notes are indexed with isPrivate=1 and filtered strictly at query time.
 */
@Entity(tableName = "search_index_meta")
data class SearchIndexMetaEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val itemKey: String, // e.g. "MEMO:<id>"
    val itemType: String,
    val itemId: String,
    val isPrivate: Boolean,
    val titleTokens: String,
    val bodyTokens: String,
    val titleRaw: String,
    val snippetSource: String,
    val colorKey: String,
    val aiModelTag: String?,
    val timestampMillis: Long
)

@Fts4(contentEntity = SearchIndexMetaEntity::class)
@Entity(tableName = "search_index_fts")
data class SearchIndexFtsEntity(
    @ColumnInfo(name = "titleTokens") val titleTokens: String,
    @ColumnInfo(name = "bodyTokens") val bodyTokens: String
)

@Entity(
    tableName = "ai_annotations",
    indices = [Index(value = ["noteId"])]
)
data class AiAnnotationEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val quoteText: String,
    val prefixContext: String,
    val suffixContext: String,
    val startOffset: Int,
    val highlightColorKey: String,
    val comment: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "media_assets",
    indices = [Index(value = ["noteId"]), Index(value = ["sha256"])]
)
data class MediaAssetEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val kind: String, // IMAGE, AUDIO, SKETCH, FILE
    val sha256: String,
    val localPath: String,
    val sketchVectorPath: String? = null,
    val originalName: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val createdAt: Long
)

@Entity(tableName = "note_templates")
data class NoteTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val noteType: String,
    val titleTemplate: String,
    val contentRaw: String,
    val isBuiltIn: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "draft_recovery")
data class DraftRecoveryEntity(
    @PrimaryKey val noteId: String,
    val noteType: String,
    val title: String,
    val contentRaw: String,
    val savedAt: Long
)

@Entity(tableName = "todo_lists")
data class TodoListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "todos",
    indices = [Index(value = ["listId"]), Index(value = ["isCompleted", "dueAtMillis"])]
)
data class TodoEntity(
    @PrimaryKey val id: String,
    val listId: String? = null,
    val title: String,
    val notes: String = "",
    val priority: Int = 0,
    val dueAtMillis: Long? = null,
    val hasDueTime: Boolean = false,
    val reminderAtMillis: Long? = null,
    val recurrenceJson: String? = null,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "todo_tags",
    primaryKeys = ["todoId", "tagId"],
    indices = [Index(value = ["tagId"])]
)
data class TodoTagCrossRef(
    val todoId: String,
    val tagId: String
)

@Entity(
    tableName = "subtasks",
    indices = [Index(value = ["todoId"])]
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val todoId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "calendar_events",
    indices = [Index(value = ["startAtMillis", "endAtMillis"])]
)
data class CalendarEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val colorKey: String = "AMBER",
    val isAllDay: Boolean = false,
    val startAtMillis: Long,
    val endAtMillis: Long,
    val timezoneId: String = "Asia/Shanghai",
    val reminderOffsetMinutes: Int? = 15,
    val recurrenceJson: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "reminders",
    indices = [Index(value = ["targetType", "targetId"]), Index(value = ["triggerAtMillis"])]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val targetType: String, // MEMO, TODO, EVENT
    val targetId: String,
    val title: String,
    val body: String = "",
    val triggerAtMillis: Long,
    val offsetMinutes: Int = 0,
    val isFired: Boolean = false,
    val isDismissed: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "item_links",
    indices = [
        Index(value = ["sourceType", "sourceId"]),
        Index(value = ["targetType", "targetId"])
    ]
)
data class ItemLinkEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val sourceId: String,
    val targetType: String,
    val targetId: String,
    val createdAt: Long
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val entityKey: String, // e.g. "NOTE:<uuid>"
    val lastSyncedHash: String,
    val lastSyncedUpdatedAt: Long,
    val lastSyncTime: Long
)
