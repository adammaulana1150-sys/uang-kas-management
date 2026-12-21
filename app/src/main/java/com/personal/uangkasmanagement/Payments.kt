package com.personal.uangkasmanagement

import android.content.ContentValues
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

data class Dues(val amount: Long, val weekly: Boolean, val start: String)
data class Payment(val id: Long, val amount: Long, val date: String, val note: String) {
    val receipt get() = "KAS-%04d".format(id)
}

fun rupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))
    .apply { maximumFractionDigits = 0 }.format(value)

fun isDate(text: String) = runCatching { LocalDate.parse(text) }.isSuccess

fun Db.dues(classId: Long): Dues =
    readableDatabase.rawQuery("SELECT dues, weekly, start FROM classes WHERE id = $classId", null).use {
        it.moveToFirst()
        Dues(it.getLong(0), it.getInt(1) == 1, it.getString(2))
    }

fun Db.saveDues(classId: Long, dues: Dues) {
    val values = ContentValues().apply {
        put("dues", dues.amount)
        put("weekly", if (dues.weekly) 1 else 0)
        put("start", dues.start)
    }
    writableDatabase.update("classes", values, "id = $classId", null)
}

fun Db.payments(memberId: Long): List<Payment> = readableDatabase.rawQuery(
    "SELECT id, amount, date, note FROM payments WHERE member_id = $memberId ORDER BY date DESC, id DESC", null
).use { c ->
    buildList {
        while (c.moveToNext()) add(Payment(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3)))
    }
}

fun Db.addPayment(memberId: Long, amount: Long, date: String, note: String) {
    val values = ContentValues().apply {
        put("member_id", memberId)
        put("amount", amount)
        put("date", date)
        put("note", note.trim())
    }
    writableDatabase.insert("payments", null, values)
}

fun Db.deletePayment(id: Long) {
    writableDatabase.delete("payments", "id = $id", null)
}

@Composable
fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { text -> onChange(text.filter { it.isDigit() }.take(12)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
fun DuesButton(db: Db, kelas: Item) {
    var show by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val dues = remember(kelas.id, version) { db.dues(kelas.id) }

    OutlinedButton({ show = true }) {
        Text(
            if (dues.amount == 0L) "Atur Iuran"
            else "Iuran: ${rupiah(dues.amount)} / ${if (dues.weekly) "minggu" else "bulan"}"
        )
    }

    if (show) {
        var amount by remember { mutableStateOf(if (dues.amount == 0L) "" else dues.amount.toString()) }
        var weekly by remember { mutableStateOf(dues.weekly) }
        var start by remember { mutableStateOf(dues.start.ifEmpty { LocalDate.now().toString() }) }
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Iuran") },
            text = {
                Column {
                    NumberField(amount, "Jumlah (Rp)") { amount = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(weekly, { weekly = true }, { Text("Mingguan") })
                        FilterChip(!weekly, { weekly = false }, { Text("Bulanan") })
                    }
                    OutlinedTextField(start, { start = it }, label = { Text("Mulai (YYYY-MM-DD)") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        db.saveDues(kelas.id, Dues(amount.toLong(), weekly, start))
                        version++
                        show = false
                    },
                    enabled = (amount.toLongOrNull() ?: 0) > 0 && isDate(start)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ show = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun PaymentScreen(db: Db, kelas: Item, member: Item, onBack: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Payment?>(null) }
    var version by remember { mutableIntStateOf(0) }
    val payments = remember(member.id, version) { db.payments(member.id) }
    val dues = remember(kelas.id) { db.dues(kelas.id) }
    val total = payments.sumOf { it.amount }

    BackHandler(onBack = onBack)

    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
        TextButton(onBack) { Text("< Kembali") }
        Text(member.name, style = MaterialTheme.typography.headlineMedium)
        Text("Total dibayar: ${rupiah(total)}")
        if (dues.amount > 0) {
            val unit = if (dues.weekly) "minggu" else "bulan"
            Text("Cukup untuk ${total / dues.amount} $unit, sisa ${rupiah(total % dues.amount)}")
        }

        LazyColumn(Modifier.weight(1f)) {
            items(payments) { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${p.receipt}  •  ${rupiah(p.amount)}")
                        Text(if (p.note.isEmpty()) p.date else "${p.date}  •  ${p.note}")
                        TextButton({ deleting = p }) { Text("Hapus") }
                    }
                }
            }
        }

        Button({ adding = true }, Modifier.fillMaxWidth()) { Text("Tambah Pembayaran") }
    }

    if (adding) {
        var amount by remember { mutableStateOf(if (dues.amount == 0L) "" else dues.amount.toString()) }
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Pembayaran") },
            text = {
                Column {
                    NumberField(amount, "Jumlah (Rp)") { amount = it }
                    OutlinedTextField(date, { date = it }, label = { Text("Tanggal (YYYY-MM-DD)") })
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        db.addPayment(member.id, amount.toLong(), date, note)
                        version++
                        adding = false
                    },
                    enabled = (amount.toLongOrNull() ?: 0) > 0 && isDate(date)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Batal") } }
        )
    }

    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${p.receipt}?") },
            confirmButton = {
                TextButton({
                    db.deletePayment(p.id)
                    version++
                    deleting = null
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } }
        )
    }
}