package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BackupManager
import com.example.data.PeriodFinancialReport
import com.example.data.XlsxWorkbookWriter
import com.example.domain.DateUtil
import com.example.domain.Money
import com.example.ui.LedgerUiState
import com.example.ui.components.DatePickerField
import com.example.ui.components.DomainColors
import com.example.ui.components.JobStatusPill
import com.example.ui.components.KanakifyLoadingBanner
import com.example.ui.components.SectionCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ExcelGreen
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.OrangeTertiary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: LedgerUiState,
    showBack: Boolean = true,
    onBuildReportXlsx: (PeriodFinancialReport, (ByteArray) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit = {}
) {
    if (showBack) BackHandler { onBack() }
    val context = LocalContext.current
    val today = remember { DateUtil.todayIso() }
    val weekStartsMon = state.settings?.weekStartsMonday ?: true
    val (initStart, initEnd) = remember(today, weekStartsMon) { DateUtil.weekRange(today, weekStartsMon) }

    var startDate by remember { mutableStateOf(initStart) }
    var endDate by remember { mutableStateOf(initEnd) }
    var selectedVehicleFilter by remember { mutableStateOf<Long?>(null) }

    val report = remember(state, startDate, endDate) {
        state.reportFor(startDate, endDate)
    }

    val filteredTripSheet = remember(report.tripSheetRows, selectedVehicleFilter) {
        if (selectedVehicleFilter == null) report.tripSheetRows
        else report.tripSheetRows.filter { it.vehicleId == selectedVehicleFilter }
    }

    var isExportingXlsx by remember { mutableStateOf(false) }

    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxWorkbookWriter.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            isExportingXlsx = true
            onBuildReportXlsx(report) { bytes ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    }
                    onMessage("Excel report (.xlsx) exported")
                } catch (e: Exception) {
                    onMessage("Excel export failed: ${e.message}")
                } finally {
                    isExportingXlsx = false
                }
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = BackupManager.buildFinancialReportCsv(
                    state.settings?.businessName ?: "Kanakify",
                    report
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onMessage("Report CSV exported")
            } catch (e: Exception) {
                onMessage("Export failed: ${e.message}")
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = KanakIcyBackground,
        topBar = {
            TopAppBar(
                title = { Text("Reports & Trip Sheet") },
                navigationIcon = {
                    if (showBack) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { xlsxLauncher.launch("Kanakify_Report_${startDate}_to_${endDate}.xlsx") },
                        modifier = Modifier.testTag("reports_export_xlsx_btn")
                    ) {
                        Icon(Icons.Default.GridOn, contentDescription = "Export Excel Report (.xlsx)", tint = ExcelGreen)
                    }
                    IconButton(onClick = { csvLauncher.launch("Kanakify_Report_${startDate}_to_${endDate}.csv") }) {
                        Icon(Icons.Default.Download, contentDescription = "Export CSV Report")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .testTag("reports_scroll_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isExportingXlsx) {
                item {
                    KanakifyLoadingBanner(label = stringResource(R.string.loading_exporting_excel))
                }
            }

            // Week Navigator + Custom Range
            item {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val newStart = DateUtil.addDays(startDate, -7)
                            val (ws, we) = DateUtil.weekRange(newStart, weekStartsMon)
                            startDate = ws; endDate = we
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
                        }
                        Text(
                            "${DateUtil.displayDate(startDate)} – ${DateUtil.displayDate(endDate)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(onClick = {
                            val newStart = DateUtil.addDays(startDate, 7)
                            val (ws, we) = DateUtil.weekRange(newStart, weekStartsMon)
                            startDate = ws; endDate = we
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { DatePickerField("From", startDate) { startDate = it; if (endDate < it) endDate = it } }
                        Box(Modifier.weight(1f)) { DatePickerField("To", endDate) { endDate = if (it < startDate) startDate else it } }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { xlsxLauncher.launch("Kanakify_Report_${startDate}_to_${endDate}.xlsx") },
                        colors = ButtonDefaults.buttonColors(containerColor = ExcelGreen),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.GridOn, contentDescription = null)
                        Spacer(Modifier.padding(start = 8.dp))
                        Text("Export Filtered Excel (.xlsx)")
                    }
                }
            }

            // ACCRUAL OPERATING PROFIT (Separated from Cash Flow!)
            item {
                SectionCard(containerColor = DomainColors.travelsBg.copy(alpha = 0.55f)) {
                    Text("1. OPERATING PROFIT (Accrual Basis)", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                    Text("Completed jobs/loads dated in range minus purchase cost & dated expenses. Unpaid bills count as earned revenue, NOT collected cash.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    ReportLine("Travel Earned Revenue", report.completedTravelRevenuePaise)
                    ReportLine("Material Sale + Transport", report.completedMaterialRevenuePaise)
                    ReportLine("Total Earned Revenue", report.totalEarnedRevenuePaise, bold = true)
                    ReportLine("Less: Material Purchase Cost", -report.materialPurchaseCostPaise, color = OrangeTertiary)
                    ReportLine("Less: Booked Expenses", -report.bookedExpensesPaise, color = OrangeTertiary)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    ReportLine(
                        "Operating Profit",
                        report.operatingProfitPaise,
                        bold = true,
                        color = if (report.operatingProfitPaise >= 0) SuccessGreen else DangerRed
                    )
                }
            }

            // CASH FLOW MOVEMENT (Strictly separate!)
            item {
                SectionCard(containerColor = DomainColors.materialsBg.copy(alpha = 0.55f)) {
                    Text("2. CASH FLOW MOVEMENT (Actual Cash)", style = MaterialTheme.typography.titleSmall, color = IndigoSecondary)
                    Text("Actual receipts & payments dated in range. Supplier settlements are cash outflow only—never counted as a second expense.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    ReportLine("Cash Collected from Customers", report.cashCollectedFromCustomersPaise, color = SuccessGreen)
                    ReportLine("  (incl. Weekly Bulk Settlements)", report.weeklyCustomerSettlementsPaise)
                    ReportLine("Less: Cash Paid to Suppliers", -report.cashPaidToSuppliersPaise, color = OrangeTertiary)
                    ReportLine("  (incl. Weekly Bulk Settlements)", -report.weeklySupplierSettlementsPaise)
                    ReportLine("Less: Expenses Paid", -report.expensesPaidPaise, color = OrangeTertiary)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    ReportLine(
                        "Net Cash Movement",
                        report.netCashMovementPaise,
                        bold = true,
                        color = if (report.netCashMovementPaise >= 0) IndigoSecondary else DangerRed
                    )
                }
            }

            // Balances as of Period End
            item {
                SectionCard {
                    Text("3. OUTSTANDING BALANCES (As of ${DateUtil.displayDate(endDate)})", style = MaterialTheme.typography.titleSmall, color = TealPrimary)
                    Spacer(Modifier.height(8.dp))
                    ReportLine("Customer Receivables Due", report.totalCustomerReceivableAsOfEndPaise, color = SuccessGreen)
                    ReportLine("Customer Advance / Credit", report.totalCustomerAdvanceCreditAsOfEndPaise, color = TealPrimary)
                    ReportLine("Supplier Payables Due", report.totalSupplierPayableAsOfEndPaise, color = OrangeTertiary)
                    ReportLine("Supplier Advance / Credit", report.totalSupplierAdvanceCreditAsOfEndPaise, color = TealPrimary)
                }
            }

            // Expense Breakdown
            item {
                SectionCard {
                    Text("4. EXPENSE BREAKDOWN", style = MaterialTheme.typography.titleSmall, color = OrangeTertiary)
                    Spacer(Modifier.height(8.dp))
                    ReportLine("Fuel / Diesel", report.fuelExpensePaise)
                    ReportLine("Driver Wages / Bata", report.driverExpensePaise)
                    ReportLine("Maintenance / Repair", report.maintenanceExpensePaise)
                    ReportLine("Other (Toll/Tyre/FC/Ins/Tax)", report.otherExpensePaise)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    ReportLine("Total Expenses", report.bookedExpensesPaise, bold = true, color = OrangeTertiary)
                }
            }

            // Per-Vehicle Summary
            if (report.vehicleSummaries.isNotEmpty()) {
                item {
                    Text("Per-Vehicle Contribution", style = MaterialTheme.typography.titleMedium)
                }
                items(report.vehicleSummaries, key = { "vs_${it.vehicleId}" }) { vs ->
                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(vs.vehicleLabel, style = MaterialTheme.typography.titleSmall)
                            Text("${vs.tripCount} completed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        ReportLine("Revenue", vs.earnedRevenuePaise)
                        if (vs.purchaseCostPaise > 0) ReportLine("Material Cost", -vs.purchaseCostPaise, color = OrangeTertiary)
                        ReportLine("Direct Expenses", -vs.directExpensesPaise, color = OrangeTertiary)
                        ReportLine("Net Contribution", vs.operatingContributionPaise, bold = true, color = if (vs.operatingContributionPaise >= 0) SuccessGreen else DangerRed)
                    }
                }
            }

            // Party Balances Snapshot
            item {
                SectionCard {
                    Text("Party Balances (As of ${DateUtil.shortDate(endDate)})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    val nonZeroCust = state.customers.map { it to report.customerBalances[it.id] }.filter { it.second != null && it.second!!.netBalancePaise != 0L }
                    if (nonZeroCust.isEmpty()) {
                        Text("All customer accounts settled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Customers", style = MaterialTheme.typography.labelMedium, color = TealPrimary)
                        nonZeroCust.forEach { (c, bal) ->
                            ReportLine(
                                if (bal!!.netBalancePaise > 0) "${c.name} (Due)" else "${c.name} (Cr)",
                                bal.netBalancePaise,
                                color = if (bal.netBalancePaise > 0) OrangeTertiary else TealPrimary
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val nonZeroSup = state.suppliers.map { it to report.supplierBalances[it.id] }.filter { it.second != null && it.second!!.netBalancePaise != 0L }
                    if (nonZeroSup.isEmpty()) {
                        Text("All supplier accounts settled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Suppliers", style = MaterialTheme.typography.labelMedium, color = IndigoSecondary)
                        nonZeroSup.forEach { (sup, bal) ->
                            ReportLine(
                                if (bal!!.netBalancePaise > 0) "${sup.name} (Pay)" else "${sup.name} (Adv)",
                                bal.netBalancePaise,
                                color = if (bal.netBalancePaise > 0) DangerRed else TealPrimary
                            )
                        }
                    }
                }
            }

            // Trip Sheet with Vehicle Filter
            item {
                Text("Trip & Load Sheet (${filteredTripSheet.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedVehicleFilter == null,
                        onClick = { selectedVehicleFilter = null },
                        label = { Text("All") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    state.activeVehicles.take(3).forEach { v ->
                        FilterChip(
                            selected = selectedVehicleFilter == v.id,
                            onClick = { selectedVehicleFilter = v.id },
                            label = { Text(v.regNumber.takeLast(4)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
            if (filteredTripSheet.isEmpty()) {
                item {
                    SectionCard { Text("No trips or loads in this period.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            } else {
                items(filteredTripSheet, key = { "ts_${it.jobType}_${it.jobId}" }) { row ->
                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${DateUtil.shortDate(row.date)} · ${row.vehicleLabel}", style = MaterialTheme.typography.labelMedium, color = TealPrimary)
                            JobStatusPill(row.status)
                        }
                        Text(row.routeOrMaterial, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Text("${row.customerLabel} · Driver: ${row.driverLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bill: ${Money.formatInr(row.revenuePaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp))
                            if (row.purchaseCostPaise > 0) Text("Cost: ${Money.formatInr(row.purchaseCostPaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp), color = OrangeTertiary)
                            Text("Alloc: ${Money.formatInr(row.allocatedCollectedPaise)}", style = MoneyTextStyle.copy(fontSize = 13.sp), color = SuccessGreen)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    amountPaise: Long,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            Money.formatInr(amountPaise),
            style = MoneyTextStyle.copy(
                fontSize = if (bold) 15.sp else 13.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = color
        )
    }
}
