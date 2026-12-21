package com.personal.uangkasmanagement

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

data class Dues(val amount: Long, val weekly: Boolean, val start: String)
data class Payment(
    val id: Long,
    val amount: Long,
    val date: String,
    val note: String,
    val receiptNo: Long = id
) {
    val receipt get() = "KAS-%04d".format(if (receiptNo > 0) receiptNo else id)
}

fun rupiah(value: Long): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))
    .apply { maximumFractionDigits = 0 }.format(value)

fun isDate(text: String) = runCatching { LocalDate.parse(text) }.isSuccess

fun shareText(context: Context, text: String, recipientPhone: String = "") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        if (recipientPhone.isNotBlank()) {
            val cleanPhone = recipientPhone.replace(Regex("[^0-9]"), "")
            `package` = "com.whatsapp"
            putExtra("jid", "$cleanPhone@s.whatsapp.net")
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(fallback, "Bagikan via"))
    }
}

fun Db.dues(classId: Long): Dues =
    readableDatabase.rawQuery("SELECT dues, weekly, start FROM classes WHERE id = $classId", null).use {
        if (it.moveToFirst()) Dues(it.getLong(0), it.getInt(1) == 1, it.getString(2))
        else Dues(0, true, "")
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
    "SELECT id, amount, date, note, receipt_no FROM payments WHERE member_id = $memberId ORDER BY date DESC, id DESC", null
).use { c ->
    buildList {
        while (c.moveToNext()) {
            val rNo = c.getLong(4)
            add(Payment(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), if (rNo > 0) rNo else c.getLong(0)))
        }
    }
}

fun Db.addPayment(memberId: Long, amount: Long, date: String, note: String) {
    val nextSeq = writableDatabase.insert("receipt_seq", null, ContentValues()).let { seq ->
        if (seq != -1L) seq else (readableDatabase.rawQuery("SELECT MAX(id) FROM payments", null).use { if (it.moveToFirst()) it.getLong(0) + 1 else 1 })
    }
    val values = ContentValues().apply {
        put("member_id", memberId)
        put("amount", amount)
        put("date", date)
        put("note", note.trim())
        put("receipt_no", nextSeq)
    }
    writableDatabase.insert("payments", null, values)
}

fun Db.updatePayment(id: Long, amount: Long, date: String, note: String) {
    val values = ContentValues().apply {
        put("amount", amount)
        put("date", date)
        put("note", note.trim())
    }
    writableDatabase.update("payments", values, "id = $id", null)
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
    var editingPayment by remember { mutableStateOf<Payment?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Payment?>(null) }
    var version by remember { mutableIntStateOf(0) }
    val payments = remember(member.id, version) { db.payments(member.id) }
    val dues = remember(kelas.id) { db.dues(kelas.id) }
    val total = payments.sumOf { it.amount }
    val context = LocalContext.current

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
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.receipt}  •  ${rupiah(p.amount)}", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = {
                                val msg = "TANDA TERIMA KAS\nNomor: ${p.receipt}\nNama: ${member.name}\nJumlah: ${rupiah(p.amount)}\nTanggal: ${p.date}\nKeterangan: ${p.note.ifEmpty { "-" }}"
                                shareText(context, msg, member.number)
                            }) {
                                Text("💬", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        Text(if (p.note.isEmpty()) p.date else "${p.date}  •  ${p.note}")
                        Row {
                            TextButton({ editingPayment = p }) { Text("Ubah") }
                            TextButton({ deleting = p }) { Text("Hapus") }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dues.amount > 0) {
                Button(
                    onClick = {
                        db.addPayment(member.id, dues.amount, LocalDate.now().toString(), "Bayar 1 Klik")
                        version++
                        Toast.makeText(context, "⚡ Pembayaran ${rupiah(dues.amount)} dicatat!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Text("⚡ Bayar 1x (${rupiah(dues.amount)})")
                }
            }
            OutlinedButton(
                onClick = { adding = true },
                modifier = if (dues.amount > 0) Modifier.weight(1f) else Modifier.fillMaxWidth()
            ) {
                Text("Tambah Manual")
            }
        }
    }

    if (adding) {
        var amount by remember { mutableStateOf(if (dues.amount == 0L) "" else dues.amount.toString()) }
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Pembayaran Baru") },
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

    editingPayment?.let { p ->
        var amount by remember { mutableStateOf(p.amount.toString()) }
        var date by remember { mutableStateOf(p.date) }
        var note by remember { mutableStateOf(p.note) }
        AlertDialog(
            onDismissRequest = { editingPayment = null },
            title = { Text("Ubah ${p.receipt}") },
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
                        db.updatePayment(p.id, amount.toLong(), date, note)
                        version++
                        editingPayment = null
                    },
                    enabled = (amount.toLongOrNull() ?: 0) > 0 && isDate(date)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ editingPayment = null }) { Text("Batal") } }
        )
    }

    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${p.receipt}?") },
            text = { Text("Data pembayaran ini akan dihapus secara permanen.") },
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