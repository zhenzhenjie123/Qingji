package com.example.qingji.data

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Daily totals for a month calendar. The keys are sorted so callers can
 * display a stable overview without sorting the raw entries again.
 */
fun ledgerTotalsByDay(entries: List<LedgerRecord>): Map<LocalDate, MonthSummary> =
    entries.groupBy { it.date }.toSortedMap().mapValues { (_, dayEntries) -> summarize(dayEntries) }

/** Monthly totals (keys 1..12) for the year calendar. */
fun ledgerTotalsByMonth(entries: List<LedgerRecord>): Map<Int, MonthSummary> =
    entries.groupBy { it.date.monthValue }.toSortedMap().mapValues { (_, monthEntries) -> summarize(monthEntries) }

/**
 * All dates needed for a Monday-first month grid, including the tail of the
 * previous month and the start of the next one. Always returns complete weeks.
 */
fun calendarDays(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1)
    val leadingDays = first.dayOfWeek.value - 1
    val start = first.minusDays(leadingDays.toLong())
    val cellCount = (leadingDays + month.lengthOfMonth() + 6) / 7 * 7
    return List(cellCount) { start.plusDays(it.toLong()) }
}

/**
 * Compact signed yuan text for the dense calendar cells, e.g. +328.5,
 * -52,830, +12.35万. Large totals switch to 万/亿 so they still fit.
 */
fun formatCalendarFen(balanceFen: Long): String {
    if (balanceFen == 0L) return "0"
    val sign = if (balanceFen > 0L) "+" else "-"
    val absolute = if (balanceFen < 0L) -balanceFen else balanceFen
    val body = when {
        absolute >= 10_000_000_000L -> "${trimTrailingZeros(absolute / 10_000_000_000.0)}亿"
        absolute >= 10_000_000L -> "${trimTrailingZeros(absolute / 1_000_000.0)}万"
        absolute >= 10_000L -> String.format(Locale.US, "%,d", (absolute + 50L) / 100L)
        else -> trimTrailingZeros(absolute / 100.0)
    }
    return sign + body
}

private fun trimTrailingZeros(value: Double): String =
    String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
