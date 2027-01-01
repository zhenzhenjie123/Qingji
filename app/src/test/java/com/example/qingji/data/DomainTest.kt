package com.example.qingji.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class DomainTest {
    @Test
    fun amountParserAcceptsNormalMoneyAndRejectsInvalidInput() {
        assertEquals(FieldResult.Valid(1230L), parseAmountFen("12.3"))
        assertEquals(FieldResult.Valid(1L), parseAmountFen("0.01"))
        assertEquals(FieldResult.Valid(1234L), parseAmountFen(" 12.34 "))
        assertEquals(FieldResult.Valid(MAX_AMOUNT_FEN), parseAmountFen("9999999.99"))
        assertTrue(parseAmountFen("") is FieldResult.Invalid)
        assertTrue(parseAmountFen("0") is FieldResult.Invalid)
        assertTrue(parseAmountFen("0.00") is FieldResult.Invalid)
        assertTrue(parseAmountFen("12.345") is FieldResult.Invalid)
        assertTrue(parseAmountFen("10000000") is FieldResult.Invalid)
        assertTrue(parseAmountFen("-5") is FieldResult.Invalid)
        assertTrue(parseAmountFen("abc") is FieldResult.Invalid)
    }

    @Test
    fun weightAndHeightParsersRespectRanges() {
        assertEquals(FieldResult.Valid(62350L), parseWeightGrams("62.35"))
        assertEquals(FieldResult.Valid(60_000L), parseWeightGrams("60"))
        assertEquals(FieldResult.Valid(MIN_WEIGHT_GRAMS), parseWeightGrams("20"))
        assertEquals(FieldResult.Valid(MAX_WEIGHT_GRAMS), parseWeightGrams("300"))
        assertTrue(parseWeightGrams("19.99") is FieldResult.Invalid)
        assertTrue(parseWeightGrams("300.01") is FieldResult.Invalid)
        assertTrue(parseWeightGrams("62.355") is FieldResult.Invalid)
        assertTrue(parseWeightGrams("") is FieldResult.Invalid)
        assertEquals(FieldResult.Valid(170), parseHeightCm("170"))
        assertTrue(parseHeightCm("99") is FieldResult.Invalid)
        assertTrue(parseHeightCm("251") is FieldResult.Invalid)
        assertTrue(parseHeightCm("170.5") is FieldResult.Invalid)
    }

    @Test
    fun timeValidationRejectsFutureMeasurements() {
        val now = LocalDateTime.of(2027, 1, 1, 15, 30)
        assertNull(validateWeightFields(60_000L, LocalDate.of(2027, 1, 1), 15 * 60 + 30, now))
        assertEquals(
            "时间不能晚于当前时间",
            validateWeightFields(60_000L, LocalDate.of(2027, 1, 1), 15 * 60 + 31, now)
        )
        assertEquals(
            "不能记录未来日期",
            validateWeightFields(60_000L, LocalDate.of(2027, 1, 2), 0, now)
        )
        assertNull(validateEntryFields(1200L, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 1)))
        assertEquals(
            "不能记录未来日期",
            validateEntryFields(1200L, LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 1))
        )
    }

    @Test
    fun formattingUsesRmbAndReadableWeights() {
        assertEquals("¥0.00", formatFen(0))
        assertEquals("¥12.30", formatFen(1230))
        assertEquals("¥1,234.56", formatFen(123456))
        assertEquals("-¥1.23", formatFen(-123))
        assertEquals("-¥32.00", formatSignedFen(EntryType.EXPENSE, 3200))
        assertEquals("+¥32.00", formatSignedFen(EntryType.INCOME, 3200))
        assertEquals("62.35", formatWeight(62350))
        assertEquals("60", formatWeight(60000))
        assertEquals("60.05", formatWeight(60050))
        assertEquals("62.5", formatWeight(62500))
        assertEquals("+0.5 kg", formatWeightDelta(500))
        assertEquals("-0.5 kg", formatWeightDelta(-500))
        assertEquals("与上次持平", formatWeightDelta(0))
        assertEquals("15:05", formatTime(15 * 60 + 5))
    }

    @Test
    fun goalAndBmiUseLatestWeight() {
        assertEquals("还需减重 2.35 kg", goalStatus(60_000L, 62350L))
        assertEquals("还需增重 1 kg", goalStatus(65_000L, 64000L))
        assertEquals("已达成目标", goalStatus(60000L, 60000L))
        assertEquals("目标 60 kg", goalStatus(60000L, null))
        assertNull(goalStatus(null, 62000L))
        assertEquals("21.6", bmiText(62350L, 170))
        assertNull(bmiText(62350L, null))
        assertNull(bmiText(null, 170))
    }

    @Test
    fun weightChangeDirectionSeparatesGainsLossesAndUnchangedValues() {
        assertEquals(WeightChangeDirection.INCREASE, weightChangeDirection(1L))
        assertEquals(WeightChangeDirection.INCREASE, weightChangeDirection(46_400L))
        assertEquals(WeightChangeDirection.DECREASE, weightChangeDirection(-1L))
        assertEquals(WeightChangeDirection.DECREASE, weightChangeDirection(-35_400L))
        assertEquals(WeightChangeDirection.UNCHANGED, weightChangeDirection(0L))
    }

    @Test
    fun monthlySummaryBreaksDownOnlyTheRequestedType() {
        val entries = listOf(
            entry(1, EntryType.EXPENSE, 3000, 1, "餐饮", 2, LocalDate.of(2027, 1, 2)),
            entry(2, EntryType.EXPENSE, 1200, 1, "餐饮", 2, LocalDate.of(2027, 1, 1)),
            entry(3, EntryType.EXPENSE, 2000, 2, "交通", 1, LocalDate.of(2027, 1, 1)),
            entry(4, EntryType.INCOME, 500000, 3, "工资", 0, LocalDate.of(2027, 1, 1))
        )
        val summary = summarize(entries)
        assertEquals(6200L, summary.expenseFen)
        assertEquals(500000L, summary.incomeFen)
        assertEquals(493800L, summary.balanceFen)

        val shares = categoryBreakdown(entries, EntryType.EXPENSE)
        assertEquals(listOf("餐饮", "交通"), shares.map { it.name })
        assertEquals(4200L, shares.first().amountFen)
        assertEquals(4200.0 / 6200.0, shares.first().fraction, 0.000001)
        assertTrue(categoryBreakdown(emptyList(), EntryType.EXPENSE).isEmpty())
    }

    @Test
    fun notesAndCategoryNamesAreBounded() {
        assertNull(validateNote("每天进步一点"))
        assertEquals("备注最多 100 字", validateNote("字".repeat(101)))
        assertNull(validateCategoryName("餐饮"))
        assertEquals("请输入分类名称", validateCategoryName("   "))
        assertEquals("分类名称最多 16 字", validateCategoryName("字".repeat(17)))
    }

    private fun entry(
        id: Long,
        type: EntryType,
        amount: Long,
        categoryId: Long,
        name: String,
        color: Int,
        date: LocalDate
    ) = LedgerRecord(
        id = id,
        type = type,
        amountFen = amount,
        categoryId = categoryId,
        categoryName = name,
        categoryColorIndex = color,
        note = "",
        date = date,
        createdAt = 0,
        updatedAt = 0
    )
}
