package com.example.qingji.data

import java.time.LocalDate
import java.time.YearMonth

enum class EntryType {
    EXPENSE,
    INCOME;

    val label: String
        get() = if (this == EXPENSE) "支出" else "收入"
}

data class Profile(
    val targetWeightGrams: Long? = null,
    val heightCm: Int? = null
)

data class Category(
    val id: Long,
    val type: EntryType,
    val name: String,
    val colorIndex: Int,
    val archived: Boolean,
    val sortOrder: Int
) {
    val glyph: String
        get() = name.trim().take(1).ifEmpty { "记" }
}

data class WeightRecord(
    val id: Long,
    val grams: Long,
    val date: LocalDate,
    val minuteOfDay: Int,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class LedgerRecord(
    val id: Long,
    val type: EntryType,
    val amountFen: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryColorIndex: Int,
    val note: String,
    val date: LocalDate,
    val createdAt: Long,
    val updatedAt: Long
)

data class MonthSummary(
    val expenseFen: Long,
    val incomeFen: Long
) {
    val balanceFen: Long get() = incomeFen - expenseFen
}

data class CategoryShare(
    val categoryId: Long,
    val name: String,
    val colorIndex: Int,
    val amountFen: Long,
    val fraction: Double
)

data class HomeData(
    val profile: Profile,
    val latestWeight: WeightRecord?,
    val previousWeight: WeightRecord?,
    val month: YearMonth,
    val entries: List<LedgerRecord>
) {
    val summary: MonthSummary get() = summarize(entries)
}

data class LedgerData(
    val month: YearMonth,
    val entries: List<LedgerRecord>
) {
    val summary: MonthSummary get() = summarize(entries)
}

data class LedgerYearData(
    val year: Int,
    val entries: List<LedgerRecord>
) {
    val summary: MonthSummary get() = summarize(entries)
}

data class WeightData(
    val profile: Profile,
    val weights: List<WeightRecord>
) {
    val latest: WeightRecord? get() = weights.firstOrNull()
    val previous: WeightRecord? get() = weights.drop(1).firstOrNull()
}

data class BackupData(
    val profile: Profile,
    val categories: List<Category>,
    val weights: List<WeightRecord>,
    val entries: List<LedgerRecord>
)

data class DecodedBackup(
    val exportedAt: Long,
    val data: BackupData
)
