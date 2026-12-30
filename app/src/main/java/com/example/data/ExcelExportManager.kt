package com.example.data

import com.example.data.XlsxWorkbookWriter.CellValue
import com.example.data.XlsxWorkbookWriter.SheetData
import com.example.domain.DateUtil
import com.example.domain.PartyType
import com.example.domain.Qty
import java.io.File

/**
 * Builds complete Kanakify OOXML Excel (.xlsx) workbooks:
 *  - Full "All Data" backup/analytics workbook (excludes PIN/hash and raw receipt images)
 *  - Filtered date-range Financial Report workbook
 *  - Individual Customer/Supplier weekly or all-dates Statement workbook
 */
object ExcelExportManager {

    private fun inr(paise: Long): CellValue = CellValue.Number(paise / 100.0, isCurrency = true)
    private fun txt(s: String?): CellValue = CellValue.Text(s ?: "")
    private fun idCell(v: Long?): CellValue = if (v != null) CellValue.Integer(v) else CellValue.Blank

    fun buildAllDataWorkbook(
        snapshot: BackupSnapshot,
        startDateFilter: String = "1970-01-01",
        endDateFilter: String = "2100-12-31",
        filterLabel: String = "All Dates"
    ): List<SheetData> {
        val vMap = snapshot.vehicles.associateBy { it.id }
        val dMap = snapshot.drivers.associateBy { it.id }
        val cMap = snapshot.customers.associateBy { it.id }
        val sMap = snapshot.suppliers.associateBy { it.id }
        val today = DateUtil.todayIso()
        val exportedAt = DateUtil.formatTimestamp(System.currentTimeMillis())

        val report = FinanceCalculator.generatePeriodReport(
            startDate = startDateFilter,
            endDate = endDateFilter,
            vehicles = snapshot.vehicles,
            drivers = snapshot.drivers,
            customers = snapshot.customers,
            suppliers = snapshot.suppliers,
            travelJobs = snapshot.travelJobs,
            materialLoads = snapshot.materialLoads,
            payments = snapshot.payments,
            allocations = snapshot.allocations,
            expenses = snapshot.expenses
        )

        val ownerSheet = SheetData(
            name = "Company & Owner",
            bannerLines = listOf("Kanakify — Your Money. Your Control. | Exported: $exportedAt | PIN/secrets NOT exported"),
            headers = listOf("Field", "Value"),
            rows = listOf(
                listOf(txt("App Brand"), txt("Kanakify")),
                listOf(txt("Business / Brand Name"), txt(snapshot.businessName)),
                listOf(txt("Business Type"), txt(snapshot.businessType)),
                listOf(txt("Owner Name"), txt(snapshot.ownerName)),
                listOf(txt("Contact Phone"), txt(snapshot.contactPhone)),
                listOf(txt("Contact Email"), txt(snapshot.contactEmail)),
                listOf(txt("Business Address"), txt(snapshot.businessAddress)),
                listOf(txt("GSTIN"), txt(snapshot.gstin)),
                listOf(txt("Currency"), txt(snapshot.currencyCode.ifBlank { "INR" })),
                listOf(txt("Language"), txt(snapshot.language)),
                listOf(txt("Export Scope"), txt(filterLabel)),
                listOf(txt("Exported At"), txt(exportedAt)),
                listOf(txt("PIN / Password Exported"), txt("NO (Never Exported)"))
            ),
            columnWidths = listOf(28.0, 44.0)
        )

        val summarySheet = SheetData(
            name = "Summary & Reports",
            bannerLines = listOf("Kanakify Financial Summary | Scope: $filterLabel"),
            headers = listOf("Section", "Metric", "Amount (INR)"),
            rows = listOf(
                listOf(txt("Accrual Profit"), txt("Travel Earned Revenue (Completed)"), inr(report.completedTravelRevenuePaise)),
                listOf(txt("Accrual Profit"), txt("Material Sale + Transport Revenue (Completed)"), inr(report.completedMaterialRevenuePaise)),
                listOf(txt("Accrual Profit"), txt("Total Earned Revenue"), inr(report.totalEarnedRevenuePaise)),
                listOf(txt("Accrual Profit"), txt("Less: Material Purchase Cost"), inr(-report.materialPurchaseCostPaise)),
                listOf(txt("Accrual Profit"), txt("Less: Booked Expenses"), inr(-report.bookedExpensesPaise)),
                listOf(txt("Accrual Profit"), txt("Operating Profit"), inr(report.operatingProfitPaise)),
                listOf(txt("Cash Flow"), txt("Cash Collected from Customers"), inr(report.cashCollectedFromCustomersPaise)),
                listOf(txt("Cash Flow"), txt("Less: Cash Paid to Suppliers"), inr(-report.cashPaidToSuppliersPaise)),
                listOf(txt("Cash Flow"), txt("Less: Expenses Paid"), inr(-report.expensesPaidPaise)),
                listOf(txt("Cash Flow"), txt("Net Cash Movement"), inr(report.netCashMovementPaise)),
                listOf(txt("Balances"), txt("Customer Receivables Due"), inr(report.totalCustomerReceivableAsOfEndPaise)),
                listOf(txt("Balances"), txt("Customer Advance / Credit"), inr(report.totalCustomerAdvanceCreditAsOfEndPaise)),
                listOf(txt("Balances"), txt("Supplier Payables Due"), inr(report.totalSupplierPayableAsOfEndPaise)),
                listOf(txt("Balances"), txt("Supplier Advance / Credit"), inr(report.totalSupplierAdvanceCreditAsOfEndPaise)),
                listOf(txt("Expenses"), txt("Fuel / Diesel"), inr(report.fuelExpensePaise)),
                listOf(txt("Expenses"), txt("Driver Wages / Bata"), inr(report.driverExpensePaise)),
                listOf(txt("Expenses"), txt("Maintenance / Repair"), inr(report.maintenanceExpensePaise)),
                listOf(txt("Expenses"), txt("Other Expenses"), inr(report.otherExpensePaise))
            ),
            columnWidths = listOf(18.0, 44.0, 18.0)
        )

        val vehiclesSheet = SheetData(
            name = "Vehicles",
            bannerLines = listOf("${snapshot.businessName} — Vehicles Master (${snapshot.vehicles.size})"),
            headers = listOf("Vehicle ID", "Reg Number", "Category", "Nickname", "Condition", "Archived"),
            rows = snapshot.vehicles.map { v ->
                listOf(idCell(v.id), txt(v.regNumber), txt(v.category), txt(v.nickname), txt(v.conditionNote), txt(if (v.isArchived) "Yes" else "No"))
            }
        )

        val driversSheet = SheetData(
            name = "Drivers",
            bannerLines = listOf("${snapshot.businessName} — Drivers Master (${snapshot.drivers.size})"),
            headers = listOf("Driver ID", "Name", "Phone", "License No", "Notes", "Archived"),
            rows = snapshot.drivers.map { d ->
                listOf(idCell(d.id), txt(d.name), txt(d.phone), txt(d.licenseNo), txt(d.notes), txt(if (d.isArchived) "Yes" else "No"))
            }
        )

        val customersSheet = SheetData(
            name = "Customers",
            bannerLines = listOf("${snapshot.businessName} — Customers & Balances (${snapshot.customers.size})"),
            headers = listOf("Customer ID", "Name", "Phone", "Town", "Type", "Completed Billed (INR)", "Total Paid (INR)", "Due (INR)", "Credit (INR)", "Archived"),
            rows = snapshot.customers.map { c ->
                val b = report.customerBalances[c.id]
                listOf(
                    idCell(c.id), txt(c.name), txt(c.phone), txt(c.town), txt(c.type),
                    inr(b?.totalInvoicedPaise ?: 0L), inr(b?.totalPaidPaise ?: 0L),
                    inr(b?.duePaise ?: 0L), inr(b?.creditPaise ?: 0L),
                    txt(if (c.isArchived) "Yes" else "No")
                )
            }
        )

        val suppliersSheet = SheetData(
            name = "Suppliers",
            bannerLines = listOf("${snapshot.businessName} — Suppliers & Balances (${snapshot.suppliers.size})"),
            headers = listOf("Supplier ID", "Name", "Phone", "Town", "Completed Purchases (INR)", "Total Paid (INR)", "Payable Due (INR)", "Advance (INR)", "Archived"),
            rows = snapshot.suppliers.map { s ->
                val b = report.supplierBalances[s.id]
                listOf(
                    idCell(s.id), txt(s.name), txt(s.phone), txt(s.town),
                    inr(b?.totalInvoicedPaise ?: 0L), inr(b?.totalPaidPaise ?: 0L),
                    inr(b?.duePaise ?: 0L), inr(b?.creditPaise ?: 0L),
                    txt(if (s.isArchived) "Yes" else "No")
                )
            }
        )

        val travelsSheet = SheetData(
            name = "Travel Bookings",
            bannerLines = listOf("${snapshot.businessName} — Travel Bookings (${snapshot.travelJobs.size})"),
            headers = listOf("Job ID", "Start Date", "End Date", "Start Time", "End Time", "Vehicle ID", "Vehicle Reg", "Driver ID", "Driver Name", "Customer ID", "Customer Name", "Phone", "Pickup", "Destination", "Agreed Fare (INR)", "Status", "Notes"),
            rows = snapshot.travelJobs.map { j ->
                listOf(
                    idCell(j.id), txt(j.jobDate), txt(j.endDate), txt(j.startTime), txt(j.endTime),
                    idCell(j.vehicleId), txt(j.vehicleId?.let { vMap[it]?.regNumber }),
                    idCell(j.driverId), txt(j.driverId?.let { dMap[it]?.name }),
                    idCell(j.customerId), txt(j.customerNameSnapshot), txt(j.customerPhoneSnapshot),
                    txt(j.pickupLocation), txt(j.destination), inr(j.agreedFarePaise), txt(j.status), txt(j.notes)
                )
            }
        )

        val materialsSheet = SheetData(
            name = "Material Loads",
            bannerLines = listOf("${snapshot.businessName} — Material Loads (${snapshot.materialLoads.size})"),
            headers = listOf("Load ID", "Load Date", "Vehicle ID", "Vehicle Reg", "Driver ID", "Driver Name", "Material", "Qty", "Unit", "Supplier ID", "Supplier Name", "Customer ID", "Customer Name", "Destination Site", "Buy Rate (INR)", "Purchase Total (INR)", "Sale Rate (INR)", "Sale Total (INR)", "Transport Charge (INR)", "Customer Invoice (INR)", "Status", "Notes"),
            rows = snapshot.materialLoads.map { l ->
                listOf(
                    idCell(l.id), txt(l.loadDate),
                    idCell(l.vehicleId), txt(l.vehicleId?.let { vMap[it]?.regNumber }),
                    idCell(l.driverId), txt(l.driverId?.let { dMap[it]?.name }),
                    txt(l.materialName), txt(Qty.format(l.quantityMilli)), txt(l.unit),
                    idCell(l.supplierId), txt(l.supplierNameSnapshot),
                    idCell(l.customerId), txt(l.customerNameSnapshot),
                    txt(l.destinationSite),
                    inr(l.purchaseUnitRatePaise), inr(l.purchaseTotalPaise),
                    inr(l.saleUnitRatePaise), inr(l.saleTotalPaise),
                    inr(l.transportChargePaise), inr(l.customerInvoicePaise),
                    txt(l.status), txt(l.notes)
                )
            }
        )

        val expensesSheet = SheetData(
            name = "Expenses",
            bannerLines = listOf("${snapshot.businessName} — Expenses (${snapshot.expenses.size}) | Receipt filenames only (images stay private)"),
            headers = listOf("Expense ID", "Date", "Vehicle ID", "Vehicle Reg", "Driver ID", "Driver Name", "Category", "Amount (INR)", "Payment Mode", "Notes", "Receipt Ref"),
            rows = snapshot.expenses.map { e ->
                val receiptRef = e.receiptImagePath?.let { File(it).name } ?: ""
                listOf(
                    idCell(e.id), txt(e.expenseDate),
                    idCell(e.vehicleId), txt(e.vehicleId?.let { vMap[it]?.regNumber }),
                    idCell(e.driverId), txt(e.driverId?.let { dMap[it]?.name }),
                    txt(e.category), inr(e.amountPaise), txt(e.paymentMode), txt(e.notes), txt(receiptRef)
                )
            }
        )

        val custPayments = snapshot.payments.filter { it.partyType == PartyType.CUSTOMER.name }
        val supPayments = snapshot.payments.filter { it.partyType == PartyType.SUPPLIER.name }

        val custPaySheet = SheetData(
            name = "Customer Payments",
            bannerLines = listOf("${snapshot.businessName} — Customer Payments (${custPayments.size})"),
            headers = listOf("Payment ID", "Customer ID", "Customer Name", "Date", "Amount (INR)", "Mode", "Reference", "Bulk FIFO", "Notes"),
            rows = custPayments.map { p ->
                listOf(
                    idCell(p.id), idCell(p.partyId), txt(cMap[p.partyId]?.name),
                    txt(p.paymentDate), inr(p.amountPaise), txt(p.mode),
                    txt(p.reference), txt(if (p.isBulkSettlement) "Yes" else "No"), txt(p.notes)
                )
            }
        )

        val supPaySheet = SheetData(
            name = "Supplier Payments",
            bannerLines = listOf("${snapshot.businessName} — Supplier Payments (${supPayments.size})"),
            headers = listOf("Payment ID", "Supplier ID", "Supplier Name", "Date", "Amount (INR)", "Mode", "Reference", "Bulk FIFO", "Notes"),
            rows = supPayments.map { p ->
                listOf(
                    idCell(p.id), idCell(p.partyId), txt(sMap[p.partyId]?.name),
                    txt(p.paymentDate), inr(p.amountPaise), txt(p.mode),
                    txt(p.reference), txt(if (p.isBulkSettlement) "Yes" else "No"), txt(p.notes)
                )
            }
        )

        val allocSheet = SheetData(
            name = "Payment Allocations",
            bannerLines = listOf("${snapshot.businessName} — Invoice Payment Allocations (${snapshot.allocations.size})"),
            headers = listOf("Allocation ID", "Payment ID", "Job Type", "Job ID", "Allocated Amount (INR)"),
            rows = snapshot.allocations.map { a ->
                listOf(idCell(a.id), idCell(a.paymentId), txt(a.jobType), idCell(a.jobId), inr(a.amountPaise))
            }
        )

        val docsSheet = SheetData(
            name = "Vehicle Documents",
            bannerLines = listOf("${snapshot.businessName} — Document Reminders (${snapshot.documents.size})"),
            headers = listOf("Doc ID", "Vehicle ID", "Vehicle Reg", "Document Type", "Doc Number", "Expiry Date", "Days Remaining", "Renewal Date", "Reminder Days", "Enabled", "Notes"),
            rows = snapshot.documents.map { d ->
                listOf(
                    idCell(d.id), idCell(d.vehicleId), txt(vMap[d.vehicleId]?.regNumber),
                    txt(d.displayTypeName()), txt(d.documentNumber), txt(d.expiryDate),
                    CellValue.Integer(DateUtil.daysBetween(today, d.expiryDate).toLong()),
                    txt(d.renewalDate), txt(d.reminderDaysCsv), txt(if (d.reminderEnabled) "Yes" else "No"), txt(d.notes)
                )
            }
        )

        val maintSheet = SheetData(
            name = "Maintenance Logs",
            bannerLines = listOf("${snapshot.businessName} — Vehicle Service History (${snapshot.maintenanceLogs.size})"),
            headers = listOf("Log ID", "Vehicle ID", "Vehicle Reg", "Service Date", "Title", "Odometer (km)", "Cost (INR)", "Workshop", "Linked Expense ID", "Notes"),
            rows = snapshot.maintenanceLogs.map { m ->
                listOf(
                    idCell(m.id), idCell(m.vehicleId), txt(vMap[m.vehicleId]?.regNumber),
                    txt(m.serviceDate), txt(m.title), txt(m.odometerKm),
                    inr(m.costPaise), txt(m.workshopName), idCell(m.linkedExpenseId), txt(m.notes)
                )
            }
        )

        val perVehicleSheet = SheetData(
            name = "Per-Vehicle Report",
            bannerLines = listOf("${snapshot.businessName} — Per-Vehicle Contribution | $filterLabel"),
            headers = listOf("Vehicle ID", "Vehicle", "Completed Trips/Loads", "Revenue (INR)", "Material Cost (INR)", "Direct Expenses (INR)", "Operating Contribution (INR)"),
            rows = report.vehicleSummaries.map { vs ->
                listOf(
                    idCell(vs.vehicleId), txt(vs.vehicleLabel), CellValue.Integer(vs.tripCount.toLong()),
                    inr(vs.earnedRevenuePaise), inr(vs.purchaseCostPaise),
                    inr(vs.directExpensesPaise), inr(vs.operatingContributionPaise)
                )
            }
        )

        val weeklySheet = buildWeeklySummarySheet(snapshot)

        return listOf(
            ownerSheet,
            summarySheet,
            vehiclesSheet,
            driversSheet,
            customersSheet,
            suppliersSheet,
            travelsSheet,
            materialsSheet,
            expensesSheet,
            custPaySheet,
            supPaySheet,
            allocSheet,
            docsSheet,
            maintSheet,
            weeklySheet,
            perVehicleSheet
        )
    }

    private fun buildWeeklySummarySheet(snapshot: BackupSnapshot): SheetData {
        val allDates = buildSet {
            snapshot.travelJobs.forEach { add(it.jobDate) }
            snapshot.materialLoads.forEach { add(it.loadDate) }
            snapshot.expenses.forEach { add(it.expenseDate) }
            snapshot.payments.forEach { add(it.paymentDate) }
        }
        val weekRanges = allDates
            .map { DateUtil.weekRange(it, snapshot.weekStartsMonday) }
            .distinct()
            .sortedBy { it.first }

        val rows = weekRanges.map { (ws, we) ->
            val r = FinanceCalculator.generatePeriodReport(
                ws, we, snapshot.vehicles, snapshot.drivers, snapshot.customers, snapshot.suppliers,
                snapshot.travelJobs, snapshot.materialLoads, snapshot.payments, snapshot.allocations, snapshot.expenses
            )
            listOf(
                txt(ws), txt(we),
                inr(r.totalEarnedRevenuePaise), inr(r.materialPurchaseCostPaise),
                inr(r.bookedExpensesPaise), inr(r.operatingProfitPaise),
                inr(r.cashCollectedFromCustomersPaise), inr(r.cashPaidToSuppliersPaise),
                inr(r.netCashMovementPaise)
            )
        }
        return SheetData(
            name = "Weekly Summary",
            bannerLines = listOf("${snapshot.businessName} — Week-by-Week Accrual vs Cash Flow"),
            headers = listOf("Week Start", "Week End", "Earned Revenue (INR)", "Purchase Cost (INR)", "Expenses (INR)", "Operating Profit (INR)", "Cash Collected (INR)", "Supplier Paid (INR)", "Net Cash Movement (INR)"),
            rows = rows
        )
    }

    fun buildFilteredReportWorkbook(
        businessName: String,
        ownerName: String,
        report: PeriodFinancialReport,
        customers: List<Customer>,
        suppliers: List<Supplier>
    ): List<SheetData> {
        val scope = "${report.startDate} to ${report.endDate}"
        val summary = SheetData(
            name = "Period Summary",
            bannerLines = listOf("$businessName — Kanakify Report ($scope)${if (ownerName.isNotBlank()) " | Owner: $ownerName" else ""}"),
            headers = listOf("Basis", "Metric", "Amount (INR)"),
            rows = listOf(
                listOf(txt("Accrual"), txt("Travel Revenue"), inr(report.completedTravelRevenuePaise)),
                listOf(txt("Accrual"), txt("Material + Transport Revenue"), inr(report.completedMaterialRevenuePaise)),
                listOf(txt("Accrual"), txt("Total Earned Revenue"), inr(report.totalEarnedRevenuePaise)),
                listOf(txt("Accrual"), txt("Less: Material Purchase Cost"), inr(-report.materialPurchaseCostPaise)),
                listOf(txt("Accrual"), txt("Less: Booked Expenses"), inr(-report.bookedExpensesPaise)),
                listOf(txt("Accrual"), txt("Operating Profit"), inr(report.operatingProfitPaise)),
                listOf(txt("Cash Flow"), txt("Cash Collected from Customers"), inr(report.cashCollectedFromCustomersPaise)),
                listOf(txt("Cash Flow"), txt("Less: Cash Paid to Suppliers"), inr(-report.cashPaidToSuppliersPaise)),
                listOf(txt("Cash Flow"), txt("Less: Expenses Paid"), inr(-report.expensesPaidPaise)),
                listOf(txt("Cash Flow"), txt("Net Cash Movement"), inr(report.netCashMovementPaise)),
                listOf(txt("Balances as of ${report.endDate}"), txt("Customer Receivables Due"), inr(report.totalCustomerReceivableAsOfEndPaise)),
                listOf(txt("Balances as of ${report.endDate}"), txt("Customer Credits"), inr(report.totalCustomerAdvanceCreditAsOfEndPaise)),
                listOf(txt("Balances as of ${report.endDate}"), txt("Supplier Payables Due"), inr(report.totalSupplierPayableAsOfEndPaise)),
                listOf(txt("Balances as of ${report.endDate}"), txt("Supplier Credits"), inr(report.totalSupplierAdvanceCreditAsOfEndPaise))
            ),
            columnWidths = listOf(24.0, 36.0, 18.0)
        )

        val tripSheet = SheetData(
            name = "Trip & Load Sheet",
            bannerLines = listOf("$businessName — Trip & Load Sheet ($scope)"),
            headers = listOf("Date", "Type", "Job ID", "Vehicle", "Driver", "Route / Material", "Customer", "Status", "Bill (INR)", "Purchase Cost (INR)", "Collected Alloc (INR)"),
            rows = report.tripSheetRows.map { r ->
                listOf(
                    txt(r.date), txt(r.jobType.name), idCell(r.jobId), txt(r.vehicleLabel),
                    txt(r.driverLabel), txt(r.routeOrMaterial), txt(r.customerLabel),
                    txt(r.status.labelEn), inr(r.revenuePaise), inr(r.purchaseCostPaise),
                    inr(r.allocatedCollectedPaise)
                )
            }
        )

        val vehicleSheet = SheetData(
            name = "Per-Vehicle Report",
            bannerLines = listOf("$businessName — Per-Vehicle Contribution ($scope)"),
            headers = listOf("Vehicle ID", "Vehicle", "Trips/Loads", "Revenue (INR)", "Purchase Cost (INR)", "Direct Expenses (INR)", "Contribution (INR)"),
            rows = report.vehicleSummaries.map { v ->
                listOf(
                    idCell(v.vehicleId), txt(v.vehicleLabel), CellValue.Integer(v.tripCount.toLong()),
                    inr(v.earnedRevenuePaise), inr(v.purchaseCostPaise), inr(v.directExpensesPaise),
                    inr(v.operatingContributionPaise)
                )
            }
        )

        val custBalSheet = SheetData(
            name = "Customer Balances",
            bannerLines = listOf("$businessName — Customer Balances as of ${report.endDate}"),
            headers = listOf("Customer ID", "Name", "Completed Billed (INR)", "Paid (INR)", "Due (INR)", "Credit (INR)"),
            rows = customers.map { c ->
                val b = report.customerBalances[c.id]
                listOf(idCell(c.id), txt(c.name), inr(b?.totalInvoicedPaise ?: 0L), inr(b?.totalPaidPaise ?: 0L), inr(b?.duePaise ?: 0L), inr(b?.creditPaise ?: 0L))
            }
        )

        val supBalSheet = SheetData(
            name = "Supplier Balances",
            bannerLines = listOf("$businessName — Supplier Balances as of ${report.endDate}"),
            headers = listOf("Supplier ID", "Name", "Completed Purchases (INR)", "Paid (INR)", "Payable Due (INR)", "Advance (INR)"),
            rows = suppliers.map { s ->
                val b = report.supplierBalances[s.id]
                listOf(idCell(s.id), txt(s.name), inr(b?.totalInvoicedPaise ?: 0L), inr(b?.totalPaidPaise ?: 0L), inr(b?.duePaise ?: 0L), inr(b?.creditPaise ?: 0L))
            }
        )

        return listOf(summary, tripSheet, vehicleSheet, custBalSheet, supBalSheet)
    }

    fun buildPartyStatementWorkbook(
        businessName: String,
        partyType: PartyType,
        partyName: String,
        partyPhone: String,
        filterLabel: String,
        invoices: List<PartyInvoiceItem>,
        payments: List<PaymentRecord>,
        summary: PartyBalanceSummary
    ): List<SheetData> {
        val summarySheet = SheetData(
            name = "Statement Summary",
            bannerLines = listOf("$businessName — ${partyType.name} Statement | $partyName ($partyPhone) | $filterLabel"),
            headers = listOf("Item", "Amount (INR)"),
            rows = listOf(
                listOf(txt("Party"), txt(partyName)),
                listOf(txt("Phone"), txt(partyPhone)),
                listOf(txt("Period"), txt(filterLabel)),
                listOf(txt("Completed Invoiced Total"), inr(summary.totalInvoicedPaise)),
                listOf(txt("Total Payments"), inr(summary.totalPaidPaise)),
                listOf(txt("Net Balance (+Due / -Credit)"), inr(summary.netBalancePaise)),
                listOf(txt("Unallocated Credit"), inr(summary.unallocatedCreditPaise))
            ),
            columnWidths = listOf(30.0, 22.0)
        )

        val ledgerRows = mutableListOf<Pair<String, List<CellValue>>>()
        invoices.forEach { inv ->
            ledgerRows.add(
                inv.date to listOf(
                    txt(inv.date), txt(inv.jobType.name), txt(inv.description), txt(inv.status.labelEn),
                    inr(inv.invoicePaise), CellValue.Blank, txt("Job #${inv.jobId}")
                )
            )
        }
        payments.forEach { p ->
            ledgerRows.add(
                p.paymentDate to listOf(
                    txt(p.paymentDate),
                    txt(if (p.isBulkSettlement) "FIFO SETTLEMENT" else "PAYMENT"),
                    txt(p.notes.ifBlank { "Payment recorded" }),
                    txt(p.mode),
                    CellValue.Blank,
                    inr(p.amountPaise),
                    txt(p.reference)
                )
            )
        }
        val entriesSheet = SheetData(
            name = "Ledger Entries",
            bannerLines = listOf("$partyName — ${partyType.name} Entries ($filterLabel)"),
            headers = listOf("Date", "Entry Type", "Description", "Status / Mode", "Invoice (INR)", "Payment (INR)", "Reference"),
            rows = ledgerRows.sortedBy { it.first }.map { it.second }
        )

        return listOf(summarySheet, entriesSheet)
    }
}
