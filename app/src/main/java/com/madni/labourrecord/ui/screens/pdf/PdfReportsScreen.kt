package com.madni.labourrecord.ui.screens.pdf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.WorkerEntity
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.pdf.PdfReportGenerator
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DatePickerField
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters
import java.io.File
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReportsScreen(
    workers: List<WorkerEntity>,
    currentLanguage: AppLanguage,
    preselectedWorkerId: Long? = null,
    initialStartDate: String? = null,
    initialEndDate: String? = null,
    isBusy: Boolean,
    onBack: () -> Unit,
    onGenerateWorkerPdf: (Long, String, String, AppLanguage, (Result<File>) -> Unit) -> Unit,
    onGenerateCompanyPdf: (String, String, AppLanguage, (Result<File>) -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val defaultMonth = remember { Formatters.monthRange(YearMonth.now()) }

    var isIndividual by remember { mutableStateOf(preselectedWorkerId != null || workers.isNotEmpty()) }
    var selectedWorkerId by remember(preselectedWorkerId, workers) {
        mutableStateOf(preselectedWorkerId ?: workers.firstOrNull()?.id)
    }
    var dropdownOpen by remember { mutableStateOf(false) }
    var startDate by remember { mutableStateOf(initialStartDate ?: defaultMonth.first) }
    var endDate by remember { mutableStateOf(initialEndDate ?: defaultMonth.second) }
    var pdfLang by remember { mutableStateOf(currentLanguage) }
    var generatedFile by remember { mutableStateOf<File?>(null) }

    fun ensurePdf(action: (File) -> Unit) {
        val existing = generatedFile
        if (existing != null && existing.exists()) {
            action(existing)
            return
        }
        val callback: (Result<File>) -> Unit = { res ->
            res.onSuccess { file ->
                generatedFile = file
                action(file)
            }.onFailure { err ->
                onMessage(err.message ?: strings.error)
            }
        }
        if (isIndividual) {
            val wid = selectedWorkerId
            if (wid == null) {
                onMessage(strings.selectWorker)
                return
            }
            onGenerateWorkerPdf(wid, startDate, endDate, pdfLang, callback)
        } else {
            onGenerateCompanyPdf(startDate, endDate, pdfLang, callback)
        }
    }

    Scaffold(
        topBar = { BrandTopAppBar(title = strings.pdfTitle, onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Report Type Toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isIndividual,
                    onClick = { isIndividual = true; generatedFile = null },
                    label = { Text(strings.individualStatement) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !isIndividual,
                    onClick = { isIndividual = false; generatedFile = null },
                    label = { Text(strings.companySummaryReport) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Worker Selector
            if (isIndividual) {
                val wObj = workers.firstOrNull { it.id == selectedWorkerId }
                ExposedDropdownMenuBox(
                    expanded = dropdownOpen,
                    onExpandedChange = { dropdownOpen = it }
                ) {
                    OutlinedTextField(
                        value = wObj?.fullName ?: strings.selectWorker,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.selectWorker) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownOpen) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                        workers.forEach { w ->
                            DropdownMenuItem(
                                text = { Text("${w.fullName} (${w.workerType})") },
                                onClick = {
                                    selectedWorkerId = w.id
                                    generatedFile = null
                                    dropdownOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Date Range
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DatePickerField(
                    label = strings.startDate,
                    isoDate = startDate,
                    onDateSelected = {
                        startDate = it
                        if (endDate < it) endDate = it
                        generatedFile = null
                    },
                    modifier = Modifier.weight(1f)
                )
                DatePickerField(
                    label = strings.endDate,
                    isoDate = endDate,
                    onDateSelected = {
                        endDate = it
                        if (startDate > it) startDate = it
                        generatedFile = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // PDF Language Selector
            Text(strings.pdfLanguage, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = pdfLang == AppLanguage.ENGLISH,
                    onClick = { pdfLang = AppLanguage.ENGLISH; generatedFile = null },
                    label = { Text("English (LTR)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = pdfLang == AppLanguage.URDU,
                    onClick = { pdfLang = AppLanguage.URDU; generatedFile = null },
                    label = { Text("اردو (RTL)") },
                    modifier = Modifier.weight(1f)
                )
            }

            // Generate PDF primary button
            Button(
                onClick = {
                    generatedFile = null
                    ensurePdf { file ->
                        onMessage("${strings.pdfGenerated}: ${file.name}")
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.generatePdf, style = MaterialTheme.typography.titleMedium)
                }
            }

            // Status Preview Card
            generatedFile?.let { file ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BrandMintSoft,
                    border = BorderStroke(1.dp, BrandEmerald.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BrandEmerald)
                        Column(Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.labelLarge, color = BrandDarkGreen)
                            Text(
                                "${Formatters.formatFileSize(file.length())} • ${if (pdfLang == AppLanguage.URDU) "اردو" else "English"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 5 Separate Required Buttons: Download, Share, Print, WhatsApp, Other Apps
            PdfActionButton(strings.downloadPdf, Icons.Default.Download, BrandDarkGreen) {
                ensurePdf { file ->
                    try {
                        val savedPath = PdfReportGenerator.savePdfToDownloads(context, file)
                        onMessage("${strings.pdfGenerated}: $savedPath")
                    } catch (e: Exception) {
                        onMessage(e.message ?: strings.error)
                    }
                }
            }

            PdfActionButton(strings.whatsappShare, Icons.Default.Chat, Color(0xFF128C7E)) {
                ensurePdf { file ->
                    val openedWa = PdfReportGenerator.sharePdfViaWhatsApp(
                        context,
                        file,
                        "${strings.appName} — ${Formatters.formatDisplayDate(startDate)} to ${Formatters.formatDisplayDate(endDate)}"
                    )
                    if (openedWa) onMessage(strings.whatsappNotice)
                }
            }

            PdfActionButton(strings.sharePdf, Icons.Default.Share, BrandForestGreen) {
                ensurePdf { file ->
                    PdfReportGenerator.sharePdf(context, file, strings.pdfTitle)
                }
            }

            PdfActionButton(strings.printPdf, Icons.Default.Print, BrandBlue) {
                ensurePdf { file ->
                    PdfReportGenerator.printPdf(context, file, file.nameWithoutExtension)
                }
            }

            PdfActionButton(strings.otherAppsShare, Icons.Default.OpenInNew, Color(0xFF455A64)) {
                ensurePdf { file ->
                    PdfReportGenerator.sharePdf(context, file, strings.otherAppsShare)
                }
            }

            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text = strings.whatsappNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun PdfActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = tint
        )
    }
}
