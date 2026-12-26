package com.madni.labourrecord.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContractorDao {
    @Query("SELECT * FROM contractors ORDER BY id ASC LIMIT 1")
    fun observePrimary(): Flow<ContractorEntity?>

    @Query("SELECT * FROM contractors ORDER BY id ASC LIMIT 1")
    suspend fun getPrimary(): ContractorEntity?

    @Query("SELECT * FROM contractors ORDER BY id ASC")
    suspend fun getAllSync(): List<ContractorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ContractorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ContractorEntity>)

    @Query("DELETE FROM contractors")
    suspend fun deleteAll()
}

@Dao
interface WorkerDao {
    @Query("SELECT * FROM workers ORDER BY isActive DESC, fullName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE isActive = 1 ORDER BY fullName COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE isActive = 0 ORDER BY fullName COLLATE NOCASE ASC")
    fun observeArchived(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE id = :id")
    fun observeById(id: Long): Flow<WorkerEntity?>

    @Query("SELECT * FROM workers WHERE id = :id")
    suspend fun getById(id: Long): WorkerEntity?

    @Query("SELECT * FROM workers ORDER BY id ASC")
    suspend fun getAllSync(): List<WorkerEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(worker: WorkerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(workers: List<WorkerEntity>)

    @Update
    suspend fun update(worker: WorkerEntity)

    @Query("UPDATE workers SET isActive = :active, leavingDate = :leavingDate, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setActiveStatus(id: Long, active: Boolean, leavingDate: String?, updatedAt: Long)

    @Query("DELETE FROM workers")
    suspend fun deleteAll()
}

@Dao
interface WageHistoryDao {
    @Query("SELECT * FROM wage_history WHERE workerId = :workerId ORDER BY changedAt DESC")
    fun observeForWorker(workerId: Long): Flow<List<WageHistoryEntity>>

    @Query("SELECT * FROM wage_history ORDER BY id ASC")
    suspend fun getAllSync(): List<WageHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: WageHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WageHistoryEntity>)

    @Query("DELETE FROM wage_history")
    suspend fun deleteAll()
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY date DESC, workerId ASC")
    fun observeAll(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE date = :date ORDER BY workerId ASC")
    fun observeByDate(date: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE workerId = :workerId ORDER BY date DESC")
    fun observeForWorker(workerId: Long): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC, workerId ASC")
    fun observeInRange(startDate: String, endDate: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE workerId = :workerId AND date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getForWorkerInRangeSync(workerId: Long, startDate: String, endDate: String): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE workerId = :workerId AND date = :date LIMIT 1")
    suspend fun getByWorkerAndDate(workerId: Long, date: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE id = :id")
    suspend fun getById(id: Long): AttendanceEntity?

    @Query("SELECT * FROM attendance ORDER BY id ASC")
    suspend fun getAllSync(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<AttendanceEntity>)

    @Update
    suspend fun update(entity: AttendanceEntity)

    @Query("DELETE FROM attendance")
    suspend fun deleteAll()
}

@Dao
interface OvertimeDao {
    @Query("SELECT * FROM overtime WHERE attendanceId = :attendanceId LIMIT 1")
    suspend fun getByAttendanceId(attendanceId: Long): OvertimeEntity?

    @Query("SELECT * FROM overtime WHERE workerId = :workerId ORDER BY date DESC")
    fun observeForWorker(workerId: Long): Flow<List<OvertimeEntity>>

    @Query("SELECT * FROM overtime ORDER BY id ASC")
    suspend fun getAllSync(): List<OvertimeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OvertimeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<OvertimeEntity>)

    @Query("DELETE FROM overtime WHERE attendanceId = :attendanceId")
    suspend fun deleteByAttendanceId(attendanceId: Long)

    @Query("DELETE FROM overtime")
    suspend fun deleteAll()
}

@Dao
interface AttendanceAuditLogDao {
    @Query("SELECT * FROM attendance_audit_log WHERE workerId = :workerId ORDER BY editedAt DESC")
    fun observeForWorker(workerId: Long): Flow<List<AttendanceAuditLogEntity>>

    @Query("SELECT * FROM attendance_audit_log WHERE attendanceId = :attendanceId ORDER BY editedAt DESC")
    fun observeForAttendance(attendanceId: Long): Flow<List<AttendanceAuditLogEntity>>

    @Query("SELECT * FROM attendance_audit_log ORDER BY id ASC")
    suspend fun getAllSync(): List<AttendanceAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AttendanceAuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<AttendanceAuditLogEntity>)

    @Query("DELETE FROM attendance_audit_log")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paymentDate DESC, createdAt DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE workerId = :workerId ORDER BY paymentDate DESC, createdAt DESC")
    fun observeForWorker(workerId: Long): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE paymentDate BETWEEN :startDate AND :endDate ORDER BY paymentDate DESC, createdAt DESC")
    fun observeInRange(startDate: String, endDate: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE workerId = :workerId AND paymentDate BETWEEN :startDate AND :endDate ORDER BY paymentDate ASC, createdAt ASC")
    suspend fun getForWorkerInRangeSync(workerId: Long, startDate: String, endDate: String): List<PaymentEntity>

    @Query("SELECT COUNT(*) FROM payments WHERE workerId = :workerId AND paymentDate = :date AND amountPaisa = :amountPaisa")
    suspend fun countPotentialDuplicates(workerId: Long, date: String, amountPaisa: Long): Int

    @Query("SELECT * FROM payments ORDER BY id ASC")
    suspend fun getAllSync(): List<PaymentEntity>

    @Query("SELECT COUNT(*) FROM payments")
    suspend fun getCountSync(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun getSettingsSync(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SettingsEntity)

    @Query("DELETE FROM settings")
    suspend fun deleteAll()
}

@Dao
interface BackupHistoryDao {
    @Query("SELECT * FROM backup_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BackupHistoryEntity>>

    @Query("SELECT * FROM backup_history ORDER BY id ASC")
    suspend fun getAllSync(): List<BackupHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: BackupHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<BackupHistoryEntity>)

    @Query("DELETE FROM backup_history WHERE id = :id")
    suspend fun deleteById(id: Long)
}
