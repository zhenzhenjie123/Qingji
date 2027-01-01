package com.example.qingji.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

const val WEIGHT_TREND_DEFAULT_DAYS = 7
const val WEIGHT_TREND_LONG_SPAN_DAYS = 180

enum class WeightTrendRange(val days: Int?, val label: String) {
    SEVEN_DAYS(7, "近 7 天"),
    ONE_MONTH(30, "近一个月"),
    ALL(null, "全部")
}

enum class WeightPointRole {
    HIGHEST,
    LOWEST,
    LATEST
}

data class WeightPointAnnotation(
    val pointIndex: Int,
    val grams: Long,
    val roles: List<WeightPointRole>
)

/**
 * The data shown by the weight trend card: a trailing calendar-day window and
 * a rounded weight axis whose ticks are expressed in grams.
 */
data class WeightTrend(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val periodDays: Int,
    val points: List<WeightRecord>,
    val axisMinGrams: Long,
    val axisMaxGrams: Long,
    val axisStepGrams: Long,
    val axisTicks: List<Long>
)

data class WeightTrendDateTick(
    val date: LocalDate,
    val fraction: Float
)

fun buildWeightTrend(
    weights: List<WeightRecord>,
    today: LocalDate,
    range: WeightTrendRange = WeightTrendRange.SEVEN_DAYS
): WeightTrend {
    val days = range.days
    if (days != null) return buildWeightTrend(weights, today, days)

    val start = weights.minOfOrNull { it.date } ?: today
    val end = weights.maxOfOrNull { it.date } ?: today
    val periodDays = (ChronoUnit.DAYS.between(start, end) + 1L).coerceAtLeast(1L).toInt()
    return buildWeightTrendForWindow(weights, today, start, end, periodDays)
}

fun buildWeightTrend(
    weights: List<WeightRecord>,
    today: LocalDate,
    days: Int
): WeightTrend {
    require(days >= 1) { "days must be positive" }
    val start = today.minusDays((days - 1).toLong())
    return buildWeightTrendForWindow(weights, today, start, today, days)
}

private fun buildWeightTrendForWindow(
    weights: List<WeightRecord>,
    today: LocalDate,
    start: LocalDate,
    end: LocalDate,
    periodDays: Int
): WeightTrend {
    val points = weights
        .filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
        .sortedWith(compareBy<WeightRecord> { it.date }.thenBy { it.minuteOfDay }.thenBy { it.id })

    if (points.isEmpty()) {
        return WeightTrend(
            startDate = start,
            endDate = end,
            periodDays = periodDays,
            points = emptyList(),
            axisMinGrams = 0L,
            axisMaxGrams = 0L,
            axisStepGrams = 0L,
            axisTicks = emptyList()
        )
    }

    val observedMin = points.minOf { it.grams }
    val observedMax = points.maxOf { it.grams }
    // A flat line still needs a readable vertical scale around its value.
    val rawMin = if (observedMin == observedMax) observedMin - 500L else observedMin
    val rawMax = if (observedMin == observedMax) observedMax + 500L else observedMax
    val step = niceStepGrams((rawMax - rawMin).toDouble())
    val axisMin = Math.floorDiv(rawMin, step) * step
    val axisMax = ((rawMax + step - 1L) / step) * step
    val ticks = buildList {
        var value = axisMin
        while (value <= axisMax) {
            add(value)
            value += step
        }
    }
    return WeightTrend(
        startDate = start,
        endDate = end,
        periodDays = periodDays,
        points = points,
        axisMinGrams = axisMin,
        axisMaxGrams = axisMax,
        axisStepGrams = step,
        axisTicks = ticks
    )
}

/**
 * Exactly one label target per meaningful reading: the latest reading, the most
 * recent occurrence of the maximum, and the most recent occurrence of the
 * minimum. Roles that land on the same reading are combined so the chart never
 * draws stacked, identical callouts.
 */
fun buildWeightTrendAnnotations(points: List<WeightRecord>): List<WeightPointAnnotation> {
    if (points.isEmpty()) return emptyList()
    val maximum = points.maxOf { it.grams }
    val minimum = points.minOf { it.grams }
    val highestIndex = points.indices.last { points[it].grams == maximum }
    val lowestIndex = points.indices.last { points[it].grams == minimum }
    val latestIndex = points.lastIndex

    val rolesByIndex = linkedMapOf<Int, MutableList<WeightPointRole>>()
    fun addRole(index: Int, role: WeightPointRole) {
        rolesByIndex.getOrPut(index) { mutableListOf() }.add(role)
    }
    addRole(highestIndex, WeightPointRole.HIGHEST)
    addRole(lowestIndex, WeightPointRole.LOWEST)
    addRole(latestIndex, WeightPointRole.LATEST)

    return rolesByIndex
        .toSortedMap()
        .map { (index, roles) ->
            WeightPointAnnotation(pointIndex = index, grams = points[index].grams, roles = roles.toList())
        }
}

/**
 * X-axis candidates for the selected window. Short windows keep a midpoint so
 * the shape of the timeline is easy to read; long windows show only the two
 * endpoints so full dates have room to breathe and never turn into a dense row.
 */
fun weightTrendDateTicks(trend: WeightTrend): List<WeightTrendDateTick> {
    if (trend.startDate == trend.endDate) {
        return listOf(WeightTrendDateTick(trend.startDate, 0.5f))
    }
    val start = WeightTrendDateTick(trend.startDate, 0f)
    val end = WeightTrendDateTick(trend.endDate, 1f)
    if (trend.periodDays > WEIGHT_TREND_LONG_SPAN_DAYS) return listOf(start, end)
    val middle = trend.startDate.plusDays((trend.periodDays - 1) / 2L)
    return buildList {
        add(start)
        if (middle != trend.startDate && middle != trend.endDate) {
            add(WeightTrendDateTick(middle, 0.5f))
        }
        add(end)
    }
}

fun formatWeightTrendAxisDate(date: LocalDate): String =
    "${date.year}.${date.monthValue}.${date.dayOfMonth}"

private fun niceStepGrams(spanGrams: Double): Long {
    val roughStep = (spanGrams / 3.0).coerceAtLeast(10.0)
    var magnitude = 1L
    while (magnitude * 10L <= roughStep) magnitude *= 10L
    for (factor in longArrayOf(1L, 2L, 5L, 10L)) {
        val candidate = factor * magnitude
        if (candidate.toDouble() >= roughStep) return candidate
    }
    return 10L * magnitude
}

private fun tickDecimals(stepGrams: Long): Int = when {
    stepGrams % 1000L == 0L -> 0
    stepGrams % 100L == 0L -> 1
    else -> 2
}

fun formatWeightTick(grams: Long, stepGrams: Long): String {
    val decimals = tickDecimals(stepGrams)
    val sign = if (grams < 0L) "-" else ""
    val absolute = if (grams < 0L) -grams else grams
    val whole = absolute / 1000L
    if (decimals == 0) return "$sign$whole"
    val fraction = (absolute % 1000L).toString().padStart(3, '0').take(decimals)
    return "$sign$whole.$fraction"
}
