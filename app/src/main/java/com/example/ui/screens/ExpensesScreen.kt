package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.Expense
import com.example.data.ReceiptStorageHelper
import com.example.data.RepoResult
import com.example.data.toExpenseCategory
import com.example.data.toPaymentMode
import com.example.domain.DateUtil
import com.example.domain.ExpenseCategory
import com.example.domain.Money
import com.example.domain.PaymentMode
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OrangeContainer
import com.example.ui.theme.OrangeTertiary
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    state: LedgerUiState,
    receiptStorage: ReceiptStorageHelper,
    openAddImmediately: Boolean = false,
    onSaveExpense: (Expense, (RepoResult<Long>) -> Unit) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onBack: () -> Unit,
    onOpenVoiceEntry: () -> Unit = {}
) {
    BackHandler { onBack() }
    val s = LocalStrings.current
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var showForm by remember { mutableStateOf(openAddImmediately) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<Expense?>(null) }

    val filtered = remember(state.expenses, search, state.vehicles) {
        val q = search.trim().lowercase()
        state.expenses.filter { e ->
            val vText = e.vehicleId?.let { state.vehicleMap[it]?.displayLabel?.lowercase() } ?: ""
            q.isEmpty() ||
                e.category.lowercase().contains(q) ||
                e.notes.lowercase().contains(q) ||
                vText.contains(q)
        }
    }
    val totalFiltered = filtered.sumOf { it.amountPaise }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text(s.expenses) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back) } },
                actions = {
                    IconButton(
                        onClick = onOpenVoiceEntry,
                        modifier = Modifier.testTag("expenses_voice_entry_btn")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = s.voiceEntry, tint = OrangeTertiary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = OrangeTertiary,
                contentColor = SurfaceWhite
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Surface(color = SurfaceWhite, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shown Total (${filtered.size})", style = MaterialTheme.typography.labelLarge)
                    Text(Money.formatInr(totalFiltered), style = MoneyTextStyle.copy(fontSize = 18.sp), color = OrangeTertiary)
                }
            }
            SearchInputBar(search, { search = it }, "Search fuel, bata, vehicle...", Modifier.padding(horizontal = 16.dp, vertical = 10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = "No expenses logged",
                            message = "Track diesel, driver bata, repairs, toll, tyres, insurance, FC, and tax with optional bill photos.",
                            actionLabel = "Add Expense",
                            onAction = { editing = null; showForm = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { e ->
                        val cat = e.category.toExpenseCategory()
                        val vText = e.vehicleId?.let { state.vehicleMap[it]?.displayLabel } ?: "General / Fleet"
                        SectionCard(onClick = { editing = e; showForm = true }, contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (!e.receiptImagePath.isNullOrBlank() && File(e.receiptImagePath).exists()) {
                                    AsyncImage(
                                        model = File(e.receiptImagePath),
                                        contentDescription = "Receipt thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { previewPhotoPath = e.receiptImagePath }
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(cat.labelEn, OrangeContainer, OrangeTertiary)
                                        Text(DateUtil.shortDate(e.expenseDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(vText, style = MaterialTheme.typography.titleSmall)
                                    if (e.notes.isNotBlank()) {
                                        Text(e.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(Money.formatInr(e.amountPaise), style = MoneyTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = OrangeTertiary)
                                    Text(e.paymentMode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ExpenseFormDialog(
            state = state,
            existing = editing,
            receiptStorage = receiptStorage,
            onSave = { exp, onErr ->
                onSaveExpense(exp) { res ->
                    if (res is RepoResult.Success) showForm = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDelete = { exp -> deleteTarget = exp; showForm = false },
            onPreviewPhoto = { previewPhotoPath = it },
            onDismiss = { showForm = false }
        )
    }

    previewPhotoPath?.let { path ->
        Dialog(onDismissRequest = { previewPhotoPath = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(
                    model = File(path),
                    contentDescription = "Receipt bill photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { previewPhotoPath = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close photo", tint = Color.White)
                }
            }
        }
    }

    deleteTarget?.let { e ->
        ConfirmActionDialog(
            title = "Delete Expense?",
            message = "Delete ${e.category.toExpenseCategory().labelEn} expense of ${Money.formatInr(e.amountPaise)}?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { onDeleteExpense(e) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ExpenseFormDialog(
    state: LedgerUiState,
    existing: Expense?,
    receiptStorage: ReceiptStorageHelper,
    onSave: (Expense, (String) -> Unit) -> Unit,
    onDelete: (Expense) -> Unit,
    onPreviewPhoto: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var dateIso by remember { mutableStateOf(existing?.expenseDate ?: DateUtil.todayIso()) }
    var vehicleId by remember { mutableStateOf(existing?.vehicleId) }
    var driverId by remember { mutableStateOf(existing?.driverId) }
    var category by remember { mutableStateOf(existing?.category?.toExpenseCategory() ?: ExpenseCategory.FUEL) }
    var amountInput by remember { mutableStateOf(existing?.amountPaise?.let { Money.formatInput(it) } ?: "") }
    var mode by remember { mutableStateOf(existing?.paymentMode?.toPaymentMode() ?: PaymentMode.CASH) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var receiptPath by remember { mutableStateOf(existing?.receiptImagePath) }
    var tempCamPath by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = receiptStorage.copyUriToPrivateStorage(uri)
            if (saved != null) receiptPath = saved
            else err = "Could not copy receipt image"
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && tempCamPath != null) {
            receiptPath = tempCamPath
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "Add Expense" else "Edit Expense")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DangerRed)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DatePickerField("Expense Date", dateIso) { dateIso = it }
                DropdownPickerField(
                    label = "Vehicle (Optional)",
                    selectedLabel = vehicleId?.let { state.vehicleMap[it]?.displayLabel } ?: "",
                    options = state.activeVehicles,
                    optionLabel = { it.displayLabel },
                    onOptionSelected = { vehicleId = it.id },
                    allowClear = true,
                    onClear = { vehicleId = null }
                )
                DropdownPickerField("Category", category.labelEn, ExpenseCategory.entries, { it.labelEn }, { category = it })
                if (category == ExpenseCategory.DRIVER_BATA) {
                    DropdownPickerField(
                        label = "Driver (Optional)",
                        selectedLabel = driverId?.let { state.driverMap[it]?.name } ?: "",
                        options = state.activeDrivers,
                        optionLabel = { it.name },
                        onOptionSelected = { driverId = it.id },
                        allowClear = true,
                        onClear = { driverId = null }
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; err = null },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownPickerField("Payment Method", mode.labelEn, PaymentMode.entries, { it.labelEn }, { mode = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Petrol Bunk / Bill No.") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Bill / Receipt Photo (Private)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val (uri, path) = receiptStorage.createTempCameraCaptureUri()
                            tempCamPath = path
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Camera", maxLines = 1)
                    }
                }
                if (!receiptPath.isNullOrBlank() && File(receiptPath!!).exists()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(
                            model = File(receiptPath!!),
                            contentDescription = "Attached bill",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPreviewPhoto(receiptPath!!) }
                        )
                        TextButton(onClick = { receiptPath = null }) {
                            Text("Remove photo", color = DangerRed)
                        }
                    }
                }

                err?.let { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = Money.parseRupeesToPaise(amountInput)
                    if (amt == null || amt <= 0L) {
                        err = "Enter a valid positive amount"
                        return@Button
                    }
                    onSave(
                        Expense(
                            id = existing?.id ?: 0L,
                            expenseDate = dateIso,
                            vehicleId = vehicleId,
                            driverId = driverId,
                            category = category.name,
                            amountPaise = amt,
                            paymentMode = mode.name,
                            notes = notes.trim(),
                            receiptImagePath = receiptPath
                        )
                    ) { msg -> err = msg }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
