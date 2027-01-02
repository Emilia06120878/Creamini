package com.creamini.core.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.MediaAssetDao
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.markdown.LinkPreviewFetcher
import com.creamini.core.data.sync.WebDavClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CreaminiDatabase {
        // Never use fallbackToDestructiveMigration() in production releases so upgrades (0.1.0 -> 0.1.1+)
        // always preserve existing user notes, AI chats, todos, calendar events, and private vault entries.
        return Room.databaseBuilder(
            context,
            CreaminiDatabase::class.java,
            "creamini.db"
        )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    NoteBodyStorage.repairOversizedRowsOnOpen(context, db)
                }
            })
            .build()
    }

    @Provides
    fun provideMediaAssetDao(db: CreaminiDatabase): MediaAssetDao = db.mediaAssetDao()

    @Provides
    @Singleton
    fun provideWebDavClient(): WebDavClient = WebDavClient()

    @Provides
    @Singleton
    fun provideLinkPreviewFetcher(): LinkPreviewFetcher = LinkPreviewFetcher()
}
