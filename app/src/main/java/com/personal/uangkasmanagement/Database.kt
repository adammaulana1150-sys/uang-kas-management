package com.personal.uangkasmanagement

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Item(val id: Long = 0, val name: String = "", val number: String = "")
data class Expense(val id: Long, val amount: Long, val date: String, val note: String)

class Db(context: Context) : SQLiteOpenHelper(context, "uangkas.db", null, 3) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE classes (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, dues INTEGER NOT NULL DEFAULT 0, weekly INTEGER NOT NULL DEFAULT 1, start TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE members (id INTEGER PRIMARY KEY AUTOINCREMENT, class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE, name TEXT NOT NULL, number TEXT NOT NULL)")
        db.execSQL("CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, member_id INTEGER NOT NULL REFERENCES members(id) ON DELETE CASCADE, amount INTEGER NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL, receipt_no INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE expenses (id INTEGER PRIMARY KEY AUTOINCREMENT, class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE, amount INTEGER NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL)")
        db.execSQL("CREATE TABLE receipt_seq (seq INTEGER PRIMARY KEY AUTOINCREMENT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE classes ADD COLUMN dues INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE classes ADD COLUMN weekly INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE classes ADD COLUMN start TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE TABLE IF NOT EXISTS payments (id INTEGER PRIMARY KEY AUTOINCREMENT, member_id INTEGER NOT NULL REFERENCES members(id) ON DELETE CASCADE, amount INTEGER NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL, receipt_no INTEGER NOT NULL DEFAULT 0)")
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS expenses (id INTEGER PRIMARY KEY AUTOINCREMENT, class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE, amount INTEGER NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS receipt_seq (seq INTEGER PRIMARY KEY AUTOINCREMENT)")
            try {
                db.execSQL("ALTER TABLE payments ADD COLUMN receipt_no INTEGER NOT NULL DEFAULT 0")
            } catch (_: Exception) {}
            try {
                db.execSQL("UPDATE payments SET receipt_no = id WHERE receipt_no = 0")
                db.execSQL("INSERT INTO receipt_seq (seq) SELECT MAX(id) FROM payments")
            } catch (_: Exception) {}
        }
    }

    fun classes() = query("SELECT id, name, '' FROM classes ORDER BY name")

    fun members(classId: Long) =
        query("SELECT id, name, number FROM members WHERE class_id = $classId ORDER BY name")

    private fun query(sql: String): List<Item> =
        readableDatabase.rawQuery(sql, null).use { c ->
            buildList {
                while (c.moveToNext()) add(Item(c.getLong(0), c.getString(1), c.getString(2)))
            }
        }

    fun save(item: Item, classId: Long?) {
        val table = if (classId == null) "classes" else "members"
        val values = ContentValues().apply {
            put("name", item.name.trim())
            if (classId != null) {
                put("class_id", classId)
                put("number", item.number.trim())
            }
        }
        if (item.id == 0L) writableDatabase.insert(table, null, values)
        else writableDatabase.update(table, values, "id = ${item.id}", null)
    }

    fun delete(id: Long, isClass: Boolean) {
        writableDatabase.delete(if (isClass) "classes" else "members", "id = $id", null)
    }

    fun expenses(classId: Long): List<Expense> = readableDatabase.rawQuery(
        "SELECT id, amount, date, note FROM expenses WHERE class_id = $classId ORDER BY date DESC, id DESC", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Expense(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3)))
        }
    }

    fun addExpense(classId: Long, amount: Long, date: String, note: String) {
        val values = ContentValues().apply {
            put("class_id", classId)
            put("amount", amount)
            put("date", date)
            put("note", note.trim())
        }
        writableDatabase.insert("expenses", null, values)
    }

    fun updateExpense(id: Long, amount: Long, date: String, note: String) {
        val values = ContentValues().apply {
            put("amount", amount)
            put("date", date)
            put("note", note.trim())
        }
        writableDatabase.update("expenses", values, "id = $id", null)
    }

    fun deleteExpense(id: Long) {
        writableDatabase.delete("expenses", "id = $id", null)
    }

    fun allClassPayments(classId: Long): List<Pair<Item, Payment>> = readableDatabase.rawQuery(
        "SELECT m.id, m.name, m.number, p.id, p.amount, p.date, p.note, p.receipt_no " +
                "FROM members m JOIN payments p ON m.id = p.member_id " +
                "WHERE m.class_id = $classId ORDER BY p.date DESC, p.id DESC", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val member = Item(c.getLong(0), c.getString(1), c.getString(2))
                val rNo = c.getLong(7)
                val payment = Payment(c.getLong(3), c.getLong(4), c.getString(5), c.getString(6), if (rNo > 0) rNo else c.getLong(3))
                add(Pair(member, payment))
            }
        }
    }
}