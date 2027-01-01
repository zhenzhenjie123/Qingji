package com.example.qingji.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class QingjiDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE profile (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                target_weight_grams INTEGER,
                height_cm INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
                name TEXT NOT NULL,
                color_index INTEGER NOT NULL,
                archived INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_categories_type_name ON categories(type, name COLLATE NOCASE)")
        db.execSQL(
            """
            CREATE TABLE weights (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                weight_grams INTEGER NOT NULL CHECK (weight_grams BETWEEN 20000 AND 300000),
                epoch_day INTEGER NOT NULL,
                minute_of_day INTEGER NOT NULL CHECK (minute_of_day BETWEEN 0 AND 1439),
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_weights_measured ON weights(epoch_day, minute_of_day, id)")
        db.execSQL(
            """
            CREATE TABLE ledger_entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
                amount_fen INTEGER NOT NULL CHECK (amount_fen > 0),
                category_id INTEGER NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
                note TEXT NOT NULL DEFAULT '',
                epoch_day INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_entries_day ON ledger_entries(epoch_day)")
        db.execSQL("CREATE INDEX idx_entries_category ON ledger_entries(category_id)")
        val profile = ContentValues().apply {
            put("id", 1)
            putNull("target_weight_grams")
            putNull("height_cm")
        }
        db.insertOrThrow("profile", null, profile)
        seedCategories(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 2 removes the unused monthly-limit table left by older installs.
        if (oldVersion < 2) db.execSQL("DROP TABLE IF EXISTS budgets")
    }

    private fun seedCategories(db: SQLiteDatabase) {
        val defaults = listOf(
            Triple(EntryType.EXPENSE, "餐饮", 2),
            Triple(EntryType.EXPENSE, "交通", 1),
            Triple(EntryType.EXPENSE, "购物", 8),
            Triple(EntryType.EXPENSE, "居住", 3),
            Triple(EntryType.EXPENSE, "日用", 6),
            Triple(EntryType.EXPENSE, "娱乐", 4),
            Triple(EntryType.EXPENSE, "医疗", 0),
            Triple(EntryType.EXPENSE, "学习", 7),
            Triple(EntryType.EXPENSE, "人情", 5),
            Triple(EntryType.EXPENSE, "其他", 9),
            Triple(EntryType.INCOME, "工资", 0),
            Triple(EntryType.INCOME, "奖金", 2),
            Triple(EntryType.INCOME, "兼职", 1),
            Triple(EntryType.INCOME, "理财", 7),
            Triple(EntryType.INCOME, "其他", 9)
        )
        val order = mutableMapOf(EntryType.EXPENSE to 0, EntryType.INCOME to 0)
        for ((type, name, colorIndex) in defaults) {
            val sort = order.getValue(type)
            order[type] = sort + 1
            val values = ContentValues().apply {
                put("type", type.name)
                put("name", name)
                put("color_index", colorIndex)
                put("archived", 0)
                put("sort_order", sort)
            }
            db.insertOrThrow("categories", null, values)
        }
    }

    companion object {
        private const val NAME = "qingji.db"
    }
}
