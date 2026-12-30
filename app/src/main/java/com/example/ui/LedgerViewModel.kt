package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VehicleLedgerApp
import com.example.data.AppSettings
import com.example.data.BackupManager
import com.example.data.BackupSnapshot
import com.example.data.BookingConflict
import com.example.data.Customer
import com.example.data.Driver
import com.example.data.ExcelExportManager
import com.example.data.Expense
import com.example.data.FinanceCalculator
import com.example.data.LedgerRepository
import com.example.data.MaintenanceLog
import com.example.data.MaterialLoad
import com.example.data.PartyBalanceSummary
import com.example.data.PartyInvoiceItem
import com.example.data.PaymentAllocation
import com.example.data.PaymentRecord
import com.example.data.PeriodFinancialReport
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.data.VehicleDocument
import com.example.data.XlsxWorkbookWriter
import com.example.data.toAppLanguage
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.DateUtil
import com.example.domain.JobType
import com.example.ai.OnDeviceAiManager
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LedgerUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val settings: AppSettings? = null,
    val isUnlocked: Boolean = false,
    val vehicles: List<Vehicle> = emptyList(),
    val drivers: List<Driver> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val travelJobs: List<TravelJob> = emptyList(),
    val materialLoads: List<MaterialLoad> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val allocations: List<PaymentAllocation> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val documents: List<VehicleDocument> = emptyList(),
    val maintenanceLogs: List<MaintenanceLog> = emptyList()
) {
    val language: AppLanguage
        get() = settings?.language?.toAppLanguage() ?: AppLanguage.ENGLISH

    val isOnboardingCompleted: Boolean
        get() = settings?.onboardingCompleted == true

    val activeVehicles: List<Vehicle> get() = vehicles.filter { !it.isArchived }
    val activeDrivers: List<Driver> get() = drivers.filter { !it.isArchived }
    val activeCustomers: List<Customer> get() = customers.filter { !it.isArchived }
    val activeSuppliers: List<Supplier> get() = suppliers.filter { !it.isArchived }

    val vehicleMap: Map<Long, Vehicle> get() = vehicles.associateBy { it.id }
    val driverMap: Map<Long, Driver> get() = drivers.associateBy { it.id }
    val customerMap: Map<Long, Customer> get() = customers.associateBy { it.id }
    val supplierMap: Map<Long, Supplier> get() = suppliers.associateBy { it.id }

    fun customerSummary(customerId: Long, asOfDate: String? = null): PartyBalanceSummary =
        FinanceCalculator.computePartySummary(
            PartyType.CUSTOMER, customerId, travelJobs, materialLoads, payments, allocations, asOfDate
        )

    fun supplierSummary(supplierId: Long, asOfDate: String? = null): PartyBalanceSummary =
        FinanceCalculator.computePartySummary(
            PartyType.SUPPLIER, supplierId, travelJobs, materialLoads, payments, allocations, asOfDate
        )

    fun allocatedForJob(jobType: JobType, jobId: Long, partyType: PartyType): Long {
        val validPaymentIds = payments.filter { it.partyType == partyType.name }.map { it.id }.toSet()
        return allocations
            .filter { it.paymentId in validPaymentIds && it.jobType == jobType.name && it.jobId == jobId }
            .sumOf { it.amountPaise }
    }

    fun checkConflicts(
        vehicleId: Long?,
        driverId: Long?,
        startDate: String,
        endDate: String,
        startTime: String?,
        endTime: String?,
        excludeJobType: JobType? = null,
        excludeJobId: Long? = null
    ): List<BookingConflict> = FinanceCalculator.findConflicts(
        vehicleId, driverId, startDate, endDate, startTime, endTime,
        excludeJobType, excludeJobId, travelJobs, materialLoads
    )

    fun reportFor(startDate: String, endDate: String): PeriodFinancialReport =
        FinanceCalculator.generatePeriodReport(
            startDate, endDate, vehicles, drivers, customers, suppliers,
            travelJobs, materialLoads, payments, allocations, expenses
        )

    fun dueDocuments(withinDays: Int = 30, todayIso: String = DateUtil.todayIso()): List<Pair<VehicleDocument, Int>> =
        documents
            .map { doc -> doc to FinanceCalculator.docDaysRemaining(doc.expiryDate, todayIso) }
            .filter { (_, days) -> days <= withinDays }
            .sortedBy { (_, days) -> days }
}

private data class CoreRecords(
    val settings: AppSettings?,
    val vehicles: List<Vehicle>,
    val drivers: List<Driver>,
    val customers: List<Customer>,
    val suppliers: List<Supplier>
)

private data class WorkRecords(
    val travelJobs: List<TravelJob>,
    val materialLoads: List<MaterialLoad>,
    val payments: List<PaymentRecord>,
    val allocations: List<PaymentAllocation>
)

private data class AssetRecords(
    val expenses: List<Expense>,
    val documents: List<VehicleDocument>,
    val maintenanceLogs: List<MaintenanceLog>
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VehicleLedgerApp
    val repository: LedgerRepository = app.container.repository
    val receiptStorage = app.container.receiptStorage
    private val reminderScheduler = app.container.reminderScheduler
    val onDeviceAiManager = OnDeviceAiManager(app.applicationContext)

    override fun onCleared() {
        super.onCleared()
        onDeviceAiManager.close()
    }

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val coreFlow = combine(
        repository.settingsFlow,
        repository.vehiclesFlow,
        repository.driversFlow,
        repository.customersFlow,
        repository.suppliersFlow
    ) { s, v, d, c, sup -> CoreRecords(s, v, d, c, sup) }

    private val workFlow = combine(
        repository.travelJobsFlow,
        repository.materialLoadsFlow,
        repository.paymentsFlow,
        repository.allocationsFlow
    ) { t, m, p, a -> WorkRecords(t, m, p, a) }

    private val assetFlow = combine(
        repository.expensesFlow,
        repository.documentsFlow,
        repository.maintenanceLogsFlow
    ) { e, doc, ml -> AssetRecords(e, doc, ml) }

    private val _retryTrigger = MutableStateFlow(0)

    fun retryLoad() {
        _retryTrigger.value += 1
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<LedgerUiState> = _retryTrigger.flatMapLatest {
        combine(
            coreFlow,
            workFlow,
            assetFlow,
            _isUnlocked
        ) { core, work, asset, unlocked ->
            LedgerUiState(
                isLoading = false,
                loadError = null,
                settings = core.settings,
                isUnlocked = unlocked,
                vehicles = core.vehicles,
                drivers = core.drivers,
                customers = core.customers,
                suppliers = core.suppliers,
                travelJobs = work.travelJobs,
                materialLoads = work.materialLoads,
                payments = work.payments,
                allocations = work.allocations,
                expenses = asset.expenses,
                documents = asset.documents,
                maintenanceLogs = asset.maintenanceLogs
            )
        }.catch { err ->
            emit(
                LedgerUiState(
                    isLoading = false,
                    loadError = err.message ?: "Database initialization failed. Please retry."
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LedgerUiState(isLoading = true)
    )

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    fun lockApp() {
        _isUnlocked.value = false
    }

    fun tryUnlock(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.verifyPin(pin)
            if (ok) _isUnlocked.value = true
            onResult(ok)
        }
    }

    fun tryUnlockWithGoogleSub(sub: String): Boolean {
        val linked = uiState.value.settings?.linkedGoogleSub.orEmpty()
        val ok = linked.isNotBlank() && linked == sub.trim()
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun completeOnboarding(
        businessName: String,
        businessType: BusinessType,
        ownerName: String,
        pin: String,
        language: AppLanguage,
        initialVehicles: List<Vehicle>,
        initialDrivers: List<Driver>,
        onResult: (RepoResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.completeOnboarding(
                businessName, businessType, ownerName, pin, language, initialVehicles, initialDrivers
            )
            if (res is RepoResult.Success) {
                _isUnlocked.value = true
                emitMessage("Welcome to Kanakify!")
            }
            onResult(res)
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.updateSettings(language = language)
            val state = uiState.value
            if (state.settings?.remindersEnabledGlobal != false) {
                val vMap = state.vehicleMap
                state.documents.filter { it.reminderEnabled }.forEach { d ->
                    reminderScheduler.rescheduleForDocument(
                        d,
                        vMap[d.vehicleId]?.regNumber ?: if (language == AppLanguage.TAMIL) "வாகனம்" else "Vehicle",
                        languageCode = language.code
                    )
                }
            }
        }
    }

    fun updateVoiceLanguage(langTag: String) {
        viewModelScope.launch {
            repository.updateVoiceLanguage(langTag)
        }
    }

    fun updateOnDeviceAiOptIn(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateOnDeviceAiOptIn(enabled)
        }
    }

    fun linkGoogleAccount(
        sub: String,
        email: String,
        displayName: String,
        currentPinIfRequired: String = "",
        onResult: (RepoResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.linkGoogleAccount(sub, email, displayName, currentPinIfRequired)
            if (res is RepoResult.Success) {
                emitMessage(
                    if (uiState.value.language == AppLanguage.TAMIL)
                        "Google கணக்கு இணைக்கப்பட்டது"
                    else
                        "Google account linked"
                )
            } else if (res is RepoResult.Error) {
                emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun unlinkGoogleAccount(currentPin: String, onResult: (RepoResult<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repository.unlinkGoogleAccount(currentPin)
            if (res is RepoResult.Success) {
                emitMessage(
                    if (uiState.value.language == AppLanguage.TAMIL)
                        "Google கணக்கு பிரிக்கப்பட்டது"
                    else
                        "Google account unlinked"
                )
            } else if (res is RepoResult.Error) {
                emitMessage(res.message)
            }
            onResult(res)
        }
    }

    fun updateBusinessProfile(name: String, type: BusinessType, weekStartsMonday: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(businessName = name, businessType = type, weekStartsMonday = weekStartsMonday)
            emitMessage("Settings saved")
        }
    }

    fun saveOwnerProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        companyLogoPath: String,
        contactPhone: String,
        contactEmail: String,
        businessAddress: String,
        gstin: String,
        onDone: (RepoResult<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateOwnerProfile(
                ownerName, businessName, businessType, companyLogoPath,
                contactPhone, contactEmail, businessAddress, gstin
            )
            if (res is RepoResult.Success) emitMessage("Profile saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun updateReminderPreferences(enabledGlobal: Boolean, defaultDaysCsv: String) {
        viewModelScope.launch {
            repository.updateReminderPreferences(enabledGlobal, defaultDaysCsv)
            val state = uiState.value
            val vMap = state.vehicleMap
            if (!enabledGlobal) {
                state.documents.forEach { reminderScheduler.cancelForDocument(it.id) }
                emitMessage("Global reminders paused")
            } else {
                val lang = state.language.code
                state.documents.filter { it.reminderEnabled }.forEach { d ->
                    reminderScheduler.rescheduleForDocument(
                        d,
                        vMap[d.vehicleId]?.regNumber ?: if (lang == "ta") "வாகனம்" else "Vehicle",
                        languageCode = lang
                    )
                }
                emitMessage("Reminder preferences updated")
            }
        }
    }

    fun changePin(currentPin: String, newPin: String, onResult: (RepoResult<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repository.changePin(currentPin, newPin)
            if (res is RepoResult.Success) emitMessage("PIN updated successfully")
            onResult(res)
        }
    }

    // --- Vehicles ---
    fun saveVehicle(vehicle: Vehicle, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveVehicle(vehicle)
            if (res is RepoResult.Success) emitMessage("Vehicle saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun checkVehicleLinks(id: Long, onResult: (Int) -> Unit) {
        viewModelScope.launch { onResult(repository.vehicleLinkCount(id)) }
    }

    fun deleteOrArchiveVehicle(id: Long, forceArchive: Boolean) {
        viewModelScope.launch {
            when (val res = repository.deleteOrArchiveVehicle(id, forceArchive)) {
                is RepoResult.Success -> emitMessage(if (res.value) "Vehicle deleted" else "Vehicle archive status updated")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Drivers ---
    fun saveDriver(driver: Driver, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveDriver(driver)
            if (res is RepoResult.Success) emitMessage("Driver saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun checkDriverLinks(id: Long, onResult: (Int) -> Unit) {
        viewModelScope.launch { onResult(repository.driverLinkCount(id)) }
    }

    fun deleteOrArchiveDriver(id: Long, forceArchive: Boolean) {
        viewModelScope.launch {
            when (val res = repository.deleteOrArchiveDriver(id, forceArchive)) {
                is RepoResult.Success -> emitMessage(if (res.value) "Driver deleted" else "Driver archive status updated")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Customers ---
    fun saveCustomer(customer: Customer, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveCustomer(customer)
            if (res is RepoResult.Success) emitMessage("Customer saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun checkCustomerLinks(id: Long, onResult: (Int) -> Unit) {
        viewModelScope.launch { onResult(repository.customerLinkCount(id)) }
    }

    fun deleteOrArchiveCustomer(id: Long, forceArchive: Boolean) {
        viewModelScope.launch {
            when (val res = repository.deleteOrArchiveCustomer(id, forceArchive)) {
                is RepoResult.Success -> emitMessage(if (res.value) "Customer deleted" else "Customer archive status updated")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Suppliers ---
    fun saveSupplier(supplier: Supplier, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveSupplier(supplier)
            if (res is RepoResult.Success) emitMessage("Supplier saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun checkSupplierLinks(id: Long, onResult: (Int) -> Unit) {
        viewModelScope.launch { onResult(repository.supplierLinkCount(id)) }
    }

    fun deleteOrArchiveSupplier(id: Long, forceArchive: Boolean) {
        viewModelScope.launch {
            when (val res = repository.deleteOrArchiveSupplier(id, forceArchive)) {
                is RepoResult.Success -> emitMessage(if (res.value) "Supplier deleted" else "Supplier archive status updated")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Travel Jobs ---
    fun saveTravelJob(
        job: TravelJob,
        advanceAmountPaise: Long = 0L,
        advanceMode: PaymentMode = PaymentMode.CASH,
        advanceRef: String = "",
        onDone: (RepoResult<Long>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveTravelJob(job, advanceAmountPaise, advanceMode, advanceRef)
            if (res is RepoResult.Success) emitMessage("Travel job saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun deleteTravelJob(id: Long) {
        viewModelScope.launch {
            when (val res = repository.deleteTravelJob(id)) {
                is RepoResult.Success -> emitMessage("Travel job deleted")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Material Loads ---
    fun saveMaterialLoad(
        load: MaterialLoad,
        advanceAmountPaise: Long = 0L,
        advanceMode: PaymentMode = PaymentMode.CASH,
        advanceRef: String = "",
        onDone: (RepoResult<Long>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveMaterialLoad(load, advanceAmountPaise, advanceMode, advanceRef)
            if (res is RepoResult.Success) emitMessage("Material load saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun deleteMaterialLoad(id: Long) {
        viewModelScope.launch {
            when (val res = repository.deleteMaterialLoad(id)) {
                is RepoResult.Success -> emitMessage("Material load deleted")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Payments ---
    fun recordPayment(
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
        onDone: (RepoResult<Long>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.recordPayment(
                partyType, partyId, paymentDate, amountPaise, mode, reference, notes,
                isBulkSettlement, specificJobType, specificJobId
            )
            if (res is RepoResult.Success) emitMessage("Payment recorded")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            when (val res = repository.deletePayment(paymentId)) {
                is RepoResult.Success -> emitMessage("Payment deleted & balances updated")
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // --- Expenses ---
    fun saveExpense(expense: Expense, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveExpense(expense)
            if (res is RepoResult.Success) emitMessage("Expense saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            receiptStorage.deleteIfOwned(expense.receiptImagePath)
            repository.deleteExpense(expense.id)
            emitMessage("Expense deleted")
        }
    }

    // --- Documents & Reminders ---
    fun saveDocument(doc: VehicleDocument, vehicleLabel: String, onDone: (RepoResult<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveDocument(doc)
            if (res is RepoResult.Success) {
                reminderScheduler.rescheduleForDocument(
                    doc.copy(id = res.value),
                    vehicleLabel,
                    languageCode = uiState.value.language.code
                )
                emitMessage("Document saved & reminders scheduled")
            } else if (res is RepoResult.Error) {
                emitMessage(res.message)
            }
            onDone(res)
        }
    }

    fun deleteDocument(docId: Long) {
        viewModelScope.launch {
            reminderScheduler.cancelForDocument(docId)
            repository.deleteDocument(docId)
            emitMessage("Document deleted")
        }
    }

    // --- Maintenance ---
    fun saveMaintenanceLog(
        log: MaintenanceLog,
        alsoRecordExpense: Boolean,
        paymentMode: PaymentMode,
        onDone: (RepoResult<Long>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveMaintenanceLog(log, alsoRecordExpense, paymentMode)
            if (res is RepoResult.Success) emitMessage("Service log saved")
            else if (res is RepoResult.Error) emitMessage(res.message)
            onDone(res)
        }
    }

    fun deleteMaintenanceLog(id: Long) {
        viewModelScope.launch {
            repository.deleteMaintenanceLog(id)
            emitMessage("Service log deleted")
        }
    }

    // --- Backup / Restore & Real Excel (.xlsx) Export ---
    fun buildJsonBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val snapshot = repository.exportSnapshot()
            onReady(BackupManager.toJson(snapshot))
        }
    }

    fun buildAllDataXlsx(
        startDateFilter: String = "1970-01-01",
        endDateFilter: String = "2100-12-31",
        filterLabel: String = "All Dates",
        onReady: (ByteArray) -> Unit
    ) {
        viewModelScope.launch {
            val snapshot = repository.exportSnapshot()
            val sheets = ExcelExportManager.buildAllDataWorkbook(
                snapshot, startDateFilter, endDateFilter, filterLabel
            )
            onReady(XlsxWorkbookWriter.writeToBytes(sheets))
        }
    }

    fun buildFilteredReportXlsx(
        report: PeriodFinancialReport,
        onReady: (ByteArray) -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val sheets = ExcelExportManager.buildFilteredReportWorkbook(
                businessName = state.settings?.businessName?.ifBlank { "Kanakify" } ?: "Kanakify",
                ownerName = state.settings?.ownerName ?: "",
                report = report,
                customers = state.customers,
                suppliers = state.suppliers
            )
            onReady(XlsxWorkbookWriter.writeToBytes(sheets))
        }
    }

    fun buildPartyStatementXlsx(
        partyType: PartyType,
        partyName: String,
        partyPhone: String,
        filterLabel: String,
        invoices: List<PartyInvoiceItem>,
        payments: List<PaymentRecord>,
        summary: PartyBalanceSummary,
        onReady: (ByteArray) -> Unit
    ) {
        viewModelScope.launch {
            val bizName = uiState.value.settings?.businessName?.ifBlank { "Kanakify" } ?: "Kanakify"
            val sheets = ExcelExportManager.buildPartyStatementWorkbook(
                bizName, partyType, partyName, partyPhone, filterLabel, invoices, payments, summary
            )
            onReady(XlsxWorkbookWriter.writeToBytes(sheets))
        }
    }

    fun buildAllJobsCsv(onReady: (String) -> Unit) {
        val state = uiState.value
        onReady(
            BackupManager.buildJobsCsv(
                state.travelJobs, state.materialLoads, state.vehicleMap, state.driverMap
            )
        )
    }

    fun restoreFromJson(rawJson: String, onDone: (RepoResult<Unit>) -> Unit) {
        viewModelScope.launch {
            when (val parsed = BackupManager.fromJson(rawJson)) {
                is RepoResult.Error -> {
                    emitMessage(parsed.message)
                    onDone(parsed)
                }
                is RepoResult.Success -> {
                    val res = repository.restoreSnapshot(parsed.value)
                    if (res is RepoResult.Success) {
                        val vMap = parsed.value.vehicles.associateBy { it.id }
                        val lang = parsed.value.language.ifBlank { uiState.value.language.code }
                        parsed.value.documents.forEach { d ->
                            reminderScheduler.rescheduleForDocument(
                                d,
                                vMap[d.vehicleId]?.displayLabel ?: if (lang == "ta") "வாகனம்" else "Vehicle",
                                languageCode = lang
                            )
                        }
                        emitMessage("Backup restored (PIN unchanged)")
                    } else if (res is RepoResult.Error) {
                        emitMessage(res.message)
                    }
                    onDone(res)
                }
            }
        }
    }
}
