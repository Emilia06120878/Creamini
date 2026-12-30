package com.creamini.core.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.security.SecurityManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class CreaminiSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val prefsRepo: PreferencesRepository,
    private val securityManager: SecurityManager,
    private val syncEngine: ThreeWaySyncEngine
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = prefsRepo.current()
        if (!prefs.webDavEnabled || prefs.webDavUrl.isBlank()) return Result.success()
        val config = WebDavConfig(
            baseUrl = prefs.webDavUrl,
            username = prefs.webDavUsername,
            password = securityManager.getWebDavPassword(),
            remoteDir = prefs.webDavRemoteDir
        )
        return runCatching {
            syncEngine.syncNow(config, prefs.webDavSyncMode, securityManager.getSyncE2ePassphrase())
            prefsRepo.update { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "creamini_webdav_periodic_sync"

        fun schedule(context: Context, intervalMinutes: Long, wifiOnly: Boolean) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<CreaminiSyncWorker>(
                intervalMinutes.coerceAtLeast(15L),
                TimeUnit.MINUTES
            ).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val prefsRepo: PreferencesRepository,
    private val backupManager: LocalBackupManager
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = prefsRepo.current()
        if (!prefs.autoBackupEnabled) return Result.success()
        return runCatching {
            backupManager.runRollingAutoBackup(prefs.autoBackupKeepCount)
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val WORK_NAME = "creamini_rolling_local_backup"

        fun scheduleDaily(context: Context) {
            val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val noteRepository: NoteRepository
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        noteRepository.purgeExpiredTrash(days = 30)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "creamini_trash_30d_cleanup"

        fun scheduleDaily(context: Context) {
            val req = PeriodicWorkRequestBuilder<TrashCleanupWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
