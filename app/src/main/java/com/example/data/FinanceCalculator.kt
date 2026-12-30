package com.example.data

import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.PartyType

/**
 * Overlap warning returned when a vehicle or driver is double-booked.
 */
data class BookingConflict(
    val isVehicleConflict: Boolean,
    val isDriverConflict: Boolean,
    val jobType: JobType,
    val jobId: Long,
    val dateRange: String,
    val summary: String
)

/**
 * Single invoice item for running party ledger & FIFO settlement allocation.
 */
data class PartyInvoiceItem(
    val jobType: JobType,
    val jobId: Long,
    val date: String,
    val description: String,
    val status: JobStatus,
    val invoicePaise: Long,
    val allocatedPaise: Long
) {
    val outstandingPaise: Long
        get() = (invoicePaise - allocatedPaise).coerceAtLeast(0L)
}

data class PartyBalanceSummary(
    val partyType: PartyType,
    val partyId: Long,
    val totalInvoicedPaise: Long, // completed jobs/loads only
    val totalPaidPaise: Long,     // all payments recorded up to cutoff
    val unallocatedCreditPaise: Long, // sum of payments minus sum of allocations
    val netBalancePaise: Long     // positive = due/payable, negative = net credit
) {
    val duePaise: Long get() = netBalancePaise.coerceAtLeast(0L)
    val creditPaise: Long get() = (-netBalancePaise).coerceAtLeast(0L)
}

data class TripSheetRow(
    val date: String,
    val jobType: JobType,
    val jobId: Long,
    val vehicleId: Long?,
    val vehicleLabel: String,
    val driverLabel: String,
    val routeOrMaterial: String,
    val customerLabel: String,
    val status: JobStatus,
    val revenuePaise: Long,
    val purchaseCostPaise: Long,
    val allocatedCollectedPaise: Long
)

data class VehicleReportSummary(
    val vehicleId: Long,
    val vehicleLabel: String,
    val tripCount: Int,
    val earnedRevenuePaise: Long,
    val purchaseCostPaise: Long,
    val directExpensesPaise: Long,
    val operatingContributionPaise: Long
)

data class PeriodFinancialReport(
    val startDate: String,
    val endDate: String,
    // Accrual basis (Completed jobs/loads dated in range)
    val completedTravelRevenuePaise: Long,
    val completedMaterialRevenuePaise: Long,
    val totalEarnedRevenuePaise: Long,
    val materialPurchaseCostPaise: Long,
    val bookedExpensesPaise: Long,
    val operatingProfitPaise: Long,
    // Cash flow basis (Actual money movement dated in range)
    val cashCollectedFromCustomersPaise: Long,
    val cashPaidToSuppliersPaise: Long,
    val expensesPaidPaise: Long,
    val netCashMovementPaise: Long,
    // Point-in-time Balances as of endDate
    val totalCustomerReceivableAsOfEndPaise: Long,
    val totalCustomerAdvanceCreditAsOfEndPaise: Long,
    val totalSupplierPayableAsOfEndPaise: Long,
    val totalSupplierAdvanceCreditAsOfEndPaise: Long,
    // Breakdowns
    val fuelExpensePaise: Long,
    val driverExpensePaise: Long,
    val maintenanceExpensePaise: Long,
    val otherExpensePaise: Long,
    val expenseByCategory: Map<String, Long>,
    val vehicleSummaries: List<VehicleReportSummary>,
    val tripSheetRows: List<TripSheetRow>,
    val customerBalances: Map<Long, PartyBalanceSummary>,
    val supplierBalances: Map<Long, PartyBalanceSummary>,
    val weeklyCustomerSettlementsPaise: Long,
    val weeklySupplierSettlementsPaise: Long
)

object FinanceCalculator {

    /**
     * Checks date/time overlap between two bookings.
     * Cancelled bookings never conflict. If times are omitted on either booking, entire day overlaps.
     */
    fun intervalsOverlap(
        startDateA: String,
        endDateA: String,
        startTimeA: String?,
        endTimeA: String?,
        startDateB: String,
        endDateB: String,
        startTimeB: String?,
        endTimeB: String?
    ): Boolean {
        val normEndA = if (endDateA < startDateA) startDateA else endDateA
        val normEndB = if (endDateB < startDateB) startDateB else endDateB
        // Disjoint date ranges
        if (normEndA < startDateB || normEndB < startDateA) return false
        // If multi-day or not strictly same single day, they overlap
        val sameSingleDay = startDateA == normEndA && startDateB == normEndB && startDateA == startDateB
        if (!sameSingleDay) return true
        val sA = DateUtil.parseTimeMinutes(startTimeA)
        val eA = DateUtil.parseTimeMinutes(endTimeA)
        val sB = DateUtil.parseTimeMinutes(startTimeB)
        val eB = DateUtil.parseTimeMinutes(endTimeB)
        if (sA == null || eA == null || sB == null || eB == null) return true
        val realEndA = if (eA <= sA) sA + 60 else eA
        val realEndB = if (eB <= sB) sB + 60 else eB
        return sA < realEndB && sB < realEndA
    }

    fun findConflicts(
        vehicleId: Long?,
        driverId: Long?,
        startDate: String,
        endDate: String,
        startTime: String?,
        endTime: String?,
        excludeJobType: JobType? = null,
        excludeJobId: Long? = null,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>
    ): List<BookingConflict> {
        if (vehicleId == null && driverId == null) return emptyList()
        val conflicts = mutableListOf<BookingConflict>()

        travelJobs.forEach { job ->
            if (job.status == JobStatus.CANCELLED.name) return@forEach
            if (excludeJobType == JobType.TRAVEL && excludeJobId == job.id) return@forEach
            val vHit = vehicleId != null && job.vehicleId == vehicleId
            val dHit = driverId != null && job.driverId == driverId
            if ((vHit || dHit) && intervalsOverlap(
                    startDate, endDate, startTime, endTime,
                    job.jobDate, job.endDate, job.startTime, job.endTime
                )
            ) {
                conflicts.add(
                    BookingConflict(
                        isVehicleConflict = vHit,
                        isDriverConflict = dHit,
                        jobType = JobType.TRAVEL,
                        jobId = job.id,
                        dateRange = if (job.jobDate == job.endDate) job.jobDate else "${job.jobDate}..${job.endDate}",
                        summary = "${job.pickupLocation} → ${job.destination} (${job.customerNameSnapshot})"
                    )
                )
            }
        }

        materialLoads.forEach { load ->
            if (load.status == JobStatus.CANCELLED.name) return@forEach
            if (excludeJobType == JobType.MATERIAL && excludeJobId == load.id) return@forEach
            val vHit = vehicleId != null && load.vehicleId == vehicleId
            val dHit = driverId != null && load.driverId == driverId
            if ((vHit || dHit) && intervalsOverlap(
                    startDate, endDate, startTime, endTime,
                    load.loadDate, load.loadDate, load.startTime, load.endTime
                )
            ) {
                conflicts.add(
                    BookingConflict(
                        isVehicleConflict = vHit,
                        isDriverConflict = dHit,
                        jobType = JobType.MATERIAL,
                        jobId = load.id,
                        dateRange = load.loadDate,
                        summary = "${load.materialName} → ${load.destinationSite}"
                    )
                )
            }
        }

        return conflicts
    }

    /**
     * Computes FIFO allocation plan for oldest outstanding COMPLETED invoices first.
     * Any remainder stays unallocated (preserved as party credit).
     */
    fun planFifoAllocations(
        amountPaise: Long,
        invoices: List<PartyInvoiceItem>
    ): Pair<List<Pair<PartyInvoiceItem, Long>>, Long> {
        if (amountPaise <= 0L) return emptyList<Pair<PartyInvoiceItem, Long>>() to 0L
        var remaining = amountPaise
        val planned = mutableListOf<Pair<PartyInvoiceItem, Long>>()
        val ordered = invoices
            .filter { it.status == JobStatus.COMPLETED && it.outstandingPaise > 0L }
            .sortedWith(compareBy<PartyInvoiceItem> { it.date }.thenBy { it.jobId })
        for (inv in ordered) {
            if (remaining <= 0L) break
            val take = minOf(remaining, inv.outstandingPaise)
            if (take > 0L) {
                planned.add(inv to take)
                remaining -= take
            }
        }
        return planned to remaining
    }

    fun buildCustomerInvoices(
        customerId: Long,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        allocations: List<PaymentAllocation>,
        payments: List<PaymentRecord>,
        asOfDate: String? = null
    ): List<PartyInvoiceItem> {
        val validPaymentIds = if (asOfDate != null) {
            payments.filter { it.partyType == PartyType.CUSTOMER.name && it.paymentDate <= asOfDate }.map { it.id }.toSet()
        } else {
            payments.filter { it.partyType == PartyType.CUSTOMER.name }.map { it.id }.toSet()
        }
        val allocByJob = allocations
            .filter { it.paymentId in validPaymentIds }
            .groupBy { it.jobType to it.jobId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val items = mutableListOf<PartyInvoiceItem>()
        travelJobs
            .filter { it.customerId == customerId && it.status != JobStatus.CANCELLED.name }
            .filter { asOfDate == null || it.jobDate <= asOfDate }
            .forEach { job ->
                val alloc = allocByJob[JobType.TRAVEL.name to job.id] ?: 0L
                items.add(
                    PartyInvoiceItem(
                        jobType = JobType.TRAVEL,
                        jobId = job.id,
                        date = job.jobDate,
                        description = "Travel: ${job.pickupLocation} → ${job.destination}",
                        status = job.status.toJobStatus(),
                        invoicePaise = job.agreedFarePaise,
                        allocatedPaise = alloc
                    )
                )
            }
        materialLoads
            .filter { it.customerId == customerId && it.status != JobStatus.CANCELLED.name }
            .filter { asOfDate == null || it.loadDate <= asOfDate }
            .forEach { load ->
                val alloc = allocByJob[JobType.MATERIAL.name to load.id] ?: 0L
                items.add(
                    PartyInvoiceItem(
                        jobType = JobType.MATERIAL,
                        jobId = load.id,
                        date = load.loadDate,
                        description = "Material: ${load.materialName} → ${load.destinationSite}",
                        status = load.status.toJobStatus(),
                        invoicePaise = load.customerInvoicePaise,
                        allocatedPaise = alloc
                    )
                )
            }
        return items.sortedWith(compareByDescending<PartyInvoiceItem> { it.date }.thenByDescending { it.jobId })
    }

    fun buildSupplierInvoices(
        supplierId: Long,
        materialLoads: List<MaterialLoad>,
        allocations: List<PaymentAllocation>,
        payments: List<PaymentRecord>,
        asOfDate: String? = null
    ): List<PartyInvoiceItem> {
        val validPaymentIds = if (asOfDate != null) {
            payments.filter { it.partyType == PartyType.SUPPLIER.name && it.paymentDate <= asOfDate }.map { it.id }.toSet()
        } else {
            payments.filter { it.partyType == PartyType.SUPPLIER.name }.map { it.id }.toSet()
        }
        val allocByJob = allocations
            .filter { it.paymentId in validPaymentIds }
            .groupBy { it.jobType to it.jobId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        return materialLoads
            .filter { it.supplierId == supplierId && it.status != JobStatus.CANCELLED.name }
            .filter { asOfDate == null || it.loadDate <= asOfDate }
            .map { load ->
                val alloc = allocByJob[JobType.MATERIAL.name to load.id] ?: 0L
                PartyInvoiceItem(
                    jobType = JobType.MATERIAL,
                    jobId = load.id,
                    date = load.loadDate,
                    description = "${load.materialName} (${load.unit}) → ${load.destinationSite}",
                    status = load.status.toJobStatus(),
                    invoicePaise = load.purchaseTotalPaise,
                    allocatedPaise = alloc
                )
            }
            .sortedWith(compareByDescending<PartyInvoiceItem> { it.date }.thenByDescending { it.jobId })
    }

    fun computePartySummary(
        partyType: PartyType,
        partyId: Long,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        payments: List<PaymentRecord>,
        allocations: List<PaymentAllocation>,
        asOfDate: String? = null
    ): PartyBalanceSummary {
        val partyPayments = payments.filter {
            it.partyType == partyType.name &&
                it.partyId == partyId &&
                (asOfDate == null || it.paymentDate <= asOfDate)
        }
        val paymentIds = partyPayments.map { it.id }.toSet()
        val totalPaid = partyPayments.sumOf { it.amountPaise }
        val totalAllocated = allocations.filter { it.paymentId in paymentIds }.sumOf { it.amountPaise }
        val unallocatedCredit = (totalPaid - totalAllocated).coerceAtLeast(0L)

        val totalInvoicedCompleted = when (partyType) {
            PartyType.CUSTOMER -> {
                val t = travelJobs
                    .filter { it.customerId == partyId && it.status == JobStatus.COMPLETED.name }
                    .filter { asOfDate == null || it.jobDate <= asOfDate }
                    .sumOf { it.agreedFarePaise }
                val m = materialLoads
                    .filter { it.customerId == partyId && it.status == JobStatus.COMPLETED.name }
                    .filter { asOfDate == null || it.loadDate <= asOfDate }
                    .sumOf { it.customerInvoicePaise }
                t + m
            }
            PartyType.SUPPLIER -> {
                materialLoads
                    .filter { it.supplierId == partyId && it.status == JobStatus.COMPLETED.name }
                    .filter { asOfDate == null || it.loadDate <= asOfDate }
                    .sumOf { it.purchaseTotalPaise }
            }
        }
        return PartyBalanceSummary(
            partyType = partyType,
            partyId = partyId,
            totalInvoicedPaise = totalInvoicedCompleted,
            totalPaidPaise = totalPaid,
            unallocatedCreditPaise = unallocatedCredit,
            netBalancePaise = totalInvoicedCompleted - totalPaid
        )
    }

    /**
     * Generates the full Accrual vs Cash Flow financial report for [startDate, endDate].
     * Strictly separates earned revenue from collected cash and supplier purchases from settlements.
     */
    fun generatePeriodReport(
        startDate: String,
        endDate: String,
        vehicles: List<Vehicle>,
        drivers: List<Driver>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        payments: List<PaymentRecord>,
        allocations: List<PaymentAllocation>,
        expenses: List<Expense>
    ): PeriodFinancialReport {
        val vehicleMap = vehicles.associateBy { it.id }
        val driverMap = drivers.associateBy { it.id }

        val periodCompletedTravels = travelJobs.filter {
            it.status == JobStatus.COMPLETED.name && it.jobDate in startDate..endDate
        }
        val periodCompletedMaterials = materialLoads.filter {
            it.status == JobStatus.COMPLETED.name && it.loadDate in startDate..endDate
        }
        val periodExpenses = expenses.filter { it.expenseDate in startDate..endDate }
        val periodCustomerPayments = payments.filter {
            it.partyType == PartyType.CUSTOMER.name && it.paymentDate in startDate..endDate
        }
        val periodSupplierPayments = payments.filter {
            it.partyType == PartyType.SUPPLIER.name && it.paymentDate in startDate..endDate
        }

        val travelRevenue = periodCompletedTravels.sumOf { it.agreedFarePaise }
        val materialRevenue = periodCompletedMaterials.sumOf { it.customerInvoicePaise }
        val totalEarned = travelRevenue + materialRevenue
        val purchaseCost = periodCompletedMaterials.sumOf { it.purchaseTotalPaise }
        val bookedExpenses = periodExpenses.sumOf { it.amountPaise }
        val operatingProfit = totalEarned - purchaseCost - bookedExpenses

        val cashCollected = periodCustomerPayments.sumOf { it.amountPaise }
        val cashPaidSuppliers = periodSupplierPayments.sumOf { it.amountPaise }
        val netCashMovement = cashCollected - cashPaidSuppliers - bookedExpenses

        val customerBalances = customers.associate { c ->
            c.id to computePartySummary(
                PartyType.CUSTOMER, c.id, travelJobs, materialLoads, payments, allocations, asOfDate = endDate
            )
        }
        val supplierBalances = suppliers.associate { s ->
            s.id to computePartySummary(
                PartyType.SUPPLIER, s.id, travelJobs, materialLoads, payments, allocations, asOfDate = endDate
            )
        }

        val expenseByCategory = periodExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val fuelExp = expenseByCategory["FUEL"] ?: 0L
        val driverExp = expenseByCategory["DRIVER_BATA"] ?: 0L
        val maintExp = expenseByCategory["MAINTENANCE"] ?: 0L
        val otherExp = bookedExpenses - fuelExp - driverExp - maintExp

        // Allocations per job for trip sheet visibility
        val custPaymentIds = payments.filter { it.partyType == PartyType.CUSTOMER.name && it.paymentDate <= endDate }.map { it.id }.toSet()
        val allocMap = allocations
            .filter { it.paymentId in custPaymentIds }
            .groupBy { it.jobType to it.jobId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val tripRows = mutableListOf<TripSheetRow>()
        travelJobs
            .filter { it.jobDate in startDate..endDate }
            .forEach { j ->
                tripRows.add(
                    TripSheetRow(
                        date = j.jobDate,
                        jobType = JobType.TRAVEL,
                        jobId = j.id,
                        vehicleId = j.vehicleId,
                        vehicleLabel = j.vehicleId?.let { vehicleMap[it]?.displayLabel } ?: "Unassigned",
                        driverLabel = j.driverId?.let { driverMap[it]?.name } ?: "-",
                        routeOrMaterial = "${j.pickupLocation} → ${j.destination}",
                        customerLabel = j.customerNameSnapshot,
                        status = j.status.toJobStatus(),
                        revenuePaise = j.agreedFarePaise,
                        purchaseCostPaise = 0L,
                        allocatedCollectedPaise = allocMap[JobType.TRAVEL.name to j.id] ?: 0L
                    )
                )
            }
        materialLoads
            .filter { it.loadDate in startDate..endDate }
            .forEach { l ->
                tripRows.add(
                    TripSheetRow(
                        date = l.loadDate,
                        jobType = JobType.MATERIAL,
                        jobId = l.id,
                        vehicleId = l.vehicleId,
                        vehicleLabel = l.vehicleId?.let { vehicleMap[it]?.displayLabel } ?: "Unassigned",
                        driverLabel = l.driverId?.let { driverMap[it]?.name } ?: "-",
                        routeOrMaterial = "${l.materialName} → ${l.destinationSite}",
                        customerLabel = l.customerNameSnapshot.ifBlank { "-" },
                        status = l.status.toJobStatus(),
                        revenuePaise = l.customerInvoicePaise,
                        purchaseCostPaise = l.purchaseTotalPaise,
                        allocatedCollectedPaise = allocMap[JobType.MATERIAL.name to l.id] ?: 0L
                    )
                )
            }
        val sortedRows = tripRows.sortedWith(compareBy<TripSheetRow> { it.date }.thenBy { it.vehicleLabel })

        val vehicleSummaries = vehicles.map { v ->
            val vTravels = periodCompletedTravels.filter { it.vehicleId == v.id }
            val vLoads = periodCompletedMaterials.filter { it.vehicleId == v.id }
            val vRev = vTravels.sumOf { it.agreedFarePaise } + vLoads.sumOf { it.customerInvoicePaise }
            val vCost = vLoads.sumOf { it.purchaseTotalPaise }
            val vExp = periodExpenses.filter { it.vehicleId == v.id }.sumOf { it.amountPaise }
            VehicleReportSummary(
                vehicleId = v.id,
                vehicleLabel = v.displayLabel,
                tripCount = vTravels.size + vLoads.size,
                earnedRevenuePaise = vRev,
                purchaseCostPaise = vCost,
                directExpensesPaise = vExp,
                operatingContributionPaise = vRev - vCost - vExp
            )
        }.filter { it.tripCount > 0 || it.directExpensesPaise > 0L }

        return PeriodFinancialReport(
            startDate = startDate,
            endDate = endDate,
            completedTravelRevenuePaise = travelRevenue,
            completedMaterialRevenuePaise = materialRevenue,
            totalEarnedRevenuePaise = totalEarned,
            materialPurchaseCostPaise = purchaseCost,
            bookedExpensesPaise = bookedExpenses,
            operatingProfitPaise = operatingProfit,
            cashCollectedFromCustomersPaise = cashCollected,
            cashPaidToSuppliersPaise = cashPaidSuppliers,
            expensesPaidPaise = bookedExpenses,
            netCashMovementPaise = netCashMovement,
            totalCustomerReceivableAsOfEndPaise = customerBalances.values.sumOf { it.duePaise },
            totalCustomerAdvanceCreditAsOfEndPaise = customerBalances.values.sumOf { it.creditPaise },
            totalSupplierPayableAsOfEndPaise = supplierBalances.values.sumOf { it.duePaise },
            totalSupplierAdvanceCreditAsOfEndPaise = supplierBalances.values.sumOf { it.creditPaise },
            fuelExpensePaise = fuelExp,
            driverExpensePaise = driverExp,
            maintenanceExpensePaise = maintExp,
            otherExpensePaise = otherExp,
            expenseByCategory = expenseByCategory,
            vehicleSummaries = vehicleSummaries,
            tripSheetRows = sortedRows,
            customerBalances = customerBalances,
            supplierBalances = supplierBalances,
            weeklyCustomerSettlementsPaise = periodCustomerPayments.filter { it.isBulkSettlement }.sumOf { it.amountPaise },
            weeklySupplierSettlementsPaise = periodSupplierPayments.filter { it.isBulkSettlement }.sumOf { it.amountPaise }
        )
    }

    /** Computes document status relative to todayIso. */
    fun docDaysRemaining(expiryDateIso: String, todayIso: String): Int {
        return DateUtil.daysBetween(todayIso, expiryDateIso)
    }
}
