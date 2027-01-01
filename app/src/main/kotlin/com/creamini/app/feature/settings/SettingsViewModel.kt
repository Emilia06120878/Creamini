package com.creamini.app.feature.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.media.StorageStats
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.reminder.ReminderHealthStatus
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.security.SecurityManager
import com.creamini.core.data.sync.AutoBackupWorker
import com.creamini.core.data.sync.CreaminiSyncWorker
import com.creamini.core.data.sync.LocalBackupManager
import com.creamini.core.data.sync.ThreeWaySyncEngine
import com.creamini.core.data.sync.WebDavClient
import com.creamini.core.data.sync.WebDavConfig
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.CustomFontInfo
import com.creamini.core.model.FontPreset
import com.creamini.core.model.ReminderTargetType
import com.creamini.core.model.SyncMode
import com.creamini.core.model.newUuid
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsActionFeedback(
    val isBusy: Boolean = false,
    val message: String? = null,
    val storageStats: StorageStats? = null,
    val reminderHealth: ReminderHealthStatus? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsRepo: PreferencesRepository,
    val securityManager: SecurityManager,
    private val mediaStorage: MediaStorageManager,
    private val webDavClient: WebDavClient,
    private val syncEngine: ThreeWaySyncEngine,
    private val backupManager: LocalBackupManager,
    private val noteRepo: NoteRepository,
    val reminderScheduler: ReminderScheduler,
    private val db: CreaminiDatabase
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppPreferences()
    )

    private val _feedback = MutableStateFlow(SettingsActionFeedback())
    val feedback: StateFlow<SettingsActionFeedback> = _feedback.asStateFlow()

    init {
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            val stats = mediaStorage.computeStorageStats()
            val manuallyConfirmed = prefsRepo.current().batteryOptimizationManuallyConfirmed
            val health = reminderScheduler.checkHealth(batteryManuallyConfirmed = manuallyConfirmed)
            _feedback.value = _feedback.value.copy(storageStats = stats, reminderHealth = health)
        }
    }

    fun setBatteryManuallyConfirmed(confirmed: Boolean) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(batteryOptimizationManuallyConfirmed = confirmed) }
            refreshDiagnostics()
        }
    }

    fun sendTestReminder() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val testEntity = ReminderEntity(
                id = "rem_test_$now",
                targetType = ReminderTargetType.MEMO.name,
                targetId = "",
                title = "Creamini 测试提醒 / Test Reminder",
                body = "定时通知工作正常，准时送达 ✨",
                triggerAtMillis = now + 5_000L,
                createdAt = now,
                updatedAt = now
            )
            runCatching {
                db.reminderDao().upsert(testEntity)
                reminderScheduler.schedule(testEntity)
            }.onSuccess {
                _feedback.value = _feedback.value.copy(
                    message = "已安排测试提醒，5 秒后将收到测试通知 ✨ / Test notification arriving in 5 seconds ✨"
                )
            }.onFailure { err ->
                _feedback.value = _feedback.value.copy(
                    message = "测试提醒安排失败：${err.message} / Failed to schedule test reminder"
                )
            }
        }
    }

    fun setBlurInRecents(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(blurInRecents = enabled) }
        }
    }

    fun clearMessage() {
        _feedback.value = _feedback.value.copy(message = null)
    }

    fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch { prefsRepo.update(transform) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(language = lang) }
            val localeTags = when (lang) {
                AppLanguage.ZH -> LocaleListCompat.forLanguageTags("zh-CN")
                AppLanguage.EN -> LocaleListCompat.forLanguageTags("en")
                AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
            }
            AppCompatDelegate.setApplicationLocales(localeTags)
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                var name = "CustomFont.ttf"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0) ?: name
                }
                val saved = mediaStorage.importCustomFont(uri, name)
                val fontInfo = CustomFontInfo(id = newUuid(), displayName = name.substringBeforeLast('.'), filePath = saved.absolutePath)
                prefsRepo.update {
                    it.copy(
                        customFonts = it.customFonts + fontInfo,
                        fontPreset = FontPreset.CUSTOM,
                        selectedCustomFontId = fontInfo.id
                    )
                }
                _feedback.value = _feedback.value.copy(message = "已导入字体：${fontInfo.displayName}")
            }.onFailure { err ->
                _feedback.value = _feedback.value.copy(message = "字体导入失败：${err.message}")
            }
        }
    }

    fun saveWebDavSettings(url: String, username: String, password: String, remoteDir: String, mode: SyncMode, e2ePass: String) {
        viewModelScope.launch {
            if (password.isNotEmpty()) securityManager.saveWebDavPassword(password)
            if (e2ePass.isNotEmpty()) securityManager.saveSyncE2ePassphrase(e2ePass)
            prefsRepo.update {
                it.copy(
                    webDavUrl = url.trim(),
                    webDavUsername = username.trim(),
                    webDavRemoteDir = remoteDir.trim().ifBlank { "/Creamini" },
                    webDavSyncMode = mode
                )
            }
            _feedback.value = _feedback.value.copy(message = "WebDAV 配置已安全保存")
        }
    }

    fun toggleWebDavAutoSync(enabled: Boolean, wifiOnly: Boolean, intervalMinutes: Long) {
        viewModelScope.launch {
            prefsRepo.update {
                it.copy(webDavEnabled = enabled, webDavWifiOnly = wifiOnly, webDavIntervalMinutes = intervalMinutes)
            }
            if (enabled) {
                CreaminiSyncWorker.schedule(context, intervalMinutes, wifiOnly)
            } else {
                CreaminiSyncWorker.cancel(context)
            }
        }
    }

    fun testWebDavConnection() {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isBusy = true)
            val p = prefsRepo.current()
            val cfg = WebDavConfig(p.webDavUrl, p.webDavUsername, securityManager.getWebDavPassword(), p.webDavRemoteDir)
            val res = webDavClient.testConnection(cfg)
            _feedback.value = _feedback.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "WebDAV 连接测试成功 ✓" else "连接失败：${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun syncWebDavNow() {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isBusy = true)
            val p = prefsRepo.current()
            val cfg = WebDavConfig(p.webDavUrl, p.webDavUsername, securityManager.getWebDavPassword(), p.webDavRemoteDir)
            val res = runCatching {
                syncEngine.syncNow(cfg, p.webDavSyncMode, securityManager.getSyncE2ePassphrase())
            }
            if (res.isSuccess) {
                prefsRepo.update { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                val report = res.getOrThrow()
                _feedback.value = _feedback.value.copy(
                    isBusy = false,
                    message = "同步完成：上传 ${report.pushedCount} · 拉取 ${report.pulledCount} · 冲突副本 ${report.conflictCount}"
                )
            } else {
                _feedback.value = _feedback.value.copy(isBusy = false, message = "同步失败：${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun exportFullBackup(uri: Uri) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isBusy = true)
            val res = runCatching { backupManager.exportToUri(uri, pureMarkdown = false) }
            _feedback.value = _feedback.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "全量备份完成，共导出 ${res.getOrThrow()} 条记录" else "备份失败：${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun restoreFullBackup(uri: Uri) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isBusy = true)
            val res = runCatching {
                context.contentResolver.openInputStream(uri)?.use { backupManager.restoreFromZip(it) } ?: 0
            }
            _feedback.value = _feedback.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "恢复成功，共还原 ${res.getOrThrow()} 条数据" else "恢复失败：${res.exceptionOrNull()?.message}"
            )
            refreshDiagnostics()
        }
    }

    fun exportPureMarkdownBundle(uri: Uri) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(isBusy = true)
            val res = runCatching {
                backupManager.exportToUri(uri, pureMarkdown = true, includePrivate = securityManager.isVaultUnlocked.value)
            }
            _feedback.value = _feedback.value.copy(
                isBusy = false,
                message = if (res.isSuccess) "已批量导出 ${res.getOrThrow()} 篇纯净 .md 文件" else "导出失败：${res.exceptionOrNull()?.message}"
            )
        }
    }

    fun toggleAutoBackup(enabled: Boolean, keepCount: Int) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(autoBackupEnabled = enabled, autoBackupKeepCount = keepCount) }
            if (enabled) AutoBackupWorker.scheduleDaily(context) else AutoBackupWorker.cancel(context)
        }
    }

    fun cleanOrphanMedia() {
        viewModelScope.launch {
            val (count, bytes) = mediaStorage.cleanOrphanFiles()
            val kb = bytes / 1024
            _feedback.value = _feedback.value.copy(message = "清理完成：移除 $count 个孤立缓存文件（释放 ${kb}KB）")
            refreshDiagnostics()
        }
    }

    fun importCustomHolidayJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: error("无法读取文件")
                prefsRepo.update { it.copy(customHolidayJson = text) }
                _feedback.value = _feedback.value.copy(message = "已导入自定义法定节假日 JSON 表")
            }.onFailure {
                _feedback.value = _feedback.value.copy(message = "导入节假日 JSON 失败：${it.message}")
            }
        }
    }

    fun resetPrivateVaultOnForgottenPin() {
        viewModelScope.launch {
            noteRepo.wipeAllPrivateNotes()
            securityManager.clearPin()
            prefsRepo.update { it.copy(appLockEnabled = false) }
            _feedback.value = _feedback.value.copy(message = "已重置私密空间与 PIN 密码")
        }
    }
}
