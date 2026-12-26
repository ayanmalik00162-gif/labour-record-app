package com.madni.labourrecord.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.madni.labourrecord.LabourRecordApp
import com.madni.labourrecord.data.local.*
import com.madni.labourrecord.domain.model.*
import com.madni.labourrecord.domain.pdf.PdfReportGenerator
import com.madni.labourrecord.util.Formatters
import com.madni.labourrecord.util.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LabourRecordApp
    val repository = app.repository
    val backupManager = app.backupManager

    val settings: StateFlow<SettingsEntity> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsEntity())

    val allWorkers: StateFlow<List<WorkerEntity>> = repository.allWorkersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeWorkers: StateFlow<List<WorkerEntity>> = repository.activeWorkersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workerSummaries: StateFlow<List<WorkerSummary>> = repository.workerSummariesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = repository.dashboardMetricsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val allPayments: StateFlow<List<PaymentEntity>> = repository.allPaymentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupHistory: StateFlow<List<BackupHistoryEntity>> = repository.backupHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val s = repository.getSettingsSync()
            if (s.appPinHash.isNullOrEmpty()) {
                _isUnlocked.value = true
            }
            backupManager.runAutoBackupIfDue()
        }
    }

    fun emitMessage(msg: String) {
        _toastMessage.tryEmit(msg)
    }

    fun verifyAppPin(pin: String): Boolean {
        val s = settings.value
        val ok = SecurityUtils.verifyPin(pin, s.appPinSalt, s.appPinHash)
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun setAppPin(pin: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(pin, salt)
            repository.updateSettings { it.copy(appPinSalt = salt, appPinHash = hash) }
            _isUnlocked.value = true
            onDone()
        }
    }

    fun clearAppPin(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(appPinSalt = null, appPinHash = null) }
            _isUnlocked.value = true
            onDone()
        }
    }

    fun switchLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(language = language.code) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(themeMode = mode.code) }
        }
    }

    fun updateCompanySettings(
        companyName: String,
        contractorName: String,
        phone: String,
        address: String,
        currencySymbol: String,
        defaultStdHoursMinutes: Long,
        defaultOtMultiplierBps: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    companyName = companyName.trim().ifBlank { "Labour Record" },
                    contractorName = contractorName.trim(),
                    companyPhone = phone.trim(),
                    companyAddress = address.trim(),
                    currencySymbol = currencySymbol.trim().ifBlank { "Rs." },
                    defaultStandardHoursMinutes = defaultStdHoursMinutes.coerceAtLeast(60L),
                    defaultOvertimeMultiplierBps = defaultOtMultiplierBps.coerceAtLeast(0L)
                )
            }
            onDone()
        }
    }

    fun saveCompanyLogoFromUri(context: Context, uri: Uri, onDone: (String?) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val logoDir = File(context.filesDir, "logos").apply { if (!exists()) mkdirs() }
                val dest = File(logoDir, "company_logo.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                repository.updateSettings { it.copy(companyLogoPath = dest.absolutePath) }
                withContext(Dispatchers.Main) { onDone(dest.absolutePath) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    emitMessage(e.message ?: "Failed to save logo")
                    onDone(null)
                }
            }
        }
    }

    fun removeCompanyLogo() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateSettings { it.copy(companyLogoPath = null) }
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoBackupEnabled = enabled) }
        }
    }

    // ----- Worker Operations -----

    fun addWorker(
        fullName: String,
        fatherName: String?,
        mobile: String?,
        type: WorkerType,
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        joiningDate: String,
        notes: String?,
        onSuccess: (Long) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val id = repository.addWorker(
                    fullName, fatherName, mobile, type,
                    dailyWagePaisa, standardHoursMinutes, joiningDate, notes
                )
                onSuccess(id)
            } catch (e: Exception) {
                onError(e.message ?: "Failed to save worker")
            }
        }
    }

    fun updateWorker(
        workerId: Long,
        fullName: String,
        fatherName: String?,
        mobile: String?,
        type: WorkerType,
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        joiningDate: String,
        leavingDate: String?,
        notes: String?,
        wageChangeReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.updateWorkerDetails(
                    workerId, fullName, fatherName, mobile, type,
                    dailyWagePaisa, standardHoursMinutes, joiningDate,
                    leavingDate, notes, wageChangeReason
                )
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update worker")
            }
        }
    }

    fun changeWorkerWage(
        workerId: Long,
        newWagePaisa: Long,
        reason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.changeWorkerWage(
                    workerId = workerId,
                    newDailyWagePaisa = newWagePaisa,
                    reason = reason
                )
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update wage")
            }
        }
    }

    fun archiveWorker(workerId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.archiveWorker(workerId)
            onSuccess()
        }
    }

    fun reactivateWorker(workerId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.reactivateWorker(workerId)
            onSuccess()
        }
    }

    // ----- Attendance Operations -----

    fun observeAttendanceByDate(date: String): Flow<List<AttendanceEntity>> =
        repository.observeAttendanceByDate(date)

    fun saveAttendanceSingle(
        workerId: Long,
        date: String,
        daysScaled: Long,
        overtimeMode: OvertimeInputMode,
        extraOrActualMinutes: Long,
        overtimeMultiplierBps: Long,
        notes: String?,
        allowUpdate: Boolean,
        editReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.saveAttendance(
                    workerId = workerId,
                    date = date,
                    daysScaled = daysScaled,
                    overtimeInputMode = overtimeMode,
                    extraOrActualMinutes = extraOrActualMinutes,
                    overtimeMultiplierBps = overtimeMultiplierBps,
                    notes = notes,
                    allowUpdate = allowUpdate,
                    editReason = editReason
                )
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Failed to save attendance")
            }
        }
    }

    // ----- Payments -----

    fun checkDuplicatePayment(
        workerId: Long,
        date: String,
        amountPaisa: Long,
        onResult: (Int) -> Unit
    ) {
        viewModelScope.launch {
            val count = repository.countPotentialDuplicatePayments(workerId, date, amountPaisa)
            onResult(count)
        }
    }

    fun recordPayment(
        workerId: Long,
        date: String,
        amountPaisa: Long,
        method: PaymentMethod,
        type: PaymentType,
        referenceNumber: String?,
        notes: String?,
        onSuccess: (PaymentSaveResult) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = repository.recordPayment(
                    workerId = workerId,
                    paymentDate = date,
                    amountPaisa = amountPaisa,
                    paymentMethod = method,
                    paymentType = type,
                    referenceNumber = referenceNumber,
                    notes = notes
                )
                onSuccess(res)
            } catch (e: Exception) {
                onError(e.message ?: "Failed to save payment")
            }
        }
    }

    // ----- Reports & PDF -----

    fun observeReport(startDate: String, endDate: String): Flow<ReportSummary> =
        repository.observeReport(startDate, endDate)

    fun observeWorker(workerId: Long): Flow<WorkerEntity?> = repository.observeWorker(workerId)
    fun observeWorkerLedger(workerId: Long): Flow<List<TransactionLedgerRow>> = repository.buildLedgerFlow(workerId)
    fun observeWorkerWageHistory(workerId: Long): Flow<List<WageHistoryEntity>> = repository.observeWageHistory(workerId)
    fun observeWorkerAuditLogs(workerId: Long): Flow<List<AttendanceAuditLogEntity>> = repository.observeWorkerAuditLogs(workerId)
    fun observeWorkerAttendance(workerId: Long): Flow<List<AttendanceEntity>> = repository.observeWorkerAttendance(workerId)
    fun observeWorkerPayments(workerId: Long): Flow<List<PaymentEntity>> = repository.observeWorkerPayments(workerId)

    fun generateWorkerPdf(
        context: Context,
        workerId: Long,
        startDate: String,
        endDate: String,
        language: AppLanguage,
        onResult: (Result<File>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val s = repository.getSettingsSync()
                    val summary = repository.getReportSync(startDate, endDate, workerId)
                    val row = summary.workerRows.firstOrNull()
                        ?: error("Worker not found")
                    PdfReportGenerator.generateWorkerStatementPdf(context, s, row, startDate, endDate, language)
                }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun generateCompanyPdf(
        context: Context,
        startDate: String,
        endDate: String,
        language: AppLanguage,
        onResult: (Result<File>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val s = repository.getSettingsSync()
                    val summary = repository.getReportSync(startDate, endDate, null)
                    PdfReportGenerator.generateCompanySummaryPdf(context, s, summary, language)
                }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun generateReceiptPdf(
        context: Context,
        workerId: Long,
        payment: PaymentEntity,
        remainingBalancePaisa: Long,
        language: AppLanguage,
        onResult: (Result<File>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val s = repository.getSettingsSync()
                    val w = repository.getWorkerByIdSync(workerId) ?: error("Worker not found")
                    PdfReportGenerator.generatePaymentReceiptPdf(
                        context, s, w, payment, remainingBalancePaisa, language
                    )
                }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    // ----- Backup & Restore -----

    fun createLocalBackup(onResult: (Result<BackupHistoryEntity>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching { backupManager.createLocalBackup(BackupType.MANUAL, "Manual local backup") }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun exportBackupToUri(uri: Uri, onResult: (Result<BackupHistoryEntity>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching { backupManager.exportBackupToUri(uri) }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun restoreFromLocalFile(filePath: String, onResult: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching { backupManager.restoreFromLocalFile(filePath) }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun restoreFromUri(uri: Uri, onResult: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching { backupManager.restoreFromUri(uri) }
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun loadSampleData(onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            withContext(Dispatchers.IO) { repository.loadSampleData() }
            _isBusy.value = false
            onDone()
        }
    }

    fun currentYearRange(): Pair<String, String> = Formatters.yearRange()
}
