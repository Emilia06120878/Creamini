package com.creamini.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.markdown.MarkdownImportUtils
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.CalendarRepository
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class DailyActivityPoint(
    val date: LocalDate,
    val count: Int
)

data class AppInspirationStats(
    val totalMemos: Int = 0,
    val starredMemos: Int = 0,
    val totalAiChats: Int = 0,
    val totalAnnotations: Int = 0,
    val completedTodos: Int = 0,
    val activeTodos: Int = 0,
    val totalEvents: Int = 0,
    val totalCharacters: Int = 0,
    val activeDaysTotal: Int = 0,
    val streakDays: Int = 0,
    val last7DaysActivity: List<DailyActivityPoint> = emptyList(),
    val topAiModels: List<Pair<String, Int>> = emptyList()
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
    private val calendarRepository: CalendarRepository,
    private val mediaStorage: MediaStorageManager
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow
        .catch { emit(AppPreferences()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppPreferences()
        )

    val inspirationStats: StateFlow<AppInspirationStats> = combine(
        noteRepository.observeMemos(),
        noteRepository.observeAiChats(),
        noteRepository.observeTotalAnnotationCount(),
        todoRepository.observeTodos(),
        calendarRepository.observeEvents()
    ) { memos, chats, totalAnnotations, todos, events ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val activeDates = mutableSetOf<LocalDate>()
        val dailyCounts = mutableMapOf<LocalDate, Int>()

        fun recordDate(date: LocalDate) {
            activeDates.add(date)
            dailyCounts[date] = (dailyCounts[date] ?: 0) + 1
        }

        memos.forEach { memo ->
            val createdDate = Instant.ofEpochMilli(memo.createdAt).atZone(zone).toLocalDate()
            val updatedDate = Instant.ofEpochMilli(memo.updatedAt).atZone(zone).toLocalDate()
            recordDate(createdDate)
            if (updatedDate != createdDate) {
                recordDate(updatedDate)
            }
        }
        chats.forEach { chat ->
            val createdDate = Instant.ofEpochMilli(chat.createdAt).atZone(zone).toLocalDate()
            val updatedDate = Instant.ofEpochMilli(chat.updatedAt).atZone(zone).toLocalDate()
            recordDate(createdDate)
            if (updatedDate != createdDate) {
                recordDate(updatedDate)
            }
        }
        todos.filter { it.isCompleted && it.completedAtMillis != null }.forEach { todo ->
            val doneDate = Instant.ofEpochMilli(todo.completedAtMillis!!).atZone(zone).toLocalDate()
            recordDate(doneDate)
        }
        events.forEach { event ->
            val createdDate = Instant.ofEpochMilli(event.createdAt).atZone(zone).toLocalDate()
            recordDate(createdDate)
        }

        var streak = 0
        var cursor = today
        if (cursor !in activeDates && cursor.minusDays(1) in activeDates) {
            cursor = cursor.minusDays(1)
        }
        while (cursor in activeDates) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val last7Days = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyActivityPoint(date = date, count = dailyCounts[date] ?: 0)
        }

        val totalCharacters = memos.sumOf { note ->
            note.title.count { !it.isWhitespace() } +
                NoteBodyStorage.estimateNonWhitespaceCount(note.contentRaw, note.plainText)
        } + chats.sumOf { note ->
            note.title.count { !it.isWhitespace() } +
                NoteBodyStorage.estimateNonWhitespaceCount(note.contentRaw, note.plainText)
        }

        val topAiModels = chats
            .groupingBy { it.aiModelTag?.trim()?.ifBlank { "Other" } ?: "Other" }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { it.key.lowercase() }
            )
            .take(4)
            .map { it.key to it.value }

        AppInspirationStats(
            totalMemos = memos.size,
            starredMemos = memos.count { it.isStarred },
            totalAiChats = chats.size,
            totalAnnotations = totalAnnotations,
            completedTodos = todos.count { it.isCompleted },
            activeTodos = todos.count { !it.isCompleted },
            totalEvents = events.size,
            totalCharacters = totalCharacters,
            activeDaysTotal = activeDates.size,
            streakDays = streak,
            last7DaysActivity = last7Days,
            topAiModels = topAiModels
        )
    }.catch {
        emit(AppInspirationStats())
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
            if (trimmed.isEmpty()) {
                _navCommands.emit(AppNavCommand.ShowMessage("分享内容为空"))
                return@launch
            }
            val result = runCatching {
                withContext(Dispatchers.IO) {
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
                    noteRepository.saveNote(note)
                }
            }
            result.onSuccess { saved ->
                _navCommands.emit(AppNavCommand.OpenNote(saved.id, saved.type == NoteType.AI_CHAT))
                _navCommands.emit(AppNavCommand.ShowMessage("已导入分享内容"))
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _navCommands.emit(AppNavCommand.ShowMessage("导入分享内容失败：${err.localizedMessage ?: "未知错误"}"))
            }
        }
    }

    private sealed interface IncomingUriOutcome {
        data class Opened(val noteId: String, val isAiChat: Boolean, val message: String?) : IncomingUriOutcome
        data class Error(val message: String) : IncomingUriOutcome
    }

    private sealed interface LimitedReadResult {
        data class Success(val bytes: ByteArray) : LimitedReadResult
        data object TooLarge : LimitedReadResult
    }

    fun handleIncomingUri(uri: Uri, mimeType: String?) {
        viewModelScope.launch {
            val compressImages = preferences.value.compressInsertedImages
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val displayName = resolveDisplayName(uri)
                    val isImage = mimeType?.startsWith("image/") == true
                    if (isImage) {
                        val noteId = newUuid()
                        val asset = mediaStorage.importImage(noteId, uri, compressImages)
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
                        IncomingUriOutcome.Opened(saved.id, isAiChat = false, message = null)
                    } else {
                        val readResult = context.contentResolver.openInputStream(uri)?.use { stream ->
                            readBytesLimited(stream, MAX_IMPORT_BYTES)
                        } ?: return@withContext IncomingUriOutcome.Error("无法读取分享的文件")

                        val bytes = when (readResult) {
                            is LimitedReadResult.TooLarge -> {
                                return@withContext IncomingUriOutcome.Error("文件过大（超过 25 MB），建议拆分后导入")
                            }
                            is LimitedReadResult.Success -> readResult.bytes
                        }

                        val mdText = MarkdownImportUtils.decodeTextBytes(bytes)
                        if (mdText.isBlank()) {
                            return@withContext IncomingUriOutcome.Error("导入的文件内容为空")
                        }

                        val note = Note(
                            id = newUuid(),
                            type = NoteType.AI_CHAT,
                            title = MarkdownImportUtils.extractTitle(mdText, displayName),
                            contentRaw = mdText,
                            aiModelTag = MarkdownImportUtils.detectAiModel(mdText, displayName)
                        )
                        val saved = noteRepository.saveNote(note)
                        IncomingUriOutcome.Opened(
                            noteId = saved.id,
                            isAiChat = true,
                            message = "已导入 AI 聊天记录：${saved.title}"
                        )
                    }
                }
            }
            result.onSuccess { outcome ->
                when (outcome) {
                    is IncomingUriOutcome.Opened -> {
                        _navCommands.emit(AppNavCommand.OpenNote(outcome.noteId, isAiChat = outcome.isAiChat))
                        outcome.message?.let { _navCommands.emit(AppNavCommand.ShowMessage(it)) }
                    }
                    is IncomingUriOutcome.Error -> {
                        _navCommands.emit(AppNavCommand.ShowMessage(outcome.message))
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _navCommands.emit(AppNavCommand.ShowMessage("导入分享文件失败：${err.localizedMessage ?: "未知错误"}"))
            }
        }
    }

    fun emitNavCommand(command: AppNavCommand) {
        viewModelScope.launch { _navCommands.emit(command) }
    }

    private fun readBytesLimited(input: InputStream, maxBytes: Int = MAX_IMPORT_BYTES): LimitedReadResult {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return LimitedReadResult.TooLarge
            out.write(buffer, 0, read)
        }
        return LimitedReadResult.Success(out.toByteArray())
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return runCatching {
            uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "import.md"
    }

    private companion object {
        const val MAX_IMPORT_BYTES = 25 * 1024 * 1024
    }
}
