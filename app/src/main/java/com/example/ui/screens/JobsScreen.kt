package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MaterialLoad
import com.example.data.TravelJob
import com.example.data.toJobStatus
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobType
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.Qty
import com.example.ui.LedgerUiState
import com.example.ui.components.DomainColors
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JobStatusPill
import com.example.ui.components.KanakifyMiniVectorBadge
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    state: LedgerUiState,
    initialTab: Int = 0,
    onAddTravel: () -> Unit,
    onEditTravel: (TravelJob) -> Unit,
    onAddLoad: () -> Unit,
    onEditLoad: (MaterialLoad) -> Unit,
    onAddTravelForDate: (String) -> Unit = { onAddTravel() },
    onAddLoadForDate: (String) -> Unit = { onAddLoad() },
    onOpenCalendar: () -> Unit = {},
    onOpenVoiceEntry: () -> Unit = {}
) {
    val s = LocalStrings.current
    val isTa = LocalAppLanguage.current == AppLanguage.TAMIL
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) } // 0=TRAVELS, 1=MATERIALS
    var showInlineCalendar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterDate by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val vMap = state.vehicleMap
    val dMap = state.driverMap

    val filteredTravels = remember(state.travelJobs, searchQuery, filterDate) {
        val q = searchQuery.trim().lowercase()
        state.travelJobs.filter { j ->
            val dateOk = filterDate == null || filterDate!! in j.jobDate..j.endDate
            val queryOk = q.isEmpty() ||
                j.pickupLocation.lowercase().contains(q) ||
                j.destination.lowercase().contains(q) ||
                j.customerNameSnapshot.lowercase().contains(q) ||
                (j.vehicleId?.let { vMap[it]?.displayLabel?.lowercase()?.contains(q) } == true)
            dateOk && queryOk
        }
    }

    val filteredLoads = remember(state.materialLoads, searchQuery, filterDate) {
        val q = searchQuery.trim().lowercase()
        state.materialLoads.filter { l ->
            val dateOk = filterDate == null || l.loadDate == filterDate
            val queryOk = q.isEmpty() ||
                l.materialName.lowercase().contains(q) ||
                l.destinationSite.lowercase().contains(q) ||
                l.customerNameSnapshot.lowercase().contains(q) ||
                l.supplierNameSnapshot.lowercase().contains(q) ||
                (l.vehicleId?.let { vMap[it]?.displayLabel?.lowercase()?.contains(q) } == true)
            dateOk && queryOk
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = KanakIcyBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) onAddTravel() else onAddLoad() },
                containerColor = if (selectedTab == 0) KanakRoyalBlue else KanakOrange,
                contentColor = SurfaceWhite,
                modifier = Modifier.testTag("jobs_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (selectedTab == 0) s.addTravel else s.addLoad)
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.navJobs, style = MaterialTheme.typography.headlineMedium, color = KanakNavy)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenVoiceEntry,
                        modifier = Modifier.testTag("jobs_voice_entry_btn")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = s.voiceEntry, tint = KanakOrange)
                    }
                    TextButton(
                        onClick = { showInlineCalendar = !showInlineCalendar },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("jobs_open_calendar_btn")
                    ) {
                        Icon(
                            if (showInlineCalendar) Icons.AutoMirrored.Filled.ViewList else Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = KanakRoyalBlue
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (showInlineCalendar) (if (isTa) "பட்டியல்" else "List") else s.navCalendar,
                            color = KanakRoyalBlue
                        )
                    }
                }
            }

            if (showInlineCalendar) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CalendarScreen(
                        state = state,
                        onAddTravelForDate = onAddTravelForDate,
                        onAddLoadForDate = onAddLoadForDate,
                        onEditTravel = onEditTravel,
                        onEditLoad = onEditLoad,
                        embedded = true
                    )
                }
            } else {
            // Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceWhite
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${s.travels.uppercase()} (${state.travelJobs.size})", maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("jobs_tab_travels")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${s.materialSupply.uppercase()} (${state.materialLoads.size})", maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("jobs_tab_materials")
                )
            }

            // Search + Date Filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchInputBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = s.search,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = filterDate != null,
                    onClick = { showDatePicker = true },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = {
                        Text(filterDate?.let { DateUtil.shortDate(it) } ?: s.allDates)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                if (filterDate != null) {
                    IconButton(onClick = { filterDate = null }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear date filter")
                    }
                }
            }

            // List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("jobs_scroll_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedTab == 0) {
                    if (filteredTravels.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KanakifyMiniVectorBadge(kind = "bus", size = 64.dp)
                                EmptyStateCard(
                                    icon = Icons.Default.DirectionsBus,
                                    title = s.noTravelsFound,
                                    message = if (isTa) "புதிய பயணம் சேர்க்க + அழுத்தவும்." else "Tap + to book a tourist van, bus, or car trip.",
                                    actionLabel = s.addTravel,
                                    onAction = onAddTravel
                                )
                            }
                        }
                    } else {
                        items(filteredTravels, key = { "tr_${it.id}" }) { job ->
                            val paid = state.allocatedForJob(JobType.TRAVEL, job.id, PartyType.CUSTOMER)
                            val due = (job.agreedFarePaise - paid).coerceAtLeast(0L)
                            SectionCard(onClick = { onEditTravel(job) }, contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (job.jobDate == job.endDate) DateUtil.displayDate(job.jobDate)
                                        else "${DateUtil.shortDate(job.jobDate)} – ${DateUtil.displayDate(job.endDate)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TealPrimary
                                    )
                                    JobStatusPill(job.status.toJobStatus(), isTa)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("${job.pickupLocation} → ${job.destination}", style = MaterialTheme.typography.titleMedium)
                                val vText = job.vehicleId?.let { vMap[it]?.displayLabel } ?: "Unassigned vehicle"
                                val dText = job.driverId?.let { dMap[it]?.name } ?: "No driver"
                                Text("${job.customerNameSnapshot} · $vText · $dText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Fare: ${Money.formatInr(job.agreedFarePaise)}", style = MoneyTextStyle.copy(fontSize = 14.sp))
                                    StatusPill(
                                        label = if (due == 0L) "Paid" else "Due ${Money.formatInr(due)}",
                                        containerColor = if (due == 0L) DomainColors.positiveBg else DomainColors.alertBg,
                                        contentColor = if (due == 0L) DomainColors.positiveAccent else DomainColors.alertAccent
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (filteredLoads.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KanakifyMiniVectorBadge(kind = "tipper", size = 64.dp)
                                EmptyStateCard(
                                    icon = Icons.Default.LocalShipping,
                                    title = s.noLoadsFound,
                                    message = if (isTa) "புதிய லோடு சேர்க்க + அழுத்தவும்." else "Tap + to record Sand, M-Sand, Blue Metal, Cement, or custom material loads.",
                                    actionLabel = s.addLoad,
                                    onAction = onAddLoad
                                )
                            }
                        }
                    } else {
                        items(filteredLoads, key = { "ml_${it.id}" }) { load ->
                            SectionCard(onClick = { onEditLoad(load) }, contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${DateUtil.displayDate(load.loadDate)} · ${Qty.format(load.quantityMilli)} ${load.unit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = IndigoSecondary
                                    )
                                    JobStatusPill(load.status.toJobStatus(), isTa)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("${load.materialName} → ${load.destinationSite}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "From: ${load.supplierNameSnapshot.ifBlank { "-" }}  |  To: ${load.customerNameSnapshot.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val vText = load.vehicleId?.let { vMap[it]?.regNumber } ?: "Unassigned"
                                Text("Vehicle: $vText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Buy: ${Money.formatInr(load.purchaseTotalPaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp), color = DomainColors.alertAccent)
                                    Text("Bill: ${Money.formatInr(load.customerInvoicePaise)}", style = MoneyTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = IndigoSecondary)
                                }
                            }
                        }
                    }
                }
            }
            } // end else (!showInlineCalendar)
        }
    }

    if (showDatePicker) {
        val statePicker = rememberDatePickerState(
            initialSelectedDateMillis = filterDate?.let { DateUtil.toUtcMillis(it) } ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    statePicker.selectedDateMillis?.let { filterDate = DateUtil.fromMillis(it) }
                    showDatePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = statePicker)
        }
    }
}
