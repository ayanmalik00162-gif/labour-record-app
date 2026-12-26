package com.madni.labourrecord.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.domain.model.PaymentStatusFilter
import com.madni.labourrecord.domain.model.ReportPeriod
import com.madni.labourrecord.domain.model.ReportSummary
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DatePickerField
import com.madni.labourrecord.ui.components.EmptyStateView
import com.madni.labourrecord.ui.components.WorkerTypeChip
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ReportsScreen(
    initialPeriod: ReportPeriod,
    currencySymbol: String,
    observeReport: (String, String) -> Flow<ReportSummary>,
    onBack: () -> Unit,
    onOpenWorkerProfile: (Long) -> Unit,
    onOpenPdfForRange: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var period by remember { mutableStateOf(initialPeriod) }
    var statusFilter by remember { mutableStateOf(PaymentStatusFilter.ALL) }

    var startDate by remember { mutableStateOf(Formatters.todayIso()) }
    var endDate by remember { mutableStateOf(Formatters.todayIso()) }

    LaunchedEffect(period) {
        val today = LocalDate.now()
        when (period) {
            ReportPeriod.DAILY -> {
                val iso = Formatters.formatIsoDate(today)
                startDate = iso; endDate = iso
            }
            ReportPeriod.WEEKLY -> {
                val (s, e) = Formatters.currentWeekRange(today)
                startDate = s; endDate = e
            }
            ReportPeriod.MONTHLY -> {
                val (s, e) = Formatters.monthRange(YearMonth.from(today))
                startDate = s; endDate = e
            }
            ReportPeriod.YEARLY -> {
                val (s, e) = Formatters.yearRange(today.year)
                startDate = s; endDate = e
            }
            ReportPeriod.CUSTOM -> Unit
        }
    }

    val report by observeReport(startDate, endDate).collectAsState(initial = ReportSummary(startDate, endDate))

    val filteredRows = remember(report, statusFilter) {
        report.workerRows.filter { r ->
            when (statusFilter) {
                PaymentStatusFilter.ALL -> true
                PaymentStatusFilter.PAID -> r.remainingBalancePaisa <= 0L
                PaymentStatusFilter.UNPAID -> r.totalPaidPaisa == 0L && r.totalEarnedPaisa > 0L
                PaymentStatusFilter.PARTIALLY_PAID -> r.totalPaidPaisa > 0L && r.remainingBalancePaisa > 0L
            }
        }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = strings.reportsTitle,
                subtitle = "${Formatters.formatDisplayDate(startDate)} — ${Formatters.formatDisplayDate(endDate)}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onOpenPdfForRange(startDate, endDate) }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = strings.pdfReports, tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
        ) {
            // Period tabs
            item {
                ScrollableTabRow(selectedTabIndex = period.ordinal, edgePadding = 0.dp) {
                    listOf(
                        ReportPeriod.DAILY to strings.dailyHisab,
                        ReportPeriod.WEEKLY to strings.weeklyReport,
                        ReportPeriod.MONTHLY to strings.monthlyReport,
                        ReportPeriod.YEARLY to strings.yearlyReport,
                        ReportPeriod.CUSTOM to strings.customRange
                    ).forEach { (p, lbl) ->
                        Tab(
                            selected = period == p,
                            onClick = { period = p },
                            text = { Text(lbl, maxLines = 1) }
                        )
                    }
                }
            }

            // Date pickers
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DatePickerField(
                        label = strings.startDate,
                        isoDate = startDate,
                        onDateSelected = {
                            startDate = it
                            if (endDate < it) endDate = it
                            period = ReportPeriod.CUSTOM
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        label = strings.endDate,
                        isoDate = endDate,
                        onDateSelected = {
                            endDate = it
                            if (startDate > it) startDate = it
                            period = ReportPeriod.CUSTOM
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Summary card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BrandDarkGreen,
                    shadowElevation = 3.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.companyTotalExpense,
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandMint
                        )
                        Text(
                            text = Formatters.formatCurrency(report.totalEarnedPaisa, currencySymbol),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ReportStatLight(strings.workingDays, Formatters.formatDays(report.totalDaysScaled))
                            ReportStatLight(strings.overtime, Formatters.formatHoursLabel(report.totalOvertimeMinutes, strings.isUrdu))
                            ReportStatLight(strings.totalPaid, Formatters.formatCurrency(report.totalPaidPaisa, currencySymbol))
                            ReportStatLight(strings.balance, Formatters.formatCurrency(report.totalRemainingBalancePaisa, currencySymbol), BrandGold)
                        }
                    }
                }
            }

            // Status Filter Chips
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            }

            item {
                Text(
                    text = strings.workerWiseBreakdown,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (filteredRows.isEmpty()) {
                item {
                    EmptyStateView(strings.noData, Icons.Default.Assessment)
                }
            } else {
                items(filteredRows, key = { it.worker.id }) { r ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWorkerProfile(r.worker.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.worker.fullName, style = MaterialTheme.typography.titleMedium)
                                WorkerTypeChip(r.worker.workerType, r.worker.isActive)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MiniCell(strings.workingDays, Formatters.formatDays(r.totalDaysScaled))
                                MiniCell(strings.overtime, "${Formatters.formatHours(r.totalOvertimeMinutes)}h")
                                MiniCell(strings.totalEarned, Formatters.formatCurrency(r.totalEarnedPaisa, currencySymbol), BrandForestGreen)
                                MiniCell(strings.totalPaid, Formatters.formatCurrency(r.totalPaidPaisa, currencySymbol), BrandEmerald)
                                MiniCell(
                                    strings.balance,
                                    Formatters.formatCurrency(r.remainingBalancePaisa, currencySymbol),
                                    if (r.remainingBalancePaisa > 0L) BrandRed else BrandDarkGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatLight(label: String, value: String, color: Color = Color.White) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = BrandMint)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun MiniCell(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
