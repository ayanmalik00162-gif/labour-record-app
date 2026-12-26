package com.madni.labourrecord.ui.screens.workers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.AttendanceAuditLogEntity
import com.madni.labourrecord.data.local.WageHistoryEntity
import com.madni.labourrecord.data.local.WorkerEntity
import com.madni.labourrecord.domain.model.TransactionLedgerRow
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.EmptyStateView
import com.madni.labourrecord.ui.components.WorkerTypeChip
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters

@Composable
fun WorkerProfileScreen(
    worker: WorkerEntity?,
    ledger: List<TransactionLedgerRow>,
    wageHistory: List<WageHistoryEntity>,
    auditLogs: List<AttendanceAuditLogEntity>,
    currencySymbol: String,
    onBack: () -> Unit,
    onEditWorker: (Long) -> Unit,
    onMarkAttendance: () -> Unit,
    onRecordPayment: (Long) -> Unit,
    onGeneratePdf: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    if (worker == null) {
        Scaffold(topBar = { BrandTopAppBar(title = strings.workerProfile, onBack = onBack) }) { p ->
            EmptyStateView(strings.noData, Icons.Default.PersonOff, Modifier.padding(p))
        }
        return
    }

    val totalDaysScaled = ledger.filter { it.isAttendance }.sumOf { it.daysScaled }
    val totalOtMinutes = ledger.filter { it.isAttendance }.sumOf { it.overtimeMinutes }
    val totalEarnedPaisa = ledger.filter { it.isAttendance }.sumOf { it.totalEarningsPaisa }
    val totalPaidPaisa = ledger.filter { !it.isAttendance }.sumOf { it.paymentAmountPaisa }
    val balancePaisa = totalEarnedPaisa - totalPaidPaisa

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = worker.fullName,
                subtitle = "${strings.workerProfile} • ${Formatters.formatCurrency(worker.dailyWagePaisa, currencySymbol)}/day",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onEditWorker(worker.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = Color.White)
                    }
                    IconButton(onClick = { onGeneratePdf(worker.id) }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = strings.pdfReports, tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Worker Header Summary Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(worker.fullName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${strings.joiningDate}: ${Formatters.formatDisplayDate(worker.joiningDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!worker.mobileNumber.isNullOrBlank()) {
                                Text(
                                    worker.mobileNumber,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        WorkerTypeChip(worker.workerType, worker.isActive)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProfileStat(strings.totalDaysWorked, Formatters.formatDays(totalDaysScaled))
                        ProfileStat(strings.overtime, Formatters.formatHoursLabel(totalOtMinutes, strings.isUrdu))
                        ProfileStat(strings.totalEarned, Formatters.formatCurrency(totalEarnedPaisa, currencySymbol), BrandForestGreen)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProfileStat(strings.totalPaid, Formatters.formatCurrency(totalPaidPaisa, currencySymbol), BrandEmerald)
                        ProfileStat(
                            strings.remainingBalance,
                            Formatters.formatCurrency(balancePaisa, currencySymbol),
                            if (balancePaisa > 0L) BrandRed else BrandDarkGreen
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onMarkAttendance,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.attendance, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { onRecordPayment(worker.id) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                        ) {
                            Icon(Icons.Default.Paid, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.payments, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.transactionHistory) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.wageHistory) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.editHistory) })
            }

            when (selectedTab) {
                0 -> {
                    if (ledger.isEmpty()) {
                        EmptyStateView(strings.noData, Icons.Default.ReceiptLong)
                    } else {
                        // Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BrandForestGreen)
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(strings.date, Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Text("${strings.workingDays}/${strings.overtime}", Modifier.weight(0.9f), style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
                            Text(strings.wage, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
                            Text(strings.payment, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
                            Text(strings.balance, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End)
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(ledger, key = { it.id }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (row.isAttendance) MaterialTheme.colorScheme.surface else BrandMintSoft.copy(alpha = 0.6f))
                                        .padding(horizontal = 8.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1.2f)) {
                                        Text(
                                            Formatters.formatDisplayDate(row.date),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        if (!row.isAttendance && row.paymentMethod != null) {
                                            Text(
                                                "${row.paymentMethod} • ${row.paymentType ?: ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandEmerald
                                            )
                                        }
                                    }
                                    Text(
                                        if (row.isAttendance) {
                                            val ot = if (row.overtimeMinutes > 0) " +${Formatters.formatHours(row.overtimeMinutes)}h" else ""
                                            "${Formatters.formatDays(row.daysScaled)}d$ot"
                                        } else "-",
                                        Modifier.weight(0.9f),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center
                                    )
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            if (row.isAttendance) Formatters.formatCurrency(row.totalEarningsPaisa, "") else "-",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = BrandDarkGreen
                                        )
                                        if (row.isAttendance) {
                                            Text(
                                                "@${Formatters.formatCurrency(row.dailyWageSnapshotPaisa, "")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        if (!row.isAttendance) Formatters.formatCurrency(row.paymentAmountPaisa, "") else "-",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BrandEmerald,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        Formatters.formatCurrency(row.runningBalancePaisa, ""),
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (row.runningBalancePaisa > 0L) BrandRed else BrandDarkGreen,
                                        textAlign = TextAlign.End
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
                1 -> {
                    if (wageHistory.isEmpty()) {
                        EmptyStateView(strings.noData, Icons.Default.History)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(wageHistory, key = { it.id }) { h ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                Formatters.formatDisplayDate(h.effectiveDate),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                h.reason ?: "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            if (h.previousDailyWagePaisa > 0L) {
                                                "${Formatters.formatCurrency(h.previousDailyWagePaisa, currencySymbol)} → ${Formatters.formatCurrency(h.newDailyWagePaisa, currencySymbol)}"
                                            } else {
                                                Formatters.formatCurrency(h.newDailyWagePaisa, currencySymbol)
                                            },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = BrandDarkGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (auditLogs.isEmpty()) {
                        EmptyStateView(strings.noData, Icons.Default.EditNote)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(auditLogs, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(Formatters.formatDisplayDate(log.date), style = MaterialTheme.typography.labelLarge)
                                            Text(Formatters.formatTimestamp(log.editedAt), style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text(
                                            "${strings.workingDays}: ${Formatters.formatDays(log.previousDaysScaled)} → ${Formatters.formatDays(log.newDaysScaled)}  |  ${strings.totalWage}: ${Formatters.formatCurrency(log.previousTotalPaisa, currencySymbol)} → ${Formatters.formatCurrency(log.newTotalPaisa, currencySymbol)}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (!log.reason.isNullOrBlank()) {
                                            Text(log.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ProfileStat(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}
