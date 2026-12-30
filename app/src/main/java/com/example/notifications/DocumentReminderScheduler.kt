package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.VehicleDocument
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.DocType
import com.example.ui.i18n.LocaleHelper
import java.util.Calendar

class DocumentReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun rescheduleForDocument(
        doc: VehicleDocument,
        vehicleLabel: String,
        languageCode: String = AppLanguage.ENGLISH.code
    ) {
        cancelForDocument(doc.id)
        if (!doc.reminderEnabled) return
        val lang = AppLanguage.entries.firstOrNull { it.code == languageCode } ?: AppLanguage.ENGLISH
        val locCtx = LocaleHelper.localizedContext(context, lang)
        val docLabel = if (doc.docType == DocType.CUSTOM.name && doc.customTypeName.isNotBlank()) {
            doc.customTypeName
        } else {
            val dt = DocType.entries.firstOrNull { it.name == doc.docType }
            if (lang == AppLanguage.TAMIL) (dt?.labelTa ?: doc.displayTypeName()) else (dt?.labelEn ?: doc.displayTypeName())
        }

        val daysList = doc.reminderDaysCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
        val now = System.currentTimeMillis()
        daysList.forEach { daysBefore ->
            val targetIso = DateUtil.addDays(doc.expiryDate, -daysBefore)
            val cal = DateUtil.parseIsoToCalendar(targetIso) ?: return@forEach
            cal.set(Calendar.HOUR_OF_DAY, 9)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            if (cal.timeInMillis <= now) return@forEach

            val reqCode = requestCode(doc.id, daysBefore)
            val title = locCtx.getString(R.string.notif_doc_title_format, vehicleLabel, docLabel)
            val body = if (daysBefore == 0) {
                locCtx.getString(R.string.notif_doc_expires_today, DateUtil.displayDate(doc.expiryDate))
            } else {
                locCtx.getString(R.string.notif_doc_expires_days, daysBefore, DateUtil.displayDate(doc.expiryDate))
            }
            val intent = Intent(context, DocumentReminderReceiver::class.java).apply {
                putExtra(DocumentReminderReceiver.EXTRA_TITLE, title)
                putExtra(DocumentReminderReceiver.EXTRA_BODY, body)
                putExtra(DocumentReminderReceiver.EXTRA_NOTIF_ID, reqCode)
                putExtra(DocumentReminderReceiver.EXTRA_LANG_CODE, lang.code)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } catch (_: SecurityException) {
            }
        }
    }

    fun cancelForDocument(docId: Long) {
        listOf(30, 15, 7, 0).forEach { daysBefore ->
            val reqCode = requestCode(docId, daysBefore)
            val intent = Intent(context, DocumentReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun requestCode(docId: Long, daysBefore: Int): Int {
        return ((docId * 100L) + daysBefore).toInt()
    }
}
