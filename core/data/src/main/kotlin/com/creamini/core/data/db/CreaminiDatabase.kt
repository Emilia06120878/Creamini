package com.creamini.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FolderEntity::class,
        TagEntity::class,
        NoteEntity::class,
        NoteTagCrossRef::class,
        SearchIndexMetaEntity::class,
        SearchIndexFtsEntity::class,
        AiAnnotationEntity::class,
        MediaAssetEntity::class,
        NoteTemplateEntity::class,
        DraftRecoveryEntity::class,
        TodoListEntity::class,
        TodoEntity::class,
        TodoTagCrossRef::class,
        SubtaskEntity::class,
        CalendarEventEntity::class,
        ReminderEntity::class,
        ItemLinkEntity::class,
        SearchHistoryEntity::class,
        SyncStateEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class CreaminiDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun noteDao(): NoteDao
    abstract fun aiAnnotationDao(): AiAnnotationDao
    abstract fun mediaAssetDao(): MediaAssetDao
    abstract fun noteTemplateDao(): NoteTemplateDao
    abstract fun draftRecoveryDao(): DraftRecoveryDao
    abstract fun todoDao(): TodoDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun reminderDao(): ReminderDao
    abstract fun itemLinkDao(): ItemLinkDao
    abstract fun searchDao(): SearchDao
    abstract fun syncStateDao(): SyncStateDao
}
