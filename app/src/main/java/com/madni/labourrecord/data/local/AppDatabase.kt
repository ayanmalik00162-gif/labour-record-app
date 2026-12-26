package com.madni.labourrecord.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ContractorEntity::class,
        WorkerEntity::class,
        WageHistoryEntity::class,
        AttendanceEntity::class,
        OvertimeEntity::class,
        AttendanceAuditLogEntity::class,
        PaymentEntity::class,
        SettingsEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun contractorDao(): ContractorDao
    abstract fun workerDao(): WorkerDao
    abstract fun wageHistoryDao(): WageHistoryDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun overtimeDao(): OvertimeDao
    abstract fun attendanceAuditLogDao(): AttendanceAuditLogDao
    abstract fun paymentDao(): PaymentDao
    abstract fun settingsDao(): SettingsDao
    abstract fun backupHistoryDao(): BackupHistoryDao

    companion object {
        const val DATABASE_NAME = "labour_record.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed default singleton settings & contractor profile
                            CoroutineScope(Dispatchers.IO).launch {
                                val appDb = getInstance(context.applicationContext)
                                if (appDb.settingsDao().getSettingsSync() == null) {
                                    appDb.settingsDao().upsert(SettingsEntity())
                                }
                                if (appDb.contractorDao().getPrimary() == null) {
                                    appDb.contractorDao().upsert(ContractorEntity())
                                }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
