package com.madni.labourrecord.domain.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.madni.labourrecord.data.local.*
import com.madni.labourrecord.domain.model.BackupType
import com.madni.labourrecord.util.Formatters
import com.madni.labourrecord.util.SecurityUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupPayload(
    val formatVersion: Int = 1,
    val appName: String = "Labour Record",
    val createdAt: Long = System.currentTimeMillis(),
    val contractors: List<ContractorEntity> = emptyList(),
    val workers: List<WorkerEntity> = emptyList(),
    val wageHistory: List<WageHistoryEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val overtime: List<OvertimeEntity> = emptyList(),
    val attendanceAuditLog: List<AttendanceAuditLogEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val settings: SettingsEntity? = null
) {
    fun totalRecordCount(): Int =
        contractors.size + workers.size + wageHistory.size +
            attendance.size + overtime.size + attendanceAuditLog.size + payments.size
}

data class BackupEnvelope(
    val checksumSha256: String,
    val payloadJson: String
)

class BackupManager(private val context: Context, private val db: AppDatabase) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun getBackupDir(): File {
        val dir = File(context.filesDir, "backups")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun buildBackupJson(): Pair<String, BackupPayload> {
        val payload = BackupPayload(
            formatVersion = 1,
            appName = "Labour Record",
            createdAt = System.currentTimeMillis(),
            contractors = db.contractorDao().getAllSync(),
            workers = db.workerDao().getAllSync(),
            wageHistory = db.wageHistoryDao().getAllSync(),
            attendance = db.attendanceDao().getAllSync(),
            overtime = db.overtimeDao().getAllSync(),
            attendanceAuditLog = db.attendanceAuditLogDao().getAllSync(),
            payments = db.paymentDao().getAllSync(),
            settings = db.settingsDao().getSettingsSync()
        )
        val payloadJson = gson.toJson(payload)
        val checksum = SecurityUtils.sha256Hex(payloadJson)
        val envelope = BackupEnvelope(checksumSha256 = checksum, payloadJson = payloadJson)
        return gson.toJson(envelope) to payload
    }

    suspend fun createLocalBackup(
        type: BackupType = BackupType.MANUAL,
        notes: String? = null
    ): BackupHistoryEntity {
        val (json, payload) = buildBackupJson()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val prefix = when (type) {
            BackupType.AUTO -> "auto"
            BackupType.PRE_RESTORE -> "pre_restore"
            BackupType.EXPORT -> "export"
            else -> "manual"
        }
        val fileName = "LabourRecord_${prefix}_$stamp.lrbak"
        val file = File(getBackupDir(), fileName)
        file.writeText(json, Charsets.UTF_8)

        val checksum = SecurityUtils.sha256Hex(gson.toJson(payload))
        val entry = BackupHistoryEntity(
            fileName = fileName,
            filePath = file.absolutePath,
            fileSizeBytes = file.length(),
            backupType = type.code,
            recordCount = payload.totalRecordCount(),
            checksumSha256 = checksum,
            status = "SUCCESS",
            notes = notes
        )
        val id = db.backupHistoryDao().insert(entry)
        return entry.copy(id = id)
    }

    suspend fun exportBackupToUri(uri: Uri): BackupHistoryEntity {
        val (json, payload) = buildBackupJson()
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open output location")

        val entry = BackupHistoryEntity(
            fileName = "Export_${Formatters.todayIso()}.lrbak",
            filePath = uri.toString(),
            fileSizeBytes = json.toByteArray(Charsets.UTF_8).size.toLong(),
            backupType = BackupType.EXPORT.code,
            recordCount = payload.totalRecordCount(),
            checksumSha256 = SecurityUtils.sha256Hex(gson.toJson(payload)),
            status = "SUCCESS",
            notes = "Exported to device storage"
        )
        val id = db.backupHistoryDao().insert(entry)
        return entry.copy(id = id)
    }

    suspend fun restoreFromLocalFile(filePath: String): Int {
        val file = File(filePath)
        require(file.exists()) { "Backup file does not exist" }
        val rawJson = file.readText(Charsets.UTF_8)
        return restoreFromJson(rawJson, BackupType.MANUAL, "Restored from ${file.name}")
    }

    suspend fun restoreFromUri(uri: Uri): Int {
        val rawJson = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: error("Unable to read backup file")
        return restoreFromJson(rawJson, BackupType.IMPORT, "Imported from device storage")
    }

    suspend fun restoreFromJson(rawJson: String, sourceType: BackupType, notes: String?): Int {
        val envelope = try {
            gson.fromJson(rawJson, BackupEnvelope::class.java)
        } catch (_: Exception) {
            error("Invalid backup file format")
        }
        require(envelope != null && !envelope.payloadJson.isNullOrBlank()) {
            "Corrupted backup file"
        }
        val expectedChecksum = SecurityUtils.sha256Hex(envelope.payloadJson)
        require(expectedChecksum.equals(envelope.checksumSha256, ignoreCase = true)) {
            "Backup checksum verification failed! File may be modified or corrupted."
        }
        val payload = gson.fromJson(envelope.payloadJson, BackupPayload::class.java)
            ?: error("Unable to parse backup data")

        // Mandatory safety backup of existing data BEFORE restoring!
        createLocalBackup(
            type = BackupType.PRE_RESTORE,
            notes = "Auto safety backup before restore"
        )

        // Restore atomically inside a single transaction in FK-safe order
        db.withTransaction {
            db.overtimeDao().deleteAll()
            db.attendanceAuditLogDao().deleteAll()
            db.attendanceDao().deleteAll()
            db.paymentDao().deleteAll()
            db.wageHistoryDao().deleteAll()
            db.workerDao().deleteAll()
            db.contractorDao().deleteAll()

            if (payload.contractors.isNotEmpty()) db.contractorDao().insertAll(payload.contractors)
            if (payload.workers.isNotEmpty()) db.workerDao().insertAll(payload.workers)
            if (payload.wageHistory.isNotEmpty()) db.wageHistoryDao().insertAll(payload.wageHistory)
            if (payload.attendance.isNotEmpty()) db.attendanceDao().insertAll(payload.attendance)
            if (payload.overtime.isNotEmpty()) db.overtimeDao().insertAll(payload.overtime)
            if (payload.attendanceAuditLog.isNotEmpty()) db.attendanceAuditLogDao().insertAll(payload.attendanceAuditLog)
            if (payload.payments.isNotEmpty()) db.paymentDao().insertAll(payload.payments)
            payload.settings?.let { db.settingsDao().upsert(it.copy(id = 1)) }
        }

        db.backupHistoryDao().insert(
            BackupHistoryEntity(
                fileName = "Restore_${Formatters.todayIso()}.lrbak",
                filePath = "",
                fileSizeBytes = rawJson.toByteArray(Charsets.UTF_8).size.toLong(),
                backupType = sourceType.code,
                recordCount = payload.totalRecordCount(),
                checksumSha256 = envelope.checksumSha256,
                status = "RESTORED",
                notes = notes
            )
        )
        return payload.totalRecordCount()
    }

    /**
     * Runs once per day on app startup when automatic local backup is enabled.
     */
    suspend fun runAutoBackupIfDue() {
        val settings = db.settingsDao().getSettingsSync() ?: return
        if (!settings.autoBackupEnabled) return
        val workersCount = db.workerDao().getAllSync().size
        if (workersCount == 0) return

        val now = System.currentTimeMillis()
        val last = settings.lastAutoBackupAt ?: 0L
        val oneDayMs = 24L * 60L * 60L * 1000L
        if (now - last >= oneDayMs) {
            try {
                createLocalBackup(BackupType.AUTO, "Automatic daily backup")
                db.settingsDao().upsert(settings.copy(lastAutoBackupAt = now, updatedAt = now))
            } catch (_: Exception) {
                // Do not block app launch on auto backup failure
            }
        }
    }
}
