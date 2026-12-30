package com.creamini.core.lunar

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.floor

/**
 * A resolved Chinese lunar date together with its display metadata.
 *
 * @property lunarYear lunar year (e.g. 2025 for 乙巳年)
 * @property lunarMonth lunar month 1..12 (leap months keep the number of the month they repeat)
 * @property lunarDay lunar day 1..30
 * @property isLeapMonth true when this day belongs to a 闰月
 * @property ganZhiYear 干支纪年, e.g. "乙巳"
 * @property zodiac 生肖, e.g. "蛇"
 * @property lunarMonthName e.g. "正月", "六月", "闰六月", "冬月", "腊月"
 * @property lunarDayName e.g. "初一", "十五", "廿九", "三十"
 * @property solarTerm name of the solar term if this solar day is a 节气 day, otherwise null
 * @property festival festival name if this date is a traditional / solar festival, otherwise null
 * @property displayLabel label shown on a calendar cell, ordered by
 *   festival > solarTerm > lunarMonthName (lunar day 1) > lunarDayName
 */
data class LunarDate(
    val lunarYear: Int,
    val lunarMonth: Int,
    val lunarDay: Int,
    val isLeapMonth: Boolean,
    val ganZhiYear: String,
    val zodiac: String,
    val lunarMonthName: String,
    val lunarDayName: String,
    val solarTerm: String?,
    val festival: String?,
    val displayLabel: String
)

/**
 * Pure-JVM Chinese lunar calendar engine covering lunar years 1900..2100
 * (solar range 1900-01-31 .. 2101-01-28), including the 24 solar terms,
 * traditional festivals and Chinese gan-zhi / zodiac names.
 */
object LunarCalendarEngine {

    const val MIN_YEAR: Int = 1900
    const val MAX_YEAR: Int = 2100

    /**
     * Standard 201-entry Chinese lunar lookup table (1900..2100).
     *
     * Bit layout of each entry:
     *  - bits 0..3  : leap month number (0 = no leap month in that lunar year)
     *  - bit 16     : 1 when the leap month has 30 days, 0 when it has 29 days
     *  - bits 4..15 : normal month lengths, month 1 = bit 15 (0x8000) ... month 12 = bit 4 (0x10),
     *                 1 = 30 days (大月), 0 = 29 days (小月)
     *
     * Every entry was verified month-by-month against astronomical new-moon dates
     * (寿星天文历) for all 73 412 days of 1900-01-31..2101-01-28; the month-length bits of
     * 1933, 1978, 1996, 2057 and 2060 carry the verified corrections.
     */
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2, // 1900-1909
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977, // 1910-1919
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970, // 1920-1929
        0x06566, 0x0d4a0, 0x0ea50, 0x16a95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950, // 1930-1939
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557, // 1940-1949
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0, // 1950-1959
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0, // 1960-1969
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6, // 1970-1979
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570, // 1980-1989
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0, // 1990-1999
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5, // 2000-2009
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06aa0, 0x1a6c4, 0x0aae0, // 2050-2059
        0x092e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4, // 2060-2069
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0, // 2070-2079
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160, // 2080-2089
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252, // 2090-2099
        0x0d520 // 2100
    )

    private val HEAVENLY_STEMS = "甲乙丙丁戊己庚辛壬癸"
    private val EARTHLY_BRANCHES = "子丑寅卯辰巳午未申酉戌亥"
    private val ZODIAC_ANIMALS = arrayOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
    private val MONTH_NAMES = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")
    private val DAY_NAMES = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    )

    /** First supported solar date: 1900-01-31 = Lunar 1900-01-01. */
    val MIN_SUPPORTED_DATE: LocalDate = LocalDate.of(1900, 1, 31)

    private val YEAR_DAY_COUNTS: IntArray = IntArray(MAX_YEAR - MIN_YEAR + 1) { yearDays(MIN_YEAR + it) }

    private val YEAR_START_OFFSETS: IntArray = IntArray(MAX_YEAR - MIN_YEAR + 2).also { offsets ->
        for (index in YEAR_DAY_COUNTS.indices) {
            offsets[index + 1] = offsets[index] + YEAR_DAY_COUNTS[index]
        }
    }

    /** Last supported solar date: the last day of lunar year 2100 (2101-01-28). */
    val MAX_SUPPORTED_DATE: LocalDate = MIN_SUPPORTED_DATE.plusDays((YEAR_START_OFFSETS.last() - 1).toLong())

    // ---------------------------------------------------------------------------------------------
    // 24 Solar Terms (C-constant formula, verified against 寿星天文历 for every term of 1900..2100)
    // ---------------------------------------------------------------------------------------------

    private val SOLAR_TERM_NAMES = arrayOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
        "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑",
        "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    )

    /** 20th century (1900..1999) C constants for 小寒..冬至, indexed by [SOLAR_TERM_NAMES]. */
    private val SOLAR_TERM_C_20 = doubleArrayOf(
        6.11, 20.84, 4.6295, 19.4599, 6.3826, 21.4155, 5.59, 20.888,
        6.318, 21.86, 6.5, 22.2, 7.928, 23.65, 8.35, 23.95,
        8.44, 23.822, 9.098, 24.218, 8.218, 23.08, 7.9, 22.6
    )

    /** 21st century (2000..2100) C constants for 小寒..冬至, indexed by [SOLAR_TERM_NAMES]. */
    private val SOLAR_TERM_C_21 = doubleArrayOf(
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646, 4.81, 20.1,
        5.52, 21.04, 5.678, 21.37, 7.108, 22.83, 7.5, 23.13,
        7.646, 23.042, 8.318, 23.438, 7.438, 22.36, 7.18, 21.94
    )

    /**
     * Day offsets for the 32 year/term pairs where the linear C-constant formula deviates ±1 day
     * from the astronomical date. Key = year * 24 + termIndex.
     */
    private val SOLAR_TERM_CORRECTIONS: Map<Int, Int> = mapOf(
        1900 * 24 + 0 to -1, // 1900 小寒
        1900 * 24 + 1 to -1, // 1900 大寒
        1900 * 24 + 2 to -1, // 1900 立春
        1900 * 24 + 3 to -1, // 1900 雨水
        1902 * 24 + 10 to 1, // 1902 芒种
        1911 * 24 + 8 to 1, // 1911 立夏
        1914 * 24 + 2 to -1, // 1914 立春
        1914 * 24 + 23 to 1, // 1914 冬至
        1915 * 24 + 4 to -1, // 1915 惊蛰
        1922 * 24 + 13 to 1, // 1922 大暑
        1923 * 24 + 3 to -1, // 1923 雨水
        1925 * 24 + 12 to 1, // 1925 小暑
        1927 * 24 + 16 to 1, // 1927 白露
        1928 * 24 + 11 to 1, // 1928 夏至
        1942 * 24 + 17 to 1, // 1942 秋分
        1947 * 24 + 2 to -1, // 1947 立春
        1947 * 24 + 23 to 1, // 1947 冬至
        1948 * 24 + 4 to -1, // 1948 惊蛰
        1951 * 24 + 23 to 1, // 1951 冬至
        1978 * 24 + 21 to 1, // 1978 小雪
        1980 * 24 + 23 to 1, // 1980 冬至
        1982 * 24 + 0 to 1, // 1982 小寒
        1984 * 24 + 23 to 1, // 1984 冬至
        2002 * 24 + 14 to 1, // 2002 立秋
        2008 * 24 + 9 to 1, // 2008 小满
        2016 * 24 + 12 to 1, // 2016 小暑
        2019 * 24 + 0 to -1, // 2019 小寒
        2021 * 24 + 23 to -1, // 2021 冬至
        2026 * 24 + 3 to -1, // 2026 雨水
        2082 * 24 + 1 to 1, // 2082 大寒
        2089 * 24 + 19 to 1, // 2089 霜降
        2089 * 24 + 20 to 1 // 2089 立冬
    )

    // ---------------------------------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------------------------------

    /**
     * Converts a solar (Gregorian) date to its Chinese lunar date.
     *
     * @throws IllegalArgumentException when the date is outside 1900-01-31..2101-01-28
     *   or is not a valid calendar date
     */
    fun solarToLunar(year: Int, month: Int, day: Int): LunarDate =
        solarToLunar(LocalDate.of(year, month, day))

    /**
     * Converts a solar (Gregorian) date to its Chinese lunar date.
     *
     * @throws IllegalArgumentException when [date] is outside 1900-01-31..2101-01-28
     */
    fun solarToLunar(date: LocalDate): LunarDate {
        require(!date.isBefore(MIN_SUPPORTED_DATE) && !date.isAfter(MAX_SUPPORTED_DATE)) {
            "Date $date is outside the supported lunar range $MIN_SUPPORTED_DATE..$MAX_SUPPORTED_DATE"
        }

        var offset = ChronoUnit.DAYS.between(MIN_SUPPORTED_DATE, date).toInt()
        var lunarYear = MIN_YEAR
        while (lunarYear < MAX_YEAR && offset >= YEAR_DAY_COUNTS[lunarYear - MIN_YEAR]) {
            offset -= YEAR_DAY_COUNTS[lunarYear - MIN_YEAR]
            lunarYear++
        }

        val leapMonthOfYear = leapMonthOf(lunarYear)
        var lunarMonth = 1
        var isLeapMonth = false
        while (true) {
            val days = if (isLeapMonth) leapMonthDays(lunarYear) else monthDays(lunarYear, lunarMonth)
            if (offset < days) break
            offset -= days
            if (isLeapMonth) {
                isLeapMonth = false
                lunarMonth++
            } else if (lunarMonth == leapMonthOfYear) {
                isLeapMonth = true
            } else {
                lunarMonth++
            }
        }

        val lunarDay = offset + 1
        val monthName = lunarMonthName(lunarMonth, isLeapMonth)
        val dayName = lunarDayName(lunarDay)
        val solarTerm = getSolarTerm(date.year, date.monthValue, date.dayOfMonth)
        val festival = festivalOf(date, lunarYear, lunarMonth, lunarDay, isLeapMonth)
        val displayLabel = festival ?: solarTerm ?: if (lunarDay == 1) monthName else dayName

        return LunarDate(
            lunarYear = lunarYear,
            lunarMonth = lunarMonth,
            lunarDay = lunarDay,
            isLeapMonth = isLeapMonth,
            ganZhiYear = ganZhiYear(lunarYear),
            zodiac = zodiacOf(lunarYear),
            lunarMonthName = monthName,
            lunarDayName = dayName,
            solarTerm = solarTerm,
            festival = festival,
            displayLabel = displayLabel
        )
    }

    /**
     * Converts a Chinese lunar date back to the solar calendar.
     *
     * Fallbacks:
     *  - when [isLeapMonth] is true but [lunarYear] has no leap month numbered [lunarMonth],
     *    the regular (non-leap) month is used instead;
     *  - when [lunarDay] is 30 but the resolved month only has 29 days, day 29 is used.
     *
     * @return the solar date, or `null` when the year/month/day is invalid or outside 1900..2100
     */
    fun lunarToSolar(
        lunarYear: Int,
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean = false
    ): LocalDate? {
        if (lunarYear !in MIN_YEAR..MAX_YEAR) return null
        if (lunarMonth !in 1..12 || lunarDay !in 1..30) return null

        val leapMonthOfYear = leapMonthOf(lunarYear)
        val useLeapMonth = isLeapMonth && leapMonthOfYear == lunarMonth

        var offset = YEAR_START_OFFSETS[lunarYear - MIN_YEAR]
        for (month in 1 until lunarMonth) {
            offset += monthDays(lunarYear, month)
            if (leapMonthOfYear == month) offset += leapMonthDays(lunarYear)
        }
        if (useLeapMonth) {
            // Skip the regular month that precedes its leap sibling.
            offset += monthDays(lunarYear, lunarMonth)
        }

        val daysInMonth = if (useLeapMonth) leapMonthDays(lunarYear) else monthDays(lunarYear, lunarMonth)
        val resolvedDay = when {
            lunarDay <= daysInMonth -> lunarDay
            lunarDay == 30 && daysInMonth == 29 -> 29
            else -> return null
        }
        offset += resolvedDay - 1
        return MIN_SUPPORTED_DATE.plusDays(offset.toLong())
    }

    /**
     * Returns the name of the 24-solar-term that falls on the given solar date (China Standard Time),
     * or `null` when the date is not a solar-term day or the year is outside 1900..2100.
     */
    fun getSolarTerm(year: Int, month: Int, day: Int): String? {
        if (year !in MIN_YEAR..MAX_YEAR || month !in 1..12) return null
        if (day !in 1..YearMonth.of(year, month).lengthOfMonth()) return null
        val firstTermIndex = (month - 1) * 2
        if (solarTermDayOfMonth(year, firstTermIndex) == day) return SOLAR_TERM_NAMES[firstTermIndex]
        if (solarTermDayOfMonth(year, firstTermIndex + 1) == day) return SOLAR_TERM_NAMES[firstTermIndex + 1]
        return null
    }

    // ---------------------------------------------------------------------------------------------
    // Lunar table helpers
    // ---------------------------------------------------------------------------------------------

    private fun rawInfo(year: Int): Int = LUNAR_INFO[year - MIN_YEAR]

    private fun leapMonthOf(year: Int): Int = rawInfo(year) and 0xF

    private fun leapMonthDays(year: Int): Int {
        if (leapMonthOf(year) == 0) return 0
        return if (rawInfo(year) and 0x10000 != 0) 30 else 29
    }

    private fun monthDays(year: Int, month: Int): Int =
        if (rawInfo(year) and (0x10000 shr month) != 0) 30 else 29

    private fun yearDays(year: Int): Int {
        var sum = 348 // 12 months * 29 days
        val info = rawInfo(year)
        var bit = 0x8000
        while (bit > 0x8) {
            if (info and bit != 0) sum++
            bit = bit shr 1
        }
        return sum + leapMonthDays(year)
    }

    private fun solarTermDayOfMonth(year: Int, termIndex: Int): Int {
        val yearsSinceCenturyStart: Int
        val constant: Double
        if (year < 2000) {
            yearsSinceCenturyStart = year - 1900
            constant = SOLAR_TERM_C_20[termIndex]
        } else {
            yearsSinceCenturyStart = year - 2000
            constant = SOLAR_TERM_C_21[termIndex]
        }
        // Terms 0..3 (小寒/大寒/立春/雨水) fall before Feb 29, so the current leap day must not be
        // counted yet; terms 4..23 fall after it. 2100 is not a leap year at all.
        val leapDays = when {
            yearsSinceCenturyStart == 100 -> Math.floorDiv(yearsSinceCenturyStart - 1, 4)
            termIndex <= 3 -> Math.floorDiv(yearsSinceCenturyStart - 1, 4)
            else -> yearsSinceCenturyStart / 4
        }
        val day = floor(yearsSinceCenturyStart * 0.2422 + constant).toInt() - leapDays
        return day + (SOLAR_TERM_CORRECTIONS[year * 24 + termIndex] ?: 0)
    }

    // ---------------------------------------------------------------------------------------------
    // Names and festivals
    // ---------------------------------------------------------------------------------------------

    private fun ganZhiYear(lunarYear: Int): String {
        val stemIndex = Math.floorMod(lunarYear - 4, 10)
        val branchIndex = Math.floorMod(lunarYear - 4, 12)
        return "${HEAVENLY_STEMS[stemIndex]}${EARTHLY_BRANCHES[branchIndex]}"
    }

    private fun zodiacOf(lunarYear: Int): String = ZODIAC_ANIMALS[Math.floorMod(lunarYear - 4, 12)]

    private fun lunarMonthName(month: Int, isLeapMonth: Boolean): String {
        val base = "${MONTH_NAMES[month - 1]}月"
        return if (isLeapMonth) "闰$base" else base
    }

    private fun lunarDayName(lunarDay: Int): String = DAY_NAMES[lunarDay - 1]

    private fun festivalOf(
        date: LocalDate,
        lunarYear: Int,
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean
    ): String? {
        val lunarFestival = lunarFestivalOf(lunarYear, lunarMonth, lunarDay, isLeapMonth)
        val solarFestival = when {
            date.monthValue == 1 && date.dayOfMonth == 1 -> "元旦"
            date.monthValue == 5 && date.dayOfMonth == 1 -> "劳动节"
            date.monthValue == 10 && date.dayOfMonth == 1 -> "国庆节"
            else -> null
        }
        return when {
            lunarFestival != null && solarFestival != null -> "$solarFestival·$lunarFestival"
            lunarFestival != null -> lunarFestival
            else -> solarFestival
        }
    }

    private fun lunarFestivalOf(
        lunarYear: Int,
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean
    ): String? {
        // Festivals are only celebrated in the regular month, never in its leap repetition.
        if (isLeapMonth) return null
        return when {
            lunarMonth == 1 && lunarDay == 1 -> "春节"
            lunarMonth == 1 && lunarDay == 15 -> "元宵节"
            lunarMonth == 2 && lunarDay == 2 -> "龙抬头"
            lunarMonth == 5 && lunarDay == 5 -> "端午节"
            lunarMonth == 7 && lunarDay == 7 -> "七夕"
            lunarMonth == 7 && lunarDay == 15 -> "中元节"
            lunarMonth == 8 && lunarDay == 15 -> "中秋节"
            lunarMonth == 9 && lunarDay == 9 -> "重阳节"
            lunarMonth == 12 && lunarDay == 8 -> "腊八节"
            lunarMonth == 12 && lunarDay == monthDays(lunarYear, 12) -> "除夕"
            else -> null
        }
    }
}
