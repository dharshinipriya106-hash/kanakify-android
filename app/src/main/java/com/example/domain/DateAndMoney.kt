package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Exact integer paise arithmetic (1 INR = 100 paise).
 * All money stored and aggregated as Long paise to prevent floating-point drift.
 */
object Money {
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatInput(paise: Long): String {
        if (paise == 0L) return ""
        val bd = BigDecimal(paise).divide(BigDecimal(100), 2, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun formatInr(paise: Long, showSign: Boolean = false, compactZeroPaise: Boolean = true): String {
        val negative = paise < 0L
        val absPaise = if (negative) -paise else paise
        val rupees = absPaise / 100L
        val remPaise = absPaise % 100L
        val groupedRupees = formatIndianGrouping(rupees)
        val amount = if (compactZeroPaise && remPaise == 0L) {
            groupedRupees
        } else {
            "$groupedRupees.${remPaise.toString().padStart(2, '0')}"
        }
        return when {
            negative -> "-₹$amount"
            showSign && paise > 0L -> "+₹$amount"
            else -> "₹$amount"
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.substring(s.length - 3)
        val rest = s.substring(0, s.length - 3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().append(',').append(lastThree).toString()
    }
}

/**
 * Exact quantity arithmetic in milli-units (1.000 = 1000L).
 */
object Qty {
    fun parseToMilli(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun format(milli: Long): String {
        return BigDecimal(milli)
            .divide(BigDecimal(1000), 3, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    /** Multiplies quantity (milli) by unit rate (paise), rounded half-up to nearest paise. */
    fun multiplyCostPaise(quantityMilli: Long, unitRatePaise: Long): Long {
        val q = BigDecimal(quantityMilli)
        val r = BigDecimal(unitRatePaise)
        return q.multiply(r).divide(BigDecimal(1000), 0, RoundingMode.HALF_UP).longValueExact()
    }
}

object PhoneUtil {
    fun normalize(input: String): String = input.filter { it.isDigit() || it == '+' }.trim()

    fun isValidIndianPhone(input: String): Boolean {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return true // optional where allowed
        val stripped = when {
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            else -> digits
        }
        return stripped.length == 10 && stripped[0] in '6'..'9'
    }

    fun formatDisplay(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
            digits.length == 12 && digits.startsWith("91") ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            else -> input
        }
    }
}

/**
 * Safe ISO yyyy-MM-dd date utility using Calendar (API 24+ compatible without desugaring).
 */
object DateUtil {
    private val isoPattern = "yyyy-MM-dd"
    private val displayPattern = "dd MMM yyyy"
    private val shortPattern = "dd MMM"
    private val monthYearPattern = "MMMM yyyy"
    private val dayOfWeekPattern = "EEE"

    private fun isoFormat() = SimpleDateFormat(isoPattern, Locale.US).apply { isLenient = false }

    fun todayIso(): String = formatCalendar(Calendar.getInstance())

    fun formatCalendar(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(Locale.US, y, m, d)
    }

    fun parseIsoToCalendar(iso: String): Calendar? {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31 || y !in 1970..2100) return null
        return Calendar.getInstance().apply {
            clear()
            isLenient = false
            set(y, m - 1, d, 0, 0, 0)
            try {
                timeInMillis
            } catch (_: Exception) {
                return null
            }
        }
    }

    fun isValidIso(iso: String): Boolean = parseIsoToCalendar(iso) != null

    fun addDays(iso: String, days: Int): String {
        val cal = parseIsoToCalendar(iso) ?: return iso
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatCalendar(cal)
    }

    fun daysBetween(startIso: String, endIso: String): Int {
        val s = parseIsoToCalendar(startIso) ?: return 0
        val e = parseIsoToCalendar(endIso) ?: return 0
        val diffMillis = e.timeInMillis - s.timeInMillis
        // Add half day to prevent DST edge truncation
        return ((diffMillis + (if (diffMillis >= 0) 43_200_000L else -43_200_000L)) / 86_400_000L).toInt()
    }

    fun displayDate(iso: String): String {
        val cal = parseIsoToCalendar(iso) ?: return iso
        return SimpleDateFormat(displayPattern, Locale.ENGLISH).format(cal.time)
    }

    fun shortDate(iso: String): String {
        val cal = parseIsoToCalendar(iso) ?: return iso
        return SimpleDateFormat(shortPattern, Locale.ENGLISH).format(cal.time)
    }

    fun dayOfWeekShort(iso: String): String {
        val cal = parseIsoToCalendar(iso) ?: return ""
        return SimpleDateFormat(dayOfWeekPattern, Locale.ENGLISH).format(cal.time)
    }

    fun monthYearLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1)
        }
        return SimpleDateFormat(monthYearPattern, Locale.ENGLISH).format(cal.time)
    }

    /** Returns Pair(weekStartIso, weekEndIso) containing referenceIso. */
    fun weekRange(referenceIso: String, weekStartsMonday: Boolean = true): Pair<String, String> {
        val cal = parseIsoToCalendar(referenceIso) ?: Calendar.getInstance()
        val targetStart = if (weekStartsMonday) Calendar.MONDAY else Calendar.SUNDAY
        while (cal.get(Calendar.DAY_OF_WEEK) != targetStart) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        val startIso = formatCalendar(cal)
        cal.add(Calendar.DAY_OF_MONTH, 6)
        val endIso = formatCalendar(cal)
        return startIso to endIso
    }

    fun monthRange(year: Int, monthZeroBased: Int): Pair<String, String> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1)
        }
        val start = formatCalendar(cal)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val end = formatCalendar(cal)
        return start to end
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun parseTimeMinutes(hhMm: String?): Int? {
        if (hhMm.isNullOrBlank()) return null
        val parts = hhMm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatTimestamp(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(millis))
    }

    fun fromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return formatCalendar(cal)
    }

    fun toUtcMillis(iso: String): Long {
        return parseIsoToCalendar(iso)?.timeInMillis ?: System.currentTimeMillis()
    }
}
