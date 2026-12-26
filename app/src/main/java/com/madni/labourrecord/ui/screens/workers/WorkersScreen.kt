package com.madni.labourrecord.ui.screens.workers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.PaymentStatusFilter
import com.madni.labourrecord.domain.model.WorkerSummary
import com.madni.labourrecord.domain.model.WorkerType
import com.madni.labourrecord.ui.components.*
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters

@Composable
fun WorkersScreen(
    summaries: List<WorkerSummary>,
    currencySymbol: String,
    initialShowArchived: Boolean = false,
    onBack: () -> Unit,
    onAddWorker: () -> Unit,
    onOpenProfile: (Long) -> Unit,
    onEditWorker: (Long) -> Unit,
    onChangeWage: (Long, Long, String?) -> Unit,
    onArchiveWorker: (Long) -> Unit,
    onReactivateWorker: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(initialShowArchived) }
    var typeFilter by remember { mutableStateOf<WorkerType?>(null) }
    var statusFilter by remember { mutableStateOf(PaymentStatusFilter.ALL) }

    var archiveTarget by remember { mutableStateOf<WorkerSummary?>(null) }
    var wageTarget by remember { mutableStateOf<WorkerSummary?>(null) }

    val filtered = remember(summaries, searchQuery, showArchived, typeFilter, statusFilter) {
        summaries.filter { s ->
            val w = s.worker
            if (showArchived && w.isActive) return@filter false
            if (!showArchived && !w.isActive) return@filter false
            if (typeFilter != null && w.workerType != typeFilter!!.code) return@filter false
            if (statusFilter != PaymentStatusFilter.ALL && s.paymentStatus != statusFilter) return@filter false
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                val match = w.fullName.lowercase().contains(q) ||
                    (w.mobileNumber?.lowercase()?.contains(q) == true) ||
                    w.workerType.lowercase().contains(q)
                if (!match) return@filter false
            }
            true
        }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = if (showArchived) strings.archivedWorkers else strings.workersTitle,
                subtitle = "${filtered.size} ${if (showArchived) strings.archivedWorkers else strings.activeWorkers}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            if (!showArchived) {
                ExtendedFloatingActionButton(
                    onClick = onAddWorker,
                    containerColor = BrandDarkGreen,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                    text = { Text(strings.addWorker) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Active / Archived tabs
            TabRow(selectedTabIndex = if (showArchived) 1 else 0) {
                Tab(
                    selected = !showArchived,
                    onClick = { showArchived = false },
                    text = {
                        Text("${strings.activeWorkers} (${summaries.count { it.worker.isActive }})")
                    }
                )
                Tab(
                    selected = showArchived,
                    onClick = { showArchived = true },
                    text = {
                        Text("${strings.archivedWorkers} (${summaries.count { !it.worker.isActive }})")
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchWorkersHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Type filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { typeFilter = null },
                    label = { Text(strings.all) }
                )
                FilterChip(
                    selected = typeFilter == WorkerType.MISTRY,
                    onClick = { typeFilter = if (typeFilter == WorkerType.MISTRY) null else WorkerType.MISTRY },
                    label = { Text(strings.mistry) }
                )
                FilterChip(
                    selected = typeFilter == WorkerType.LABOUR,
                    onClick = { typeFilter = if (typeFilter == WorkerType.LABOUR) null else WorkerType.LABOUR },
                    label = { Text(strings.labour) }
                )
                FilterChip(
                    selected = typeFilter == WorkerType.OTHER,
                    onClick = { typeFilter = if (typeFilter == WorkerType.OTHER) null else WorkerType.OTHER },
                    label = { Text(strings.other) }
                )
            }

            // Payment status filter row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    PaymentStatusFilter.ALL to strings.all,
                    PaymentStatusFilter.PAID to strings.paid,
                    PaymentStatusFilter.UNPAID to strings.unpaid,
                    PaymentStatusFilter.PARTIALLY_PAID to strings.partiallyPaid
                ).forEach { (flt, lbl) ->
                    FilterChip(
                        selected = statusFilter == flt,
                        onClick = { statusFilter = flt },
                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(message = strings.noData, icon = Icons.Default.GroupOff)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 86.dp)
                ) {
                    items(filtered, key = { it.worker.id }) { item ->
                        WorkerSummaryCard(
                            summary = item,
                            currencySymbol = currencySymbol,
                            onClick = { onOpenProfile(item.worker.id) },
                            onEdit = { onEditWorker(item.worker.id) },
                            onChangeWage = { wageTarget = item },
                            onArchive = { archiveTarget = item },
                            onReactivate = { onReactivateWorker(item.worker.id) }
                        )
                    }
                }
            }
        }
    }

    // Archive confirmation dialog (NEVER permanently deletes historical records)
    archiveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { archiveTarget = null },
            icon = { Icon(Icons.Default.Archive, contentDescription = null, tint = BrandRed) },
            title = { Text(strings.archiveConfirmTitle) },
            text = {
                Text("${target.worker.fullName}\n\n${strings.archiveConfirmMsg}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveWorker(target.worker.id)
                        archiveTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRed)
                ) {
                    Text(strings.archiveWorker)
                }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Quick Change Daily Wage dialog
    wageTarget?.let { target ->
        var newWageText by remember(target.worker.id) {
            mutableStateOf(Formatters.paisaToInputString(target.worker.dailyWagePaisa))
        }
        var reason by remember(target.worker.id) { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { wageTarget = null },
            title = { Text("${strings.changeDailyWage}: ${target.worker.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = BrandMintSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = strings.wageChangeNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandDarkGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = newWageText,
                        onValueChange = { newWageText = it; error = null },
                        label = { Text("${strings.newDailyWage} ($currencySymbol)") },
                        singleLine = true,
                        isError = error != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("${strings.wageChangeReason} (${strings.optional})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error!!, color = BrandRed, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paisa = WageCalculator.parseRupeesToPaisa(newWageText)
                    if (paisa == null || paisa <= 0L) {
                        error = "Enter a valid positive wage"
                    } else {
                        onChangeWage(target.worker.id, paisa, reason)
                        wageTarget = null
                    }
                }) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { wageTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun WorkerSummaryCard(
    summary: WorkerSummary,
    currencySymbol: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onChangeWage: () -> Unit,
    onArchive: () -> Unit,
    onReactivate: () -> Unit
) {
    val strings = LocalAppStrings.current
    val w = summary.worker
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = w.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!w.mobileNumber.isNullOrBlank()) {
                        Text(
                            text = w.mobileNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                WorkerTypeChip(w.workerType, w.isActive)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(strings.dailyWage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatCurrency(w.dailyWagePaisa, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(strings.totalEarned, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatCurrency(summary.totalEarnedPaisa, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = BrandForestGreen
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(strings.balance, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatCurrency(summary.remainingBalancePaisa, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (summary.remainingBalancePaisa > 0L) BrandRed else BrandEmerald
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.edit, style = MaterialTheme.typography.labelMedium)
                }
                if (w.isActive) {
                    TextButton(onClick = onChangeWage, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.changeDailyWage, style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = onArchive,
                        colors = ButtonDefaults.textButtonColors(contentColor = BrandRed),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.archiveWorker, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    TextButton(onClick = onReactivate, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.reactivateWorker, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
