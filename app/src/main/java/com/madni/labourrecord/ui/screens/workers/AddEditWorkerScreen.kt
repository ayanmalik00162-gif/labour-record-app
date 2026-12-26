package com.madni.labourrecord.ui.screens.workers

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.WorkerEntity
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.WorkerType
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DatePickerField
import com.madni.labourrecord.ui.theme.BrandDarkGreen
import com.madni.labourrecord.ui.theme.BrandMintSoft
import com.madni.labourrecord.ui.theme.BrandRed
import com.madni.labourrecord.ui.theme.LocalAppStrings
import com.madni.labourrecord.util.Formatters

@Composable
fun AddEditWorkerScreen(
    existingWorker: WorkerEntity?,
    defaultStandardHoursMinutes: Long,
    currencySymbol: String,
    onBack: () -> Unit,
    onSaveNew: (
        fullName: String,
        fatherName: String?,
        mobile: String?,
        type: WorkerType,
        dailyWagePaisa: Long,
        stdHoursMinutes: Long,
        joiningDate: String,
        notes: String?
    ) -> Unit,
    onSaveEdit: (
        workerId: Long,
        fullName: String,
        fatherName: String?,
        mobile: String?,
        type: WorkerType,
        dailyWagePaisa: Long,
        stdHoursMinutes: Long,
        joiningDate: String,
        leavingDate: String?,
        notes: String?,
        wageChangeReason: String?
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val isEditing = existingWorker != null

    var fullName by remember(existingWorker) { mutableStateOf(existingWorker?.fullName ?: "") }
    var fatherName by remember(existingWorker) { mutableStateOf(existingWorker?.fatherName ?: "") }
    var mobile by remember(existingWorker) { mutableStateOf(existingWorker?.mobileNumber ?: "") }
    var workerType by remember(existingWorker) {
        mutableStateOf(WorkerType.fromCode(existingWorker?.workerType ?: WorkerType.LABOUR.code))
    }
    var dailyWageText by remember(existingWorker) {
        mutableStateOf(
            if (existingWorker != null) Formatters.paisaToInputString(existingWorker.dailyWagePaisa) else ""
        )
    }
    var stdHoursText by remember(existingWorker, defaultStandardHoursMinutes) {
        mutableStateOf(
            Formatters.formatHours(existingWorker?.standardHoursMinutes ?: defaultStandardHoursMinutes)
        )
    }
    var joiningDate by remember(existingWorker) {
        mutableStateOf(existingWorker?.joiningDate ?: Formatters.todayIso())
    }
    var leavingDate by remember(existingWorker) {
        mutableStateOf(existingWorker?.leavingDate ?: "")
    }
    var notes by remember(existingWorker) { mutableStateOf(existingWorker?.notes ?: "") }
    var wageChangeReason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = if (isEditing) strings.editWorker else strings.addWorker,
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("${strings.fullName} *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = fatherName,
                onValueChange = { fatherName = it },
                label = { Text("${strings.fatherName} (${strings.optional})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text("${strings.mobileNumber} (${strings.optional})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = strings.workerType,
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    WorkerType.MISTRY to strings.mistry,
                    WorkerType.LABOUR to strings.labour,
                    WorkerType.OTHER to strings.other
                ).forEach { (type, lbl) ->
                    FilterChip(
                        selected = workerType == type,
                        onClick = { workerType = type },
                        label = { Text(lbl) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dailyWageText,
                    onValueChange = { dailyWageText = it; errorMsg = null },
                    label = { Text("${strings.dailyWage} ($currencySymbol) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stdHoursText,
                    onValueChange = { stdHoursText = it; errorMsg = null },
                    label = { Text(strings.standardHours) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            if (isEditing) {
                val parsedNew = WageCalculator.parseRupeesToPaisa(dailyWageText)
                if (parsedNew != null && parsedNew != existingWorker?.dailyWagePaisa) {
                    Surface(color = BrandMintSoft, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = strings.wageChangeNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandDarkGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = wageChangeReason,
                        onValueChange = { wageChangeReason = it },
                        label = { Text("${strings.wageChangeReason} (${strings.optional})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            DatePickerField(
                label = strings.joiningDate,
                isoDate = joiningDate,
                onDateSelected = { joiningDate = it },
                modifier = Modifier.fillMaxWidth()
            )

            if (isEditing) {
                DatePickerField(
                    label = "${strings.leavingDate} (${strings.optional})",
                    isoDate = leavingDate.ifBlank { Formatters.todayIso() },
                    onDateSelected = { leavingDate = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("${strings.notes} (${strings.optional})") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            errorMsg?.let {
                Text(text = it, color = BrandRed, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = {
                    val wagePaisa = WageCalculator.parseRupeesToPaisa(dailyWageText)
                    val stdMin = WageCalculator.parseHoursToMinutes(stdHoursText)
                    when {
                        fullName.isBlank() -> errorMsg = "${strings.fullName} is required"
                        wagePaisa == null || wagePaisa <= 0L -> errorMsg = "Enter a valid daily wage amount"
                        stdMin == null || stdMin <= 0L -> errorMsg = "Enter valid standard working hours"
                        else -> {
                            if (existingWorker == null) {
                                onSaveNew(fullName, fatherName, mobile, workerType, wagePaisa, stdMin, joiningDate, notes)
                            } else {
                                onSaveEdit(
                                    existingWorker.id, fullName, fatherName, mobile, workerType,
                                    wagePaisa, stdMin, joiningDate,
                                    leavingDate.takeIf { it.isNotBlank() },
                                    notes, wageChangeReason.takeIf { it.isNotBlank() }
                                )
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.save, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
