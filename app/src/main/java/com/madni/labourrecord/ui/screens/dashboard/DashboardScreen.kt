package com.madni.labourrecord.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.R
import com.madni.labourrecord.data.local.SettingsEntity
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.DashboardMetrics
import com.madni.labourrecord.domain.model.ReportPeriod
import com.madni.labourrecord.ui.components.*
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    settings: SettingsEntity,
    onSwitchLanguage: (AppLanguage) -> Unit,
    onAddWorker: () -> Unit,
    onRemoveWorker: () -> Unit,
    onAttendance: () -> Unit,
    onOpenReport: (ReportPeriod) -> Unit,
    onAllRecords: () -> Unit,
    onPayments: () -> Unit,
    onPdfReports: () -> Unit,
    onBackupRestore: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sym = settings.currencySymbol.ifBlank { "Rs." }
    val currentLang = AppLanguage.fromCode(settings.language)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Premium Dark Green Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(BrandDarkGreen, BrandForestGreen)),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.app_logo),
                                contentDescription = strings.appName,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAbout() }
                            )
                            Column {
                                Text(
                                    text = settings.companyName.takeIf { it.isNotBlank() && it != "Labour Record" }
                                        ?: strings.appName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (settings.contractorName.isNotBlank()) {
                                        "${strings.appName} • ${settings.contractorName}"
                                    } else {
                                        strings.appTagline
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandMint,
                                    maxLines = 1
                                )
                            }
                        }
                        // Instant EN / اردو toggle pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.clickable {
                                onSwitchLanguage(
                                    if (currentLang == AppLanguage.ENGLISH) AppLanguage.URDU else AppLanguage.ENGLISH
                                )
                            }
                        ) {
                            Text(
                                text = if (currentLang == AppLanguage.ENGLISH) "اردو" else "EN",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandGold
                            )
                        }
                    }

                    OfflineStatusPill()

                    // Featured balance strip
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.totalOutstanding,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandMint
                                )
                                Text(
                                    text = Formatters.formatCurrency(metrics.totalOutstandingPaisa, sym),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BrandGold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = strings.currentMonthExpenses,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandMint
                                )
                                Text(
                                    text = Formatters.formatCurrency(metrics.currentMonthExpensesPaisa, sym),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // All 8 KPI Cards (2 x 4 grid)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.totalMistries,
                        value = metrics.totalMistries.toString(),
                        icon = Icons.Default.Engineering,
                        accentColor = BrandDarkGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onAllRecords
                    )
                    KpiCard(
                        title = strings.totalLabour,
                        value = metrics.totalLabourWorkers.toString(),
                        icon = Icons.Default.Groups,
                        accentColor = BrandGoldDark,
                        modifier = Modifier.weight(1f),
                        onClick = onAllRecords
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.presentToday,
                        value = metrics.workersPresentToday.toString(),
                        icon = Icons.Default.HowToReg,
                        accentColor = BrandEmerald,
                        modifier = Modifier.weight(1f),
                        onClick = onAttendance
                    )
                    KpiCard(
                        title = strings.todayCost,
                        value = Formatters.formatCurrency(metrics.todayTotalCostPaisa, sym),
                        icon = Icons.Default.Payments,
                        accentColor = BrandForestGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenReport(ReportPeriod.DAILY) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.totalOvertimeHours,
                        value = Formatters.formatHoursLabel(metrics.totalOvertimeMinutes, strings.isUrdu),
                        icon = Icons.Default.MoreTime,
                        accentColor = BrandBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenReport(ReportPeriod.MONTHLY) }
                    )
                    KpiCard(
                        title = strings.totalPaid,
                        value = Formatters.formatCurrency(metrics.totalPaidPaisa, sym),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = BrandEmerald,
                        modifier = Modifier.weight(1f),
                        onClick = onPayments
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.totalOutstanding,
                        value = Formatters.formatCurrency(metrics.totalOutstandingPaisa, sym),
                        icon = Icons.Default.PendingActions,
                        accentColor = BrandRed,
                        modifier = Modifier.weight(1f),
                        onClick = onPayments
                    )
                    KpiCard(
                        title = strings.currentMonthExpenses,
                        value = Formatters.formatCurrency(metrics.currentMonthExpensesPaisa, sym),
                        icon = Icons.Default.CalendarMonth,
                        accentColor = BrandDarkGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenReport(ReportPeriod.MONTHLY) }
                    )
                }
            }
        }

        // All 12 Large Attractive Quick Action Buttons (3 x 4 Grid)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )

                val actions = listOf(
                    Triple(strings.addWorker, Icons.Default.PersonAdd, BrandDarkGreen) to onAddWorker,
                    Triple(strings.removeWorker, Icons.Default.PersonRemove, BrandRed) to onRemoveWorker,
                    Triple(strings.attendance, Icons.Default.FactCheck, BrandEmerald) to onAttendance,
                    Triple(strings.dailyHisab, Icons.Default.Today, BrandForestGreen) to { onOpenReport(ReportPeriod.DAILY) },
                    Triple(strings.weeklyReport, Icons.Default.DateRange, BrandBlue) to { onOpenReport(ReportPeriod.WEEKLY) },
                    Triple(strings.monthlyReport, Icons.Default.CalendarMonth, BrandDarkGreen) to { onOpenReport(ReportPeriod.MONTHLY) },
                    Triple(strings.yearlyReport, Icons.Default.Assessment, BrandGoldDark) to { onOpenReport(ReportPeriod.YEARLY) },
                    Triple(strings.allRecords, Icons.Default.FolderShared, BrandForestGreen) to onAllRecords,
                    Triple(strings.payments, Icons.Default.Paid, BrandEmerald) to onPayments,
                    Triple(strings.pdfReports, Icons.Default.PictureAsPdf, Color(0xFFB71C1C)) to onPdfReports,
                    Triple(strings.backupRestore, Icons.Default.Backup, BrandBlue) to onBackupRestore,
                    Triple(strings.settings, Icons.Default.Settings, Color(0xFF455A64)) to onSettings
                )

                actions.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (meta, action) ->
                            DashboardActionTile(
                                label = meta.first,
                                icon = meta.second,
                                tint = meta.third,
                                modifier = Modifier.weight(1f),
                                onClick = action
                            )
                        }
                    }
                }
            }
        }

        // Monthly Expense Trend Chart
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.monthlyExpenseChart,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    MonthlyExpenseBarChart(
                        points = metrics.monthlyExpensePoints,
                        currencySymbol = sym
                    )
                }
            }
        }

        // Worker-wise Earnings Chart (when records exist)
        if (metrics.topWorkerEarnings.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.workerEarningsChart,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        WorkerEarningsHorizontalChart(
                            points = metrics.topWorkerEarnings,
                            currencySymbol = sym
                        )
                    }
                }
            }
        }

        // Subtle Footer Credit
        item {
            Spacer(Modifier.height(18.dp))
            DeveloperCreditBadge(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAbout() }
                    .padding(vertical = 6.dp)
            )
        }
    }
}
