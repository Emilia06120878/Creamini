package com.creamini.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.sync.TrashCleanupWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CreaminiApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var noteRepository: NoteRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        reminderScheduler.ensureChannels()
        TrashCleanupWorker.scheduleDaily(this)
        appScope.launch {
            preferencesRepository.ensureMigrated()
            noteRepository.ensureBuiltInTemplates()
        }
    }
}
