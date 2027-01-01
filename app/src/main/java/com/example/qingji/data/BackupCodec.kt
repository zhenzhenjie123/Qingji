package com.example.qingji.data

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

/**
 * Versioned, human-readable backup. Decoding is strict: a damaged or unexpected
 * file must never be able to partially replace a user's records.
 */
object BackupCodec {
    const val SCHEMA_VERSION = 1
    const val MAX_BACKUP_CHARS = 20_000_000

    fun encode(exportedAt: Long, data: BackupData): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", exportedAt)

        root.put(
            "profile",
            JSONObject().apply {
                put("targetWeightGrams", data.profile.targetWeightGrams ?: JSONObject.NULL)
                put("heightCm", data.profile.heightCm ?: JSONObject.NULL)
            }
        )

        root.put(
            "categories",
            JSONArray().apply {
                for (category in data.categories) {
                    put(
                        JSONObject().apply {
                            put("id", category.id)
                            put("type", category.type.name)
                            put("name", category.name)
                            put("colorIndex", category.colorIndex)
                            put("archived", category.archived)
                            put("sortOrder", category.sortOrder)
                        }
                    )
                }
            }
        )

        root.put(
            "weights",
            JSONArray().apply {
                for (record in data.weights) {
                    put(
                        JSONObject().apply {
                            put("id", record.id)
                            put("weightGrams", record.grams)
                            put("epochDay", record.date.toEpochDay())
                            put("minuteOfDay", record.minuteOfDay)
                            put("note", record.note)
                            put("createdAt", record.createdAt)
                            put("updatedAt", record.updatedAt)
                        }
                    )
                }
            }
        )

        root.put(
            "ledgerEntries",
            JSONArray().apply {
                for (entry in data.entries) {
                    put(
                        JSONObject().apply {
                            put("id", entry.id)
                            put("type", entry.type.name)
                            put("amountFen", entry.amountFen)
                            put("categoryId", entry.categoryId)
                            put("note", entry.note)
                            put("epochDay", entry.date.toEpochDay())
                            put("createdAt", entry.createdAt)
                            put("updatedAt", entry.updatedAt)
                        }
                    )
                }
            }
        )

        return root.toString(2)
    }

    fun decode(jsonText: String, today: LocalDate = LocalDate.now()): DecodedBackup {
        if (jsonText.isBlank()) throw AppValidationException("备份文件是空的")
        if (jsonText.length > MAX_BACKUP_CHARS) throw AppValidationException("备份文件过大，无法恢复")
        try {
            val root = JSONObject(jsonText)
            val schemaVersion = root.requireLong("schemaVersion")
            if (schemaVersion != SCHEMA_VERSION.toLong()) {
                throw AppValidationException("这份备份来自不支持的版本，当前版本无法恢复")
            }
            val exportedAt = root.requireLong("exportedAt")
            if (exportedAt < 0L) throw AppValidationException("备份文件的导出时间无效")

            val profileJson = root.optJSONObject("profile")
                ?: throw AppValidationException("备份文件缺少个人资料")
            val profile = Profile(
                targetWeightGrams = profileJson.optionalLong("targetWeightGrams"),
                heightCm = profileJson.optionalLong("heightCm")?.let { value ->
                    if (value !in MIN_HEIGHT_CM.toLong()..MAX_HEIGHT_CM.toLong()) {
                        throw AppValidationException("备份中的身高超出有效范围")
                    }
                    value.toInt()
                }
            )
            profile.targetWeightGrams?.let { grams ->
                if (grams !in MIN_WEIGHT_GRAMS..MAX_WEIGHT_GRAMS) {
                    throw AppValidationException("备份中的目标体重超出有效范围")
                }
            }

            val categories = decodeCategories(root.requireArray("categories"))
            val categoryById = categories.associateBy { it.id }
            val weights = decodeWeights(root.requireArray("weights"), today)
            val entries = decodeEntries(root.requireArray("ledgerEntries"), categoryById, today)

            return DecodedBackup(
                exportedAt = exportedAt,
                data = BackupData(
                    profile = profile,
                    categories = categories,
                    weights = weights,
                    entries = entries
                )
            )
        } catch (error: AppValidationException) {
            throw error
        } catch (error: Exception) {
            throw AppValidationException("备份文件格式不正确或已损坏")
        }
    }

    private fun decodeCategories(array: JSONArray): List<Category> {
        val categories = ArrayList<Category>(array.length())
        val ids = HashSet<Long>()
        val names = HashSet<String>()
        for (index in 0 until array.length()) {
            val item = array.requireObject(index, "分类")
            val id = item.requirePositiveLong("id")
            if (!ids.add(id)) throw AppValidationException("备份中有重复的分类编号")
            val type = item.requireType("type")
            val name = item.requireString("name").trim()
            if (validateCategoryName(name) != null) {
                throw AppValidationException("备份中的分类名称无效")
            }
            val colorIndex = item.requireLong("colorIndex")
            if (colorIndex !in 0L until CATEGORY_COLOR_COUNT.toLong()) {
                throw AppValidationException("备份中的分类颜色无效")
            }
            val archived = item.requireBoolean("archived")
            val sortOrder = item.requireLong("sortOrder")
            if (sortOrder !in 0L..Int.MAX_VALUE.toLong()) {
                throw AppValidationException("备份中的分类排序无效")
            }
            val key = type.name + ":" + name.lowercase(Locale.ROOT)
            if (!names.add(key)) throw AppValidationException("备份中有重复的分类名称")
            categories.add(
                Category(
                    id = id,
                    type = type,
                    name = name,
                    colorIndex = colorIndex.toInt(),
                    archived = archived,
                    sortOrder = sortOrder.toInt()
                )
            )
        }
        for (type in EntryType.entries) {
            if (categories.none { it.type == type && !it.archived }) {
                throw AppValidationException("备份中没有可用的${type.label}分类")
            }
        }
        return categories
    }

    private fun decodeWeights(array: JSONArray, today: LocalDate): List<WeightRecord> {
        val result = ArrayList<WeightRecord>(array.length())
        val ids = HashSet<Long>()
        for (index in 0 until array.length()) {
            val item = array.requireObject(index, "体重记录")
            val id = item.requirePositiveLong("id")
            if (!ids.add(id)) throw AppValidationException("备份中有重复的体重记录编号")
            val grams = item.requireLong("weightGrams")
            if (grams !in MIN_WEIGHT_GRAMS..MAX_WEIGHT_GRAMS) {
                throw AppValidationException("备份中的体重超出有效范围")
            }
            val epochDay = item.requireLong("epochDay")
            val date = try {
                LocalDate.ofEpochDay(epochDay)
            } catch (error: Exception) {
                throw AppValidationException("备份中有无效的体重日期")
            }
            if (date < MIN_DATE || date > today) {
                throw AppValidationException("备份中有超出有效范围的体重日期")
            }
            val minute = item.requireLong("minuteOfDay")
            if (minute !in 0L..1439L) throw AppValidationException("备份中有无效的体重时间")
            val note = item.requireString("note").trim()
            if (validateNote(note) != null) throw AppValidationException("备份中有过长的备注")
            val createdAt = item.requireLong("createdAt")
            val updatedAt = item.requireLong("updatedAt")
            if (createdAt < 0L || updatedAt < createdAt) {
                throw AppValidationException("备份中的体重记录时间无效")
            }
            result.add(
                WeightRecord(
                    id = id,
                    grams = grams,
                    date = date,
                    minuteOfDay = minute.toInt(),
                    note = note,
                    createdAt = createdAt,
                    updatedAt = updatedAt
                )
            )
        }
        return result
    }

    private fun decodeEntries(
        array: JSONArray,
        categories: Map<Long, Category>,
        today: LocalDate
    ): List<LedgerRecord> {
        val result = ArrayList<LedgerRecord>(array.length())
        val ids = HashSet<Long>()
        for (index in 0 until array.length()) {
            val item = array.requireObject(index, "收支记录")
            val id = item.requirePositiveLong("id")
            if (!ids.add(id)) throw AppValidationException("备份中有重复的收支记录编号")
            val type = item.requireType("type")
            val amountFen = item.requireLong("amountFen")
            if (amountFen !in 1L..MAX_AMOUNT_FEN) {
                throw AppValidationException("备份中的收支金额超出有效范围")
            }
            val categoryId = item.requirePositiveLong("categoryId")
            val category = categories[categoryId]
                ?: throw AppValidationException("备份中有记录引用了不存在的分类")
            if (category.type != type) {
                throw AppValidationException("备份中有收支记录与分类类型不一致")
            }
            val note = item.requireString("note").trim()
            if (validateNote(note) != null) throw AppValidationException("备份中有过长的备注")
            val epochDay = item.requireLong("epochDay")
            val date = try {
                LocalDate.ofEpochDay(epochDay)
            } catch (error: Exception) {
                throw AppValidationException("备份中有无效的收支日期")
            }
            if (date < MIN_DATE || date > today) {
                throw AppValidationException("备份中有超出有效范围的收支日期")
            }
            val createdAt = item.requireLong("createdAt")
            val updatedAt = item.requireLong("updatedAt")
            if (createdAt < 0L || updatedAt < createdAt) {
                throw AppValidationException("备份中的收支记录时间无效")
            }
            result.add(
                LedgerRecord(
                    id = id,
                    type = type,
                    amountFen = amountFen,
                    categoryId = categoryId,
                    categoryName = category.name,
                    categoryColorIndex = category.colorIndex,
                    note = note,
                    date = date,
                    createdAt = createdAt,
                    updatedAt = updatedAt
                )
            )
        }
        return result
    }

    private fun JSONObject.requireLong(key: String): Long {
        if (!has(key) || isNull(key)) throw AppValidationException("备份文件缺少必要字段")
        val value = get(key)
        if (value !is Number) throw AppValidationException("备份文件中的数字格式不正确")
        return try {
            BigDecimal(value.toString()).longValueExact()
        } catch (error: Exception) {
            throw AppValidationException("备份文件中的数字必须是整数")
        }
    }

    private fun JSONObject.requirePositiveLong(key: String): Long {
        val value = requireLong(key)
        if (value <= 0L) throw AppValidationException("备份文件中的编号无效")
        return value
    }

    private fun JSONObject.optionalLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return requireLong(key)
    }

    private fun JSONObject.requireString(key: String): String {
        if (!has(key) || isNull(key)) throw AppValidationException("备份文件缺少必要字段")
        val value = get(key)
        if (value !is String) throw AppValidationException("备份文件中的文字格式不正确")
        return value
    }

    private fun JSONObject.requireBoolean(key: String): Boolean {
        if (!has(key) || isNull(key)) throw AppValidationException("备份文件缺少必要字段")
        val value = get(key)
        if (value !is Boolean) throw AppValidationException("备份文件中的状态格式不正确")
        return value
    }

    private fun JSONObject.requireType(key: String): EntryType {
        val text = requireString(key)
        return EntryType.entries.firstOrNull { it.name == text }
            ?: throw AppValidationException("备份文件中有未知的收支类型")
    }

    private fun JSONObject.requireArray(key: String): JSONArray {
        if (!has(key) || isNull(key)) throw AppValidationException("备份文件缺少必要内容")
        return optJSONArray(key) ?: throw AppValidationException("备份文件内容格式不正确")
    }

    private fun JSONArray.requireObject(index: Int, label: String): JSONObject {
        return optJSONObject(index) ?: throw AppValidationException("备份中的${label}格式不正确")
    }
}
