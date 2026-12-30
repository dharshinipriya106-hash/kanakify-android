package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Customer
import com.example.data.MaterialLoad
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.toJobStatus
import com.example.data.toVehicleCategory
import com.example.domain.CustomerType
import com.example.domain.DateUtil
import com.example.domain.DefaultCatalog
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.domain.PhoneUtil
import com.example.domain.Qty
import com.example.domain.VehicleCategory
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.SectionCard
import com.example.ui.components.TimePickerField
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OnDangerContainer
import com.example.ui.theme.OnWarningContainer
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TravelJobFormDialog(
    state: LedgerUiState,
    existing: TravelJob?,
    initialDateIso: String = DateUtil.todayIso(),
    onQuickAddCustomer: (Customer, (RepoResult<Long>) -> Unit) -> Unit,
    onSave: (TravelJob, advancePaise: Long, PaymentMode, advanceRef: String, (RepoResult<Long>) -> Unit) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onRecordAdditionalPayment: ((partyId: Long, jobId: Long, amountPaise: Long, mode: PaymentMode, ref: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var jobDate by remember { mutableStateOf(existing?.jobDate ?: initialDateIso) }
    var endDate by remember { mutableStateOf(existing?.endDate ?: initialDateIso) }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "") }
    var category by remember { mutableStateOf(existing?.vehicleCategory?.toVehicleCategory() ?: VehicleCategory.TOURIST_VAN) }
    var selectedVehicleId by remember { mutableStateOf(existing?.vehicleId) }
    var selectedDriverId by remember { mutableStateOf(existing?.driverId) }
    var selectedCustomerId by remember { mutableStateOf(existing?.customerId) }
    var customerName by remember { mutableStateOf(existing?.customerNameSnapshot ?: "") }
    var customerPhone by remember { mutableStateOf(existing?.customerPhoneSnapshot ?: "") }
    var pickup by remember { mutableStateOf(existing?.pickupLocation ?: "") }
    var destination by remember { mutableStateOf(existing?.destination ?: "") }
    var fareInput by remember { mutableStateOf(existing?.agreedFarePaise?.let { Money.formatInput(it) } ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var status by remember { mutableStateOf(existing?.status?.toJobStatus() ?: JobStatus.PLANNED) }

    // Initial advance for NEW job
    var advanceInput by remember { mutableStateOf("") }
    var advanceMode by remember { mutableStateOf(PaymentMode.CASH) }
    var advanceRef by remember { mutableStateOf("") }

    var showInlineCustomer by remember { mutableStateOf(false) }
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val matchingVehicles = remember(state.activeVehicles, category) {
        state.activeVehicles.filter { it.category == category.name }
    }
    val allActiveVehicles = state.activeVehicles

    val farePaise = Money.parseRupeesToPaise(fareInput) ?: 0L
    val alreadyAllocated = if (existing != null) {
        state.allocatedForJob(JobType.TRAVEL, existing.id, PartyType.CUSTOMER)
    } else 0L
    val advancePaise = if (existing == null) (Money.parseRupeesToPaise(advanceInput) ?: 0L) else 0L
    val duePaise = (farePaise - alreadyAllocated - advancePaise).coerceAtLeast(0L)

    val conflicts = remember(
        selectedVehicleId, selectedDriverId, jobDate, endDate, startTime, endTime, status,
        state.travelJobs, state.materialLoads
    ) {
        if (status == JobStatus.CANCELLED) emptyList()
        else state.checkConflicts(
            vehicleId = selectedVehicleId,
            driverId = selectedDriverId,
            startDate = jobDate,
            endDate = endDate,
            startTime = startTime.ifBlank { null },
            endTime = endTime.ifBlank { null },
            excludeJobType = if (existing != null) JobType.TRAVEL else null,
            excludeJobId = existing?.id
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentWindowInsets = WindowInsets(0),
            containerColor = SlateBackground,
            topBar = {
                TopAppBar(
                    title = { Text(if (existing == null) "New Travel Booking" else "Edit Travel Booking") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    actions = {
                        if (existing != null && onDelete != null) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete job", tint = DangerRed)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
                )
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag("travel_form_scroll"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Overlap warning banner
                if (conflicts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WarningContainer,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber)
                                Text(
                                    "Overlap Warning (${conflicts.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = OnWarningContainer
                                )
                            }
                            conflicts.forEach { c ->
                                val who = listOfNotNull(
                                    if (c.isVehicleConflict) "Vehicle" else null,
                                    if (c.isDriverConflict) "Driver" else null
                                ).joinToString(" & ")
                                Text(
                                    "$who booked on ${c.dateRange}: ${c.summary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnWarningContainer
                                )
                            }
                        }
                    }
                }

                // Dates & Optional Times
                SectionCard {
                    Text("Schedule", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                    Spacer(Modifier.height(8.dp))
                    DatePickerField(label = "Start Date", dateIso = jobDate, onDateSelected = {
                        jobDate = it
                        if (endDate < it) endDate = it
                    })
                    Spacer(Modifier.height(8.dp))
                    DatePickerField(label = "End Date", dateIso = endDate, onDateSelected = {
                        endDate = if (it < jobDate) jobDate else it
                    })
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            TimePickerField("Start Time", startTime) { startTime = it }
                        }
                        Box(Modifier.weight(1f)) {
                            TimePickerField("End Time", endTime) { endTime = it }
                        }
                    }
                }

                // Route & Vehicle
                SectionCard {
                    Text("Route & Vehicle", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pickup,
                        onValueChange = { pickup = it },
                        label = { Text("Pickup / Source *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("travel_pickup_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        label = { Text("Destination *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("travel_dest_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    DropdownPickerField(
                        label = "Vehicle Category",
                        selectedLabel = category.labelEn,
                        options = VehicleCategory.entries,
                        optionLabel = { it.labelEn },
                        onOptionSelected = {
                            category = it
                            val match = allActiveVehicles.firstOrNull { v -> v.id == selectedVehicleId && v.category == it.name }
                            if (match == null) selectedVehicleId = null
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    val vehOptions = if (matchingVehicles.isNotEmpty()) matchingVehicles else allActiveVehicles
                    val selectedVehLabel = selectedVehicleId?.let { state.vehicleMap[it]?.displayLabel } ?: ""
                    DropdownPickerField(
                        label = if (matchingVehicles.isNotEmpty()) "Registered Vehicle (${category.labelEn})" else "Registered Vehicle (All)",
                        selectedLabel = selectedVehLabel,
                        options = vehOptions,
                        optionLabel = { it.displayLabel },
                        onOptionSelected = {
                            selectedVehicleId = it.id
                            category = it.category.toVehicleCategory()
                        },
                        allowClear = true,
                        onClear = { selectedVehicleId = null },
                        placeholder = if (vehOptions.isEmpty()) "Add vehicles in More" else "Optional"
                    )
                    Spacer(Modifier.height(8.dp))
                    val drvLabel = selectedDriverId?.let { id ->
                        state.driverMap[id]?.let { "${it.name}${if (it.phone.isNotBlank()) " · ${it.phone}" else ""}" }
                    } ?: ""
                    DropdownPickerField(
                        label = "Driver (Phone autofill)",
                        selectedLabel = drvLabel,
                        options = state.activeDrivers,
                        optionLabel = { "${it.name}${if (it.phone.isNotBlank()) " · ${it.phone}" else ""}" },
                        onOptionSelected = { selectedDriverId = it.id },
                        allowClear = true,
                        onClear = { selectedDriverId = null }
                    )
                }

                // Customer
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Customer", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                        TextButton(onClick = { showInlineCustomer = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("New Customer")
                        }
                    }
                    val selCust = selectedCustomerId?.let { state.customerMap[it] }
                    DropdownPickerField(
                        label = "Select Existing Customer",
                        selectedLabel = selCust?.name ?: "",
                        options = state.activeCustomers,
                        optionLabel = { "${it.name}${if (it.phone.isNotBlank()) " · ${it.phone}" else ""}" },
                        onOptionSelected = { c ->
                            selectedCustomerId = c.id
                            customerName = c.name
                            customerPhone = c.phone
                        },
                        allowClear = true,
                        onClear = { selectedCustomerId = null }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("travel_customer_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Customer Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Fare & Payment
                SectionCard {
                    Text("Fare & Status", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = fareInput,
                        onValueChange = { fareInput = it },
                        label = { Text("Agreed Fare (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("travel_fare_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JobStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.labelEn, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    if (existing == null) {
                        OutlinedTextField(
                            value = advanceInput,
                            onValueChange = { advanceInput = it },
                            label = { Text("Advance / Received Now (₹, Optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = selectedCustomerId != null,
                            supportingText = {
                                if (selectedCustomerId == null) {
                                    Text("Select or add a customer record to record advance into their ledger")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (advancePaise > 0L && selectedCustomerId != null) {
                            Spacer(Modifier.height(6.dp))
                            DropdownPickerField(
                                label = "Payment Mode",
                                selectedLabel = advanceMode.labelEn,
                                options = PaymentMode.entries,
                                optionLabel = { it.labelEn },
                                onOptionSelected = { advanceMode = it }
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = advanceRef,
                                onValueChange = { advanceRef = it },
                                label = { Text("UPI / Receipt Ref (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (existing.customerId != null && onRecordAdditionalPayment != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paid Allocated: ${Money.formatInr(alreadyAllocated)}", style = MoneyTextStyle)
                            OutlinedButton(
                                onClick = { showAddPaymentDialog = true },
                                enabled = duePaise > 0L,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Add Payment")
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Balance Due", style = MaterialTheme.typography.titleSmall)
                            Text(Money.formatInr(duePaise), style = MoneyTextStyle, color = TealPrimary)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Toll / Permit Details") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorMsg?.let {
                    Surface(color = DangerContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(it, color = OnDangerContainer, modifier = Modifier.padding(10.dp))
                    }
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val parsedFare = Money.parseRupeesToPaise(fareInput)
                        val parsedAdv = if (existing == null && selectedCustomerId != null)
                            Money.parseRupeesToPaise(advanceInput) ?: 0L else 0L
                        if (parsedFare == null || parsedFare <= 0L) {
                            errorMsg = "Enter a valid fare greater than ₹0"
                            return@Button
                        }
                        if (!PhoneUtil.isValidIndianPhone(customerPhone)) {
                            errorMsg = "Enter a valid 10-digit Indian phone number (or leave blank)"
                            return@Button
                        }
                        isSaving = true
                        val toSave = TravelJob(
                            id = existing?.id ?: 0L,
                            jobDate = jobDate,
                            endDate = endDate,
                            startTime = startTime.ifBlank { null },
                            endTime = endTime.ifBlank { null },
                            vehicleCategory = category.name,
                            vehicleId = selectedVehicleId,
                            driverId = selectedDriverId,
                            customerId = selectedCustomerId,
                            customerNameSnapshot = customerName.trim(),
                            customerPhoneSnapshot = PhoneUtil.normalize(customerPhone),
                            pickupLocation = pickup.trim(),
                            destination = destination.trim(),
                            agreedFarePaise = parsedFare,
                            notes = notes.trim(),
                            status = status.name
                        )
                        onSave(toSave, parsedAdv, advanceMode, advanceRef) { res ->
                            isSaving = false
                            if (res is RepoResult.Success) onDismiss()
                            else if (res is RepoResult.Error) errorMsg = res.message
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("travel_save_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                ) {
                    Text(if (existing == null) "Save Travel Booking" else "Update Travel Booking")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showInlineCustomer) {
        QuickAddCustomerDialog(
            onSave = { c ->
                onQuickAddCustomer(c) { res ->
                    if (res is RepoResult.Success) {
                        selectedCustomerId = res.value
                        customerName = c.name
                        customerPhone = c.phone
                    }
                    showInlineCustomer = false
                }
            },
            onDismiss = { showInlineCustomer = false }
        )
    }

    if (showAddPaymentDialog && existing?.customerId != null && onRecordAdditionalPayment != null) {
        QuickJobPaymentDialog(
            title = "Record Travel Payment",
            maxAmountPaise = duePaise,
            onSave = { amt, mode, ref ->
                onRecordAdditionalPayment(existing.customerId, existing.id, amt, mode, ref)
                showAddPaymentDialog = false
            },
            onDismiss = { showAddPaymentDialog = false }
        )
    }

    if (showDeleteConfirm && existing != null && onDelete != null) {
        ConfirmActionDialog(
            title = "Delete Travel Booking?",
            message = "This removes the booking and any payment allocations linked directly to it (the payment cash record remains in the customer ledger as unallocated credit unless deleted separately).",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                onDelete(existing.id)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialLoadFormDialog(
    state: LedgerUiState,
    existing: MaterialLoad?,
    initialDateIso: String = DateUtil.todayIso(),
    onQuickAddCustomer: (Customer, (RepoResult<Long>) -> Unit) -> Unit,
    onQuickAddSupplier: (Supplier, (RepoResult<Long>) -> Unit) -> Unit,
    onSave: (MaterialLoad, advancePaise: Long, PaymentMode, advanceRef: String, (RepoResult<Long>) -> Unit) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onDismiss: () -> Unit
) {
    var loadDate by remember { mutableStateOf(existing?.loadDate ?: initialDateIso) }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "") }
    var selectedVehicleId by remember { mutableStateOf(existing?.vehicleId) }
    var selectedDriverId by remember { mutableStateOf(existing?.driverId) }
    var materialName by remember { mutableStateOf(existing?.materialName ?: DefaultCatalog.commonMaterials.first()) }
    var qtyInput by remember { mutableStateOf(existing?.quantityMilli?.let { Qty.format(it) } ?: "1") }
    var unit by remember { mutableStateOf(existing?.unit ?: "Load") }
    var selectedSupplierId by remember { mutableStateOf(existing?.supplierId) }
    var supplierName by remember { mutableStateOf(existing?.supplierNameSnapshot ?: "") }
    var selectedCustomerId by remember { mutableStateOf(existing?.customerId) }
    var customerName by remember { mutableStateOf(existing?.customerNameSnapshot ?: "") }
    var destinationSite by remember { mutableStateOf(existing?.destinationSite ?: "") }

    var purchaseRateInput by remember { mutableStateOf(existing?.purchaseUnitRatePaise?.let { Money.formatInput(it) } ?: "") }
    var purchaseTotalInput by remember { mutableStateOf(existing?.purchaseTotalPaise?.let { Money.formatInput(it) } ?: "") }
    var saleRateInput by remember { mutableStateOf(existing?.saleUnitRatePaise?.let { Money.formatInput(it) } ?: "") }
    var saleTotalInput by remember { mutableStateOf(existing?.saleTotalPaise?.let { Money.formatInput(it) } ?: "") }
    var transportInput by remember { mutableStateOf(existing?.transportChargePaise?.let { Money.formatInput(it) } ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var status by remember { mutableStateOf(existing?.status?.toJobStatus() ?: JobStatus.PLANNED) }

    var advanceInput by remember { mutableStateOf("") }
    var advanceMode by remember { mutableStateOf(PaymentMode.CASH) }
    var advanceRef by remember { mutableStateOf("") }

    var showInlineCustomer by remember { mutableStateOf(false) }
    var showInlineSupplier by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val qtyMilli = Qty.parseToMilli(qtyInput) ?: 0L
    val purchaseTotalPaise = Money.parseRupeesToPaise(purchaseTotalInput) ?: 0L
    val saleTotalPaise = Money.parseRupeesToPaise(saleTotalInput) ?: 0L
    val transportPaise = Money.parseRupeesToPaise(transportInput) ?: 0L
    val customerInvoicePaise = saleTotalPaise + transportPaise
    val estimatedMarginPaise = customerInvoicePaise - purchaseTotalPaise

    val conflicts = remember(selectedVehicleId, selectedDriverId, loadDate, startTime, endTime, status, state.travelJobs, state.materialLoads) {
        if (status == JobStatus.CANCELLED) emptyList()
        else state.checkConflicts(
            vehicleId = selectedVehicleId,
            driverId = selectedDriverId,
            startDate = loadDate,
            endDate = loadDate,
            startTime = startTime.ifBlank { null },
            endTime = endTime.ifBlank { null },
            excludeJobType = if (existing != null) JobType.MATERIAL else null,
            excludeJobId = existing?.id
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentWindowInsets = WindowInsets(0),
            containerColor = SlateBackground,
            topBar = {
                TopAppBar(
                    title = { Text(if (existing == null) "New Material Load" else "Edit Material Load") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    actions = {
                        if (existing != null && onDelete != null) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete load", tint = DangerRed)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
                )
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .testTag("load_form_scroll"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (conflicts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WarningContainer,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Overlap Warning (${conflicts.size})", style = MaterialTheme.typography.titleSmall, color = OnWarningContainer)
                            conflicts.forEach {
                                Text("${it.dateRange}: ${it.summary}", style = MaterialTheme.typography.bodySmall, color = OnWarningContainer)
                            }
                        }
                    }
                }

                SectionCard {
                    Text("Date & Fleet", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                    Spacer(Modifier.height(8.dp))
                    DatePickerField("Load Date", loadDate) { loadDate = it }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { TimePickerField("Start Time", startTime) { startTime = it } }
                        Box(Modifier.weight(1f)) { TimePickerField("End Time", endTime) { endTime = it } }
                    }
                    Spacer(Modifier.height(8.dp))
                    DropdownPickerField(
                        label = "Vehicle",
                        selectedLabel = selectedVehicleId?.let { state.vehicleMap[it]?.displayLabel } ?: "",
                        options = state.activeVehicles,
                        optionLabel = { it.displayLabel },
                        onOptionSelected = { selectedVehicleId = it.id },
                        allowClear = true,
                        onClear = { selectedVehicleId = null }
                    )
                    Spacer(Modifier.height(8.dp))
                    DropdownPickerField(
                        label = "Driver",
                        selectedLabel = selectedDriverId?.let { state.driverMap[it]?.name } ?: "",
                        options = state.activeDrivers,
                        optionLabel = { "${it.name}${if (it.phone.isNotBlank()) " · ${it.phone}" else ""}" },
                        onOptionSelected = { selectedDriverId = it.id },
                        allowClear = true,
                        onClear = { selectedDriverId = null }
                    )
                }

                SectionCard {
                    Text("Material & Quantity", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                    Spacer(Modifier.height(8.dp))
                    DropdownPickerField(
                        label = "Quick Select Material",
                        selectedLabel = "",
                        options = DefaultCatalog.commonMaterials,
                        optionLabel = { it },
                        onOptionSelected = { materialName = it },
                        placeholder = "Choose or type custom below"
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = materialName,
                        onValueChange = { materialName = it },
                        label = { Text("Material Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("load_material_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyInput,
                            onValueChange = {
                                qtyInput = it
                                val qm = Qty.parseToMilli(it)
                                val pr = Money.parseRupeesToPaise(purchaseRateInput)
                                val sr = Money.parseRupeesToPaise(saleRateInput)
                                if (qm != null && pr != null) purchaseTotalInput = Money.formatInput(Qty.multiplyCostPaise(qm, pr))
                                if (qm != null && sr != null) saleTotalInput = Money.formatInput(Qty.multiplyCostPaise(qm, sr))
                            },
                            label = { Text("Quantity *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("load_qty_input")
                        )
                        Box(Modifier.weight(1f)) {
                            DropdownPickerField(
                                label = "Unit",
                                selectedLabel = unit,
                                options = DefaultCatalog.commonUnits,
                                optionLabel = { it },
                                onOptionSelected = { unit = it }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Custom Unit (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Supplier (Payable)", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                        TextButton(onClick = { showInlineSupplier = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("New Supplier")
                        }
                    }
                    DropdownPickerField(
                        label = "Select Source / Supplier",
                        selectedLabel = selectedSupplierId?.let { state.supplierMap[it]?.name } ?: "",
                        options = state.activeSuppliers,
                        optionLabel = { "${it.name}${if (it.town.isNotBlank()) " · ${it.town}" else ""}" },
                        onOptionSelected = {
                            selectedSupplierId = it.id
                            supplierName = it.name
                        },
                        allowClear = true,
                        onClear = { selectedSupplierId = null }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supplierName,
                        onValueChange = { supplierName = it },
                        label = { Text("Supplier / Quarry Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = purchaseRateInput,
                            onValueChange = {
                                purchaseRateInput = it
                                val pr = Money.parseRupeesToPaise(it)
                                if (pr != null && qtyMilli > 0L) {
                                    purchaseTotalInput = Money.formatInput(Qty.multiplyCostPaise(qtyMilli, pr))
                                }
                            },
                            label = { Text("Buy Rate (₹/$unit)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = purchaseTotalInput,
                            onValueChange = { purchaseTotalInput = it },
                            label = { Text("Purchase Total (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("load_purchase_total_input")
                        )
                    }
                }

                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Customer (Receivable)", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                        TextButton(onClick = { showInlineCustomer = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("New Customer")
                        }
                    }
                    DropdownPickerField(
                        label = "Select Customer / Contractor",
                        selectedLabel = selectedCustomerId?.let { state.customerMap[it]?.name } ?: "",
                        options = state.activeCustomers,
                        optionLabel = { "${it.name}${if (it.town.isNotBlank()) " · ${it.town}" else ""}" },
                        onOptionSelected = {
                            selectedCustomerId = it.id
                            customerName = it.name
                        },
                        allowClear = true,
                        onClear = { selectedCustomerId = null }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer / Engineer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = destinationSite,
                        onValueChange = { destinationSite = it },
                        label = { Text("Destination Town / Site *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("load_dest_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = saleRateInput,
                            onValueChange = {
                                saleRateInput = it
                                val sr = Money.parseRupeesToPaise(it)
                                if (sr != null && qtyMilli > 0L) {
                                    saleTotalInput = Money.formatInput(Qty.multiplyCostPaise(qtyMilli, sr))
                                }
                            },
                            label = { Text("Sale Rate (₹/$unit)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = saleTotalInput,
                            onValueChange = { saleTotalInput = it },
                            label = { Text("Sale Total (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("load_sale_total_input")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = transportInput,
                        onValueChange = { transportInput = it },
                        label = { Text("Explicit Transport Charge (₹, Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Supplier Payable", style = MaterialTheme.typography.bodySmall)
                                Text(Money.formatInr(purchaseTotalPaise), style = MoneyTextStyle)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Customer Receivable", style = MaterialTheme.typography.bodySmall)
                                Text(Money.formatInr(customerInvoicePaise), style = MoneyTextStyle)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Gross Load Margin", style = MaterialTheme.typography.titleSmall)
                                Text(Money.formatInr(estimatedMarginPaise, showSign = true), style = MoneyTextStyle, color = if (estimatedMarginPaise >= 0) TealPrimary else DangerRed)
                            }
                        }
                    }
                }

                SectionCard {
                    Text("Status & Notes", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JobStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.labelEn, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (existing == null && selectedCustomerId != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = advanceInput,
                            onValueChange = { advanceInput = it },
                            label = { Text("Customer Advance Now (₹, Optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Slip No.") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorMsg?.let {
                    Surface(color = DangerContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(it, color = OnDangerContainer, modifier = Modifier.padding(10.dp))
                    }
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val parsedQty = Qty.parseToMilli(qtyInput)
                        if (parsedQty == null || parsedQty <= 0L) {
                            errorMsg = "Enter a valid quantity greater than 0"
                            return@Button
                        }
                        val pRate = Money.parseRupeesToPaise(purchaseRateInput) ?: 0L
                        val pTotal = Money.parseRupeesToPaise(purchaseTotalInput) ?: 0L
                        val sRate = Money.parseRupeesToPaise(saleRateInput) ?: 0L
                        val sTotal = Money.parseRupeesToPaise(saleTotalInput) ?: 0L
                        val tCharge = Money.parseRupeesToPaise(transportInput) ?: 0L
                        val adv = if (existing == null && selectedCustomerId != null)
                            Money.parseRupeesToPaise(advanceInput) ?: 0L else 0L
                        isSaving = true
                        val toSave = MaterialLoad(
                            id = existing?.id ?: 0L,
                            loadDate = loadDate,
                            startTime = startTime.ifBlank { null },
                            endTime = endTime.ifBlank { null },
                            vehicleId = selectedVehicleId,
                            driverId = selectedDriverId,
                            materialName = materialName.trim(),
                            quantityMilli = parsedQty,
                            unit = unit.trim().ifBlank { "Load" },
                            supplierId = selectedSupplierId,
                            supplierNameSnapshot = supplierName.trim(),
                            customerId = selectedCustomerId,
                            customerNameSnapshot = customerName.trim(),
                            destinationSite = destinationSite.trim(),
                            purchaseUnitRatePaise = pRate,
                            purchaseTotalPaise = pTotal,
                            saleUnitRatePaise = sRate,
                            saleTotalPaise = sTotal,
                            transportChargePaise = tCharge,
                            notes = notes.trim(),
                            status = status.name
                        )
                        onSave(toSave, adv, advanceMode, advanceRef) { res ->
                            isSaving = false
                            if (res is RepoResult.Success) onDismiss()
                            else if (res is RepoResult.Error) errorMsg = res.message
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("load_save_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoSecondary)
                ) {
                    Text(if (existing == null) "Save Material Load" else "Update Material Load")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showInlineCustomer) {
        QuickAddCustomerDialog(
            onSave = { c ->
                onQuickAddCustomer(c) { res ->
                    if (res is RepoResult.Success) {
                        selectedCustomerId = res.value
                        customerName = c.name
                    }
                    showInlineCustomer = false
                }
            },
            onDismiss = { showInlineCustomer = false }
        )
    }
    if (showInlineSupplier) {
        QuickAddSupplierDialog(
            onSave = { s ->
                onQuickAddSupplier(s) { res ->
                    if (res is RepoResult.Success) {
                        selectedSupplierId = res.value
                        supplierName = s.name
                    }
                    showInlineSupplier = false
                }
            },
            onDismiss = { showInlineSupplier = false }
        )
    }
    if (showDeleteConfirm && existing != null && onDelete != null) {
        ConfirmActionDialog(
            title = "Delete Material Load?",
            message = "This removes the load and any payment allocations linked directly to it.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                onDelete(existing.id)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun QuickAddCustomerDialog(
    onSave: (Customer) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var town by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CustomerType.INDIVIDUAL) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Customer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town / Area") }, singleLine = true)
                DropdownPickerField("Type", type.labelEn, CustomerType.entries, { it.labelEn }, { type = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(Customer(name = name.trim(), phone = PhoneUtil.normalize(phone), town = town.trim(), type = type.name))
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun QuickAddSupplierDialog(
    onSave: (Supplier) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var town by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Supplier") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier / Quarry Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = town, onValueChange = { town = it }, label = { Text("Town / Location") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(Supplier(name = name.trim(), phone = PhoneUtil.normalize(phone), town = town.trim()))
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun QuickJobPaymentDialog(
    title: String,
    maxAmountPaise: Long,
    onSave: (Long, PaymentMode, String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountInput by remember { mutableStateOf(Money.formatInput(maxAmountPaise)) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var ref by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Remaining due: ${Money.formatInr(maxAmountPaise)}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                DropdownPickerField("Mode", mode.labelEn, PaymentMode.entries, { it.labelEn }, { mode = it })
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference (Optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = Money.parseRupeesToPaise(amountInput) ?: 0L
                    if (amt in 1L..maxAmountPaise) onSave(amt, mode, ref)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
