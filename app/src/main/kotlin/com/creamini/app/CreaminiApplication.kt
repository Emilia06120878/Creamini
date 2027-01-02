package com.creamini.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.creamini.core.data.crash.CrashLogStore
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.data.sync.TrashCleanupWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CreaminiApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var database: CreaminiDatabase
    @Inject lateinit var noteRepository: NoteRepository
    @Inject lateinit var searchRepository: SearchRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val appExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + appExceptionHandler)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        CrashLogStore.install(this, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
        super.onCreate()
        runCatching { reminderScheduler.ensureChannels() }
        runCatching { TrashCleanupWorker.scheduleDaily(this) }
        appScope.launch {
            runCatching { preferencesRepository.ensureMigrated() }
            runCatching { noteRepository.ensureBuiltInTemplates() }
            runCatching { searchRepository.rebuildSearchIndex() }
            runCatching { reminderScheduler.rescheduleAllPending(database) }
        }
    }
}
