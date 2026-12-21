package com.personal.uangkasmanagement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate

data class PeriodInfo(
    val index: Int,
    val startDate: LocalDate,
    val label: String,
    val dateStr: String,
    val isDue: Boolean
)

enum class StatusType { PAID, PARTIAL, UNPAID, NOT_DUE }

data class CellStatus(
    val type: StatusType,
    val symbol: String,
    val label: String,
    val bgColor: Color,
    val textColor: Color
)

data class MemberArrears(
    val member: Item,
    val totalPaid: Long,
    val arrearsAmount: Long,
    val periodsBehind: Long
)

fun calculatePeriods(dues: Dues, maxCoveredPeriod: Int): List<PeriodInfo> {
    if (dues.amount <= 0 || !isDate(dues.start)) return emptyList()
    val startDate = LocalDate.parse(dues.start)
    val today = LocalDate.now()

    val weekly = dues.weekly
    var dueCount = 0
    var pDate = startDate
    while (!pDate.isAfter(today)) {
        dueCount++
        pDate = if (weekly) startDate.plusWeeks(dueCount.toLong()) else startDate.plusMonths(dueCount.toLong())
    }

    val totalPeriods = maxOf(dueCount, maxCoveredPeriod + 1, 1)

    return (0 until totalPeriods).map { i ->
        val date = if (weekly) startDate.plusWeeks(i.toLong()) else startDate.plusMonths(i.toLong())
        val isDue = !date.isAfter(today)
        val periodLabel = if (weekly) "M${i + 1}" else "B${i + 1}"
        val dateStr = "%02d/%02d".format(date.dayOfMonth, date.monthValue)
        PeriodInfo(i, date, periodLabel, dateStr, isDue)
    }
}

fun getCellStatus(totalPaid: Long, duesAmount: Long, periodIndex: Int, isDue: Boolean): CellStatus {
    if (duesAmount <= 0) {
        return CellStatus(StatusType.NOT_DUE, "-", "", Color(0xFFF5F5F5), Color(0xFF757575))
    }
    val paidForThisPeriod = maxOf(0L, minOf(duesAmount, totalPaid - periodIndex * duesAmount))
    return when {
        paidForThisPeriod >= duesAmount -> CellStatus(
            StatusType.PAID,
            "✓",
            "Lunas",
            Color(0xFFE8F5E9),
            Color(0xFF2E7D32)
        )
        paidForThisPeriod > 0 -> CellStatus(
            StatusType.PARTIAL,
            "½",
            rupiah(paidForThisPeriod),
            Color(0xFFFFF8E1),
            Color(0xFFF57F17)
        )
        isDue -> CellStatus(
            StatusType.UNPAID,
            "✗",
            "Belum",
            Color(0xFFFFEBEE),
            Color(0xFFC62828)
        )
        else -> CellStatus(
            StatusType.NOT_DUE,
            "-",
            "",
            Color(0xFFF5F5F5),
            Color(0xFF757575)
        )
    }
}

fun calculateArrears(db: Db, members: List<Item>, dues: Dues): List<MemberArrears> {
    if (dues.amount <= 0 || !isDate(dues.start)) return emptyList()
    val startDate = LocalDate.parse(dues.start)
    val today = LocalDate.now()

    var dueCount = 0
    var pDate = startDate
    val weekly = dues.weekly
    while (!pDate.isAfter(today)) {
        dueCount++
        pDate = if (weekly) startDate.plusWeeks(dueCount.toLong()) else startDate.plusMonths(dueCount.toLong())
    }

    val totalDueAmount = dueCount * dues.amount

    return members.mapNotNull { m ->
        val totalPaid = db.payments(m.id).sumOf { it.amount }
        val arrears = maxOf(0L, totalDueAmount - totalPaid)
        if (arrears > 0) {
            val periodsBehind = (arrears + dues.amount - 1) / dues.amount
            MemberArrears(m, totalPaid, arrears, periodsBehind)
        } else null
    }
}

@Composable
fun LegendItem(symbol: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(symbol, fontWeight = FontWeight.Bold, color = color, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun PaymentMatrixTable(db: Db, classId: Long, members: List<Item>, dues: Dues, searchQuery: String = "", selectedStatusFilter: StatusType? = null) {
    if (dues.amount <= 0 || !isDate(dues.start)) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                "Atur iuran dan tanggal mulai terlebih dahulu untuk melihat tabel pembayaran.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val filteredMembers = remember(members, searchQuery) {
        if (searchQuery.isBlank()) members
        else members.filter { it.name.contains(searchQuery, ignoreCase = true) || it.number.contains(searchQuery, ignoreCase = true) }
    }

    if (filteredMembers.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(if (searchQuery.isBlank()) "Belum ada anggota di kelas ini." else "Tidak ada anggota yang cocok dengan pencarian.")
        }
        return
    }

    val memberPayments = remember(members, classId) {
        members.associate { m -> m.id to db.payments(m.id).sumOf { it.amount } }
    }

    val maxCoveredPeriod = remember(memberPayments, dues.amount) {
        memberPayments.values.maxOfOrNull { total ->
            if (total > 0 && dues.amount > 0) ((total - 1) / dues.amount).toInt() else -1
        } ?: -1
    }

    val periods = remember(dues, maxCoveredPeriod) {
        calculatePeriods(dues, maxCoveredPeriod)
    }

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendItem("✓", "Lunas", Color(0xFF2E7D32))
            LegendItem("½", "Sebagian", Color(0xFFF57F17))
            LegendItem("✗", "Belum", Color(0xFFC62828))
            LegendItem("-", "Belum Tempo", Color(0xFF757575))
        }

        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(100.dp)) {
                Box(
                    Modifier
                        .height(44.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Nama",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(verticalScrollState)
                ) {
                    filteredMembers.forEach { member ->
                        Box(
                            Modifier
                                .height(44.dp)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                member.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                Row {
                    periods.forEach { period ->
                        Box(
                            Modifier
                                .width(64.dp)
                                .height(44.dp)
                                .background(if (period.isDue) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    period.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    period.dateStr,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(verticalScrollState)
                ) {
                    filteredMembers.forEach { member ->
                        val totalPaid = memberPayments[member.id] ?: 0L
                        Row {
                            periods.forEach { period ->
                                val status = getCellStatus(totalPaid, dues.amount, period.index, period.isDue)
                                val matchesFilter = selectedStatusFilter == null || status.type == selectedStatusFilter
                                val cellBg = if (matchesFilter) status.bgColor else status.bgColor.copy(alpha = 0.3f)

                                Box(
                                    Modifier
                                        .width(64.dp)
                                        .height(44.dp)
                                        .background(cellBg)
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            status.symbol,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (matchesFilter) status.textColor else status.textColor.copy(alpha = 0.4f)
                                        )
                                        if (status.label.isNotEmpty() && status.type == StatusType.PARTIAL) {
                                            Text(
                                                status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (matchesFilter) status.textColor else status.textColor.copy(alpha = 0.4f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArrearsScreen(db: Db, classId: Long, members: List<Item>, dues: Dues) {
    val context = LocalContext.current
    if (dues.amount <= 0 || !isDate(dues.start)) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                "Atur iuran dan tanggal mulai terlebih dahulu untuk melihat daftar tunggakan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val arrearsList = remember(members, classId, dues) {
        calculateArrears(db, members, dues)
    }

    val totalArrears = remember(arrearsList) { arrearsList.sumOf { it.arrearsAmount } }
    val unit = if (dues.weekly) "minggu" else "bulan"

    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Card(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (totalArrears > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Total Tunggakan Kelas",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    rupiah(totalArrears),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (totalArrears > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    if (totalArrears > 0) "${arrearsList.size} anggota menunggak" else "Semua anggota lunas!",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (arrearsList.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Tidak ada anggota yang menunggak 🎉", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(arrearsList) { item ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Menunggak ${item.periodsBehind} $unit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    "Total dibayar: ${rupiah(item.totalPaid)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    rupiah(item.arrearsAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                IconButton(onClick = {
                                    val msg = "PENGINGAT TUNGGAKAN IURAN\nNama: ${item.member.name}\nMenunggak: ${item.periodsBehind} $unit\nTotal Tunggakan: ${rupiah(item.arrearsAmount)}"
                                    shareText(context, msg, item.member.number)
                                }) {
                                    Text("💬", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}