package com.example.qingji.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

const val MAX_AMOUNT_FEN = 999_999_999L
const val MIN_WEIGHT_GRAMS = 20_000L
const val MAX_WEIGHT_GRAMS = 300_000L
const val MIN_HEIGHT_CM = 100
const val MAX_HEIGHT_CM = 250
const val MAX_NOTE_LENGTH = 100
const val MAX_CATEGORY_NAME_LENGTH = 16
const val CATEGORY_COLOR_COUNT = 10
const val MIN_DATE_TEXT = "2000-01-01"
val MIN_DATE: LocalDate = LocalDate.of(2000, 1, 1)

sealed interface FieldResult<out T> {
    data class Valid<T>(val value: T) : FieldResult<T>
    data class Invalid(val message: String) : FieldResult<Nothing>
}

class AppValidationException(message: String) : Exception(message)

private val MONEY_PATTERN = Regex("^\\d{1,7}(\\.\\d{1,2})?$")
private val WEIGHT_PATTERN = Regex("^\\d{1,3}(\\.\\d{1,2})?$")
private val HEIGHT_PATTERN = Regex("^\\d{3}$")

fun parseAmountFen(raw: String): FieldResult<Long> {
    val input = raw.trim()
    if (input.isEmpty()) return FieldResult.Invalid("请输入金额")
    if (!MONEY_PATTERN.matches(input)) {
        return FieldResult.Invalid("请输入正确的金额，最多两位小数")
    }
    val fen = BigDecimal(input).movePointRight(2).longValueExact()
    if (fen <= 0L) return FieldResult.Invalid("金额必须大于 0")
    if (fen > MAX_AMOUNT_FEN) return FieldResult.Invalid("金额不能超过 9,999,999.99 元")
    return FieldResult.Valid(fen)
}

fun parseWeightGrams(raw: String, fieldName: String = "体重"): FieldResult<Long> {
    val input = raw.trim()
    if (input.isEmpty()) return FieldResult.Invalid("请输入$fieldName")
    if (!WEIGHT_PATTERN.matches(input)) {
        return FieldResult.Invalid("请输入正确的$fieldName，最多两位小数")
    }
    val grams = BigDecimal(input).movePointRight(3).longValueExact()
    if (grams < MIN_WEIGHT_GRAMS || grams > MAX_WEIGHT_GRAMS) {
        return FieldResult.Invalid("${fieldName}需在 20–300 kg 之间")
    }
    return FieldResult.Valid(grams)
}

fun parseHeightCm(raw: String): FieldResult<Int> {
    val input = raw.trim()
    if (input.isEmpty()) return FieldResult.Invalid("请输入身高")
    if (!HEIGHT_PATTERN.matches(input)) {
        return FieldResult.Invalid("身高请输入 100–250 的整数厘米")
    }
    val value = input.toIntOrNull() ?: return FieldResult.Invalid("身高请输入 100–250 的整数厘米")
    if (value < MIN_HEIGHT_CM || value > MAX_HEIGHT_CM) {
        return FieldResult.Invalid("身高请输入 100–250 的整数厘米")
    }
    return FieldResult.Valid(value)
}

fun validateNote(raw: String): String? {
    val note = raw.trim()
    return if (note.length > MAX_NOTE_LENGTH) "备注最多 $MAX_NOTE_LENGTH 字" else null
}

fun validateCategoryName(raw: String): String? {
    val name = raw.trim()
    return when {
        name.isEmpty() -> "请输入分类名称"
        name.length > MAX_CATEGORY_NAME_LENGTH -> "分类名称最多 $MAX_CATEGORY_NAME_LENGTH 字"
        else -> null
    }
}

fun validateWeightFields(grams: Long, date: LocalDate, minuteOfDay: Int, now: LocalDateTime = LocalDateTime.now()): String? {
    if (grams < MIN_WEIGHT_GRAMS || grams > MAX_WEIGHT_GRAMS) return "体重需在 20–300 kg 之间"
    if (minuteOfDay !in 0..1439) return "时间无效"
    if (date < MIN_DATE) return "不能早于 2000 年 1 月 1 日"
    val today = now.toLocalDate()
    if (date > today) return "不能记录未来日期"
    if (date == today && minuteOfDay > now.hour * 60 + now.minute) return "时间不能晚于当前时间"
    return null
}

fun validateEntryFields(amountFen: Long, date: LocalDate, today: LocalDate = LocalDate.now()): String? {
    if (amountFen <= 0L) return "金额必须大于 0"
    if (amountFen > MAX_AMOUNT_FEN) return "金额不能超过 9,999,999.99 元"
    if (date < MIN_DATE) return "不能早于 2000 年 1 月 1 日"
    if (date > today) return "不能记录未来日期"
    return null
}

fun formatFen(fen: Long): String {
    val negative = fen < 0
    val absolute = if (negative) -fen else fen
    val whole = absolute / 100L
    val fraction = absolute % 100L
    val grouped = whole.toString().reversed().chunked(3).joinToString(",").reversed()
    val body = "¥$grouped.${fraction.toString().padStart(2, '0')}"
    return if (negative) "-$body" else body
}

fun formatSignedFen(type: EntryType, amountFen: Long): String {
    val absolute = if (amountFen < 0) -amountFen else amountFen
    val prefix = if (type == EntryType.INCOME) "+" else "-"
    return prefix + formatFen(absolute)
}

fun formatWeight(grams: Long): String {
    val negative = grams < 0
    val absolute = if (negative) -grams else grams
    val whole = absolute / 1000L
    val milli = (absolute % 1000L).toString().padStart(3, '0')
    val fraction = milli.take(2).trimEnd('0')
    return (if (negative) "-" else "") + whole + if (fraction.isNotEmpty()) ".$fraction" else ""
}

fun formatWeightDelta(deltaGrams: Long): String {
    return when {
        deltaGrams == 0L -> "与上次持平"
        deltaGrams > 0L -> "+${formatWeight(deltaGrams)} kg"
        else -> "-${formatWeight(-deltaGrams)} kg"
    }
}

enum class WeightChangeDirection {
    INCREASE,
    DECREASE,
    UNCHANGED
}

fun weightChangeDirection(deltaGrams: Long): WeightChangeDirection = when {
    deltaGrams > 0L -> WeightChangeDirection.INCREASE
    deltaGrams < 0L -> WeightChangeDirection.DECREASE
    else -> WeightChangeDirection.UNCHANGED
}

fun goalStatus(targetGrams: Long?, latestGrams: Long?): String? {
    if (targetGrams == null) return null
    if (latestGrams == null) return "目标 ${formatWeight(targetGrams)} kg"
    val difference = latestGrams - targetGrams
    return when {
        difference > 0L -> "还需减重 ${formatWeight(difference)} kg"
        difference < 0L -> "还需增重 ${formatWeight(-difference)} kg"
        else -> "已达成目标"
    }
}

fun bmiText(weightGrams: Long?, heightCm: Int?): String? {
    if (weightGrams == null || heightCm == null) return null
    val kg = weightGrams / 1000.0
    val meters = heightCm / 100.0
    val bmi = kg / (meters * meters)
    return BigDecimal.valueOf(bmi).setScale(1, RoundingMode.HALF_UP).toPlainString()
}

fun summarize(entries: List<LedgerRecord>): MonthSummary {
    var expense = 0L
    var income = 0L
    for (entry in entries) {
        if (entry.type == EntryType.EXPENSE) expense += entry.amountFen else income += entry.amountFen
    }
    return MonthSummary(expense, income)
}

fun categoryBreakdown(entries: List<LedgerRecord>, type: EntryType): List<CategoryShare> {
    val totals = LinkedHashMap<Long, Long>()
    val metadata = HashMap<Long, Pair<String, Int>>()
    for (entry in entries) {
        if (entry.type != type) continue
        totals[entry.categoryId] = (totals[entry.categoryId] ?: 0L) + entry.amountFen
        metadata[entry.categoryId] = entry.categoryName to entry.categoryColorIndex
    }
    val total = totals.values.sum().takeIf { it > 0L } ?: return emptyList()
    return totals.map { (id, amount) ->
        val (name, color) = metadata.getValue(id)
        CategoryShare(id, name, color, amount, amount.toDouble() / total.toDouble())
    }.sortedWith(compareByDescending<CategoryShare> { it.amountFen }.thenBy { it.name })
}

private fun weekday(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)

fun formatDateLong(date: LocalDate): String = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

fun formatDateShort(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

fun formatDayTitle(date: LocalDate, today: LocalDate): String {
    val base = "${date.monthValue}月${date.dayOfMonth}日 ${weekday(date)}"
    val withYear = if (date.year != today.year) "${date.year}年$base" else base
    return when (date) {
        today -> "今天 · $base"
        today.minusDays(1) -> "昨天 · $base"
        else -> withYear
    }
}

fun formatTime(minuteOfDay: Int): String =
    "%02d:%02d".format(Locale.US, minuteOfDay / 60, minuteOfDay % 60)

fun formatMonth(month: YearMonth): String = "${month.year}年${month.monthValue}月"

fun formatMonthShort(month: YearMonth): String = "${month.monthValue}月"

fun formatDateTime(date: LocalDate, minuteOfDay: Int): String =
    "${formatDateLong(date)} ${formatTime(minuteOfDay)}"

fun dayOfWeekShort(date: LocalDate): DayOfWeek = date.dayOfWeek
