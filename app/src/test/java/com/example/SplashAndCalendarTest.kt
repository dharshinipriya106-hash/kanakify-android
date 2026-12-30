package com.example

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.MaterialLoad
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.domain.DefaultCatalog
import com.example.domain.JobStatus
import com.example.domain.VehicleCategory
import com.example.ui.LedgerUiState
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.screens.VehicleDayStatus
import com.example.ui.screens.computeCalendarBadges
import com.example.ui.screens.computeDateConflicts
import com.example.ui.screens.computeVehicleAvailabilityForDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SplashAndCalendarTest {

    private val van = Vehicle(
        id = 1,
        regNumber = "TN 72 AB 1234",
        category = VehicleCategory.TOURIST_VAN.name,
        nickname = "White Van"
    )
    private val tipper = Vehicle(
        id = 2,
        regNumber = "TN 58 CD 5678",
        category = VehicleCategory.TIPPER_LORRY.name,
        nickname = "Tipper"
    )
    private val archivedBus = Vehicle(
        id = 3,
        regNumber = "TN 69 EF 0001",
        category = VehicleCategory.BUS.name,
        nickname = "Old Bus",
        isArchived = true
    )

    @Test
    fun brandTaglinesAndNativeSplashResourcesExist() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Your Money. Your Control.", DefaultCatalog.BRAND_TAGLINE)
        assertEquals("Every Rupee Counts.", DefaultCatalog.HERO_TAGLINE)
        assertEquals("Kanakify", ctx.getString(R.string.app_name))
        assertEquals("Your Money. Your Control.", ctx.getString(R.string.brand_tagline))
        assertEquals("Every Rupee Counts.", ctx.getString(R.string.hero_tagline))

        val splashIconId = ctx.resources.getIdentifier("ic_splash_k_logo", "drawable", ctx.packageName)
        val splashThemeId = ctx.resources.getIdentifier("Theme.Kanakify.Splash", "style", ctx.packageName)
        assertNotEquals("Splash logo drawable must exist", 0, splashIconId)
        assertNotEquals("Native Splash theme must exist", 0, splashThemeId)
    }

    @Test
    fun reducedMotionHonorsAnimatorDurationScale() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue(isReducedMotionEnabled(ctx))

        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        assertFalse(isReducedMotionEnabled(ctx))
    }

    @Test
    fun ledgerUiStateSupportsRealLoadingAndErrorStates() {
        val loading = LedgerUiState(isLoading = true)
        assertTrue(loading.isLoading)
        assertEquals(null, loading.loadError)

        val err = LedgerUiState(isLoading = false, loadError = "SQLite read error")
        assertFalse(err.isLoading)
        assertEquals("SQLite read error", err.loadError)
    }

    @Test
    fun calendarBadgesCountMultiDayTravelsExcludeCancelledAndFlagOverlaps() {
        val travels = listOf(
            TravelJob(
                id = 1,
                jobDate = "2026-12-30",
                endDate = "2026-12-31",
                startTime = "08:00",
                endTime = "14:00",
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = 1,
                driverId = 10,
                pickupLocation = "Madurai",
                destination = "Kanyakumari",
                customerNameSnapshot = "Raja",
                agreedFarePaise = 700_000L,
                status = JobStatus.PLANNED.name
            ),
            // Cancelled booking must not contribute to counts or conflicts
            TravelJob(
                id = 2,
                jobDate = "2026-12-30",
                endDate = "2026-12-30",
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = 1,
                driverId = 10,
                pickupLocation = "Madurai",
                destination = "Trichy",
                customerNameSnapshot = "Cancelled Guy",
                agreedFarePaise = 400_000L,
                status = JobStatus.CANCELLED.name
            )
        )
        val loads = listOf(
            // Overlaps with van #1 multi-day trip on 2026-12-31
            MaterialLoad(
                id = 5,
                loadDate = "2026-12-31",
                startTime = "10:00",
                endTime = "12:00",
                vehicleId = 1,
                driverId = 11,
                materialName = "M-Sand",
                unit = "Unit",
                quantityMilli = 2000L,
                purchaseUnitRatePaise = 300_000L,
                purchaseTotalPaise = 600_000L,
                saleUnitRatePaise = 400_000L,
                saleTotalPaise = 800_000L,
                destinationSite = "Site A",
                customerNameSnapshot = "Murugan",
                status = JobStatus.PLANNED.name
            )
        )

        val badges = computeCalendarBadges(travels, loads)
        assertEquals(1, badges["2026-12-30"]?.travelCount)
        assertEquals(0, badges["2026-12-30"]?.loadCount)
        assertFalse(badges["2026-12-30"]?.hasConflict == true)

        assertEquals(1, badges["2026-12-31"]?.travelCount)
        assertEquals(1, badges["2026-12-31"]?.loadCount)
        assertTrue(badges["2026-12-31"]?.hasConflict == true)

        // Filtering by tipper #2 hides van #1 bookings & conflicts
        val filtered = computeCalendarBadges(travels, loads, vehicleFilterId = 2)
        assertTrue(filtered.isEmpty())
    }

    @Test
    fun vehicleAvailabilitySeparatesAvailableAssignedConflictAndExcludesArchived() {
        val travels = listOf(
            TravelJob(
                id = 1,
                jobDate = "2026-12-30",
                endDate = "2026-12-30",
                startTime = "09:00",
                endTime = "12:00",
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = 1,
                pickupLocation = "Tirunelveli",
                destination = "Madurai",
                customerNameSnapshot = "Suresh",
                agreedFarePaise = 500_000L,
                status = JobStatus.PLANNED.name
            ),
            // Overlapping same vehicle
            TravelJob(
                id = 2,
                jobDate = "2026-12-30",
                endDate = "2026-12-30",
                startTime = "11:00",
                endTime = "15:00",
                vehicleCategory = VehicleCategory.TOURIST_VAN.name,
                vehicleId = 1,
                pickupLocation = "Tirunelveli",
                destination = "Tuticorin",
                customerNameSnapshot = "Priya",
                agreedFarePaise = 300_000L,
                status = JobStatus.ONGOING.name
            )
        )
        val loads = listOf(
            // Non-overlapping single load on tipper #2 -> ASSIGNED (not conflict)
            MaterialLoad(
                id = 10,
                loadDate = "2026-12-30",
                startTime = "08:00",
                endTime = "10:00",
                vehicleId = 2,
                materialName = "Blue Metal",
                unit = "Load",
                quantityMilli = 1000L,
                purchaseUnitRatePaise = 200_000L,
                purchaseTotalPaise = 200_000L,
                saleUnitRatePaise = 250_000L,
                saleTotalPaise = 250_000L,
                destinationSite = "Ring Road",
                status = JobStatus.PLANNED.name
            )
        )

        val availability = computeVehicleAvailabilityForDate(
            dateIso = "2026-12-30",
            vehicles = listOf(van, tipper, archivedBus),
            travelJobs = travels,
            materialLoads = loads
        )
        assertEquals(2, availability.size)
        assertEquals(van.id, availability[0].vehicle.id)
        assertEquals(VehicleDayStatus.CONFLICT, availability[0].status)
        assertEquals(2, availability[0].bookingCount)
        assertEquals(tipper.id, availability[1].vehicle.id)
        assertEquals(VehicleDayStatus.ASSIGNED, availability[1].status)

        val conflicts = computeDateConflicts("2026-12-30", travels, loads)
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.first().isVehicleConflict)

        // On an empty future date both active vehicles are AVAILABLE
        val emptyDay = computeVehicleAvailabilityForDate(
            dateIso = "2027-01-05",
            vehicles = listOf(van, tipper, archivedBus),
            travelJobs = travels,
            materialLoads = loads
        )
        assertTrue(emptyDay.all { it.status == VehicleDayStatus.AVAILABLE && it.bookingCount == 0 })
    }

    @Test
    fun timedNonOverlappingSameVehicleIsAssignedWithoutConflict() {
        val morning = TravelJob(
            id = 1,
            jobDate = "2027-01-02",
            endDate = "2027-01-02",
            startTime = "06:00",
            endTime = "10:00",
            vehicleCategory = VehicleCategory.TOURIST_VAN.name,
            vehicleId = 1,
            pickupLocation = "Town",
            destination = "Airport",
            customerNameSnapshot = "Arun",
            agreedFarePaise = 150_000L,
            status = JobStatus.PLANNED.name
        )
        val evening = morning.copy(id = 2, startTime = "14:00", endTime = "18:00", customerNameSnapshot = "Bala")

        val avail = computeVehicleAvailabilityForDate("2027-01-02", listOf(van), listOf(morning, evening), emptyList())
        assertEquals(VehicleDayStatus.ASSIGNED, avail.first().status)
        assertEquals(2, avail.first().bookingCount)
        assertTrue(computeDateConflicts("2027-01-02", listOf(morning, evening), emptyList()).isEmpty())
    }
}
