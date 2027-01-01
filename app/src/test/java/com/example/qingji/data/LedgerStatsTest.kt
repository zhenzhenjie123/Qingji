package com.example.qingji.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class LedgerStatsTest {
    private fun entry(
        id: Long,
        type: EntryType,
        amountFen: Long,
        date: LocalDate,
        categoryId: Long = if (type == EntryType.EXPENSE) 1L else 11L
    ) = LedgerRecord(
        id = id,
        type = type,
        amountFen = amountFen,
        categoryId = categoryId,
        categoryName = if (type == EntryType.EXPENSE) "餐饮" else "工资",
        categoryColorIndex = 0,
        note = "",
        date = date,
        createdAt = id,
        updatedAt = id
    )

    @Test
    fun dailyTotalsSeparateIncomeAndExpenseForTheSelectedYear() {
        val jan1 = LocalDate.of(2027, 1, 1)
        val jan15 = LocalDate.of(2027, 1, 15)
        val totals = ledgerTotalsByDay(
            listOf(
                entry(1, EntryType.EXPENSE, 3_550L, jan1),
                entry(2, EntryType.INCOME, 100_000L, jan1),
                entry(3, EntryType.EXPENSE, 2_000L, jan15),
                entry(4, EntryType.INCOME, 500L, jan15)
            )
        )

        assertEquals(listOf(jan1, jan15), totals.keys.toList())
        assertEquals(3_550L, totals.getValue(jan1).expenseFen)
        assertEquals(100_000L, totals.getValue(jan1).incomeFen)
        assertEquals(96_450L, totals.getValue(jan1).balanceFen)
        assertEquals(-1_500L, totals.getValue(jan15).balanceFen)
    }

    @Test
    fun monthlyTotalsGroupEveryMonthOfTheYear() {
        val totals = ledgerTotalsByMonth(
            listOf(
                entry(1, EntryType.EXPENSE, 3_550L, LocalDate.of(2027, 1, 1)),
                entry(2, EntryType.INCOME, 800_000L, LocalDate.of(2027, 1, 8)),
                entry(3, EntryType.EXPENSE, 12_000L, LocalDate.of(2027, 3, 2)),
                entry(4, EntryType.INCOME, 50_000L, LocalDate.of(2027, 12, 31))
            )
        )

        assertEquals(listOf(1, 3, 12), totals.keys.toList())
        assertEquals(796_450L, totals.getValue(1).balanceFen)
        assertEquals(-12_000L, totals.getValue(3).balanceFen)
        assertEquals(50_000L, totals.getValue(12).balanceFen)
        assertEquals(834_450L, totals.values.sumOf { it.balanceFen })
    }

    @Test
    fun calendarGridUsesCompleteMondayFirstWeeks() {
        val january = calendarDays(YearMonth.of(2027, 1))
        assertEquals(35, january.size)
        assertEquals(DayOfWeek.MONDAY, january.first().dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 28), january.first())
        assertEquals(LocalDate.of(2027, 1, 31), january.last())
        january.zipWithNext().forEach { (a, b) -> assertEquals(a.plusDays(1), b) }

        val february = calendarDays(YearMonth.of(2027, 2))
        assertEquals(28, february.size)
        assertEquals(LocalDate.of(2027, 2, 1), february.first())
        assertEquals(LocalDate.of(2027, 2, 28), february.last())

        val august = calendarDays(YearMonth.of(2026, 8))
        assertEquals(42, august.size)
        assertEquals(LocalDate.of(2026, 7, 27), august.first())
        assertEquals(LocalDate.of(2026, 9, 6), august.last())
        assertEquals(DayOfWeek.SUNDAY, august.last().dayOfWeek)
    }

    @Test
    fun calendarAmountsUseSignsGroupingAndCompactLargeUnits() {
        assertEquals("0", formatCalendarFen(0))
        assertEquals("+35.5", formatCalendarFen(3_550L))
        assertEquals("-0.05", formatCalendarFen(-5L))
        assertEquals("+99.99", formatCalendarFen(9_999L))
        assertEquals("+100", formatCalendarFen(10_000L))
        assertEquals("+52,830", formatCalendarFen(5_283_000L))
        assertEquals("-40,000", formatCalendarFen(-4_000_000L))
        assertEquals("+10万", formatCalendarFen(10_000_000L))
        assertEquals("-12.35万", formatCalendarFen(-12_345_650L))
        assertEquals("-12.35万", formatCalendarFen(-12_350_000L))
        assertEquals("+100万", formatCalendarFen(100_000_000L))
        assertEquals("+1亿", formatCalendarFen(10_000_000_000L))
        assertEquals("+1.23亿", formatCalendarFen(12_300_000_000L))
    }
}
