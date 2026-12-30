package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    // --- Settings ---
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettings)

    // --- Vehicles ---
    @Query("SELECT * FROM vehicles ORDER BY isArchived ASC, regNumber ASC")
    fun observeVehicles(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicles ORDER BY id ASC")
    suspend fun getAllVehicles(): List<Vehicle>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun getVehicleById(id: Long): Vehicle?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVehicle(vehicle: Vehicle): Long

    @Update
    suspend fun updateVehicle(vehicle: Vehicle)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteVehicleById(id: Long)

    @Query("SELECT COUNT(*) FROM travel_jobs WHERE vehicleId = :vehicleId")
    suspend fun countTravelJobsByVehicle(vehicleId: Long): Int

    @Query("SELECT COUNT(*) FROM material_loads WHERE vehicleId = :vehicleId")
    suspend fun countMaterialLoadsByVehicle(vehicleId: Long): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE vehicleId = :vehicleId")
    suspend fun countExpensesByVehicle(vehicleId: Long): Int

    @Query("SELECT COUNT(*) FROM vehicle_documents WHERE vehicleId = :vehicleId")
    suspend fun countDocumentsByVehicle(vehicleId: Long): Int

    // --- Drivers ---
    @Query("SELECT * FROM drivers ORDER BY isArchived ASC, name ASC")
    fun observeDrivers(): Flow<List<Driver>>

    @Query("SELECT * FROM drivers ORDER BY id ASC")
    suspend fun getAllDrivers(): List<Driver>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDriver(driver: Driver): Long

    @Update
    suspend fun updateDriver(driver: Driver)

    @Query("DELETE FROM drivers WHERE id = :id")
    suspend fun deleteDriverById(id: Long)

    @Query("SELECT COUNT(*) FROM travel_jobs WHERE driverId = :driverId")
    suspend fun countTravelJobsByDriver(driverId: Long): Int

    @Query("SELECT COUNT(*) FROM material_loads WHERE driverId = :driverId")
    suspend fun countMaterialLoadsByDriver(driverId: Long): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE driverId = :driverId")
    suspend fun countExpensesByDriver(driverId: Long): Int

    // --- Customers ---
    @Query("SELECT * FROM customers ORDER BY isArchived ASC, name ASC")
    fun observeCustomers(): Flow<List<Customer>>

    @Query("SELECT * FROM customers ORDER BY id ASC")
    suspend fun getAllCustomers(): List<Customer>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: Customer): Long

    @Update
    suspend fun updateCustomer(customer: Customer)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomerById(id: Long)

    @Query("SELECT COUNT(*) FROM travel_jobs WHERE customerId = :customerId")
    suspend fun countTravelJobsByCustomer(customerId: Long): Int

    @Query("SELECT COUNT(*) FROM material_loads WHERE customerId = :customerId")
    suspend fun countMaterialLoadsByCustomer(customerId: Long): Int

    @Query("SELECT COUNT(*) FROM payment_records WHERE partyType = 'CUSTOMER' AND partyId = :customerId")
    suspend fun countCustomerPayments(customerId: Long): Int

    // --- Suppliers ---
    @Query("SELECT * FROM suppliers ORDER BY isArchived ASC, name ASC")
    fun observeSuppliers(): Flow<List<Supplier>>

    @Query("SELECT * FROM suppliers ORDER BY id ASC")
    suspend fun getAllSuppliers(): List<Supplier>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplier(supplier: Supplier): Long

    @Update
    suspend fun updateSupplier(supplier: Supplier)

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplierById(id: Long)

    @Query("SELECT COUNT(*) FROM material_loads WHERE supplierId = :supplierId")
    suspend fun countMaterialLoadsBySupplier(supplierId: Long): Int

    @Query("SELECT COUNT(*) FROM payment_records WHERE partyType = 'SUPPLIER' AND partyId = :supplierId")
    suspend fun countSupplierPayments(supplierId: Long): Int

    // --- Travel Jobs ---
    @Query("SELECT * FROM travel_jobs ORDER BY jobDate DESC, id DESC")
    fun observeTravelJobs(): Flow<List<TravelJob>>

    @Query("SELECT * FROM travel_jobs ORDER BY id ASC")
    suspend fun getAllTravelJobs(): List<TravelJob>

    @Query("SELECT * FROM travel_jobs WHERE id = :id")
    suspend fun getTravelJobById(id: Long): TravelJob?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTravelJob(job: TravelJob): Long

    @Update
    suspend fun updateTravelJob(job: TravelJob)

    @Query("DELETE FROM travel_jobs WHERE id = :id")
    suspend fun deleteTravelJobById(id: Long)

    // --- Material Loads ---
    @Query("SELECT * FROM material_loads ORDER BY loadDate DESC, id DESC")
    fun observeMaterialLoads(): Flow<List<MaterialLoad>>

    @Query("SELECT * FROM material_loads ORDER BY id ASC")
    suspend fun getAllMaterialLoads(): List<MaterialLoad>

    @Query("SELECT * FROM material_loads WHERE id = :id")
    suspend fun getMaterialLoadById(id: Long): MaterialLoad?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterialLoad(load: MaterialLoad): Long

    @Update
    suspend fun updateMaterialLoad(load: MaterialLoad)

    @Query("DELETE FROM material_loads WHERE id = :id")
    suspend fun deleteMaterialLoadById(id: Long)

    // --- Payments & Allocations ---
    @Query("SELECT * FROM payment_records ORDER BY paymentDate DESC, id DESC")
    fun observePayments(): Flow<List<PaymentRecord>>

    @Query("SELECT * FROM payment_records ORDER BY id ASC")
    suspend fun getAllPayments(): List<PaymentRecord>

    @Query("SELECT * FROM payment_records WHERE partyType = :partyType AND partyId = :partyId AND paymentDate = :date AND amountPaise = :amountPaise AND reference = :reference LIMIT 1")
    suspend fun findDuplicatePayment(
        partyType: String,
        partyId: Long,
        date: String,
        amountPaise: Long,
        reference: String
    ): PaymentRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentRecord): Long

    @Update
    suspend fun updatePayment(payment: PaymentRecord)

    @Query("DELETE FROM payment_records WHERE id = :id")
    suspend fun deletePaymentById(id: Long)

    @Query("SELECT * FROM payment_allocations ORDER BY id ASC")
    fun observeAllocations(): Flow<List<PaymentAllocation>>

    @Query("SELECT * FROM payment_allocations ORDER BY id ASC")
    suspend fun getAllAllocations(): List<PaymentAllocation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocation(allocation: PaymentAllocation): Long

    @Query("DELETE FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun deleteAllocationsByPayment(paymentId: Long)

    @Query("DELETE FROM payment_allocations WHERE jobType = :jobType AND jobId = :jobId")
    suspend fun deleteAllocationsForJob(jobType: String, jobId: Long)

    @Query("SELECT COUNT(*) FROM payment_allocations WHERE jobType = :jobType AND jobId = :jobId")
    suspend fun countAllocationsForJob(jobType: String, jobId: Long): Int

    // --- Expenses ---
    @Query("SELECT * FROM expenses ORDER BY expenseDate DESC, id DESC")
    fun observeExpenses(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY id ASC")
    suspend fun getAllExpenses(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Update
    suspend fun updateExpense(expense: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    // --- Vehicle Documents ---
    @Query("SELECT * FROM vehicle_documents ORDER BY expiryDate ASC, id ASC")
    fun observeDocuments(): Flow<List<VehicleDocument>>

    @Query("SELECT * FROM vehicle_documents ORDER BY id ASC")
    suspend fun getAllDocuments(): List<VehicleDocument>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: VehicleDocument): Long

    @Update
    suspend fun updateDocument(doc: VehicleDocument)

    @Query("DELETE FROM vehicle_documents WHERE id = :id")
    suspend fun deleteDocumentById(id: Long)

    // --- Maintenance Logs ---
    @Query("SELECT * FROM maintenance_logs ORDER BY serviceDate DESC, id DESC")
    fun observeMaintenanceLogs(): Flow<List<MaintenanceLog>>

    @Query("SELECT * FROM maintenance_logs ORDER BY id ASC")
    suspend fun getAllMaintenanceLogs(): List<MaintenanceLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaintenanceLog(log: MaintenanceLog): Long

    @Update
    suspend fun updateMaintenanceLog(log: MaintenanceLog)

    @Query("DELETE FROM maintenance_logs WHERE id = :id")
    suspend fun deleteMaintenanceLogById(id: Long)

    // --- Wipe / Restore helpers (preserve app_settings PIN fields in repository!) ---
    @Query("DELETE FROM payment_allocations")
    suspend fun clearAllocations()

    @Query("DELETE FROM payment_records")
    suspend fun clearPayments()

    @Query("DELETE FROM maintenance_logs")
    suspend fun clearMaintenanceLogs()

    @Query("DELETE FROM vehicle_documents")
    suspend fun clearDocuments()

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM material_loads")
    suspend fun clearMaterialLoads()

    @Query("DELETE FROM travel_jobs")
    suspend fun clearTravelJobs()

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Query("DELETE FROM drivers")
    suspend fun clearDrivers()

    @Query("DELETE FROM vehicles")
    suspend fun clearVehicles()
}
