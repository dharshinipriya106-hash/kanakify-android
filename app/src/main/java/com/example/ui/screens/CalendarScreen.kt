package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddRoad
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingConflict
import com.example.data.FinanceCalculator
import com.example.data.MaterialLoad
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.data.toJobStatus
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.Money
import com.example.ui.LedgerUiState
import com.example.ui.components.DomainColors
import com.example.ui.components.JobStatusPill
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakPeachContainer
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OnDangerContainer
import com.example.ui.theme.OnWarningContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class VehicleDayStatus { AVAILABLE, ASSIGNED, CONFLICT }

data class CalendarDayBadge(
    val travelCount: Int = 0,
    val loadCount: Int = 0,
    val hasConflict: Boolean = false
) {
    val total: Int get() = travelCount + loadCount
}

data class VehicleAvailabilityEntry(
    val vehicle: Vehicle,
    val status: VehicleDayStatus,
    val bookingCount: Int,
    val firstSummary: String?
)

data class UpcomingCalendarEntry(
    val key: String,
    val dateIso: String,
    val title: String,
    val subtitle: String,
    val isMaterial: Boolean,
    val amountPaise: Long
)

/**
 * Pure helper computing active trip/load counts and overlap conflicts per ISO date.
 * Cancelled bookings are excluded from availability & conflicts.
 */
fun computeCalendarBadges(
    travelJobs: List<TravelJob>,
    materialLoads: List<MaterialLoad>,
    vehicleFilterId: Long? = null
): Map<String, CalendarDayBadge> {
    val map = mutableMapOf<String, CalendarDayBadge>()
    val activeTravels = travelJobs
        .filter { it.status != JobStatus.CANCELLED.name }
        .filter { vehicleFilterId == null || it.vehicleId == vehicleFilterId }
    val activeLoads = materialLoads
        .filter { it.status != JobStatus.CANCELLED.name }
        .filter { vehicleFilterId == null || it.vehicleId == vehicleFilterId }

    val datesToCheck = mutableSetOf<String>()
    activeTravels.forEach { j ->
        var d = j.jobDate
        val end = if (j.endDate < j.jobDate) j.jobDate else j.endDate
        var guard = 0
        while (d <= end && guard < 90) {
            val cur = map[d] ?: CalendarDayBadge()
            map[d] = cur.copy(travelCount = cur.travelCount + 1)
            datesToCheck.add(d)
            d = DateUtil.addDays(d, 1)
            guard++
        }
    }
    activeLoads.forEach { l ->
        val cur = map[l.loadDate] ?: CalendarDayBadge()
        map[l.loadDate] = cur.copy(loadCount = cur.loadCount + 1)
        datesToCheck.add(l.loadDate)
    }

    // Mark dates where any vehicle or driver has overlapping active bookings
    datesToCheck.forEach { iso ->
        val dayTravels = activeTravels.filter { iso in it.jobDate..(if (it.endDate < it.jobDate) it.jobDate else it.endDate) }
        val dayLoads = activeLoads.filter { it.loadDate == iso }
        if (dayTravels.size + dayLoads.size >= 2) {
            val hit = dayTravels.any { t ->
                FinanceCalculator.findConflicts(
                    vehicleId = t.vehicleId,
                    driverId = t.driverId,
                    startDate = iso,
                    endDate = iso,
                    startTime = if (t.jobDate == t.endDate) t.startTime else null,
                    endTime = if (t.jobDate == t.endDate) t.endTime else null,
                    excludeJobType = JobType.TRAVEL,
                    excludeJobId = t.id,
                    travelJobs = dayTravels,
                    materialLoads = dayLoads
                ).isNotEmpty()
            } || dayLoads.any { l ->
                FinanceCalculator.findConflicts(
                    vehicleId = l.vehicleId,
                    driverId = l.driverId,
                    startDate = iso,
                    endDate = iso,
                    startTime = l.startTime,
                    endTime = l.endTime,
                    excludeJobType = JobType.MATERIAL,
                    excludeJobId = l.id,
                    travelJobs = dayTravels,
                    materialLoads = dayLoads
                ).isNotEmpty()
            }
            if (hit) {
                val cur = map[iso] ?: CalendarDayBadge()
                map[iso] = cur.copy(hasConflict = true)
            }
        }
    }
    return map
}

/**
 * Pure helper computing registered vehicle availability on a selected ISO date.
 */
fun computeVehicleAvailabilityForDate(
    dateIso: String,
    vehicles: List<Vehicle>,
    travelJobs: List<TravelJob>,
    materialLoads: List<MaterialLoad>
): List<VehicleAvailabilityEntry> {
    val activeTravels = travelJobs.filter {
        it.status != JobStatus.CANCELLED.name &&
            dateIso in it.jobDate..(if (it.endDate < it.jobDate) it.jobDate else it.endDate)
    }
    val activeLoads = materialLoads.filter {
        it.status != JobStatus.CANCELLED.name && it.loadDate == dateIso
    }

    return vehicles.filter { !it.isArchived }.map { vehicle ->
        val vt = activeTravels.filter { it.vehicleId == vehicle.id }
        val vl = activeLoads.filter { it.vehicleId == vehicle.id }
        val totalCount = vt.size + vl.size
        val hasConflict = if (totalCount < 2) {
            false
        } else {
            vt.any { t ->
                FinanceCalculator.findConflicts(
                    vehicleId = vehicle.id,
                    driverId = null,
                    startDate = dateIso,
                    endDate = dateIso,
                    startTime = if (t.jobDate == t.endDate) t.startTime else null,
                    endTime = if (t.jobDate == t.endDate) t.endTime else null,
                    excludeJobType = JobType.TRAVEL,
                    excludeJobId = t.id,
                    travelJobs = vt,
                    materialLoads = vl
                ).isNotEmpty()
            } || vl.any { l ->
                FinanceCalculator.findConflicts(
                    vehicleId = vehicle.id,
                    driverId = null,
                    startDate = dateIso,
                    endDate = dateIso,
                    startTime = l.startTime,
                    endTime = l.endTime,
                    excludeJobType = JobType.MATERIAL,
                    excludeJobId = l.id,
                    travelJobs = vt,
                    materialLoads = vl
                ).isNotEmpty()
            }
        }
        val firstSummary = vt.firstOrNull()?.let { "${it.pickupLocation} → ${it.destination}" }
            ?: vl.firstOrNull()?.let { "${it.materialName} → ${it.destinationSite}" }
        val status = when {
            hasConflict -> VehicleDayStatus.CONFLICT
            totalCount > 0 -> VehicleDayStatus.ASSIGNED
            else -> VehicleDayStatus.AVAILABLE
        }
        VehicleAvailabilityEntry(
            vehicle = vehicle,
            status = status,
            bookingCount = totalCount,
            firstSummary = firstSummary
        )
    }.sortedWith(
        compareBy<VehicleAvailabilityEntry> {
            when (it.status) {
                VehicleDayStatus.CONFLICT -> 0
                VehicleDayStatus.ASSIGNED -> 1
                VehicleDayStatus.AVAILABLE -> 2
            }
        }.thenBy { it.vehicle.displayLabel }
    )
}

/**
 * Computes deduplicated overlap conflicts active on the selected date.
 */
fun computeDateConflicts(
    dateIso: String,
    travelJobs: List<TravelJob>,
    materialLoads: List<MaterialLoad>,
    vehicleFilterId: Long? = null
): List<BookingConflict> {
    val activeTravels = travelJobs.filter {
        it.status != JobStatus.CANCELLED.name &&
            dateIso in it.jobDate..(if (it.endDate < it.jobDate) it.jobDate else it.endDate)
    }
    val activeLoads = materialLoads.filter {
        it.status != JobStatus.CANCELLED.name && it.loadDate == dateIso
    }
    val seen = mutableSetOf<String>()
    val result = mutableListOf<BookingConflict>()
    fun consider(type: JobType, id: Long, list: List<BookingConflict>) {
        list.forEach { c ->
            val pairKey = listOf("${type.name}:$id", "${c.jobType.name}:${c.jobId}").sorted().joinToString("|")
            if (seen.add(pairKey)) result.add(c)
        }
    }
    activeTravels.filter { vehicleFilterId == null || it.vehicleId == vehicleFilterId }.forEach { t ->
        consider(
            JobType.TRAVEL, t.id,
            FinanceCalculator.findConflicts(
                vehicleId = t.vehicleId,
                driverId = t.driverId,
                startDate = dateIso,
                endDate = dateIso,
                startTime = if (t.jobDate == t.endDate) t.startTime else null,
                endTime = if (t.jobDate == t.endDate) t.endTime else null,
                excludeJobType = JobType.TRAVEL,
                excludeJobId = t.id,
                travelJobs = activeTravels,
                materialLoads = activeLoads
            )
        )
    }
    activeLoads.filter { vehicleFilterId == null || it.vehicleId == vehicleFilterId }.forEach { l ->
        consider(
            JobType.MATERIAL, l.id,
            FinanceCalculator.findConflicts(
                vehicleId = l.vehicleId,
                driverId = l.driverId,
                startDate = dateIso,
                endDate = dateIso,
                startTime = l.startTime,
                endTime = l.endTime,
                excludeJobType = JobType.MATERIAL,
                excludeJobId = l.id,
                travelJobs = activeTravels,
                materialLoads = activeLoads
            )
        )
    }
    return result
}

private fun monthYearLabelLocalized(year: Int, monthZeroBased: Int, isTa: Boolean): String {
    val cal = Calendar.getInstance().apply {
        clear()
        set(year, monthZeroBased, 1)
    }
    val locale = if (isTa) Locale.forLanguageTag("ta-IN") else Locale.ENGLISH
    return SimpleDateFormat("MMMM yyyy", locale).format(cal.time)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    state: LedgerUiState,
    onAddTravelForDate: (String) -> Unit,
    onAddLoadForDate: (String) -> Unit,
    onEditTravel: (TravelJob) -> Unit,
    onEditLoad: (MaterialLoad) -> Unit,
    onBack: (() -> Unit)? = null,
    embedded: Boolean = false
) {
    if (onBack != null && !embedded) BackHandler { onBack() }
    val s = LocalStrings.current
    val isTa = LocalAppLanguage.current == AppLanguage.TAMIL
    val today = remember { DateUtil.todayIso() }
    val initialYm = remember { DateUtil.currentYearMonth() }

    var isMonthly by remember { mutableStateOf(true) }
    var currentYear by remember { mutableIntStateOf(initialYm.first) }
    var currentMonth by remember { mutableIntStateOf(initialYm.second) } // 0..11
    var selectedDate by remember { mutableStateOf(today) }
    var selectedVehicleFilter by remember { mutableStateOf<Long?>(null) }

    val badges = remember(state.travelJobs, state.materialLoads, selectedVehicleFilter) {
        computeCalendarBadges(state.travelJobs, state.materialLoads, selectedVehicleFilter)
    }

    val vehicleAvailability = remember(selectedDate, state.vehicles, state.travelJobs, state.materialLoads) {
        computeVehicleAvailabilityForDate(selectedDate, state.vehicles, state.travelJobs, state.materialLoads)
    }

    val selectedConflicts = remember(selectedDate, state.travelJobs, state.materialLoads, selectedVehicleFilter) {
        computeDateConflicts(selectedDate, state.travelJobs, state.materialLoads, selectedVehicleFilter)
    }

    val conflictingJobKeys = remember(selectedConflicts, state.travelJobs, state.materialLoads, selectedDate) {
        val keys = mutableSetOf<String>()
        val dayTravels = state.travelJobs.filter {
            it.status != JobStatus.CANCELLED.name &&
                selectedDate in it.jobDate..(if (it.endDate < it.jobDate) it.jobDate else it.endDate)
        }
        val dayLoads = state.materialLoads.filter {
            it.status != JobStatus.CANCELLED.name && it.loadDate == selectedDate
        }
        dayTravels.forEach { t ->
            val hit = FinanceCalculator.findConflicts(
                vehicleId = t.vehicleId,
                driverId = t.driverId,
                startDate = selectedDate,
                endDate = selectedDate,
                startTime = if (t.jobDate == t.endDate) t.startTime else null,
                endTime = if (t.jobDate == t.endDate) t.endTime else null,
                excludeJobType = JobType.TRAVEL,
                excludeJobId = t.id,
                travelJobs = dayTravels,
                materialLoads = dayLoads
            )
            if (hit.isNotEmpty()) keys.add("T:${t.id}")
        }
        dayLoads.forEach { l ->
            val hit = FinanceCalculator.findConflicts(
                vehicleId = l.vehicleId,
                driverId = l.driverId,
                startDate = selectedDate,
                endDate = selectedDate,
                startTime = l.startTime,
                endTime = l.endTime,
                excludeJobType = JobType.MATERIAL,
                excludeJobId = l.id,
                travelJobs = dayTravels,
                materialLoads = dayLoads
            )
            if (hit.isNotEmpty()) keys.add("M:${l.id}")
        }
        keys
    }

    val selectedTravels = remember(state.travelJobs, selectedDate, selectedVehicleFilter) {
        state.travelJobs
            .filter { selectedDate in it.jobDate..(if (it.endDate < it.jobDate) it.jobDate else it.endDate) }
            .filter { selectedVehicleFilter == null || it.vehicleId == selectedVehicleFilter }
    }
    val selectedLoads = remember(state.materialLoads, selectedDate, selectedVehicleFilter) {
        state.materialLoads
            .filter { it.loadDate == selectedDate }
            .filter { selectedVehicleFilter == null || it.vehicleId == selectedVehicleFilter }
    }

    val upcomingEntries = remember(state.travelJobs, state.materialLoads, today, selectedVehicleFilter, state.vehicleMap) {
        val list = mutableListOf<UpcomingCalendarEntry>()
        state.travelJobs
            .filter { it.status != JobStatus.CANCELLED.name && it.jobDate > today }
            .filter { selectedVehicleFilter == null || it.vehicleId == selectedVehicleFilter }
            .forEach { j ->
                val veh = j.vehicleId?.let { state.vehicleMap[it]?.regNumber } ?: if (isTa) "வாகனம் இல்லை" else "Unassigned"
                list.add(
                    UpcomingCalendarEntry(
                        key = "ut_${j.id}",
                        dateIso = j.jobDate,
                        title = "${j.pickupLocation} → ${j.destination}",
                        subtitle = "$veh · ${j.customerNameSnapshot}",
                        isMaterial = false,
                        amountPaise = j.agreedFarePaise
                    )
                )
            }
        state.materialLoads
            .filter { it.status != JobStatus.CANCELLED.name && it.loadDate > today }
            .filter { selectedVehicleFilter == null || it.vehicleId == selectedVehicleFilter }
            .forEach { l ->
                val veh = l.vehicleId?.let { state.vehicleMap[it]?.regNumber } ?: if (isTa) "வாகனம் இல்லை" else "Unassigned"
                list.add(
                    UpcomingCalendarEntry(
                        key = "um_${l.id}",
                        dateIso = l.loadDate,
                        title = "${l.materialName} → ${l.destinationSite}",
                        subtitle = "$veh · ${l.customerNameSnapshot.ifBlank { "-" }}",
                        isMaterial = true,
                        amountPaise = l.customerInvoicePaise
                    )
                )
            }
        list.sortedBy { it.dateIso }.take(4)
    }

    val monthCells = remember(currentYear, currentMonth) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(currentYear, currentMonth, 1)
        }
        val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<String?>()
        repeat(firstDayOffset) { cells.add(null) }
        for (day in 1..maxDay) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            cells.add(DateUtil.formatCalendar(cal))
        }
        while (cells.size % 7 != 0) cells.add(null)
        cells
    }

    val weekCells = remember(selectedDate) {
        val (ws, _) = DateUtil.weekRange(selectedDate, weekStartsMonday = true)
        (0..6).map { DateUtil.addDays(ws, it) }
    }

    val dowLabels = remember(isTa) {
        if (isTa) listOf("தி", "செ", "பு", "வி", "வெ", "ச", "ஞா")
        else listOf("M", "T", "W", "T", "F", "S", "S")
    }

    fun jumpToDate(iso: String) {
        selectedDate = iso
        DateUtil.parseIsoToCalendar(iso)?.let { cal ->
            currentYear = cal.get(Calendar.YEAR)
            currentMonth = cal.get(Calendar.MONTH)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KanakIcyBackground)
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = if (embedded) 4.dp else 12.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!embedded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("calendar_back_btn")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = KanakNavy)
                            }
                        }
                        Text(s.navCalendar, style = MaterialTheme.typography.headlineMedium, color = KanakNavy)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = isMonthly,
                            onClick = { isMonthly = true },
                            label = { Text(s.month) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KanakSkyContainer,
                                selectedLabelColor = KanakRoyalBlue
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_month_chip")
                        )
                        FilterChip(
                            selected = !isMonthly,
                            onClick = { isMonthly = false },
                            label = { Text(s.week) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KanakSkyContainer,
                                selectedLabelColor = KanakRoyalBlue
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_week_chip")
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = isMonthly,
                            onClick = { isMonthly = true },
                            label = { Text(s.month) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KanakSkyContainer,
                                selectedLabelColor = KanakRoyalBlue
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_month_chip")
                        )
                        FilterChip(
                            selected = !isMonthly,
                            onClick = { isMonthly = false },
                            label = { Text(s.week) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KanakSkyContainer,
                                selectedLabelColor = KanakRoyalBlue
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_week_chip")
                        )
                    }
                    AssistChip(
                        onClick = { jumpToDate(today) },
                        leadingIcon = { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp), tint = KanakOrange) },
                        label = { Text(if (isTa) "இன்று" else "Today", color = KanakNavy) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_today_btn")
                    )
                }
            }
        }

        // Vehicle filter strip for single-vehicle monthly availability
        if (state.activeVehicles.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedVehicleFilter == null,
                        onClick = { selectedVehicleFilter = null },
                        leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isTa) "அனைத்து வாகனங்கள்" else "All Vehicles") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KanakRoyalBlue,
                            selectedLabelColor = SurfaceWhite,
                            selectedLeadingIconColor = SurfaceWhite
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_filter_all_vehicles")
                    )
                    state.activeVehicles.forEach { v ->
                        FilterChip(
                            selected = selectedVehicleFilter == v.id,
                            onClick = { selectedVehicleFilter = if (selectedVehicleFilter == v.id) null else v.id },
                            label = { Text(v.regNumber.ifBlank { v.displayLabel }, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KanakOrange,
                                selectedLabelColor = SurfaceWhite
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_filter_vehicle_${v.id}")
                        )
                    }
                }
            }
        }

        // Calendar grid card
        item {
            SectionCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isMonthly) {
                                if (currentMonth == 0) { currentMonth = 11; currentYear-- } else currentMonth--
                            } else {
                                jumpToDate(DateUtil.addDays(selectedDate, -7))
                            }
                        },
                        modifier = Modifier.testTag("calendar_prev_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = if (isTa) "முந்தைய மாதம்" else "Previous",
                            tint = KanakNavy
                        )
                    }
                    Text(
                        text = if (isMonthly) monthYearLabelLocalized(currentYear, currentMonth, isTa)
                        else "${DateUtil.shortDate(weekCells.first())} – ${DateUtil.shortDate(weekCells.last())}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = KanakNavy
                    )
                    IconButton(
                        onClick = {
                            if (isMonthly) {
                                if (currentMonth == 11) { currentMonth = 0; currentYear++ } else currentMonth++
                            } else {
                                jumpToDate(DateUtil.addDays(selectedDate, 7))
                            }
                        },
                        modifier = Modifier.testTag("calendar_next_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isTa) "அடுத்த மாதம்" else "Next",
                            tint = KanakNavy
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    dowLabels.forEach { dow ->
                        Text(
                            text = dow,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                val rows = if (isMonthly) monthCells.chunked(7) else listOf(weekCells)
                rows.forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { iso ->
                            if (iso == null) {
                                Spacer(Modifier.weight(1f).aspectRatio(0.95f))
                            } else {
                                val dayNum = iso.takeLast(2).toIntOrNull()?.toString() ?: ""
                                val isSelected = iso == selectedDate
                                val isToday = iso == today
                                val badge = badges[iso] ?: CalendarDayBadge()
                                val dayCd = buildString {
                                    append(DateUtil.displayDate(iso))
                                    if (badge.travelCount > 0) {
                                        append(if (isTa) ", ${badge.travelCount} பயணம்" else ", ${badge.travelCount} trip")
                                    }
                                    if (badge.loadCount > 0) {
                                        append(if (isTa) ", ${badge.loadCount} லோடு" else ", ${badge.loadCount} load")
                                    }
                                    if (badge.hasConflict) {
                                        append(if (isTa) ", மோதல் எச்சரிக்கை" else ", booking conflict")
                                    }
                                    if (isSelected) {
                                        append(if (isTa) ", தேர்வு செய்யப்பட்டது" else ", selected")
                                    }
                                }
                                Surface(
                                    onClick = { selectedDate = iso },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> KanakRoyalBlue
                                        badge.hasConflict -> WarningContainer
                                        isToday -> KanakSkyContainer
                                        else -> SurfaceWhite
                                    },
                                    border = when {
                                        badge.hasConflict && !isSelected -> BorderStroke(1.2.dp, WarningAmber)
                                        isToday && !isSelected -> BorderStroke(1.2.dp, KanakOrange)
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.92f)
                                        .padding(2.dp)
                                        .semantics {
                                            contentDescription = dayCd
                                            selected = isSelected
                                        }
                                        .testTag("calendar_day_$iso")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Text(
                                            text = dayNum,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = when {
                                                isSelected -> SurfaceWhite
                                                badge.hasConflict -> OnWarningContainer
                                                else -> KanakNavy
                                            }
                                        )
                                        if (badge.total > 0 || badge.hasConflict) {
                                            Spacer(Modifier.height(2.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (badge.travelCount > 0) {
                                                    Box(
                                                        Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) SurfaceWhite else KanakRoyalBlue)
                                                    )
                                                }
                                                if (badge.loadCount > 0) {
                                                    Box(
                                                        Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) KanakPeachContainer else KanakOrange)
                                                    )
                                                }
                                                if (badge.hasConflict) {
                                                    Box(
                                                        Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(DangerRed)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${badge.total}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = if (isSelected) SurfaceWhite.copy(alpha = 0.88f)
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Compact legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(KanakRoyalBlue, s.travels)
                    LegendDot(KanakOrange, s.materialSupply)
                    LegendDot(DangerRed, if (isTa) "மோதல்" else "Conflict")
                }
            }
        }

        // Selected day header + Today shortcut + quick draft future booking actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${DateUtil.dayOfWeekShort(selectedDate)}, ${DateUtil.displayDate(selectedDate)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = KanakNavy
                    )
                    if (selectedDate > today) {
                        Text(
                            text = if (isTa) "எதிர்கால முன்பதிவு தேதி" else "Future booking date",
                            style = MaterialTheme.typography.labelSmall,
                            color = KanakOrange
                        )
                    }
                }
                if (!embedded && selectedDate != today) {
                    AssistChip(
                        onClick = { jumpToDate(today) },
                        leadingIcon = { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp), tint = KanakOrange) },
                        label = { Text(if (isTa) "இன்று" else "Today", color = KanakNavy) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("calendar_today_btn")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onAddTravelForDate(selectedDate) },
                    border = BorderStroke(1.dp, KanakRoyalBlue),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("calendar_add_travel_btn")
                ) {
                    Icon(Icons.Default.AddRoad, contentDescription = null, tint = KanakRoyalBlue)
                    Spacer(Modifier.width(6.dp))
                    Text(s.addTravel, color = KanakRoyalBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onAddLoadForDate(selectedDate) },
                    border = BorderStroke(1.dp, KanakOrange),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("calendar_add_load_btn")
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = KanakOrange)
                    Spacer(Modifier.width(6.dp))
                    Text(s.addLoad, color = KanakOrange, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Conflict warning banner for selected date
        if (selectedConflicts.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DangerContainer,
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_conflict_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = DangerRed)
                            Text(
                                text = if (isTa) {
                                    "இரட்டை முன்பதிவு எச்சரிக்கை (${selectedConflicts.size})"
                                } else {
                                    "Booking Conflict Warning (${selectedConflicts.size})"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = OnDangerContainer
                            )
                        }
                        selectedConflicts.forEach { c ->
                            val who = listOfNotNull(
                                if (c.isVehicleConflict) (if (isTa) "வாகனம்" else "Vehicle") else null,
                                if (c.isDriverConflict) (if (isTa) "ஓட்டுநர்" else "Driver") else null
                            ).joinToString(" & ")
                            Text(
                                text = "$who: ${c.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnDangerContainer
                            )
                        }
                        Text(
                            text = if (isTa) "திருத்த அல்லது மாற்ற கீழே உள்ள பதிவைத் தட்டவும்." else "Tap a booking below to edit or reschedule.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnDangerContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Vehicle availability card for the selected date
        item {
            SectionCard(
                modifier = Modifier.testTag("calendar_vehicle_availability_card"),
                contentPadding = PaddingValues(14.dp)
            ) {
                val availCount = vehicleAvailability.count { it.status == VehicleDayStatus.AVAILABLE }
                val busyCount = vehicleAvailability.count { it.status == VehicleDayStatus.ASSIGNED }
                val conflictCount = vehicleAvailability.count { it.status == VehicleDayStatus.CONFLICT }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isTa) "வாகன இருப்பு நிலை" else "Vehicle Availability",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = KanakNavy
                    )
                    if (vehicleAvailability.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                label = "$availCount ${if (isTa) "தயார்" else "Free"}",
                                containerColor = MintContainer,
                                contentColor = MintGreen
                            )
                            StatusPill(
                                label = "$busyCount ${if (isTa) "பணி" else "Busy"}",
                                containerColor = KanakSkyContainer,
                                contentColor = KanakRoyalBlue
                            )
                            if (conflictCount > 0) {
                                StatusPill(
                                    label = "$conflictCount ${if (isTa) "மோதல்" else "Conflict"}",
                                    containerColor = DangerContainer,
                                    contentColor = DangerRed
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (vehicleAvailability.isEmpty()) {
                    Text(
                        text = if (isTa) "வாகனங்கள் சேர்க்கப்படவில்லை. மேலும் → வாகனங்கள் பகுதியில் சேர்க்கலாம்." else "No registered vehicles yet. Add vehicles in More → Vehicles to track availability.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        vehicleAvailability.forEach { entry ->
                            val (bg, fg, icon) = when (entry.status) {
                                VehicleDayStatus.AVAILABLE -> Triple(MintContainer, MintGreen, Icons.Default.CheckCircle)
                                VehicleDayStatus.ASSIGNED -> Triple(KanakSkyContainer, KanakRoyalBlue, Icons.Default.Schedule)
                                VehicleDayStatus.CONFLICT -> Triple(DangerContainer, DangerRed, Icons.Default.WarningAmber)
                            }
                            val statusText = when (entry.status) {
                                VehicleDayStatus.AVAILABLE -> s.available
                                VehicleDayStatus.ASSIGNED -> s.busy
                                VehicleDayStatus.CONFLICT -> if (isTa) "மோதல்" else "Conflict"
                            }
                            Surface(
                                onClick = {
                                    selectedVehicleFilter = if (selectedVehicleFilter == entry.vehicle.id) null else entry.vehicle.id
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = if (selectedVehicleFilter == entry.vehicle.id) BorderStroke(1.5.dp, KanakOrange) else null,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = "${entry.vehicle.displayLabel}: $statusText"
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                    Column {
                                        Text(
                                            text = entry.vehicle.regNumber.ifBlank { entry.vehicle.displayLabel },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = KanakNavy,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (entry.bookingCount > 0) "$statusText (${entry.bookingCount})" else statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scheduled bookings for selected date
        if (selectedTravels.isEmpty() && selectedLoads.isEmpty()) {
            item {
                SectionCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = KanakRoyalBlue,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (isTa) {
                                "${DateUtil.displayDate(selectedDate)} அன்று பயணம் அல்லது லோடு பதிவு இல்லை. மேலே உள்ள பொத்தானால் புதிய முன்பதிவு சேர்க்கலாம்."
                            } else {
                                "No trips or material loads scheduled on ${DateUtil.displayDate(selectedDate)}. Use the buttons above to draft a booking."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(selectedTravels, key = { "ct_${it.id}" }) { job ->
                val isConflicted = "T:${job.id}" in conflictingJobKeys
                SectionCard(
                    onClick = { onEditTravel(job) },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("calendar_travel_card_${job.id}")
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(s.travels, DomainColors.travelsBg, DomainColors.travelsAccent)
                            if (isConflicted) {
                                StatusPill(
                                    label = if (isTa) "மோதல்" else "Conflict",
                                    containerColor = DangerContainer,
                                    contentColor = DangerRed
                                )
                            }
                        }
                        JobStatusPill(job.status.toJobStatus(), isTa)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${job.pickupLocation} → ${job.destination}", style = MaterialTheme.typography.titleSmall, color = KanakNavy)
                    val veh = job.vehicleId?.let { state.vehicleMap[it]?.displayLabel }
                        ?: if (isTa) "வாகனம் தேர்வாகவில்லை" else "Unassigned vehicle"
                    val drv = job.driverId?.let { state.driverMap[it]?.name }
                        ?: if (isTa) "ஓட்டுநர் இல்லை" else "No driver"
                    Text("${job.customerNameSnapshot} · $veh · $drv", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!job.startTime.isNullOrBlank()) {
                        Text(
                            text = "${if (isTa) "நேரம்" else "Time"}: ${job.startTime}${if (!job.endTime.isNullOrBlank()) " – ${job.endTime}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = KanakRoyalBlue
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(Money.formatInr(job.agreedFarePaise), style = MoneyTextStyle, color = KanakRoyalBlue)
                }
            }
            items(selectedLoads, key = { "cm_${it.id}" }) { load ->
                val isConflicted = "M:${load.id}" in conflictingJobKeys
                SectionCard(
                    onClick = { onEditLoad(load) },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("calendar_load_card_${load.id}")
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(s.materialSupply, DomainColors.materialsBg, DomainColors.materialsAccent)
                            if (isConflicted) {
                                StatusPill(
                                    label = if (isTa) "மோதல்" else "Conflict",
                                    containerColor = DangerContainer,
                                    contentColor = DangerRed
                                )
                            }
                        }
                        JobStatusPill(load.status.toJobStatus(), isTa)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${load.materialName} → ${load.destinationSite}", style = MaterialTheme.typography.titleSmall, color = KanakNavy)
                    val veh = load.vehicleId?.let { state.vehicleMap[it]?.displayLabel }
                        ?: if (isTa) "வாகனம் தேர்வாகவில்லை" else "Unassigned vehicle"
                    Text("${load.customerNameSnapshot.ifBlank { "-" }} · $veh", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!load.startTime.isNullOrBlank()) {
                        Text(
                            text = "${if (isTa) "நேரம்" else "Time"}: ${load.startTime}${if (!load.endTime.isNullOrBlank()) " – ${load.endTime}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(Money.formatInr(load.customerInvoicePaise), style = MoneyTextStyle, color = IndigoSecondary)
                }
            }
        }

        // Upcoming future bookings quick-jump list
        if (upcomingEntries.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = s.futureBookings,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = KanakNavy
                )
            }
            items(upcomingEntries, key = { it.key }) { item ->
                SectionCard(
                    onClick = { jumpToDate(item.dateIso) },
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateUtil.displayDate(item.dateIso),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (item.isMaterial) KanakOrange else KanakRoyalBlue
                            )
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = KanakNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = Money.formatInr(item.amountPaise),
                            style = MoneyTextStyle.copy(fontSize = 14.sp),
                            color = if (item.isMaterial) IndigoSecondary else KanakRoyalBlue
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
