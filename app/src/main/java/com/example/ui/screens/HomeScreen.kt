package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.XlsxWorkbookWriter
import com.example.data.toJobStatus
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobStatus
import com.example.domain.Money
import com.example.ui.LedgerUiState
import com.example.ui.components.DocUrgencyPill
import com.example.ui.components.DomainColors
import com.example.ui.components.JobStatusPill
import com.example.ui.components.KanakifyBalanceHero
import com.example.ui.components.KanakifyLoadingBanner
import com.example.ui.components.KanakifyMiniVectorBadge
import com.example.ui.components.KanakifyQuickTile
import com.example.ui.components.KanakifyWordmark
import com.example.ui.components.OverviewDonutChart
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.ExcelGreen
import com.example.ui.theme.ExcelMintBg
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakPeachContainer
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.LavenderContainer
import com.example.ui.theme.LavenderPurple
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.MoneyTextStyle
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOrange
import com.example.ui.theme.SkyIconBlue
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextSecondary
import java.io.File
import java.util.Calendar

private enum class OverviewPeriod(val label: String) {
    THIS_MONTH("This Month"),
    THIS_WEEK("This Week"),
    ALL_TIME("All Time")
}

@Composable
fun HomeScreen(
    state: LedgerUiState,
    onAddEntry: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenVehicles: () -> Unit,
    onOpenTrips: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAllModules: () -> Unit,
    onBuildAllDataXlsx: (start: String, end: String, label: String, (ByteArray) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    onOpenVoiceEntry: () -> Unit = {},
    onOpenAskLedger: () -> Unit = {}
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val isTa = LocalAppLanguage.current == AppLanguage.TAMIL
    val today = remember { DateUtil.todayIso() }
    val weekStartsMon = state.settings?.weekStartsMonday ?: true

    var hideBalance by remember { mutableStateOf(false) }
    var overviewPeriod by remember { mutableStateOf(OverviewPeriod.THIS_MONTH) }
    var periodMenuOpen by remember { mutableStateOf(false) }

    val (weekStart, weekEnd) = remember(today, weekStartsMon) { DateUtil.weekRange(today, weekStartsMon) }
    val (monthStart, monthEnd) = remember(today) {
        val (y, m) = DateUtil.currentYearMonth()
        DateUtil.monthRange(y, m)
    }
    val (prevMonthStart, prevMonthEnd) = remember(today) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        DateUtil.monthRange(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    val allTimeReport = remember(state) { state.reportFor("1970-01-01", "2100-12-31") }
    val monthReport = remember(state, monthStart, monthEnd) { state.reportFor(monthStart, monthEnd) }
    val prevMonthReport = remember(state, prevMonthStart, prevMonthEnd) { state.reportFor(prevMonthStart, prevMonthEnd) }
    val weekReport = remember(state, weekStart, weekEnd) { state.reportFor(weekStart, weekEnd) }

    val activePeriodReport = when (overviewPeriod) {
        OverviewPeriod.THIS_MONTH -> monthReport
        OverviewPeriod.THIS_WEEK -> weekReport
        OverviewPeriod.ALL_TIME -> allTimeReport
    }

    val displayIncomePaise = activePeriodReport.totalEarnedRevenuePaise
    val displayExpensePaise = activePeriodReport.bookedExpensesPaise + activePeriodReport.materialPurchaseCostPaise

    // Safe real month-over-month % helper (null if previous month is zero -> never fake!)
    val incDeltaPct: Double? = remember(monthReport, prevMonthReport) {
        if (prevMonthReport.totalEarnedRevenuePaise > 0L) {
            ((monthReport.totalEarnedRevenuePaise - prevMonthReport.totalEarnedRevenuePaise) * 100.0) / prevMonthReport.totalEarnedRevenuePaise
        } else null
    }
    val expDeltaPct: Double? = remember(monthReport, prevMonthReport) {
        val prevE = prevMonthReport.bookedExpensesPaise + prevMonthReport.materialPurchaseCostPaise
        val curE = monthReport.bookedExpensesPaise + monthReport.materialPurchaseCostPaise
        if (prevE > 0L) ((curE - prevE) * 100.0) / prevE else null
    }

    var isExportingXlsx by remember { mutableStateOf(false) }

    // SAF Excel (.xlsx) Export directly from dashboard tile
    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxWorkbookWriter.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            isExportingXlsx = true
            onBuildAllDataXlsx("1970-01-01", "2100-12-31", "All Dates") { bytes ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    onMessage("Excel workbook (.xlsx) saved")
                } catch (e: Exception) {
                    onMessage("Excel export failed: ${e.message}")
                } finally {
                    isExportingXlsx = false
                }
            }
        }
    }

    val dueDocs = remember(state.documents, today) { state.dueDocuments(30, today) }
    val todayTravels = remember(state.travelJobs, today) {
        state.travelJobs.filter { it.status != JobStatus.CANCELLED.name && today in it.jobDate..it.endDate }
    }
    val todayLoads = remember(state.materialLoads, today) {
        state.materialLoads.filter { it.status != JobStatus.CANCELLED.name && it.loadDate == today }
    }
    val upcomingTravels = remember(state.travelJobs, today) {
        state.travelJobs.filter { it.status != JobStatus.CANCELLED.name && it.jobDate > today }.sortedBy { it.jobDate }
    }
    val upcomingLoads = remember(state.materialLoads, today) {
        state.materialLoads.filter { it.status != JobStatus.CANCELLED.name && it.loadDate > today }.sortedBy { it.loadDate }
    }
    val assignedVehIds = remember(todayTravels, todayLoads) {
        (todayTravels.mapNotNull { it.vehicleId } + todayLoads.mapNotNull { it.vehicleId }).toSet()
    }

    val ownerDisplayName = state.settings?.ownerName?.trim().orEmpty()
    val logoPath = state.settings?.companyLogoPath?.trim().orEmpty()
    val greetingTitle = when {
        ownerDisplayName.isNotEmpty() && isTa -> "வணக்கம், $ownerDisplayName"
        ownerDisplayName.isNotEmpty() -> "Hello, $ownerDisplayName"
        isTa -> "வணக்கம்"
        else -> "Welcome"
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_owner_laptop_1798608311106) else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(KanakIcyBackground)
            .testTag("home_scroll_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header: Kanakify Logo + Tagline + Notifications Bell + Owner Profile Avatar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                KanakifyWordmark(logoSize = 44.dp, showTagline = true)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Notification bell button (with orange badge dot when docs due)
                    Surface(
                        onClick = onOpenDocuments,
                        shape = CircleShape,
                        color = SurfaceWhite,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, Color(0xFFE4ECF7)),
                        modifier = Modifier.size(48.dp).testTag("home_notifications_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = "Document Reminders",
                                tint = KanakNavy,
                                modifier = Modifier.size(22.dp)
                            )
                            if (dueDocs.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 10.dp, end = 10.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(KanakOrange)
                                )
                            }
                        }
                    }

                    // Owner Profile avatar button (shows custom logo if picked)
                    Surface(
                        onClick = onOpenProfile,
                        shape = CircleShape,
                        color = KanakRoyalBlue,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(48.dp).testTag("home_profile_btn")
                    ) {
                        if (logoPath.isNotEmpty() && File(logoPath).exists()) {
                            AsyncImage(
                                model = File(logoPath),
                                contentDescription = "Owner & Company Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    contentDescription = "Owner & Company Profile",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isExportingXlsx) {
            item {
                KanakifyLoadingBanner(label = stringResource(R.string.loading_exporting_excel))
            }
        }

        // 2. Dynamic Greeting + Friendly Cartoon Woman on Laptop Illustration
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greetingTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        ),
                        color = KanakNavy,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isTa) "உங்கள் வணிகச் சுருக்கம்" else "Here's your business summary",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    val bizLabel = state.settings?.businessName?.trim().orEmpty()
                    if (bizLabel.isNotEmpty() && !bizLabel.equals("Kanakify", ignoreCase = true)) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = KanakSkyContainer
                        ) {
                            Text(
                                text = bizLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = KanakRoyalBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                AsyncImage(
                    model = R.drawable.img_owner_laptop_1798608311106,
                    contentDescription = "Business owner working on laptop",
                    placeholder = previewPainter,
                    error = painterResource(R.drawable.img_owner_laptop_1798608311106),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(134.dp)
                        .height(100.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }

        // 3. Signature Royal Blue Total Balance Hero Card ("Every Rupee Counts.")
        item {
            KanakifyBalanceHero(
                title = s.totalBalance,
                balancePaise = allTimeReport.netCashMovementPaise,
                subtitleNote = if (isTa) {
                    "${s.receivablesDue}: ${Money.formatInr(allTimeReport.totalCustomerReceivableAsOfEndPaise)} · ${s.payablesDue}: ${Money.formatInr(allTimeReport.totalSupplierPayableAsOfEndPaise)}"
                } else {
                    "Due in: ${Money.formatInr(allTimeReport.totalCustomerReceivableAsOfEndPaise)} · Pay: ${Money.formatInr(allTimeReport.totalSupplierPayableAsOfEndPaise)}"
                },
                hidden = hideBalance,
                onToggleHidden = { hideBalance = !hideBalance }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenVoiceEntry,
                    shape = RoundedCornerShape(16.dp),
                    color = KanakOrange,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_voice_entry_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = s.voiceEntry, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isTa) "குரல் பதிவு" else "Voice Entry",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    onClick = onOpenAskLedger,
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, Color(0xFFD5E2F5)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("home_ask_ledger_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.QuestionAnswer, contentDescription = s.askBusinessTitle, tint = KanakRoyalBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isTa) "கணக்கைக் கேள்" else "Ask Ledger",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = KanakRoyalBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Side-by-side Total Income & Total Expenses cards (REAL data, zero hardcoded %)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Income Card (Mint)
                SectionCard(
                    modifier = Modifier.weight(1f),
                    containerColor = MintContainer,
                    borderColor = Color(0xFFD2F3DC),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenReports
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(MintGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (isTa) "மொத்த வருமானம்" else "Total Income",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = KanakNavy,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (hideBalance) "₹ •••••" else Money.formatInr(displayIncomePaise, compactZeroPaise = false),
                        style = MoneyTextStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = KanakNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFFD8F7E3)) {
                        Text(
                            text = if (incDeltaPct != null) {
                                val sign = if (incDeltaPct >= 0) "↑ +" else "↓ "
                                "$sign%.1f%% vs last mo".format(incDeltaPct)
                            } else {
                                overviewPeriod.label
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MintGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                // Expenses Card (Soft Rose/Peach)
                SectionCard(
                    modifier = Modifier.weight(1f),
                    containerColor = RoseContainer,
                    borderColor = Color(0xFFFCDFD9),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenExpenses
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(KanakOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (isTa) "மொத்த செலவு" else "Total Expenses",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = KanakNavy,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (hideBalance) "₹ •••••" else Money.formatInr(displayExpensePaise, compactZeroPaise = false),
                        style = MoneyTextStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = KanakNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFFFCE4DF)) {
                        Text(
                            text = if (expDeltaPct != null) {
                                val sign = if (expDeltaPct >= 0) "↑ +" else "↓ "
                                "$sign%.1f%% vs last mo".format(expDeltaPct)
                            } else {
                                overviewPeriod.label
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = RoseOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 5. Quick Actions (4 x 2 pastel rounded tiles + View All ->)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isTa) "விரைவுச் செயல்கள்" else "Quick Actions",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = KanakNavy
                )
                TextButton(onClick = onOpenAllModules) {
                    Text(if (isTa) "அனைத்தும்" else "View All", color = KanakOrange, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = KanakOrange, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KanakifyQuickTile(
                    label = if (isTa) "புதிய பதிவு" else "Add Entry",
                    icon = Icons.Default.Add,
                    iconTint = Color.White,
                    iconBg = KanakOrange,
                    tileBg = KanakPeachContainer,
                    onClick = onAddEntry,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_add_entry"
                )
                KanakifyQuickTile(
                    label = s.customers,
                    icon = Icons.Default.Groups,
                    iconTint = SkyIconBlue,
                    tileBg = KanakSkyContainer,
                    onClick = onOpenCustomers,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_customers"
                )
                KanakifyQuickTile(
                    label = s.vehicles,
                    icon = Icons.Default.DirectionsCar,
                    iconTint = LavenderPurple,
                    tileBg = LavenderContainer,
                    onClick = onOpenVehicles,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_vehicles"
                )
                KanakifyQuickTile(
                    label = if (isTa) "பயணங்கள்" else "Trips",
                    icon = Icons.Default.CalendarMonth,
                    iconTint = KanakRoyalBlue,
                    tileBg = KanakSkyContainer,
                    onClick = onOpenTrips,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_trips"
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KanakifyQuickTile(
                    label = s.expenses,
                    icon = Icons.Default.ReceiptLong,
                    iconTint = KanakOrange,
                    tileBg = KanakPeachContainer,
                    onClick = onOpenExpenses,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_expenses"
                )
                KanakifyQuickTile(
                    label = s.navLedger,
                    icon = Icons.Default.AccountBalanceWallet,
                    iconTint = SkyIconBlue,
                    tileBg = KanakSkyContainer,
                    onClick = onOpenLedger,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_ledger"
                )
                KanakifyQuickTile(
                    label = s.reports,
                    icon = Icons.Default.Assessment,
                    iconTint = LavenderPurple,
                    tileBg = LavenderContainer,
                    onClick = onOpenReports,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_reports"
                )
                KanakifyQuickTile(
                    label = if (isTa) "Excel" else "Export Excel",
                    icon = Icons.Default.GridOn,
                    iconTint = ExcelGreen,
                    tileBg = ExcelMintBg,
                    onClick = {
                        xlsxLauncher.launch("Kanakify_AllData_${DateUtil.todayIso()}.xlsx")
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_export_excel"
                )
            }
        }

        // 6. Real-data Overview Donut Chart Card
        item {
            SectionCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isTa) "மாதச் சுருக்கம்" else "${overviewPeriod.label} Overview",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = KanakNavy
                    )
                    Box {
                        Surface(
                            onClick = { periodMenuOpen = true },
                            shape = RoundedCornerShape(999.dp),
                            color = KanakIcyBackground,
                            border = BorderStroke(1.dp, Color(0xFFDCE5F2))
                        ) {
                            Text(
                                text = "${overviewPeriod.label} ▾",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = KanakNavy,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        DropdownMenu(expanded = periodMenuOpen, onDismissRequest = { periodMenuOpen = false }) {
                            OverviewPeriod.entries.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.label) },
                                    onClick = {
                                        overviewPeriod = p
                                        periodMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OverviewDonutChart(
                    incomePaise = displayIncomePaise,
                    expensePaise = displayExpensePaise,
                    incomeLabel = if (isTa) "வருமானம்" else "Income",
                    expenseLabel = if (isTa) "செலவு" else "Expenses"
                )
            }
        }

        // 7. Due Document Alerts banner (if any)
        if (dueDocs.isNotEmpty()) {
            item {
                SectionCard(
                    containerColor = KanakPeachContainer,
                    borderColor = KanakOrange.copy(alpha = 0.35f),
                    onClick = onOpenDocuments,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KanakifyMiniVectorBadge(kind = "fuel", size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text("${dueDocs.size} ${s.dueDocuments}", style = MaterialTheme.typography.titleSmall, color = KanakNavy)
                            val first = dueDocs.first()
                            val vName = state.vehicleMap[first.first.vehicleId]?.regNumber ?: "Vehicle"
                            Text("$vName · ${first.first.displayTypeName()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        DocUrgencyPill(dueDocs.first().second)
                    }
                }
            }
        }

        // 8. Fleet Availability & Today's Schedule Snapshot
        item {
            val activeVehCount = state.activeVehicles.size
            val availVehCount = state.activeVehicles.count { it.id !in assignedVehIds }
            SectionHeader(title = s.availability, actionText = s.navCalendar, onActionClick = onOpenCalendar)
            Spacer(Modifier.height(4.dp))
            SectionCard(contentPadding = PaddingValues(14.dp)) {
                if (activeVehCount == 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KanakifyMiniVectorBadge(kind = "van", size = 48.dp)
                        Column(Modifier.weight(1f)) {
                            Text("No vehicles added yet", style = MaterialTheme.typography.titleSmall)
                            Text("Tap Vehicles above to add vans, buses, tippers, or tractors.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    Text(
                        text = "$availVehCount of $activeVehCount vehicles available today · ${todayTravels.size + todayLoads.size} active jobs",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (availVehCount > 0) MintGreen else RoseOrange
                    )
                    Spacer(Modifier.height(6.dp))
                    state.activeVehicles.take(4).forEach { v ->
                        val busy = v.id in assignedVehIds
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(v.displayLabel, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                            StatusPill(
                                label = if (busy) s.busy else s.available,
                                containerColor = if (busy) KanakPeachContainer else MintContainer,
                                contentColor = if (busy) KanakOrange else MintGreen
                            )
                        }
                    }
                }
            }
        }

        // 9. Upcoming Jobs Preview
        if (todayTravels.isNotEmpty() || todayLoads.isNotEmpty() || upcomingTravels.isNotEmpty() || upcomingLoads.isNotEmpty()) {
            item {
                SectionHeader(title = "Today & Upcoming Trips", actionText = "View Trips", onActionClick = onOpenTrips)
            }
            items((todayTravels + upcomingTravels).take(3), key = { "ht_${it.id}" }) { job ->
                SectionCard(onClick = onOpenTrips, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KanakifyMiniVectorBadge(kind = "bus", size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text("${job.pickupLocation} → ${job.destination}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${DateUtil.shortDate(job.jobDate)} · ${job.customerNameSnapshot}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.formatInr(job.agreedFarePaise), style = MoneyTextStyle.copy(fontSize = 13.sp), color = KanakNavy)
                            JobStatusPill(job.status.toJobStatus(), isTa)
                        }
                    }
                }
            }
            items((todayLoads + upcomingLoads).take(2), key = { "hm_${it.id}" }) { load ->
                SectionCard(onClick = onOpenTrips, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KanakifyMiniVectorBadge(kind = "tipper", size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text("${load.materialName} → ${load.destinationSite}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${DateUtil.shortDate(load.loadDate)} · ${load.customerNameSnapshot.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Text(Money.formatInr(load.customerInvoicePaise), style = MoneyTextStyle.copy(fontSize = 13.sp), color = KanakRoyalBlue)
                    }
                }
            }
        }
    }
}
