package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.RepoResult
import com.example.data.VehicleDocument
import com.example.data.toDocType
import com.example.domain.DateUtil
import com.example.domain.DefaultCatalog
import com.example.domain.DocType
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DocUrgencyPill
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.OrangeTertiary
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    state: LedgerUiState,
    onSaveDocument: (VehicleDocument, String, (RepoResult<Long>) -> Unit) -> Unit,
    onDeleteDocument: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val today = remember { DateUtil.todayIso() }
    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    var editing by remember { mutableStateOf<VehicleDocument?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VehicleDocument?>(null) }

    val sortedDocs = remember(state.documents, today) {
        state.documents
            .map { it to DateUtil.daysBetween(today, it.expiryDate) }
            .sortedBy { it.second }
    }
    val expiredCount = sortedDocs.count { it.second < 0 }
    val dueSoonCount = sortedDocs.count { it.second in 0..30 }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = { Text("Vehicle Documents") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = TealPrimary,
                contentColor = SurfaceWhite
            ) { Icon(Icons.Default.Add, contentDescription = "Add Document") }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    SectionCard(containerColor = WarningContainer.copy(alpha = 0.7f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = OrangeTertiary)
                            Column(Modifier.weight(1f)) {
                                Text("Enable expiry reminders", style = MaterialTheme.typography.titleSmall)
                                Text("Allow local notifications for 30 / 15 / 7 day document alerts.", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Expired", "$expiredCount", "Renew immediately", accentColor = DangerRed, modifier = Modifier.weight(1f))
                    MetricCard("Due Soon (≤30d)", "$dueSoonCount", "Plan renewal", accentColor = OrangeTertiary, modifier = Modifier.weight(1f))
                    MetricCard("Total Docs", "${sortedDocs.size}", "Tracked", accentColor = SuccessGreen, modifier = Modifier.weight(1f))
                }
            }

            if (sortedDocs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Description,
                        title = "No vehicle documents tracked",
                        message = "Add FC/Fitness, Insurance, Permit, PUC, Road Tax, or custom certificates with expiry alerts.",
                        actionLabel = "Add Document",
                        onAction = { editing = null; showForm = true }
                    )
                }
            } else {
                items(sortedDocs, key = { it.first.id }) { (doc, days) ->
                    val vLabel = state.vehicleMap[doc.vehicleId]?.displayLabel ?: "Vehicle #${doc.vehicleId}"
                    SectionCard(onClick = { editing = doc; showForm = true }, contentPadding = PaddingValues(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("$vLabel · ${doc.displayTypeName()}", style = MaterialTheme.typography.titleSmall)
                                if (doc.documentNumber.isNotBlank()) {
                                    Text("No: ${doc.documentNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Expiry: ${DateUtil.displayDate(doc.expiryDate)}", style = MaterialTheme.typography.bodySmall)
                                if (doc.reminderEnabled) {
                                    Text("Alerts: ${doc.reminderDaysCsv} days before", style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                                }
                            }
                            DocUrgencyPill(days)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        DocumentFormDialog(
            state = state,
            existing = editing,
            onSave = { doc, label, onErr ->
                onSaveDocument(doc, label) { res ->
                    if (res is RepoResult.Success) showForm = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDelete = { doc -> deleteTarget = doc; showForm = false },
            onDismiss = { showForm = false }
        )
    }

    deleteTarget?.let { doc ->
        ConfirmActionDialog(
            title = "Delete Document?",
            message = "Remove ${doc.displayTypeName()} and cancel its scheduled reminders?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { onDeleteDocument(doc.id) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun DocumentFormDialog(
    state: LedgerUiState,
    existing: VehicleDocument?,
    onSave: (VehicleDocument, String, (String) -> Unit) -> Unit,
    onDelete: (VehicleDocument) -> Unit,
    onDismiss: () -> Unit
) {
    var vehicleId by remember { mutableStateOf(existing?.vehicleId ?: state.activeVehicles.firstOrNull()?.id ?: 0L) }
    var docType by remember { mutableStateOf(existing?.docType?.toDocType() ?: DocType.FC) }
    var customName by remember { mutableStateOf(existing?.customTypeName ?: "") }
    var docNumber by remember { mutableStateOf(existing?.documentNumber ?: "") }
    var expiryDate by remember { mutableStateOf(existing?.expiryDate ?: DateUtil.addDays(DateUtil.todayIso(), 30)) }
    var renewalDate by remember { mutableStateOf(existing?.renewalDate ?: "") }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    val selectedDays = remember {
        mutableStateListOf<Int>().apply {
            val parsed = (existing?.reminderDaysCsv ?: "30,15,7")
                .split(",").mapNotNull { it.trim().toIntOrNull() }
            addAll(parsed.ifEmpty { DefaultCatalog.reminderOptionsDays })
        }
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "Add Document" else "Edit Document")
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DangerRed)
                    }
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownPickerField(
                    label = "Vehicle *",
                    selectedLabel = state.vehicleMap[vehicleId]?.displayLabel ?: "",
                    options = state.activeVehicles,
                    optionLabel = { it.displayLabel },
                    onOptionSelected = { vehicleId = it.id },
                    placeholder = if (state.activeVehicles.isEmpty()) "Add a vehicle first" else "Select vehicle"
                )
                DropdownPickerField("Document Type", docType.labelEn, DocType.entries, { it.labelEn }, { docType = it })
                if (docType == DocType.CUSTOM) {
                    OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Custom Document Name *") }, singleLine = true)
                }
                OutlinedTextField(value = docNumber, onValueChange = { docNumber = it }, label = { Text("Certificate / Policy No.") }, singleLine = true)
                DatePickerField("Expiry Date *", expiryDate) { expiryDate = it }
                DatePickerField("Last Renewal Date (Optional)", renewalDate, allowClear = true, onClear = { renewalDate = "" }) { renewalDate = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Local Expiry Reminders", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (reminderEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DefaultCatalog.reminderOptionsDays.forEach { d ->
                            val sel = d in selectedDays
                            FilterChip(
                                selected = sel,
                                onClick = { if (sel) selectedDays.remove(d) else selectedDays.add(d) },
                                label = { Text("${d}d") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Agent Phone") }, singleLine = true)
                err?.let { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (vehicleId <= 0L) {
                        err = "Select a vehicle first"
                        return@Button
                    }
                    if (docType == DocType.CUSTOM && customName.isBlank()) {
                        err = "Enter custom document name"
                        return@Button
                    }
                    val vLabel = state.vehicleMap[vehicleId]?.regNumber ?: "Vehicle"
                    onSave(
                        VehicleDocument(
                            id = existing?.id ?: 0L,
                            vehicleId = vehicleId,
                            docType = docType.name,
                            customTypeName = customName.trim(),
                            documentNumber = docNumber.trim(),
                            expiryDate = expiryDate,
                            renewalDate = renewalDate.ifBlank { null },
                            reminderDaysCsv = selectedDays.sortedDescending().joinToString(","),
                            reminderEnabled = reminderEnabled,
                            notes = notes.trim()
                        ),
                        vLabel
                    ) { msg -> err = msg }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
