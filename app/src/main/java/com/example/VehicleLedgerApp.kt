package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.LedgerRepository
import com.example.data.ReceiptStorageHelper
import com.example.notifications.DocumentReminderReceiver
import com.example.notifications.DocumentReminderScheduler

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.create(application) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val receiptStorage: ReceiptStorageHelper by lazy { ReceiptStorageHelper(application) }
    val reminderScheduler: DocumentReminderScheduler by lazy { DocumentReminderScheduler(application) }
}

class VehicleLedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        DocumentReminderReceiver.ensureChannel(this)
    }
}
