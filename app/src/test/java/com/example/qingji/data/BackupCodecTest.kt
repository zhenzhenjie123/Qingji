package com.example.qingji.data

import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private val today = LocalDate.of(2027, 1, 1)

    private val sampleCategories = listOf(
        Category(1, EntryType.EXPENSE, "餐饮", 2, false, 0),
        Category(2, EntryType.EXPENSE, "旧分类", 1, true, 1),
        Category(3, EntryType.INCOME, "工资", 0, false, 0)
    )

    private val sampleWeights = listOf(
        WeightRecord(7, 62350, LocalDate.of(2027, 1, 1), 8 * 60 + 5, "晨起空腹", 1000, 1000),
        WeightRecord(8, 62500, LocalDate.of(2026, 12, 31), 8 * 60, "", 500, 500)
    )

    private val sampleEntries = listOf(
        LedgerRecord(
            id = 11,
            type = EntryType.EXPENSE,
            amountFen = 3250,
            categoryId = 2,
            categoryName = "旧分类",
            categoryColorIndex = 1,
            note = "已停用分类下的历史记录",
            date = LocalDate.of(2027, 1, 1),
            createdAt = 2000,
            updatedAt = 3000
        ),
        LedgerRecord(
            id = 12,
            type = EntryType.INCOME,
            amountFen = 500000,
            categoryId = 3,
            categoryName = "工资",
            categoryColorIndex = 0,
            note = "",
            date = LocalDate.of(2026, 12, 31),
            createdAt = 1500,
            updatedAt = 1500
        )
    )

    private val sample = BackupData(
        profile = Profile(targetWeightGrams = 60000, heightCm = 170),
        categories = sampleCategories,
        weights = sampleWeights,
        entries = sampleEntries
    )

    @Test
    fun everySupportedFieldSurvivesRoundTrip() {
        val json = BackupCodec.encode(123456789L, sample)
        val decoded = BackupCodec.decode(json, today)
        assertEquals(123456789L, decoded.exportedAt)
        assertEquals(sample, decoded.data)
        val root = JSONObject(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, root.getInt("schemaVersion"))
        assertEquals(2, root.getJSONArray("ledgerEntries").length())
        assertFalse(root.has("budgets"))
    }

    @Test
    fun emptyRecordsStillRoundTripWithDefaultCategories() {
        val data = BackupData(
            profile = Profile(),
            categories = listOf(
                Category(1, EntryType.EXPENSE, "餐饮", 2, false, 0),
                Category(2, EntryType.INCOME, "工资", 0, false, 0)
            ),
            weights = emptyList(),
            entries = emptyList()
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(5L, data), today)
        assertEquals(data, decoded.data)
    }

    @Test
    fun wrongSchemaVersionIsRejected() {
        val root = JSONObject(BackupCodec.encode(1L, sample))
        root.put("schemaVersion", 2)
        assertRejected(root.toString(), "不支持的版本")
    }

    @Test
    fun malformedOrEmptyFilesAreRejected() {
        assertRejected("", "空的")
        assertRejected("{not json", "格式不正确")
        val root = JSONObject(BackupCodec.encode(1L, sample))
        root.remove("ledgerEntries")
        assertRejected(root.toString(), "缺少")
    }

    @Test
    fun fractionalNumbersAreNeverSilentlyTruncated() {
        val root = JSONObject(BackupCodec.encode(1L, sample))
        root.getJSONArray("ledgerEntries").getJSONObject(0).put("amountFen", 3250.5)
        assertRejected(root.toString(), "整数")
    }

    @Test
    fun negativeOrMissingReferencesAreRejected() {
        val negative = JSONObject(BackupCodec.encode(1L, sample))
        negative.getJSONArray("ledgerEntries").getJSONObject(0).put("categoryId", 999)
        assertRejected(negative.toString(), "不存在的分类")

        val mismatch = JSONObject(BackupCodec.encode(1L, sample))
        mismatch.getJSONArray("ledgerEntries").getJSONObject(0).put("type", "INCOME")
        assertRejected(mismatch.toString(), "分类类型不一致")
    }

    @Test
    fun invalidValuesAndFutureDatesAreRejected() {
        val zero = JSONObject(BackupCodec.encode(1L, sample))
        zero.getJSONArray("ledgerEntries").getJSONObject(0).put("amountFen", 0)
        assertRejected(zero.toString(), "金额")

        val future = JSONObject(BackupCodec.encode(1L, sample))
        future.getJSONArray("weights").getJSONObject(0).put("epochDay", today.plusDays(1).toEpochDay())
        assertRejected(future.toString(), "体重日期")

        val badHeight = JSONObject(BackupCodec.encode(1L, sample))
        badHeight.getJSONObject("profile").put("heightCm", 300)
        assertRejected(badHeight.toString(), "身高")

        val longNote = JSONObject(BackupCodec.encode(1L, sample))
        longNote.getJSONArray("weights").getJSONObject(0).put("note", "字".repeat(101))
        assertRejected(longNote.toString(), "备注")
    }

    @Test
    fun duplicateCategoryNamesAndMissingActiveCategoriesAreRejected() {
        val duplicate = JSONObject(BackupCodec.encode(1L, sample))
        duplicate.getJSONArray("categories").getJSONObject(1).put("name", "餐饮")
        assertRejected(duplicate.toString(), "重复的分类名称")

        val noActive = JSONObject(BackupCodec.encode(1L, sample))
        val categories = noActive.getJSONArray("categories")
        for (index in 0 until categories.length()) {
            val category = categories.getJSONObject(index)
            if (category.getString("type") == "INCOME") category.put("archived", true)
        }
        assertRejected(noActive.toString(), "可用的收入分类")
    }

    @Test
    fun duplicateRecordIdsAreRejected() {
        val duplicateWeight = JSONObject(BackupCodec.encode(1L, sample))
        duplicateWeight.getJSONArray("weights").getJSONObject(1).put("id", 7)
        assertRejected(duplicateWeight.toString(), "重复的体重记录编号")
    }

    @Test
    fun olderBackupWithMonthlyLimitDataIsStillAccepted() {
        val root = JSONObject(BackupCodec.encode(1L, sample))
        root.put(
            "budgets",
            JSONArray().put(JSONObject().put("month", "2027-01").put("limitFen", 300000))
        )
        val decoded = BackupCodec.decode(root.toString(), today)
        assertEquals(sample, decoded.data)
    }

    private fun assertRejected(json: String, expectedMessagePart: String) {
        try {
            BackupCodec.decode(json, today)
            fail("Expected backup to be rejected")
        } catch (error: AppValidationException) {
            assertTrue(
                "Expected '${error.message}' to contain '$expectedMessagePart'",
                error.message.orEmpty().contains(expectedMessagePart)
            )
        }
    }
}
