package com.creamini.core.designsystem.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode

/**
 * Reactive, zero-flicker bilingual string helper provided by [CreaminiTheme].
 * Works consistently across all Android OEM ROMs (including Honor MagicOS, MIUI, HarmonyOS)
 * in lockstep with AppCompatDelegate.setApplicationLocales.
 */
@Immutable
data class CreaminiStrings(
    val isEn: Boolean = false
) {
    /** Inline bilingual selector: returns [en] when English is active, otherwise [zh]. */
    fun tr(zh: String, en: String): String = if (isEn) en else zh

    // Tabs
    val tabMemo: String get() = tr("备忘录", "Memos")
    val tabAiChat: String get() = tr("AI 记录", "AI Chats")
    val tabTodo: String get() = tr("待办", "Todos")
    val tabCalendar: String get() = tr("日历", "Calendar")

    // Common actions
    val back: String get() = tr("返回", "Back")
    val save: String get() = tr("保存", "Save")
    val cancel: String get() = tr("取消", "Cancel")
    val confirm: String get() = tr("确认", "Confirm")
    val delete: String get() = tr("删除", "Delete")
    val edit: String get() = tr("编辑", "Edit")
    val done: String get() = tr("完成", "Done")
    val close: String get() = tr("关闭", "Close")
    val search: String get() = tr("搜索", "Search")
    val settings: String get() = tr("设置", "Settings")
    val skip: String get() = tr("跳过", "Skip")
    val all: String get() = tr("全部", "All")
    val none: String get() = tr("无", "None")
    val add: String get() = tr("添加", "Add")
    val create: String get() = tr("创建", "Create")
    val reset: String get() = tr("重置", "Reset")
    val untitled: String get() = tr("(无标题)", "(Untitled)")
    val today: String get() = tr("今天", "Today")
    val tomorrow: String get() = tr("明天", "Tomorrow")

    // Themes
    fun themeName(mode: ThemeMode): String = when (mode) {
        ThemeMode.CREAM -> tr("奶油色", "Cream")
        ThemeMode.LIGHT -> tr("浅色", "Light")
        ThemeMode.DARK -> tr("深色", "Dark")
        ThemeMode.SYSTEM -> tr("跟随系统", "Follow System")
    }

    // Highlight colors
    fun highlightColorName(key: HighlightColorKey): String = when (key) {
        HighlightColorKey.YELLOW -> tr("奶油黄", "Cream Yellow")
        HighlightColorKey.PINK -> tr("樱花粉", "Sakura Pink")
        HighlightColorKey.RED -> tr("绯红", "Crimson Red")
        HighlightColorKey.GREEN -> tr("抹茶绿", "Matcha Green")
        HighlightColorKey.BLUE -> tr("晴空蓝", "Sky Blue")
        HighlightColorKey.PURPLE -> tr("丁香紫", "Lilac Purple")
    }
}

fun resolveIsEnglish(language: AppLanguage, systemLanguageCode: String): Boolean = when (language) {
    AppLanguage.EN -> true
    AppLanguage.ZH -> false
    AppLanguage.SYSTEM -> !systemLanguageCode.lowercase().startsWith("zh")
}

val LocalCreaminiStrings: ProvidableCompositionLocal<CreaminiStrings> =
    staticCompositionLocalOf { CreaminiStrings(isEn = false) }
