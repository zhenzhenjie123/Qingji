package com.example.qingji.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class QingjiRepository(context: Context) {
    private val helper = QingjiDatabase(context.applicationContext)
    private val writeMutex = Mutex()
    private val _version = MutableStateFlow(0L)

    /** Bumps after every committed write so screens and route subscribers can refresh. */
    val version: StateFlow<Long> = _version

    private suspend fun <T> read(block: (SQLiteDatabase) -> T): T = withContext(Dispatchers.IO) {
        val db = helper.readableDatabase
        db.beginTransactionNonExclusive()
        try {
            val result = block(db)
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    private suspend fun <T> write(block: (SQLiteDatabase) -> T): Result<T> = withContext(Dispatchers.IO) {
        val result: Result<T> = try {
            writeMutex.withLock {
                val db = helper.writableDatabase
                try {
                    db.beginTransaction()
                    val value = block(db)
                    db.setTransactionSuccessful()
                    Result.success(value)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Result.failure(error)
                } finally {
                    db.endTransaction()
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
        if (result.isSuccess) _version.value += 1L
        result
    }

    // ---------------------------------------------------------------- reads

    suspend fun loadHome(month: YearMonth): HomeData = read { db ->
        val recentWeights = loadWeights(db, limit = 2)
        HomeData(
            profile = loadProfile(db),
            latestWeight = recentWeights.getOrNull(0),
            previousWeight = recentWeights.getOrNull(1),
            month = month,
            entries = loadEntriesForMonth(db, month)
        )
    }

    suspend fun loadLedger(month: YearMonth): LedgerData = read { db ->
        LedgerData(
            month = month,
            entries = loadEntriesForMonth(db, month)
        )
    }

    suspend fun loadLedgerYear(year: Int): LedgerYearData = read { db ->
        val start = LocalDate.of(year, 1, 1).toEpochDay()
        val end = LocalDate.of(year + 1, 1, 1).toEpochDay()
        LedgerYearData(year = year, entries = loadEntriesBetween(db, start, end))
    }

    suspend fun loadWeightData(): WeightData = read { db ->
        WeightData(profile = loadProfile(db), weights = loadWeights(db))
    }

    suspend fun loadCategories(): List<Category> = read { db -> loadCategoryList(db) }

    suspend fun loadProfile(): Profile = read { db -> loadProfile(db) }

    suspend fun getWeight(id: Long): WeightRecord? = read { db -> loadWeight(db, id) }

    suspend fun getEntry(id: Long): LedgerRecord? = read { db -> loadEntry(db, id) }

    // --------------------------------------------------------------- weights

    suspend fun saveWeight(
        id: Long?,
        grams: Long,
        date: LocalDate,
        minuteOfDay: Int,
        note: String
    ): Result<Long> = write { db ->
        val trimmedNote = note.trim()
        validateWeightFields(grams, date, minuteOfDay)?.let { throw AppValidationException(it) }
        validateNote(trimmedNote)?.let { throw AppValidationException(it) }
        val timestamp = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("weight_grams", grams)
            put("epoch_day", date.toEpochDay())
            put("minute_of_day", minuteOfDay)
            put("note", trimmedNote)
            put("updated_at", timestamp)
        }
        if (id == null) {
            values.put("created_at", timestamp)
            db.insertOrThrow("weights", null, values)
        } else {
            val count = db.update("weights", values, "id = ?", arrayOf(id.toString()))
            if (count == 0) throw AppValidationException("这条体重记录不存在")
            id
        }
    }

    suspend fun deleteWeight(id: Long): Result<Unit> = write { db ->
        val count = db.delete("weights", "id = ?", arrayOf(id.toString()))
        if (count == 0) throw AppValidationException("这条体重记录不存在")
        Unit
    }

    // ----------------------------------------------------------- ledger entries

    suspend fun saveEntry(
        id: Long?,
        type: EntryType,
        amountFen: Long,
        categoryId: Long,
        note: String,
        date: LocalDate
    ): Result<Long> = write { db ->
        val trimmedNote = note.trim()
        validateEntryFields(amountFen, date)?.let { throw AppValidationException(it) }
        validateNote(trimmedNote)?.let { throw AppValidationException(it) }
        val category = loadCategory(db, categoryId)
            ?: throw AppValidationException("请选择分类")
        if (category.type != type) throw AppValidationException("分类与收支类型不匹配")
        val existing = if (id == null) null else {
            loadEntry(db, id) ?: throw AppValidationException("这条收支记录不存在")
        }
        if (category.archived && existing?.categoryId != categoryId) {
            throw AppValidationException("该分类已停用，请选择其他分类")
        }
        val timestamp = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("type", type.name)
            put("amount_fen", amountFen)
            put("category_id", categoryId)
            put("note", trimmedNote)
            put("epoch_day", date.toEpochDay())
            put("updated_at", timestamp)
        }
        if (id == null) {
            values.put("created_at", timestamp)
            db.insertOrThrow("ledger_entries", null, values)
        } else {
            val count = db.update("ledger_entries", values, "id = ?", arrayOf(id.toString()))
            if (count == 0) throw AppValidationException("这条收支记录不存在")
            id
        }
    }

    suspend fun deleteEntry(id: Long): Result<Unit> = write { db ->
        val count = db.delete("ledger_entries", "id = ?", arrayOf(id.toString()))
        if (count == 0) throw AppValidationException("这条收支记录不存在")
        Unit
    }

    // --------------------------------------------------------------- profile

    suspend fun updateProfile(targetWeightGrams: Long?, heightCm: Int?): Result<Unit> = write { db ->
        if (targetWeightGrams != null && targetWeightGrams !in MIN_WEIGHT_GRAMS..MAX_WEIGHT_GRAMS) {
            throw AppValidationException("目标体重需在 20–300 kg 之间")
        }
        if (heightCm != null && heightCm !in MIN_HEIGHT_CM..MAX_HEIGHT_CM) {
            throw AppValidationException("身高需在 100–250 cm 之间")
        }
        val values = ContentValues().apply {
            put("id", 1)
            if (targetWeightGrams == null) putNull("target_weight_grams") else put("target_weight_grams", targetWeightGrams)
            if (heightCm == null) putNull("height_cm") else put("height_cm", heightCm)
        }
        val count = db.update("profile", values, "id = 1", null)
        if (count == 0) db.insertOrThrow("profile", null, values)
        Unit
    }

    // ------------------------------------------------------------- categories

    suspend fun addCategory(type: EntryType, name: String, colorIndex: Int): Result<Long> = write { db ->
        val trimmedName = name.trim()
        validateCategoryName(trimmedName)?.let { throw AppValidationException(it) }
        if (colorIndex !in 0 until CATEGORY_COLOR_COUNT) throw AppValidationException("请选择分类颜色")
        ensureUniqueCategoryName(db, type, trimmedName, excludeId = null)
        val sortOrder = nextCategorySortOrder(db, type)
        val values = ContentValues().apply {
            put("type", type.name)
            put("name", trimmedName)
            put("color_index", colorIndex)
            put("archived", 0)
            put("sort_order", sortOrder)
        }
        db.insertOrThrow("categories", null, values)
    }

    suspend fun updateCategory(id: Long, name: String, colorIndex: Int): Result<Unit> = write { db ->
        val trimmedName = name.trim()
        validateCategoryName(trimmedName)?.let { throw AppValidationException(it) }
        if (colorIndex !in 0 until CATEGORY_COLOR_COUNT) throw AppValidationException("请选择分类颜色")
        val category = loadCategory(db, id) ?: throw AppValidationException("该分类不存在")
        ensureUniqueCategoryName(db, category.type, trimmedName, excludeId = id)
        val values = ContentValues().apply {
            put("name", trimmedName)
            put("color_index", colorIndex)
        }
        val count = db.update("categories", values, "id = ?", arrayOf(id.toString()))
        if (count == 0) throw AppValidationException("该分类不存在")
        Unit
    }

    suspend fun setCategoryArchived(id: Long, archived: Boolean): Result<Unit> = write { db ->
        val category = loadCategory(db, id) ?: throw AppValidationException("该分类不存在")
        if (category.archived == archived) return@write Unit
        if (archived) {
            val activeCount = activeCategoryCount(db, category.type)
            if (activeCount <= 1) {
                throw AppValidationException("至少保留一个可用的${category.type.label}分类")
            }
        } else {
            ensureUniqueCategoryName(db, category.type, category.name, excludeId = id)
        }
        val values = ContentValues().apply { put("archived", if (archived) 1 else 0) }
        val count = db.update("categories", values, "id = ?", arrayOf(id.toString()))
        if (count == 0) throw AppValidationException("该分类不存在")
        Unit
    }

    // ----------------------------------------------------------- backup / restore

    suspend fun exportBackup(): Result<String> = try {
        val json = withContext(Dispatchers.IO) {
            val snapshot = read { db ->
                BackupData(
                    profile = loadProfile(db),
                    categories = loadCategoryList(db),
                    weights = loadWeights(db),
                    entries = loadAllEntries(db)
                )
            }
            BackupCodec.encode(System.currentTimeMillis(), snapshot)
        }
        Result.success(json)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    suspend fun prepareRestore(jsonText: String): Result<DecodedBackup> = try {
        val decoded = withContext(Dispatchers.IO) {
            BackupCodec.decode(jsonText, LocalDate.now())
        }
        Result.success(decoded)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    /**
     * Replaces every local table in one transaction. Callers must first obtain
     * the payload from [prepareRestore], which validates the entire backup.
     */
    suspend fun restoreBackup(decoded: DecodedBackup): Result<Unit> = write { db ->
        val data = decoded.data
        db.delete("ledger_entries", null, null)
        db.delete("weights", null, null)
        db.delete("categories", null, null)
        db.delete("profile", null, null)

        val profile = ContentValues().apply {
            put("id", 1)
            if (data.profile.targetWeightGrams == null) {
                putNull("target_weight_grams")
            } else {
                put("target_weight_grams", data.profile.targetWeightGrams)
            }
            if (data.profile.heightCm == null) {
                putNull("height_cm")
            } else {
                put("height_cm", data.profile.heightCm)
            }
        }
        db.insertOrThrow("profile", null, profile)

        for (category in data.categories) {
            val values = ContentValues().apply {
                put("id", category.id)
                put("type", category.type.name)
                put("name", category.name)
                put("color_index", category.colorIndex)
                put("archived", if (category.archived) 1 else 0)
                put("sort_order", category.sortOrder)
            }
            db.insertOrThrow("categories", null, values)
        }
        for (record in data.weights) {
            val values = ContentValues().apply {
                put("id", record.id)
                put("weight_grams", record.grams)
                put("epoch_day", record.date.toEpochDay())
                put("minute_of_day", record.minuteOfDay)
                put("note", record.note)
                put("created_at", record.createdAt)
                put("updated_at", record.updatedAt)
            }
            db.insertOrThrow("weights", null, values)
        }
        for (entry in data.entries) {
            val values = ContentValues().apply {
                put("id", entry.id)
                put("type", entry.type.name)
                put("amount_fen", entry.amountFen)
                put("category_id", entry.categoryId)
                put("note", entry.note)
                put("epoch_day", entry.date.toEpochDay())
                put("created_at", entry.createdAt)
                put("updated_at", entry.updatedAt)
            }
            db.insertOrThrow("ledger_entries", null, values)
        }
        Unit
    }

    // --------------------------------------------------------------- mappers

    private fun loadProfile(db: SQLiteDatabase): Profile {
        db.rawQuery("SELECT target_weight_grams, height_cm FROM profile WHERE id = 1", null).use { cursor ->
            if (!cursor.moveToFirst()) return Profile()
            return Profile(
                targetWeightGrams = if (cursor.isNull(0)) null else cursor.getLong(0),
                heightCm = if (cursor.isNull(1)) null else cursor.getInt(1)
            )
        }
    }

    private fun loadWeight(db: SQLiteDatabase, id: Long): WeightRecord? {
        db.rawQuery(
            "SELECT $WEIGHT_COLUMNS FROM weights WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toWeight() else null
        }
    }

    private fun loadWeights(db: SQLiteDatabase, limit: Int = -1): List<WeightRecord> {
        val limitSql = if (limit > 0) " LIMIT $limit" else ""
        val result = ArrayList<WeightRecord>()
        db.rawQuery(
            "SELECT $WEIGHT_COLUMNS FROM weights ORDER BY epoch_day DESC, minute_of_day DESC, id DESC$limitSql",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toWeight())
        }
        return result
    }

    private fun Cursor.toWeight(): WeightRecord = WeightRecord(
        id = getLong(0),
        grams = getLong(1),
        date = LocalDate.ofEpochDay(getLong(2)),
        minuteOfDay = getInt(3),
        note = getString(4),
        createdAt = getLong(5),
        updatedAt = getLong(6)
    )

    private fun loadCategoryList(db: SQLiteDatabase): List<Category> {
        val result = ArrayList<Category>()
        db.rawQuery(
            "SELECT $CATEGORY_COLUMNS FROM categories ORDER BY CASE type WHEN 'EXPENSE' THEN 0 ELSE 1 END, sort_order, id",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toCategory())
        }
        return result
    }

    private fun loadCategory(db: SQLiteDatabase, id: Long): Category? {
        db.rawQuery(
            "SELECT $CATEGORY_COLUMNS FROM categories WHERE id = ?",
            arrayOf(id.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toCategory() else null
        }
    }

    private fun Cursor.toCategory(): Category = Category(
        id = getLong(0),
        type = EntryType.valueOf(getString(1)),
        name = getString(2),
        colorIndex = getInt(3),
        archived = getInt(4) == 1,
        sortOrder = getInt(5)
    )

    private fun loadEntriesForMonth(db: SQLiteDatabase, month: YearMonth): List<LedgerRecord> {
        val start = month.atDay(1).toEpochDay()
        val end = month.plusMonths(1).atDay(1).toEpochDay()
        return loadEntriesBetween(db, start, end)
    }

    private fun loadEntriesBetween(db: SQLiteDatabase, startEpochDay: Long, endEpochDay: Long): List<LedgerRecord> {
        val result = ArrayList<LedgerRecord>()
        db.rawQuery(
            """
            SELECT $ENTRY_COLUMNS FROM ledger_entries e
            INNER JOIN categories c ON c.id = e.category_id
            WHERE e.epoch_day >= ? AND e.epoch_day < ?
            ORDER BY e.epoch_day DESC, e.created_at DESC, e.id DESC
            """.trimIndent(),
            arrayOf(startEpochDay.toString(), endEpochDay.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toEntry())
        }
        return result
    }

    private fun loadAllEntries(db: SQLiteDatabase): List<LedgerRecord> {
        val result = ArrayList<LedgerRecord>()
        db.rawQuery(
            """
            SELECT $ENTRY_COLUMNS FROM ledger_entries e
            INNER JOIN categories c ON c.id = e.category_id
            ORDER BY e.epoch_day DESC, e.created_at DESC, e.id DESC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toEntry())
        }
        return result
    }

    private fun loadEntry(db: SQLiteDatabase, id: Long): LedgerRecord? {
        db.rawQuery(
            """
            SELECT $ENTRY_COLUMNS FROM ledger_entries e
            INNER JOIN categories c ON c.id = e.category_id
            WHERE e.id = ?
            """.trimIndent(),
            arrayOf(id.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toEntry() else null
        }
    }

    private fun Cursor.toEntry(): LedgerRecord = LedgerRecord(
        id = getLong(0),
        type = EntryType.valueOf(getString(1)),
        amountFen = getLong(2),
        categoryId = getLong(3),
        categoryName = getString(4),
        categoryColorIndex = getInt(5),
        note = getString(6),
        date = LocalDate.ofEpochDay(getLong(7)),
        createdAt = getLong(8),
        updatedAt = getLong(9)
    )

    private fun ensureUniqueCategoryName(
        db: SQLiteDatabase,
        type: EntryType,
        name: String,
        excludeId: Long?
    ) {
        db.rawQuery(
            "SELECT id FROM categories WHERE type = ? AND name = ? COLLATE NOCASE",
            arrayOf(type.name, name)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getLong(0) != excludeId) {
                    throw AppValidationException("已有同名分类，请换一个名称")
                }
            }
        }
    }

    private fun nextCategorySortOrder(db: SQLiteDatabase, type: EntryType): Int {
        db.rawQuery(
            "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM categories WHERE type = ?",
            arrayOf(type.name)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    private fun activeCategoryCount(db: SQLiteDatabase, type: EntryType): Int {
        db.rawQuery(
            "SELECT COUNT(*) FROM categories WHERE type = ? AND archived = 0",
            arrayOf(type.name)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    companion object {
        private const val WEIGHT_COLUMNS =
            "id, weight_grams, epoch_day, minute_of_day, note, created_at, updated_at"
        private const val CATEGORY_COLUMNS =
            "id, type, name, color_index, archived, sort_order"
        private const val ENTRY_COLUMNS =
            "e.id, e.type, e.amount_fen, e.category_id, c.name, c.color_index, e.note, e.epoch_day, e.created_at, e.updated_at"
    }
}
