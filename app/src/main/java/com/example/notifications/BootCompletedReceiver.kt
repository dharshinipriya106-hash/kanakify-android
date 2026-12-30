package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.VehicleLedgerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores local vehicle document expiry alarms after device reboot when reminders are enabled.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? VehicleLedgerApp ?: run {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = app.container.repository
                val settings = repo.getSettings()
                if (settings?.remindersEnabledGlobal != false) {
                    val snapshot = repo.exportSnapshot()
                    val vMap = snapshot.vehicles.associateBy { it.id }
                    val scheduler = app.container.reminderScheduler
                    val lang = settings?.language ?: "en"
                    snapshot.documents.filter { it.reminderEnabled }.forEach { doc ->
                        scheduler.rescheduleForDocument(
                            doc,
                            vMap[doc.vehicleId]?.regNumber ?: if (lang == "ta") "வாகனம்" else "Vehicle",
                            languageCode = lang
                        )
                    }
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
