package com.creamini.core.data.sync

import android.content.Context
import android.net.Uri
import com.creamini.core.data.db.AiAnnotationEntity
import com.creamini.core.data.db.CalendarEventEntity
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.FolderEntity
import com.creamini.core.data.db.ItemLinkEntity
import com.creamini.core.data.db.MediaAssetEntity
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.db.NoteEntity
import com.creamini.core.data.db.NoteTagCrossRef
import com.creamini.core.data.db.NoteTemplateEntity
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.data.db.SubtaskEntity
import com.creamini.core.data.db.TagEntity
import com.creamini.core.data.db.TodoEntity
import com.creamini.core.data.db.TodoListEntity
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.model.NoteType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class FullBackupSnapshot(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val folders: List<FolderBackup> = emptyList(),
    val tags: List<TagBackup> = emptyList(),
    val notes: List<NoteBackup> = emptyList(),
    val noteTags: List<NoteTagBackup> = emptyList(),
    val annotations: List<AnnotationBackup> = emptyList(),
    val templates: List<TemplateBackup> = emptyList(),
    val todoLists: List<TodoListBackup> = emptyList(),
    val todos: List<TodoBackup> = emptyList(),
    val subtasks: List<SubtaskBackup> = emptyList(),
    val events: List<EventBackup> = emptyList(),
    val reminders: List<ReminderBackup> = emptyList(),
    val links: List<LinkBackup> = emptyList(),
    val mediaAssets: List<MediaAssetBackup> = emptyList()
)

@Serializable data class FolderBackup(val id: String, val name: String, val scope: String, val sortOrder: Int, val createdAt: Long, val updatedAt: Long, val deletedAt: Long?)
@Serializable data class TagBackup(val id: String, val name: String, val createdAt: Long, val updatedAt: Long)
@Serializable data class NoteTagBackup(val noteId: String, val tagId: String)
@Serializable data class NoteBackup(val id: String, val type: String, val title: String, val contentRaw: String, val plainText: String, val folderId: String?, val colorKey: String, val aiModelTag: String?, val readProgress: Float, val isPinned: Boolean, val isStarred: Boolean, val isArchived: Boolean, val isPrivate: Boolean, val sortOrder: Int, val contentHash: String, val createdAt: Long, val updatedAt: Long, val deletedAt: Long?)
@Serializable data class AnnotationBackup(val id: String, val noteId: String, val quoteText: String, val prefixContext: String, val suffixContext: String, val startOffset: Int, val highlightColorKey: String, val comment: String, val createdAt: Long, val updatedAt: Long)
@Serializable data class TemplateBackup(val id: String, val name: String, val description: String, val noteType: String, val titleTemplate: String, val contentRaw: String, val isBuiltIn: Boolean, val createdAt: Long, val updatedAt: Long)
@Serializable data class TodoListBackup(val id: String, val name: String, val colorKey: String, val iconKey: String, val sortOrder: Int, val createdAt: Long, val updatedAt: Long, val deletedAt: Long?)
@Serializable data class TodoBackup(val id: String, val listId: String?, val title: String, val notes: String, val priority: Int, val dueAtMillis: Long?, val hasDueTime: Boolean, val reminderAtMillis: Long?, val recurrenceJson: String?, val isCompleted: Boolean, val completedAtMillis: Long?, val sortOrder: Int, val createdAt: Long, val updatedAt: Long, val deletedAt: Long?)
@Serializable data class SubtaskBackup(val id: String, val todoId: String, val title: String, val isCompleted: Boolean, val sortOrder: Int)
@Serializable data class EventBackup(val id: String, val title: String, val description: String, val location: String, val colorKey: String, val isAllDay: Boolean, val startAtMillis: Long, val endAtMillis: Long, val timezoneId: String, val reminderOffsetMinutes: Int?, val recurrenceJson: String?, val createdAt: Long, val updatedAt: Long, val deletedAt: Long?)
@Serializable data class ReminderBackup(val id: String, val targetType: String, val targetId: String, val title: String, val body: String, val triggerAtMillis: Long, val offsetMinutes: Int, val isFired: Boolean, val isDismissed: Boolean, val createdAt: Long, val updatedAt: Long)
@Serializable data class LinkBackup(val id: String, val sourceType: String, val sourceId: String, val targetType: String, val targetId: String, val createdAt: Long)
@Serializable data class MediaAssetBackup(val id: String, val noteId: String, val kind: String, val sha256: String, val zipEntryName: String, val originalName: String, val mimeType: String, val sizeBytes: Long, val durationMs: Long, val createdAt: Long)

@Singleton
class LocalBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: CreaminiDatabase,
    private val mediaStorage: MediaStorageManager,
    private val searchRepository: SearchRepository,
    private val reminderScheduler: ReminderScheduler,
    private val bodyStorage: NoteBodyStorage,
    private val json: Json
) {
    suspend fun exportFullZip(outputStream: OutputStream): Int = withContext(Dispatchers.IO) {
        val mediaEntities = database.mediaAssetDao().getAll()
        val mediaBackups = mediaEntities.map { m ->
            val file = File(m.localPath)
            val entryName = "media/${m.sha256}_${file.name}"
            MediaAssetBackup(
                id = m.id,
                noteId = m.noteId,
                kind = m.kind,
                sha256 = m.sha256,
                zipEntryName = entryName,
                originalName = m.originalName,
                mimeType = m.mimeType,
                sizeBytes = m.sizeBytes,
                durationMs = m.durationMs,
                createdAt = m.createdAt
            )
        }

        val snapshot = FullBackupSnapshot(
            folders = database.folderDao().getAllActive().map {
                FolderBackup(it.id, it.name, it.scope, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
            },
            tags = database.tagDao().getAll().map { TagBackup(it.id, it.name, it.createdAt, it.updatedAt) },
            notes = database.noteDao().getAllRaw().map {
                val resolvedRaw = bodyStorage.resolveContent(it.contentRaw)
                NoteBackup(
                    it.id, it.type, it.title, resolvedRaw, it.plainText, it.folderId, it.colorKey,
                    it.aiModelTag, it.readProgress, it.isPinned, it.isStarred, it.isArchived,
                    it.isPrivate, it.sortOrder, it.contentHash, it.createdAt, it.updatedAt, it.deletedAt
                )
            },
            noteTags = database.tagDao().getAllNoteTags().map { NoteTagBackup(it.noteId, it.tagId) },
            annotations = database.aiAnnotationDao().getAll().map {
                AnnotationBackup(it.id, it.noteId, it.quoteText, it.prefixContext, it.suffixContext, it.startOffset, it.highlightColorKey, it.comment, it.createdAt, it.updatedAt)
            },
            templates = database.noteTemplateDao().getAll().map {
                TemplateBackup(it.id, it.name, it.description, it.noteType, it.titleTemplate, it.contentRaw, it.isBuiltIn, it.createdAt, it.updatedAt)
            },
            todoLists = database.todoDao().getAllLists().map {
                TodoListBackup(it.id, it.name, it.colorKey, it.iconKey, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
            },
            todos = database.todoDao().getAllRaw().map {
                TodoBackup(it.id, it.listId, it.title, it.notes, it.priority, it.dueAtMillis, it.hasDueTime, it.reminderAtMillis, it.recurrenceJson, it.isCompleted, it.completedAtMillis, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
            },
            subtasks = database.todoDao().getAllSubtasks().map {
                SubtaskBackup(it.id, it.todoId, it.title, it.isCompleted, it.sortOrder)
            },
            events = database.calendarEventDao().getAllRaw().map {
                EventBackup(it.id, it.title, it.description, it.location, it.colorKey, it.isAllDay, it.startAtMillis, it.endAtMillis, it.timezoneId, it.reminderOffsetMinutes, it.recurrenceJson, it.createdAt, it.updatedAt, it.deletedAt)
            },
            reminders = database.reminderDao().getAll().map {
                ReminderBackup(it.id, it.targetType, it.targetId, it.title, it.body, it.triggerAtMillis, it.offsetMinutes, it.isFired, it.isDismissed, it.createdAt, it.updatedAt)
            },
            links = database.itemLinkDao().getAll().map {
                LinkBackup(it.id, it.sourceType, it.sourceId, it.targetType, it.targetId, it.createdAt)
            },
            mediaAssets = mediaBackups
        )

        val snapshotJson = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val checksum = MediaStorageManager.sha256Bytes(snapshotJson)

        ZipOutputStream(outputStream).use { zos ->
            zos.putNextEntry(ZipEntry("data.json"))
            zos.write(snapshotJson)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("checksum.sha256"))
            zos.write(checksum.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            val writtenEntries = mutableSetOf<String>()
            mediaEntities.zip(mediaBackups).forEach { (entity, backup) ->
                val f = File(entity.localPath)
                if (f.exists() && writtenEntries.add(backup.zipEntryName)) {
                    zos.putNextEntry(ZipEntry(backup.zipEntryName))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        snapshot.notes.size + snapshot.todos.size + snapshot.events.size
    }

    suspend fun restoreFromZip(inputStream: InputStream): Int = withContext(Dispatchers.IO) {
        var dataBytes: ByteArray? = null
        var expectedChecksum: String? = null
        val extractedMedia = mutableMapOf<String, File>()
        val restoredDir = File(mediaStorage.mediaRootDir, "restored").apply { mkdirs() }

        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "data.json" -> dataBytes = zis.readBytes()
                    name == "checksum.sha256" -> expectedChecksum = zis.readBytes().toString(Charsets.UTF_8).trim()
                    name.startsWith("media/") && !entry.isDirectory -> {
                        val safeName = name.substringAfterLast('/').replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        val outFile = File(restoredDir, safeName)
                        outFile.writeBytes(zis.readBytes())
                        extractedMedia[name] = outFile
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val payload = dataBytes ?: throw IllegalArgumentException("Invalid backup ZIP: missing data.json")
        if (!expectedChecksum.isNullOrBlank()) {
            val actual = MediaStorageManager.sha256Bytes(payload)
            require(actual.equals(expectedChecksum, ignoreCase = true)) { "Backup integrity checksum mismatch" }
        }

        val snapshot = json.decodeFromString<FullBackupSnapshot>(payload.toString(Charsets.UTF_8))

        database.folderDao().upsertAll(snapshot.folders.map {
            FolderEntity(it.id, it.name, it.scope, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
        })
        database.tagDao().upsertAll(snapshot.tags.map { TagEntity(it.id, it.name, it.createdAt, it.updatedAt) })
        database.noteDao().upsertAll(snapshot.notes.map {
            val typeEnum = runCatching { NoteType.valueOf(it.type) }.getOrDefault(NoteType.MEMO_MD)
            val actualRaw = bodyStorage.resolveContent(it.contentRaw)
            val fullPlain = RichDocConverter.extractPlainText(typeEnum, actualRaw).ifBlank { it.plainText }
            val prepared = bodyStorage.prepareNoteForDb(it.id, actualRaw, fullPlain)
            val hash = it.contentHash.ifBlank { RichDocConverter.sha256(actualRaw) }
            NoteEntity(
                it.id, it.type, it.title, prepared.dbContentRaw, prepared.dbPlainText, it.folderId, it.colorKey,
                it.aiModelTag, it.readProgress, null, it.isPinned, it.isStarred, it.isArchived,
                it.isPrivate, false, it.sortOrder, hash, null, false, false, false, false,
                it.createdAt, it.updatedAt, it.deletedAt
            )
        })
        database.tagDao().attachTagsToNotes(snapshot.noteTags.map { NoteTagCrossRef(it.noteId, it.tagId) })
        database.aiAnnotationDao().upsertAll(snapshot.annotations.map {
            AiAnnotationEntity(it.id, it.noteId, it.quoteText, it.prefixContext, it.suffixContext, it.startOffset, it.highlightColorKey, it.comment, it.createdAt, it.updatedAt)
        })
        database.noteTemplateDao().insertAllIfAbsent(snapshot.templates.map {
            NoteTemplateEntity(it.id, it.name, it.description, it.noteType, it.titleTemplate, it.contentRaw, it.isBuiltIn, it.createdAt, it.updatedAt)
        })
        database.todoDao().upsertLists(snapshot.todoLists.map {
            TodoListEntity(it.id, it.name, it.colorKey, it.iconKey, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
        })
        database.todoDao().upsertTodos(snapshot.todos.map {
            TodoEntity(it.id, it.listId, it.title, it.notes, it.priority, it.dueAtMillis, it.hasDueTime, it.reminderAtMillis, it.recurrenceJson, it.isCompleted, it.completedAtMillis, it.sortOrder, it.createdAt, it.updatedAt, it.deletedAt)
        })
        database.todoDao().upsertSubtasks(snapshot.subtasks.map {
            SubtaskEntity(it.id, it.todoId, it.title, it.isCompleted, it.sortOrder)
        })
        database.calendarEventDao().upsertAll(snapshot.events.map {
            CalendarEventEntity(it.id, it.title, it.description, it.location, it.colorKey, it.isAllDay, it.startAtMillis, it.endAtMillis, it.timezoneId, it.reminderOffsetMinutes, it.recurrenceJson, it.createdAt, it.updatedAt, it.deletedAt)
        })
        database.reminderDao().upsertAll(snapshot.reminders.map {
            ReminderEntity(it.id, it.targetType, it.targetId, it.title, it.body, it.triggerAtMillis, it.offsetMinutes, it.isFired, it.isDismissed, it.createdAt, it.updatedAt)
        })
        database.itemLinkDao().upsertAll(snapshot.links.map {
            ItemLinkEntity(it.id, it.sourceType, it.sourceId, it.targetType, it.targetId, it.createdAt)
        })
        database.mediaAssetDao().upsertAll(snapshot.mediaAssets.mapNotNull { m ->
            val file = extractedMedia[m.zipEntryName] ?: return@mapNotNull null
            MediaAssetEntity(m.id, m.noteId, m.kind, m.sha256, file.absolutePath, null, m.originalName, m.mimeType, m.sizeBytes, m.durationMs, m.createdAt)
        })

        // Keep FTS index and scheduled system alarms in sync with restored data
        runCatching { searchRepository.rebuildSearchIndex() }
        runCatching { reminderScheduler.rescheduleAllPending(database) }

        snapshot.notes.size + snapshot.todos.size + snapshot.events.size
    }

    /**
     * Exports all non-private (or unlocked) notes & AI chats as clean, vendor-lock-free standard .md files inside a ZIP.
     */
    suspend fun exportPureMarkdownZip(outputStream: OutputStream, includePrivate: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            val folders = database.folderDao().getAllActive().associateBy { it.id }
            val notes = database.noteDao().getAllRaw()
                .filter { it.deletedAt == null && (includePrivate || !it.isPrivate) }

            val usedPaths = mutableSetOf<String>()
            ZipOutputStream(outputStream).use { zos ->
                for (note in notes) {
                    val topDir = if (note.type == NoteType.AI_CHAT.name) "AI_Chats" else "Memos"
                    val subDir = note.folderId?.let { folders[it]?.name }
                        ?.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    val safeTitle = note.title.ifBlank { "Untitled" }
                        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        .take(80)
                    var path = listOfNotNull(topDir, subDir, "$safeTitle.md").joinToString("/")
                    var suffix = 2
                    while (!usedPaths.add(path)) {
                        path = listOfNotNull(topDir, subDir, "${safeTitle}_$suffix.md").joinToString("/")
                        suffix++
                    }

                    val resolvedRaw = bodyStorage.resolveContent(note.contentRaw)
                    val mdContent = if (note.type == NoteType.MEMO_RICH.name) {
                        RichDocConverter.toMarkdown(note.title, RichDocConverter.decode(resolvedRaw), "./assets")
                    } else {
                        resolvedRaw
                    }
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(mdContent.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                val writtenAssets = mutableSetOf<String>()
                for (asset in database.mediaAssetDao().getAll()) {
                    val f = File(asset.localPath)
                    val entry = "assets/${f.name}"
                    if (f.exists() && writtenAssets.add(entry)) {
                        zos.putNextEntry(ZipEntry(entry))
                        f.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            notes.size
        }

    suspend fun runRollingAutoBackup(keepCount: Int): File = withContext(Dispatchers.IO) {
        val backupDir = File(context.filesDir, "auto_backups").apply { mkdirs() }
        val file = File(backupDir, "creamini_backup_${System.currentTimeMillis()}.zip")
        file.outputStream().use { exportFullZip(it) }
        val all = backupDir.listFiles { f -> f.isFile && f.extension == "zip" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        all.drop(keepCount.coerceAtLeast(1)).forEach { it.delete() }
        file
    }

    suspend fun exportToUri(uri: Uri, pureMarkdown: Boolean = false, includePrivate: Boolean = false): Int {
        return context.contentResolver.openOutputStream(uri)?.use { out ->
            if (pureMarkdown) exportPureMarkdownZip(out, includePrivate) else exportFullZip(out)
        } ?: error("Cannot open output stream for URI")
    }
}
