package com.creamini.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.creamini.app.MainActivity
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.resolveHighlightPalette
import com.creamini.core.designsystem.theme.resolveTheme
import com.creamini.core.model.AppPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun database(): CreaminiDatabase
    fun preferencesRepository(): PreferencesRepository
}

private data class WidgetPalette(
    val bg: Color,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val primary: Color
)

private fun resolveWidgetPalette(prefs: AppPreferences, context: Context): WidgetPalette {
    val night = (context.resources.configuration.uiMode and
        android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    val resolved = resolveTheme(prefs.themeMode, prefs.dayThemePreference, night)
    val basePrimary = when (resolved) {
        ResolvedTheme.DARK -> Color(0xFFDFB16B)
        ResolvedTheme.LIGHT -> Color(0xFF4A6FA5)
        ResolvedTheme.CREAM -> Color(0xFFBF7E45)
    }
    val effectivePrimary = if (prefs.applyHighlightAsAppAccent) {
        resolveHighlightPalette(prefs.highlightColorKey, resolved).accentPrimary
    } else {
        basePrimary
    }
    return when (resolved) {
        ResolvedTheme.DARK -> WidgetPalette(
            bg = Color(0xFF131316),
            surface = Color(0xFF1C1C21),
            text = Color(0xFFECEEF2),
            muted = Color(0xFF9B9FA9),
            primary = effectivePrimary
        )
        ResolvedTheme.LIGHT -> WidgetPalette(
            bg = Color(0xFFF7F8FA),
            surface = Color(0xFFFFFFFF),
            text = Color(0xFF181C24),
            muted = Color(0xFF667085),
            primary = effectivePrimary
        )
        ResolvedTheme.CREAM -> WidgetPalette(
            bg = Color(0xFFFAF6F0),
            surface = Color(0xFFFFFEFA),
            text = Color(0xFF2E2620),
            muted = Color(0xFF7B6F63),
            primary = effectivePrimary
        )
    }
}

private val TodoIdKey = ActionParameters.Key<String>("todo_id")

class ToggleTodoActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val todoId = parameters[TodoIdKey] ?: return
        val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val dao = ep.database().todoDao()
        val todo = dao.getById(todoId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertTodo(
            todo.copy(
                isCompleted = !todo.isCompleted,
                completedAtMillis = if (!todo.isCompleted) now else null,
                updatedAt = now
            )
        )
        TodayTodosWidget().update(context, glanceId)
    }
}

class TodayTodosWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val prefs = ep.preferencesRepository().current()
        val palette = resolveWidgetPalette(prefs, context)
        val endOfToday = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        val todos = ep.database().todoDao().getTodayDueTodos(endOfToday).take(6)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(palette.bg)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Creamini · 今日待办",
                        style = TextStyle(color = ColorProvider(palette.primary), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                if (todos.isEmpty()) {
                    Text(
                        text = "今日待办已全部完成 ✨",
                        style = TextStyle(color = ColorProvider(palette.muted), fontSize = 13.sp)
                    )
                } else {
                    todos.forEach { todo ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable(actionRunCallback<ToggleTodoActionCallback>(actionParametersOf(TodoIdKey to todo.id))),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (todo.isCompleted) "☑" else "☐",
                                style = TextStyle(color = ColorProvider(palette.primary), fontSize = 15.sp)
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                text = todo.title,
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(palette.text), fontSize = 13.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}

class PinnedNoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val prefs = ep.preferencesRepository().current()
        val palette = resolveWidgetPalette(prefs, context)
        val pinned = ep.database().noteDao().getAllRaw()
            .filter { !it.isPrivate && !it.isArchived && it.deletedAt == null }
            .sortedWith(compareByDescending<com.creamini.core.data.db.NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })
            .firstOrNull()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (pinned != null) putExtra("open_note_id", pinned.id)
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(palette.surface)
                    .padding(14.dp)
                    .clickable(actionStartActivity(launchIntent))
            ) {
                Text(
                    text = pinned?.title?.ifBlank { "置顶便签" } ?: "Creamini 便签",
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(palette.primary), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = pinned?.plainText?.take(180)?.ifBlank { "点击写下灵感…" } ?: "在 Creamini 中置顶一条非私密备忘录即可展示于此",
                    maxLines = 6,
                    style = TextStyle(color = ColorProvider(palette.text), fontSize = 13.sp)
                )
            }
        }
    }
}

class CalendarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val prefs = ep.preferencesRepository().current()
        val palette = resolveWidgetPalette(prefs, context)
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = today.plusDays(4).atStartOfDay(zone).toInstant().toEpochMilli()
        val events = ep.database().calendarEventDao().getAllActive()
            .filter { it.startAtMillis in startMs..endMs }
            .sortedBy { it.startAtMillis }
            .take(5)
        val timeFmt = DateTimeFormatter.ofPattern("MM/dd HH:mm")
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.creamini.action.OPEN_CALENDAR"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(palette.bg)
                    .padding(14.dp)
                    .clickable(actionStartActivity(launchIntent))
            ) {
                Text(
                    text = "${today.monthValue}月${today.dayOfMonth}日 · 近期日程",
                    style = TextStyle(color = ColorProvider(palette.primary), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                )
                Spacer(GlanceModifier.height(8.dp))
                if (events.isEmpty()) {
                    Text(
                        text = "未来 3 天暂无日程安排",
                        style = TextStyle(color = ColorProvider(palette.muted), fontSize = 13.sp)
                    )
                } else {
                    events.forEach { ev ->
                        val label = Instant.ofEpochMilli(ev.startAtMillis).atZone(zone).format(timeFmt)
                        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                text = label,
                                style = TextStyle(color = ColorProvider(palette.muted), fontSize = 12.sp)
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                text = ev.title,
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(palette.text), fontSize = 13.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}

class QuickCaptureWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ep = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val prefs = ep.preferencesRepository().current()
        val palette = resolveWidgetPalette(prefs, context)

        fun intentFor(actionName: String) = Intent(context, MainActivity::class.java).apply {
            action = actionName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(palette.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickButton("✎ 记事", palette, GlanceModifier.defaultWeight(), intentFor("com.creamini.action.NEW_MEMO"))
                QuickButton("☑ 待办", palette, GlanceModifier.defaultWeight(), intentFor("com.creamini.action.NEW_TODO"))
                QuickButton("✦ AI导入", palette, GlanceModifier.defaultWeight(), intentFor("com.creamini.action.IMPORT_MD"))
                QuickButton("📅 日程", palette, GlanceModifier.defaultWeight(), intentFor("com.creamini.action.NEW_EVENT"))
            }
        }
    }

    @Composable
    private fun QuickButton(label: String, palette: WidgetPalette, modifier: GlanceModifier, intent: Intent) {
        Column(
            modifier = modifier
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .cornerRadius(12.dp)
                .background(palette.bg)
                .clickable(actionStartActivity(intent)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = TextStyle(color = ColorProvider(palette.primary), fontWeight = FontWeight.Medium, fontSize = 12.sp)
            )
        }
    }
}

class TodayTodosWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayTodosWidget()
}

class PinnedNoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PinnedNoteWidget()
}

class CalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarWidget()
}

class QuickCaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureWidget()
}
