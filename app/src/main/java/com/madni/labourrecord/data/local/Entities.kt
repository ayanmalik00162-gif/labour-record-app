package com.madni.labourrecord.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "contractors")
data class ContractorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val companyName: String = "Labour Record Construction",
    val phone: String = "",
    val address: String = "",
    val logoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "workers",
    indices = [
        Index(value = ["fullName"]),
        Index(value = ["workerType"]),
        Index(value = ["isActive"]),
        Index(value = ["mobileNumber"])
    ]
)
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val fatherName: String? = null,
    val mobileNumber: String? = null,
    /** MISTRY, LABOUR, OTHER */
    val workerType: String,
    /** Exact daily wage in paisa (1 PKR = 100 paisa) */
    val dailyWagePaisa: Long,
    /** Standard working hours stored in minutes (default 8h = 480) */
    val standardHoursMinutes: Long = 480L,
    /** ISO yyyy-MM-dd */
    val joiningDate: String,
    /** Nullable ISO yyyy-MM-dd when archived/left */
    val leavingDate: String? = null,
    val notes: String? = null,
    /** Soft delete / Archive flag. Historical records are NEVER permanently deleted. */
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wage_history",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["workerId"])]
)
data class WageHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workerId: Long,
    val previousDailyWagePaisa: Long,
    val newDailyWagePaisa: Long,
    val previousStandardHoursMinutes: Long,
    val newStandardHoursMinutes: Long,
    /** ISO yyyy-MM-dd */
    val effectiveDate: String,
    val reason: String? = null,
    val changedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workerId", "date"], unique = true),
        Index(value = ["date"]),
        Index(value = ["workerId"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workerId: Long,
    /** ISO yyyy-MM-dd */
    val date: String,
    /** Scaled by 1000: 1.0 day = 1000L, 0.5 day = 500L */
    val daysScaled: Long,
    /** Immutable snapshot of worker's daily wage applicable on this date (paisa) */
    val dailyWagePaisaSnapshot: Long,
    /** Immutable snapshot of standard hours applicable on this date (minutes) */
    val standardHoursMinutesSnapshot: Long,
    /** Exact regular wage earned (paisa) */
    val regularWagePaisa: Long,
    /** Regular minutes worked (excludes overtime) */
    val regularMinutes: Long,
    /** Overtime minutes worked (separate from regular minutes) */
    val overtimeMinutes: Long = 0L,
    /** Snapshot hourly rate in paisa */
    val hourlyRatePaisaSnapshot: Long,
    /** Snapshot overtime multiplier in bps (100 = 1x, 150 = 1.5x, 200 = 2x) */
    val overtimeMultiplierBpsSnapshot: Long,
    /** Exact overtime wage earned (paisa) */
    val overtimeWagePaisa: Long = 0L,
    /** Exact total = regularWagePaisa + overtimeWagePaisa */
    val totalEarningsPaisa: Long,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "overtime",
    foreignKeys = [
        ForeignKey(
            entity = AttendanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["attendanceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["attendanceId"], unique = true),
        Index(value = ["workerId", "date"])
    ]
)
data class OvertimeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attendanceId: Long,
    val workerId: Long,
    val date: String,
    /** ADDITIONAL_OVERTIME or ACTUAL_TOTAL_HOURS */
    val inputMode: String,
    val actualWorkedMinutes: Long,
    val overtimeMinutes: Long,
    val hourlyRatePaisaSnapshot: Long,
    val multiplierBpsSnapshot: Long,
    val overtimeAmountPaisa: Long,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance_audit_log",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["attendanceId"]), Index(value = ["workerId"])]
)
data class AttendanceAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attendanceId: Long,
    val workerId: Long,
    val date: String,
    val previousDaysScaled: Long,
    val newDaysScaled: Long,
    val previousOvertimeMinutes: Long,
    val newOvertimeMinutes: Long,
    val previousTotalPaisa: Long,
    val newTotalPaisa: Long,
    val reason: String? = null,
    val editedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workerId"]),
        Index(value = ["paymentDate"]),
        Index(value = ["receiptNumber"], unique = true),
        Index(value = ["idempotencyKey"], unique = true)
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workerId: Long,
    /** ISO yyyy-MM-dd */
    val paymentDate: String,
    /** Exact payment amount in paisa */
    val amountPaisa: Long,
    /** CASH, BANK, OTHER */
    val paymentMethod: String,
    /** REGULAR or ADVANCE */
    val paymentType: String = "REGULAR",
    val referenceNumber: String? = null,
    val receiptNumber: String,
    val notes: String? = null,
    val idempotencyKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    /** en or ur */
    val language: String = "en",
    /** LIGHT, DARK, SYSTEM */
    val themeMode: String = "LIGHT",
    /** Default 8 hours = 480 minutes */
    val defaultStandardHoursMinutes: Long = 480L,
    /** Default 1.5x = 150 bps (Wait: let user pick 1x/1.5x/2x/custom; default 1x matches basic example, 1.5x selectable) */
    val defaultOvertimeMultiplierBps: Long = 100L,
    val currencyCode: String = "PKR",
    val currencySymbol: String = "Rs.",
    val autoBackupEnabled: Boolean = true,
    val lastAutoBackupAt: Long? = null,
    val appPinHash: String? = null,
    val appPinSalt: String? = null,
    val companyName: String = "Labour Record",
    val contractorName: String = "",
    val companyPhone: String = "",
    val companyAddress: String = "",
    val companyLogoPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    /** MANUAL, AUTO, PRE_RESTORE, EXPORT, IMPORT */
    val backupType: String,
    val recordCount: Int,
    val checksumSha256: String,
    val status: String = "SUCCESS",
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
