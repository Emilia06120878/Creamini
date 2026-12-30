package com.creamini.core.lunar

import com.creamini.core.model.RecurrenceFrequency
import com.creamini.core.model.RecurrenceRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class LunarAndRecurrenceTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun dateOf(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun dateTimeOf(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()

    private fun pairsToLocalDates(pairs: List<Pair<Long, Long>>): List<LocalDate> =
        pairs.map { dateOf(it.first) }

    // ---------------------------------------------------------------------------------------------
    // LunarCalendarEngine: Spring Festival, leap months, round trips
    // ---------------------------------------------------------------------------------------------

    @Test
    fun springFestivals_2025_2026_2027_areVerified() {
        val cny2025 = LunarCalendarEngine.solarToLunar(2025, 1, 29)
        assertEquals(2025, cny2025.lunarYear)
        assertEquals(1, cny2025.lunarMonth)
        assertEquals(1, cny2025.lunarDay)
        assertFalse(cny2025.isLeapMonth)
        assertEquals("乙巳", cny2025.ganZhiYear)
        assertEquals("蛇", cny2025.zodiac)
        assertEquals("正月", cny2025.lunarMonthName)
        assertEquals("初一", cny2025.lunarDayName)
        assertNull(cny2025.solarTerm)
        assertEquals("春节", cny2025.festival)
        assertEquals("春节", cny2025.displayLabel)

        val cny2026 = LunarCalendarEngine.solarToLunar(2026, 2, 17)
        assertEquals(2026, cny2026.lunarYear)
        assertEquals(1, cny2026.lunarMonth)
        assertEquals(1, cny2026.lunarDay)
        assertEquals("丙午", cny2026.ganZhiYear)
        assertEquals("马", cny2026.zodiac)
        assertEquals("春节", cny2026.festival)
        assertEquals("春节", cny2026.displayLabel)

        val cny2027 = LunarCalendarEngine.solarToLunar(2027, 2, 6)
        assertEquals(2027, cny2027.lunarYear)
        assertEquals(1, cny2027.lunarMonth)
        assertEquals(1, cny2027.lunarDay)
        assertEquals("丁未", cny2027.ganZhiYear)
        assertEquals("羊", cny2027.zodiac)
        assertEquals("春节", cny2027.festival)
        assertEquals("春节", cny2027.displayLabel)

        assertEquals(LocalDate.of(2025, 1, 29), LunarCalendarEngine.lunarToSolar(2025, 1, 1))
        assertEquals(LocalDate.of(2026, 2, 17), LunarCalendarEngine.lunarToSolar(2026, 1, 1))
        assertEquals(LocalDate.of(2027, 2, 6), LunarCalendarEngine.lunarToSolar(2027, 1, 1))
    }

    @Test
    fun newYearsEve_isLastDayOfTwelfthMonth_andLabelsAsChuxi() {
        val eve2025 = LunarCalendarEngine.solarToLunar(2025, 1, 28)
        assertEquals(2024, eve2025.lunarYear)
        assertEquals(12, eve2025.lunarMonth)
        assertEquals(29, eve2025.lunarDay)
        assertEquals("甲辰", eve2025.ganZhiYear)
        assertEquals("龙", eve2025.zodiac)
        assertEquals("除夕", eve2025.festival)
        assertEquals("除夕", eve2025.displayLabel)
        assertEquals(LocalDate.of(2025, 1, 28), LunarCalendarEngine.lunarToSolar(2024, 12, 29))

        val eve2026 = LunarCalendarEngine.solarToLunar(2026, 2, 16)
        assertEquals(2025, eve2026.lunarYear)
        assertEquals(12, eve2026.lunarMonth)
        assertEquals(29, eve2026.lunarDay)
        assertEquals("除夕", eve2026.festival)

        val eve2027 = LunarCalendarEngine.solarToLunar(2027, 2, 5)
        assertEquals(2026, eve2027.lunarYear)
        assertEquals(12, eve2027.lunarMonth)
        assertEquals(29, eve2027.lunarDay)
        assertEquals("除夕", eve2027.festival)
    }

    @Test
    fun leapSixthMonthOf2025_startsOn2025_07_25() {
        val leapDay = LunarCalendarEngine.solarToLunar(2025, 7, 25)
        assertEquals(2025, leapDay.lunarYear)
        assertEquals(6, leapDay.lunarMonth)
        assertEquals(1, leapDay.lunarDay)
        assertTrue(leapDay.isLeapMonth)
        assertEquals("乙巳", leapDay.ganZhiYear)
        assertEquals("蛇", leapDay.zodiac)
        assertEquals("闰六月", leapDay.lunarMonthName)
        assertEquals("初一", leapDay.lunarDayName)
        assertNull(leapDay.solarTerm)
        assertNull(leapDay.festival)
        assertEquals("闰六月", leapDay.displayLabel)

        assertEquals(LocalDate.of(2025, 7, 25), LunarCalendarEngine.lunarToSolar(2025, 6, 1, true))
        assertEquals(LocalDate.of(2025, 6, 25), LunarCalendarEngine.lunarToSolar(2025, 6, 1, false))
        // Leap sixth month of 2025 has 29 days: day 30 falls back to day 29.
        assertEquals(LocalDate.of(2025, 8, 22), LunarCalendarEngine.lunarToSolar(2025, 6, 30, true))
        assertEquals(LocalDate.of(2025, 8, 22), LunarCalendarEngine.solarToLunar(2025, 8, 22).let {
            LunarCalendarEngine.lunarToSolar(it.lunarYear, it.lunarMonth, it.lunarDay, it.isLeapMonth)
        })
        // 2026 has no leap sixth month: the leap request falls back to the regular sixth month.
        assertEquals(LocalDate.of(2026, 7, 14), LunarCalendarEngine.lunarToSolar(2026, 6, 1, true))
        // 2028 does have a leap fifth month.
        assertEquals(LocalDate.of(2028, 6, 23), LunarCalendarEngine.lunarToSolar(2028, 5, 1, true))
        assertEquals(LocalDate.of(2028, 5, 24), LunarCalendarEngine.lunarToSolar(2028, 5, 1, false))
    }

    @Test
    fun lunarToSolar_invalidInputs_returnNull() {
        assertNull(LunarCalendarEngine.lunarToSolar(1899, 1, 1))
        assertNull(LunarCalendarEngine.lunarToSolar(2101, 1, 1))
        assertNull(LunarCalendarEngine.lunarToSolar(2025, 13, 1))
        assertNull(LunarCalendarEngine.lunarToSolar(2025, 0, 1))
        assertNull(LunarCalendarEngine.lunarToSolar(2025, 1, 31))
        assertNull(LunarCalendarEngine.lunarToSolar(2025, 1, 0))
    }

    @Test
    fun solarToLunar_outOfRangeDates_throw() {
        assertThrows(IllegalArgumentException::class.java) { LunarCalendarEngine.solarToLunar(1900, 1, 30) }
        assertThrows(IllegalArgumentException::class.java) { LunarCalendarEngine.solarToLunar(2101, 1, 29) }
    }

    @Test
    fun supportedRangeBoundaries_areExact() {
        assertEquals(LocalDate.of(1900, 1, 31), LunarCalendarEngine.MIN_SUPPORTED_DATE)
        assertEquals(LocalDate.of(2101, 1, 28), LunarCalendarEngine.MAX_SUPPORTED_DATE)

        val first = LunarCalendarEngine.solarToLunar(1900, 1, 31)
        assertEquals(1900, first.lunarYear)
        assertEquals(1, first.lunarMonth)
        assertEquals(1, first.lunarDay)
        assertEquals("庚子", first.ganZhiYear)
        assertEquals("鼠", first.zodiac)

        val last = LunarCalendarEngine.solarToLunar(2101, 1, 28)
        assertEquals(2100, last.lunarYear)
        assertEquals(12, last.lunarMonth)
        assertEquals(29, last.lunarDay)
        assertEquals(LocalDate.of(2101, 1, 28), LunarCalendarEngine.lunarToSolar(2100, 12, 29))
    }

    @Test
    fun solarLunarRoundTrip_coversFourYears() {
        var date = LocalDate.of(2024, 1, 1)
        val end = LocalDate.of(2027, 12, 31)
        while (!date.isAfter(end)) {
            val lunar = LunarCalendarEngine.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
            val back = LunarCalendarEngine.lunarToSolar(
                lunar.lunarYear,
                lunar.lunarMonth,
                lunar.lunarDay,
                lunar.isLeapMonth
            )
            assertEquals("round trip failed for $date", date, back)
            date = date.plusDays(1)
        }
    }

    @Test
    fun correctedLookupTableYears_matchAstronomicalData() {
        // 1933: leap 5th month has 30 days and 6th month 29 days.
        val lunar1933 = LunarCalendarEngine.solarToLunar(1933, 7, 23)
        assertEquals(1933, lunar1933.lunarYear)
        assertEquals(6, lunar1933.lunarMonth)
        assertEquals(1, lunar1933.lunarDay)
        assertFalse(lunar1933.isLeapMonth)

        // 1978-08-04 = lunar 1978-07-01.
        val lunar1978 = LunarCalendarEngine.solarToLunar(1978, 8, 4)
        assertEquals(1978, lunar1978.lunarYear)
        assertEquals(7, lunar1978.lunarMonth)
        assertEquals(1, lunar1978.lunarDay)

        // 1996-06-16 = lunar 1996-05-01.
        val lunar1996 = LunarCalendarEngine.solarToLunar(1996, 6, 16)
        assertEquals(1996, lunar1996.lunarYear)
        assertEquals(5, lunar1996.lunarMonth)
        assertEquals(1, lunar1996.lunarDay)

        // 2057-09-28 = lunar 2057-09-01.
        val lunar2057 = LunarCalendarEngine.solarToLunar(2057, 9, 28)
        assertEquals(2057, lunar2057.lunarYear)
        assertEquals(9, lunar2057.lunarMonth)
        assertEquals(1, lunar2057.lunarDay)

        // 2060-04-01 = lunar 2060-03-01.
        val lunar2060 = LunarCalendarEngine.solarToLunar(2060, 4, 1)
        assertEquals(2060, lunar2060.lunarYear)
        assertEquals(3, lunar2060.lunarMonth)
        assertEquals(1, lunar2060.lunarDay)
    }

    // ---------------------------------------------------------------------------------------------
    // LunarCalendarEngine: solar terms & festivals
    // ---------------------------------------------------------------------------------------------

    @Test
    fun solarTerms_2025_fullYearMatchesReference() {
        val expected2025 = listOf(
            Triple(1, 5, "小寒"), Triple(1, 20, "大寒"), Triple(2, 3, "立春"), Triple(2, 18, "雨水"),
            Triple(3, 5, "惊蛰"), Triple(3, 20, "春分"), Triple(4, 4, "清明"), Triple(4, 20, "谷雨"),
            Triple(5, 5, "立夏"), Triple(5, 21, "小满"), Triple(6, 5, "芒种"), Triple(6, 21, "夏至"),
            Triple(7, 7, "小暑"), Triple(7, 22, "大暑"), Triple(8, 7, "立秋"), Triple(8, 23, "处暑"),
            Triple(9, 7, "白露"), Triple(9, 23, "秋分"), Triple(10, 8, "寒露"), Triple(10, 23, "霜降"),
            Triple(11, 7, "立冬"), Triple(11, 22, "小雪"), Triple(12, 7, "大雪"), Triple(12, 21, "冬至")
        )
        for ((month, day, name) in expected2025) {
            assertEquals("2025-$month-$day", name, LunarCalendarEngine.getSolarTerm(2025, month, day))
        }
        assertEquals("清明", LunarCalendarEngine.getSolarTerm(2025, 4, 4))
        assertEquals("冬至", LunarCalendarEngine.getSolarTerm(2025, 12, 21))
        assertNull(LunarCalendarEngine.getSolarTerm(2025, 4, 5))
        assertNull(LunarCalendarEngine.getSolarTerm(2025, 12, 22))
        assertNull(LunarCalendarEngine.getSolarTerm(2025, 1, 1))
    }

    @Test
    fun solarTerms_otherYears_handleCConstantCorrections() {
        assertEquals("立春", LunarCalendarEngine.getSolarTerm(2024, 2, 4))
        assertEquals("清明", LunarCalendarEngine.getSolarTerm(2024, 4, 4))
        assertEquals("冬至", LunarCalendarEngine.getSolarTerm(2024, 12, 21))
        // 2026 雨水 is a documented C-constant exception (-1 day correction).
        assertEquals("雨水", LunarCalendarEngine.getSolarTerm(2026, 2, 18))
        assertNull(LunarCalendarEngine.getSolarTerm(2026, 2, 19))
        assertEquals("清明", LunarCalendarEngine.getSolarTerm(2026, 4, 5))
        assertEquals("冬至", LunarCalendarEngine.getSolarTerm(2026, 12, 22))
        assertEquals("立春", LunarCalendarEngine.getSolarTerm(2027, 2, 4))
        assertEquals("清明", LunarCalendarEngine.getSolarTerm(2027, 4, 5))
        assertEquals("冬至", LunarCalendarEngine.getSolarTerm(2027, 12, 22))
        assertNull(LunarCalendarEngine.getSolarTerm(1899, 1, 1))
        assertNull(LunarCalendarEngine.getSolarTerm(2101, 1, 1))
    }

    @Test
    fun solarTerm_isPartOfLunarDateAndDisplayLabel() {
        val qingming = LunarCalendarEngine.solarToLunar(2025, 4, 4)
        assertEquals("清明", qingming.solarTerm)
        assertNull(qingming.festival)
        assertEquals("清明", qingming.displayLabel)

        val dongzhi = LunarCalendarEngine.solarToLunar(2025, 12, 21)
        assertEquals("冬至", dongzhi.solarTerm)
        assertEquals("冬至", dongzhi.displayLabel)

        // 2025-08-23 is both 七月初一 and 处暑: the solar term wins over the month name.
        val chushu = LunarCalendarEngine.solarToLunar(2025, 8, 23)
        assertEquals(7, chushu.lunarMonth)
        assertEquals(1, chushu.lunarDay)
        assertEquals("处暑", chushu.solarTerm)
        assertEquals("处暑", chushu.displayLabel)
    }

    @Test
    fun traditionalLunarFestivals_areDetected() {
        val festivals = listOf(
            LocalDate.of(2025, 1, 28) to "除夕",
            LocalDate.of(2025, 1, 29) to "春节",
            LocalDate.of(2025, 2, 12) to "元宵节",
            LocalDate.of(2025, 3, 1) to "龙抬头",
            LocalDate.of(2025, 5, 31) to "端午节",
            LocalDate.of(2025, 8, 29) to "七夕",
            LocalDate.of(2025, 9, 6) to "中元节",
            LocalDate.of(2025, 10, 6) to "中秋节",
            LocalDate.of(2025, 10, 29) to "重阳节",
            LocalDate.of(2026, 1, 26) to "腊八节"
        )
        for ((date, expected) in festivals) {
            val lunar = LunarCalendarEngine.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
            assertEquals("festival mismatch for $date", expected, lunar.festival)
            assertEquals("displayLabel mismatch for $date", expected, lunar.displayLabel)
        }
    }

    @Test
    fun traditionalFestivals_areNotCelebratedInLeapMonths() {
        // 2025-08-08 = 闰六月十五, not 元宵节 / 中元节 etc.
        val leapFifteenth = LunarCalendarEngine.solarToLunar(2025, 8, 8)
        assertEquals(6, leapFifteenth.lunarMonth)
        assertEquals(15, leapFifteenth.lunarDay)
        assertTrue(leapFifteenth.isLeapMonth)
        assertNull(leapFifteenth.festival)
        assertEquals("十五", leapFifteenth.displayLabel)
    }

    @Test
    fun solarFestivals_areDetected() {
        assertEquals("元旦", LunarCalendarEngine.solarToLunar(2025, 1, 1).festival)
        assertEquals("元旦", LunarCalendarEngine.solarToLunar(2025, 1, 1).displayLabel)
        assertEquals("劳动节", LunarCalendarEngine.solarToLunar(2025, 5, 1).festival)
        assertEquals("国庆节", LunarCalendarEngine.solarToLunar(2025, 10, 1).festival)
        assertEquals("国庆节", LunarCalendarEngine.solarToLunar(2025, 10, 1).displayLabel)
        assertNull(LunarCalendarEngine.solarToLunar(2025, 10, 2).festival)
    }

    @Test
    fun displayLabel_fallsBackToMonthNameOnDayOne_andDayNameOtherwise() {
        // 2025-06-25 = 六月初一 (no festival, no solar term).
        val monthStart = LunarCalendarEngine.solarToLunar(2025, 6, 25)
        assertEquals(6, monthStart.lunarMonth)
        assertEquals(1, monthStart.lunarDay)
        assertNull(monthStart.solarTerm)
        assertNull(monthStart.festival)
        assertEquals("六月", monthStart.lunarMonthName)
        assertEquals("六月", monthStart.displayLabel)

        // 2025-07-26 = 闰六月初二.
        val secondDay = LunarCalendarEngine.solarToLunar(2025, 7, 26)
        assertEquals(6, secondDay.lunarMonth)
        assertEquals(2, secondDay.lunarDay)
        assertTrue(secondDay.isLeapMonth)
        assertEquals("初二", secondDay.lunarDayName)
        assertEquals("初二", secondDay.displayLabel)
    }

    // ---------------------------------------------------------------------------------------------
    // ChineseHolidayProvider
    // ---------------------------------------------------------------------------------------------

    @Test
    fun builtInHolidays_cover2025() {
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 28)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 2, 4)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 26)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 2, 8)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "清明节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 4, 4)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "清明节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 4, 6)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "劳动节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 5, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "劳动节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 4, 27)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "端午节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 5, 31)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "端午节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 6, 2)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 10, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 10, 8)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 9, 28)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 10, 11)))
        assertEquals(HolidayInfo(), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 2)))
    }

    @Test
    fun builtInHolidays_cover2026() {
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 1, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 1, 3)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "元旦调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 1, 4)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 2, 15)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 2, 23)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 2, 14)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 2, 28)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "清明节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 4, 4)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "劳动节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 5, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "劳动节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 5, 9)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "端午节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 6, 19)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "中秋节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 9, 25)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 10, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 10, 7)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 9, 20)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 10, 10)))
        assertEquals(HolidayInfo(), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2026, 2, 24)))
    }

    @Test
    fun builtInHolidays_cover2027() {
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 1, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 1, 3)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 2, 5)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 2, 13)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 1, 31)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "春节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 2, 14)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "清明节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 4, 3)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "清明节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 4, 5)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "劳动节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 5, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "劳动节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 5, 5)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "劳动节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 5, 8)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "端午节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 6, 9)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "中秋节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 9, 15)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 10, 1)))
        assertEquals(HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 10, 7)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 9, 26)))
        assertEquals(HolidayInfo(HolidayBadgeType.WORKDAY, "国庆节调休"), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 10, 9)))
        assertEquals(HolidayInfo(), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 6, 10)))
        assertEquals(HolidayInfo(), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2027, 9, 16)))
    }

    @Test
    fun builtInHolidayAndWorkdayCounts_matchOfficialNotices() {
        fun countBadges(year: Int): Pair<Int, Int> {
            var holidays = 0
            var workdays = 0
            var date = LocalDate.of(year, 1, 1)
            while (date.year == year) {
                when (ChineseHolidayProvider.getHolidayInfo(date).badge) {
                    HolidayBadgeType.HOLIDAY -> holidays++
                    HolidayBadgeType.WORKDAY -> workdays++
                    HolidayBadgeType.NONE -> Unit
                }
                date = date.plusDays(1)
            }
            return holidays to workdays
        }
        assertEquals(28 to 5, countBadges(2025))
        assertEquals(33 to 6, countBadges(2026))
        assertEquals(29 to 5, countBadges(2027))
    }

    @Test
    fun customJson_overridesBuiltInData() {
        val custom = """{"2028-01-01":{"badge":"HOLIDAY","name":"元旦"}}"""
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2028, 1, 1), custom)
        )
        assertEquals(HolidayInfo(), ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2028, 1, 2), custom))
        // Built-in data still applies to dates not present in the custom JSON.
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 29), custom)
        )

        val overrideBuiltIn = """
            {
              "2025-01-01": {"badge": "WORKDAY", "name": "元旦调休"},
              "2025-10-01": {"badge": "NONE", "name": ""},
              "2028-05-01": {"badge": "holiday", "name": "劳动节"}
            }
        """.trimIndent()
        assertEquals(
            HolidayInfo(HolidayBadgeType.WORKDAY, "元旦调休"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 1), overrideBuiltIn)
        )
        assertEquals(
            HolidayInfo(HolidayBadgeType.NONE, ""),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 10, 1), overrideBuiltIn)
        )
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "劳动节"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2028, 5, 1), overrideBuiltIn)
        )
        // 2025-10-08 is still a built-in holiday.
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "国庆节"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 10, 8), overrideBuiltIn)
        )
    }

    @Test
    fun customJson_malformedInput_neverCrashes() {
        val malformedInputs = listOf(
            "not json at all",
            "{\"2028-01-01\":",
            "[1, 2, 3]",
            "null",
            "42",
            "{\"bad-date\":{\"badge\":\"HOLIDAY\",\"name\":\"X\"}}",
            "{\"2028-01-01\":\"HOLIDAY\"}",
            "{\"2028-01-01\":{\"badge\":\"UNKNOWN_BADGE\",\"name\":\"X\"}}",
            "{\"2028-01-01\":{\"name\":\"missing badge\"}}",
            "{\"2028-01-01\":{\"badge\":123}}"
        )
        for (input in malformedInputs) {
            assertEquals(
                "built-in fallback failed for input: $input",
                HolidayInfo(HolidayBadgeType.HOLIDAY, "春节"),
                ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 29), input)
            )
        }
        // Missing name is allowed and defaults to an empty string.
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, ""),
            ChineseHolidayProvider.getHolidayInfo(
                LocalDate.of(2028, 5, 1),
                """{"2028-05-01":{"badge":"HOLIDAY"}}"""
            )
        )
        // null / blank custom JSON falls back to the built-in data.
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 1), null)
        )
        assertEquals(
            HolidayInfo(HolidayBadgeType.HOLIDAY, "元旦"),
            ChineseHolidayProvider.getHolidayInfo(LocalDate.of(2025, 1, 1), "   ")
        )
    }

    // ---------------------------------------------------------------------------------------------
    // RecurrenceCalculator: solar recurrences
    // ---------------------------------------------------------------------------------------------

    @Test
    fun dailyRecurrence_respectsIntervalAndTimeOfDay() {
        val start = millisAt(2025, 1, 1, 23, 30)
        val next = RecurrenceCalculator.nextOccurrenceMillis(start, RecurrenceRule(RecurrenceFrequency.DAILY), zone)
        assertNotNull(next)
        assertEquals(LocalDateTime.of(2025, 1, 2, 23, 30), dateTimeOf(next!!))

        val everyThreeDays = RecurrenceRule(RecurrenceFrequency.DAILY, interval = 3)
        val third = RecurrenceCalculator.nextOccurrenceMillis(start, everyThreeDays, zone)!!
        assertEquals(LocalDateTime.of(2025, 1, 4, 23, 30), dateTimeOf(third))

        // interval <= 0 is coerced to 1 so the series always advances.
        val zeroInterval = RecurrenceRule(RecurrenceFrequency.DAILY, interval = 0)
        assertEquals(
            LocalDate.of(2025, 1, 2),
            dateOf(RecurrenceCalculator.nextOccurrenceMillis(start, zeroInterval, zone)!!)
        )
    }

    @Test
    fun weekdaysRecurrence_skipsWeekends() {
        val friday = millisAt(2025, 1, 3)
        val monday = RecurrenceCalculator.nextOccurrenceMillis(friday, RecurrenceRule(RecurrenceFrequency.WEEKDAYS), zone)!!
        assertEquals(LocalDateTime.of(2025, 1, 6, 9, 0), dateTimeOf(monday))

        val nextTuesday = RecurrenceCalculator.nextOccurrenceMillis(monday, RecurrenceRule(RecurrenceFrequency.WEEKDAYS), zone)!!
        assertEquals(LocalDate.of(2025, 1, 7), dateOf(nextTuesday))

        // Starting on a Saturday, the first following weekday is Monday.
        val saturday = millisAt(2025, 1, 4)
        val afterSaturday = RecurrenceCalculator.nextOccurrenceMillis(saturday, RecurrenceRule(RecurrenceFrequency.WEEKDAYS), zone)!!
        assertEquals(LocalDate.of(2025, 1, 6), dateOf(afterSaturday))
    }

    @Test
    fun weeklyRecurrence_respectsDaysOfWeekAndInterval() {
        val mondayRule = RecurrenceRule(
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 1,
            daysOfWeek = listOf(1, 3, 5) // Mon, Wed, Fri
        )
        val start = millisAt(2025, 1, 6) // Monday
        val wednesday = RecurrenceCalculator.nextOccurrenceMillis(start, mondayRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 8), dateOf(wednesday))
        val friday = RecurrenceCalculator.nextOccurrenceMillis(wednesday, mondayRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 10), dateOf(friday))
        val nextMonday = RecurrenceCalculator.nextOccurrenceMillis(friday, mondayRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 13), dateOf(nextMonday))

        val biweeklyRule = RecurrenceRule(
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 2,
            daysOfWeek = listOf(1, 3, 5)
        )
        val firstWednesday = RecurrenceCalculator.nextOccurrenceMillis(start, biweeklyRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 8), dateOf(firstWednesday))
        val firstFriday = RecurrenceCalculator.nextOccurrenceMillis(firstWednesday, biweeklyRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 10), dateOf(firstFriday))
        val twoWeeksLaterMonday = RecurrenceCalculator.nextOccurrenceMillis(firstFriday, biweeklyRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 20), dateOf(twoWeeksLaterMonday))
        val twoWeeksLaterWednesday = RecurrenceCalculator.nextOccurrenceMillis(twoWeeksLaterMonday, biweeklyRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 22), dateOf(twoWeeksLaterWednesday))

        // Empty daysOfWeek means "same weekday as the reference date".
        val emptyDaysRule = RecurrenceRule(RecurrenceFrequency.WEEKLY)
        val wednesdayStart = millisAt(2025, 1, 8)
        val nextSameWeekday = RecurrenceCalculator.nextOccurrenceMillis(wednesdayStart, emptyDaysRule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 15), dateOf(nextSameWeekday))
    }

    @Test
    fun monthlyRecurrence_clampsToEndOfMonthSafely() {
        val monthly = RecurrenceRule(RecurrenceFrequency.MONTHLY)
        val jan31 = millisAt(2025, 1, 31, 10, 0)
        val feb28 = RecurrenceCalculator.nextOccurrenceMillis(jan31, monthly, zone)!!
        assertEquals(LocalDateTime.of(2025, 2, 28, 10, 0), dateTimeOf(feb28))

        val mar31 = millisAt(2025, 3, 31, 10, 0)
        val apr30 = RecurrenceCalculator.nextOccurrenceMillis(mar31, monthly, zone)!!
        assertEquals(LocalDateTime.of(2025, 4, 30, 10, 0), dateTimeOf(apr30))

        // Leap year February keeps Feb 29.
        val jan31Leap = millisAt(2024, 1, 31, 10, 0)
        assertEquals(LocalDate.of(2024, 2, 29), dateOf(RecurrenceCalculator.nextOccurrenceMillis(jan31Leap, monthly, zone)!!))

        // interval 2 skips a month: Jan 31 -> Mar 31 -> May 31.
        val everyTwoMonths = RecurrenceRule(RecurrenceFrequency.MONTHLY, interval = 2)
        val mar31Step = RecurrenceCalculator.nextOccurrenceMillis(jan31, everyTwoMonths, zone)!!
        assertEquals(LocalDate.of(2025, 3, 31), dateOf(mar31Step))
        val may31Step = RecurrenceCalculator.nextOccurrenceMillis(mar31Step, everyTwoMonths, zone)!!
        assertEquals(LocalDate.of(2025, 5, 31), dateOf(may31Step))
    }

    @Test
    fun yearlyRecurrence_clampsLeapDay() {
        val yearly = RecurrenceRule(RecurrenceFrequency.YEARLY)
        val leapDay = millisAt(2024, 2, 29, 8, 15)
        val next = RecurrenceCalculator.nextOccurrenceMillis(leapDay, yearly, zone)!!
        assertEquals(LocalDateTime.of(2025, 2, 28, 8, 15), dateTimeOf(next))

        val everyFourYears = RecurrenceRule(RecurrenceFrequency.YEARLY, interval = 4)
        val nextLeap = RecurrenceCalculator.nextOccurrenceMillis(leapDay, everyFourYears, zone)!!
        assertEquals(LocalDateTime.of(2028, 2, 29, 8, 15), dateTimeOf(nextLeap))

        val regular = millisAt(2025, 7, 15)
        assertEquals(LocalDate.of(2026, 7, 15), dateOf(RecurrenceCalculator.nextOccurrenceMillis(regular, yearly, zone)!!))
    }

    @Test
    fun customDaysRecurrence_stepsByIntervalDays() {
        val rule = RecurrenceRule(RecurrenceFrequency.CUSTOM_DAYS, interval = 3)
        val start = millisAt(2025, 1, 1)
        val second = RecurrenceCalculator.nextOccurrenceMillis(start, rule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 4), dateOf(second))
        val third = RecurrenceCalculator.nextOccurrenceMillis(second, rule, zone)!!
        assertEquals(LocalDate.of(2025, 1, 7), dateOf(third))

        val defaultInterval = RecurrenceRule(RecurrenceFrequency.CUSTOM_DAYS)
        assertEquals(LocalDate.of(2025, 1, 2), dateOf(RecurrenceCalculator.nextOccurrenceMillis(start, defaultInterval, zone)!!))
    }

    @Test
    fun endAtMillis_stopsTheSeries() {
        val start = millisAt(2025, 1, 1)
        val next = millisAt(2025, 1, 2)
        val ruleWithBoundary = RecurrenceRule(RecurrenceFrequency.DAILY, endAtMillis = next)
        assertEquals(next, RecurrenceCalculator.nextOccurrenceMillis(start, ruleWithBoundary, zone))
        assertNull(RecurrenceCalculator.nextOccurrenceMillis(next, ruleWithBoundary, zone))

        val ruleEndedEarly = RecurrenceRule(RecurrenceFrequency.DAILY, endAtMillis = next - 1)
        assertNull(RecurrenceCalculator.nextOccurrenceMillis(start, ruleEndedEarly, zone))
    }

    // ---------------------------------------------------------------------------------------------
    // RecurrenceCalculator: annual lunar recurrence
    // ---------------------------------------------------------------------------------------------

    @Test
    fun lunarYearlyRecurrence_followsSpringFestival() {
        val rule = RecurrenceRule(
            frequency = RecurrenceFrequency.YEARLY,
            isLunar = true,
            lunarMonth = 1,
            lunarDay = 1
        )
        val cny2025 = millisAt(2025, 1, 29, 8, 30)
        val cny2026 = RecurrenceCalculator.nextOccurrenceMillis(cny2025, rule, zone)!!
        assertEquals(LocalDateTime.of(2026, 2, 17, 8, 30), dateTimeOf(cny2026))
        val cny2027 = RecurrenceCalculator.nextOccurrenceMillis(cny2026, rule, zone)!!
        assertEquals(LocalDateTime.of(2027, 2, 6, 8, 30), dateTimeOf(cny2027))
        val cny2028 = RecurrenceCalculator.nextOccurrenceMillis(cny2027, rule, zone)!!
        assertEquals(LocalDateTime.of(2028, 1, 26, 8, 30), dateTimeOf(cny2028))

        // Without explicit lunarMonth/lunarDay the current lunar date is reused.
        val implicitRule = RecurrenceRule(frequency = RecurrenceFrequency.YEARLY, isLunar = true)
        val implicitNext = RecurrenceCalculator.nextOccurrenceMillis(cny2025, implicitRule, zone)!!
        assertEquals(LocalDate.of(2026, 2, 17), dateOf(implicitNext))

        // interval 2 jumps two lunar years.
        val everyTwoYears = RecurrenceRule(
            frequency = RecurrenceFrequency.YEARLY,
            interval = 2,
            isLunar = true,
            lunarMonth = 1,
            lunarDay = 1
        )
        val twoYearsLater = RecurrenceCalculator.nextOccurrenceMillis(cny2025, everyTwoYears, zone)!!
        assertEquals(LocalDate.of(2027, 2, 6), dateOf(twoYearsLater))
    }

    @Test
    fun lunarYearlyRecurrence_leapMonthFallsBackToRegularMonth() {
        val leapSixthRule = RecurrenceRule(
            frequency = RecurrenceFrequency.YEARLY,
            isLunar = true,
            lunarMonth = 6,
            lunarDay = 1,
            isLeapMonth = true
        )
        val leapSixth2025 = millisAt(2025, 7, 25, 9, 0)
        // 2026 has no leap sixth month -> falls back to 六月初一 (2026-07-14).
        val fallback2026 = RecurrenceCalculator.nextOccurrenceMillis(leapSixth2025, leapSixthRule, zone)!!
        assertEquals(LocalDateTime.of(2026, 7, 14, 9, 0), dateTimeOf(fallback2026))
        // 2027 also lacks a leap sixth month -> 六月初一 (2027-07-04).
        val fallback2027 = RecurrenceCalculator.nextOccurrenceMillis(fallback2026, leapSixthRule, zone)!!
        assertEquals(LocalDateTime.of(2027, 7, 4, 9, 0), dateTimeOf(fallback2027))
    }

    @Test
    fun lunarYearlyRecurrence_dayThirtyFallsBackToDayTwentyNine() {
        val rule = RecurrenceRule(
            frequency = RecurrenceFrequency.YEARLY,
            isLunar = true,
            lunarMonth = 7,
            lunarDay = 30
        )
        // 2025-09-21 = lunar 2025-07-30 (July 2025 has 30 days).
        val start = millisAt(2025, 9, 21)
        // 2026 seventh month only has 29 days -> 2026-09-10.
        val next = RecurrenceCalculator.nextOccurrenceMillis(start, rule, zone)!!
        assertEquals(LocalDateTime.of(2026, 9, 10, 9, 0), dateTimeOf(next))
    }

    // ---------------------------------------------------------------------------------------------
    // RecurrenceCalculator: expandOccurrencesInRange
    // ---------------------------------------------------------------------------------------------

    @Test
    fun expand_nonRecurringItem_returnsSingleOccurrenceWhenOverlapping() {
        val start = millisAt(2025, 1, 10, 10, 0)
        val end = millisAt(2025, 1, 10, 11, 0)

        val overlap = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, null,
            millisAt(2025, 1, 10, 10, 30), millisAt(2025, 1, 10, 12, 0), zone
        )
        assertEquals(listOf(start to end), overlap)

        val touchingBoundary = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, null,
            end, millisAt(2025, 1, 10, 12, 0), zone
        )
        assertEquals(listOf(start to end), touchingBoundary)

        val outside = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, null,
            end + 1, millisAt(2025, 1, 10, 12, 0), zone
        )
        assertTrue(outside.isEmpty())

        val beforeEvent = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, null,
            millisAt(2025, 1, 9, 0, 0), start - 1, zone
        )
        assertTrue(beforeEvent.isEmpty())
    }

    @Test
    fun expand_multiDayEvent_marksOverlapWithRangeStart() {
        val start = millisAt(2025, 1, 1, 0, 0)
        val end = millisAt(2025, 1, 5, 0, 0)
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, null,
            millisAt(2025, 1, 3, 0, 0), millisAt(2025, 1, 4, 23, 59), zone
        )
        assertEquals(listOf(start to end), expanded)
    }

    @Test
    fun expand_dailyRecurrence_returnsOccurrencesInsideRange() {
        val start = millisAt(2025, 1, 1, 9, 0)
        val end = millisAt(2025, 1, 1, 10, 0)
        val rule = RecurrenceRule(RecurrenceFrequency.DAILY)
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 1, 3, 0, 0), millisAt(2025, 1, 5, 23, 59), zone
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 3),
                LocalDate.of(2025, 1, 4),
                LocalDate.of(2025, 1, 5)
            ),
            pairsToLocalDates(expanded)
        )
        for ((occurrenceStart, occurrenceEnd) in expanded) {
            assertEquals(ONE_HOUR_MILLIS, occurrenceEnd - occurrenceStart)
            assertEquals(9, dateTimeOf(occurrenceStart).hour)
        }
    }

    @Test
    fun expand_weekdaysRecurrence_skipsWeekendDays() {
        val start = millisAt(2025, 1, 3) // Friday
        val end = start + 60 * 60 * 1000L
        val rule = RecurrenceRule(RecurrenceFrequency.WEEKDAYS)
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 1, 3, 0, 0), millisAt(2025, 1, 10, 23, 59), zone
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 3),
                LocalDate.of(2025, 1, 6),
                LocalDate.of(2025, 1, 7),
                LocalDate.of(2025, 1, 8),
                LocalDate.of(2025, 1, 9),
                LocalDate.of(2025, 1, 10)
            ),
            pairsToLocalDates(expanded)
        )
    }

    @Test
    fun expand_weeklyRecurrence_handlesSelectedDaysAndInterval() {
        val start = millisAt(2025, 1, 6) // Monday
        val end = start + 2 * 60 * 60 * 1000L // 2-hour event
        val rule = RecurrenceRule(
            frequency = RecurrenceFrequency.WEEKLY,
            interval = 1,
            daysOfWeek = listOf(1, 3, 5)
        )
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 1, 6, 0, 0), millisAt(2025, 1, 20, 23, 59), zone
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 6),
                LocalDate.of(2025, 1, 8),
                LocalDate.of(2025, 1, 10),
                LocalDate.of(2025, 1, 13),
                LocalDate.of(2025, 1, 15),
                LocalDate.of(2025, 1, 17),
                LocalDate.of(2025, 1, 20)
            ),
            pairsToLocalDates(expanded)
        )
        assertTrue(expanded.all { it.second - it.first == 2 * 60 * 60 * 1000L })
    }

    @Test
    fun expand_monthlyRecurrence_clampsMonthEnd() {
        val start = millisAt(2025, 1, 31, 9, 0)
        val end = millisAt(2025, 1, 31, 10, 0)
        val rule = RecurrenceRule(RecurrenceFrequency.MONTHLY)
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 2, 1, 0, 0), millisAt(2025, 4, 1, 0, 0), zone
        )
        assertEquals(
            listOf(LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 28)),
            pairsToLocalDates(expanded)
        )
        assertEquals(LocalTime.of(9, 0), dateTimeOf(expanded[0].first).toLocalTime())
    }

    @Test
    fun expand_respectsRuleEndAtMillis() {
        val start = millisAt(2025, 1, 1)
        val end = start + 30 * 60 * 1000L
        val rule = RecurrenceRule(
            frequency = RecurrenceFrequency.DAILY,
            endAtMillis = millisAt(2025, 1, 3)
        )
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 1, 1, 0, 0), millisAt(2025, 1, 5, 23, 59), zone
        )
        assertEquals(
            listOf(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), LocalDate.of(2025, 1, 3)),
            pairsToLocalDates(expanded)
        )
    }

    @Test
    fun expand_lunarRecurrence_returnsOccurrencesInsideRange() {
        val start = millisAt(2025, 1, 29)
        val end = start + 60 * 60 * 1000L
        val rule = RecurrenceRule(
            frequency = RecurrenceFrequency.YEARLY,
            isLunar = true,
            lunarMonth = 1,
            lunarDay = 1
        )
        val expanded = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2026, 1, 1, 0, 0), millisAt(2027, 12, 31, 23, 59), zone
        )
        assertEquals(
            listOf(LocalDate.of(2026, 2, 17), LocalDate.of(2027, 2, 6)),
            pairsToLocalDates(expanded)
        )
        assertTrue(expanded.all { it.second - it.first == 60 * 60 * 1000L })
    }

    @Test
    fun expand_rangeBeforeStartOrInvertedRange_returnsEmpty() {
        val start = millisAt(2025, 6, 1)
        val end = start + 60 * 60 * 1000L
        val rule = RecurrenceRule(RecurrenceFrequency.DAILY)

        val beforeStart = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 5, 1), millisAt(2025, 5, 31, 23, 59), zone
        )
        assertTrue(beforeStart.isEmpty())

        val inverted = RecurrenceCalculator.expandOccurrencesInRange(
            start, end, rule,
            millisAt(2025, 6, 10), millisAt(2025, 6, 1), zone
        )
        assertTrue(inverted.isEmpty())
    }

    private companion object {
        const val ONE_HOUR_MILLIS: Long = 60 * 60 * 1000L
    }
}
