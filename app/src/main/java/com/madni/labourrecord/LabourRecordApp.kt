package com.madni.labourrecord

import android.app.Application
import com.madni.labourrecord.data.local.AppDatabase
import com.madni.labourrecord.data.repository.LabourRepository
import com.madni.labourrecord.domain.backup.BackupManager

class LabourRecordApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var repository: LabourRepository
        private set

    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = LabourRepository(database)
        backupManager = BackupManager(this, database)
    }
}
