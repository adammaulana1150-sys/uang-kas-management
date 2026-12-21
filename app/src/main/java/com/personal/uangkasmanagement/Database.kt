package com.personal.uangkasmanagement

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Item(val id: Long = 0, val name: String = "", val number: String = "")

class Db(context: Context) : SQLiteOpenHelper(context, "uangkas.db", null, 2) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE classes (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
        db.execSQL("CREATE TABLE members (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE, " +
                "name TEXT NOT NULL, number TEXT NOT NULL)")
        onUpgrade(db, 1, 2)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("ALTER TABLE classes ADD COLUMN dues INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE classes ADD COLUMN weekly INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE classes ADD COLUMN start TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "member_id INTEGER NOT NULL REFERENCES members(id) ON DELETE CASCADE, " +
            "amount INTEGER NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL)")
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
}