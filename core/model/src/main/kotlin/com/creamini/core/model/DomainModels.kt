package com.creamini.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

fun newUuid(): String = UUID.randomUUID().toString()

@Serializable
enum class ThemeMode {
    LIGHT,
    CREAM,
    DARK,
    SYSTEM
}

@Serializable
enum class DayThemePreference {
    LIGHT,
    CREAM
}

@Serializable
enum class FontPreset {
    SYSTEM_SANS,
    SYSTEM_SERIF,
    BUNDLED_LITERARY,
    CUSTOM
}

@Serializable
enum class CardColorKey {
    DEFAULT,
    AMBER,
    CORAL,
    SAGE,
    SLATE_BLUE,
    LAVENDER,
    WARM_STONE
}

@Serializable
enum class LaunchTab {
    MEMO,
    TODO,
    AI_CHAT,
    CALENDAR,
    LAST_USED
}

@Serializable
enum class NoteLayoutMode {
    STAGGERED_GRID,
    SINGLE_LIST
}

@Serializable
enum class NoteSortOrder {
    UPDATED_DESC,
    CREATED_DESC,
    TITLE_ASC,
    MANUAL
}

@Serializable
enum class AppLanguage {
    SYSTEM,
    ZH,
    EN
}

@Serializable
enum class SyncMode {
    PLAINTEXT_READABLE,
    E2E_ENCRYPTED
}

@Serializable
enum class LockTimeoutOption(val millis: Long) {
    IMMEDIATE(0L),
    ONE_MINUTE(60_000L),
    FIVE_MINUTES(300_000L),
    FIFTEEN_MINUTES(900_000L)
}

@Serializable
data class CustomFontInfo(
    val id: String,
    val displayName: String,
    val filePath: String
)

@Serializable
enum class HighlightColorKey {
    YELLOW,
    PINK,
    RED,
    GREEN,
    BLUE,
    PURPLE
}

@Serializable
data class MarkdownRenderSettings(
    val highlightQuotedText: Boolean = true,
    val codeWrapLines: Boolean = false,
    val showCodeLineNumbers: Boolean = false,
    val enableLatex: Boolean = true,
    val enableMermaid: Boolean = true,
    val defaultFoldThinking: Boolean = true,
    val treatBlockquoteAsThinking: Boolean = true,
    val coloredHeadings: Boolean = true,
    val headingColors: Map<Int, String> = emptyMap(),
    val codeFontScale: Float = 1.0f
)

@Serializable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.CREAM,
    val dayThemePreference: DayThemePreference = DayThemePreference.CREAM,
    val highlightColorKey: HighlightColorKey = HighlightColorKey.YELLOW,
    val applyHighlightAsAppAccent: Boolean = false,
    val fontPreset: FontPreset = FontPreset.SYSTEM_SANS,
    val selectedCustomFontId: String? = null,
    val customFonts: List<CustomFontInfo> = emptyList(),
    val bodyFontSizeSp: Float = 16f,
    val lineHeightMultiplier: Float = 1.6f,
    val markdownSettings: MarkdownRenderSettings = MarkdownRenderSettings(),
    val launchTab: LaunchTab = LaunchTab.MEMO,
    val lastUsedTab: LaunchTab = LaunchTab.MEMO,
    val noteLayoutMode: NoteLayoutMode = NoteLayoutMode.STAGGERED_GRID,
    val noteSortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
    val openMemoInReadMode: Boolean = true,
    val autoSinkCheckedMemoTodos: Boolean = false,
    val compressInsertedImages: Boolean = false,
    val fetchLinkPreviewsOnline: Boolean = true,
    val weekStartsOnMonday: Boolean = true,
    val use24HourClock: Boolean = true,
    val calendarShowNotesOverlay: Boolean = false,
    val calendarShowTimedTodosOnTimeline: Boolean = true,
    val customAiModels: List<String> = emptyList(),
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val lockTimeout: LockTimeoutOption = LockTimeoutOption.ONE_MINUTE,
    val blurInRecents: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val webDavEnabled: Boolean = false,
    val webDavUrl: String = "",
    val webDavUsername: String = "",
    val webDavRemoteDir: String = "/Creamini",
    val webDavSyncMode: SyncMode = SyncMode.PLAINTEXT_READABLE,
    val webDavWifiOnly: Boolean = true,
    val webDavIntervalMinutes: Long = 60L,
    val lastSyncTimestamp: Long = 0L,
    val autoBackupEnabled: Boolean = false,
    val autoBackupTreeUri: String? = null,
    val autoBackupKeepCount: Int = 5,
    val customHolidayJson: String? = null,
    val hasCompletedOnboarding: Boolean = false,
    val batteryOptimizationManuallyConfirmed: Boolean = false,
    val lastSeenVersionCode: Int = 0,
    val easterEggTapCount: Int = 0,
    val prefsSchemaVersion: Int = 2
)

@Serializable
enum class FolderScope {
    MEMO,
    AI_CHAT
}

@Serializable
data class Folder(
    val id: String = newUuid(),
    val name: String,
    val scope: FolderScope,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Serializable
data class Tag(
    val id: String = newUuid(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class NoteType {
    MEMO_RICH,
    MEMO_MD,
    AI_CHAT
}

@Serializable
data class Note(
    val id: String = newUuid(),
    val type: NoteType = NoteType.MEMO_RICH,
    val title: String = "",
    val contentRaw: String = "",
    val plainText: String = "",
    val folderId: String? = null,
    val colorKey: CardColorKey = CardColorKey.DEFAULT,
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
    val tags: List<Tag> = emptyList(),
    val thumbnailPath: String? = null,
    val hasImage: Boolean = false,
    val hasAudio: Boolean = false,
    val hasSketch: Boolean = false,
    val hasAttachment: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Serializable
data class TextSpanStyle(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val textColorKey: String? = null,
    val highlightColorKey: String? = null
)

@Serializable
sealed interface RichBlock {
    val id: String

    @Serializable
    @SerialName("paragraph")
    data class Paragraph(
        override val id: String = newUuid(),
        val text: String = "",
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("heading")
    data class Heading(
        override val id: String = newUuid(),
        val level: Int = 1,
        val text: String = "",
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("quote")
    data class Quote(
        override val id: String = newUuid(),
        val text: String = "",
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("bullet_item")
    data class BulletItem(
        override val id: String = newUuid(),
        val text: String = "",
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("ordered_item")
    data class OrderedItem(
        override val id: String = newUuid(),
        val index: Int = 1,
        val text: String = "",
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("checklist_item")
    data class ChecklistItem(
        override val id: String = newUuid(),
        val text: String = "",
        val checked: Boolean = false,
        val linkedTodoId: String? = null,
        val spans: List<TextSpanStyle> = emptyList()
    ) : RichBlock

    @Serializable
    @SerialName("divider")
    data class Divider(
        override val id: String = newUuid()
    ) : RichBlock

    @Serializable
    @SerialName("image")
    data class ImageBlock(
        override val id: String = newUuid(),
        val assetId: String,
        val localPath: String,
        val caption: String = ""
    ) : RichBlock

    @Serializable
    @SerialName("audio")
    data class AudioBlock(
        override val id: String = newUuid(),
        val assetId: String,
        val localPath: String,
        val title: String = "",
        val durationMs: Long = 0L
    ) : RichBlock

    @Serializable
    @SerialName("sketch")
    data class SketchBlock(
        override val id: String = newUuid(),
        val assetId: String,
        val previewPath: String,
        val vectorJsonPath: String
    ) : RichBlock

    @Serializable
    @SerialName("link_card")
    data class LinkCardBlock(
        override val id: String = newUuid(),
        val url: String,
        val title: String? = null,
        val description: String? = null,
        val faviconUrl: String? = null
    ) : RichBlock

    @Serializable
    @SerialName("file_attachment")
    data class FileAttachmentBlock(
        override val id: String = newUuid(),
        val assetId: String,
        val localPath: String,
        val fileName: String,
        val mimeType: String,
        val sizeBytes: Long
    ) : RichBlock

    @Serializable
    @SerialName("table")
    data class TableBlock(
        override val id: String = newUuid(),
        val headers: List<String> = listOf("", ""),
        val rows: List<List<String>> = listOf(listOf("", ""))
    ) : RichBlock
}

@Serializable
data class RichDocument(
    val version: Int = 1,
    val blocks: List<RichBlock> = listOf(RichBlock.Paragraph())
)

@Serializable
data class SketchPoint(
    val x: Float,
    val y: Float
)

@Serializable
enum class SketchBrushType {
    PEN,
    HIGHLIGHTER,
    PENCIL,
    ERASER
}

@Serializable
data class SketchStroke(
    val brushType: SketchBrushType = SketchBrushType.PEN,
    val colorArgb: Long = 0xFF3A2E21,
    val strokeWidth: Float = 6f,
    val alpha: Float = 1f,
    val points: List<SketchPoint> = emptyList()
)

@Serializable
data class SketchDocument(
    val width: Int = 1080,
    val height: Int = 1080,
    val strokes: List<SketchStroke> = emptyList()
)

@Serializable
data class NoteTemplate(
    val id: String = newUuid(),
    val name: String,
    val description: String = "",
    val noteType: NoteType = NoteType.MEMO_RICH,
    val titleTemplate: String = "",
    val contentRaw: String = "",
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class MediaKind {
    IMAGE,
    AUDIO,
    SKETCH,
    FILE
}

@Serializable
data class MediaAsset(
    val id: String = newUuid(),
    val noteId: String,
    val kind: MediaKind,
    val sha256: String,
    val localPath: String,
    val sketchVectorPath: String? = null,
    val originalName: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class AiAnnotation(
    val id: String = newUuid(),
    val noteId: String,
    val quoteText: String,
    val prefixContext: String = "",
    val suffixContext: String = "",
    val startOffset: Int = 0,
    val highlightColorKey: String = "yellow",
    val comment: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class TodoPriority(val level: Int) {
    NONE(0),
    LOW(1),
    MEDIUM(2),
    HIGH(3)
}

@Serializable
enum class RecurrenceFrequency {
    DAILY,
    WEEKDAYS,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM_DAYS
}

@Serializable
data class RecurrenceRule(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val daysOfWeek: List<Int> = emptyList(), // 1=Mon .. 7=Sun
    val isLunar: Boolean = false,
    val lunarMonth: Int? = null,
    val lunarDay: Int? = null,
    val isLeapMonth: Boolean = false,
    val endAtMillis: Long? = null
)

@Serializable
data class TodoListGroup(
    val id: String = newUuid(),
    val name: String,
    val colorKey: CardColorKey = CardColorKey.DEFAULT,
    val iconKey: String = "list",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Serializable
data class Subtask(
    val id: String = newUuid(),
    val todoId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class TodoItem(
    val id: String = newUuid(),
    val listId: String? = null, // null => Inbox
    val title: String,
    val notes: String = "",
    val priority: TodoPriority = TodoPriority.NONE,
    val dueAtMillis: Long? = null,
    val hasDueTime: Boolean = false,
    val reminderAtMillis: Long? = null,
    val recurrence: RecurrenceRule? = null,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val sortOrder: Int = 0,
    val subtasks: List<Subtask> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Serializable
data class CalendarEvent(
    val id: String = newUuid(),
    val title: String,
    val description: String = "",
    val location: String = "",
    val colorKey: CardColorKey = CardColorKey.AMBER,
    val isAllDay: Boolean = false,
    val startAtMillis: Long,
    val endAtMillis: Long,
    val timezoneId: String = "Asia/Shanghai",
    val reminderOffsetMinutes: Int? = 15, // null => no reminder, 0 => on time
    val recurrence: RecurrenceRule? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Serializable
enum class ReminderTargetType {
    MEMO,
    TODO,
    EVENT
}

@Serializable
data class Reminder(
    val id: String = newUuid(),
    val targetType: ReminderTargetType,
    val targetId: String,
    val title: String,
    val body: String = "",
    val triggerAtMillis: Long,
    val offsetMinutes: Int = 0,
    val isFired: Boolean = false,
    val isDismissed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class LinkItemType {
    MEMO,
    AI_CHAT,
    TODO,
    EVENT
}

@Serializable
data class ItemLink(
    val id: String = newUuid(),
    val sourceType: LinkItemType,
    val sourceId: String,
    val targetType: LinkItemType,
    val targetId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SearchFilter(
    val query: String = "",
    val targetTypes: Set<LinkItemType> = setOf(
        LinkItemType.MEMO,
        LinkItemType.AI_CHAT,
        LinkItemType.TODO,
        LinkItemType.EVENT
    ),
    val folderId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val aiModelTag: String? = null,
    val colorKey: CardColorKey? = null,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val onlyWithImages: Boolean = false,
    val onlyWithAudio: Boolean = false,
    val onlyWithSketch: Boolean = false,
    val onlyWithAttachment: Boolean = false
)

@Serializable
data class SearchResultItem(
    val itemType: LinkItemType,
    val itemId: String,
    val title: String,
    val snippet: String,
    val colorKey: CardColorKey = CardColorKey.DEFAULT,
    val aiModelTag: String? = null,
    val timestampMillis: Long
)

object AiModelPresets {
    val DEFAULT_MODELS = listOf(
        "Gemini",
        "ChatGPT",
        "Claude",
        "DeepSeek",
        "Kimi",
        "Grok",
        "Other"
    )
}
