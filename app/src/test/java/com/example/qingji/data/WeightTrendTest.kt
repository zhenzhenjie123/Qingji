package com.example.qingji.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeightTrendTest {
    @Test
    fun defaultWindowKeepsTheLastSevenCalendarDaysInChronologicalOrder() {
        val today = LocalDate.of(2027, 1, 7)
        val weights = listOf(
            weight(1, LocalDate.of(2026, 12, 31), 69_000L),
            weight(2, today, 68_200L, minute = 600),
            weight(3, LocalDate.of(2027, 1, 1), 68_400L),
            weight(4, LocalDate.of(2027, 1, 4), 68_900L),
            weight(5, LocalDate.of(2027, 1, 8), 67_900L)
        )

        val trend = buildWeightTrend(weights, today)

        assertEquals(7, trend.periodDays)
        assertEquals(LocalDate.of(2027, 1, 1), trend.startDate)
        assertEquals(today, trend.endDate)
        assertEquals(listOf(3L, 4L, 2L), trend.points.map { it.id })
    }

    @Test
    fun singleReadingGetsANiceAxisWithHalfKilogramTicks() {
        val trend = buildWeightTrend(
            weights = listOf(weight(1, LocalDate.of(2027, 1, 7), 68_400L)),
            today = LocalDate.of(2027, 1, 7)
        )

        assertEquals(500L, trend.axisStepGrams)
        assertEquals(67_500L, trend.axisMinGrams)
        assertEquals(69_000L, trend.axisMaxGrams)
        assertEquals(listOf(67_500L, 68_000L, 68_500L, 69_000L), trend.axisTicks)
        assertEquals(
            listOf("67.5", "68.0", "68.5", "69.0"),
            trend.axisTicks.map { formatWeightTick(it, trend.axisStepGrams) }
        )
    }

    @Test
    fun widerRangeGetsWholeKilogramTicksAndCoversEveryReading() {
        val today = LocalDate.of(2027, 1, 7)
        val weights = listOf(
            weight(1, today, 70_200L),
            weight(2, today.minusDays(3), 68_400L)
        )

        val trend = buildWeightTrend(weights, today)

        assertEquals(1_000L, trend.axisStepGrams)
        assertEquals(68_000L, trend.axisMinGrams)
        assertEquals(71_000L, trend.axisMaxGrams)
        assertEquals(listOf(68_000L, 69_000L, 70_000L, 71_000L), trend.axisTicks)
        assertEquals(
            listOf("68", "69", "70", "71"),
            trend.axisTicks.map { formatWeightTick(it, trend.axisStepGrams) }
        )
        assertTrue(trend.axisMinGrams <= trend.points.minOf { it.grams })
        assertTrue(trend.axisMaxGrams >= trend.points.maxOf { it.grams })
        assertTrue(trend.axisTicks.zipWithNext().all { (left, right) -> right - left == trend.axisStepGrams })
    }

    @Test
    fun flatRepeatReadingsStillGetAnAxisAndEmptyWeekHasNoTicks() {
        val today = LocalDate.of(2027, 1, 7)
        val flat = buildWeightTrend(
            weights = listOf(
                weight(1, today, 68_400L, minute = 60),
                weight(2, today.minusDays(2), 68_400L, minute = 120)
            ),
            today = today
        )
        assertEquals(500L, flat.axisStepGrams)
        assertEquals(4, flat.axisTicks.size)
        assertTrue(flat.points.all { it.grams in flat.axisMinGrams..flat.axisMaxGrams })

        val empty = buildWeightTrend(
            weights = listOf(weight(3, today.minusDays(7), 68_400L)),
            today = today
        )
        assertFalse(empty.points.any())
        assertTrue(empty.axisTicks.isEmpty())
        assertEquals(LocalDate.of(2027, 1, 1), empty.startDate)
    }

    @Test
    fun thirtyDayRangeUsesTrailingCalendarDaysAndAllRangeKeepsEveryRecord() {
        val today = LocalDate.of(2027, 1, 31)
        val weights = listOf(
            weight(1, LocalDate.of(2026, 12, 31), 70_000L),
            weight(2, LocalDate.of(2027, 1, 1), 69_500L),
            weight(3, LocalDate.of(2027, 1, 2), 69_000L),
            weight(4, today, 68_000L)
        )

        val month = buildWeightTrend(weights, today, WeightTrendRange.ONE_MONTH)
        assertEquals(30, month.periodDays)
        assertEquals(LocalDate.of(2027, 1, 2), month.startDate)
        assertEquals(today, month.endDate)
        assertEquals(listOf(3L, 4L), month.points.map { it.id })

        val all = buildWeightTrend(weights, today, WeightTrendRange.ALL)
        assertEquals(32, all.periodDays)
        assertEquals(LocalDate.of(2026, 12, 31), all.startDate)
        assertEquals(today, all.endDate)
        assertEquals(listOf(1L, 2L, 3L, 4L), all.points.map { it.id })
    }

    @Test
    fun allRangeOnOneDaySpansJustThatDayAndEmptyRangeIsSafe() {
        val today = LocalDate.of(2027, 1, 7)
        val oneDay = buildWeightTrend(
            listOf(
                weight(1, today, 68_400L, minute = 480),
                weight(2, today, 68_100L, minute = 1140)
            ),
            today,
            WeightTrendRange.ALL
        )
        assertEquals(today, oneDay.startDate)
        assertEquals(today, oneDay.endDate)
        assertEquals(1, oneDay.periodDays)
        assertEquals(listOf(1L, 2L), oneDay.points.map { it.id })

        val empty = buildWeightTrend(emptyList(), today, WeightTrendRange.ALL)
        assertEquals(today, empty.startDate)
        assertEquals(today, empty.endDate)
        assertTrue(empty.points.isEmpty())
        assertTrue(empty.axisTicks.isEmpty())
    }

    @Test
    fun annotationsMarkTheHighestLowestAndLatestReadings() {
        val today = LocalDate.of(2027, 1, 7)
        val trend = buildWeightTrend(
            listOf(
                weight(1, today.minusDays(3), 22_000L),
                weight(2, today.minusDays(1), 68_400L),
                weight(3, today, 33_000L)
            ),
            today
        )

        assertEquals(
            listOf(
                WeightPointAnnotation(0, 22_000L, listOf(WeightPointRole.LOWEST)),
                WeightPointAnnotation(1, 68_400L, listOf(WeightPointRole.HIGHEST)),
                WeightPointAnnotation(2, 33_000L, listOf(WeightPointRole.LATEST))
            ),
            buildWeightTrendAnnotations(trend.points)
        )
    }

    @Test
    fun annotationsCombineRolesWhenReadingsTieOrShareTheSamePoint() {
        val today = LocalDate.of(2027, 1, 7)
        val tied = buildWeightTrend(
            listOf(
                weight(1, today.minusDays(3), 60_000L),
                weight(2, today.minusDays(2), 70_000L),
                weight(3, today.minusDays(1), 70_000L),
                weight(4, today, 50_000L)
            ),
            today
        )
        assertEquals(
            listOf(
                WeightPointAnnotation(2, 70_000L, listOf(WeightPointRole.HIGHEST)),
                WeightPointAnnotation(3, 50_000L, listOf(WeightPointRole.LOWEST, WeightPointRole.LATEST))
            ),
            buildWeightTrendAnnotations(tied.points)
        )

        val flat = buildWeightTrend(
            listOf(
                weight(1, today.minusDays(1), 50_000L),
                weight(2, today, 50_000L)
            ),
            today
        )
        assertEquals(
            listOf(
                WeightPointAnnotation(
                    1,
                    50_000L,
                    listOf(WeightPointRole.HIGHEST, WeightPointRole.LOWEST, WeightPointRole.LATEST)
                )
            ),
            buildWeightTrendAnnotations(flat.points)
        )

        val single = buildWeightTrend(listOf(weight(1, today, 50_000L)), today)
        assertEquals(
            listOf(
                WeightPointAnnotation(
                    0,
                    50_000L,
                    listOf(WeightPointRole.HIGHEST, WeightPointRole.LOWEST, WeightPointRole.LATEST)
                )
            ),
            buildWeightTrendAnnotations(single.points)
        )
        assertTrue(buildWeightTrendAnnotations(emptyList()).isEmpty())
    }

    @Test
    fun axisDatesUseDottedYearMonthDayForEveryDayIncludingToday() {
        assertEquals("2026.1.2", formatWeightTrendAxisDate(LocalDate.of(2026, 1, 2)))
        assertEquals("2026.12.26", formatWeightTrendAxisDate(LocalDate.of(2026, 12, 26)))
        assertEquals("2027.1.1", formatWeightTrendAxisDate(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun dateTicksKeepAMidpointForShortSpansAndOnlyEndpointsForLongSpans() {
        val today = LocalDate.of(2027, 1, 7)
        val week = buildWeightTrend(listOf(weight(1, today, 68_400L)), today)
        assertEquals(
            listOf(
                WeightTrendDateTick(LocalDate.of(2027, 1, 1), 0f),
                WeightTrendDateTick(LocalDate.of(2027, 1, 4), 0.5f),
                WeightTrendDateTick(today, 1f)
            ),
            weightTrendDateTicks(week)
        )

        val oneDay = buildWeightTrend(
            listOf(weight(2, today, 68_400L)),
            today,
            WeightTrendRange.ALL
        )
        assertEquals(
            listOf(WeightTrendDateTick(today, 0.5f)),
            weightTrendDateTicks(oneDay)
        )

        val longSpan = buildWeightTrend(
            listOf(
                weight(3, LocalDate.of(2026, 6, 1), 70_000L),
                weight(4, today, 68_400L)
            ),
            today,
            WeightTrendRange.ALL
        )
        assertTrue(longSpan.periodDays > WEIGHT_TREND_LONG_SPAN_DAYS)
        assertEquals(
            listOf(
                WeightTrendDateTick(LocalDate.of(2026, 6, 1), 0f),
                WeightTrendDateTick(today, 1f)
            ),
            weightTrendDateTicks(longSpan)
        )
    }

    private fun weight(
        id: Long,
        date: LocalDate,
        grams: Long,
        minute: Int = 0
    ) = WeightRecord(
        id = id,
        grams = grams,
        date = date,
        minuteOfDay = minute,
        note = "",
        createdAt = 0L,
        updatedAt = 0L
    )
}
