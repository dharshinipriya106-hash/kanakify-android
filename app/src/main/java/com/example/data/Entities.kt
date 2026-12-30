package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.CustomerType
import com.example.domain.DefaultCatalog
import com.example.domain.DocType
import com.example.domain.ExpenseCategory
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.domain.VehicleCategory

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val businessName: String = DefaultCatalog.DEFAULT_APP_NAME,
    val businessType: String = BusinessType.BOTH.name,
    val ownerName: String = "",
    val companyLogoPath: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val businessAddress: String = "",
    val gstin: String = "",
    val currencyCode: String = "INR",
    val remindersEnabledGlobal: Boolean = true,
    val defaultReminderDaysCsv: String = "30,15,7",
    val linkedGoogleSub: String = "",
    val linkedGoogleEmail: String = "",
    val linkedGoogleDisplayName: String = "",
    val onDeviceAiOptIn: Boolean = false,
    val voiceLangCode: String = "ta-IN",
    val pinHash: String = "",
    val pinSalt: String = "",
    val language: String = AppLanguage.ENGLISH.code,
    val onboardingCompleted: Boolean = false,
    val weekStartsMonday: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicles",
    indices = [Index(value = ["regNumber"], unique = true)]
)
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val regNumber: String,
    val category: String = VehicleCategory.TOURIST_VAN.name,
    val nickname: String = "",
    val conditionNote: String = "Good",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val displayLabel: String
        get() = if (nickname.isNotBlank()) "$regNumber · $nickname" else regNumber
}

@Entity(tableName = "drivers")
data class Driver(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val licenseNo: String = "",
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val town: String = "",
    val type: String = CustomerType.INDIVIDUAL.name,
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val town: String = "",
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "travel_jobs",
    indices = [
        Index("jobDate"),
        Index("vehicleId"),
        Index("driverId"),
        Index("customerId"),
        Index("status")
    ]
)
data class TravelJob(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobDate: String, // yyyy-MM-dd start date
    val endDate: String, // yyyy-MM-dd (>= jobDate)
    val startTime: String? = null, // HH:mm optional
    val endTime: String? = null, // HH:mm optional
    val vehicleCategory: String,
    val vehicleId: Long? = null,
    val driverId: Long? = null,
    val customerId: Long? = null,
    val customerNameSnapshot: String,
    val customerPhoneSnapshot: String = "",
    val pickupLocation: String,
    val destination: String,
    val agreedFarePaise: Long,
    val notes: String = "",
    val status: String = JobStatus.PLANNED.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "material_loads",
    indices = [
        Index("loadDate"),
        Index("vehicleId"),
        Index("driverId"),
        Index("customerId"),
        Index("supplierId"),
        Index("status")
    ]
)
data class MaterialLoad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loadDate: String, // yyyy-MM-dd
    val startTime: String? = null,
    val endTime: String? = null,
    val vehicleId: Long? = null,
    val driverId: Long? = null,
    val materialName: String,
    val quantityMilli: Long, // 1000 = 1.000
    val unit: String,
    val supplierId: Long? = null,
    val supplierNameSnapshot: String = "",
    val customerId: Long? = null,
    val customerNameSnapshot: String = "",
    val destinationSite: String,
    val purchaseUnitRatePaise: Long,
    val purchaseTotalPaise: Long,
    val saleUnitRatePaise: Long,
    val saleTotalPaise: Long,
    val transportChargePaise: Long = 0L,
    val notes: String = "",
    val status: String = JobStatus.PLANNED.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val customerInvoicePaise: Long
        get() = saleTotalPaise + transportChargePaise
}

@Entity(
    tableName = "payment_records",
    indices = [
        Index("partyType"),
        Index("partyId"),
        Index("paymentDate")
    ]
)
data class PaymentRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyType: String, // PartyType.CUSTOMER or SUPPLIER
    val partyId: Long,
    val paymentDate: String, // yyyy-MM-dd
    val amountPaise: Long,
    val mode: String = PaymentMode.CASH.name,
    val reference: String = "",
    val notes: String = "",
    val isBulkSettlement: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = PaymentRecord::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("paymentId"),
        Index(value = ["jobType", "jobId"])
    ]
)
data class PaymentAllocation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentId: Long,
    val jobType: String, // JobType.TRAVEL or JobType.MATERIAL
    val jobId: Long,
    val amountPaise: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [
        Index("expenseDate"),
        Index("vehicleId"),
        Index("driverId"),
        Index("category")
    ]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseDate: String, // yyyy-MM-dd
    val vehicleId: Long? = null,
    val driverId: Long? = null,
    val category: String = ExpenseCategory.FUEL.name,
    val amountPaise: Long,
    val paymentMode: String = PaymentMode.CASH.name,
    val notes: String = "",
    val receiptImagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicle_documents",
    indices = [Index("vehicleId"), Index("expiryDate")]
)
data class VehicleDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val docType: String = DocType.FC.name,
    val customTypeName: String = "",
    val documentNumber: String = "",
    val expiryDate: String, // yyyy-MM-dd
    val renewalDate: String? = null,
    val reminderDaysCsv: String = "30,15,7",
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun displayTypeName(): String =
        if (docType == DocType.CUSTOM.name && customTypeName.isNotBlank()) customTypeName
        else DocType.entries.firstOrNull { it.name == docType }?.labelEn ?: docType
}

@Entity(
    tableName = "maintenance_logs",
    indices = [Index("vehicleId"), Index("serviceDate")]
)
data class MaintenanceLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val serviceDate: String,
    val title: String,
    val odometerKm: String = "",
    val costPaise: Long = 0L,
    val workshopName: String = "",
    val notes: String = "",
    val linkedExpenseId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Quick helper extensions for enum decoding safely. */
fun String.toBusinessType(): BusinessType = BusinessType.entries.firstOrNull { it.name == this } ?: BusinessType.BOTH
fun String.toAppLanguage(): AppLanguage = AppLanguage.entries.firstOrNull { it.code == this } ?: AppLanguage.ENGLISH
fun String.toVehicleCategory(): VehicleCategory = VehicleCategory.entries.firstOrNull { it.name == this } ?: VehicleCategory.OTHER
fun String.toCustomerType(): CustomerType = CustomerType.entries.firstOrNull { it.name == this } ?: CustomerType.OTHER
fun String.toJobStatus(): JobStatus = JobStatus.entries.firstOrNull { it.name == this } ?: JobStatus.PLANNED
fun String.toPaymentMode(): PaymentMode = PaymentMode.entries.firstOrNull { it.name == this } ?: PaymentMode.CASH
fun String.toPartyType(): PartyType = PartyType.entries.firstOrNull { it.name == this } ?: PartyType.CUSTOMER
fun String.toJobType(): JobType = JobType.entries.firstOrNull { it.name == this } ?: JobType.TRAVEL
fun String.toExpenseCategory(): ExpenseCategory = ExpenseCategory.entries.firstOrNull { it.name == this } ?: ExpenseCategory.OTHER
fun String.toDocType(): DocType = DocType.entries.firstOrNull { it.name == this } ?: DocType.CUSTOM
