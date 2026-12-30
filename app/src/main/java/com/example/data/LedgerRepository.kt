package com.example.data

import androidx.room.withTransaction
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import kotlinx.coroutines.flow.Flow

sealed class RepoResult<out T> {
    data class Success<T>(val value: T) : RepoResult<T>()
    data class Error(val message: String) : RepoResult<Nothing>()
}

class LedgerRepository(
    private val db: AppDatabase
) {
    private val dao = db.ledgerDao()

    val settingsFlow: Flow<AppSettings?> = dao.observeSettings()
    val vehiclesFlow: Flow<List<Vehicle>> = dao.observeVehicles()
    val driversFlow: Flow<List<Driver>> = dao.observeDrivers()
    val customersFlow: Flow<List<Customer>> = dao.observeCustomers()
    val suppliersFlow: Flow<List<Supplier>> = dao.observeSuppliers()
    val travelJobsFlow: Flow<List<TravelJob>> = dao.observeTravelJobs()
    val materialLoadsFlow: Flow<List<MaterialLoad>> = dao.observeMaterialLoads()
    val paymentsFlow: Flow<List<PaymentRecord>> = dao.observePayments()
    val allocationsFlow: Flow<List<PaymentAllocation>> = dao.observeAllocations()
    val expensesFlow: Flow<List<Expense>> = dao.observeExpenses()
    val documentsFlow: Flow<List<VehicleDocument>> = dao.observeDocuments()
    val maintenanceLogsFlow: Flow<List<MaintenanceLog>> = dao.observeMaintenanceLogs()

    suspend fun getSettings(): AppSettings? = dao.getSettings()

    suspend fun completeOnboarding(
        businessName: String,
        businessType: BusinessType,
        ownerName: String = "",
        pin: String,
        language: AppLanguage,
        initialVehicles: List<Vehicle>,
        initialDrivers: List<Driver>
    ): RepoResult<Unit> {
        if (businessName.isBlank()) return RepoResult.Error("Business name is required")
        if (!PinSecurityManager.isValidPinFormat(pin)) {
            return RepoResult.Error("PIN must be 4 to 6 digits")
        }
        val hashed = PinSecurityManager.hashPin(pin)
        return try {
            db.withTransaction {
                val now = System.currentTimeMillis()
                dao.upsertSettings(
                    AppSettings(
                        id = 1,
                        businessName = businessName.trim(),
                        businessType = businessType.name,
                        ownerName = ownerName.trim(),
                        pinHash = hashed.hash,
                        pinSalt = hashed.salt,
                        language = language.code,
                        onboardingCompleted = true,
                        weekStartsMonday = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                initialVehicles.forEach { v ->
                    if (v.regNumber.isNotBlank()) {
                        dao.insertVehicle(v.copy(regNumber = v.regNumber.trim().uppercase()))
                    }
                }
                initialDrivers.forEach { d ->
                    if (d.name.isNotBlank()) {
                        dao.insertDriver(d.copy(name = d.name.trim()))
                    }
                }
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Failed to save onboarding setup")
        }
    }

    suspend fun updateSettings(
        businessName: String? = null,
        businessType: BusinessType? = null,
        language: AppLanguage? = null,
        weekStartsMonday: Boolean? = null
    ) {
        val current = dao.getSettings() ?: AppSettings()
        dao.upsertSettings(
            current.copy(
                businessName = businessName?.trim()?.ifBlank { current.businessName } ?: current.businessName,
                businessType = businessType?.name ?: current.businessType,
                language = language?.code ?: current.language,
                weekStartsMonday = weekStartsMonday ?: current.weekStartsMonday,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateOwnerProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        companyLogoPath: String,
        contactPhone: String,
        contactEmail: String,
        businessAddress: String,
        gstin: String
    ): RepoResult<Unit> {
        if (businessName.isBlank()) return RepoResult.Error("Business / brand name is required")
        val current = dao.getSettings() ?: AppSettings()
        dao.upsertSettings(
            current.copy(
                ownerName = ownerName.trim(),
                businessName = businessName.trim(),
                businessType = businessType.name,
                companyLogoPath = companyLogoPath.trim(),
                contactPhone = contactPhone.trim(),
                contactEmail = contactEmail.trim(),
                businessAddress = businessAddress.trim(),
                gstin = gstin.trim().uppercase(),
                updatedAt = System.currentTimeMillis()
            )
        )
        return RepoResult.Success(Unit)
    }

    suspend fun updateReminderPreferences(
        enabledGlobal: Boolean,
        defaultDaysCsv: String
    ) {
        val current = dao.getSettings() ?: AppSettings()
        dao.upsertSettings(
            current.copy(
                remindersEnabledGlobal = enabledGlobal,
                defaultReminderDaysCsv = defaultDaysCsv.ifBlank { "30,15,7" },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun changePin(currentPin: String, newPin: String): RepoResult<Unit> {
        val current = dao.getSettings() ?: return RepoResult.Error("Setup not found")
        if (!PinSecurityManager.verifyPin(currentPin, current.pinSalt, current.pinHash)) {
            return RepoResult.Error("Current PIN is incorrect")
        }
        if (!PinSecurityManager.isValidPinFormat(newPin)) {
            return RepoResult.Error("New PIN must be 4 to 6 digits")
        }
        val hashed = PinSecurityManager.hashPin(newPin)
        dao.upsertSettings(
            current.copy(pinHash = hashed.hash, pinSalt = hashed.salt, updatedAt = System.currentTimeMillis())
        )
        return RepoResult.Success(Unit)
    }

    suspend fun verifyPin(pin: String): Boolean {
        val current = dao.getSettings() ?: return false
        return PinSecurityManager.verifyPin(pin, current.pinSalt, current.pinHash)
    }

    /**
     * Links or verifies a Google identity (`sub`) against the single local owner profile.
     * - Existing local data can NEVER be accessed by a different Google account.
     * - If onboarding is complete and a PIN is set, linking a NEW Google account requires the current Owner PIN.
     * - Never wipes or replaces local records.
     */
    suspend fun linkGoogleAccount(
        sub: String,
        email: String,
        displayName: String,
        currentPinIfRequired: String = ""
    ): RepoResult<Unit> {
        val cleanSub = sub.trim()
        if (cleanSub.isBlank()) return RepoResult.Error("Invalid Google account identifier")
        val current = dao.getSettings() ?: AppSettings()
        if (current.linkedGoogleSub.isNotBlank() && current.linkedGoogleSub != cleanSub) {
            val masked = current.linkedGoogleEmail.ifBlank { "linked owner account" }
            return RepoResult.Error(
                "This device's ledger belongs to another Google account ($masked). Switching accounts is blocked."
            )
        }
        val needsPinCheck = current.onboardingCompleted &&
            current.pinHash.isNotBlank() &&
            current.linkedGoogleSub.isBlank()
        if (needsPinCheck && !PinSecurityManager.verifyPin(currentPinIfRequired, current.pinSalt, current.pinHash)) {
            return RepoResult.Error("Enter your current Owner PIN to link this Google account")
        }
        dao.upsertSettings(
            current.copy(
                linkedGoogleSub = cleanSub,
                linkedGoogleEmail = email.trim(),
                linkedGoogleDisplayName = displayName.trim(),
                contactEmail = current.contactEmail.ifBlank { email.trim() },
                ownerName = current.ownerName.ifBlank { displayName.trim() },
                updatedAt = System.currentTimeMillis()
            )
        )
        return RepoResult.Success(Unit)
    }

    suspend fun unlinkGoogleAccount(currentPin: String): RepoResult<Unit> {
        val current = dao.getSettings() ?: return RepoResult.Error("Setup not found")
        if (current.pinHash.isNotBlank() && !PinSecurityManager.verifyPin(currentPin, current.pinSalt, current.pinHash)) {
            return RepoResult.Error("Current PIN is incorrect")
        }
        dao.upsertSettings(
            current.copy(
                linkedGoogleSub = "",
                linkedGoogleEmail = "",
                linkedGoogleDisplayName = "",
                updatedAt = System.currentTimeMillis()
            )
        )
        return RepoResult.Success(Unit)
    }

    suspend fun updateOnDeviceAiOptIn(enabled: Boolean) {
        val current = dao.getSettings() ?: AppSettings()
        dao.upsertSettings(
            current.copy(onDeviceAiOptIn = enabled, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun updateVoiceLanguage(langTag: String) {
        val normalized = if (langTag == "en-IN") "en-IN" else "ta-IN"
        val current = dao.getSettings() ?: AppSettings()
        dao.upsertSettings(
            current.copy(voiceLangCode = normalized, updatedAt = System.currentTimeMillis())
        )
    }

    // --- Vehicles ---
    suspend fun saveVehicle(vehicle: Vehicle): RepoResult<Long> {
        val cleanReg = vehicle.regNumber.trim().uppercase()
        if (cleanReg.isBlank()) return RepoResult.Error("Registration number is required")
        return try {
            val id = if (vehicle.id == 0L) {
                dao.insertVehicle(vehicle.copy(regNumber = cleanReg, nickname = vehicle.nickname.trim()))
            } else {
                dao.updateVehicle(vehicle.copy(regNumber = cleanReg, nickname = vehicle.nickname.trim()))
                vehicle.id
            }
            RepoResult.Success(id)
        } catch (_: Exception) {
            RepoResult.Error("A vehicle with registration $cleanReg already exists")
        }
    }

    suspend fun vehicleLinkCount(id: Long): Int =
        dao.countTravelJobsByVehicle(id) +
            dao.countMaterialLoadsByVehicle(id) +
            dao.countExpensesByVehicle(id) +
            dao.countDocumentsByVehicle(id)

    suspend fun deleteOrArchiveVehicle(id: Long, forceArchive: Boolean): RepoResult<Boolean> {
        val vehicle = dao.getVehicleById(id) ?: return RepoResult.Error("Vehicle not found")
        val links = vehicleLinkCount(id)
        return if (forceArchive || links > 0) {
            dao.updateVehicle(vehicle.copy(isArchived = !vehicle.isArchived))
            RepoResult.Success(false) // archived/restored
        } else {
            dao.deleteVehicleById(id)
            RepoResult.Success(true) // deleted
        }
    }

    // --- Drivers ---
    suspend fun saveDriver(driver: Driver): RepoResult<Long> {
        if (driver.name.isBlank()) return RepoResult.Error("Driver name is required")
        val clean = driver.copy(name = driver.name.trim(), phone = driver.phone.trim())
        val id = if (clean.id == 0L) dao.insertDriver(clean) else {
            dao.updateDriver(clean); clean.id
        }
        return RepoResult.Success(id)
    }

    suspend fun driverLinkCount(id: Long): Int =
        dao.countTravelJobsByDriver(id) +
            dao.countMaterialLoadsByDriver(id) +
            dao.countExpensesByDriver(id)

    suspend fun deleteOrArchiveDriver(id: Long, forceArchive: Boolean): RepoResult<Boolean> {
        val d = dao.getAllDrivers().firstOrNull { it.id == id } ?: return RepoResult.Error("Driver not found")
        return if (forceArchive || driverLinkCount(id) > 0) {
            dao.updateDriver(d.copy(isArchived = !d.isArchived))
            RepoResult.Success(false)
        } else {
            dao.deleteDriverById(id)
            RepoResult.Success(true)
        }
    }

    // --- Customers ---
    suspend fun saveCustomer(customer: Customer): RepoResult<Long> {
        if (customer.name.isBlank()) return RepoResult.Error("Customer name is required")
        val clean = customer.copy(
            name = customer.name.trim(),
            phone = customer.phone.trim(),
            town = customer.town.trim()
        )
        val id = if (clean.id == 0L) dao.insertCustomer(clean) else {
            dao.updateCustomer(clean); clean.id
        }
        return RepoResult.Success(id)
    }

    suspend fun customerLinkCount(id: Long): Int =
        dao.countTravelJobsByCustomer(id) +
            dao.countMaterialLoadsByCustomer(id) +
            dao.countCustomerPayments(id)

    suspend fun deleteOrArchiveCustomer(id: Long, forceArchive: Boolean): RepoResult<Boolean> {
        val c = dao.getAllCustomers().firstOrNull { it.id == id } ?: return RepoResult.Error("Customer not found")
        return if (forceArchive || customerLinkCount(id) > 0) {
            dao.updateCustomer(c.copy(isArchived = !c.isArchived))
            RepoResult.Success(false)
        } else {
            dao.deleteCustomerById(id)
            RepoResult.Success(true)
        }
    }

    // --- Suppliers ---
    suspend fun saveSupplier(supplier: Supplier): RepoResult<Long> {
        if (supplier.name.isBlank()) return RepoResult.Error("Supplier name is required")
        val clean = supplier.copy(
            name = supplier.name.trim(),
            phone = supplier.phone.trim(),
            town = supplier.town.trim()
        )
        val id = if (clean.id == 0L) dao.insertSupplier(clean) else {
            dao.updateSupplier(clean); clean.id
        }
        return RepoResult.Success(id)
    }

    suspend fun supplierLinkCount(id: Long): Int =
        dao.countMaterialLoadsBySupplier(id) + dao.countSupplierPayments(id)

    suspend fun deleteOrArchiveSupplier(id: Long, forceArchive: Boolean): RepoResult<Boolean> {
        val s = dao.getAllSuppliers().firstOrNull { it.id == id } ?: return RepoResult.Error("Supplier not found")
        return if (forceArchive || supplierLinkCount(id) > 0) {
            dao.updateSupplier(s.copy(isArchived = !s.isArchived))
            RepoResult.Success(false)
        } else {
            dao.deleteSupplierById(id)
            RepoResult.Success(true)
        }
    }

    // --- Travel Jobs (with optional inline advance payment) ---
    suspend fun saveTravelJob(
        job: TravelJob,
        advanceAmountPaise: Long = 0L,
        advanceMode: PaymentMode = PaymentMode.CASH,
        advanceRef: String = ""
    ): RepoResult<Long> {
        if (job.pickupLocation.isBlank() || job.destination.isBlank()) {
            return RepoResult.Error("Pickup and destination are required")
        }
        if (job.customerNameSnapshot.isBlank()) {
            return RepoResult.Error("Customer name is required")
        }
        if (job.agreedFarePaise <= 0L) {
            return RepoResult.Error("Agreed fare must be greater than ₹0")
        }
        if (job.endDate < job.jobDate) {
            return RepoResult.Error("End date cannot be before start date")
        }
        if (advanceAmountPaise < 0L) return RepoResult.Error("Advance cannot be negative")
        if (advanceAmountPaise > job.agreedFarePaise) {
            return RepoResult.Error("Initial advance cannot exceed agreed fare; record extra as party credit in Ledger")
        }
        return try {
            val savedId = db.withTransaction {
                val now = System.currentTimeMillis()
                val jobId = if (job.id == 0L) {
                    dao.insertTravelJob(job.copy(createdAt = now, updatedAt = now))
                } else {
                    dao.updateTravelJob(job.copy(updatedAt = now))
                    job.id
                }
                if (advanceAmountPaise > 0L && job.customerId != null) {
                    val paymentId = dao.insertPayment(
                        PaymentRecord(
                            partyType = PartyType.CUSTOMER.name,
                            partyId = job.customerId,
                            paymentDate = job.jobDate,
                            amountPaise = advanceAmountPaise,
                            mode = advanceMode.name,
                            reference = advanceRef.trim(),
                            notes = "Advance for travel #${jobId}: ${job.pickupLocation} → ${job.destination}",
                            isBulkSettlement = false
                        )
                    )
                    dao.insertAllocation(
                        PaymentAllocation(
                            paymentId = paymentId,
                            jobType = JobType.TRAVEL.name,
                            jobId = jobId,
                            amountPaise = advanceAmountPaise
                        )
                    )
                }
                jobId
            }
            RepoResult.Success(savedId)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not save travel job")
        }
    }

    suspend fun deleteTravelJob(id: Long): RepoResult<Unit> {
        return try {
            db.withTransaction {
                dao.deleteAllocationsForJob(JobType.TRAVEL.name, id)
                dao.deleteTravelJobById(id)
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not delete travel job")
        }
    }

    // --- Material Loads ---
    suspend fun saveMaterialLoad(
        load: MaterialLoad,
        advanceAmountPaise: Long = 0L,
        advanceMode: PaymentMode = PaymentMode.CASH,
        advanceRef: String = ""
    ): RepoResult<Long> {
        if (load.materialName.isBlank()) return RepoResult.Error("Material product name is required")
        if (load.quantityMilli <= 0L) return RepoResult.Error("Quantity must be greater than zero")
        if (load.destinationSite.isBlank()) return RepoResult.Error("Destination town/site is required")
        if (load.purchaseTotalPaise < 0L || load.saleTotalPaise < 0L || load.transportChargePaise < 0L) {
            return RepoResult.Error("Amounts cannot be negative")
        }
        if (load.customerInvoicePaise <= 0L) {
            return RepoResult.Error("Sale total or transport charge must be greater than ₹0")
        }
        if (advanceAmountPaise > load.customerInvoicePaise) {
            return RepoResult.Error("Advance cannot exceed invoice total")
        }
        return try {
            val savedId = db.withTransaction {
                val now = System.currentTimeMillis()
                val loadId = if (load.id == 0L) {
                    dao.insertMaterialLoad(load.copy(createdAt = now, updatedAt = now))
                } else {
                    dao.updateMaterialLoad(load.copy(updatedAt = now))
                    load.id
                }
                if (advanceAmountPaise > 0L && load.customerId != null) {
                    val paymentId = dao.insertPayment(
                        PaymentRecord(
                            partyType = PartyType.CUSTOMER.name,
                            partyId = load.customerId,
                            paymentDate = load.loadDate,
                            amountPaise = advanceAmountPaise,
                            mode = advanceMode.name,
                            reference = advanceRef.trim(),
                            notes = "Advance for material #${loadId}: ${load.materialName}",
                            isBulkSettlement = false
                        )
                    )
                    dao.insertAllocation(
                        PaymentAllocation(
                            paymentId = paymentId,
                            jobType = JobType.MATERIAL.name,
                            jobId = loadId,
                            amountPaise = advanceAmountPaise
                        )
                    )
                }
                loadId
            }
            RepoResult.Success(savedId)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not save material load")
        }
    }

    suspend fun deleteMaterialLoad(id: Long): RepoResult<Unit> {
        return try {
            db.withTransaction {
                dao.deleteAllocationsForJob(JobType.MATERIAL.name, id)
                dao.deleteMaterialLoadById(id)
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not delete material load")
        }
    }

    /**
     * Records a party payment with either:
     *  - Specific single-job allocation (prevents overallocating beyond that job's outstanding balance)
     *  - FIFO bulk settlement across oldest outstanding COMPLETED jobs (overpayment saved as credit)
     *  - Unallocated advance/credit (no job allocation)
     * Prevents accidental duplicate payment with identical party/date/amount/reference.
     */
    suspend fun recordPayment(
        partyType: PartyType,
        partyId: Long,
        paymentDate: String,
        amountPaise: Long,
        mode: PaymentMode,
        reference: String,
        notes: String,
        isBulkSettlement: Boolean,
        specificJobType: JobType? = null,
        specificJobId: Long? = null,
        allowDuplicate: Boolean = false
    ): RepoResult<Long> {
        if (amountPaise <= 0L) return RepoResult.Error("Payment amount must be greater than ₹0")
        val cleanRef = reference.trim()
        return try {
            val resultId = db.withTransaction {
                if (!allowDuplicate && cleanRef.isNotEmpty()) {
                    val dup = dao.findDuplicatePayment(partyType.name, partyId, paymentDate, amountPaise, cleanRef)
                    if (dup != null) {
                        throw IllegalStateException("Duplicate payment detected with reference '$cleanRef'")
                    }
                }
                val paymentId = dao.insertPayment(
                    PaymentRecord(
                        partyType = partyType.name,
                        partyId = partyId,
                        paymentDate = paymentDate,
                        amountPaise = amountPaise,
                        mode = mode.name,
                        reference = cleanRef,
                        notes = notes.trim(),
                        isBulkSettlement = isBulkSettlement
                    )
                )

                val travelJobs = dao.getAllTravelJobs()
                val materialLoads = dao.getAllMaterialLoads()
                val payments = dao.getAllPayments()
                val allocations = dao.getAllAllocations()

                if (specificJobType != null && specificJobId != null) {
                    val alreadyAllocated = allocations
                        .filter { it.jobType == specificJobType.name && it.jobId == specificJobId }
                        .filter { pAlloc ->
                            payments.any { it.id == pAlloc.paymentId && it.partyType == partyType.name }
                        }
                        .sumOf { it.amountPaise }
                    val invoiceTotal = when {
                        partyType == PartyType.CUSTOMER && specificJobType == JobType.TRAVEL ->
                            travelJobs.firstOrNull { it.id == specificJobId }?.agreedFarePaise ?: 0L
                        partyType == PartyType.CUSTOMER && specificJobType == JobType.MATERIAL ->
                            materialLoads.firstOrNull { it.id == specificJobId }?.customerInvoicePaise ?: 0L
                        partyType == PartyType.SUPPLIER && specificJobType == JobType.MATERIAL ->
                            materialLoads.firstOrNull { it.id == specificJobId }?.purchaseTotalPaise ?: 0L
                        else -> 0L
                    }
                    val maxAllocatable = (invoiceTotal - alreadyAllocated).coerceAtLeast(0L)
                    if (amountPaise > maxAllocatable) {
                        throw IllegalStateException("Amount exceeds job outstanding balance; use bulk settlement to keep excess as credit")
                    }
                    dao.insertAllocation(
                        PaymentAllocation(
                            paymentId = paymentId,
                            jobType = specificJobType.name,
                            jobId = specificJobId,
                            amountPaise = amountPaise
                        )
                    )
                } else if (isBulkSettlement) {
                    val invoices = when (partyType) {
                        PartyType.CUSTOMER -> FinanceCalculator.buildCustomerInvoices(
                            partyId, travelJobs, materialLoads, allocations, payments
                        )
                        PartyType.SUPPLIER -> FinanceCalculator.buildSupplierInvoices(
                            partyId, materialLoads, allocations, payments
                        )
                    }
                    val (planned, _) = FinanceCalculator.planFifoAllocations(amountPaise, invoices)
                    planned.forEach { (inv, allocPaise) ->
                        dao.insertAllocation(
                            PaymentAllocation(
                                paymentId = paymentId,
                                jobType = inv.jobType.name,
                                jobId = inv.jobId,
                                amountPaise = allocPaise
                            )
                        )
                    }
                }
                paymentId
            }
            RepoResult.Success(resultId)
        } catch (e: IllegalStateException) {
            RepoResult.Error(e.message ?: "Payment validation failed")
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not save payment")
        }
    }

    suspend fun deletePayment(paymentId: Long): RepoResult<Unit> {
        return try {
            db.withTransaction {
                dao.deleteAllocationsByPayment(paymentId)
                dao.deletePaymentById(paymentId)
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not delete payment")
        }
    }

    // --- Expenses ---
    suspend fun saveExpense(expense: Expense): RepoResult<Long> {
        if (expense.amountPaise <= 0L) return RepoResult.Error("Expense amount must be greater than ₹0")
        val now = System.currentTimeMillis()
        val id = if (expense.id == 0L) {
            dao.insertExpense(expense.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateExpense(expense.copy(updatedAt = now))
            expense.id
        }
        return RepoResult.Success(id)
    }

    suspend fun deleteExpense(id: Long) {
        dao.deleteExpenseById(id)
    }

    // --- Documents ---
    suspend fun saveDocument(doc: VehicleDocument): RepoResult<Long> {
        if (doc.vehicleId <= 0L) return RepoResult.Error("Select a vehicle")
        if (doc.expiryDate.isBlank()) return RepoResult.Error("Expiry date is required")
        val now = System.currentTimeMillis()
        val id = if (doc.id == 0L) {
            dao.insertDocument(doc.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateDocument(doc.copy(updatedAt = now))
            doc.id
        }
        return RepoResult.Success(id)
    }

    suspend fun deleteDocument(id: Long) {
        dao.deleteDocumentById(id)
    }

    // --- Maintenance Logs (optional atomic linked expense to avoid double counting) ---
    suspend fun saveMaintenanceLog(
        log: MaintenanceLog,
        alsoRecordExpense: Boolean,
        paymentMode: PaymentMode = PaymentMode.CASH
    ): RepoResult<Long> {
        if (log.title.isBlank()) return RepoResult.Error("Service title is required")
        return try {
            val savedId = db.withTransaction {
                var expId = log.linkedExpenseId
                if (alsoRecordExpense && log.costPaise > 0L) {
                    val exp = Expense(
                        id = expId ?: 0L,
                        expenseDate = log.serviceDate,
                        vehicleId = log.vehicleId,
                        category = "MAINTENANCE",
                        amountPaise = log.costPaise,
                        paymentMode = paymentMode.name,
                        notes = "Service: ${log.title}${if (log.workshopName.isNotBlank()) " @ ${log.workshopName}" else ""}"
                    )
                    expId = if (exp.id == 0L) dao.insertExpense(exp) else {
                        dao.updateExpense(exp); exp.id
                    }
                }
                val toSave = log.copy(linkedExpenseId = expId)
                if (toSave.id == 0L) dao.insertMaintenanceLog(toSave) else {
                    dao.updateMaintenanceLog(toSave); toSave.id
                }
            }
            RepoResult.Success(savedId)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "Could not save maintenance log")
        }
    }

    suspend fun deleteMaintenanceLog(id: Long) {
        dao.deleteMaintenanceLogById(id)
    }

    // --- Snapshot for backup/restore ---
    suspend fun exportSnapshot(): BackupSnapshot {
        val s = dao.getSettings()
        return BackupSnapshot(
            businessName = s?.businessName ?: "",
            businessType = s?.businessType ?: BusinessType.BOTH.name,
            ownerName = s?.ownerName ?: "",
            contactPhone = s?.contactPhone ?: "",
            contactEmail = s?.contactEmail ?: "",
            businessAddress = s?.businessAddress ?: "",
            gstin = s?.gstin ?: "",
            currencyCode = s?.currencyCode ?: "INR",
            remindersEnabledGlobal = s?.remindersEnabledGlobal ?: true,
            defaultReminderDaysCsv = s?.defaultReminderDaysCsv ?: "30,15,7",
            language = s?.language ?: AppLanguage.ENGLISH.code,
            weekStartsMonday = s?.weekStartsMonday ?: true,
            voiceLangCode = s?.voiceLangCode ?: "ta-IN",
            onDeviceAiOptIn = s?.onDeviceAiOptIn ?: false,
            vehicles = dao.getAllVehicles(),
            drivers = dao.getAllDrivers(),
            customers = dao.getAllCustomers(),
            suppliers = dao.getAllSuppliers(),
            travelJobs = dao.getAllTravelJobs(),
            materialLoads = dao.getAllMaterialLoads(),
            payments = dao.getAllPayments(),
            allocations = dao.getAllAllocations(),
            expenses = dao.getAllExpenses(),
            documents = dao.getAllDocuments(),
            maintenanceLogs = dao.getAllMaintenanceLogs()
        )
    }

    /**
     * Atomically replaces all business records from a validated BackupSnapshot.
     * Existing owner PIN hash and salt are ALWAYS preserved!
     */
    suspend fun restoreSnapshot(snapshot: BackupSnapshot): RepoResult<Unit> {
        return try {
            db.withTransaction {
                dao.clearAllocations()
                dao.clearPayments()
                dao.clearMaintenanceLogs()
                dao.clearDocuments()
                dao.clearExpenses()
                dao.clearMaterialLoads()
                dao.clearTravelJobs()
                dao.clearSuppliers()
                dao.clearCustomers()
                dao.clearDrivers()
                dao.clearVehicles()

                val existingSettings = dao.getSettings()
                if (existingSettings != null) {
                    dao.upsertSettings(
                        existingSettings.copy(
                            businessName = snapshot.businessName.ifBlank { existingSettings.businessName },
                            businessType = snapshot.businessType.ifBlank { existingSettings.businessType },
                            ownerName = snapshot.ownerName.ifBlank { existingSettings.ownerName },
                            contactPhone = snapshot.contactPhone.ifBlank { existingSettings.contactPhone },
                            contactEmail = snapshot.contactEmail.ifBlank { existingSettings.contactEmail },
                            businessAddress = snapshot.businessAddress.ifBlank { existingSettings.businessAddress },
                            gstin = snapshot.gstin.ifBlank { existingSettings.gstin },
                            currencyCode = snapshot.currencyCode.ifBlank { "INR" },
                            remindersEnabledGlobal = snapshot.remindersEnabledGlobal,
                            defaultReminderDaysCsv = snapshot.defaultReminderDaysCsv.ifBlank { "30,15,7" },
                            language = snapshot.language.ifBlank { existingSettings.language },
                            weekStartsMonday = snapshot.weekStartsMonday,
                            voiceLangCode = snapshot.voiceLangCode.ifBlank { existingSettings.voiceLangCode },
                            onDeviceAiOptIn = snapshot.onDeviceAiOptIn,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                snapshot.vehicles.forEach { dao.insertVehicle(it) }
                snapshot.drivers.forEach { dao.insertDriver(it) }
                snapshot.customers.forEach { dao.insertCustomer(it) }
                snapshot.suppliers.forEach { dao.insertSupplier(it) }
                snapshot.travelJobs.forEach { dao.insertTravelJob(it) }
                snapshot.materialLoads.forEach { dao.insertMaterialLoad(it) }
                snapshot.payments.forEach { dao.insertPayment(it) }
                snapshot.allocations.forEach { dao.insertAllocation(it) }
                snapshot.expenses.forEach { dao.insertExpense(it) }
                snapshot.documents.forEach { dao.insertDocument(it) }
                snapshot.maintenanceLogs.forEach { dao.insertMaintenanceLog(it) }
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error("Restore failed: ${e.message}")
        }
    }

    suspend fun clearAllBusinessRecordsKeepSettings() {
        db.withTransaction {
            dao.clearAllocations()
            dao.clearPayments()
            dao.clearMaintenanceLogs()
            dao.clearDocuments()
            dao.clearExpenses()
            dao.clearMaterialLoads()
            dao.clearTravelJobs()
            dao.clearSuppliers()
            dao.clearCustomers()
            dao.clearDrivers()
            dao.clearVehicles()
        }
    }
}

data class BackupSnapshot(
    val businessName: String,
    val businessType: String,
    val ownerName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val businessAddress: String = "",
    val gstin: String = "",
    val currencyCode: String = "INR",
    val remindersEnabledGlobal: Boolean = true,
    val defaultReminderDaysCsv: String = "30,15,7",
    val language: String,
    val weekStartsMonday: Boolean,
    val voiceLangCode: String = "ta-IN",
    val onDeviceAiOptIn: Boolean = false,
    val vehicles: List<Vehicle>,
    val drivers: List<Driver>,
    val customers: List<Customer>,
    val suppliers: List<Supplier>,
    val travelJobs: List<TravelJob>,
    val materialLoads: List<MaterialLoad>,
    val payments: List<PaymentRecord>,
    val allocations: List<PaymentAllocation>,
    val expenses: List<Expense>,
    val documents: List<VehicleDocument>,
    val maintenanceLogs: List<MaintenanceLog>
)
