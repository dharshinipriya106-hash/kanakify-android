package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.LocalBusinessQaEngine
import com.example.ai.QaTopic
import com.example.data.AppDatabase
import com.example.data.Customer
import com.example.data.Driver
import com.example.data.Expense
import com.example.data.LedgerRepository
import com.example.data.MaterialLoad
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.data.VehicleDocument
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.ExpenseCategory
import com.example.domain.JobStatus
import com.example.domain.PartyType
import com.example.domain.VehicleCategory
import com.example.voice.VoiceDraftKind
import com.example.voice.VoiceEntryParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceAndEnhancementsTest {

    private val vehicles = listOf(
        Vehicle(id = 1, regNumber = "TN 72 AB 1234", category = VehicleCategory.TOURIST_VAN.name, nickname = "White Van"),
        Vehicle(id = 2, regNumber = "TN 58 CD 9999", category = VehicleCategory.TIPPER_LORRY.name, nickname = "Tipper")
    )
    private val drivers = listOf(
        Driver(id = 1, name = "Kumar", phone = "9876543210")
    )
    private val customers = listOf(
        Customer(id = 1, name = "ராஜா", phone = "9840011111", town = "Tirunelveli"),
        Customer(id = 2, name = "Murugan", phone = "9840022222", town = "Madurai")
    )
    private val suppliers = listOf(
        Supplier(id = 1, name = "Sankar Quarry", phone = "9840033333", town = "Sankarnagar")
    )

    @Test
    fun parseTamilDieselExpenseWithVehicleAndExactAmount() {
        val draft = VoiceEntryParser.parse(
            rawTranscript = "இன்று டீசல் 1500 ரூபாய் TN 72 AB 1234",
            vehicles = vehicles,
            drivers = drivers,
            customers = customers,
            suppliers = suppliers,
            todayIso = "2026-12-29"
        )
        assertEquals(VoiceDraftKind.EXPENSE, draft.kind)
        assertEquals("2026-12-29", draft.dateIso)
        assertEquals(ExpenseCategory.FUEL, draft.expenseCategory)
        assertEquals(150_000L, draft.amountPaise) // ₹1,500 — must NOT mistake 1234 from reg number
        assertEquals(1L, draft.matchedVehicle?.id)
        assertTrue(draft.isReadyToSave)
    }

    @Test
    fun parseTamilCustomerPaymentYesterday() {
        val draft = VoiceEntryParser.parse(
            rawTranscript = "நேற்று ராஜா 5000 ரூபாய் கொடுத்தார்",
            vehicles = vehicles,
            drivers = drivers,
            customers = customers,
            suppliers = suppliers,
            todayIso = "2026-12-29"
        )
        assertEquals(VoiceDraftKind.PAYMENT, draft.kind)
        assertEquals("2026-12-28", draft.dateIso)
        assertEquals(500_000L, draft.amountPaise)
        assertEquals(PartyType.CUSTOMER, draft.partyType)
        assertEquals(1L, draft.matchedCustomer?.id)
        assertTrue(draft.isReadyToSave)
    }

    @Test
    fun parseEnglishTravelBookingAndFlagMissingCustomer() {
        val draft = VoiceEntryParser.parse(
            rawTranscript = "tomorrow van Madurai to Kanyakumari 7000",
            vehicles = vehicles,
            drivers = drivers,
            customers = customers,
            suppliers = suppliers,
            todayIso = "2026-12-29"
        )
        assertEquals(VoiceDraftKind.TRAVEL, draft.kind)
        assertEquals("2026-12-30", draft.dateIso)
        assertEquals(VehicleCategory.TOURIST_VAN, draft.vehicleCategory)
        assertEquals("Madurai", draft.pickupLocation)
        assertEquals("Kanyakumari", draft.destination)
        assertEquals(700_000L, draft.amountPaise)
        assertNull(draft.matchedCustomer) // MUST NOT invent a customer
        assertTrue(draft.missingFields(tamil = false).contains("Customer"))
    }

    @Test
    fun parseAmbiguousCustomerPromptsOwnerChoice() {
        val dupCustomers = listOf(
            Customer(id = 10, name = "Raja Kumar", phone = "9840011111", town = "Madurai"),
            Customer(id = 11, name = "Raja Sekar", phone = "9840022222", town = "Trichy")
        )
        val draft = VoiceEntryParser.parse(
            rawTranscript = "today Raja paid 2500",
            vehicles = vehicles,
            drivers = drivers,
            customers = dupCustomers,
            suppliers = suppliers,
            todayIso = "2026-12-29"
        )
        assertEquals(VoiceDraftKind.PAYMENT, draft.kind)
        assertNull(draft.matchedCustomer)
        assertEquals(2, draft.ambiguousCustomers.size)
        assertTrue(draft.missingFields(tamil = false).any { it.contains("multiple matches") })
    }

    @Test
    fun parseMissingFieldsNeverInventsAmountOrDate() {
        val draft = VoiceEntryParser.parse(
            rawTranscript = "diesel",
            vehicles = vehicles,
            drivers = drivers,
            customers = customers,
            suppliers = suppliers,
            todayIso = "2026-12-29"
        )
        assertNull(draft.dateIso)
        assertNull(draft.amountPaise)
        val missing = draft.missingFields(tamil = false)
        assertTrue(missing.contains("Date"))
        assertTrue(missing.contains("Amount (₹)"))
    }

    @Test
    fun localQaEngineReturnsExactFiguresInEnglishAndTamil() {
        val today = "2026-12-29"
        val travels = listOf(
            TravelJob(
                id = 1, jobDate = today, endDate = today,
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = 1, driverId = 1, customerId = 2,
                customerNameSnapshot = "Murugan", pickupLocation = "Madurai",
                destination = "Kanyakumari", agreedFarePaise = 700_000L,
                status = JobStatus.COMPLETED.name
            )
        )
        val loads = listOf(
            MaterialLoad(
                id = 1, loadDate = "2026-12-27",
                vehicleId = 2, materialName = "M-Sand", quantityMilli = 2000L,
                unit = "Load",
                supplierId = 1, supplierNameSnapshot = "Sankar Quarry",
                customerId = 2, customerNameSnapshot = "Murugan",
                destinationSite = "Anna Nagar",
                purchaseUnitRatePaise = 150_000L,
                purchaseTotalPaise = 300_000L,
                saleUnitRatePaise = 250_000L,
                saleTotalPaise = 500_000L,
                status = JobStatus.COMPLETED.name
            )
        )
        val expenses = listOf(
            Expense(id = 1, expenseDate = today, vehicleId = 1, category = "FUEL", amountPaise = 150_000L),
            Expense(id = 2, expenseDate = "2026-12-26", vehicleId = 2, category = "TOLL", amountPaise = 50_000L)
        )
        val docs = listOf(
            VehicleDocument(id = 1, vehicleId = 1, docType = "FC", expiryDate = "2027-01-05")
        )

        val expAnsEn = LocalBusinessQaEngine.answerTopic(
            QaTopic.WEEKLY_EXPENSES, AppLanguage.ENGLISH, vehicles, drivers, customers, suppliers,
            travels, loads, emptyList(), emptyList(), expenses, docs, today
        )
        assertTrue(expAnsEn.body.contains("₹2,000"))

        val profitAnsTa = LocalBusinessQaEngine.answerTopic(
            QaTopic.MONTHLY_PROFIT, AppLanguage.TAMIL, vehicles, drivers, customers, suppliers,
            travels, loads, emptyList(), emptyList(), expenses, docs, today
        )
        // Revenue = 7000 + 5000 = 12000; Material cost = 3000; Expenses = 2000 => Profit = 7000
        assertTrue(profitAnsTa.body.contains("₹7,000"))

        val docAns = LocalBusinessQaEngine.answerTopic(
            QaTopic.DUE_DOCUMENTS, AppLanguage.ENGLISH, vehicles, drivers, customers, suppliers,
            travels, loads, emptyList(), emptyList(), expenses, docs, today
        )
        assertTrue(docAns.body.contains("1 vehicle document"))
        assertTrue(docAns.highlights.first().first.contains("TN 72 AB 1234"))
    }

    @Test
    fun roomMigration2To3PreservesExistingDataAndAddsDefaults() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "test_mig_2_3.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE app_settings (
                                id INTEGER NOT NULL PRIMARY KEY,
                                businessName TEXT NOT NULL,
                                businessType TEXT NOT NULL,
                                ownerName TEXT NOT NULL,
                                companyLogoPath TEXT NOT NULL,
                                contactPhone TEXT NOT NULL,
                                contactEmail TEXT NOT NULL,
                                businessAddress TEXT NOT NULL,
                                gstin TEXT NOT NULL,
                                currencyCode TEXT NOT NULL,
                                remindersEnabledGlobal INTEGER NOT NULL,
                                defaultReminderDaysCsv TEXT NOT NULL,
                                pinHash TEXT NOT NULL,
                                pinSalt TEXT NOT NULL,
                                language TEXT NOT NULL,
                                onboardingCompleted INTEGER NOT NULL,
                                weekStartsMonday INTEGER NOT NULL,
                                createdAt INTEGER NOT NULL,
                                updatedAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO app_settings VALUES (
                                1, 'Sri Travels', 'BOTH', 'Karthik', '', '9876543210', '', 'Madurai', '',
                                'INR', 1, '30,15,7', 'hash123', 'salt123', 'ta', 1, 1, 1000, 1000
                            )
                            """.trimIndent()
                        )
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_2_3.migrate(rawDb)
        val cursor = rawDb.query("SELECT businessName, language, linkedGoogleSub, onDeviceAiOptIn, voiceLangCode FROM app_settings WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("Sri Travels", cursor.getString(0))
        assertEquals("ta", cursor.getString(1))
        assertEquals("", cursor.getString(2))
        assertEquals(0, cursor.getInt(3))
        assertEquals("ta-IN", cursor.getString(4))
        cursor.close()
        rawDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun googleSingleOwnerLinkRequiresPinAndBlocksDifferentAccount() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LedgerRepository(db)

        val setup = repo.completeOnboarding(
            businessName = "Kanakify Transport",
            businessType = BusinessType.BOTH,
            ownerName = "Owner",
            pin = "1234",
            language = AppLanguage.ENGLISH,
            initialVehicles = emptyList(),
            initialDrivers = emptyList()
        )
        assertTrue(setup is RepoResult.Success)

        // Wrong PIN rejected
        val badPin = repo.linkGoogleAccount("sub-owner-1", "owner@example.com", "Owner", "9999")
        assertTrue(badPin is RepoResult.Error)

        // Correct PIN links account and fills blank contactEmail
        val linked = repo.linkGoogleAccount("sub-owner-1", "owner@example.com", "Owner One", "1234")
        assertTrue(linked is RepoResult.Success)
        assertEquals("sub-owner-1", repo.getSettings()?.linkedGoogleSub)
        assertEquals("owner@example.com", repo.getSettings()?.contactEmail)

        // Different Google account is strictly blocked without wiping local data
        val wrongAcc = repo.linkGoogleAccount("sub-other-2", "other@example.com", "Other", "1234")
        assertTrue(wrongAcc is RepoResult.Error)
        assertEquals("sub-owner-1", repo.getSettings()?.linkedGoogleSub)
        assertEquals("Kanakify Transport", repo.getSettings()?.businessName)

        // Matching Google account succeeds
        val sameAcc = repo.linkGoogleAccount("sub-owner-1", "owner@example.com", "Owner One", "")
        assertTrue(sameAcc is RepoResult.Success)

        // Unlinking requires valid PIN and preserves business records
        val badUnlink = repo.unlinkGoogleAccount("0000")
        assertTrue(badUnlink is RepoResult.Error)
        val okUnlink = repo.unlinkGoogleAccount("1234")
        assertTrue(okUnlink is RepoResult.Success)
        val after = repo.getSettings()
        assertNotNull(after)
        assertEquals("", after?.linkedGoogleSub)
        assertEquals("Kanakify Transport", after?.businessName)

        db.close()
    }
}
