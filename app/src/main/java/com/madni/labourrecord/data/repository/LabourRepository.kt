package com.madni.labourrecord.data.repository

import androidx.room.withTransaction
import com.madni.labourrecord.data.local.*
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.*
import com.madni.labourrecord.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class LabourRepository(private val db: AppDatabase) {

    private val workerDao = db.workerDao()
    private val wageHistoryDao = db.wageHistoryDao()
    private val attendanceDao = db.attendanceDao()
    private val overtimeDao = db.overtimeDao()
    private val auditLogDao = db.attendanceAuditLogDao()
    private val paymentDao = db.paymentDao()
    private val settingsDao = db.settingsDao()
    private val contractorDao = db.contractorDao()
    private val backupHistoryDao = db.backupHistoryDao()

    // ----- Reactive Streams -----

    val settingsFlow: Flow<SettingsEntity> = settingsDao.observeSettings().map { it ?: SettingsEntity() }
    val allWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeAll()
    val activeWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeActive()
    val archivedWorkersFlow: Flow<List<WorkerEntity>> = workerDao.observeArchived()
    val allAttendanceFlow: Flow<List<AttendanceEntity>> = attendanceDao.observeAll()
    val allPaymentsFlow: Flow<List<PaymentEntity>> = paymentDao.observeAll()
    val backupHistoryFlow: Flow<List<BackupHistoryEntity>> = backupHistoryDao.observeAll()

    fun observeWorker(workerId: Long): Flow<WorkerEntity?> = workerDao.observeById(workerId)
    fun observeWageHistory(workerId: Long): Flow<List<WageHistoryEntity>> = wageHistoryDao.observeForWorker(workerId)
    fun observeWorkerAttendance(workerId: Long): Flow<List<AttendanceEntity>> = attendanceDao.observeForWorker(workerId)
    fun observeWorkerPayments(workerId: Long): Flow<List<PaymentEntity>> = paymentDao.observeForWorker(workerId)
    fun observeWorkerAuditLogs(workerId: Long): Flow<List<AttendanceAuditLogEntity>> = auditLogDao.observeForWorker(workerId)
    fun observeAttendanceByDate(date: String): Flow<List<AttendanceEntity>> = attendanceDao.observeByDate(date)

    val workerSummariesFlow: Flow<List<WorkerSummary>> = combine(
        allWorkersFlow,
        allAttendanceFlow,
        allPaymentsFlow
    ) { workers, attendances, payments ->
        val attByWorker = attendances.groupBy { it.workerId }
        val payByWorker = payments.groupBy { it.workerId }
        workers.map { w ->
            val wAtt = attByWorker[w.id].orEmpty()
            val wPay = payByWorker[w.id].orEmpty()
            val earned = wAtt.sumOf { it.totalEarningsPaisa }
            val paid = wPay.sumOf { it.amountPaisa }
            WorkerSummary(
                worker = w,
                totalDaysScaled = wAtt.sumOf { it.daysScaled },
                totalOvertimeMinutes = wAtt.sumOf { it.overtimeMinutes },
                totalEarnedPaisa = earned,
                totalPaidPaisa = paid,
                remainingBalancePaisa = WageCalculator.computeRemainingBalancePaisa(earned, paid),
                attendanceCount = wAtt.size,
                paymentCount = wPay.size
            )
        }
    }

    val dashboardMetricsFlow: Flow<DashboardMetrics> = combine(
        allWorkersFlow,
        allAttendanceFlow,
        allPaymentsFlow
    ) { workers, attendances, payments ->
        val today = Formatters.todayIso()
        val currentMonth = YearMonth.now()
        val (monthStart, monthEnd) = Formatters.monthRange(currentMonth)

        val activeWorkers = workers.filter { it.isActive }
        val todayAttendance = attendances.filter { it.date == today }
        val monthAttendance = attendances.filter { it.date in monthStart..monthEnd }

        val totalEarnedAll = attendances.sumOf { it.totalEarningsPaisa }
        val totalPaidAll = payments.sumOf { it.amountPaisa }
        val outstanding = workers.sumOf { w ->
            val wEarned = attendances.filter { it.workerId == w.id }.sumOf { it.totalEarningsPaisa }
            val wPaid = payments.filter { it.workerId == w.id }.sumOf { it.amountPaisa }
            maxOf(0L, wEarned - wPaid)
        }

        // Last 6 months expense chart data
        val monthFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
        val monthlyPoints = (5 downTo 0).map { offset ->
            val ym = currentMonth.minusMonths(offset.toLong())
            val (s, e) = Formatters.monthRange(ym)
            val exp = attendances.filter { it.date in s..e }.sumOf { it.totalEarningsPaisa }
            MonthlyExpensePoint(
                monthLabel = ym.atDay(1).format(monthFormatter),
                yearMonth = ym.toString(),
                expensePaisa = exp
            )
        }

        val workerMap = workers.associateBy { it.id }
        val topWorkers = attendances
            .groupBy { it.workerId }
            .mapNotNull { (wid, list) ->
                val w = workerMap[wid] ?: return@mapNotNull null
                WorkerEarningsPoint(
                    workerName = w.fullName,
                    workerType = w.workerType,
                    earnedPaisa = list.sumOf { it.totalEarningsPaisa }
                )
            }
            .sortedByDescending { it.earnedPaisa }
            .take(6)

        DashboardMetrics(
            totalMistries = activeWorkers.count { it.workerType == WorkerType.MISTRY.code },
            totalLabourWorkers = activeWorkers.count { it.workerType == WorkerType.LABOUR.code },
            totalOtherWorkers = activeWorkers.count { it.workerType == WorkerType.OTHER.code },
            totalArchivedWorkers = workers.count { !it.isActive },
            workersPresentToday = todayAttendance.filter { it.daysScaled > 0L }.map { it.workerId }.distinct().size,
            todayTotalCostPaisa = todayAttendance.sumOf { it.totalEarningsPaisa },
            totalOvertimeMinutes = attendances.sumOf { it.overtimeMinutes },
            totalOutstandingPaisa = if (outstanding > 0L) outstanding else maxOf(0L, totalEarnedAll - totalPaidAll),
            totalPaidPaisa = totalPaidAll,
            currentMonthExpensesPaisa = monthAttendance.sumOf { it.totalEarningsPaisa },
            monthlyExpensePoints = monthlyPoints,
            topWorkerEarnings = topWorkers
        )
    }

    fun buildLedgerFlow(workerId: Long): Flow<List<TransactionLedgerRow>> = combine(
        observeWorkerAttendance(workerId),
        observeWorkerPayments(workerId)
    ) { attendances, payments ->
        val raw = mutableListOf<TransactionLedgerRow>()
        attendances.forEach { a ->
            raw.add(
                TransactionLedgerRow(
                    id = "ATT-${a.id}",
                    date = a.date,
                    isAttendance = true,
                    daysScaled = a.daysScaled,
                    overtimeMinutes = a.overtimeMinutes,
                    dailyWageSnapshotPaisa = a.dailyWagePaisaSnapshot,
                    regularWagePaisa = a.regularWagePaisa,
                    overtimeWagePaisa = a.overtimeWagePaisa,
                    totalEarningsPaisa = a.totalEarningsPaisa,
                    notes = a.notes,
                    sortTimestamp = a.createdAt
                )
            )
        }
        payments.forEach { p ->
            raw.add(
                TransactionLedgerRow(
                    id = "PAY-${p.id}",
                    date = p.paymentDate,
                    isAttendance = false,
                    paymentAmountPaisa = p.amountPaisa,
                    paymentMethod = p.paymentMethod,
                    paymentType = p.paymentType,
                    receiptNumber = p.receiptNumber,
                    referenceNumber = p.referenceNumber,
                    notes = p.notes,
                    sortTimestamp = p.createdAt
                )
            )
        }

        // Compute running balance chronologically ascending, then reverse for newest-first UI display
        val asc = raw.sortedWith(compareBy<TransactionLedgerRow> { it.date }.thenBy { it.sortTimestamp })
        var runningBalance = 0L
        val withBalance = asc.map { row ->
            runningBalance += if (row.isAttendance) row.totalEarningsPaisa else -row.paymentAmountPaisa
            row.copy(runningBalancePaisa = runningBalance)
        }
        withBalance.reversed()
    }

    fun observeReport(startDate: String, endDate: String): Flow<ReportSummary> = combine(
        allWorkersFlow,
        attendanceDao.observeInRange(startDate, endDate),
        paymentDao.observeInRange(startDate, endDate)
    ) { workers, attendances, payments ->
        val attByWorker = attendances.groupBy { it.workerId }
        val payByWorker = payments.groupBy { it.workerId }

        val rows = workers.mapNotNull { w ->
            val wAtt = attByWorker[w.id].orEmpty()
            val wPay = payByWorker[w.id].orEmpty()
            if (wAtt.isEmpty() && wPay.isEmpty()) return@mapNotNull null
            val earned = wAtt.sumOf { it.totalEarningsPaisa }
            val paid = wPay.sumOf { it.amountPaisa }
            ReportWorkerRow(
                worker = w,
                totalDaysScaled = wAtt.sumOf { it.daysScaled },
                totalOvertimeMinutes = wAtt.sumOf { it.overtimeMinutes },
                regularWagePaisa = wAtt.sumOf { it.regularWagePaisa },
                overtimeWagePaisa = wAtt.sumOf { it.overtimeWagePaisa },
                totalEarnedPaisa = earned,
                totalPaidPaisa = paid,
                remainingBalancePaisa = WageCalculator.computeRemainingBalancePaisa(earned, paid),
                attendanceEntries = wAtt.sortedBy { it.date },
                paymentEntries = wPay.sortedBy { it.paymentDate }
            )
        }

        ReportSummary(
            startDate = startDate,
            endDate = endDate,
            workerRows = rows,
            totalDaysScaled = rows.sumOf { it.totalDaysScaled },
            totalOvertimeMinutes = rows.sumOf { it.totalOvertimeMinutes },
            totalRegularWagePaisa = rows.sumOf { it.regularWagePaisa },
            totalOvertimeWagePaisa = rows.sumOf { it.overtimeWagePaisa },
            totalEarnedPaisa = rows.sumOf { it.totalEarnedPaisa },
            totalPaidPaisa = rows.sumOf { it.totalPaidPaisa },
            totalRemainingBalancePaisa = rows.sumOf { it.remainingBalancePaisa }
        )
    }

    // ----- Worker Mutations -----

    suspend fun addWorker(
        fullName: String,
        fatherName: String?,
        mobileNumber: String?,
        workerType: WorkerType,
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        joiningDate: String,
        notes: String?
    ): Long = db.withTransaction {
        require(fullName.isNotBlank()) { "Worker name is required" }
        require(dailyWagePaisa > 0L) { "Daily wage must be greater than zero" }
        require(standardHoursMinutes > 0L) { "Standard hours must be greater than zero" }

        val now = System.currentTimeMillis()
        val id = workerDao.insert(
            WorkerEntity(
                fullName = fullName.trim(),
                fatherName = fatherName?.trim()?.takeIf { it.isNotEmpty() },
                mobileNumber = mobileNumber?.trim()?.takeIf { it.isNotEmpty() },
                workerType = workerType.code,
                dailyWagePaisa = dailyWagePaisa,
                standardHoursMinutes = standardHoursMinutes,
                joiningDate = joiningDate,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
        )
        wageHistoryDao.insert(
            WageHistoryEntity(
                workerId = id,
                previousDailyWagePaisa = 0L,
                newDailyWagePaisa = dailyWagePaisa,
                previousStandardHoursMinutes = standardHoursMinutes,
                newStandardHoursMinutes = standardHoursMinutes,
                effectiveDate = joiningDate,
                reason = "Initial daily wage",
                changedAt = now
            )
        )
        id
    }

    suspend fun updateWorkerDetails(
        workerId: Long,
        fullName: String,
        fatherName: String?,
        mobileNumber: String?,
        workerType: WorkerType,
        dailyWagePaisa: Long,
        standardHoursMinutes: Long,
        joiningDate: String,
        leavingDate: String?,
        notes: String?,
        wageChangeReason: String? = null
    ) = db.withTransaction {
        val existing = workerDao.getById(workerId) ?: error("Worker not found")
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            fullName = fullName.trim(),
            fatherName = fatherName?.trim()?.takeIf { it.isNotEmpty() },
            mobileNumber = mobileNumber?.trim()?.takeIf { it.isNotEmpty() },
            workerType = workerType.code,
            dailyWagePaisa = dailyWagePaisa,
            standardHoursMinutes = standardHoursMinutes,
            joiningDate = joiningDate,
            leavingDate = leavingDate?.trim()?.takeIf { it.isNotEmpty() },
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = now
        )
        workerDao.update(updated)

        // Record immutable WageHistory entry if wage or standard hours changed.
        // Historical attendance entries keep their own snapshot and are NEVER mutated!
        if (existing.dailyWagePaisa != dailyWagePaisa ||
            existing.standardHoursMinutes != standardHoursMinutes
        ) {
            wageHistoryDao.insert(
                WageHistoryEntity(
                    workerId = workerId,
                    previousDailyWagePaisa = existing.dailyWagePaisa,
                    newDailyWagePaisa = dailyWagePaisa,
                    previousStandardHoursMinutes = existing.standardHoursMinutes,
                    newStandardHoursMinutes = standardHoursMinutes,
                    effectiveDate = Formatters.todayIso(),
                    reason = wageChangeReason?.trim()?.takeIf { it.isNotEmpty() } ?: "Wage updated",
                    changedAt = now
                )
            )
        }
    }

    suspend fun changeWorkerWage(
        workerId: Long,
        newDailyWagePaisa: Long,
        newStandardHoursMinutes: Long? = null,
        effectiveDate: String = Formatters.todayIso(),
        reason: String? = null
    ) = db.withTransaction {
        require(newDailyWagePaisa > 0L) { "Daily wage must be greater than zero" }
        val existing = workerDao.getById(workerId) ?: error("Worker not found")
        val stdHours = newStandardHoursMinutes ?: existing.standardHoursMinutes
        require(stdHours > 0L) { "Standard hours must be greater than zero" }
        val now = System.currentTimeMillis()

        workerDao.update(
            existing.copy(
                dailyWagePaisa = newDailyWagePaisa,
                standardHoursMinutes = stdHours,
                updatedAt = now
            )
        )
        wageHistoryDao.insert(
            WageHistoryEntity(
                workerId = workerId,
                previousDailyWagePaisa = existing.dailyWagePaisa,
                newDailyWagePaisa = newDailyWagePaisa,
                previousStandardHoursMinutes = existing.standardHoursMinutes,
                newStandardHoursMinutes = stdHours,
                effectiveDate = effectiveDate,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() } ?: "Daily wage changed",
                changedAt = now
            )
        )
    }

    /**
     * Soft delete / Archive worker so all historical attendance, wages, payments,
     * and reports remain intact and accessible forever.
     */
    suspend fun archiveWorker(workerId: Long, leavingDate: String = Formatters.todayIso()) {
        workerDao.setActiveStatus(
            id = workerId,
            active = false,
            leavingDate = leavingDate,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun reactivateWorker(workerId: Long) {
        workerDao.setActiveStatus(
            id = workerId,
            active = true,
            leavingDate = null,
            updatedAt = System.currentTimeMillis()
        )
    }

    // ----- Attendance Mutations (Duplicate-Safe + Snapshot + Audit Log) -----

    suspend fun getAttendanceByWorkerAndDate(workerId: Long, date: String): AttendanceEntity? =
        attendanceDao.getByWorkerAndDate(workerId, date)

    /**
     * Saves attendance for a worker on a given date.
     * - If an entry already exists and [allowUpdate] is false, throws IllegalStateException to prevent duplicate entry.
     * - If [allowUpdate] is true, updates the record and writes an immutable [AttendanceAuditLogEntity].
     * - Always snapshots the worker's daily wage & hourly rate for new entries (and preserves existing wage snapshot on edit unless explicitly requested).
     */
    suspend fun saveAttendance(
        workerId: Long,
        date: String,
        daysScaled: Long,
        overtimeInputMode: OvertimeInputMode,
        extraOrActualMinutes: Long,
        overtimeMultiplierBps: Long,
        notes: String? = null,
        allowUpdate: Boolean = false,
        editReason: String? = null
    ): Long = db.withTransaction {
        val worker = workerDao.getById(workerId) ?: error("Worker not found")
        val existing = attendanceDao.getByWorkerAndDate(workerId, date)
        if (existing != null && !allowUpdate) {
            throw IllegalStateException("Attendance already recorded for ${worker.fullName} on $date")
        }

        // Preserve historical wage snapshot when editing an old attendance entry!
        val snapshotWage = existing?.dailyWagePaisaSnapshot ?: worker.dailyWagePaisa
        val snapshotStdHours = existing?.standardHoursMinutesSnapshot ?: worker.standardHoursMinutes

        val calc = WageCalculator.calculateAttendance(
            dailyWagePaisa = snapshotWage,
            standardHoursMinutes = snapshotStdHours,
            daysScaled = daysScaled,
            overtimeInputMode = overtimeInputMode,
            extraOrActualMinutes = extraOrActualMinutes,
            overtimeMultiplierBps = overtimeMultiplierBps
        )

        val now = System.currentTimeMillis()
        val attendanceId: Long

        if (existing == null) {
            attendanceId = attendanceDao.insert(
                AttendanceEntity(
                    workerId = workerId,
                    date = date,
                    daysScaled = calc.daysScaled,
                    dailyWagePaisaSnapshot = calc.dailyWagePaisaSnapshot,
                    standardHoursMinutesSnapshot = calc.standardHoursMinutesSnapshot,
                    regularWagePaisa = calc.regularWagePaisa,
                    regularMinutes = calc.regularMinutes,
                    overtimeMinutes = calc.overtimeMinutes,
                    hourlyRatePaisaSnapshot = calc.hourlyRatePaisaSnapshot,
                    overtimeMultiplierBpsSnapshot = calc.overtimeMultiplierBpsSnapshot,
                    overtimeWagePaisa = calc.overtimeWagePaisa,
                    totalEarningsPaisa = calc.totalEarningsPaisa,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            attendanceId = existing.id
            auditLogDao.insert(
                AttendanceAuditLogEntity(
                    attendanceId = existing.id,
                    workerId = workerId,
                    date = date,
                    previousDaysScaled = existing.daysScaled,
                    newDaysScaled = calc.daysScaled,
                    previousOvertimeMinutes = existing.overtimeMinutes,
                    newOvertimeMinutes = calc.overtimeMinutes,
                    previousTotalPaisa = existing.totalEarningsPaisa,
                    newTotalPaisa = calc.totalEarningsPaisa,
                    reason = editReason?.trim()?.takeIf { it.isNotEmpty() } ?: "Attendance edited",
                    editedAt = now
                )
            )
            attendanceDao.update(
                existing.copy(
                    daysScaled = calc.daysScaled,
                    regularWagePaisa = calc.regularWagePaisa,
                    regularMinutes = calc.regularMinutes,
                    overtimeMinutes = calc.overtimeMinutes,
                    hourlyRatePaisaSnapshot = calc.hourlyRatePaisaSnapshot,
                    overtimeMultiplierBpsSnapshot = calc.overtimeMultiplierBpsSnapshot,
                    overtimeWagePaisa = calc.overtimeWagePaisa,
                    totalEarningsPaisa = calc.totalEarningsPaisa,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    updatedAt = now
                )
            )
        }

        // Sync separate Overtime table (1:1 with attendance)
        if (calc.overtimeMinutes > 0L) {
            val actualTotalMin = if (overtimeInputMode == OvertimeInputMode.ACTUAL_TOTAL_HOURS) {
                extraOrActualMinutes
            } else {
                calc.regularMinutes + calc.overtimeMinutes
            }
            val existingOt = overtimeDao.getByAttendanceId(attendanceId)
            overtimeDao.upsert(
                OvertimeEntity(
                    id = existingOt?.id ?: 0L,
                    attendanceId = attendanceId,
                    workerId = workerId,
                    date = date,
                    inputMode = overtimeInputMode.code,
                    actualWorkedMinutes = actualTotalMin,
                    overtimeMinutes = calc.overtimeMinutes,
                    hourlyRatePaisaSnapshot = calc.hourlyRatePaisaSnapshot,
                    multiplierBpsSnapshot = calc.overtimeMultiplierBpsSnapshot,
                    overtimeAmountPaisa = calc.overtimeWagePaisa,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = existingOt?.createdAt ?: now,
                    updatedAt = now
                )
            )
        } else {
            overtimeDao.deleteByAttendanceId(attendanceId)
        }

        attendanceId
    }

    // ----- Payment Mutations (Never Overwrite, Duplicate Check, Receipt Number) -----

    suspend fun countPotentialDuplicatePayments(workerId: Long, date: String, amountPaisa: Long): Int =
        paymentDao.countPotentialDuplicates(workerId, date, amountPaisa)

    suspend fun recordPayment(
        workerId: Long,
        paymentDate: String,
        amountPaisa: Long,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType,
        referenceNumber: String?,
        notes: String?,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): PaymentSaveResult = db.withTransaction {
        require(amountPaisa > 0L) { "Payment amount must be greater than zero" }
        workerDao.getById(workerId) ?: error("Worker not found")

        val count = paymentDao.getCountSync() + 1
        val dateCompact = paymentDate.replace("-", "")
        val receiptNo = "LR-$dateCompact-${count.toString().padStart(4, '0')}-${UUID.randomUUID().toString().take(4).uppercase()}"

        val id = paymentDao.insert(
            PaymentEntity(
                workerId = workerId,
                paymentDate = paymentDate,
                amountPaisa = amountPaisa,
                paymentMethod = paymentMethod.code,
                paymentType = paymentType.code,
                referenceNumber = referenceNumber?.trim()?.takeIf { it.isNotEmpty() },
                receiptNumber = receiptNo,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                idempotencyKey = idempotencyKey,
                createdAt = System.currentTimeMillis()
            )
        )
        PaymentSaveResult(paymentId = id, receiptNumber = receiptNo)
    }

    // ----- Settings & Contractor -----

    suspend fun getSettingsSync(): SettingsEntity = settingsDao.getSettingsSync() ?: SettingsEntity()

    suspend fun updateSettings(transform: (SettingsEntity) -> SettingsEntity) = db.withTransaction {
        val current = settingsDao.getSettingsSync() ?: SettingsEntity()
        val updated = transform(current).copy(id = 1, updatedAt = System.currentTimeMillis())
        settingsDao.upsert(updated)

        val contractor = contractorDao.getPrimary() ?: ContractorEntity()
        contractorDao.upsert(
            contractor.copy(
                name = updated.contractorName,
                companyName = updated.companyName,
                phone = updated.companyPhone,
                address = updated.companyAddress,
                logoPath = updated.companyLogoPath,
                updatedAt = updated.updatedAt
            )
        )
    }

    // ----- Sync Helpers for PDF / Reports -----

    suspend fun getReportSync(startDate: String, endDate: String, workerId: Long? = null): ReportSummary {
        val allWorkers = workerDao.getAllSync()
        val targetWorkers = if (workerId != null) allWorkers.filter { it.id == workerId } else allWorkers
        val rows = targetWorkers.mapNotNull { w ->
            val wAtt = attendanceDao.getForWorkerInRangeSync(w.id, startDate, endDate)
            val wPay = paymentDao.getForWorkerInRangeSync(w.id, startDate, endDate)
            if (workerId == null && wAtt.isEmpty() && wPay.isEmpty()) return@mapNotNull null
            val earned = wAtt.sumOf { it.totalEarningsPaisa }
            val paid = wPay.sumOf { it.amountPaisa }
            ReportWorkerRow(
                worker = w,
                totalDaysScaled = wAtt.sumOf { it.daysScaled },
                totalOvertimeMinutes = wAtt.sumOf { it.overtimeMinutes },
                regularWagePaisa = wAtt.sumOf { it.regularWagePaisa },
                overtimeWagePaisa = wAtt.sumOf { it.overtimeWagePaisa },
                totalEarnedPaisa = earned,
                totalPaidPaisa = paid,
                remainingBalancePaisa = WageCalculator.computeRemainingBalancePaisa(earned, paid),
                attendanceEntries = wAtt,
                paymentEntries = wPay
            )
        }
        return ReportSummary(
            startDate = startDate,
            endDate = endDate,
            workerRows = rows,
            totalDaysScaled = rows.sumOf { it.totalDaysScaled },
            totalOvertimeMinutes = rows.sumOf { it.totalOvertimeMinutes },
            totalRegularWagePaisa = rows.sumOf { it.regularWagePaisa },
            totalOvertimeWagePaisa = rows.sumOf { it.overtimeWagePaisa },
            totalEarnedPaisa = rows.sumOf { it.totalEarnedPaisa },
            totalPaidPaisa = rows.sumOf { it.totalPaidPaisa },
            totalRemainingBalancePaisa = rows.sumOf { it.remainingBalancePaisa }
        )
    }

    suspend fun getWorkerByIdSync(workerId: Long): WorkerEntity? = workerDao.getById(workerId)

    /**
     * Loads realistic demo data ONLY when explicitly triggered by the user in Settings.
     * Never auto-populates production databases.
     */
    suspend fun loadSampleData() = db.withTransaction {
        if (workerDao.getAllSync().isNotEmpty()) return@withTransaction
        val today = LocalDate.now()
        val mistryId = addWorker(
            fullName = "Muhammad Aslam",
            fatherName = "Abdul Rehman",
            mobileNumber = "03001234567",
            workerType = WorkerType.MISTRY,
            dailyWagePaisa = 200_000L, // Rs. 2,000
            standardHoursMinutes = 480L,
            joiningDate = Formatters.formatIsoDate(today.minusDays(14)),
            notes = "Senior brick mason"
        )
        val mistry2Id = addWorker(
            fullName = "Tariq Mahmood",
            fatherName = "Muhammad Yousaf",
            mobileNumber = "03129876543",
            workerType = WorkerType.MISTRY,
            dailyWagePaisa = 180_000L, // Rs. 1,800
            standardHoursMinutes = 480L,
            joiningDate = Formatters.formatIsoDate(today.minusDays(10)),
            notes = "Plaster specialist"
        )
        val labourId = addWorker(
            fullName = "Imran Khan",
            fatherName = "Gulzar Ahmed",
            mobileNumber = "03451122334",
            workerType = WorkerType.LABOUR,
            dailyWagePaisa = 100_000L, // Rs. 1,000
            standardHoursMinutes = 480L,
            joiningDate = Formatters.formatIsoDate(today.minusDays(14)),
            notes = "Helper"
        )
        val labour2Id = addWorker(
            fullName = "Bilal Hussain",
            fatherName = "Sadiq Ali",
            mobileNumber = "03215566778",
            workerType = WorkerType.LABOUR,
            dailyWagePaisa = 120_000L, // Rs. 1,200
            standardHoursMinutes = 480L,
            joiningDate = Formatters.formatIsoDate(today.minusDays(10)),
            notes = "Material handling"
        )

        for (d in 5 downTo 0) {
            val date = Formatters.formatIsoDate(today.minusDays(d.toLong()))
            saveAttendance(
                workerId = mistryId,
                date = date,
                daysScaled = 1000L,
                overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
                extraOrActualMinutes = if (d == 1 || d == 3) 120L else 0L,
                overtimeMultiplierBps = 150L
            )
            saveAttendance(
                workerId = mistry2Id,
                date = date,
                daysScaled = if (d == 2) 500L else 1000L,
                overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
                extraOrActualMinutes = 0L,
                overtimeMultiplierBps = 100L
            )
            saveAttendance(
                workerId = labourId,
                date = date,
                daysScaled = 1000L,
                overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
                extraOrActualMinutes = if (d == 0) 60L else 0L,
                overtimeMultiplierBps = 100L
            )
            if (d <= 3) {
                saveAttendance(
                    workerId = labour2Id,
                    date = date,
                    daysScaled = 1000L,
                    overtimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
                    extraOrActualMinutes = 0L,
                    overtimeMultiplierBps = 100L
                )
            }
        }

        recordPayment(
            workerId = mistryId,
            paymentDate = Formatters.formatIsoDate(today.minusDays(2)),
            amountPaisa = 500_000L, // Rs. 5,000
            paymentMethod = PaymentMethod.CASH,
            paymentType = PaymentType.REGULAR,
            referenceNumber = null,
            notes = "Weekly advance"
        )
        recordPayment(
            workerId = labourId,
            paymentDate = Formatters.formatIsoDate(today.minusDays(1)),
            amountPaisa = 200_000L, // Rs. 2,000
            paymentMethod = PaymentMethod.CASH,
            paymentType = PaymentType.ADVANCE,
            referenceNumber = null,
            notes = "Part payment"
        )
    }
}
