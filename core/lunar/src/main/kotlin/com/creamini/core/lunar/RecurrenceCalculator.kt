package com.creamini.core.lunar

import com.creamini.core.model.RecurrenceFrequency
import com.creamini.core.model.RecurrenceRule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.min

/**
 * Expands [RecurrenceRule] definitions into concrete occurrence timestamps.
 *
 * All date arithmetic is done on local dates in the supplied [ZoneId] so every occurrence keeps
 * the local wall-clock time of the series start.
 *
 * Supported frequencies:
 *  - [RecurrenceFrequency.DAILY]: every `interval` days
 *  - [RecurrenceFrequency.WEEKDAYS]: Monday..Friday (interval is ignored)
 *  - [RecurrenceFrequency.WEEKLY]: selected `daysOfWeek` (1=Mon..7=Sun) every `interval` weeks;
 *    an empty list means the weekday of the reference date
 *  - [RecurrenceFrequency.MONTHLY]: every `interval` months, day-of-month clamped to the target
 *    month's length (e.g. Jan 31 -> Feb 28)
 *  - [RecurrenceFrequency.YEARLY]: every `interval` years, Feb 29 clamped to Feb 28 in non-leap years
 *  - [RecurrenceFrequency.CUSTOM_DAYS]: every `interval` days (custom interval in days)
 *  - [RecurrenceRule.isLunar] `true`: annual lunar recurrence on `lunarMonth`/`lunarDay`
 *    (defaulting to the lunar date of the reference day) using
 *    [LunarCalendarEngine.lunarToSolar]'s leap-month and 30->29 fallbacks
 */
object RecurrenceCalculator {

    private const val MAX_ITERATIONS = 200_000

    /**
     * Returns the start instant (epoch millis) of the occurrence that directly follows
     * [currentMillis], or `null` when there is none (the rule's [RecurrenceRule.endAtMillis]
     * would be exceeded, or the lunar lookup table is exhausted).
     */
    fun nextOccurrenceMillis(currentMillis: Long, rule: RecurrenceRule, zoneId: ZoneId): Long? {
        val next = nextOccurrenceStart(currentMillis, rule, zoneId) ?: return null
        val endAt = rule.endAtMillis
        if (endAt != null && next > endAt) return null
        return next
    }

    /**
     * Expands a (possibly recurring) item into `(startMillis, endMillis)` occurrences that overlap
     * the inclusive range [rangeStartMillis, rangeEndMillis].
     *
     * The original occurrence starting at [startMillis] is always the first occurrence of the
     * series; following occurrences are derived from [rule] and preserve the duration
     * `endMillis - startMillis`. When [rule] is `null` the item is treated as a single occurrence.
     */
    fun expandOccurrencesInRange(
        startMillis: Long,
        endMillis: Long,
        rule: RecurrenceRule?,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        zoneId: ZoneId
    ): List<Pair<Long, Long>> {
        if (rangeEndMillis < rangeStartMillis) return emptyList()
        val duration = (endMillis - startMillis).coerceAtLeast(0L)
        if (rule == null) {
            val occurrenceEnd = startMillis + duration
            return if (startMillis <= rangeEndMillis && occurrenceEnd >= rangeStartMillis) {
                listOf(startMillis to occurrenceEnd)
            } else {
                emptyList()
            }
        }

        val occurrences = mutableListOf<Pair<Long, Long>>()
        val endAt = rule.endAtMillis
        var cursor = startMillis
        var iterations = 0
        while (iterations < MAX_ITERATIONS) {
            if (endAt != null && cursor > endAt) break
            if (cursor > rangeEndMillis) break
            val occurrenceEnd = cursor + duration
            if (occurrenceEnd >= rangeStartMillis) {
                occurrences.add(cursor to occurrenceEnd)
            }
            val next = nextOccurrenceStart(cursor, rule, zoneId) ?: break
            if (next <= cursor) break
            cursor = next
            iterations++
        }
        return occurrences
    }

    // ---------------------------------------------------------------------------------------------
    // Internal stepping
    // ---------------------------------------------------------------------------------------------

    private fun nextOccurrenceStart(currentMillis: Long, rule: RecurrenceRule, zoneId: ZoneId): Long? {
        val currentZoned = Instant.ofEpochMilli(currentMillis).atZone(zoneId)
        val currentDate = currentZoned.toLocalDate()
        val nextDate = if (rule.isLunar) {
            nextLunarDate(currentDate, rule) ?: return null
        } else {
            nextSolarDate(currentDate, rule)
        }
        return nextDate.atTime(currentZoned.toLocalTime()).atZone(zoneId).toInstant().toEpochMilli()
    }

    private fun nextSolarDate(current: LocalDate, rule: RecurrenceRule): LocalDate {
        val interval = rule.interval.coerceAtLeast(1)
        return when (rule.frequency) {
            RecurrenceFrequency.DAILY -> current.plusDays(interval.toLong())
            RecurrenceFrequency.WEEKDAYS -> nextWeekdayAfter(current)
            RecurrenceFrequency.WEEKLY -> nextWeeklyDateAfter(current, rule.daysOfWeek, interval)
            RecurrenceFrequency.MONTHLY -> addMonthsClamped(current, interval.toLong())
            RecurrenceFrequency.YEARLY -> addYearsClamped(current, interval)
            RecurrenceFrequency.CUSTOM_DAYS -> current.plusDays(interval.toLong())
        }
    }

    private fun nextWeekdayAfter(date: LocalDate): LocalDate {
        var next = date.plusDays(1)
        while (next.dayOfWeek == DayOfWeek.SATURDAY || next.dayOfWeek == DayOfWeek.SUNDAY) {
            next = next.plusDays(1)
        }
        return next
    }

    private fun nextWeeklyDateAfter(current: LocalDate, daysOfWeek: List<Int>, interval: Int): LocalDate {
        val validDays = daysOfWeek.filter { it in 1..7 }.distinct().sorted()
        val selectedDays = if (validDays.isEmpty()) listOf(current.dayOfWeek.value) else validDays
        val currentDayOfWeek = current.dayOfWeek.value
        val mondayOfCurrentWeek = current.minusDays((currentDayOfWeek - 1).toLong())

        val laterThisWeek = selectedDays.firstOrNull { it > currentDayOfWeek }
        if (laterThisWeek != null) {
            return mondayOfCurrentWeek.plusDays((laterThisWeek - 1).toLong())
        }
        val nextActiveWeekMonday = mondayOfCurrentWeek.plusWeeks(interval.toLong())
        return nextActiveWeekMonday.plusDays((selectedDays.first() - 1).toLong())
    }

    private fun addMonthsClamped(date: LocalDate, months: Long): LocalDate {
        val target = YearMonth.from(date).plusMonths(months)
        val day = min(date.dayOfMonth, target.lengthOfMonth())
        return LocalDate.of(target.year, target.monthValue, day)
    }

    private fun addYearsClamped(date: LocalDate, years: Int): LocalDate {
        val targetYear = date.year + years
        val targetMonth = YearMonth.of(targetYear, date.monthValue)
        val day = min(date.dayOfMonth, targetMonth.lengthOfMonth())
        return LocalDate.of(targetYear, date.monthValue, day)
    }

    private fun nextLunarDate(current: LocalDate, rule: RecurrenceRule): LocalDate? {
        if (current.isBefore(LunarCalendarEngine.MIN_SUPPORTED_DATE) ||
            current.isAfter(LunarCalendarEngine.MAX_SUPPORTED_DATE)
        ) {
            return null
        }
        val currentLunar = LunarCalendarEngine.solarToLunar(current.year, current.monthValue, current.dayOfMonth)
        val lunarMonth = rule.lunarMonth ?: currentLunar.lunarMonth
        val lunarDay = rule.lunarDay ?: currentLunar.lunarDay
        if (lunarMonth !in 1..12 || lunarDay !in 1..30) return null
        val interval = rule.interval.coerceAtLeast(1)
        val targetLunarYear = currentLunar.lunarYear + interval
        return LunarCalendarEngine.lunarToSolar(targetLunarYear, lunarMonth, lunarDay, rule.isLeapMonth)
    }
}
