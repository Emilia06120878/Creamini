package com.creamini.app.feature.calendar

import com.creamini.core.model.CalendarEvent
import com.creamini.core.model.TodoItem
import com.creamini.core.model.TodoPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CalendarDayDetailLogicTest {

    // -----------------------------------------------------------------------
    // DayDoubleTapDetector tests
    // -----------------------------------------------------------------------

    @Test
    fun sameDateWithinWindowTriggersDoubleTapAndResets() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val date = LocalDate.of(2027, 1, 2)

        assertFalse(detector.onTap(date, nowMillis = 1_000L))
        assertTrue(detector.onTap(date, nowMillis = 1_240L))
        // Rapid third tap must NOT double-trigger navigation
        assertFalse(detector.onTap(date, nowMillis = 1_320L))
        // A fourth tap right after the third tap starts a fresh pair and triggers again
        assertTrue(detector.onTap(date, nowMillis = 1_500L))
    }

    @Test
    fun exactWindowBoundaryTriggersDoubleTap() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val date = LocalDate.of(2027, 1, 2)

        assertFalse(detector.onTap(date, nowMillis = 5_000L))
        assertTrue(detector.onTap(date, nowMillis = 5_380L))
    }

    @Test
    fun elapsedBeyondWindowDoesNotTriggerDoubleTap() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val date = LocalDate.of(2027, 1, 2)

        assertFalse(detector.onTap(date, nowMillis = 1_000L))
        assertFalse(detector.onTap(date, nowMillis = 1_381L))
        // Second tap became the new anchor, so a quick tap right after it triggers cleanly
        assertTrue(detector.onTap(date, nowMillis = 1_600L))
    }

    @Test
    fun differentDateDoesNotTriggerAndReAnchorsToNewDate() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val dayA = LocalDate.of(2027, 1, 2)
        val dayB = LocalDate.of(2027, 1, 3)

        assertFalse(detector.onTap(dayA, nowMillis = 1_000L))
        assertFalse(detector.onTap(dayB, nowMillis = 1_120L))
        // Quick second tap on dayB succeeds
        assertTrue(detector.onTap(dayB, nowMillis = 1_280L))
    }

    @Test
    fun resetClearsPendingTapState() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val date = LocalDate.of(2027, 1, 2)

        assertFalse(detector.onTap(date, nowMillis = 2_000L))
        detector.reset()
        assertFalse(detector.onTap(date, nowMillis = 2_100L))
    }

    @Test
    fun handlesNegativeMonotonicTimestampsSafely() {
        val detector = DayDoubleTapDetector(windowMillis = 380L)
        val date = LocalDate.of(2027, 1, 2)

        assertFalse(detector.onTap(date, nowMillis = -5_000L))
        assertTrue(detector.onTap(date, nowMillis = -4_750L))
    }

    // -----------------------------------------------------------------------
    // Epoch-day route parsing tests
    // -----------------------------------------------------------------------

    @Test
    fun parseCalendarEpochDayParsesValidAndFallsBackSafely() {
        val target = LocalDate.of(2027, 5, 18)
        val fallback = LocalDate.of(2027, 1, 1)

        assertEquals(target, parseCalendarEpochDay(target.toEpochDay().toString(), fallback))
        assertEquals(fallback, parseCalendarEpochDay(null, fallback))
        assertEquals(fallback, parseCalendarEpochDay("not_a_number", fallback))
        assertEquals(fallback, parseCalendarEpochDay("999999999999999999", fallback))
    }

    // -----------------------------------------------------------------------
    // Date / Todo prefill & summary helpers tests
    // -----------------------------------------------------------------------

    @Test
    fun buildPrefilledDueMillisBindsTodoToExactTargetDate() {
        val zone = ZoneId.of("Asia/Shanghai")
        val targetDate = LocalDate.of(2027, 3, 15)

        val dateOnlyDue = buildPrefilledDueMillisForDay(targetDate, hasTime = false, zone = zone)
        val dateOnlyZdt = Instant.ofEpochMilli(dateOnlyDue).atZone(zone)
        assertEquals(targetDate, dateOnlyZdt.toLocalDate())
        assertEquals(23, dateOnlyZdt.hour)
        assertEquals(59, dateOnlyZdt.minute)

        val timedDue = buildPrefilledDueMillisForDay(
            date = targetDate,
            hasTime = true,
            hour = 14,
            minute = 30,
            zone = zone
        )
        val timedZdt = Instant.ofEpochMilli(timedDue).atZone(zone)
        assertEquals(targetDate, timedZdt.toLocalDate())
        assertEquals(14, timedZdt.hour)
        assertEquals(30, timedZdt.minute)
    }

    @Test
    fun buildPrefilledReminderMillisComputesExpectedOffset() {
        val zone = ZoneId.of("Asia/Shanghai")
        val targetDate = LocalDate.of(2027, 3, 15)

        assertNull(buildPrefilledReminderMillisForDay(targetDate, true, 14, 30, null, zone))

        val reminder = buildPrefilledReminderMillisForDay(targetDate, true, 14, 30, 15, zone)
        val reminderZdt = Instant.ofEpochMilli(reminder!!).atZone(zone)
        assertEquals(targetDate, reminderZdt.toLocalDate())
        assertEquals(14, reminderZdt.hour)
        assertEquals(15, reminderZdt.minute)
    }

    @Test
    fun sortDayEventsPlacesAllDayFirstThenChronological() {
        val zone = ZoneId.of("Asia/Shanghai")
        val date = LocalDate.of(2027, 1, 2)
        val t9 = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val t10 = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val t14 = date.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val t15 = date.atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
        val prevDayLate = date.minusDays(1).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val afternoon = EventOccurrence(
            CalendarEvent(id = "e1", title = "Afternoon", startAtMillis = t14, endAtMillis = t15, isAllDay = false),
            t14,
            t15
        )
        val overnight = EventOccurrence(
            CalendarEvent(id = "e2", title = "Overnight", startAtMillis = prevDayLate, endAtMillis = t9, isAllDay = false),
            prevDayLate,
            t9
        )
        val allDay = EventOccurrence(
            CalendarEvent(id = "e3", title = "Holiday", startAtMillis = dayStart, endAtMillis = dayEnd, isAllDay = true),
            dayStart,
            dayEnd
        )
        val morning = EventOccurrence(
            CalendarEvent(id = "e4", title = "Morning", startAtMillis = t9, endAtMillis = t10, isAllDay = false),
            t9,
            t10
        )

        val sorted = sortDayEventsForDetail(listOf(afternoon, overnight, allDay, morning))
        assertEquals(listOf("e3", "e2", "e4", "e1"), sorted.map { it.event.id })
    }

    @Test
    fun computeDayProgressSummaryAndPriorityCycling() {
        val empty = computeDayProgressSummary(emptyList(), emptyList())
        assertEquals(0, empty.eventCount)
        assertEquals(0, empty.completedTodos)
        assertEquals(0, empty.totalTodos)
        assertEquals(0f, empty.completionFraction, 0.0001f)
        assertFalse(empty.isAllTodosDone)

        val todos = listOf(
            TodoItem(title = "T1", isCompleted = true),
            TodoItem(title = "T2", isCompleted = false),
            TodoItem(title = "T3", isCompleted = true)
        )
        val partial = computeDayProgressSummary(emptyList(), todos)
        assertEquals(2, partial.completedTodos)
        assertEquals(3, partial.totalTodos)
        assertEquals(1, partial.remainingTodos)
        assertEquals(2f / 3f, partial.completionFraction, 0.0001f)
        assertFalse(partial.isAllTodosDone)

        val done = computeDayProgressSummary(emptyList(), listOf(TodoItem(title = "Done", isCompleted = true)))
        assertTrue(done.isAllTodosDone)
        assertEquals(1f, done.completionFraction, 0.0001f)

        assertEquals(TodoPriority.LOW, nextQuickTodoPriority(TodoPriority.NONE))
        assertEquals(TodoPriority.MEDIUM, nextQuickTodoPriority(TodoPriority.LOW))
        assertEquals(TodoPriority.HIGH, nextQuickTodoPriority(TodoPriority.MEDIUM))
        assertEquals(TodoPriority.NONE, nextQuickTodoPriority(TodoPriority.HIGH))
    }
}
