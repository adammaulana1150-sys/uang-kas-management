package com.personal.uangkasmanagement

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun ExpensesScreen(db: Db, classId: Long) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var deleting by remember { mutableStateOf<Expense?>(null) }
    var version by remember { mutableIntStateOf(0) }

    val expenses = remember(classId, version) { db.expenses(classId) }
    val totalSpent = expenses.sumOf { it.amount }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Card(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Total Pengeluaran Kelas", style = MaterialTheme.typography.labelMedium)
                Text(
                    rupiah(totalSpent),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (expenses.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Belum ada pengeluaran dicatat.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(expenses) { exp ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(exp.note.ifEmpty { "Pengeluaran" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(rupiah(exp.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                            Text("Tanggal: ${exp.date}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton({ editing = exp }) { Text("Ubah") }
                                TextButton({ deleting = exp }) { Text("Hapus") }
                            }
                        }
                    }
                }
            }
        }

        Button({ adding = true }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Tambah Pengeluaran")
        }
    }

    if (adding) {
        var amount by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Pengeluaran Baru") },
            text = {
                Column {
                    NumberField(amount, "Jumlah (Rp)") { amount = it }
                    OutlinedTextField(date, { date = it }, label = { Text("Tanggal (YYYY-MM-DD)") })
                    OutlinedTextField(note, { note = it }, label = { Text("Keterangan / Catatan") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        db.addExpense(classId, amount.toLong(), date, note)
                        version++
                        adding = false
                    },
                    enabled = (amount.toLongOrNull() ?: 0) > 0 && isDate(date)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Batal") } }
        )
    }

    editing?.let { exp ->
        var amount by remember { mutableStateOf(exp.amount.toString()) }
        var date by remember { mutableStateOf(exp.date) }
        var note by remember { mutableStateOf(exp.note) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Ubah Pengeluaran") },
            text = {
                Column {
                    NumberField(amount, "Jumlah (Rp)") { amount = it }
                    OutlinedTextField(date, { date = it }, label = { Text("Tanggal (YYYY-MM-DD)") })
                    OutlinedTextField(note, { note = it }, label = { Text("Keterangan / Catatan") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        db.updateExpense(exp.id, amount.toLong(), date, note)
                        version++
                        editing = null
                    },
                    enabled = (amount.toLongOrNull() ?: 0) > 0 && isDate(date)
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ editing = null }) { Text("Batal") } }
        )
    }

    deleting?.let { exp ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus Pengeluaran?") },
            text = { Text("Pengeluaran sebesar ${rupiah(exp.amount)} akan dihapus.") },
            confirmButton = {
                TextButton({
                    db.deleteExpense(exp.id)
                    version++
                    deleting = null
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } }
        )
    }
}

@Composable
fun SummaryScreen(db: Db, classId: Long, members: List<Item>, dues: Dues) {
    val totalCollected = remember(classId, members) {
        members.sumOf { m -> db.payments(m.id).sumOf { p -> p.amount } }
    }
    val totalSpent = remember(classId) {
        db.expenses(classId).sumOf { it.amount }
    }
    val balance = totalCollected - totalSpent

    val arrearsList = remember(members, dues) { calculateArrears(db, members, dues) }
    val totalArrears = remember(arrearsList) { arrearsList.sumOf { it.arrearsAmount } }

    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Saldo Kas Saat Ini", style = MaterialTheme.typography.labelMedium)
                    Text(
                        rupiah(balance),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Total Terkumpul", style = MaterialTheme.typography.labelSmall)
                        Text(rupiah(totalCollected), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Total Terpakai", style = MaterialTheme.typography.labelSmall)
                        Text(rupiah(totalSpent), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Statistik & Ringkasan Kelas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Jumlah Anggota: ${members.size} orang")
                    Text("Iuran: ${if (dues.amount > 0) "${rupiah(dues.amount)} / ${if (dues.weekly) "minggu" else "bulan"}" else "Belum diatur"}")
                    Text("Tanggal Mulai: ${dues.start.ifEmpty { "-" }}")
                    Text("Total Tunggakan: ${rupiah(totalArrears)} (${arrearsList.size} anggota)")
                }
            }
        }
    }
}