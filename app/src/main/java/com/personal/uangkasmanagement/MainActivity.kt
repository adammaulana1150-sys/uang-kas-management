package com.personal.uangkasmanagement

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.uangkasmanagement.ui.theme.UangKasManagementTheme
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Db(applicationContext)
        setContent {
            UangKasManagementTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(db)
                }
            }
        }
    }
}

@Composable
fun App(db: Db) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLocked by remember { mutableStateOf(PinManager.hasPin(context)) }
    var showPinDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                if (PinManager.hasPin(context)) {
                    isLocked = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (isLocked) {
        PinLockScreen(onUnlocked = { isLocked = false })
        return
    }

    var kelas by remember { mutableStateOf<Item?>(null) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var deleting by remember { mutableStateOf<Item?>(null) }
    var member by remember { mutableStateOf<Item?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var selectedTab by remember(kelas?.id) { mutableIntStateOf(0) }
    var showArrearsDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<StatusType?>(null) }

    val list = remember(kelas, version) {
        kelas?.let { db.members(it.id) } ?: db.classes()
    }
    val dues = remember(kelas?.id, version) {
        kelas?.let { db.dues(it.id) } ?: Dues(0, true, "")
    }

    // SAF Launchers
    val exportXlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null && kelas != null) {
            try {
                XlsxExporter.exportClassToUri(context, uri, db, kelas!!, list, dues)
                Toast.makeText(context, "Ekspor Excel berhasil!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal ekspor: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                BackupManager.exportBackup(context, uri, db)
                Toast.makeText(context, "Cadangan data berhasil disimpan!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuat cadangan: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val success = BackupManager.restoreBackup(context, uri, db)
            if (success) {
                version++
                Toast.makeText(context, "Pemulihan data berhasil!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Format file cadangan tidak valid!", Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler(enabled = kelas != null) { kelas = null }
    val selected = member
    if (selected != null) {
        PaymentScreen(db, kelas!!, selected) { member = null }
        return
    }

    Scaffold(
        bottomBar = {
            if (kelas != null) {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Text("👥") },
                        label = { Text("Anggota") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Text("📊") },
                        label = { Text("Tabel") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Text("💸") },
                        label = { Text("Pengeluaran") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Text("📈") },
                        label = { Text("Ringkasan") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Header Top Bar
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    if (kelas != null) {
                        TextButton({ kelas = null }, contentPadding = PaddingValues(0.dp)) { Text("< Kembali") }
                    }
                    Text(kelas?.name ?: "Uang Kas Management", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Row {
                    if (kelas != null) {
                        IconButton(onClick = { showArrearsDialog = true }) {
                            Text("⚠️", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = { exportXlsxLauncher.launch("${kelas!!.name}_Laporan.xlsx") }) {
                            Text("📥", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    var menuExpanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuExpanded = true }) {
                        Text("⚙️", style = MaterialTheme.typography.titleMedium)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Cadangan Data (Backup)") }, onClick = {
                            menuExpanded = false
                            exportBackupLauncher.launch("UangKas_Backup.json")
                        })
                        DropdownMenuItem(text = { Text("Pulihkan Data (Restore)") }, onClick = {
                            menuExpanded = false
                            restoreBackupLauncher.launch("*/*")
                        })
                        DropdownMenuItem(text = { Text(if (PinManager.hasPin(context)) "Ubah / Hapus PIN" else "Pasang PIN Lock") }, onClick = {
                            menuExpanded = false
                            showPinDialog = true
                        })
                    }
                }
            }

            kelas?.let { DuesButton(db, it) }

            if (kelas != null) {
                // Search & Filter controls
                if (selectedTab == 0 || selectedTab == 1) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Cari anggota...") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        if (selectedTab == 1) {
                            var filterExpanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { filterExpanded = true }) {
                                    Text(statusFilter?.name ?: "Filter Status")
                                }
                                DropdownMenu(expanded = filterExpanded, onDismissRequest = { filterExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Semua Status") }, onClick = {
                                        statusFilter = null
                                        filterExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("✓ Lunas") }, onClick = {
                                        statusFilter = StatusType.PAID
                                        filterExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("½ Sebagian") }, onClick = {
                                        statusFilter = StatusType.PARTIAL
                                        filterExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("✗ Belum Bayar") }, onClick = {
                                        statusFilter = StatusType.UNPAID
                                        filterExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("- Belum Tempo") }, onClick = {
                                        statusFilter = StatusType.NOT_DUE
                                        filterExpanded = false
                                    })
                                }
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        val filteredList = remember(list, searchQuery) {
                            if (searchQuery.isBlank()) list
                            else list.filter { it.name.contains(searchQuery, ignoreCase = true) || it.number.contains(searchQuery, ignoreCase = true) }
                        }
                        LazyColumn(Modifier.weight(1f)) {
                            items(filteredList) { item ->
                                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .clickable { member = item }
                                                .padding(8.dp)
                                        ) {
                                            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (item.number.isNotEmpty()) Text("No. ${item.number}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (dues.amount > 0) {
                                            FilledTonalButton(
                                                onClick = {
                                                    db.addPayment(item.id, dues.amount, LocalDate.now().toString(), "Bayar 1 Klik")
                                                    version++
                                                    Toast.makeText(context, "⚡ Pembayaran ${rupiah(dues.amount)} (${item.name}) dicatat!", Toast.LENGTH_SHORT).show()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text("⚡ +${rupiah(dues.amount)}")
                                            }
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        TextButton({ editing = item }) { Text("Ubah") }
                                        TextButton({ deleting = item }) { Text("Hapus") }
                                    }
                                }
                            }
                        }

                        Button({ editing = Item() }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("Tambah Anggota")
                        }
                    }
                    1 -> Box(Modifier.weight(1f)) { PaymentMatrixTable(db, kelas!!.id, list, dues, searchQuery, statusFilter) }
                    2 -> Box(Modifier.weight(1f)) { ExpensesScreen(db, kelas!!.id) }
                    3 -> Box(Modifier.weight(1f)) { SummaryScreen(db, kelas!!.id, list, dues) }
                }
            } else {
                // Class list view
                LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                    items(list) { item ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clickable { kelas = item }
                                        .padding(4.dp)
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val count = db.members(item.id).size
                                    Text("$count Anggota", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton({ editing = item }) { Text("Ubah") }
                                TextButton({ deleting = item }) { Text("Hapus") }
                            }
                        }
                    }
                }

                Button({ editing = Item() }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("Tambah Kelas / Organisasi")
                }
            }
        }
    }

    // Arrears Dialog
    if (showArrearsDialog && kelas != null) {
        AlertDialog(
            onDismissRequest = { showArrearsDialog = false },
            title = { Text("Daftar Tunggakan - ${kelas!!.name}") },
            text = {
                Box(Modifier.height(400.dp)) {
                    ArrearsScreen(db, kelas!!.id, list, dues)
                }
            },
            confirmButton = {
                TextButton({ showArrearsDialog = false }) { Text("Tutup") }
            }
        )
    }

    // PIN Configuration Dialog
    if (showPinDialog) {
        var inputPin by remember { mutableStateOf("") }
        val pinActive = PinManager.hasPin(context)
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (pinActive) "Kelola PIN Lock" else "Pasang PIN Lock Baru") },
            text = {
                Column {
                    Text(if (pinActive) "Masukkan PIN baru atau hapus PIN yang ada." else "Masukkan 4-6 angka PIN untuk mengamankan aplikasi.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inputPin,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) inputPin = it },
                        label = { Text("Angka PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Row {
                    if (pinActive) {
                        TextButton(onClick = {
                            PinManager.clearPin(context)
                            showPinDialog = false
                            Toast.makeText(context, "PIN Lock dihapus!", Toast.LENGTH_SHORT).show()
                        }) { Text("Hapus PIN", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(
                        onClick = {
                            if (inputPin.length >= 4) {
                                PinManager.setPin(context, inputPin)
                                showPinDialog = false
                                Toast.makeText(context, "PIN Lock disimpan!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = inputPin.length >= 4
                    ) { Text("Simpan") }
                }
            },
            dismissButton = { TextButton({ showPinDialog = false }) { Text("Batal") } }
        )
    }

    editing?.let { item ->
        var name by remember { mutableStateOf(item.name) }
        var number by remember { mutableStateOf(item.number) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (kelas == null) "Kelas / Organisasi" else "Anggota") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Nama") })
                    if (kelas != null) {
                        OutlinedTextField(number, { number = it }, label = { Text("Nomor Anggota") })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        db.save(item.copy(name = name, number = number), kelas?.id)
                        version++
                        editing = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton({ editing = null }) { Text("Batal") } }
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${item.name}?") },
            text = { Text("Data yang dihapus (beserta semua pembayaran/pengeluaran terkait) tidak dapat dikembalikan.") },
            confirmButton = {
                TextButton({
                    db.delete(item.id, kelas == null)
                    version++
                    deleting = null
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } }
        )
    }
}