package com.example.data

import com.example.domain.DateUtil
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.Qty
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes/deserializes local JSON backups (explicitly EXCLUDING PIN hash & salt)
 * and builds RFC-4180 CSV statements for sharing or saving via Android Document Picker.
 */
object BackupManager {
    private const val FORMAT_NAME = "vehicle_ledger_backup"
    private const val SCHEMA_VERSION = 1

    fun toJson(snapshot: BackupSnapshot): String {
        val root = JSONObject()
        root.put("format", FORMAT_NAME)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", DateUtil.formatTimestamp(System.currentTimeMillis()))
        root.put("pinExported", false)

        val settings = JSONObject()
        settings.put("businessName", snapshot.businessName)
        settings.put("businessType", snapshot.businessType)
        settings.put("ownerName", snapshot.ownerName)
        settings.put("contactPhone", snapshot.contactPhone)
        settings.put("contactEmail", snapshot.contactEmail)
        settings.put("businessAddress", snapshot.businessAddress)
        settings.put("gstin", snapshot.gstin)
        settings.put("currencyCode", snapshot.currencyCode)
        settings.put("remindersEnabledGlobal", snapshot.remindersEnabledGlobal)
        settings.put("defaultReminderDaysCsv", snapshot.defaultReminderDaysCsv)
        settings.put("language", snapshot.language)
        settings.put("weekStartsMonday", snapshot.weekStartsMonday)
        settings.put("voiceLangCode", snapshot.voiceLangCode)
        settings.put("onDeviceAiOptIn", snapshot.onDeviceAiOptIn)
        root.put("settings", settings)

        root.put("vehicles", JSONArray().apply {
            snapshot.vehicles.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("regNumber", v.regNumber)
                    put("category", v.category)
                    put("nickname", v.nickname)
                    put("conditionNote", v.conditionNote)
                    put("isArchived", v.isArchived)
                    put("createdAt", v.createdAt)
                })
            }
        })

        root.put("drivers", JSONArray().apply {
            snapshot.drivers.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("phone", d.phone)
                    put("licenseNo", d.licenseNo)
                    put("notes", d.notes)
                    put("isArchived", d.isArchived)
                    put("createdAt", d.createdAt)
                })
            }
        })

        root.put("customers", JSONArray().apply {
            snapshot.customers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("town", c.town)
                    put("type", c.type)
                    put("notes", c.notes)
                    put("isArchived", c.isArchived)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("suppliers", JSONArray().apply {
            snapshot.suppliers.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("phone", s.phone)
                    put("town", s.town)
                    put("notes", s.notes)
                    put("isArchived", s.isArchived)
                    put("createdAt", s.createdAt)
                })
            }
        })

        root.put("travelJobs", JSONArray().apply {
            snapshot.travelJobs.forEach { j ->
                put(JSONObject().apply {
                    put("id", j.id)
                    put("jobDate", j.jobDate)
                    put("endDate", j.endDate)
                    put("startTime", j.startTime ?: JSONObject.NULL)
                    put("endTime", j.endTime ?: JSONObject.NULL)
                    put("vehicleCategory", j.vehicleCategory)
                    put("vehicleId", j.vehicleId ?: JSONObject.NULL)
                    put("driverId", j.driverId ?: JSONObject.NULL)
                    put("customerId", j.customerId ?: JSONObject.NULL)
                    put("customerNameSnapshot", j.customerNameSnapshot)
                    put("customerPhoneSnapshot", j.customerPhoneSnapshot)
                    put("pickupLocation", j.pickupLocation)
                    put("destination", j.destination)
                    put("agreedFarePaise", j.agreedFarePaise)
                    put("notes", j.notes)
                    put("status", j.status)
                    put("createdAt", j.createdAt)
                    put("updatedAt", j.updatedAt)
                })
            }
        })

        root.put("materialLoads", JSONArray().apply {
            snapshot.materialLoads.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("loadDate", l.loadDate)
                    put("startTime", l.startTime ?: JSONObject.NULL)
                    put("endTime", l.endTime ?: JSONObject.NULL)
                    put("vehicleId", l.vehicleId ?: JSONObject.NULL)
                    put("driverId", l.driverId ?: JSONObject.NULL)
                    put("materialName", l.materialName)
                    put("quantityMilli", l.quantityMilli)
                    put("unit", l.unit)
                    put("supplierId", l.supplierId ?: JSONObject.NULL)
                    put("supplierNameSnapshot", l.supplierNameSnapshot)
                    put("customerId", l.customerId ?: JSONObject.NULL)
                    put("customerNameSnapshot", l.customerNameSnapshot)
                    put("destinationSite", l.destinationSite)
                    put("purchaseUnitRatePaise", l.purchaseUnitRatePaise)
                    put("purchaseTotalPaise", l.purchaseTotalPaise)
                    put("saleUnitRatePaise", l.saleUnitRatePaise)
                    put("saleTotalPaise", l.saleTotalPaise)
                    put("transportChargePaise", l.transportChargePaise)
                    put("notes", l.notes)
                    put("status", l.status)
                    put("createdAt", l.createdAt)
                    put("updatedAt", l.updatedAt)
                })
            }
        })

        root.put("payments", JSONArray().apply {
            snapshot.payments.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("partyType", p.partyType)
                    put("partyId", p.partyId)
                    put("paymentDate", p.paymentDate)
                    put("amountPaise", p.amountPaise)
                    put("mode", p.mode)
                    put("reference", p.reference)
                    put("notes", p.notes)
                    put("isBulkSettlement", p.isBulkSettlement)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("allocations", JSONArray().apply {
            snapshot.allocations.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("paymentId", a.paymentId)
                    put("jobType", a.jobType)
                    put("jobId", a.jobId)
                    put("amountPaise", a.amountPaise)
                    put("createdAt", a.createdAt)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            snapshot.expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("expenseDate", e.expenseDate)
                    put("vehicleId", e.vehicleId ?: JSONObject.NULL)
                    put("driverId", e.driverId ?: JSONObject.NULL)
                    put("category", e.category)
                    put("amountPaise", e.amountPaise)
                    put("paymentMode", e.paymentMode)
                    put("notes", e.notes)
                    put("createdAt", e.createdAt)
                    put("updatedAt", e.updatedAt)
                })
            }
        })

        root.put("documents", JSONArray().apply {
            snapshot.documents.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("vehicleId", d.vehicleId)
                    put("docType", d.docType)
                    put("customTypeName", d.customTypeName)
                    put("documentNumber", d.documentNumber)
                    put("expiryDate", d.expiryDate)
                    put("renewalDate", d.renewalDate ?: JSONObject.NULL)
                    put("reminderDaysCsv", d.reminderDaysCsv)
                    put("reminderEnabled", d.reminderEnabled)
                    put("notes", d.notes)
                    put("createdAt", d.createdAt)
                    put("updatedAt", d.updatedAt)
                })
            }
        })

        root.put("maintenanceLogs", JSONArray().apply {
            snapshot.maintenanceLogs.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("vehicleId", m.vehicleId)
                    put("serviceDate", m.serviceDate)
                    put("title", m.title)
                    put("odometerKm", m.odometerKm)
                    put("costPaise", m.costPaise)
                    put("workshopName", m.workshopName)
                    put("notes", m.notes)
                    put("linkedExpenseId", m.linkedExpenseId ?: JSONObject.NULL)
                    put("createdAt", m.createdAt)
                })
            }
        })

        return root.toString(2)
    }

    fun fromJson(rawJson: String): RepoResult<BackupSnapshot> {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("format") != FORMAT_NAME) {
                return RepoResult.Error("Invalid backup file format")
            }
            val ver = root.optInt("schemaVersion", 0)
            if (ver != SCHEMA_VERSION) {
                return RepoResult.Error("Unsupported backup schema version: $ver")
            }
            val settings = root.optJSONObject("settings") ?: JSONObject()

            val vehicles = root.optJSONArray("vehicles").mapObjects { o ->
                Vehicle(
                    id = o.getLong("id"),
                    regNumber = o.getString("regNumber"),
                    category = o.optString("category", "OTHER"),
                    nickname = o.optString("nickname", ""),
                    conditionNote = o.optString("conditionNote", "Good"),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val drivers = root.optJSONArray("drivers").mapObjects { o ->
                Driver(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    phone = o.optString("phone", ""),
                    licenseNo = o.optString("licenseNo", ""),
                    notes = o.optString("notes", ""),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val customers = root.optJSONArray("customers").mapObjects { o ->
                Customer(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    phone = o.optString("phone", ""),
                    town = o.optString("town", ""),
                    type = o.optString("type", "INDIVIDUAL"),
                    notes = o.optString("notes", ""),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val suppliers = root.optJSONArray("suppliers").mapObjects { o ->
                Supplier(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    phone = o.optString("phone", ""),
                    town = o.optString("town", ""),
                    notes = o.optString("notes", ""),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val travelJobs = root.optJSONArray("travelJobs").mapObjects { o ->
                TravelJob(
                    id = o.getLong("id"),
                    jobDate = o.getString("jobDate"),
                    endDate = o.optString("endDate", o.getString("jobDate")),
                    startTime = o.optNullableString("startTime"),
                    endTime = o.optNullableString("endTime"),
                    vehicleCategory = o.optString("vehicleCategory", "TOURIST_VAN"),
                    vehicleId = o.optNullableLong("vehicleId"),
                    driverId = o.optNullableLong("driverId"),
                    customerId = o.optNullableLong("customerId"),
                    customerNameSnapshot = o.optString("customerNameSnapshot", ""),
                    customerPhoneSnapshot = o.optString("customerPhoneSnapshot", ""),
                    pickupLocation = o.optString("pickupLocation", ""),
                    destination = o.optString("destination", ""),
                    agreedFarePaise = o.getLong("agreedFarePaise"),
                    notes = o.optString("notes", ""),
                    status = o.optString("status", "PLANNED"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
            val materialLoads = root.optJSONArray("materialLoads").mapObjects { o ->
                MaterialLoad(
                    id = o.getLong("id"),
                    loadDate = o.getString("loadDate"),
                    startTime = o.optNullableString("startTime"),
                    endTime = o.optNullableString("endTime"),
                    vehicleId = o.optNullableLong("vehicleId"),
                    driverId = o.optNullableLong("driverId"),
                    materialName = o.optString("materialName", ""),
                    quantityMilli = o.getLong("quantityMilli"),
                    unit = o.optString("unit", "Load"),
                    supplierId = o.optNullableLong("supplierId"),
                    supplierNameSnapshot = o.optString("supplierNameSnapshot", ""),
                    customerId = o.optNullableLong("customerId"),
                    customerNameSnapshot = o.optString("customerNameSnapshot", ""),
                    destinationSite = o.optString("destinationSite", ""),
                    purchaseUnitRatePaise = o.optLong("purchaseUnitRatePaise", 0L),
                    purchaseTotalPaise = o.optLong("purchaseTotalPaise", 0L),
                    saleUnitRatePaise = o.optLong("saleUnitRatePaise", 0L),
                    saleTotalPaise = o.optLong("saleTotalPaise", 0L),
                    transportChargePaise = o.optLong("transportChargePaise", 0L),
                    notes = o.optString("notes", ""),
                    status = o.optString("status", "PLANNED"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
            val payments = root.optJSONArray("payments").mapObjects { o ->
                PaymentRecord(
                    id = o.getLong("id"),
                    partyType = o.getString("partyType"),
                    partyId = o.getLong("partyId"),
                    paymentDate = o.getString("paymentDate"),
                    amountPaise = o.getLong("amountPaise"),
                    mode = o.optString("mode", "CASH"),
                    reference = o.optString("reference", ""),
                    notes = o.optString("notes", ""),
                    isBulkSettlement = o.optBoolean("isBulkSettlement", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val allocations = root.optJSONArray("allocations").mapObjects { o ->
                PaymentAllocation(
                    id = o.getLong("id"),
                    paymentId = o.getLong("paymentId"),
                    jobType = o.getString("jobType"),
                    jobId = o.getLong("jobId"),
                    amountPaise = o.getLong("amountPaise"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val expenses = root.optJSONArray("expenses").mapObjects { o ->
                Expense(
                    id = o.getLong("id"),
                    expenseDate = o.getString("expenseDate"),
                    vehicleId = o.optNullableLong("vehicleId"),
                    driverId = o.optNullableLong("driverId"),
                    category = o.optString("category", "OTHER"),
                    amountPaise = o.getLong("amountPaise"),
                    paymentMode = o.optString("paymentMode", "CASH"),
                    notes = o.optString("notes", ""),
                    receiptImagePath = null,
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
            val documents = root.optJSONArray("documents").mapObjects { o ->
                VehicleDocument(
                    id = o.getLong("id"),
                    vehicleId = o.getLong("vehicleId"),
                    docType = o.optString("docType", "FC"),
                    customTypeName = o.optString("customTypeName", ""),
                    documentNumber = o.optString("documentNumber", ""),
                    expiryDate = o.getString("expiryDate"),
                    renewalDate = o.optNullableString("renewalDate"),
                    reminderDaysCsv = o.optString("reminderDaysCsv", "30,15,7"),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
            val maintenanceLogs = root.optJSONArray("maintenanceLogs").mapObjects { o ->
                MaintenanceLog(
                    id = o.getLong("id"),
                    vehicleId = o.getLong("vehicleId"),
                    serviceDate = o.getString("serviceDate"),
                    title = o.getString("title"),
                    odometerKm = o.optString("odometerKm", ""),
                    costPaise = o.optLong("costPaise", 0L),
                    workshopName = o.optString("workshopName", ""),
                    notes = o.optString("notes", ""),
                    linkedExpenseId = o.optNullableLong("linkedExpenseId"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            RepoResult.Success(
                BackupSnapshot(
                    businessName = settings.optString("businessName", ""),
                    businessType = settings.optString("businessType", "BOTH"),
                    ownerName = settings.optString("ownerName", ""),
                    contactPhone = settings.optString("contactPhone", ""),
                    contactEmail = settings.optString("contactEmail", ""),
                    businessAddress = settings.optString("businessAddress", ""),
                    gstin = settings.optString("gstin", ""),
                    currencyCode = settings.optString("currencyCode", "INR"),
                    remindersEnabledGlobal = settings.optBoolean("remindersEnabledGlobal", true),
                    defaultReminderDaysCsv = settings.optString("defaultReminderDaysCsv", "30,15,7"),
                    language = settings.optString("language", "en"),
                    weekStartsMonday = settings.optBoolean("weekStartsMonday", true),
                    voiceLangCode = settings.optString("voiceLangCode", "ta-IN"),
                    onDeviceAiOptIn = settings.optBoolean("onDeviceAiOptIn", false),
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
                    maintenanceLogs = maintenanceLogs
                )
            )
        } catch (e: Exception) {
            RepoResult.Error("Could not read backup JSON: ${e.message}")
        }
    }

    fun buildPartyStatementCsv(
        businessName: String,
        partyType: PartyType,
        partyName: String,
        partyPhone: String,
        invoices: List<PartyInvoiceItem>,
        payments: List<PaymentRecord>,
        summary: PartyBalanceSummary,
        filterLabel: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine(csvRow(listOf(businessName, "${partyType.name} STATEMENT", partyName, partyPhone, filterLabel)))
        sb.appendLine(csvRow(listOf("Date", "Entry Type", "Description", "Status / Mode", "Invoice (INR)", "Payment (INR)", "Reference")))

        data class Row(val date: String, val sortKey: Int, val line: List<String>)
        val rows = mutableListOf<Row>()
        invoices.forEach { inv ->
            rows.add(
                Row(
                    inv.date, 0, listOf(
                        inv.date,
                        inv.jobType.name,
                        inv.description,
                        inv.status.labelEn,
                        Money.formatInput(inv.invoicePaise).ifBlank { "0" },
                        "",
                        "Job #${inv.jobId}"
                    )
                )
            )
        }
        payments.forEach { p ->
            rows.add(
                Row(
                    p.paymentDate, 1, listOf(
                        p.paymentDate,
                        if (p.isBulkSettlement) "BULK SETTLEMENT" else "PAYMENT",
                        p.notes.ifBlank { "Payment recorded" },
                        p.mode,
                        "",
                        Money.formatInput(p.amountPaise).ifBlank { "0" },
                        p.reference
                    )
                )
            )
        }
        rows.sortedWith(compareBy<Row> { it.date }.thenBy { it.sortKey }).forEach {
            sb.appendLine(csvRow(it.line))
        }
        sb.appendLine()
        sb.appendLine(csvRow(listOf("Completed Invoiced Total (INR)", Money.formatInput(summary.totalInvoicedPaise).ifBlank { "0" })))
        sb.appendLine(csvRow(listOf("Total Payments (INR)", Money.formatInput(summary.totalPaidPaise).ifBlank { "0" })))
        sb.appendLine(csvRow(listOf("Net Balance (+Due / -Credit) (INR)", Money.formatInput(summary.netBalancePaise).ifBlank { "0" })))
        sb.appendLine(csvRow(listOf("Unallocated Credit (INR)", Money.formatInput(summary.unallocatedCreditPaise).ifBlank { "0" })))
        return sb.toString()
    }

    fun buildFinancialReportCsv(businessName: String, report: PeriodFinancialReport): String {
        val sb = StringBuilder()
        sb.appendLine(csvRow(listOf(businessName, "FINANCIAL REPORT", "${report.startDate} to ${report.endDate}")))
        sb.appendLine()
        sb.appendLine(csvRow(listOf("ACCRUAL PROFIT (Completed Jobs)", "Amount (INR)")))
        sb.appendLine(csvRow(listOf("Travel Revenue", paiseToCsv(report.completedTravelRevenuePaise))))
        sb.appendLine(csvRow(listOf("Material Sale + Transport Revenue", paiseToCsv(report.completedMaterialRevenuePaise))))
        sb.appendLine(csvRow(listOf("Total Earned Revenue", paiseToCsv(report.totalEarnedRevenuePaise))))
        sb.appendLine(csvRow(listOf("Less: Material Purchase Cost", paiseToCsv(report.materialPurchaseCostPaise))))
        sb.appendLine(csvRow(listOf("Less: Booked Expenses", paiseToCsv(report.bookedExpensesPaise))))
        sb.appendLine(csvRow(listOf("Operating Profit", paiseToCsv(report.operatingProfitPaise))))
        sb.appendLine()
        sb.appendLine(csvRow(listOf("CASH FLOW MOVEMENT (Actual Cash)", "Amount (INR)")))
        sb.appendLine(csvRow(listOf("Cash Collected from Customers", paiseToCsv(report.cashCollectedFromCustomersPaise))))
        sb.appendLine(csvRow(listOf("Less: Cash Paid to Suppliers", paiseToCsv(report.cashPaidToSuppliersPaise))))
        sb.appendLine(csvRow(listOf("Less: Expenses Paid", paiseToCsv(report.expensesPaidPaise))))
        sb.appendLine(csvRow(listOf("Net Cash Movement", paiseToCsv(report.netCashMovementPaise))))
        sb.appendLine()
        sb.appendLine(csvRow(listOf("BALANCES AS OF ${report.endDate}", "Amount (INR)")))
        sb.appendLine(csvRow(listOf("Customer Receivables Due", paiseToCsv(report.totalCustomerReceivableAsOfEndPaise))))
        sb.appendLine(csvRow(listOf("Customer Advance Credits", paiseToCsv(report.totalCustomerAdvanceCreditAsOfEndPaise))))
        sb.appendLine(csvRow(listOf("Supplier Payables Due", paiseToCsv(report.totalSupplierPayableAsOfEndPaise))))
        sb.appendLine(csvRow(listOf("Supplier Advance Credits", paiseToCsv(report.totalSupplierAdvanceCreditAsOfEndPaise))))
        sb.appendLine()
        sb.appendLine(csvRow(listOf("VEHICLE SUMMARY", "Trips", "Revenue (INR)", "Purchase Cost (INR)", "Direct Expenses (INR)", "Contribution (INR)")))
        report.vehicleSummaries.forEach { v ->
            sb.appendLine(csvRow(listOf(
                v.vehicleLabel,
                v.tripCount.toString(),
                paiseToCsv(v.earnedRevenuePaise),
                paiseToCsv(v.purchaseCostPaise),
                paiseToCsv(v.directExpensesPaise),
                paiseToCsv(v.operatingContributionPaise)
            )))
        }
        sb.appendLine()
        sb.appendLine(csvRow(listOf("TRIP SHEET", "Type", "Vehicle", "Driver", "Route / Material", "Customer", "Status", "Revenue (INR)", "Purchase Cost (INR)", "Collected Alloc (INR)")))
        report.tripSheetRows.forEach { r ->
            sb.appendLine(csvRow(listOf(
                r.date,
                r.jobType.name,
                r.vehicleLabel,
                r.driverLabel,
                r.routeOrMaterial,
                r.customerLabel,
                r.status.labelEn,
                paiseToCsv(r.revenuePaise),
                paiseToCsv(r.purchaseCostPaise),
                paiseToCsv(r.allocatedCollectedPaise)
            )))
        }
        return sb.toString()
    }

    fun buildJobsCsv(
        travelJobs: List<TravelJob>,
        materialLoads: List<MaterialLoad>,
        vehicles: Map<Long, Vehicle>,
        drivers: Map<Long, Driver>
    ): String {
        val sb = StringBuilder()
        sb.appendLine(csvRow(listOf("Type", "Date", "End Date", "Vehicle", "Driver", "Route / Material", "Qty", "Customer", "Supplier", "Status", "Invoice (INR)", "Purchase Cost (INR)", "Notes")))
        travelJobs.forEach { j ->
            sb.appendLine(csvRow(listOf(
                "TRAVEL",
                j.jobDate,
                j.endDate,
                j.vehicleId?.let { vehicles[it]?.regNumber } ?: "",
                j.driverId?.let { drivers[it]?.name } ?: "",
                "${j.pickupLocation} -> ${j.destination}",
                "1",
                j.customerNameSnapshot,
                "",
                j.status,
                paiseToCsv(j.agreedFarePaise),
                "0",
                j.notes
            )))
        }
        materialLoads.forEach { l ->
            sb.appendLine(csvRow(listOf(
                "MATERIAL",
                l.loadDate,
                l.loadDate,
                l.vehicleId?.let { vehicles[it]?.regNumber } ?: "",
                l.driverId?.let { drivers[it]?.name } ?: "",
                "${l.materialName} -> ${l.destinationSite}",
                "${Qty.format(l.quantityMilli)} ${l.unit}",
                l.customerNameSnapshot,
                l.supplierNameSnapshot,
                l.status,
                paiseToCsv(l.customerInvoicePaise),
                paiseToCsv(l.purchaseTotalPaise),
                l.notes
            )))
        }
        return sb.toString()
    }

    private fun paiseToCsv(paise: Long): String {
        val neg = paise < 0L
        val abs = if (neg) -paise else paise
        val rupees = abs / 100L
        val rem = abs % 100L
        return (if (neg) "-" else "") + "$rupees.${rem.toString().padStart(2, '0')}"
    }

    private fun csvRow(cells: List<String>): String =
        cells.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
        }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (isNull(key)) null else optLong(key)

    private inline fun <T> JSONArray?.mapObjects(block: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            list.add(block(getJSONObject(i)))
        }
        return list
    }
}
