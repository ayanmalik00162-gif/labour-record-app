package com.madni.labourrecord

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.ReportPeriod
import com.madni.labourrecord.domain.model.ThemeMode
import com.madni.labourrecord.ui.MainViewModel
import com.madni.labourrecord.ui.screens.about.AboutScreen
import com.madni.labourrecord.ui.screens.attendance.AttendanceScreen
import com.madni.labourrecord.ui.screens.backup.BackupRestoreScreen
import com.madni.labourrecord.ui.screens.dashboard.DashboardScreen
import com.madni.labourrecord.ui.screens.payments.PaymentsScreen
import com.madni.labourrecord.ui.screens.pdf.PdfReportsScreen
import com.madni.labourrecord.ui.screens.pin.PinLockScreen
import com.madni.labourrecord.ui.screens.reports.ReportsScreen
import com.madni.labourrecord.ui.screens.settings.SettingsScreen
import com.madni.labourrecord.ui.screens.splash.SplashScreen
import com.madni.labourrecord.ui.screens.workers.AddEditWorkerScreen
import com.madni.labourrecord.ui.screens.workers.WorkerProfileScreen
import com.madni.labourrecord.ui.screens.workers.WorkersScreen
import com.madni.labourrecord.ui.theme.LabourRecordTheme
import com.madni.labourrecord.ui.theme.LocalAppStrings
import kotlinx.coroutines.flow.collectLatest

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val language = AppLanguage.fromCode(settings.language)
            val themeMode = ThemeMode.fromCode(settings.themeMode)

            LaunchedEffect(Unit) {
                viewModel.toastMessage.collectLatest { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }

            LabourRecordTheme(themeMode = themeMode, language = language) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LabourRecordNavApp(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun LabourRecordNavApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsState()
    val summaries by viewModel.workerSummaries.collectAsState()
    val allWorkers by viewModel.allWorkers.collectAsState()
    val activeWorkers by viewModel.activeWorkers.collectAsState()
    val metrics by viewModel.dashboardMetrics.collectAsState()
    val allPayments by viewModel.allPayments.collectAsState()
    val backupHistory by viewModel.backupHistory.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    val sym = settings.currencySymbol.ifBlank { "Rs." }
    val currentLang = AppLanguage.fromCode(settings.language)

    NavHost(navController = navController, startDestination = "splash") {

        composable("splash") {
            SplashScreen(onFinished = {
                val hasPin = !settings.appPinHash.isNullOrEmpty()
                val next = if (hasPin && !isUnlocked) "pin" else "dashboard"
                navController.navigate(next) {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }

        composable("pin") {
            PinLockScreen(
                onVerifyPin = { viewModel.verifyAppPin(it) },
                onUnlocked = {
                    navController.navigate("dashboard") {
                        popUpTo("pin") { inclusive = true }
                    }
                }
            )
        }

        composable("dashboard") {
            DashboardScreen(
                metrics = metrics,
                settings = settings,
                onSwitchLanguage = { viewModel.switchLanguage(it) },
                onAddWorker = { navController.navigate("worker_form/-1") },
                onRemoveWorker = { navController.navigate("workers?archived=true") },
                onAttendance = { navController.navigate("attendance") },
                onOpenReport = { period -> navController.navigate("reports/${period.name}") },
                onAllRecords = { navController.navigate("workers?archived=false") },
                onPayments = { navController.navigate("payments?workerId=-1") },
                onPdfReports = { navController.navigate("pdf?workerId=-1&start=&end=") },
                onBackupRestore = { navController.navigate("backup") },
                onSettings = { navController.navigate("settings") },
                onAbout = { navController.navigate("about") }
            )
        }

        composable(
            route = "workers?archived={archived}",
            arguments = listOf(navArgument("archived") { type = NavType.BoolType; defaultValue = false })
        ) { entry ->
            val showArchived = entry.arguments?.getBoolean("archived") ?: false
            WorkersScreen(
                summaries = summaries,
                currencySymbol = sym,
                initialShowArchived = showArchived,
                onBack = { navController.popBackStack() },
                onAddWorker = { navController.navigate("worker_form/-1") },
                onOpenProfile = { id -> navController.navigate("worker_profile/$id") },
                onEditWorker = { id -> navController.navigate("worker_form/$id") },
                onChangeWage = { id, newWage, reason ->
                    viewModel.changeWorkerWage(
                        workerId = id,
                        newWagePaisa = newWage,
                        reason = reason,
                        onSuccess = { viewModel.emitMessage(strings.success) },
                        onError = { viewModel.emitMessage(it) }
                    )
                },
                onArchiveWorker = { id ->
                    viewModel.archiveWorker(id) { viewModel.emitMessage(strings.success) }
                },
                onReactivateWorker = { id ->
                    viewModel.reactivateWorker(id) { viewModel.emitMessage(strings.success) }
                }
            )
        }

        composable(
            route = "worker_form/{workerId}",
            arguments = listOf(navArgument("workerId") { type = NavType.LongType })
        ) { entry ->
            val workerId = entry.arguments?.getLong("workerId") ?: -1L
            val existing = allWorkers.firstOrNull { it.id == workerId }
            AddEditWorkerScreen(
                existingWorker = existing,
                defaultStandardHoursMinutes = settings.defaultStandardHoursMinutes,
                currencySymbol = sym,
                onBack = { navController.popBackStack() },
                onSaveNew = { name, father, mobile, type, wage, stdMin, join, notes ->
                    viewModel.addWorker(
                        name, father, mobile, type, wage, stdMin, join, notes,
                        onSuccess = {
                            viewModel.emitMessage(strings.success)
                            navController.popBackStack()
                        },
                        onError = { viewModel.emitMessage(it) }
                    )
                },
                onSaveEdit = { id, name, father, mobile, type, wage, stdMin, join, leave, notes, reason ->
                    viewModel.updateWorker(
                        id, name, father, mobile, type, wage, stdMin, join, leave, notes, reason,
                        onSuccess = {
                            viewModel.emitMessage(strings.success)
                            navController.popBackStack()
                        },
                        onError = { viewModel.emitMessage(it) }
                    )
                }
            )
        }

        composable(
            route = "worker_profile/{workerId}",
            arguments = listOf(navArgument("workerId") { type = NavType.LongType })
        ) { entry ->
            val workerId = entry.arguments?.getLong("workerId") ?: -1L
            val worker by viewModel.observeWorker(workerId).collectAsState(initial = null)
            val ledger by viewModel.observeWorkerLedger(workerId).collectAsState(initial = emptyList())
            val wageHistory by viewModel.observeWorkerWageHistory(workerId).collectAsState(initial = emptyList())
            val auditLogs by viewModel.observeWorkerAuditLogs(workerId).collectAsState(initial = emptyList())

            WorkerProfileScreen(
                worker = worker,
                ledger = ledger,
                wageHistory = wageHistory,
                auditLogs = auditLogs,
                currencySymbol = sym,
                onBack = { navController.popBackStack() },
                onEditWorker = { id -> navController.navigate("worker_form/$id") },
                onMarkAttendance = { navController.navigate("attendance") },
                onRecordPayment = { id -> navController.navigate("payments?workerId=$id") },
                onGeneratePdf = { id ->
                    val (s, e) = viewModel.currentYearRange()
                    navController.navigate("pdf?workerId=$id&start=$s&end=$e")
                }
            )
        }

        composable("attendance") {
            AttendanceScreen(
                activeWorkers = activeWorkers,
                settings = settings,
                observeAttendanceByDate = { viewModel.observeAttendanceByDate(it) },
                onBack = { navController.popBackStack() },
                onSaveSingle = { wId, date, days, mode, mins, mult, notes, allowUpdate, reason, ok, err ->
                    viewModel.saveAttendanceSingle(wId, date, days, mode, mins, mult, notes, allowUpdate, reason, ok, err)
                },
                onMessage = { viewModel.emitMessage(it) }
            )
        }

        composable(
            route = "reports/{period}",
            arguments = listOf(navArgument("period") { type = NavType.StringType })
        ) { entry ->
            val periodStr = entry.arguments?.getString("period") ?: ReportPeriod.DAILY.name
            val initial = ReportPeriod.entries.firstOrNull { it.name == periodStr } ?: ReportPeriod.DAILY
            ReportsScreen(
                initialPeriod = initial,
                currencySymbol = sym,
                observeReport = { s, e -> viewModel.observeReport(s, e) },
                onBack = { navController.popBackStack() },
                onOpenWorkerProfile = { id -> navController.navigate("worker_profile/$id") },
                onOpenPdfForRange = { s, e ->
                    navController.navigate("pdf?workerId=-1&start=$s&end=$e")
                }
            )
        }

        composable(
            route = "payments?workerId={workerId}",
            arguments = listOf(navArgument("workerId") { type = NavType.LongType; defaultValue = -1L })
        ) { entry ->
            val wid = entry.arguments?.getLong("workerId")?.takeIf { it > 0L }
            PaymentsScreen(
                summaries = summaries,
                payments = allPayments,
                currencySymbol = sym,
                language = currentLang,
                preselectedWorkerId = wid,
                onBack = { navController.popBackStack() },
                onCheckDuplicate = { wId, d, amt, cb -> viewModel.checkDuplicatePayment(wId, d, amt, cb) },
                onRecordPayment = { wId, d, amt, method, type, ref, notes, ok, err ->
                    viewModel.recordPayment(
                        wId, d, amt, method, type, ref, notes,
                        onSuccess = { res ->
                            val saved = allPayments.firstOrNull { it.id == res.paymentId }
                                ?: com.madni.labourrecord.data.local.PaymentEntity(
                                    id = res.paymentId,
                                    workerId = wId,
                                    paymentDate = d,
                                    amountPaisa = amt,
                                    paymentMethod = method.code,
                                    paymentType = type.code,
                                    referenceNumber = ref,
                                    receiptNumber = res.receiptNumber,
                                    notes = notes,
                                    idempotencyKey = res.receiptNumber
                                )
                            ok(saved)
                        },
                        onError = err
                    )
                },
                onGenerateReceiptPdf = { wId, pay, bal, cb ->
                    viewModel.generateReceiptPdf(
                        context = navController.context,
                        workerId = wId,
                        payment = pay,
                        remainingBalancePaisa = bal,
                        language = currentLang,
                        onResult = cb
                    )
                },
                onMessage = { viewModel.emitMessage(it) }
            )
        }

        composable(
            route = "pdf?workerId={workerId}&start={start}&end={end}",
            arguments = listOf(
                navArgument("workerId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("start") { type = NavType.StringType; defaultValue = "" },
                navArgument("end") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val wid = entry.arguments?.getLong("workerId")?.takeIf { it > 0L }
            val start = entry.arguments?.getString("start")?.takeIf { it.isNotBlank() }
            val end = entry.arguments?.getString("end")?.takeIf { it.isNotBlank() }
            PdfReportsScreen(
                workers = allWorkers,
                currentLanguage = currentLang,
                preselectedWorkerId = wid,
                initialStartDate = start,
                initialEndDate = end,
                isBusy = isBusy,
                onBack = { navController.popBackStack() },
                onGenerateWorkerPdf = { id, s, e, lang, cb ->
                    viewModel.generateWorkerPdf(navController.context, id, s, e, lang, cb)
                },
                onGenerateCompanyPdf = { s, e, lang, cb ->
                    viewModel.generateCompanyPdf(navController.context, s, e, lang, cb)
                },
                onMessage = { viewModel.emitMessage(it) }
            )
        }

        composable("backup") {
            BackupRestoreScreen(
                history = backupHistory,
                autoBackupEnabled = settings.autoBackupEnabled,
                isBusy = isBusy,
                onBack = { navController.popBackStack() },
                onToggleAutoBackup = { viewModel.toggleAutoBackup(it) },
                onCreateLocalBackup = { cb -> viewModel.createLocalBackup(cb) },
                onExportToUri = { uri, cb -> viewModel.exportBackupToUri(uri, cb) },
                onRestoreLocal = { path, cb -> viewModel.restoreFromLocalFile(path, cb) },
                onRestoreUri = { uri, cb -> viewModel.restoreFromUri(uri, cb) },
                onMessage = { viewModel.emitMessage(it) }
            )
        }

        composable("settings") {
            SettingsScreen(
                settings = settings,
                onBack = { navController.popBackStack() },
                onSwitchLanguage = { viewModel.switchLanguage(it) },
                onSetThemeMode = { viewModel.setThemeMode(it) },
                onSaveCompany = { cn, contr, ph, addr, curr, std, mult, done ->
                    viewModel.updateCompanySettings(cn, contr, ph, addr, curr, std, mult, done)
                },
                onPickLogoUri = { uri -> viewModel.saveCompanyLogoFromUri(navController.context, uri) },
                onRemoveLogo = { viewModel.removeCompanyLogo() },
                onSetPin = { pin, done -> viewModel.setAppPin(pin, done) },
                onClearPin = { done -> viewModel.clearAppPin(done) },
                onLoadSampleData = { done -> viewModel.loadSampleData(done) },
                onOpenAbout = { navController.navigate("about") },
                onMessage = { viewModel.emitMessage(it) }
            )
        }

        composable("about") {
            AboutScreen(
                onBack = { navController.popBackStack() },
                onMessage = { viewModel.emitMessage(it) }
            )
        }
    }
}
