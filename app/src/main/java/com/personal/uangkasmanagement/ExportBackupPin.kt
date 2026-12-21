package com.personal.uangkasmanagement

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxExporter {
    fun exportClassToUri(context: Context, uri: Uri, db: Db, kelas: Item, members: List<Item>, dues: Dues) {
        val payments = db.allClassPayments(kelas.id)
        val expenses = db.expenses(kelas.id)
        val totalCollected = payments.sumOf { it.second.amount }
        val totalSpent = expenses.sumOf { it.amount }
        val balance = totalCollected - totalSpent

        context.contentResolver.openOutputStream(uri)?.use { out ->
            ZipOutputStream(out).use { zip ->
                fun addEntry(name: String, content: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                addEntry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""")

                addEntry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""")

                addEntry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ringkasan &amp; Anggota" sheetId="1" r:id="rId1"/>
    <sheet name="Pembayaran" sheetId="2" r:id="rId2"/>
    <sheet name="Pengeluaran" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>""")

                addEntry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
</Relationships>""")

                // Sheet 1: Ringkasan & Anggota
                val s1 = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                s1.append("""<row r="1"><c r="A1" t="inlineStr"><is><t>Laporan Kelas: ${kelas.name}</t></is></c></row>""")
                s1.append("""<row r="2"><c r="A2" t="inlineStr"><is><t>Total Terkumpul:</t></is></c><c r="B2"><v>$totalCollected</v></c></row>""")
                s1.append("""<row r="3"><c r="A3" t="inlineStr"><is><t>Total Terpakai:</t></is></c><c r="B3"><v>$totalSpent</v></c></row>""")
                s1.append("""<row r="4"><c r="A4" t="inlineStr"><is><t>Saldo Kas:</t></is></c><c r="B4"><v>$balance</v></c></row>""")
                s1.append("""<row r="5"/>""")
                s1.append("""<row r="6"><c r="A6" t="inlineStr"><is><t>No</t></is></c><c r="B6" t="inlineStr"><is><t>Nama Anggota</t></is></c><c r="C6" t="inlineStr"><is><t>Nomor Anggota</t></is></c></row>""")
                members.forEachIndexed { i, m ->
                    s1.append("""<row r="${i + 7}"><c r="A${i + 7}"><v>${i + 1}</v></c><c r="B${i + 7}" t="inlineStr"><is><t>${m.name}</t></is></c><c r="C${i + 7}" t="inlineStr"><is><t>${m.number}</t></is></c></row>""")
                }
                s1.append("""</sheetData></worksheet>""")
                addEntry("xl/worksheets/sheet1.xml", s1.toString())

                // Sheet 2: Pembayaran
                val s2 = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                s2.append("""<row r="1"><c r="A1" t="inlineStr"><is><t>No. Resi</t></is></c><c r="B1" t="inlineStr"><is><t>Nama Anggota</t></is></c><c r="C1" t="inlineStr"><is><t>Jumlah (Rp)</t></is></c><c r="D1" t="inlineStr"><is><t>Tanggal</t></is></c><c r="E1" t="inlineStr"><is><t>Catatan</t></is></c></row>""")
                payments.forEachIndexed { i, (m, p) ->
                    val row = i + 2
                    s2.append("""<row r="$row"><c r="A$row" t="inlineStr"><is><t>${p.receipt}</t></is></c><c r="B$row" t="inlineStr"><is><t>${m.name}</t></is></c><c r="C$row"><v>${p.amount}</v></c><c r="D$row" t="inlineStr"><is><t>${p.date}</t></is></c><c r="E$row" t="inlineStr"><is><t>${p.note}</t></is></c></row>""")
                }
                s2.append("""</sheetData></worksheet>""")
                addEntry("xl/worksheets/sheet2.xml", s2.toString())

                // Sheet 3: Pengeluaran
                val s3 = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                s3.append("""<row r="1"><c r="A1" t="inlineStr"><is><t>ID</t></is></c><c r="B1" t="inlineStr"><is><t>Jumlah (Rp)</t></is></c><c r="C1" t="inlineStr"><is><t>Tanggal</t></is></c><c r="D1" t="inlineStr"><is><t>Keterangan</t></is></c></row>""")
                expenses.forEachIndexed { i, e ->
                    val row = i + 2
                    s3.append("""<row r="$row"><c r="A$row"><v>${e.id}</v></c><c r="B$row"><v>${e.amount}</v></c><c r="C$row" t="inlineStr"><is><t>${e.date}</t></is></c><c r="D$row" t="inlineStr"><is><t>${e.note}</t></is></c></row>""")
                }
                s3.append("""</sheetData></worksheet>""")
                addEntry("xl/worksheets/sheet3.xml", s3.toString())
            }
        }
    }
}

object BackupManager {
    fun exportBackup(context: Context, uri: Uri, db: Db) {
        val root = JSONObject()
        root.put("app", "UangKasManagement")
        root.put("version", 3)

        val classesArray = JSONArray()
        val classes = db.classes()
        for (c in classes) {
            val dues = db.dues(c.id)
            val cObj = JSONObject()
            cObj.put("id", c.id)
            cObj.put("name", c.name)
            cObj.put("dues", dues.amount)
            cObj.put("weekly", dues.weekly)
            cObj.put("start", dues.start)

            val membersArray = JSONArray()
            val members = db.members(c.id)
            for (m in members) {
                val mObj = JSONObject()
                mObj.put("id", m.id)
                mObj.put("name", m.name)
                mObj.put("number", m.number)

                val paymentsArray = JSONArray()
                val payments = db.payments(m.id)
                for (p in payments) {
                    val pObj = JSONObject()
                    pObj.put("id", p.id)
                    pObj.put("amount", p.amount)
                    pObj.put("date", p.date)
                    pObj.put("note", p.note)
                    pObj.put("receipt_no", p.receiptNo)
                    paymentsArray.put(pObj)
                }
                mObj.put("payments", paymentsArray)
                membersArray.put(mObj)
            }
            cObj.put("members", membersArray)

            val expensesArray = JSONArray()
            val expenses = db.expenses(c.id)
            for (e in expenses) {
                val eObj = JSONObject()
                eObj.put("id", e.id)
                eObj.put("amount", e.amount)
                eObj.put("date", e.date)
                eObj.put("note", e.note)
                expensesArray.put(eObj)
            }
            cObj.put("expenses", expensesArray)

            classesArray.put(cObj)
        }
        root.put("classes", classesArray)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        }
    }

    fun restoreBackup(context: Context, uri: Uri, db: Db): Boolean {
        val jsonStr = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader().readText()
        } ?: return false

        return try {
            val root = JSONObject(jsonStr)
            if (!root.has("app") || root.getString("app") != "UangKasManagement") return false
            val classesArray = root.getJSONArray("classes")

            val wdb = db.writableDatabase
            wdb.beginTransaction()
            try {
                wdb.delete("payments", null, null)
                wdb.delete("expenses", null, null)
                wdb.delete("members", null, null)
                wdb.delete("classes", null, null)
                wdb.delete("receipt_seq", null, null)

                var maxReceiptNo = 0L

                for (i in 0 until classesArray.length()) {
                    val cObj = classesArray.getJSONObject(i)
                    val cId = cObj.getLong("id")
                    val cName = cObj.getString("name")
                    val duesAmount = cObj.optLong("dues", 0L)
                    val weekly = cObj.optBoolean("weekly", true)
                    val start = cObj.optString("start", "")

                    val cvClass = ContentValues().apply {
                        put("id", cId)
                        put("name", cName)
                        put("dues", duesAmount)
                        put("weekly", if (weekly) 1 else 0)
                        put("start", start)
                    }
                    wdb.insert("classes", null, cvClass)

                    val membersArray = cObj.optJSONArray("members") ?: JSONArray()
                    for (j in 0 until membersArray.length()) {
                        val mObj = membersArray.getJSONObject(j)
                        val mId = mObj.getLong("id")
                        val mName = mObj.getString("name")
                        val mNumber = mObj.optString("number", "")

                        val cvMem = ContentValues().apply {
                            put("id", mId)
                            put("class_id", cId)
                            put("name", mName)
                            put("number", mNumber)
                        }
                        wdb.insert("members", null, cvMem)

                        val paymentsArray = mObj.optJSONArray("payments") ?: JSONArray()
                        for (k in 0 until paymentsArray.length()) {
                            val pObj = paymentsArray.getJSONObject(k)
                            val pId = pObj.getLong("id")
                            val pAmount = pObj.getLong("amount")
                            val pDate = pObj.getString("date")
                            val pNote = pObj.optString("note", "")
                            val rNo = pObj.optLong("receipt_no", pId)
                            if (rNo > maxReceiptNo) maxReceiptNo = rNo

                            val cvPay = ContentValues().apply {
                                put("id", pId)
                                put("member_id", mId)
                                put("amount", pAmount)
                                put("date", pDate)
                                put("note", pNote)
                                put("receipt_no", rNo)
                            }
                            wdb.insert("payments", null, cvPay)
                        }
                    }

                    val expensesArray = cObj.optJSONArray("expenses") ?: JSONArray()
                    for (e in 0 until expensesArray.length()) {
                        val eObj = expensesArray.getJSONObject(e)
                        val eId = eObj.getLong("id")
                        val eAmount = eObj.getLong("amount")
                        val eDate = eObj.getString("date")
                        val eNote = eObj.optString("note", "")

                        val cvExp = ContentValues().apply {
                            put("id", eId)
                            put("class_id", cId)
                            put("amount", eAmount)
                            put("date", eDate)
                            put("note", eNote)
                        }
                        wdb.insert("expenses", null, cvExp)
                    }
                }

                if (maxReceiptNo > 0) {
                    val cvSeq = ContentValues().apply { put("seq", maxReceiptNo) }
                    wdb.insert("receipt_seq", null, cvSeq)
                }

                wdb.setTransactionSuccessful()
                true
            } finally {
                wdb.endTransaction()
            }
        } catch (_: Exception) {
            false
        }
    }
}

object PinManager {
    private const val PREFS = "uangkas_pin_prefs"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_SALT = "pin_salt"

    fun hasPin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.contains(KEY_PIN_HASH)
    }

    fun setPin(context: Context, pin: String) {
        val salt = System.currentTimeMillis().toString()
        val hash = hashPin(pin, salt)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PIN_HASH, hash)
            .putString(KEY_SALT, salt)
            .apply()
    }

    fun clearPin(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return true
        val salt = prefs.getString(KEY_SALT, "") ?: ""
        return hashPin(pin, salt) == storedHash
    }

    private fun hashPin(pin: String, salt: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest((pin + salt).toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun PinLockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text("Uang Kas Management", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text("Masukkan PIN untuk membuka aplikasi", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = pin,
                onValueChange = { input ->
                    if (input.length <= 6 && input.all { it.isDigit() }) {
                        pin = input
                        error = false
                    }
                },
                label = { Text("PIN") },
                isError = error,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )

            if (error) {
                Text("PIN salah!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (PinManager.verifyPin(context, pin)) {
                        onUnlocked()
                    } else {
                        error = true
                    }
                },
                modifier = Modifier.fillMaxWidth(0.6f)
            ) {
                Text("Buka")
            }
        }
    }
}