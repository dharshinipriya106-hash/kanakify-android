package com.example.ai

import com.example.data.Customer
import com.example.data.Driver
import com.example.data.Expense
import com.example.data.FinanceCalculator
import com.example.data.MaterialLoad
import com.example.data.PaymentAllocation
import com.example.data.PaymentRecord
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.data.VehicleDocument
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.Money
import java.util.Locale

enum class QaTopic {
    TODAY_TRIPS,
    WEEKLY_EXPENSES,
    RECEIVABLES,
    PAYABLES,
    MONTHLY_PROFIT,
    DUE_DOCUMENTS,
    SUMMARY
}

data class QaAnswer(
    val topic: QaTopic,
    val title: String,
    val body: String,
    val highlights: List<Pair<String, String>> = emptyList()
)

/**
 * 100% deterministic offline business Q&A engine backed directly by exact Room calculations.
 * Zero invented figures; zero network calls.
 */
object LocalBusinessQaEngine {

    fun classifyQuestion(query: String): QaTopic {
        val q = query.lowercase(Locale.ROOT)
        return when {
            containsAny(q, listOf("today", "trip", "booking", "load", "இன்று", "இன்றைய", "பயணம்", "லோடு", "முன்பதிவு")) ->
                QaTopic.TODAY_TRIPS
            containsAny(q, listOf("week", "expense", "diesel", "fuel", "spend", "வாரம்", "வார", "செலவு", "டீசல்", "எரிபொருள்")) ->
                QaTopic.WEEKLY_EXPENSES
            containsAny(q, listOf("receivable", "customer due", "pending from", "collect", "வர வேண்டிய", "வாடிக்கையாளர்", "வரவு நிலுவை", "பாக்கி")) ->
                QaTopic.RECEIVABLES
            containsAny(q, listOf("payable", "supplier due", "owe", "pay supplier", "தர வேண்டிய", "சப்ளையர்", "செலுத்த")) ->
                QaTopic.PAYABLES
            containsAny(q, listOf("profit", "margin", "net", "income", "earning", "revenue", "லாபம்", "நிகர", "வருமானம்")) ->
                QaTopic.MONTHLY_PROFIT
            containsAny(q, listOf("doc", "fc", "insurance", "permit", "puc", "expir", "ஆவணம்", "காலாவதி", "இன்சூரன்ஸ்", "பெர்மிட்")) ->
                QaTopic.DUE_DOCUMENTS
            else -> QaTopic.SUMMARY
        }
    }

    fun answer(
        query: String,
        language: AppLanguage,
        vehicles: List<Vehicle>,
        drivers: List<Driver>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        payments: List<PaymentRecord>,
        allocations: List<PaymentAllocation>,
        expenses: List<Expense>,
        documents: List<VehicleDocument>,
        todayIso: String = DateUtil.todayIso()
    ): QaAnswer = answerTopic(
        topic = classifyQuestion(query),
        language = language,
        vehicles = vehicles,
        drivers = drivers,
        customers = customers,
        suppliers = suppliers,
        travelJobs = travelJobs,
        materialLoads = materialLoads,
        payments = payments,
        allocations = allocations,
        expenses = expenses,
        documents = documents,
        todayIso = todayIso
    )

    fun answerTopic(
        topic: QaTopic,
        language: AppLanguage,
        vehicles: List<Vehicle>,
        drivers: List<Driver>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        payments: List<PaymentRecord>,
        allocations: List<PaymentAllocation>,
        expenses: List<Expense>,
        documents: List<VehicleDocument>,
        todayIso: String = DateUtil.todayIso()
    ): QaAnswer {
        val ta = language == AppLanguage.TAMIL
        val safeToday = if (DateUtil.isValidIso(todayIso)) todayIso else DateUtil.todayIso()
        val weekStart = DateUtil.addDays(safeToday, -6)
        val monthStart = "${safeToday.substring(0, 7)}-01"
        val vMap = vehicles.associateBy { it.id }

        return when (topic) {
            QaTopic.TODAY_TRIPS -> {
                val travels = travelJobs.filter {
                    it.status != JobStatus.CANCELLED.name && it.jobDate <= todayIso && it.endDate >= todayIso
                }
                val loads = materialLoads.filter {
                    it.status != JobStatus.CANCELLED.name && it.loadDate == todayIso
                }
                val total = travels.size + loads.size
                val fareSum = travels.sumOf { it.agreedFarePaise } + loads.sumOf { it.customerInvoicePaise }
                val list = mutableListOf<Pair<String, String>>()
                travels.take(4).forEach { j ->
                    val veh = j.vehicleId?.let { vMap[it]?.regNumber } ?: if (ta) "ஒதுக்கப்படவில்லை" else "Unassigned"
                    list.add("${j.pickupLocation} → ${j.destination} ($veh)" to Money.formatInr(j.agreedFarePaise, compactZeroPaise = true))
                }
                loads.take(4).forEach { l ->
                    val veh = l.vehicleId?.let { vMap[it]?.regNumber } ?: if (ta) "ஒதுக்கப்படவில்லை" else "Unassigned"
                    list.add("${l.materialName} → ${l.destinationSite} ($veh)" to Money.formatInr(l.customerInvoicePaise, compactZeroPaise = true))
                }
                val body = if (total == 0) {
                    if (ta) "இன்று (${DateUtil.shortDate(todayIso)}) பயணம் அல்லது லோடு பதிவு எதுவும் இல்லை."
                    else "No trips or material loads are scheduled for today (${DateUtil.shortDate(todayIso)})."
                } else {
                    if (ta) "இன்று ${travels.size} பயணங்கள் மற்றும் ${loads.size} லோடுகள் உள்ளன. மொத்த மதிப்பு ${Money.formatInr(fareSum, compactZeroPaise = true)}."
                    else "Today has ${travels.size} travel booking(s) and ${loads.size} material load(s), totaling ${Money.formatInr(fareSum, compactZeroPaise = true)}."
                }
                QaAnswer(topic, if (ta) "இன்றைய பயணங்கள்" else "Today's Trips & Loads", body, list)
            }

            QaTopic.WEEKLY_EXPENSES -> {
                val weekExp = expenses.filter { it.expenseDate in weekStart..todayIso }
                val totalPaise = weekExp.sumOf { it.amountPaise }
                val byCat = weekExp.groupBy { it.category }
                    .mapValues { (_, items) -> items.sumOf { it.amountPaise } }
                    .entries.sortedByDescending { it.value }
                    .map { (cat, sum) -> cat to Money.formatInr(sum, compactZeroPaise = true) }
                val body = if (weekExp.isEmpty()) {
                    if (ta) "கடந்த 7 நாட்களில் செலவுப் பதிவு எதுவும் இல்லை."
                    else "No expenses recorded in the last 7 days ($weekStart to $todayIso)."
                } else {
                    if (ta) "கடந்த 7 நாட்களில் ${weekExp.size} செலவுகள் பதிவு செய்யப்பட்டுள்ளன. மொத்த செலவு ${Money.formatInr(totalPaise, compactZeroPaise = true)}."
                    else "Total expenses for the last 7 days (${DateUtil.shortDate(weekStart)} – ${DateUtil.shortDate(todayIso)}) are ${Money.formatInr(totalPaise, compactZeroPaise = true)} across ${weekExp.size} entry(s)."
                }
                QaAnswer(topic, if (ta) "கடந்த 7 நாள் செலவு" else "Last 7 Days Expenses", body, byCat)
            }

            QaTopic.RECEIVABLES -> {
                val report = FinanceCalculator.generatePeriodReport(
                    monthStart, todayIso, vehicles, drivers, customers, suppliers,
                    travelJobs, materialLoads, payments, allocations, expenses
                )
                val dueList = customers.mapNotNull { c ->
                    val net = FinanceCalculator.computePartySummary(
                        com.example.domain.PartyType.CUSTOMER, c.id,
                        travelJobs, materialLoads, payments, allocations, todayIso
                    ).netBalancePaise
                    if (net > 0L) c.name to net else null
                }.sortedByDescending { it.second }.take(5).map { it.first to Money.formatInr(it.second, compactZeroPaise = true) }
                val total = report.totalCustomerReceivableAsOfEndPaise
                val body = if (total == 0L) {
                    if (ta) "வாடிக்கையாளர்களிடம் இருந்து வர வேண்டிய நிலுவை ஏதுமில்லை."
                    else "No customer receivables are pending right now."
                } else {
                    if (ta) "வாடிக்கையாளர்களிடம் இருந்து வர வேண்டிய மொத்த நிலுவை ${Money.formatInr(total, compactZeroPaise = true)}."
                    else "Total customer receivables pending right now: ${Money.formatInr(total, compactZeroPaise = true)}."
                }
                QaAnswer(topic, if (ta) "வர வேண்டிய தொகை" else "Customer Receivables", body, dueList)
            }

            QaTopic.PAYABLES -> {
                val report = FinanceCalculator.generatePeriodReport(
                    monthStart, todayIso, vehicles, drivers, customers, suppliers,
                    travelJobs, materialLoads, payments, allocations, expenses
                )
                val dueList = suppliers.mapNotNull { s ->
                    val net = FinanceCalculator.computePartySummary(
                        com.example.domain.PartyType.SUPPLIER, s.id,
                        travelJobs, materialLoads, payments, allocations, todayIso
                    ).netBalancePaise
                    if (net > 0L) s.name to net else null
                }.sortedByDescending { it.second }.take(5).map { it.first to Money.formatInr(it.second, compactZeroPaise = true) }
                val total = report.totalSupplierPayableAsOfEndPaise
                val body = if (total == 0L) {
                    if (ta) "சப்ளையர்களுக்கு தர வேண்டிய நிலுவை ஏதுமில்லை."
                    else "No supplier payables are pending right now."
                } else {
                    if (ta) "சப்ளையர்களுக்கு தர வேண்டிய மொத்த நிலுவை ${Money.formatInr(total, compactZeroPaise = true)}."
                    else "Total supplier payables pending right now: ${Money.formatInr(total, compactZeroPaise = true)}."
                }
                QaAnswer(topic, if (ta) "தர வேண்டிய தொகை" else "Supplier Payables", body, dueList)
            }

            QaTopic.MONTHLY_PROFIT -> {
                val report = FinanceCalculator.generatePeriodReport(
                    monthStart, todayIso, vehicles, drivers, customers, suppliers,
                    travelJobs, materialLoads, payments, allocations, expenses
                )
                val highlights = listOf(
                    (if (ta) "வருமானம்" else "Earned Revenue") to Money.formatInr(report.totalEarnedRevenuePaise, compactZeroPaise = true),
                    (if (ta) "பொருள் கொள்முதல்" else "Material Cost") to Money.formatInr(report.materialPurchaseCostPaise, compactZeroPaise = true),
                    (if (ta) "செலவுகள்" else "Booked Expenses") to Money.formatInr(report.bookedExpensesPaise, compactZeroPaise = true),
                    (if (ta) "நிகர லாபம்" else "Operating Profit") to Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true)
                )
                val body = if (ta) {
                    "இந்த மாத (${DateUtil.shortDate(monthStart)} முதல்) செயல்பாட்டு லாபம் ${Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true)}. பணப் புழக்கம் ${Money.formatInr(report.netCashMovementPaise, compactZeroPaise = true)}."
                } else {
                    "Operating profit this month (${DateUtil.shortDate(monthStart)} – ${DateUtil.shortDate(todayIso)}) is ${Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true)}, with net cash movement of ${Money.formatInr(report.netCashMovementPaise, compactZeroPaise = true)}."
                }
                QaAnswer(topic, if (ta) "இந்த மாத லாபம்" else "This Month Profit", body, highlights)
            }

            QaTopic.DUE_DOCUMENTS -> {
                val due = documents
                    .map { doc -> doc to FinanceCalculator.docDaysRemaining(doc.expiryDate, todayIso) }
                    .filter { (_, days) -> days <= 30 }
                    .sortedBy { (_, days) -> days }
                val highlights = due.take(6).map { (doc, days) ->
                    val reg = vMap[doc.vehicleId]?.regNumber ?: if (ta) "வாகனம்" else "Vehicle"
                    val label = if (days < 0) {
                        if (ta) "${-days} நாள் காலாவதி" else "Expired ${-days}d ago"
                    } else if (days == 0) {
                        if (ta) "இன்று" else "Today"
                    } else {
                        if (ta) "$days நாட்களில்" else "In ${days}d"
                    }
                    "$reg · ${doc.docType}" to label
                }
                val body = if (due.isEmpty()) {
                    if (ta) "அடுத்த 30 நாட்களில் காலாவதியாகும் ஆவணங்கள் ஏதுமில்லை."
                    else "No vehicle documents expire within the next 30 days."
                } else {
                    val overdue = due.count { it.second < 0 }
                    if (ta) "30 நாட்களில் ${due.size} ஆவணங்கள் காலாவதியாகின்றன (ஏற்கனவே காலாவதி: $overdue)."
                    else "${due.size} vehicle document(s) are due within 30 days ($overdue already expired)."
                }
                QaAnswer(topic, if (ta) "காலாவதி ஆவணங்கள்" else "Due Documents", body, highlights)
            }

            QaTopic.SUMMARY -> {
                val report = FinanceCalculator.generatePeriodReport(
                    monthStart, todayIso, vehicles, drivers, customers, suppliers,
                    travelJobs, materialLoads, payments, allocations, expenses
                )
                val todayTrips = travelJobs.count {
                    it.status != JobStatus.CANCELLED.name && it.jobDate <= todayIso && it.endDate >= todayIso
                } + materialLoads.count {
                    it.status != JobStatus.CANCELLED.name && it.loadDate == todayIso
                }
                val dueDocs = documents.count { FinanceCalculator.docDaysRemaining(it.expiryDate, todayIso) <= 30 }
                val highlights = listOf(
                    (if (ta) "இன்றைய வேலைகள்" else "Today's Jobs") to "$todayTrips",
                    (if (ta) "மாத லாபம்" else "Month Profit") to Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true),
                    (if (ta) "வர வேண்டியது" else "Receivables") to Money.formatInr(report.totalCustomerReceivableAsOfEndPaise, compactZeroPaise = true),
                    (if (ta) "தர வேண்டியது" else "Payables") to Money.formatInr(report.totalSupplierPayableAsOfEndPaise, compactZeroPaise = true),
                    (if (ta) "காலாவதி ஆவணம்" else "Due Docs (30d)") to "$dueDocs"
                )
                val body = if (ta) {
                    "விரைவுச் சுருக்கம்: இன்று $todayTrips வேலைகள், மாத லாபம் ${Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true)}, வர வேண்டியது ${Money.formatInr(report.totalCustomerReceivableAsOfEndPaise, compactZeroPaise = true)}, தர வேண்டியது ${Money.formatInr(report.totalSupplierPayableAsOfEndPaise, compactZeroPaise = true)}."
                } else {
                    "Snapshot: $todayTrips job(s) today, month profit ${Money.formatInr(report.operatingProfitPaise, compactZeroPaise = true)}, receivables ${Money.formatInr(report.totalCustomerReceivableAsOfEndPaise, compactZeroPaise = true)}, payables ${Money.formatInr(report.totalSupplierPayableAsOfEndPaise, compactZeroPaise = true)}."
                }
                QaAnswer(topic, if (ta) "வணிகச் சுருக்கம்" else "Business Summary", body, highlights)
            }
        }
    }

    private fun containsAny(lower: String, words: List<String>): Boolean =
        words.any { lower.contains(it.lowercase(Locale.ROOT)) }
}
