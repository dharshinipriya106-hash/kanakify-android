package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Customer
import com.example.data.Driver
import com.example.data.MaintenanceLog
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.Vehicle
import com.example.data.toCustomerType
import com.example.data.toVehicleCategory
import com.example.domain.CustomerType
import com.example.domain.DateUtil
import com.example.domain.Money
import com.example.domain.PaymentMode
import com.example.domain.PhoneUtil
import com.example.domain.VehicleCategory
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DocUrgencyPill
import com.example.ui.components.DomainColors
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OrangeTertiary
import com.example.ui.theme.RegNumberStyle
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehiclesScreen(
    state: LedgerUiState,
    onSaveVehicle: (Vehicle, (RepoResult<Long>) -> Unit) -> Unit,
    onCheckLinks: (Long, (Int) -> Unit) -> Unit,
    onDeleteOrArchive: (Long, Boolean) -> Unit,
    onSaveMaintenance: (MaintenanceLog, Boolean, PaymentMode, (RepoResult<Long>) -> Unit) -> Unit,
    onDeleteMaintenance: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var search by remember { mutableStateOf("") }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var detailVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var deleteDialogTarget by remember { mutableStateOf<Pair<Vehicle, Int>?>(null) }

    val filtered = remember(state.vehicles, search) {
        val q = search.trim().lowercase()
        state.vehicles.filter {
            q.isEmpty() || it.regNumber.lowercase().contains(q) || it.nickname.lowercase().contains(q)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text("Vehicles (${state.activeVehicles.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingVehicle = null; showForm = true },
                containerColor = TealPrimary,
                contentColor = SurfaceWhite
            ) { Icon(Icons.Default.Add, contentDescription = "Add Vehicle") }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            SearchInputBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search reg number or nickname...",
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.DirectionsBus,
                            title = "No vehicles added",
                            message = "Add tourist vans, buses, cars, tipper lorries, or tractors.",
                            actionLabel = "Add Vehicle",
                            onAction = { editingVehicle = null; showForm = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { v ->
                        val tripsCount = state.travelJobs.count { it.vehicleId == v.id } + state.materialLoads.count { it.vehicleId == v.id }
                        val docsDue = state.documents.count { it.vehicleId == v.id && DateUtil.daysBetween(DateUtil.todayIso(), it.expiryDate) <= 30 }
                        SectionCard(onClick = { detailVehicle = v }, contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(v.regNumber, style = RegNumberStyle, color = TealPrimary)
                                        if (v.isArchived) StatusPill("Archived", DomainColors.alertBg, DomainColors.alertAccent)
                                    }
                                    Text(
                                        "${v.category.toVehicleCategory().labelEn}${if (v.nickname.isNotBlank()) " · ${v.nickname}" else ""}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        "Condition: ${v.conditionNote.ifBlank { "Good" }} · $tripsCount trips/loads${if (docsDue > 0) " · $docsDue doc due" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingVehicle = v; showForm = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit vehicle")
                                }
                                IconButton(onClick = {
                                    onCheckLinks(v.id) { links -> deleteDialogTarget = v to links }
                                }) {
                                    Icon(
                                        if (v.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                        contentDescription = "Archive or delete vehicle",
                                        tint = if (v.isArchived) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        VehicleFormDialog(
            existing = editingVehicle,
            onSave = { v, onErr ->
                onSaveVehicle(v) { res ->
                    if (res is RepoResult.Success) showForm = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDismiss = { showForm = false }
        )
    }

    detailVehicle?.let { dv ->
        val freshVehicle = state.vehicleMap[dv.id] ?: dv
        VehicleDetailDialog(
            state = state,
            vehicle = freshVehicle,
            onEdit = { editingVehicle = freshVehicle; showForm = true },
            onSaveMaintenance = onSaveMaintenance,
            onDeleteMaintenance = onDeleteMaintenance,
            onDismiss = { detailVehicle = null }
        )
    }

    deleteDialogTarget?.let { (v, links) ->
        ConfirmActionDialog(
            title = if (v.isArchived) "Restore ${v.regNumber}?" else if (links > 0) "Archive ${v.regNumber}?" else "Delete or Archive?",
            message = when {
                v.isArchived -> "This makes the vehicle active again for new bookings."
                links > 0 -> "This vehicle has $links linked records (jobs/expenses/documents). It cannot be deleted directly—archiving keeps all past reports intact."
                else -> "No linked records found. Delete permanently or archive it."
            },
            confirmLabel = if (v.isArchived) "Restore" else if (links > 0) "Archive" else "Delete",
            isDestructive = !v.isArchived && links == 0,
            onConfirm = { onDeleteOrArchive(v.id, links > 0 || v.isArchived) },
            onDismiss = { deleteDialogTarget = null }
        )
    }
}

@Composable
private fun VehicleFormDialog(
    existing: Vehicle?,
    onSave: (Vehicle, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var reg by remember { mutableStateOf(existing?.regNumber ?: "") }
    var category by remember { mutableStateOf(existing?.category?.toVehicleCategory() ?: VehicleCategory.TOURIST_VAN) }
    var nickname by remember { mutableStateOf(existing?.nickname ?: "") }
    var condition by remember { mutableStateOf(existing?.conditionNote ?: "Good") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Vehicle" else "Edit Vehicle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = reg, onValueChange = { reg = it.uppercase(); err = null }, label = { Text("Registration No. *") }, placeholder = { Text("TN 58 AB 1234") }, singleLine = true)
                DropdownPickerField("Category", category.labelEn, VehicleCategory.entries, { it.labelEn }, { category = it })
                OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text("Nickname (Optional)") }, placeholder = { Text("e.g. White Innova") }, singleLine = true)
                OutlinedTextField(value = condition, onValueChange = { condition = it }, label = { Text("Current Condition / Status") }, singleLine = true)
                err?.let { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = Vehicle(
                        id = existing?.id ?: 0L,
                        regNumber = reg.trim().uppercase(),
                        category = category.name,
                        nickname = nickname.trim(),
                        conditionNote = condition.trim().ifBlank { "Good" },
                        isArchived = existing?.isArchived ?: false
                    )
                    onSave(v) { err = it }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehicleDetailDialog(
    state: LedgerUiState,
    vehicle: Vehicle,
    onEdit: () -> Unit,
    onSaveMaintenance: (MaintenanceLog, Boolean, PaymentMode, (RepoResult<Long>) -> Unit) -> Unit,
    onDeleteMaintenance: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    var tab by remember { mutableIntStateOf(0) } // 0=Trips/Loads, 1=Maintenance, 2=Expenses, 3=Docs
    var showAddService by remember { mutableStateOf(false) }

    val vTravels = remember(state.travelJobs, vehicle.id) { state.travelJobs.filter { it.vehicleId == vehicle.id } }
    val vLoads = remember(state.materialLoads, vehicle.id) { state.materialLoads.filter { it.vehicleId == vehicle.id } }
    val vExpenses = remember(state.expenses, vehicle.id) { state.expenses.filter { it.vehicleId == vehicle.id } }
    val vMaint = remember(state.maintenanceLogs, vehicle.id) { state.maintenanceLogs.filter { it.vehicleId == vehicle.id } }
    val vDocs = remember(state.documents, vehicle.id) { state.documents.filter { it.vehicleId == vehicle.id } }
    val totalExp = vExpenses.sumOf { it.amountPaise }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentWindowInsets = WindowInsets(0),
            containerColor = SlateBackground,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(vehicle.regNumber, style = RegNumberStyle)
                            Text("${vehicle.category.toVehicleCategory().labelEn}${if (vehicle.nickname.isNotBlank()) " · ${vehicle.nickname}" else ""}", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close") } },
                    actions = { IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
                )
            },
            floatingActionButton = {
                if (tab == 1) {
                    FloatingActionButton(onClick = { showAddService = true }, containerColor = TealPrimary, contentColor = SurfaceWhite) {
                        Icon(Icons.Default.Build, contentDescription = "Add Maintenance Log")
                    }
                }
            }
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                SectionCard(modifier = Modifier.padding(16.dp), contentPadding = PaddingValues(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Condition", style = MaterialTheme.typography.labelSmall)
                            Text(vehicle.conditionNote.ifBlank { "Good" }, style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Trips/Loads", style = MaterialTheme.typography.labelSmall)
                            Text("${vTravels.size + vLoads.size}", style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Expenses", style = MaterialTheme.typography.labelSmall)
                            Text(Money.formatInr(totalExp), style = MoneyTextStyle, color = OrangeTertiary)
                        }
                    }
                }

                TabRow(selectedTabIndex = tab, containerColor = SurfaceWhite) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Jobs") }, modifier = Modifier.heightIn(min = 48.dp))
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Service") }, modifier = Modifier.heightIn(min = 48.dp))
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Expenses") }, modifier = Modifier.heightIn(min = 48.dp))
                    Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Docs") }, modifier = Modifier.heightIn(min = 48.dp))
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            items(vTravels, key = { "vt_${it.id}" }) { j ->
                                SectionCard(contentPadding = PaddingValues(12.dp)) {
                                    Text("${DateUtil.displayDate(j.jobDate)} · Travel", style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                                    Text("${j.pickupLocation} → ${j.destination}", style = MaterialTheme.typography.titleSmall)
                                    Text("${j.customerNameSnapshot} · ${Money.formatInr(j.agreedFarePaise)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            items(vLoads, key = { "vm_${it.id}" }) { l ->
                                SectionCard(contentPadding = PaddingValues(12.dp)) {
                                    Text("${DateUtil.displayDate(l.loadDate)} · Material", style = MaterialTheme.typography.labelSmall, color = DomainColors.materialsAccent)
                                    Text("${l.materialName} → ${l.destinationSite}", style = MaterialTheme.typography.titleSmall)
                                    Text("${l.customerNameSnapshot} · ${Money.formatInr(l.customerInvoicePaise)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (vTravels.isEmpty() && vLoads.isEmpty()) {
                                item { Text("No linked trips or material loads yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                        1 -> {
                            if (vMaint.isEmpty()) {
                                item { Text("No maintenance history logged. Tap the wrench button to add service details.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(vMaint, key = { "mt_${it.id}" }) { m ->
                                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${DateUtil.displayDate(m.serviceDate)}${if (m.odometerKm.isNotBlank()) " · ${m.odometerKm} km" else ""}", style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                                                Text(m.title, style = MaterialTheme.typography.titleSmall)
                                                if (m.workshopName.isNotBlank()) Text(m.workshopName, style = MaterialTheme.typography.bodySmall)
                                                if (m.costPaise > 0) Text(Money.formatInr(m.costPaise), style = MoneyTextStyle, color = OrangeTertiary)
                                                if (m.linkedExpenseId != null) Text("Linked to Expenses (no double-count)", style = MaterialTheme.typography.labelSmall, color = DomainColors.positiveAccent)
                                            }
                                            IconButton(onClick = { onDeleteMaintenance(m.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete log", tint = DangerRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            if (vExpenses.isEmpty()) {
                                item { Text("No expenses logged for this vehicle.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(vExpenses, key = { "ve_${it.id}" }) { e ->
                                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${DateUtil.displayDate(e.expenseDate)} · ${e.category}", style = MaterialTheme.typography.labelSmall)
                                                if (e.notes.isNotBlank()) Text(e.notes, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            Text(Money.formatInr(e.amountPaise), style = MoneyTextStyle, color = OrangeTertiary)
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (vDocs.isEmpty()) {
                                item { Text("No documents saved for this vehicle.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(vDocs, key = { "vd_${it.id}" }) { d ->
                                    val days = DateUtil.daysBetween(DateUtil.todayIso(), d.expiryDate)
                                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(d.displayTypeName(), style = MaterialTheme.typography.titleSmall)
                                                Text("Expiry: ${DateUtil.displayDate(d.expiryDate)}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            DocUrgencyPill(days)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddService) {
        var sDate by remember { mutableStateOf(DateUtil.todayIso()) }
        var title by remember { mutableStateOf("") }
        var odo by remember { mutableStateOf("") }
        var cost by remember { mutableStateOf("") }
        var workshop by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var recordAsExpense by remember { mutableStateOf(true) }
        var mode by remember { mutableStateOf(PaymentMode.CASH) }
        AlertDialog(
            onDismissRequest = { showAddService = false },
            title = { Text("Add Service Log") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DatePickerField("Service Date", sDate) { sDate = it }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Work Done *") }, placeholder = { Text("Engine Oil & Filter") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = odo, onValueChange = { odo = it }, label = { Text("Odo (km)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = workshop, onValueChange = { workshop = it }, label = { Text("Workshop Name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recordAsExpense, onCheckedChange = { recordAsExpense = it })
                        Text("Also book in Vehicle Expenses", style = MaterialTheme.typography.bodySmall)
                    }
                    if (recordAsExpense) {
                        DropdownPickerField("Payment Mode", mode.labelEn, PaymentMode.entries, { it.labelEn }, { mode = it })
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSaveMaintenance(
                                MaintenanceLog(
                                    vehicleId = vehicle.id,
                                    serviceDate = sDate,
                                    title = title.trim(),
                                    odometerKm = odo.trim(),
                                    costPaise = Money.parseRupeesToPaise(cost) ?: 0L,
                                    workshopName = workshop.trim(),
                                    notes = notes.trim()
                                ),
                                recordAsExpense,
                                mode
                            ) { showAddService = false }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddService = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriversScreen(
    state: LedgerUiState,
    onSaveDriver: (Driver, (RepoResult<Long>) -> Unit) -> Unit,
    onCheckLinks: (Long, (Int) -> Unit) -> Unit,
    onDeleteOrArchive: (Long, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Driver?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Pair<Driver, Int>?>(null) }

    val filtered = remember(state.drivers, search) {
        val q = search.trim().lowercase()
        state.drivers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text("Drivers (${state.activeDrivers.size})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showForm = true }, containerColor = TealPrimary, contentColor = SurfaceWhite) {
                Icon(Icons.Default.Add, contentDescription = "Add Driver")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            SearchInputBar(search, { search = it }, "Search driver name or phone...", Modifier.padding(16.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item { EmptyStateCard(Icons.Default.Person, "No drivers added", "Add your drivers to assign trips and track driver bata.", "Add Driver", { editing = null; showForm = true }) }
                } else {
                    items(filtered, key = { it.id }) { d ->
                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(d.name, style = MaterialTheme.typography.titleMedium)
                                        if (d.isArchived) StatusPill("Archived", DomainColors.alertBg, DomainColors.alertAccent)
                                    }
                                    if (d.phone.isNotBlank()) Text(PhoneUtil.formatDisplay(d.phone), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (d.licenseNo.isNotBlank()) Text("DL: ${d.licenseNo}", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { editing = d; showForm = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                IconButton(onClick = { onCheckLinks(d.id) { links -> deleteTarget = d to links } }) {
                                    Icon(if (d.isArchived) Icons.Default.Unarchive else Icons.Default.Archive, contentDescription = "Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var phone by remember { mutableStateOf(editing?.phone ?: "") }
        var dl by remember { mutableStateOf(editing?.licenseNo ?: "") }
        var notes by remember { mutableStateOf(editing?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Add Driver" else "Edit Driver") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (India)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = dl, onValueChange = { dl = it }, label = { Text("License No. (Optional)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveDriver(Driver(id = editing?.id ?: 0L, name = name.trim(), phone = PhoneUtil.normalize(phone), licenseNo = dl.trim(), notes = notes.trim(), isArchived = editing?.isArchived ?: false)) {
                            if (it is RepoResult.Success) showForm = false
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { (d, links) ->
        ConfirmActionDialog(
            title = if (d.isArchived) "Restore ${d.name}?" else if (links > 0) "Archive ${d.name}?" else "Delete ${d.name}?",
            message = if (links > 0) "Linked to $links records. Archiving preserves history." else "Permanently remove this driver?",
            confirmLabel = if (d.isArchived) "Restore" else if (links > 0) "Archive" else "Delete",
            isDestructive = !d.isArchived && links == 0,
            onConfirm = { onDeleteOrArchive(d.id, links > 0 || d.isArchived) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    state: LedgerUiState,
    openAddImmediately: Boolean = false,
    onSaveCustomer: (Customer, (RepoResult<Long>) -> Unit) -> Unit,
    onCheckLinks: (Long, (Int) -> Unit) -> Unit,
    onDeleteOrArchive: (Long, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Customer?>(null) }
    var showForm by remember { mutableStateOf(openAddImmediately) }
    var deleteTarget by remember { mutableStateOf<Pair<Customer, Int>?>(null) }

    val filtered = remember(state.customers, search) {
        val q = search.trim().lowercase()
        state.customers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.town.lowercase().contains(q) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text("Customers (${state.activeCustomers.size})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showForm = true }, containerColor = TealPrimary, contentColor = SurfaceWhite) {
                Icon(Icons.Default.Add, contentDescription = "Add Customer")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            SearchInputBar(search, { search = it }, "Search name, phone or town...", Modifier.padding(16.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item { EmptyStateCard(Icons.Default.Groups, "No customers added", "Add individuals, contractors, or engineers.", "Add Customer", { editing = null; showForm = true }) }
                } else {
                    items(filtered, key = { it.id }) { c ->
                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium)
                                        StatusPill(c.type.toCustomerType().labelEn, DomainColors.travelsBg, TealPrimary)
                                        if (c.isArchived) StatusPill("Archived", DomainColors.alertBg, DomainColors.alertAccent)
                                    }
                                    Text(listOfNotNull(c.phone.ifBlank { null }?.let { PhoneUtil.formatDisplay(it) }, c.town.ifBlank { null }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editing = c; showForm = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                IconButton(onClick = { onCheckLinks(c.id) { links -> deleteTarget = c to links } }) {
                                    Icon(if (c.isArchived) Icons.Default.Unarchive else Icons.Default.Archive, contentDescription = "Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var phone by remember { mutableStateOf(editing?.phone ?: "") }
        var town by remember { mutableStateOf(editing?.town ?: "") }
        var type by remember { mutableStateOf(editing?.type?.toCustomerType() ?: CustomerType.INDIVIDUAL) }
        var notes by remember { mutableStateOf(editing?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Add Customer" else "Edit Customer") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (India)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town / Area") }, singleLine = true)
                    DropdownPickerField("Type", type.labelEn, CustomerType.entries, { it.labelEn }, { type = it })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveCustomer(Customer(id = editing?.id ?: 0L, name = name.trim(), phone = PhoneUtil.normalize(phone), town = town.trim(), type = type.name, notes = notes.trim(), isArchived = editing?.isArchived ?: false)) {
                            if (it is RepoResult.Success) showForm = false
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { (c, links) ->
        ConfirmActionDialog(
            title = if (c.isArchived) "Restore ${c.name}?" else if (links > 0) "Archive ${c.name}?" else "Delete ${c.name}?",
            message = if (links > 0) "Linked to $links jobs/payments. Archiving preserves ledger balances." else "Permanently delete this customer?",
            confirmLabel = if (c.isArchived) "Restore" else if (links > 0) "Archive" else "Delete",
            isDestructive = !c.isArchived && links == 0,
            onConfirm = { onDeleteOrArchive(c.id, links > 0 || c.isArchived) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersScreen(
    state: LedgerUiState,
    openAddImmediately: Boolean = false,
    onSaveSupplier: (Supplier, (RepoResult<Long>) -> Unit) -> Unit,
    onCheckLinks: (Long, (Int) -> Unit) -> Unit,
    onDeleteOrArchive: (Long, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Supplier?>(null) }
    var showForm by remember { mutableStateOf(openAddImmediately) }
    var deleteTarget by remember { mutableStateOf<Pair<Supplier, Int>?>(null) }

    val filtered = remember(state.suppliers, search) {
        val q = search.trim().lowercase()
        state.suppliers.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.town.lowercase().contains(q) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text("Suppliers (${state.activeSuppliers.size})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showForm = true }, containerColor = TealPrimary, contentColor = SurfaceWhite) {
                Icon(Icons.Default.Add, contentDescription = "Add Supplier")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            SearchInputBar(search, { search = it }, "Search quarry, supplier or town...", Modifier.padding(16.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item { EmptyStateCard(Icons.Default.Store, "No suppliers added", "Add quarries, crushers, or cement suppliers.", "Add Supplier", { editing = null; showForm = true }) }
                } else {
                    items(filtered, key = { it.id }) { sup ->
                        SectionCard(contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                        if (sup.isArchived) StatusPill("Archived", DomainColors.alertBg, DomainColors.alertAccent)
                                    }
                                    Text(listOfNotNull(sup.phone.ifBlank { null }?.let { PhoneUtil.formatDisplay(it) }, sup.town.ifBlank { null }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editing = sup; showForm = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                IconButton(onClick = { onCheckLinks(sup.id) { links -> deleteTarget = sup to links } }) {
                                    Icon(if (sup.isArchived) Icons.Default.Unarchive else Icons.Default.Archive, contentDescription = "Archive")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var phone by remember { mutableStateOf(editing?.phone ?: "") }
        var town by remember { mutableStateOf(editing?.town ?: "") }
        var notes by remember { mutableStateOf(editing?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Add Supplier" else "Edit Supplier") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (India)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town / Quarry Location") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveSupplier(Supplier(id = editing?.id ?: 0L, name = name.trim(), phone = PhoneUtil.normalize(phone), town = town.trim(), notes = notes.trim(), isArchived = editing?.isArchived ?: false)) {
                            if (it is RepoResult.Success) showForm = false
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { (sup, links) ->
        ConfirmActionDialog(
            title = if (sup.isArchived) "Restore ${sup.name}?" else if (links > 0) "Archive ${sup.name}?" else "Delete ${sup.name}?",
            message = if (links > 0) "Linked to $links loads/payments. Archiving preserves supplier ledgers." else "Permanently delete this supplier?",
            confirmLabel = if (sup.isArchived) "Restore" else if (links > 0) "Archive" else "Delete",
            isDestructive = !sup.isArchived && links == 0,
            onConfirm = { onDeleteOrArchive(sup.id, links > 0 || sup.isArchived) },
            onDismiss = { deleteTarget = null }
        )
    }
}
