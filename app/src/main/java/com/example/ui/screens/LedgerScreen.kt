package com.example.ui.screens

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
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Store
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BackupManager
import com.example.data.Customer
import com.example.data.FinanceCalculator
import com.example.data.PartyBalanceSummary
import com.example.data.PartyInvoiceItem
import com.example.data.PaymentRecord
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.XlsxWorkbookWriter
import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.JobType
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DomainColors
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JobStatusPill
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ExcelGreen
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OnDangerContainer
import com.example.ui.theme.OrangeTertiary
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary

@Composable
fun LedgerScreen(
    state: LedgerUiState,
    onRecordPayment: (
        partyType: PartyType,
        partyId: Long,
        date: String,
        amountPaise: Long,
        mode: PaymentMode,
        reference: String,
        notes: String,
        isBulk: Boolean,
        specificJobType: JobType?,
        specificJobId: Long?,
        onDone: (RepoResult<Long>) -> Unit
    ) -> Unit,
    onDeletePayment: (Long) -> Unit,
    onOpenAddCustomer: () -> Unit,
    onOpenAddSupplier: () -> Unit,
    onBuildPartyXlsx: (
        partyType: PartyType,
        partyName: String,
        partyPhone: String,
        filterLabel: String,
        invoices: List<PartyInvoiceItem>,
        payments: List<PaymentRecord>,
        summary: PartyBalanceSummary,
        onReady: (ByteArray) -> Unit
    ) -> Unit,
    onMessage: (String) -> Unit,
    onOpenVoiceEntry: () -> Unit = {}
) {
    val s = LocalStrings.current
    var tab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Suppliers
    var search by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(null) }

    val totalCustomerDue = remember(state) {
        state.customers.sumOf { state.customerSummary(it.id).duePaise }
    }
    val totalSupplierDue = remember(state) {
        state.suppliers.sumOf { state.supplierSummary(it.id).duePaise }
    }

    val filteredCustomers = remember(state.customers, search) {
        val q = search.trim().lowercase()
        state.customers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.town.lowercase().contains(q)
        }
    }
    val filteredSuppliers = remember(state.suppliers, search) {
        val q = search.trim().lowercase()
        state.suppliers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.town.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.navLedger, style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenVoiceEntry,
                    modifier = Modifier.testTag("ledger_voice_entry_btn")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = s.voiceEntry, tint = OrangeTertiary)
                }
                TextButton(
                    onClick = { if (tab == 0) onOpenAddCustomer() else onOpenAddSupplier() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (tab == 0) s.customers else s.suppliers)
                }
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = SurfaceWhite) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("${s.customers} (${state.customers.size})", maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("ledger_tab_customers")
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("${s.suppliers} (${state.suppliers.size})", maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("ledger_tab_suppliers")
            )
        }

        // Totals strip
        Surface(color = SurfaceWhite, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (tab == 0) "Total Receivable Due" else "Total Supplier Payable",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Money.formatInr(if (tab == 0) totalCustomerDue else totalSupplierDue),
                    style = MoneyTextStyle.copy(fontSize = 18.sp),
                    color = if (tab == 0) SuccessGreen else OrangeTertiary
                )
            }
        }

        SearchInputBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = s.search,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("ledger_scroll_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tab == 0) {
                if (filteredCustomers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Groups,
                            title = "No customers yet",
                            message = "Add customers/contractors to track invoices, advances, and weekly bulk settlements.",
                            actionLabel = s.addCustomer,
                            onAction = onOpenAddCustomer
                        )
                    }
                } else {
                    items(filteredCustomers, key = { "lc_${it.id}" }) { c ->
                        val sum = state.customerSummary(c.id)
                        SectionCard(onClick = { selectedCustomer = c }, contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        listOfNotNull(c.phone.ifBlank { null }, c.town.ifBlank { null }).joinToString(" · ").ifBlank { "No phone" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = when {
                                            sum.netBalancePaise > 0L -> Money.formatInr(sum.duePaise)
                                            sum.netBalancePaise < 0L -> "Cr ${Money.formatInr(sum.creditPaise)}"
                                            else -> "Settled"
                                        },
                                        style = MoneyTextStyle.copy(fontSize = 15.sp),
                                        color = when {
                                            sum.netBalancePaise > 0L -> OrangeTertiary
                                            sum.netBalancePaise < 0L -> TealPrimary
                                            else -> SuccessGreen
                                        }
                                    )
                                    Text(
                                        "Billed ${Money.formatInr(sum.totalInvoicedPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (sum.unallocatedCreditPaise > 0L) {
                                Spacer(Modifier.height(6.dp))
                                StatusPill(
                                    label = "Unallocated Credit ${Money.formatInr(sum.unallocatedCreditPaise)}",
                                    containerColor = DomainColors.travelsBg,
                                    contentColor = TealPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                if (filteredSuppliers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Store,
                            title = "No suppliers yet",
                            message = "Add quarries, crusher units, or cement suppliers to track material payables.",
                            actionLabel = s.addSupplier,
                            onAction = onOpenAddSupplier
                        )
                    }
                } else {
                    items(filteredSuppliers, key = { "ls_${it.id}" }) { sup ->
                        val sum = state.supplierSummary(sup.id)
                        SectionCard(onClick = { selectedSupplier = sup }, contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        listOfNotNull(sup.phone.ifBlank { null }, sup.town.ifBlank { null }).joinToString(" · ").ifBlank { "No phone" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = when {
                                            sum.netBalancePaise > 0L -> Money.formatInr(sum.duePaise)
                                            sum.netBalancePaise < 0L -> "Adv ${Money.formatInr(sum.creditPaise)}"
                                            else -> "Settled"
                                        },
                                        style = MoneyTextStyle.copy(fontSize = 15.sp),
                                        color = when {
                                            sum.netBalancePaise > 0L -> DangerRed
                                            sum.netBalancePaise < 0L -> TealPrimary
                                            else -> SuccessGreen
                                        }
                                    )
                                    Text(
                                        "Purchases ${Money.formatInr(sum.totalInvoicedPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedCustomer?.let { c ->
        PartyLedgerDetailDialog(
            state = state,
            partyType = PartyType.CUSTOMER,
            partyId = c.id,
            partyName = c.name,
            partyPhone = c.phone,
            onRecordPayment = onRecordPayment,
            onDeletePayment = onDeletePayment,
            onBuildPartyXlsx = onBuildPartyXlsx,
            onMessage = onMessage,
            onDismiss = { selectedCustomer = null }
        )
    }
    selectedSupplier?.let { sup ->
        PartyLedgerDetailDialog(
            state = state,
            partyType = PartyType.SUPPLIER,
            partyId = sup.id,
            partyName = sup.name,
            partyPhone = sup.phone,
            onRecordPayment = onRecordPayment,
            onDeletePayment = onDeletePayment,
            onBuildPartyXlsx = onBuildPartyXlsx,
            onMessage = onMessage,
            onDismiss = { selectedSupplier = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartyLedgerDetailDialog(
    state: LedgerUiState,
    partyType: PartyType,
    partyId: Long,
    partyName: String,
    partyPhone: String,
    onRecordPayment: (
        partyType: PartyType, partyId: Long, date: String, amountPaise: Long,
        mode: PaymentMode, reference: String, notes: String, isBulk: Boolean,
        specificJobType: JobType?, specificJobId: Long?, onDone: (RepoResult<Long>) -> Unit
    ) -> Unit,
    onDeletePayment: (Long) -> Unit,
    onBuildPartyXlsx: (
        partyType: PartyType,
        partyName: String,
        partyPhone: String,
        filterLabel: String,
        invoices: List<PartyInvoiceItem>,
        payments: List<PaymentRecord>,
        summary: PartyBalanceSummary,
        onReady: (ByteArray) -> Unit
    ) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val today = remember { DateUtil.todayIso() }
    val weekStartMon = state.settings?.weekStartsMonday ?: true
    var filterThisWeek by remember { mutableStateOf(false) }
    var weekAnchor by remember { mutableStateOf(today) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var bulkDefault by remember { mutableStateOf(true) }
    var paymentToDelete by remember { mutableStateOf<PaymentRecord?>(null) }

    val (wStart, wEnd) = remember(weekAnchor, weekStartMon) { DateUtil.weekRange(weekAnchor, weekStartMon) }

    val allInvoices = remember(state, partyType, partyId) {
        when (partyType) {
            PartyType.CUSTOMER -> FinanceCalculator.buildCustomerInvoices(
                partyId, state.travelJobs, state.materialLoads, state.allocations, state.payments
            )
            PartyType.SUPPLIER -> FinanceCalculator.buildSupplierInvoices(
                partyId, state.materialLoads, state.allocations, state.payments
            )
        }
    }
    val allPayments = remember(state.payments, partyType, partyId) {
        state.payments.filter { it.partyType == partyType.name && it.partyId == partyId }
    }
    val summary = remember(state, partyType, partyId) {
        FinanceCalculator.computePartySummary(
            partyType, partyId, state.travelJobs, state.materialLoads, state.payments, state.allocations
        )
    }

    val shownInvoices = if (filterThisWeek) allInvoices.filter { it.date in wStart..wEnd } else allInvoices
    val shownPayments = if (filterThisWeek) allPayments.filter { it.paymentDate in wStart..wEnd } else allPayments

    // SAF Excel (.xlsx) Export
    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxWorkbookWriter.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            onBuildPartyXlsx(
                partyType,
                partyName,
                partyPhone,
                if (filterThisWeek) "$wStart to $wEnd" else "All Dates",
                shownInvoices,
                shownPayments,
                summary
            ) { bytes ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    }
                    onMessage("Excel statement (.xlsx) exported")
                } catch (e: Exception) {
                    onMessage("Excel export failed: ${e.message}")
                }
            }
        }
    }

    // SAF CSV Export
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = BackupManager.buildPartyStatementCsv(
                    businessName = state.settings?.businessName ?: "Kanakify",
                    partyType = partyType,
                    partyName = partyName,
                    partyPhone = partyPhone,
                    invoices = shownInvoices,
                    payments = shownPayments,
                    summary = summary,
                    filterLabel = if (filterThisWeek) "$wStart to $wEnd" else "All Dates"
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onMessage("CSV statement exported")
            } catch (e: Exception) {
                onMessage("Export failed: ${e.message}")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentWindowInsets = WindowInsets(0),
            containerColor = SlateBackground,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(partyName, maxLines = 1)
                            Text(
                                "${partyType.name.lowercase().replaceFirstChar { it.uppercase() }} Ledger",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val safeName = partyName.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
                                xlsxLauncher.launch("Kanakify_${partyType.name}_${safeName}.xlsx")
                            },
                            modifier = Modifier.testTag("ledger_export_xlsx_btn")
                        ) {
                            Icon(Icons.Default.GridOn, contentDescription = "Export Excel Statement (.xlsx)", tint = ExcelGreen)
                        }
                        IconButton(onClick = {
                            val safeName = partyName.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
                            csvLauncher.launch("Kanakify_${partyType.name.lowercase()}_${safeName}_statement.csv")
                        }) {
                            Icon(Icons.Default.Download, contentDescription = "Export CSV Statement")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
                )
            }
        ) { pad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Summary Banner
                item {
                    SectionCard(
                        containerColor = if (partyType == PartyType.CUSTOMER) DomainColors.travelsBg else DomainColors.materialsBg
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Completed Billed", style = MaterialTheme.typography.labelSmall)
                                Text(Money.formatInr(summary.totalInvoicedPaise), style = MoneyTextStyle.copy(fontSize = 15.sp))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Paid", style = MaterialTheme.typography.labelSmall)
                                Text(Money.formatInr(summary.totalPaidPaise), style = MoneyTextStyle.copy(fontSize = 15.sp), color = SuccessGreen)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (summary.netBalancePaise >= 0) "Net Due" else "Credit", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    Money.formatInr(if (summary.netBalancePaise >= 0) summary.duePaise else summary.creditPaise),
                                    style = MoneyTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                    color = if (summary.netBalancePaise > 0) OrangeTertiary else TealPrimary
                                )
                            }
                        }
                        if (summary.unallocatedCreditPaise > 0L) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Unallocated advance/overpayment credit: ${Money.formatInr(summary.unallocatedCreditPaise)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    bulkDefault = true
                                    showPaymentDialog = true
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_bulk_settle_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Weekly Settle", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    bulkDefault = false
                                    showPaymentDialog = true
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Pay Invoice", maxLines = 1)
                            }
                        }
                    }
                }

                // Week filter toggle
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !filterThisWeek,
                            onClick = { filterThisWeek = false },
                            label = { Text("All Dates") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = filterThisWeek,
                            onClick = { filterThisWeek = true },
                            label = { Text("Week ${DateUtil.shortDate(wStart)}–${DateUtil.shortDate(wEnd)}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Jobs / Invoices section
                item {
                    Text("Jobs & Invoices (${shownInvoices.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (shownInvoices.isEmpty()) {
                    item {
                        SectionCard { Text("No jobs in this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                } else {
                    items(shownInvoices, key = { "inv_${it.jobType}_${it.jobId}" }) { inv ->
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${DateUtil.displayDate(inv.date)} · ${inv.jobType.name}", style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                                JobStatusPill(inv.status)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(inv.description, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Invoice: ${Money.formatInr(inv.invoicePaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp))
                                Text("Alloc: ${Money.formatInr(inv.allocatedPaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp), color = SuccessGreen)
                                Text(
                                    if (inv.status == JobStatus.COMPLETED) "Due: ${Money.formatInr(inv.outstandingPaise)}" else "Pending",
                                    style = MoneyTextStyle.copy(fontSize = 13.sp),
                                    color = if (inv.outstandingPaise > 0 && inv.status == JobStatus.COMPLETED) OrangeTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Payments section
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Payments & Settlements (${shownPayments.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (shownPayments.isEmpty()) {
                    item {
                        SectionCard { Text("No payments recorded in this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                } else {
                    items(shownPayments, key = { "pay_${it.id}" }) { p ->
                        val allocTotal = state.allocations.filter { it.paymentId == p.id }.sumOf { it.amountPaise }
                        val unalloc = (p.amountPaise - allocTotal).coerceAtLeast(0L)
                        SectionCard(contentPadding = PaddingValues(12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(Money.formatInr(p.amountPaise), style = MoneyTextStyle.copy(fontSize = 16.sp), color = SuccessGreen)
                                        StatusPill(
                                            if (p.isBulkSettlement) "FIFO Bulk" else p.mode,
                                            if (p.isBulkSettlement) DomainColors.materialsBg else DomainColors.positiveBg,
                                            if (p.isBulkSettlement) IndigoSecondary else SuccessGreen
                                        )
                                    }
                                    Text(
                                        "${DateUtil.displayDate(p.paymentDate)} · ${p.mode}${if (p.reference.isNotBlank()) " · Ref: ${p.reference}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (unalloc > 0L) {
                                        Text("Kept as credit: ${Money.formatInr(unalloc)}", style = MaterialTheme.typography.labelSmall, color = TealPrimary)
                                    }
                                    if (p.notes.isNotBlank()) {
                                        Text(p.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                IconButton(onClick = { paymentToDelete = p }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete payment", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPaymentDialog) {
        RecordPaymentDialog(
            partyType = partyType,
            partyName = partyName,
            defaultBulk = bulkDefault,
            outstandingInvoices = allInvoices.filter { it.status == JobStatus.COMPLETED && it.outstandingPaise > 0L },
            suggestedAmountPaise = summary.duePaise,
            onSave = { date, amount, mode, ref, notes, isBulk, jobType, jobId, onErr ->
                onRecordPayment(partyType, partyId, date, amount, mode, ref, notes, isBulk, jobType, jobId) { res ->
                    if (res is RepoResult.Success) showPaymentDialog = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDismiss = { showPaymentDialog = false }
        )
    }

    paymentToDelete?.let { p ->
        ConfirmActionDialog(
            title = "Delete Payment?",
            message = "Delete ${Money.formatInr(p.amountPaise)} on ${DateUtil.displayDate(p.paymentDate)}? Linked invoice allocations will be reversed and balances updated.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { onDeletePayment(p.id) },
            onDismiss = { paymentToDelete = null }
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    partyType: PartyType,
    partyName: String,
    defaultBulk: Boolean,
    outstandingInvoices: List<PartyInvoiceItem>,
    suggestedAmountPaise: Long,
    onSave: (
        date: String, amountPaise: Long, mode: PaymentMode, ref: String, notes: String,
        isBulk: Boolean, specificJobType: JobType?, specificJobId: Long?, onErr: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var dateIso by remember { mutableStateOf(DateUtil.todayIso()) }
    var isBulk by remember { mutableStateOf(defaultBulk) }
    var selectedInvoice by remember { mutableStateOf(outstandingInvoices.firstOrNull()) }
    var amountInput by remember {
        mutableStateOf(
            if (defaultBulk) Money.formatInput(suggestedAmountPaise)
            else selectedInvoice?.outstandingPaise?.let { Money.formatInput(it) } ?: ""
        )
    }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    var ref by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (partyType == PartyType.CUSTOMER) "Receive from $partyName"
                else "Pay $partyName"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("payment_dialog_scroll"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = isBulk,
                        onClick = { isBulk = true },
                        label = { Text("FIFO Bulk") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = !isBulk,
                        onClick = { isBulk = false },
                        label = { Text("Specific Job") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                if (isBulk) {
                    Text(
                        "Allocates oldest completed dues first. Any overpayment is preserved as party credit without duplicating revenue or expense.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    DropdownPickerField(
                        label = "Select Invoice",
                        selectedLabel = selectedInvoice?.let { "${it.date} · ${it.description} (Due ${Money.formatInr(it.outstandingPaise)})" } ?: "",
                        options = outstandingInvoices,
                        optionLabel = { "${it.date} · ${Money.formatInr(it.outstandingPaise)} due" },
                        onOptionSelected = {
                            selectedInvoice = it
                            amountInput = Money.formatInput(it.outstandingPaise)
                        },
                        placeholder = if (outstandingInvoices.isEmpty()) "No completed due invoices" else "Pick invoice"
                    )
                }
                DatePickerField("Payment Date", dateIso) { dateIso = it }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it; err = null },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                DropdownPickerField("Mode", mode.labelEn, PaymentMode.entries, { it.labelEn }, { mode = it })
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("UPI / Cheque Ref (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                err?.let {
                    Surface(color = DangerContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(it, color = OnDangerContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                    }
                }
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
                    if (!isBulk && selectedInvoice == null) {
                        err = "Select an invoice or switch to FIFO Bulk"
                        return@Button
                    }
                    onSave(
                        dateIso, amt, mode, ref, notes, isBulk,
                        if (isBulk) null else selectedInvoice?.jobType,
                        if (isBulk) null else selectedInvoice?.jobId
                    ) { msg -> err = msg }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("payment_save_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) { Text("Save Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
