package com.creamini.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.markdown.MarkdownImportUtils
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.data.security.SecurityManager
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.LaunchTab
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.ThemeMode
import com.creamini.core.model.newUuid
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class AppInspirationStats(
    val totalMemos: Int = 0,
    val totalAiChats: Int = 0,
    val completedTodos: Int = 0,
    val activeTodos: Int = 0,
    val streakDays: Int = 0
)

sealed interface AppNavCommand {
    data class OpenNote(val noteId: String, val isAiChat: Boolean) : AppNavCommand
    data object CreateNewMemo : AppNavCommand
    data object CreateNewTodo : AppNavCommand
    data object CreateNewEvent : AppNavCommand
    data object OpenImportMd : AppNavCommand
    data class SwitchTab(val tab: LaunchTab) : AppNavCommand
    data class ShowMessage(val text: String) : AppNavCommand
}

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsRepo: PreferencesRepository,
    val securityManager: SecurityManager,
    val reminderScheduler: ReminderScheduler,
    private val noteRepository: NoteRepository,
    private val todoRepository: TodoRepository,
    private val mediaStorage: MediaStorageManager
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppPreferences()
    )

    val inspirationStats: StateFlow<AppInspirationStats> = combine(
        noteRepository.observeMemos(),
        noteRepository.observeAiChats(),
        todoRepository.observeTodos()
    ) { memos, chats, todos ->
        val zone = ZoneId.systemDefault()
        val activeDates = buildSet {
            memos.forEach {
                add(Instant.ofEpochMilli(it.updatedAt).atZone(zone).toLocalDate())
                add(Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate())
            }
            chats.forEach {
                add(Instant.ofEpochMilli(it.updatedAt).atZone(zone).toLocalDate())
            }
            todos.filter { it.isCompleted && it.completedAtMillis != null }.forEach {
                add(Instant.ofEpochMilli(it.completedAtMillis!!).atZone(zone).toLocalDate())
            }
        }
        var streak = 0
        var cursor = LocalDate.now()
        if (cursor !in activeDates && cursor.minusDays(1) in activeDates) {
            cursor = cursor.minusDays(1)
        }
        while (cursor in activeDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        AppInspirationStats(
            totalMemos = memos.size,
            totalAiChats = chats.size,
            completedTodos = todos.count { it.isCompleted },
            activeTodos = todos.count { !it.isCompleted },
            streakDays = streak
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppInspirationStats())

    fun completeOnboarding() {
        viewModelScope.launch { prefsRepo.update { it.copy(hasCompletedOnboarding = true) } }
    }

    fun markVersionSeen(versionCode: Int) {
        viewModelScope.launch { prefsRepo.update { it.copy(lastSeenVersionCode = versionCode) } }
    }

    fun incrementEasterEggTap() {
        viewModelScope.launch { prefsRepo.update { it.copy(easterEggTapCount = it.easterEggTapCount + 1) } }
    }

    fun setBatteryManuallyConfirmed(confirmed: Boolean) {
        viewModelScope.launch { prefsRepo.update { it.copy(batteryOptimizationManuallyConfirmed = confirmed) } }
    }

    val isAppUnlocked: StateFlow<Boolean> = securityManager.isAppUnlocked
    val isVaultUnlocked: StateFlow<Boolean> = securityManager.isVaultUnlocked

    private val _navCommands = MutableSharedFlow<AppNavCommand>(replay = 1, extraBufferCapacity = 8)
    val navCommands = _navCommands.asSharedFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun clearNavCommandReplay() = _navCommands.resetReplayCache()

    suspend fun currentPreferences(): AppPreferences = prefsRepo.current()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.update { it.copy(themeMode = mode) } }
    }

    fun setDayThemePreference(dayPref: DayThemePreference) {
        viewModelScope.launch { prefsRepo.update { it.copy(dayThemePreference = dayPref) } }
    }

    fun recordLastTab(tab: LaunchTab) {
        viewModelScope.launch { prefsRepo.update { it.copy(lastUsedTab = tab) } }
    }

    fun onBackgrounded() = securityManager.onAppBackgrounded()

    fun onForegrounded() {
        securityManager.onAppForegrounded(preferences.value.lockTimeout)
    }

    fun handleIncomingSharedText(subject: String?, text: String) {
        viewModelScope.launch {
            val trimmed = text.trim()
            val looksLikeMarkdown = trimmed.contains("```") || trimmed.contains("\n## ") || trimmed.contains("<think>")
            val blocks = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                listOf(RichBlock.LinkCardBlock(url = trimmed, title = subject))
            } else {
                listOf(RichBlock.Paragraph(text = trimmed))
            }
            val note = if (looksLikeMarkdown) {
                Note(
                    id = newUuid(),
                    type = NoteType.AI_CHAT,
                    title = subject?.takeIf { it.isNotBlank() } ?: MarkdownImportUtils.extractTitle(trimmed),
                    contentRaw = trimmed,
                    aiModelTag = MarkdownImportUtils.detectAiModel(trimmed)
                )
            } else {
                Note(
                    id = newUuid(),
                    type = NoteType.MEMO_RICH,
                    title = subject?.takeIf { it.isNotBlank() } ?: trimmed.lines().firstOrNull()?.take(40).orEmpty(),
                    contentRaw = RichDocConverter.encode(RichDocument(blocks = blocks))
                )
            }
            val saved = noteRepository.saveNote(note)
            _navCommands.emit(AppNavCommand.OpenNote(saved.id, saved.type == NoteType.AI_CHAT))
            _navCommands.emit(AppNavCommand.ShowMessage("已导入分享内容"))
        }
    }

    fun handleIncomingUri(uri: Uri, mimeType: String?) {
        viewModelScope.launch {
            val displayName = resolveDisplayName(uri)
            val isImage = mimeType?.startsWith("image/") == true
            if (isImage) {
                val noteId = newUuid()
                val asset = mediaStorage.importImage(noteId, uri, preferences.value.compressInsertedImages)
                val doc = RichDocument(
                    blocks = listOf(
                        RichBlock.ImageBlock(assetId = asset.id, localPath = asset.localPath),
                        RichBlock.Paragraph(text = "")
                    )
                )
                val saved = noteRepository.saveNote(
                    Note(
                        id = noteId,
                        type = NoteType.MEMO_RICH,
                        title = displayName.substringBeforeLast('.').ifBlank { "图片备忘录" },
                        contentRaw = RichDocConverter.encode(doc)
                    )
                )
                _navCommands.emit(AppNavCommand.OpenNote(saved.id, isAiChat = false))
            } else {
                val bytes = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull() ?: return@launch
                val mdText = MarkdownImportUtils.decodeTextBytes(bytes)
                val note = Note(
                    id = newUuid(),
                    type = NoteType.AI_CHAT,
                    title = MarkdownImportUtils.extractTitle(mdText, displayName),
                    contentRaw = mdText,
                    aiModelTag = MarkdownImportUtils.detectAiModel(mdText, displayName)
                )
                val saved = noteRepository.saveNote(note)
                _navCommands.emit(AppNavCommand.OpenNote(saved.id, isAiChat = true))
                _navCommands.emit(AppNavCommand.ShowMessage("已导入 AI 聊天记录：${saved.title}"))
            }
        }
    }

    fun emitNavCommand(command: AppNavCommand) {
        viewModelScope.launch { _navCommands.emit(command) }
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "import.md"
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "import.md"
    }
}
