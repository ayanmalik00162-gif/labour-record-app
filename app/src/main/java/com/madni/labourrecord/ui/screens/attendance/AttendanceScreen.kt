package com.madni.labourrecord.ui.screens.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.AttendanceEntity
import com.madni.labourrecord.data.local.SettingsEntity
import com.madni.labourrecord.data.local.WorkerEntity
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.OvertimeInputMode
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DatePickerField
import com.madni.labourrecord.ui.components.EmptyStateView
import com.madni.labourrecord.ui.components.WorkerTypeChip
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters
import kotlinx.coroutines.flow.Flow

@Composable
fun AttendanceScreen(
    activeWorkers: List<WorkerEntity>,
    settings: SettingsEntity,
    observeAttendanceByDate: (String) -> Flow<List<AttendanceEntity>>,
    onBack: () -> Unit,
    onSaveSingle: (
        workerId: Long,
        date: String,
        daysScaled: Long,
        overtimeMode: OvertimeInputMode,
        extraOrActualMinutes: Long,
        multiplierBps: Long,
        notes: String?,
        allowUpdate: Boolean,
        editReason: String?,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val sym = settings.currencySymbol.ifBlank { "Rs." }
    var selectedDate by remember { mutableStateOf(Formatters.todayIso()) }
    val existingList by observeAttendanceByDate(selectedDate).collectAsState(initial = emptyList())
    val existingByWorker = remember(existingList) { existingList.associateBy { it.workerId } }

    // Per-worker checkbox selection for multi-worker bulk saving
    val selectedIds = remember { mutableStateMapOf<Long, Boolean>() }
    val dayTextMap = remember { mutableStateMapOf<Long, String>() }
    val otHoursMap = remember { mutableStateMapOf<Long, String>() }
    val otModeMap = remember { mutableStateMapOf<Long, OvertimeInputMode>() }
    val multTextMap = remember { mutableStateMapOf<Long, String>() }
    val notesMap = remember { mutableStateMapOf<Long, String>() }

    // Edit confirmation modal state
    var editDialogWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var editReasonText by remember { mutableStateOf("") }

    // Initialize defaults when date or worker list changes
    LaunchedEffect(selectedDate, existingByWorker, activeWorkers) {
        activeWorkers.forEach { w ->
            val ex = existingByWorker[w.id]
            if (ex != null) {
                dayTextMap[w.id] = Formatters.formatDays(ex.daysScaled)
                otHoursMap[w.id] = Formatters.formatHours(ex.overtimeMinutes)
                otModeMap[w.id] = OvertimeInputMode.ADDITIONAL_OVERTIME
                multTextMap[w.id] = Formatters.decimalHoursString(ex.overtimeMultiplierBpsSnapshot, 100L)
                notesMap[w.id] = ex.notes ?: ""
                selectedIds[w.id] = false
            } else {
                if (!dayTextMap.containsKey(w.id)) dayTextMap[w.id] = "1"
                if (!otHoursMap.containsKey(w.id)) otHoursMap[w.id] = "0"
                if (!otModeMap.containsKey(w.id)) otModeMap[w.id] = OvertimeInputMode.ADDITIONAL_OVERTIME
                if (!multTextMap.containsKey(w.id)) {
                    multTextMap[w.id] = Formatters.decimalHoursString(settings.defaultOvertimeMultiplierBps, 100L)
                }
                if (!notesMap.containsKey(w.id)) notesMap[w.id] = ""
            }
        }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = strings.dailyAttendance,
                subtitle = Formatters.formatDisplayDate(selectedDate),
                onBack = onBack,
                actions = {
                    if (activeWorkers.isNotEmpty()) {
                        TextButton(onClick = {
                            activeWorkers.filter { existingByWorker[it.id] == null }.forEach { w ->
                                selectedIds[w.id] = true
                                dayTextMap[w.id] = "1"
                            }
                        }) {
                            Text(strings.all, color = BrandGold)
                        }
                    }
                }
            )
        },
        bottomBar = {
            val countSelected = selectedIds.values.count { it }
            if (activeWorkers.isNotEmpty()) {
                Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "$countSelected selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandDarkGreen
                            )
                            Text(
                                text = "${existingList.size} ${strings.alreadyMarked}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val toSave = activeWorkers.filter { selectedIds[it.id] == true && existingByWorker[it.id] == null }
                                if (toSave.isEmpty()) {
                                    onMessage(strings.selectAtLeastOne)
                                } else {
                                    var saved = 0
                                    toSave.forEach { w ->
                                        val days = WageCalculator.parseDaysToScaled(dayTextMap[w.id] ?: "1") ?: 1000L
                                        val hours = WageCalculator.parseHoursToMinutes(otHoursMap[w.id] ?: "0") ?: 0L
                                        val mult = WageCalculator.parseMultiplierToBps(multTextMap[w.id] ?: "1") ?: settings.defaultOvertimeMultiplierBps
                                        val mode = otModeMap[w.id] ?: OvertimeInputMode.ADDITIONAL_OVERTIME
                                        onSaveSingle(
                                            w.id, selectedDate, days, mode, hours, mult,
                                            notesMap[w.id], false, null,
                                            {
                                                saved++
                                                selectedIds[w.id] = false
                                                if (saved == toSave.size) {
                                                    onMessage("${strings.attendanceSaved} ($saved)")
                                                }
                                            },
                                            { err -> onMessage(err) }
                                        )
                                    }
                                }
                            },
                            enabled = countSelected > 0,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.saveAllSelected)
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp)
        ) {
            item {
                DatePickerField(
                    label = strings.date,
                    isoDate = selectedDate,
                    onDateSelected = { selectedDate = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BrandMintSoft,
                    border = BorderStroke(1.dp, BrandEmerald.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = BrandDarkGreen, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${strings.noDoubleCountNote}\n${strings.noDuplicateNotice}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandDarkGreen
                        )
                    }
                }
            }

            if (activeWorkers.isEmpty()) {
                item {
                    EmptyStateView(strings.noData, Icons.Default.GroupOff)
                }
            } else {
                items(activeWorkers, key = { it.id }) { worker ->
                    val existing = existingByWorker[worker.id]
                    val isSelected = selectedIds[worker.id] == true
                    val daysTxt = dayTextMap[worker.id] ?: "1"
                    val hoursTxt = otHoursMap[worker.id] ?: "0"
                    val mode = otModeMap[worker.id] ?: OvertimeInputMode.ADDITIONAL_OVERTIME
                    val multTxt = multTextMap[worker.id] ?: Formatters.decimalHoursString(settings.defaultOvertimeMultiplierBps, 100L)

                    val preview = remember(worker, existing, daysTxt, hoursTxt, mode, multTxt) {
                        val wageSnap = existing?.dailyWagePaisaSnapshot ?: worker.dailyWagePaisa
                        val stdSnap = existing?.standardHoursMinutesSnapshot ?: worker.standardHoursMinutes
                        val dScaled = WageCalculator.parseDaysToScaled(daysTxt) ?: 0L
                        val minVal = WageCalculator.parseHoursToMinutes(hoursTxt) ?: 0L
                        val mBps = WageCalculator.parseMultiplierToBps(multTxt) ?: 100L
                        WageCalculator.calculateAttendance(wageSnap, stdSnap, dScaled, mode, minVal, mBps)
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (existing != null) BrandMintSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = when {
                                isSelected -> BrandDarkGreen
                                existing != null -> BrandEmerald.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (existing == null) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { selectedIds[worker.id] = it }
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Verified,
                                            contentDescription = strings.alreadyMarked,
                                            tint = BrandEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp).size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(worker.fullName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${strings.dailyWage}: ${Formatters.formatCurrency(existing?.dailyWagePaisaSnapshot ?: worker.dailyWagePaisa, sym)}  •  ${strings.hourlyRate}: ${Formatters.formatCurrency(preview.hourlyRatePaisaSnapshot, sym)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                WorkerTypeChip(worker.workerType, worker.isActive)
                            }

                            // Quick day chips: Full (1.0), Half (0.5), Custom
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = daysTxt == "1",
                                    onClick = { dayTextMap[worker.id] = "1"; if (existing == null) selectedIds[worker.id] = true },
                                    label = { Text(strings.fullDay, style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = daysTxt == "0.5",
                                    onClick = { dayTextMap[worker.id] = "0.5"; if (existing == null) selectedIds[worker.id] = true },
                                    label = { Text(strings.halfDay, style = MaterialTheme.typography.labelSmall) }
                                )
                                OutlinedTextField(
                                    value = daysTxt,
                                    onValueChange = { dayTextMap[worker.id] = it; if (existing == null) selectedIds[worker.id] = true },
                                    label = { Text(strings.customDay) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Overtime Mode Toggle
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = mode == OvertimeInputMode.ADDITIONAL_OVERTIME,
                                    onClick = { otModeMap[worker.id] = OvertimeInputMode.ADDITIONAL_OVERTIME },
                                    label = { Text(strings.additionalOvertimeHours, style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = mode == OvertimeInputMode.ACTUAL_TOTAL_HOURS,
                                    onClick = { otModeMap[worker.id] = OvertimeInputMode.ACTUAL_TOTAL_HOURS },
                                    label = { Text(strings.actualTotalHours, style = MaterialTheme.typography.labelSmall) }
                                )
                            }

                            // OT Hours & Multiplier Row
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = hoursTxt,
                                    onValueChange = { otHoursMap[worker.id] = it },
                                    label = {
                                        Text(
                                            if (mode == OvertimeInputMode.ADDITIONAL_OVERTIME) strings.additionalOvertimeHours
                                            else strings.actualTotalHours
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1.2f)
                                )
                                OutlinedTextField(
                                    value = multTxt,
                                    onValueChange = { multTextMap[worker.id] = it },
                                    label = { Text("${strings.overtimeMultiplier} (x)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }

                            // Multiplier quick presets
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("1" to "1x", "1.5" to "1.5x", "2" to "2x").forEach { (v, lbl) ->
                                    AssistChip(
                                        onClick = { multTextMap[worker.id] = v },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            // Live Calculation Strip
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(strings.regularWage, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            Formatters.formatCurrency(preview.regularWagePaisa, sym),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${strings.overtime} (${Formatters.formatHours(preview.overtimeMinutes)}h)",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Text(
                                            Formatters.formatCurrency(preview.overtimeWagePaisa, sym),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BrandBlue
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(strings.totalWage, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            Formatters.formatCurrency(preview.totalEarningsPaisa, sym),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = BrandDarkGreen
                                        )
                                    }
                                }
                            }

                            // Action button per card (Save if new, Edit with confirmation if already recorded)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (existing != null) {
                                    TextButton(onClick = {
                                        editReasonText = ""
                                        editDialogWorker = worker
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${strings.edit} (${strings.alreadyMarked})")
                                    }
                                } else {
                                    TextButton(onClick = {
                                        val days = WageCalculator.parseDaysToScaled(daysTxt) ?: 1000L
                                        val hours = WageCalculator.parseHoursToMinutes(hoursTxt) ?: 0L
                                        val mult = WageCalculator.parseMultiplierToBps(multTxt) ?: 100L
                                        onSaveSingle(
                                            worker.id, selectedDate, days, mode, hours, mult,
                                            notesMap[worker.id], false, null,
                                            {
                                                selectedIds[worker.id] = false
                                                onMessage("${worker.fullName}: ${strings.attendanceSaved}")
                                            },
                                            { err -> onMessage(err) }
                                        )
                                    }) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.save)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirm edit dialog (saves Audit Log entry)
    editDialogWorker?.let { worker ->
        AlertDialog(
            onDismissRequest = { editDialogWorker = null },
            title = { Text(strings.editAttendanceConfirm) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${worker.fullName} • ${Formatters.formatDisplayDate(selectedDate)}")
                    OutlinedTextField(
                        value = editReasonText,
                        onValueChange = { editReasonText = it },
                        label = { Text("${strings.editReason} (${strings.optional})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val days = WageCalculator.parseDaysToScaled(dayTextMap[worker.id] ?: "1") ?: 1000L
                    val hours = WageCalculator.parseHoursToMinutes(otHoursMap[worker.id] ?: "0") ?: 0L
                    val mult = WageCalculator.parseMultiplierToBps(multTextMap[worker.id] ?: "1") ?: 100L
                    val mode = otModeMap[worker.id] ?: OvertimeInputMode.ADDITIONAL_OVERTIME
                    onSaveSingle(
                        worker.id, selectedDate, days, mode, hours, mult,
                        notesMap[worker.id], true, editReasonText,
                        {
                            editDialogWorker = null
                            onMessage("${worker.fullName}: ${strings.attendanceSaved}")
                        },
                        { err -> onMessage(err) }
                    )
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { editDialogWorker = null }) { Text(strings.cancel) }
            }
        )
    }
}
