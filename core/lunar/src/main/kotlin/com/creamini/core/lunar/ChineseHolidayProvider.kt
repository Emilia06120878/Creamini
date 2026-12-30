package com.creamini.core.lunar

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.LocalDate

/** Badge shown on a calendar day cell. */
enum class HolidayBadgeType {
    NONE,
    HOLIDAY,
    WORKDAY
}

/**
 * Holiday / adjusted-workday information for one solar day.
 *
 * @property badge [HolidayBadgeType.HOLIDAY] for 休, [HolidayBadgeType.WORKDAY] for 班,
 *   [HolidayBadgeType.NONE] for ordinary days
 * @property name festival name (e.g. "春节"); for adjusted workdays the festival it belongs to
 *   (e.g. "春节调休"); empty for ordinary days
 */
data class HolidayInfo(
    val badge: HolidayBadgeType = HolidayBadgeType.NONE,
    val name: String = ""
)

/**
 * Built-in Chinese statutory holiday (休) and adjusted workday (班) data for 2025, 2026 and 2027,
 * sourced from the official 国务院办公厅 notices:
 *  - 2025: 国办发明电〔2024〕12号
 *  - 2026: 国办发明电〔2025〕7号
 *  - 2027: 国办发明电〔2026〕10号
 *
 * Callers may supply a custom JSON override of the shape
 * `{"2028-01-01":{"badge":"HOLIDAY","name":"元旦"}}`. Malformed JSON, unknown badge values and
 * invalid date keys are ignored entry-by-entry and never throw.
 */
object ChineseHolidayProvider {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var customCache: Pair<String, Map<LocalDate, HolidayInfo>>? = null

    /**
     * Returns the holiday / workday badge for [date].
     *
     * A valid entry for [date] inside [customJson] takes precedence over the built-in data
     * (including overriding a built-in holiday to `WORKDAY` or `NONE`).
     */
    fun getHolidayInfo(date: LocalDate, customJson: String? = null): HolidayInfo {
        if (!customJson.isNullOrBlank()) {
            parseCustomOverrides(customJson)[date]?.let { return it }
        }
        return BUILT_IN[date] ?: HolidayInfo()
    }

    private fun parseCustomOverrides(customJson: String): Map<LocalDate, HolidayInfo> {
        customCache?.let { (cachedJson, cachedOverrides) ->
            if (cachedJson == customJson) return cachedOverrides
        }
        val overrides = runCatching { parseCustomJson(customJson) }
            .getOrDefault(emptyMap<LocalDate, HolidayInfo>())
        customCache = customJson to overrides
        return overrides
    }

    private fun parseCustomJson(customJson: String): Map<LocalDate, HolidayInfo> {
        val root = json.parseToJsonElement(customJson) as? JsonObject ?: return emptyMap()
        val overrides = mutableMapOf<LocalDate, HolidayInfo>()
        for ((dateKey, rawEntry) in root) {
            val date = runCatching { LocalDate.parse(dateKey.trim()) }.getOrNull() ?: continue
            val entry = rawEntry as? JsonObject ?: continue
            val badgeText = (entry["badge"] as? JsonPrimitive)?.contentOrNull?.trim() ?: continue
            val badge = HolidayBadgeType.entries.firstOrNull { it.name.equals(badgeText, ignoreCase = true) }
                ?: continue
            val name = (entry["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            overrides[date] = HolidayInfo(badge = badge, name = name)
        }
        return overrides
    }

    private val BUILT_IN: Map<LocalDate, HolidayInfo> = buildMap {
        fun holiday(start: String, end: String, name: String) {
            var cursor = LocalDate.parse(start)
            val last = LocalDate.parse(end)
            while (!cursor.isAfter(last)) {
                put(cursor, HolidayInfo(HolidayBadgeType.HOLIDAY, name))
                cursor = cursor.plusDays(1)
            }
        }

        fun workday(date: String, name: String) {
            put(LocalDate.parse(date), HolidayInfo(HolidayBadgeType.WORKDAY, name))
        }

        // ---- 2025 (国办发明电〔2024〕12号) ----
        holiday("2025-01-01", "2025-01-01", "元旦")
        holiday("2025-01-28", "2025-02-04", "春节")
        workday("2025-01-26", "春节调休")
        workday("2025-02-08", "春节调休")
        holiday("2025-04-04", "2025-04-06", "清明节")
        holiday("2025-05-01", "2025-05-05", "劳动节")
        workday("2025-04-27", "劳动节调休")
        holiday("2025-05-31", "2025-06-02", "端午节")
        holiday("2025-10-01", "2025-10-08", "国庆节") // 国庆节、中秋节合并放假 8 天
        workday("2025-09-28", "国庆节调休")
        workday("2025-10-11", "国庆节调休")

        // ---- 2026 (国办发明电〔2025〕7号) ----
        holiday("2026-01-01", "2026-01-03", "元旦")
        workday("2026-01-04", "元旦调休")
        holiday("2026-02-15", "2026-02-23", "春节")
        workday("2026-02-14", "春节调休")
        workday("2026-02-28", "春节调休")
        holiday("2026-04-04", "2026-04-06", "清明节")
        holiday("2026-05-01", "2026-05-05", "劳动节")
        workday("2026-05-09", "劳动节调休")
        holiday("2026-06-19", "2026-06-21", "端午节")
        holiday("2026-09-25", "2026-09-27", "中秋节")
        holiday("2026-10-01", "2026-10-07", "国庆节")
        workday("2026-09-20", "国庆节调休")
        workday("2026-10-10", "国庆节调休")

        // ---- 2027 (国办发明电〔2026〕10号) ----
        holiday("2027-01-01", "2027-01-03", "元旦")
        holiday("2027-02-05", "2027-02-13", "春节")
        workday("2027-01-31", "春节调休")
        workday("2027-02-14", "春节调休")
        holiday("2027-04-03", "2027-04-05", "清明节")
        holiday("2027-05-01", "2027-05-05", "劳动节")
        workday("2027-05-08", "劳动节调休")
        holiday("2027-06-09", "2027-06-09", "端午节")
        holiday("2027-09-15", "2027-09-15", "中秋节")
        holiday("2027-10-01", "2027-10-07", "国庆节")
        workday("2027-09-26", "国庆节调休")
        workday("2027-10-09", "国庆节调休")
    }
}
