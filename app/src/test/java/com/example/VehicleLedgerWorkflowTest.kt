package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BackupManager
import com.example.data.Customer
import com.example.data.Driver
import com.example.data.ExcelExportManager
import com.example.data.Expense
import com.example.data.FinanceCalculator
import com.example.data.LedgerRepository
import com.example.data.MaintenanceLog
import com.example.data.MaterialLoad
import com.example.data.PinSecurityManager
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.data.VehicleDocument
import com.example.data.XlsxWorkbookWriter
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.DocType
import com.example.domain.ExpenseCategory
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.domain.Qty
import com.example.domain.VehicleCategory
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VehicleLedgerWorkflowTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: LedgerRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = LedgerRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `money paise and quantity milli calculations stay exact`() {
        assertEquals(12345675L, Money.parseRupeesToPaise("1,23,456.75"))
        assertEquals("₹1,23,456.75", Money.formatInr(12345675L))
        assertEquals("₹12,50,000", Money.formatInr(125000000L))
        val qty = Qty.parseToMilli("2.5")!!
        val rate = Money.parseRupeesToPaise("1850.50")!!
        // 2.5 * 1850.50 = 4626.25 -> 462625 paise
        assertEquals(462625L, Qty.multiplyCostPaise(qty, rate))
    }

    @Test
    fun `pin hashing verifies valid pin and rejects wrong pin`() {
        val hashed = PinSecurityManager.hashPin("4829")
        assertTrue(PinSecurityManager.verifyPin("4829", hashed.salt, hashed.hash))
        assertFalse(PinSecurityManager.verifyPin("4820", hashed.salt, hashed.hash))
        assertFalse(PinSecurityManager.isValidPinFormat("12"))
        assertTrue(PinSecurityManager.isValidPinFormat("123456"))
    }

    @Test
    fun `end to end accrual profit vs cash flow and fifo bulk settlement with credit`() = runTest {
        // 1. Complete onboarding (no seeded data in production)
        val onboard = repo.completeOnboarding(
            businessName = "Test TN Fleet",
            businessType = BusinessType.BOTH,
            ownerName = "Meera",
            pin = "2468",
            language = AppLanguage.ENGLISH,
            initialVehicles = listOf(
                Vehicle(regNumber = "TN 58 AB 1111", category = VehicleCategory.TOURIST_VAN.name, nickname = "Innova"),
                Vehicle(regNumber = "TN 58 CD 2222", category = VehicleCategory.TIPPER_LORRY.name, nickname = "Tipper")
            ),
            initialDrivers = listOf(Driver(name = "Karthik", phone = "9876543210"))
        )
        assertTrue(onboard is RepoResult.Success)
        assertTrue(repo.verifyPin("2468"))
        assertFalse(repo.verifyPin("9999"))

        val snap0 = repo.exportSnapshot()
        val vanId = snap0.vehicles.first { it.regNumber == "TN 58 AB 1111" }.id
        val tipperId = snap0.vehicles.first { it.regNumber == "TN 58 CD 2222" }.id
        val driverId = snap0.drivers.first().id

        val custRes = repo.saveCustomer(Customer(name = "Meenakshi Builders", phone = "9840011223", town = "Madurai", type = "CONTRACTOR"))
        val custId = (custRes as RepoResult.Success).value
        val supRes = repo.saveSupplier(Supplier(name = "Alagar Crusher", phone = "9443311223", town = "Melur"))
        val supId = (supRes as RepoResult.Success).value

        // 2. Create COMPLETED travel job (₹10,000) with ₹3,000 advance
        val travelRes = repo.saveTravelJob(
            job = TravelJob(
                jobDate = "2026-12-01",
                endDate = "2026-12-01",
                startTime = "06:00",
                endTime = "18:00",
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = vanId,
                driverId = driverId,
                customerId = custId,
                customerNameSnapshot = "Meenakshi Builders",
                pickupLocation = "Madurai",
                destination = "Kodaikanal",
                agreedFarePaise = 1_000_000L, // ₹10,000
                status = JobStatus.COMPLETED.name
            ),
            advanceAmountPaise = 300_000L, // ₹3,000
            advanceMode = PaymentMode.UPI,
            advanceRef = "UPI001"
        )
        assertTrue(travelRes is RepoResult.Success)

        // 3. Create COMPLETED material load: buy ₹12,000, sell ₹15,000, transport ₹2,000 => customer invoice ₹17,000
        val loadRes = repo.saveMaterialLoad(
            load = MaterialLoad(
                loadDate = "2026-12-02",
                vehicleId = tipperId,
                driverId = driverId,
                materialName = "M-Sand",
                quantityMilli = 2000L,
                unit = "Load",
                supplierId = supId,
                supplierNameSnapshot = "Alagar Crusher",
                customerId = custId,
                customerNameSnapshot = "Meenakshi Builders",
                destinationSite = "Anna Nagar Site",
                purchaseUnitRatePaise = 600_000L,
                purchaseTotalPaise = 1_200_000L, // ₹12,000
                saleUnitRatePaise = 750_000L,
                saleTotalPaise = 1_500_000L,     // ₹15,000
                transportChargePaise = 200_000L, // ₹2,000
                status = JobStatus.COMPLETED.name
            )
        )
        assertTrue(loadRes is RepoResult.Success)

        // 4. Book diesel expense ₹2,500 dated 2026-12-02
        repo.saveExpense(
            Expense(
                expenseDate = "2026-12-02",
                vehicleId = vanId,
                category = ExpenseCategory.FUEL.name,
                amountPaise = 250_000L, // ₹2,500
                paymentMode = PaymentMode.CASH.name
            )
        )

        // 5. Overlap check: same van on 2026-12-01 10:00..14:00 MUST trigger conflict!
        val snap1 = repo.exportSnapshot()
        val conflicts = FinanceCalculator.findConflicts(
            vehicleId = vanId,
            driverId = null,
            startDate = "2026-12-01",
            endDate = "2026-12-01",
            startTime = "10:00",
            endTime = "14:00",
            travelJobs = snap1.travelJobs,
            materialLoads = snap1.materialLoads
        )
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.first().isVehicleConflict)

        // 6. Weekly FIFO bulk settlement from customer: ₹26,000 (₹2,000 overpayment over remaining ₹24,000!)
        // Travel remaining = 10k - 3k = 7k; Material = 17k; Total remaining = 24k -> excess 2k preserved as credit
        val settleRes = repo.recordPayment(
            partyType = PartyType.CUSTOMER,
            partyId = custId,
            paymentDate = "2026-12-05",
            amountPaise = 2_600_000L, // ₹26,000
            mode = PaymentMode.BANK,
            reference = "NEFT100",
            notes = "Weekly settlement",
            isBulkSettlement = true
        )
        assertTrue(settleRes is RepoResult.Success)

        // Duplicate payment with identical reference MUST be rejected
        val dupRes = repo.recordPayment(
            partyType = PartyType.CUSTOMER,
            partyId = custId,
            paymentDate = "2026-12-05",
            amountPaise = 2_600_000L,
            mode = PaymentMode.BANK,
            reference = "NEFT100",
            notes = "Accidental double tap",
            isBulkSettlement = true
        )
        assertTrue(dupRes is RepoResult.Error)

        // 7. Supplier settlement: pay ₹8,000 (still ₹4,000 payable) — must NOT be counted as a second expense!
        val supPayRes = repo.recordPayment(
            partyType = PartyType.SUPPLIER,
            partyId = supId,
            paymentDate = "2026-12-06",
            amountPaise = 800_000L,
            mode = PaymentMode.CASH,
            reference = "SUP01",
            notes = "Partial weekly pay",
            isBulkSettlement = true
        )
        assertTrue(supPayRes is RepoResult.Success)

        // 8. Verify Report Math (Accrual Profit vs Cash Flow Movement)
        val snap2 = repo.exportSnapshot()
        val report = FinanceCalculator.generatePeriodReport(
            startDate = "2026-12-01",
            endDate = "2026-12-07",
            vehicles = snap2.vehicles,
            drivers = snap2.drivers,
            customers = snap2.customers,
            suppliers = snap2.suppliers,
            travelJobs = snap2.travelJobs,
            materialLoads = snap2.materialLoads,
            payments = snap2.payments,
            allocations = snap2.allocations,
            expenses = snap2.expenses
        )
        // Earned Revenue = 10,000 + 17,000 = 27,000
        assertEquals(2_700_000L, report.totalEarnedRevenuePaise)
        // Material Purchase Cost = 12,000
        assertEquals(1_200_000L, report.materialPurchaseCostPaise)
        // Booked Expenses = 2,500
        assertEquals(250_000L, report.bookedExpensesPaise)
        // Operating Profit = 27,000 - 12,000 - 2,500 = 12,500 (NOT impacted by supplier settlement!)
        assertEquals(1_250_000L, report.operatingProfitPaise)

        // Cash Collected = 3,000 + 26,000 = 29,000
        assertEquals(2_900_000L, report.cashCollectedFromCustomersPaise)
        // Cash Paid to Suppliers = 8,000
        assertEquals(800_000L, report.cashPaidToSuppliersPaise)
        // Net Cash Movement = 29,000 - 8,000 - 2,500 = 18,500
        assertEquals(1_850_000L, report.netCashMovementPaise)

        // Customer has ₹2,000 credit (unallocated overpayment), ₹0 receivable
        assertEquals(0L, report.totalCustomerReceivableAsOfEndPaise)
        assertEquals(200_000L, report.totalCustomerAdvanceCreditAsOfEndPaise)
        // Supplier has ₹4,000 payable due
        assertEquals(400_000L, report.totalSupplierPayableAsOfEndPaise)

        // 9. Linked vehicle cannot be deleted — archive instead
        val archiveRes = repo.deleteOrArchiveVehicle(vanId, forceArchive = false)
        assertTrue(archiveRes is RepoResult.Success && !archiveRes.value)

        // 10. Save maintenance log linked to expense (no double-count) & document
        repo.saveMaintenanceLog(
            MaintenanceLog(vehicleId = vanId, serviceDate = "2026-12-03", title = "Oil change", costPaise = 150_000L),
            alsoRecordExpense = true,
            paymentMode = PaymentMode.CASH
        )
        repo.saveDocument(
            VehicleDocument(vehicleId = vanId, docType = DocType.FC.name, expiryDate = "2027-01-10")
        )

        // 11. JSON Backup & Restore check: PIN must NOT be exported & must stay intact after restore!
        val beforeJson = BackupManager.toJson(repo.exportSnapshot())
        assertFalse(beforeJson.contains("pinHash"))
        assertFalse(beforeJson.contains("pinSalt"))
        assertTrue(beforeJson.contains("\"pinExported\": false"))

        repo.clearAllBusinessRecordsKeepSettings()
        assertEquals(0, repo.exportSnapshot().vehicles.size)

        val parsed = BackupManager.fromJson(beforeJson)
        assertTrue(parsed is RepoResult.Success)
        val restoreRes = repo.restoreSnapshot((parsed as RepoResult.Success).value)
        assertTrue(restoreRes is RepoResult.Success)
        assertEquals(2, repo.exportSnapshot().vehicles.size)
        assertEquals(3, repo.exportSnapshot().payments.size) // 3 total payments restored
        assertTrue("Owner PIN must remain valid after backup restore", repo.verifyPin("2468"))

        // 12. CSV export includes key summary headers
        val csv = BackupManager.buildFinancialReportCsv("Test TN Fleet", report)
        assertTrue(csv.contains("ACCRUAL PROFIT"))
        assertTrue(csv.contains("CASH FLOW MOVEMENT"))
        assertTrue(csv.contains("12500.00"))

        // 13. Real OOXML .xlsx All-Data export validation (16 sheets, valid XML, numeric INR, no PIN/hash)
        val snapFinal = repo.exportSnapshot()
        val allSheets = ExcelExportManager.buildAllDataWorkbook(snapFinal, "2026-12-01", "2026-12-07", "Dec 1–7")
        assertEquals(16, allSheets.size)
        val xlsxBytes = XlsxWorkbookWriter.writeToBytes(allSheets)
        val entries = unzipAndValidateXml(xlsxBytes)
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        for (i in 1..16) {
            assertTrue("Missing worksheet $i", entries.containsKey("xl/worksheets/sheet$i.xml"))
        }
        val combinedXml = entries.values.joinToString("\n")
        assertTrue(combinedXml.contains("Kanakify"))
        assertTrue(combinedXml.contains("Meera"))
        assertTrue(combinedXml.contains("Test TN Fleet"))
        assertTrue("Numeric operating profit (after ₹1,500 oil change) should be exported as raw number", combinedXml.contains("<v>11000.0</v>"))
        assertFalse("PIN hash must never appear in Excel export", combinedXml.contains("pinHash"))
        assertFalse("PIN salt must never appear in Excel export", combinedXml.contains("pinSalt"))
        assertFalse("Raw owner PIN must never appear in Excel export", entries["xl/worksheets/sheet1.xml"]!!.contains("2468"))

        // 14. Filtered report & party statement .xlsx validation
        val reportXlsx = XlsxWorkbookWriter.writeToBytes(
            ExcelExportManager.buildFilteredReportWorkbook("Test TN Fleet", "Meera", report, snapFinal.customers, snapFinal.suppliers)
        )
        val reportEntries = unzipAndValidateXml(reportXlsx)
        assertTrue(reportEntries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue("Pre-maintenance report workbook should contain 12500.0", reportEntries["xl/worksheets/sheet1.xml"]!!.contains("<v>12500.0</v>"))

        val custInvoices = FinanceCalculator.buildCustomerInvoices(custId, snapFinal.travelJobs, snapFinal.materialLoads, snapFinal.allocations, snapFinal.payments)
        val custPayments = snapFinal.payments.filter { it.partyType == PartyType.CUSTOMER.name && it.partyId == custId }
        val custSummary = FinanceCalculator.computePartySummary(PartyType.CUSTOMER, custId, snapFinal.travelJobs, snapFinal.materialLoads, snapFinal.payments, snapFinal.allocations)
        val partyXlsx = XlsxWorkbookWriter.writeToBytes(
            ExcelExportManager.buildPartyStatementWorkbook("Test TN Fleet", PartyType.CUSTOMER, "Meenakshi Builders", "9840011223", "All Dates", custInvoices, custPayments, custSummary)
        )
        assertTrue(unzipAndValidateXml(partyXlsx).containsKey("xl/worksheets/sheet1.xml"))
    }

    @Test
    fun `empty database exports valid 16 sheet xlsx workbook`() = runTest {
        val emptySnap = repo.exportSnapshot()
        val sheets = ExcelExportManager.buildAllDataWorkbook(emptySnap)
        assertEquals(16, sheets.size)
        val bytes = XlsxWorkbookWriter.writeToBytes(sheets)
        val entries = unzipAndValidateXml(bytes)
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet16.xml"))
    }

    @Test
    fun `room migration 1 to 2 preserves existing settings and adds profile defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null) // in-memory SQLite
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE app_settings (
                            id INTEGER PRIMARY KEY NOT NULL,
                            businessName TEXT NOT NULL,
                            businessType TEXT NOT NULL,
                            language TEXT NOT NULL,
                            pinHash TEXT NOT NULL,
                            pinSalt TEXT NOT NULL,
                            onboardingCompleted INTEGER NOT NULL,
                            weekStartsMonday INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO app_settings (id, businessName, businessType, language, pinHash, pinSalt, onboardingCompleted, weekStartsMonday)
                        VALUES (1, 'Legacy Travels', 'TRAVELS', 'ENGLISH', 'abc', 'xyz', 1, 1)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val supportDb = helper.writableDatabase
        AppDatabase.MIGRATION_1_2.migrate(supportDb)

        supportDb.query(
            "SELECT businessName, ownerName, currencyCode, remindersEnabledGlobal, defaultReminderDaysCsv FROM app_settings WHERE id = 1"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy Travels", c.getString(0))
            assertEquals("", c.getString(1))
            assertEquals("INR", c.getString(2))
            assertEquals(1, c.getInt(3))
            assertEquals("30,15,7", c.getString(4))
        }
        helper.close()
    }

    private fun unzipAndValidateXml(bytes: ByteArray): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val content = zis.readBytes().toString(Charsets.UTF_8)
                if (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")) {
                    factory.newDocumentBuilder().parse(ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)))
                }
                out[entry.name] = content
                zis.closeEntry()
            }
        }
        return out
    }
}

