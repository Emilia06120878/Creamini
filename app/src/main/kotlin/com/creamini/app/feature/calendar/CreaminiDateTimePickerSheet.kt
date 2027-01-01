package com.creamini.app.feature.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.lunar.ChineseHolidayProvider
import com.creamini.core.lunar.HolidayBadgeType
import com.creamini.core.lunar.LunarCalendarEngine
import com.creamini.core.lunar.LunarDate
import com.creamini.core.model.RecurrenceFrequency
import com.creamini.core.model.RecurrenceRule
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

private const val MINI_MONTH_PAGER_COUNT = 2400
private const val MINI_MONTH_PAGER_CENTER = 1200

/**
 * Unified schedule selection output shared by Calendar events and Todo items.
 */
data class CreaminiScheduleResult(
    val date: LocalDate?,
    val hasTime: Boolean,
    val hour: Int,
    val minute: Int,
    val dueAtMillis: Long?,
    val reminderOffsetMinutes: Int?,
    val reminderAtMillis: Long?,
    val recurrence: RecurrenceRule?
)

/**
 * Standard recurrence presets shared between Calendar and Todo pickers.
 */
enum class CreaminiRecurrencePreset {
    NONE,
    DAILY,
    WEEKDAYS,
    WEEKLY,
    MONTHLY,
    YEARLY,
    LUNAR_YEARLY;

    fun label(s: CreaminiStrings): String = when (this) {
        NONE -> s.tr("不重复", "None")
        DAILY -> s.tr("每天", "Daily")
        WEEKDAYS -> s.tr("工作日", "Weekdays")
        WEEKLY -> s.tr("每周", "Weekly")
        MONTHLY -> s.tr("每月", "Monthly")
        YEARLY -> s.tr("每年", "Yearly")
        LUNAR_YEARLY -> s.tr("农历每年重复", "Lunar Yearly")
    }

    companion object {
        fun fromRule(rule: RecurrenceRule?): CreaminiRecurrencePreset = when {
            rule == null -> NONE
            rule.isLunar -> LUNAR_YEARLY
            rule.frequency == RecurrenceFrequency.DAILY -> DAILY
            rule.frequency == RecurrenceFrequency.WEEKDAYS -> WEEKDAYS
            rule.frequency == RecurrenceFrequency.WEEKLY -> WEEKLY
            rule.frequency == RecurrenceFrequency.MONTHLY -> MONTHLY
            rule.frequency == RecurrenceFrequency.YEARLY -> YEARLY
            else -> NONE
        }
    }
}

val CREAMINI_REMINDER_OFFSETS: List<Int?> = listOf(null, 0, 5, 15, 30, 60, 1440)

fun safeSolarToLunar(date: LocalDate): LunarDate? {
    if (date.isBefore(LunarCalendarEngine.MIN_SUPPORTED_DATE) ||
        date.isAfter(LunarCalendarEngine.MAX_SUPPORTED_DATE)
    ) {
        return null
    }
    return runCatching {
        LunarCalendarEngine.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
    }.getOrNull()
}

fun buildRecurrenceRule(preset: CreaminiRecurrencePreset, referenceDate: LocalDate): RecurrenceRule? =
    when (preset) {
        CreaminiRecurrencePreset.NONE -> null
        CreaminiRecurrencePreset.DAILY -> RecurrenceRule(RecurrenceFrequency.DAILY)
        CreaminiRecurrencePreset.WEEKDAYS -> RecurrenceRule(RecurrenceFrequency.WEEKDAYS)
        CreaminiRecurrencePreset.WEEKLY -> RecurrenceRule(
            frequency = RecurrenceFrequency.WEEKLY,
            daysOfWeek = listOf(referenceDate.dayOfWeek.value)
        )
        CreaminiRecurrencePreset.MONTHLY -> RecurrenceRule(RecurrenceFrequency.MONTHLY)
        CreaminiRecurrencePreset.YEARLY -> RecurrenceRule(RecurrenceFrequency.YEARLY)
        CreaminiRecurrencePreset.LUNAR_YEARLY -> {
            val lunar = safeSolarToLunar(referenceDate)
            if (lunar != null) {
                RecurrenceRule(
                    frequency = RecurrenceFrequency.YEARLY,
                    isLunar = true,
                    lunarMonth = lunar.lunarMonth,
                    lunarDay = lunar.lunarDay,
                    isLeapMonth = lunar.isLeapMonth
                )
            } else {
                RecurrenceRule(RecurrenceFrequency.YEARLY)
            }
        }
    }

fun formatRecurrenceLabel(rule: RecurrenceRule?, s: CreaminiStrings): String = when {
    rule == null -> s.tr("不重复", "No repeat")
    rule.isLunar -> s.tr("农历每年重复", "Lunar Yearly")
    rule.frequency == RecurrenceFrequency.DAILY -> s.tr("每天", "Daily")
    rule.frequency == RecurrenceFrequency.WEEKDAYS -> s.tr("工作日", "Weekdays")
    rule.frequency == RecurrenceFrequency.WEEKLY -> s.tr("每周", "Weekly")
    rule.frequency == RecurrenceFrequency.MONTHLY -> s.tr("每月", "Monthly")
    rule.frequency == RecurrenceFrequency.YEARLY -> s.tr("每年", "Yearly")
    rule.frequency == RecurrenceFrequency.CUSTOM_DAYS -> s.tr("每${rule.interval}天", "Every ${rule.interval}d")
    else -> s.tr("自定义", "Custom")
}

fun formatReminderOffsetLabel(offsetMinutes: Int?, s: CreaminiStrings): String = when (offsetMinutes) {
    null -> s.tr("无提醒", "None")
    0 -> s.tr("准时", "At time")
    5 -> s.tr("提前5分钟", "5m before")
    15 -> s.tr("提前15分钟", "15m before")
    30 -> s.tr("提前30分钟", "30m before")
    60 -> s.tr("提前1小时", "1h before")
    1440 -> s.tr("提前1天", "1d before")
    else -> if (offsetMinutes > 0) {
        s.tr("提前${offsetMinutes}分钟", "${offsetMinutes}m before")
    } else {
        s.tr("准时", "At time")
    }
}

fun computeDueAtMillis(
    date: LocalDate?,
    hasTime: Boolean,
    hour: Int,
    minute: Int,
    zone: ZoneId = ZoneId.systemDefault()
): Long? {
    if (date == null) return null
    val time = if (hasTime) LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)) else LocalTime.of(23, 59)
    return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}

fun computeReminderAtMillis(
    date: LocalDate?,
    hasTime: Boolean,
    hour: Int,
    minute: Int,
    reminderOffsetMinutes: Int?,
    zone: ZoneId = ZoneId.systemDefault()
): Long? {
    if (date == null || reminderOffsetMinutes == null) return null
    val baseTime = if (hasTime) LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)) else LocalTime.of(9, 0)
    val baseMillis = date.atTime(baseTime).atZone(zone).toInstant().toEpochMilli()
    return baseMillis - reminderOffsetMinutes.coerceAtLeast(0) * 60_000L
}

fun inferReminderOffsetMinutes(
    dueAtMillis: Long?,
    hasTime: Boolean,
    reminderAtMillis: Long?,
    zone: ZoneId = ZoneId.systemDefault()
): Int? {
    if (reminderAtMillis == null) return null
    if (dueAtMillis == null) return 0
    val dueZdt = Instant.ofEpochMilli(dueAtMillis).atZone(zone)
    val baseMillis = if (hasTime) {
        dueAtMillis
    } else {
        dueZdt.toLocalDate().atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    }
    val diffMinutes = ((baseMillis - reminderAtMillis) / 60_000L).toInt().coerceAtLeast(0)
    val presets = listOf(0, 5, 15, 30, 60, 1440)
    val closest = presets.minByOrNull { abs(it - diffMinutes) } ?: 0
    return if (abs(closest - diffMinutes) <= 2) closest else diffMinutes
}

fun formatClockTime(hour: Int, minute: Int, use24HourClock: Boolean): String {
    val safeH = hour.coerceIn(0, 23)
    val safeM = minute.coerceIn(0, 59)
    return if (use24HourClock) {
        String.format(Locale.US, "%02d:%02d", safeH, safeM)
    } else {
        val h12 = when {
            safeH == 0 -> 12
            safeH > 12 -> safeH - 12
            else -> safeH
        }
        val amPm = if (safeH < 12) "AM" else "PM"
        String.format(Locale.US, "%d:%02d %s", h12, safeM, amPm)
    }
}

fun formatMonthHeader(month: YearMonth, s: CreaminiStrings): String =
    if (s.isEn) {
        month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
    } else {
        "${month.year}年${month.monthValue}月"
    }

fun formatShortDateWithRelative(date: LocalDate, s: CreaminiStrings): String {
    val today = LocalDate.now()
    return when (date) {
        today -> s.today
        today.plusDays(1) -> s.tomorrow
        today.minusDays(1) -> s.tr("昨天", "Yesterday")
        else -> if (s.isEn) {
            if (date.year == today.year) {
                date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
            } else {
                date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH))
            }
        } else {
            if (date.year == today.year) {
                "${date.monthValue}月${date.dayOfMonth}日"
            } else {
                "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
            }
        }
    }
}

/**
 * Reusable embedded Mini Lunar Month Calendar with silky 1:1 finger-tracking HorizontalPager
 * & animated `< / >` controls.
 */
@Composable
fun CreaminiMiniLunarCalendar(
    selectedDate: LocalDate?,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    weekStartsOnMonday: Boolean = true,
    customHolidayJson: String? = null
) {
    val s = CreaminiThemeTokens.strings
    val ext = CreaminiThemeTokens.colors
    val hl = ext.activeHighlight
    val today = remember { LocalDate.now() }
    val coroutineScope = rememberCoroutineScope()

    val anchorMonth = remember { YearMonth.from(selectedDate ?: today) }
    val pagerState = rememberPagerState(initialPage = MINI_MONTH_PAGER_CENTER) { MINI_MONTH_PAGER_COUNT }

    val displayedMonth = remember(pagerState.currentPage, anchorMonth) {
        anchorMonth.plusMonths((pagerState.currentPage - MINI_MONTH_PAGER_CENTER).toLong())
    }

    // Keep visible page smoothly synced when external presets or adjacent-month taps change selectedDate
    LaunchedEffect(selectedDate) {
        if (selectedDate != null) {
            val targetYm = YearMonth.from(selectedDate)
            val targetPage = (MINI_MONTH_PAGER_CENTER +
                ChronoUnit.MONTHS.between(anchorMonth, targetYm).toInt())
                .coerceIn(0, MINI_MONTH_PAGER_COUNT - 1)
            if (targetPage != pagerState.targetPage && targetPage != pagerState.currentPage) {
                if (abs(targetPage - pagerState.currentPage) <= 24) {
                    pagerState.animateScrollToPage(targetPage)
                } else {
                    pagerState.scrollToPage(targetPage)
                }
            }
        }
    }

    val weekdayLabels = remember(weekStartsOnMonday, s.isEn) {
        if (s.isEn) {
            if (weekStartsOnMonday) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        } else {
            if (weekStartsOnMonday) listOf("一", "二", "三", "四", "五", "六", "日")
            else listOf("日", "一", "二", "三", "四", "五", "六")
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            // Month navigation header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val prevPage = (pagerState.currentPage - 1).coerceAtLeast(0)
                        coroutineScope.launch { pagerState.animateScrollToPage(prevPage) }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = s.tr("上个月", "Previous month"),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = formatMonthHeader(displayedMonth, s),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val nextPage = (pagerState.currentPage + 1).coerceAtMost(MINI_MONTH_PAGER_COUNT - 1)
                        coroutineScope.launch { pagerState.animateScrollToPage(nextPage) }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = s.tr("下个月", "Next month"),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Weekday row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp)
            ) {
                weekdayLabels.forEachIndexed { idx, label ->
                    val isWeekend = if (weekStartsOnMonday) (idx == 5 || idx == 6) else (idx == 0 || idx == 6)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = if (isWeekend) {
                            ext.holidayRed.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 1:1 Finger-Tracking HorizontalPager Month Grid (fixed 6 rows for zero height jitter)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val pageMonth = remember(page, anchorMonth) {
                    anchorMonth.plusMonths((page - MINI_MONTH_PAGER_CENTER).toLong())
                }
                val weeks = remember(pageMonth, weekStartsOnMonday) {
                    buildMiniMonthWeeks(pageMonth, weekStartsOnMonday)
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    weeks.forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                val isInMonth = YearMonth.from(date) == pageMonth
                                val isSelected = date == selectedDate
                                val isToday = date == today
                                val lunar = remember(date) { safeSolarToLunar(date) }
                                val holiday = remember(date, customHolidayJson) {
                                    ChineseHolidayProvider.getHolidayInfo(date, customHolidayJson)
                                }
                                val hasSpecialLunar = lunar != null &&
                                    (!lunar.festival.isNullOrBlank() || !lunar.solarTerm.isNullOrBlank())
                                val alpha = if (isInMonth) 1f else 0.35f

                                val bgColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> hl.softBg
                                        else -> Color.Transparent
                                    },
                                    animationSpec = tween(180),
                                    label = "miniDayBg"
                                )
                                val dayTextColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> hl.ink
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                                    },
                                    animationSpec = tween(180),
                                    label = "miniDayText"
                                )
                                val lunarTextColor by animateColorAsState(
                                    targetValue = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                        hasSpecialLunar -> ext.holidayRed.copy(alpha = alpha)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
                                    },
                                    animationSpec = tween(180),
                                    label = "miniLunarText"
                                )
                                val cellScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.04f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "miniDayScale"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (s.isEn) 38.dp else 44.dp)
                                        .padding(1.5.dp)
                                        .graphicsLayer {
                                            scaleX = cellScale
                                            scaleY = cellScale
                                        }
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bgColor)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(
                                                    1.dp,
                                                    hl.border.copy(alpha = 0.7f),
                                                    RoundedCornerShape(10.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable {
                                            onSelectDate(date)
                                            val tappedYm = YearMonth.from(date)
                                            if (tappedYm != pageMonth) {
                                                val targetPage = (MINI_MONTH_PAGER_CENTER +
                                                    ChronoUnit.MONTHS.between(anchorMonth, tappedYm).toInt())
                                                    .coerceIn(0, MINI_MONTH_PAGER_COUNT - 1)
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(targetPage)
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (holiday.badge != HolidayBadgeType.NONE) {
                                        val isHol = holiday.badge == HolidayBadgeType.HOLIDAY
                                        val badgeBg = if (isHol) ext.holidayRed else ext.workdayBadge
                                        Text(
                                            text = if (s.isEn) {
                                                if (isHol) "H" else "W"
                                            } else {
                                                if (isHol) "休" else "班"
                                            },
                                            fontSize = 7.sp,
                                            lineHeight = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 1.dp, end = 1.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(badgeBg.copy(alpha = alpha))
                                                .padding(horizontal = 2.dp)
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = dayTextColor
                                        )
                                        if (!s.isEn && lunar != null) {
                                            Text(
                                                text = lunar.displayLabel,
                                                fontSize = 8.5.sp,
                                                lineHeight = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = lunarTextColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared embedded Mini Lunar Calendar + Time + Reminder + Recurrence Bottom Sheet.
 * Used identically across Todo quick-add/edit and Calendar quick schedule/todo editing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreaminiSchedulePickerSheet(
    initialDate: LocalDate?,
    initialHasTime: Boolean = false,
    initialHour: Int = 9,
    initialMinute: Int = 0,
    initialReminderOffsetMinutes: Int? = null,
    initialRecurrence: RecurrenceRule? = null,
    weekStartsOnMonday: Boolean = true,
    use24HourClock: Boolean = true,
    customHolidayJson: String? = null,
    title: String? = null,
    allowClearDate: Boolean = true,
    showTimeSection: Boolean = true,
    showReminderAndRecurrence: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (CreaminiScheduleResult) -> Unit
) {
    val s = CreaminiThemeTokens.strings
    val hl = CreaminiThemeTokens.colors.activeHighlight
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }

    var selectedDate by remember { mutableStateOf(initialDate) }
    var hasTime by remember { mutableStateOf(initialHasTime && initialDate != null) }
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var reminderOffset by remember { mutableStateOf(if (initialDate != null) initialReminderOffsetMinutes else null) }
    var userClearedReminder by remember { mutableStateOf(false) }
    var recurrencePreset by remember { mutableStateOf(CreaminiRecurrencePreset.fromRule(initialRecurrence)) }

    val summaryText = remember(selectedDate, hasTime, hour, minute, use24HourClock, s.isEn) {
        val d = selectedDate
        if (d == null) {
            s.tr("未设置日期", "No date")
        } else {
            val dStr = formatShortDateWithRelative(d, s)
            if (hasTime) "$dStr ${formatClockTime(hour, minute, use24HourClock)}" else dStr
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title ?: s.tr("日期与日程设置", "Date & Schedule"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                HighlightedTextBadge(text = summaryText)
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = s.close,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Quick date presets row
            val tomorrow = today.plusDays(1)
            val nextMon = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickDateChip(
                    label = s.today,
                    selected = selectedDate == today,
                    onClick = { selectedDate = today }
                )
                QuickDateChip(
                    label = s.tomorrow,
                    selected = selectedDate == tomorrow,
                    onClick = { selectedDate = tomorrow }
                )
                QuickDateChip(
                    label = s.tr("下周一", "Next Mon"),
                    selected = selectedDate == nextMon,
                    onClick = { selectedDate = nextMon }
                )
                if (allowClearDate) {
                    FilterChip(
                        selected = selectedDate == null,
                        onClick = {
                            selectedDate = null
                            hasTime = false
                            reminderOffset = null
                            recurrencePreset = CreaminiRecurrencePreset.NONE
                        },
                        label = { Text(s.tr("清除日期", "Clear"), style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Embedded Mini Lunar Month Calendar
            CreaminiMiniLunarCalendar(
                selectedDate = selectedDate,
                onSelectDate = { picked -> selectedDate = picked },
                weekStartsOnMonday = weekStartsOnMonday,
                customHolidayJson = customHolidayJson
            )

            // Selected lunar hint strip (especially useful in Chinese or when Lunar Yearly is active)
            val activeLunar = remember(selectedDate) { selectedDate?.let { safeSolarToLunar(it) } }
            if (activeLunar != null && (!s.isEn || recurrencePreset == CreaminiRecurrencePreset.LUNAR_YEARLY)) {
                val holiday = remember(selectedDate, customHolidayJson) {
                    selectedDate?.let { ChineseHolidayProvider.getHolidayInfo(it, customHolidayJson) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (s.isEn) {
                            "Lunar: ${activeLunar.lunarMonthName}${activeLunar.lunarDayName}"
                        } else {
                            "农历${activeLunar.ganZhiYear}年${activeLunar.lunarMonthName}${activeLunar.lunarDayName} · 属${activeLunar.zodiac}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    val tag = holiday?.name?.takeIf { it.isNotBlank() }
                        ?: activeLunar.festival?.takeIf { it.isNotBlank() }
                        ?: activeLunar.solarTerm?.takeIf { it.isNotBlank() }
                    if (!tag.isNullOrBlank()) {
                        HighlightedTextBadge(text = tag)
                    }
                }
            }

            // Optional Specific Time Section
            if (showTimeSection) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = s.tr("具体时间", "Specific Time"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (hasTime) {
                                Text(
                                    text = formatClockTime(hour, minute, use24HourClock),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = hl.ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(hl.softBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Switch(
                                checked = hasTime,
                                onCheckedChange = { enabled ->
                                    hasTime = enabled
                                    if (enabled) {
                                        if (selectedDate == null) {
                                            selectedDate = today
                                        }
                                        // Auto-enable "At time" reminder when user sets a specific time,
                                        // unless they explicitly selected "None" in this session.
                                        if (reminderOffset == null && !userClearedReminder) {
                                            reminderOffset = 0
                                        }
                                    }
                                }
                            )
                        }

                        if (hasTime) {
                            // Quick time chips: 09:00, 12:00, 15:00, 18:00, 21:00
                            val quickHours = listOf(9, 12, 15, 18, 21)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickHours.forEach { presetH ->
                                    val isMatch = hour == presetH && minute == 0
                                    FilterChip(
                                        selected = isMatch,
                                        onClick = {
                                            hour = presetH
                                            minute = 0
                                        },
                                        label = {
                                            Text(
                                                text = formatClockTime(presetH, 0, use24HourClock),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }

                            // Crisp Hour & Minute steppers
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TimeUnitStepper(
                                    label = s.tr("时", "Hr"),
                                    displayValue = if (use24HourClock) {
                                        String.format(Locale.US, "%02d", hour)
                                    } else {
                                        val h12 = when {
                                            hour == 0 -> 12
                                            hour > 12 -> hour - 12
                                            else -> hour
                                        }
                                        val amPm = if (hour < 12) "AM" else "PM"
                                        "$h12 $amPm"
                                    },
                                    onDecrement = { hour = (hour + 23) % 24 },
                                    onIncrement = { hour = (hour + 1) % 24 },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = ":",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TimeUnitStepper(
                                    label = s.tr("分", "Min"),
                                    displayValue = String.format(Locale.US, "%02d", minute),
                                    onDecrement = { minute = (minute + 59) % 60 },
                                    onIncrement = { minute = (minute + 1) % 60 },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Quick fine-tune minute adjustments (-5m / +5m / +15m / Now +1m)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                fun shiftMinutes(delta: Int) {
                                    val total = ((hour * 60 + minute + delta) % 1440 + 1440) % 1440
                                    hour = total / 60
                                    minute = total % 60
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = { shiftMinutes(-5) },
                                    label = { Text("-5m", style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { shiftMinutes(5) },
                                    label = { Text("+5m", style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { shiftMinutes(15) },
                                    label = { Text("+15m", style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val nowPlus = LocalTime.now().plusMinutes(1)
                                        selectedDate = LocalDate.now()
                                        hour = nowPlus.hour
                                        minute = nowPlus.minute
                                        if (reminderOffset == null && !userClearedReminder) {
                                            reminderOffset = 0
                                        }
                                    },
                                    label = {
                                        Text(
                                            s.tr("当前+1分", "Now +1m"),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Reminder & Recurrence sections (matching Calendar)
            if (showReminderAndRecurrence) {
                // Reminder Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.tr("提醒", "Reminder"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val resolvedRem = remember(selectedDate, hasTime, hour, minute, reminderOffset) {
                            computeReminderAtMillis(selectedDate, hasTime, hour, minute, reminderOffset)
                        }
                        if (resolvedRem != null) {
                            val zdt = Instant.ofEpochMilli(resolvedRem).atZone(ZoneId.systemDefault())
                            val remStr = "${formatShortDateWithRelative(zdt.toLocalDate(), s)} ${formatClockTime(zdt.hour, zdt.minute, use24HourClock)}"
                            Spacer(Modifier.weight(1f))
                            HighlightedTextBadge(text = remStr)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CREAMINI_REMINDER_OFFSETS.forEach { offsetMin ->
                            FilterChip(
                                selected = reminderOffset == offsetMin,
                                onClick = {
                                    reminderOffset = offsetMin
                                    userClearedReminder = (offsetMin == null)
                                    if (offsetMin != null && selectedDate == null) {
                                        selectedDate = today
                                    }
                                },
                                label = {
                                    Text(
                                        text = formatReminderOffsetLabel(offsetMin, s),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }

                // Recurrence Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.tr("重复", "Repeat"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CreaminiRecurrencePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = recurrencePreset == preset,
                                onClick = {
                                    recurrencePreset = preset
                                    if (preset != CreaminiRecurrencePreset.NONE && selectedDate == null) {
                                        selectedDate = today
                                    }
                                },
                                label = {
                                    Text(
                                        text = preset.label(s),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        val finalDate = selectedDate
                        val finalHasTime = finalDate != null && hasTime
                        val dueMillis = computeDueAtMillis(finalDate, finalHasTime, hour, minute)
                        val finalOffset = if (finalDate != null) reminderOffset else null
                        val remMillis = computeReminderAtMillis(finalDate, finalHasTime, hour, minute, finalOffset)
                        val rule = if (finalDate != null) {
                            buildRecurrenceRule(recurrencePreset, finalDate)
                        } else {
                            null
                        }
                        onConfirm(
                            CreaminiScheduleResult(
                                date = finalDate,
                                hasTime = finalHasTime,
                                hour = hour,
                                minute = minute,
                                dueAtMillis = dueMillis,
                                reminderOffsetMinutes = finalOffset,
                                reminderAtMillis = remMillis,
                                recurrence = rule
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(s.confirm, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QuickDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val hl = CreaminiThemeTokens.colors.activeHighlight
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = hl.softBg,
            selectedLabelColor = hl.ink
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = hl.border.copy(alpha = 0.7f),
            selectedBorderWidth = 1.dp
        )
    )
}

@Composable
private fun TimeUnitStepper(
    label: String,
    displayValue: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDecrement, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onIncrement, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun buildMiniMonthWeeks(month: YearMonth, weekStartsOnMonday: Boolean): List<List<LocalDate>> {
    val firstDay = month.atDay(1)
    val firstColOffset = if (weekStartsOnMonday) {
        firstDay.dayOfWeek.value - 1
    } else {
        firstDay.dayOfWeek.value % 7
    }
    val gridStart = firstDay.minusDays(firstColOffset.toLong())
    return List(6) { w ->
        List(7) { d -> gridStart.plusDays((w * 7 + d).toLong()) }
    }
}
