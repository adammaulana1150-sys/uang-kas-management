package com.personal.uangkasmanagement

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Db(applicationContext)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { App(db) }
            }
        }
    }
}

@Composable
fun App(db: Db) {
    var kelas by remember { mutableStateOf<Item?>(null) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var deleting by remember { mutableStateOf<Item?>(null) }
    var member by remember { mutableStateOf<Item?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var selectedTab by remember(kelas?.id) { mutableIntStateOf(0) }

    val list = remember(kelas, version) {
        kelas?.let { db.members(it.id) } ?: db.classes()
    }
    val dues = remember(kelas?.id, version) {
        kelas?.let { db.dues(it.id) } ?: Dues(0, true, "")
    }

    BackHandler(enabled = kelas != null) { kelas = null }
    val selected = member
    if (selected != null) {
        PaymentScreen(db, kelas!!, selected) { member = null }
        return
    }

    Column(Modifier.safeDrawingPadding().padding(16.dp)) {
        if (kelas != null) TextButton({ kelas = null }) { Text("< Kembali") }
        Text(kelas?.name ?: "Uang Kas", style = MaterialTheme.typography.headlineMedium)
        kelas?.let { DuesButton(db, it) }

        if (kelas != null) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Anggota") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Matriks") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Tunggakan") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(Modifier.weight(1f)) {
                        items(list) { item ->
                            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(
                                        Modifier.weight(1f)
                                            .clickable { member = item }
                                            .padding(8.dp)
                                    ) {
                                        Text(item.name)
                                        if (item.number.isNotEmpty()) Text("No. ${item.number}")
                                    }
                                    TextButton({ editing = item }) { Text("Ubah") }
                                    TextButton({ deleting = item }) { Text("Hapus") }
                                }
                            }
                        }
                    }

                    Button({ editing = Item() }, Modifier.fillMaxWidth()) {
                        Text("Tambah Anggota")
                    }
                }
                1 -> Box(Modifier.weight(1f)) { PaymentMatrixTable(db, kelas!!.id, list, dues) }
                2 -> Box(Modifier.weight(1f)) { ArrearsScreen(db, kelas!!.id, list, dues) }
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(list) { item ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier.weight(1f)
                                    .clickable { kelas = item }
                                    .padding(8.dp)
                            ) {
                                Text(item.name)
                                if (item.number.isNotEmpty()) Text("No. ${item.number}")
                            }
                            TextButton({ editing = item }) { Text("Ubah") }
                            TextButton({ deleting = item }) { Text("Hapus") }
                        }
                    }
                }
            }

            Button({ editing = Item() }, Modifier.fillMaxWidth()) {
                Text("Tambah Kelas")
            }
        }
    }

    editing?.let { item ->
        var name by remember { mutableStateOf(item.name) }
        var number by remember { mutableStateOf(item.number) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (kelas == null) "Kelas" else "Anggota") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Nama") })
                    if (kelas != null) {
                        OutlinedTextField(number, { number = it }, label = { Text("Nomor") })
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
            text = { Text("Data yang dihapus tidak bisa dikembalikan.") },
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