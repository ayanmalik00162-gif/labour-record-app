package com.madni.labourrecord.domain.model

import com.madni.labourrecord.data.local.AttendanceEntity
import com.madni.labourrecord.data.local.PaymentEntity
import com.madni.labourrecord.data.local.WorkerEntity

data class WorkerSummary(
    val worker: WorkerEntity,
    val totalDaysScaled: Long = 0L,
    val totalOvertimeMinutes: Long = 0L,
    val totalEarnedPaisa: Long = 0L,
    val totalPaidPaisa: Long = 0L,
    val remainingBalancePaisa: Long = 0L,
    val attendanceCount: Int = 0,
    val paymentCount: Int = 0
) {
    val paymentStatus: PaymentStatusFilter
        get() = when {
            totalEarnedPaisa == 0L && totalPaidPaisa == 0L -> PaymentStatusFilter.ALL
            remainingBalancePaisa <= 0L -> PaymentStatusFilter.PAID
            totalPaidPaisa == 0L -> PaymentStatusFilter.UNPAID
            else -> PaymentStatusFilter.PARTIALLY_PAID
        }
}

data class DashboardMetrics(
    val totalMistries: Int = 0,
    val totalLabourWorkers: Int = 0,
    val totalOtherWorkers: Int = 0,
    val totalArchivedWorkers: Int = 0,
    val workersPresentToday: Int = 0,
    val todayTotalCostPaisa: Long = 0L,
    val totalOvertimeMinutes: Long = 0L,
    val totalOutstandingPaisa: Long = 0L,
    val totalPaidPaisa: Long = 0L,
    val currentMonthExpensesPaisa: Long = 0L,
    val monthlyExpensePoints: List<MonthlyExpensePoint> = emptyList(),
    val topWorkerEarnings: List<WorkerEarningsPoint> = emptyList()
)

data class MonthlyExpensePoint(
    val monthLabel: String,
    val yearMonth: String,
    val expensePaisa: Long
)

data class WorkerEarningsPoint(
    val workerName: String,
    val workerType: String,
    val earnedPaisa: Long
)

/**
 * Unified chronological ledger row for Individual Worker Account:
 * Date | Working Days | Overtime | Daily Wage | Total Earnings | Payment | Balance
 */
data class TransactionLedgerRow(
    val id: String,
    val date: String,
    val isAttendance: Boolean,
    val daysScaled: Long = 0L,
    val overtimeMinutes: Long = 0L,
    val dailyWageSnapshotPaisa: Long = 0L,
    val regularWagePaisa: Long = 0L,
    val overtimeWagePaisa: Long = 0L,
    val totalEarningsPaisa: Long = 0L,
    val paymentAmountPaisa: Long = 0L,
    val paymentMethod: String? = null,
    val paymentType: String? = null,
    val receiptNumber: String? = null,
    val referenceNumber: String? = null,
    val runningBalancePaisa: Long = 0L,
    val notes: String? = null,
    val sortTimestamp: Long = 0L
)

data class ReportWorkerRow(
    val worker: WorkerEntity,
    val totalDaysScaled: Long,
    val totalOvertimeMinutes: Long,
    val regularWagePaisa: Long,
    val overtimeWagePaisa: Long,
    val totalEarnedPaisa: Long,
    val totalPaidPaisa: Long,
    val remainingBalancePaisa: Long,
    val attendanceEntries: List<AttendanceEntity> = emptyList(),
    val paymentEntries: List<PaymentEntity> = emptyList()
)

data class ReportSummary(
    val startDate: String,
    val endDate: String,
    val workerRows: List<ReportWorkerRow> = emptyList(),
    val totalDaysScaled: Long = 0L,
    val totalOvertimeMinutes: Long = 0L,
    val totalRegularWagePaisa: Long = 0L,
    val totalOvertimeWagePaisa: Long = 0L,
    val totalEarnedPaisa: Long = 0L,
    val totalPaidPaisa: Long = 0L,
    val totalRemainingBalancePaisa: Long = 0L
)

data class AttendanceDraft(
    val workerId: Long,
    val selected: Boolean = false,
    val daysText: String = "1",
    val overtimeMode: OvertimeInputMode = OvertimeInputMode.ADDITIONAL_OVERTIME,
    val hoursText: String = "0",
    val multiplierText: String = "1",
    val notes: String = "",
    val existingAttendanceId: Long? = null
)

data class PaymentSaveResult(
    val paymentId: Long,
    val receiptNumber: String,
    val isDuplicateWarning: Boolean = false,
    val existingCount: Int = 0
)
