package com.madni.labourrecord.ui.screens.payments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.PaymentEntity
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.PaymentMethod
import com.madni.labourrecord.domain.model.PaymentType
import com.madni.labourrecord.domain.model.WorkerSummary
import com.madni.labourrecord.domain.pdf.PdfReportGenerator
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DatePickerField
import com.madni.labourrecord.ui.components.EmptyStateView
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    summaries: List<WorkerSummary>,
    payments: List<PaymentEntity>,
    currencySymbol: String,
    language: AppLanguage,
    preselectedWorkerId: Long? = null,
    onBack: () -> Unit,
    onCheckDuplicate: (Long, String, Long, (Int) -> Unit) -> Unit,
    onRecordPayment: (
        workerId: Long,
        date: String,
        amountPaisa: Long,
        method: PaymentMethod,
        type: PaymentType,
        ref: String?,
        notes: String?,
        onDone: (PaymentEntity?) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onGenerateReceiptPdf: (Long, PaymentEntity, Long, (Result<File>) -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val summaryMap = remember(summaries) { summaries.associateBy { it.worker.id } }

    var showAddForm by remember { mutableStateOf(preselectedWorkerId != null) }
    var selectedWorkerId by remember(preselectedWorkerId, summaries) {
        mutableStateOf(preselectedWorkerId ?: summaries.firstOrNull()?.worker?.id)
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var paymentDate by remember { mutableStateOf(Formatters.todayIso()) }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var type by remember { mutableStateOf(PaymentType.REGULAR) }
    var refNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    var showDuplicateConfirm by remember { mutableStateOf(false) }
    var pendingAmountPaisa by remember { mutableLongStateOf(0L) }
    var receiptPayment by remember { mutableStateOf<PaymentEntity?>(null) }

    fun submitPayment() {
        val wid = selectedWorkerId ?: return
        onRecordPayment(
            wid, paymentDate, pendingAmountPaisa, method, type,
            refNumber.takeIf { it.isNotBlank() },
            notes.takeIf { it.isNotBlank() },
            { saved ->
                amountText = ""
                refNumber = ""
                notes = ""
                showDuplicateConfirm = false
                showAddForm = false
                onMessage(strings.paymentSaved)
                receiptPayment = saved
            },
            { err -> onMessage(err) }
        )
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = strings.paymentsTitle,
                subtitle = "${payments.size} ${strings.recordsLabel}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddForm = !showAddForm },
                containerColor = BrandDarkGreen,
                contentColor = Color.White,
                icon = { Icon(if (showAddForm) Icons.Default.Close else Icons.Default.Add, contentDescription = null) },
                text = { Text(if (showAddForm) strings.close else strings.recordPayment) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 86.dp)
        ) {
            if (showAddForm) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(strings.recordPayment, style = MaterialTheme.typography.titleMedium, color = BrandDarkGreen)

                            // Worker selector dropdown
                            val selectedSummary = selectedWorkerId?.let { summaryMap[it] }
                            ExposedDropdownMenuBox(
                                expanded = dropdownExpanded,
                                onExpandedChange = { dropdownExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = selectedSummary?.let {
                                        "${it.worker.fullName} (${strings.balance}: ${Formatters.formatCurrency(it.remainingBalancePaisa, currencySymbol)})"
                                    } ?: strings.selectWorker,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(strings.selectWorker) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = dropdownExpanded,
                                    onDismissRequest = { dropdownExpanded = false }
                                ) {
                                    summaries.forEach { s ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${s.worker.fullName} • ${Formatters.formatCurrency(s.remainingBalancePaisa, currencySymbol)}")
                                            },
                                            onClick = {
                                                selectedWorkerId = s.worker.id
                                                dropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            DatePickerField(
                                label = strings.date,
                                isoDate = paymentDate,
                                onDateSelected = { paymentDate = it },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it; formError = null },
                                label = { Text("${strings.amount} ($currencySymbol) *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = type == PaymentType.REGULAR,
                                    onClick = { type = PaymentType.REGULAR },
                                    label = { Text(strings.regularPayment) }
                                )
                                FilterChip(
                                    selected = type == PaymentType.ADVANCE,
                                    onClick = { type = PaymentType.ADVANCE },
                                    label = { Text(strings.advancePayment) }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    PaymentMethod.CASH to strings.cash,
                                    PaymentMethod.BANK to strings.bank,
                                    PaymentMethod.OTHER to strings.other
                                ).forEach { (m, lbl) ->
                                    FilterChip(
                                        selected = method == m,
                                        onClick = { method = m },
                                        label = { Text(lbl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = refNumber,
                                onValueChange = { refNumber = it },
                                label = { Text("${strings.referenceNumber} (${strings.optional})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("${strings.notes} (${strings.optional})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            formError?.let {
                                Text(it, color = BrandRed, style = MaterialTheme.typography.labelSmall)
                            }

                            Button(
                                onClick = {
                                    val wid = selectedWorkerId
                                    val paisa = WageCalculator.parseRupeesToPaisa(amountText)
                                    when {
                                        wid == null -> formError = strings.selectWorker
                                        paisa == null || paisa <= 0L -> formError = "Enter a valid positive amount"
                                        else -> {
                                            pendingAmountPaisa = paisa
                                            onCheckDuplicate(wid, paymentDate, paisa) { count ->
                                                if (count > 0) showDuplicateConfirm = true else submitPayment()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Paid, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.save)
                            }
                        }
                    }
                }
            }

            item {
                Text(strings.paymentHistory, style = MaterialTheme.typography.titleMedium)
            }

            if (payments.isEmpty()) {
                item {
                    EmptyStateView(strings.noData, Icons.Default.Payments)
                }
            } else {
                items(payments, key = { it.id }) { p ->
                    val w = summaryMap[p.workerId]?.worker
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { receiptPayment = p },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(w?.fullName ?: "Worker #${p.workerId}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${Formatters.formatDisplayDate(p.paymentDate)} • ${p.paymentMethod} (${p.paymentType})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${strings.receiptNumber}: ${p.receiptNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandForestGreen
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Formatters.formatCurrency(p.amountPaisa, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BrandEmerald
                                )
                                Icon(Icons.Default.Receipt, contentDescription = strings.paymentReceipt, tint = BrandDarkGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDuplicateConfirm) {
        AlertDialog(
            onDismissRequest = { showDuplicateConfirm = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = BrandGoldDark) },
            title = { Text(strings.duplicatePaymentTitle) },
            text = { Text(strings.duplicatePaymentMsg) },
            confirmButton = {
                Button(onClick = { submitPayment() }) { Text(strings.yes) }
            },
            dismissButton = {
                TextButton(onClick = { showDuplicateConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    receiptPayment?.let { p ->
        val summary = summaryMap[p.workerId]
        AlertDialog(
            onDismissRequest = { receiptPayment = null },
            title = { Text(strings.paymentReceipt) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${strings.receiptNumber}: ${p.receiptNumber}", style = MaterialTheme.typography.labelLarge)
                    Text("${strings.fullName}: ${summary?.worker?.fullName ?: "-"}")
                    Text("${strings.date}: ${Formatters.formatDisplayDate(p.paymentDate)}")
                    Text(
                        "${strings.amount}: ${Formatters.formatCurrency(p.amountPaisa, currencySymbol)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = BrandDarkGreen
                    )
                    Text("${strings.paymentMethod}: ${p.paymentMethod} (${p.paymentType})")
                    if (!p.referenceNumber.isNullOrBlank()) Text("${strings.referenceNumber}: ${p.referenceNumber}")
                    if (!p.notes.isNullOrBlank()) Text("${strings.notes}: ${p.notes}")
                    HorizontalDivider()
                    Text("${strings.remainingBalance}: ${Formatters.formatCurrency(summary?.remainingBalancePaisa ?: 0L, currencySymbol)}")
                }
            },
            confirmButton = {
                Button(onClick = {
                    onGenerateReceiptPdf(p.workerId, p, summary?.remainingBalancePaisa ?: 0L) { res ->
                        res.onSuccess { file ->
                            PdfReportGenerator.sharePdfViaWhatsApp(context, file, "${strings.paymentReceipt} - ${p.receiptNumber}")
                        }.onFailure { err -> onMessage(err.message ?: strings.error) }
                    }
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.sharePdf)
                }
            },
            dismissButton = {
                TextButton(onClick = { receiptPayment = null }) { Text(strings.close) }
            }
        )
    }
}
