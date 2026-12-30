package com.example

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MaterialLoad
import com.example.data.TravelJob
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.JobType
import com.example.domain.PartyType
import com.example.ui.LedgerViewModel
import com.example.ui.components.KanakifyMiniVectorBadge
import com.example.ui.components.KanakifySplashLoadingView
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.DriversScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.MaterialLoadFormDialog
import com.example.ui.screens.MoreDestination
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OwnerProfileScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsBackupScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.screens.TravelJobFormDialog
import com.example.ui.screens.VehiclesScreen
import com.example.auth.GoogleIdentityProfile
import com.example.ui.screens.AskLedgerSheet
import com.example.ui.screens.VoiceEntrySheet
import com.example.voice.VoiceDraftKind
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakifyTheme
import com.example.ui.theme.SurfaceWhite

private enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    LEDGER(Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_ledger"),
    TRIPS(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_trips"),
    REPORTS(Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_reports")
}

class MainActivity : ComponentActivity() {
    private val isFirstStateReady = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Keep native splash onscreen strictly until Room delivers its first emission (no artificial delay).
        splashScreen.setKeepOnScreenCondition { !isFirstStateReady.get() }
        splashScreen.setOnExitAnimationListener { provider ->
            if (isReducedMotionEnabled(this)) {
                provider.remove()
            } else {
                val view = provider.view
                val iconView = runCatching { provider.iconView }.getOrNull()
                val fadeOut = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0f)
                val scaleX = iconView?.let { ObjectAnimator.ofFloat(it, View.SCALE_X, 1f, 1.12f) }
                val scaleY = iconView?.let { ObjectAnimator.ofFloat(it, View.SCALE_Y, 1f, 1.12f) }
                val animators = listOfNotNull(fadeOut, scaleX, scaleY)
                AnimatorSet().apply {
                    interpolator = DecelerateInterpolator()
                    duration = 220L
                    playTogether(animators)
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            provider.remove()
                        }
                        override fun onAnimationCancel(animation: Animator) {
                            provider.remove()
                        }
                    })
                    start()
                }
            }
        }

        enableEdgeToEdge()
        setContent {
            VehicleLedgerRoot(
                onFirstStateReady = { isFirstStateReady.set(true) }
            )
        }
    }
}

@Composable
fun VehicleLedgerRoot(
    vm: LedgerViewModel = viewModel(),
    onFirstStateReady: () -> Unit = {}
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var previewLang by remember { mutableStateOf<AppLanguage?>(null) }
    var pendingOnboardingGoogle by remember { mutableStateOf<GoogleIdentityProfile?>(null) }
    val activeLang = if (state.isOnboardingCompleted) state.language else (previewLang ?: state.language)
    val strings = remember(activeLang) { stringsFor(activeLang) }

    LaunchedEffect(state.isLoading, state.loadError) {
        if (!state.isLoading || state.loadError != null) {
            onFirstStateReady()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    KanakifyTheme(isTamil = activeLang == AppLanguage.TAMIL) {
        CompositionLocalProvider(
            LocalStrings provides strings,
            LocalAppLanguage provides activeLang
        ) {
            when {
                state.isLoading || state.loadError != null -> {
                    KanakifySplashLoadingView(
                        loadError = state.loadError,
                        onRetry = { vm.retryLoad() }
                    )
                }
                !state.isOnboardingCompleted -> {
                    OnboardingScreen(
                        onComplete = { bizName, type, ownerName, pin, lang, vehs, drvs, onRes ->
                            vm.completeOnboarding(bizName, type, ownerName, pin, lang, vehs, drvs) { res ->
                                val g = pendingOnboardingGoogle
                                if (res is com.example.data.RepoResult.Success && g != null) {
                                    vm.linkGoogleAccount(g.sub, g.email, g.displayName, pin) {}
                                }
                                onRes(res)
                            }
                        },
                        onLanguagePreview = { previewLang = it },
                        onGoogleLinked = { pendingOnboardingGoogle = it }
                    )
                }
                !state.isUnlocked -> {
                    PinLockScreen(
                        businessName = state.settings?.businessName ?: "Kanakify",
                        linkedGoogleSub = state.settings?.linkedGoogleSub.orEmpty(),
                        linkedGoogleEmail = state.settings?.linkedGoogleEmail.orEmpty(),
                        onAttemptUnlock = { pin, onRes -> vm.tryUnlock(pin, onRes) },
                        onUnlockViaMatchedGoogle = { sub ->
                            vm.tryUnlockWithGoogleSub(sub)
                        }
                    )
                }
                else -> {
                    MainAuthenticatedShell(
                        vm = vm,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAuthenticatedShell(
    vm: LedgerViewModel,
    snackbarHostState: SnackbarHostState
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val s = LocalStrings.current

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var jobsInitialTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf<MoreDestination?>(null) }
    var openAddImmediately by remember { mutableStateOf(false) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showVoiceEntryHint by remember { mutableStateOf<VoiceDraftKind?>(null) }
    var showVoiceEntry by remember { mutableStateOf(false) }
    var showAskLedger by remember { mutableStateOf(false) }
    val aiStatus by vm.onDeviceAiManager.status.collectAsStateWithLifecycle()

    // Global modal form states
    var travelFormState by remember { mutableStateOf<Pair<TravelJob?, String>?>(null) }
    var loadFormState by remember { mutableStateOf<Pair<MaterialLoad?, String>?>(null) }

    Scaffold(
        containerColor = KanakIcyBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (subScreen == null) {
                KanakifyBottomBar(
                    currentTab = currentTab,
                    homeLabel = s.navHome,
                    ledgerLabel = s.navLedger,
                    tripsLabel = s.navTrips,
                    reportsLabel = s.reports,
                    onSelectTab = { currentTab = it },
                    onAddClick = { showQuickAddSheet = true }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (subScreen) {
                MoreDestination.ALL_MODULES -> MoreScreen(
                    state = state,
                    onNavigate = { target ->
                        openAddImmediately = false
                        subScreen = target
                    },
                    onLockApp = { vm.lockApp() },
                    onBack = { subScreen = null }
                )
                MoreDestination.OWNER_PROFILE -> OwnerProfileScreen(
                    state = state,
                    receiptStorage = vm.receiptStorage,
                    onSaveProfile = { owner, biz, type, logo, phone, email, addr, gst, cb ->
                        vm.saveOwnerProfile(owner, biz, type, logo, phone, email, addr, gst, cb)
                    },
                    onBack = { subScreen = null }
                )
                MoreDestination.CALENDAR -> CalendarScreen(
                    state = state,
                    onAddTravelForDate = { iso -> travelFormState = null to iso },
                    onAddLoadForDate = { iso -> loadFormState = null to iso },
                    onEditTravel = { job -> travelFormState = job to job.jobDate },
                    onEditLoad = { load -> loadFormState = load to load.loadDate },
                    onBack = { subScreen = null }
                )
                MoreDestination.VEHICLES -> VehiclesScreen(
                    state = state,
                    onSaveVehicle = { v, cb -> vm.saveVehicle(v, cb) },
                    onCheckLinks = { id, cb -> vm.checkVehicleLinks(id, cb) },
                    onDeleteOrArchive = { id, force -> vm.deleteOrArchiveVehicle(id, force) },
                    onSaveMaintenance = { log, alsoExp, mode, cb -> vm.saveMaintenanceLog(log, alsoExp, mode, cb) },
                    onDeleteMaintenance = { id -> vm.deleteMaintenanceLog(id) },
                    onBack = { subScreen = null }
                )
                MoreDestination.DRIVERS -> DriversScreen(
                    state = state,
                    onSaveDriver = { d, cb -> vm.saveDriver(d, cb) },
                    onCheckLinks = { id, cb -> vm.checkDriverLinks(id, cb) },
                    onDeleteOrArchive = { id, force -> vm.deleteOrArchiveDriver(id, force) },
                    onBack = { subScreen = null }
                )
                MoreDestination.CUSTOMERS -> CustomersScreen(
                    state = state,
                    openAddImmediately = openAddImmediately,
                    onSaveCustomer = { c, cb -> vm.saveCustomer(c, cb) },
                    onCheckLinks = { id, cb -> vm.checkCustomerLinks(id, cb) },
                    onDeleteOrArchive = { id, force -> vm.deleteOrArchiveCustomer(id, force) },
                    onBack = { openAddImmediately = false; subScreen = null }
                )
                MoreDestination.SUPPLIERS -> SuppliersScreen(
                    state = state,
                    openAddImmediately = openAddImmediately,
                    onSaveSupplier = { sup, cb -> vm.saveSupplier(sup, cb) },
                    onCheckLinks = { id, cb -> vm.checkSupplierLinks(id, cb) },
                    onDeleteOrArchive = { id, force -> vm.deleteOrArchiveSupplier(id, force) },
                    onBack = { openAddImmediately = false; subScreen = null }
                )
                MoreDestination.EXPENSES -> ExpensesScreen(
                    state = state,
                    receiptStorage = vm.receiptStorage,
                    openAddImmediately = openAddImmediately,
                    onSaveExpense = { e, cb -> vm.saveExpense(e, cb) },
                    onDeleteExpense = { e -> vm.deleteExpense(e) },
                    onBack = { openAddImmediately = false; subScreen = null },
                    onOpenVoiceEntry = {
                        showVoiceEntryHint = VoiceDraftKind.EXPENSE
                        showVoiceEntry = true
                    }
                )
                MoreDestination.DOCUMENTS -> DocumentsScreen(
                    state = state,
                    onSaveDocument = { doc, label, cb -> vm.saveDocument(doc, label, cb) },
                    onDeleteDocument = { id -> vm.deleteDocument(id) },
                    onBack = { subScreen = null }
                )
                MoreDestination.REPORTS -> ReportsScreen(
                    state = state,
                    showBack = true,
                    onBuildReportXlsx = { report, cb -> vm.buildFilteredReportXlsx(report, cb) },
                    onMessage = { vm.emitMessage(it) },
                    onBack = { subScreen = null }
                )
                MoreDestination.SETTINGS_BACKUP -> SettingsBackupScreen(
                    state = state,
                    onOpenOwnerProfile = { subScreen = MoreDestination.OWNER_PROFILE },
                    onUpdateWeekStart = { mon ->
                        val biz = state.settings?.businessName ?: "Kanakify"
                        val bt = runCatching { com.example.domain.BusinessType.valueOf(state.settings?.businessType ?: "BOTH") }
                            .getOrDefault(com.example.domain.BusinessType.BOTH)
                        vm.updateBusinessProfile(biz, bt, mon)
                    },
                    onUpdateLanguage = { lang -> vm.updateLanguage(lang) },
                    onUpdateReminders = { enabled, csv -> vm.updateReminderPreferences(enabled, csv) },
                    onChangePin = { cur, next, cb -> vm.changePin(cur, next, cb) },
                    onLockApp = { vm.lockApp() },
                    onBuildAllDataXlsx = { start, end, label, cb -> vm.buildAllDataXlsx(start, end, label, cb) },
                    onBuildJsonBackup = { cb -> vm.buildJsonBackup(cb) },
                    onBuildJobsCsv = { cb -> vm.buildAllJobsCsv(cb) },
                    onRestoreJson = { json, cb -> vm.restoreFromJson(json, cb) },
                    onMessage = { vm.emitMessage(it) },
                    onBack = { subScreen = null },
                    aiManager = vm.onDeviceAiManager,
                    onUpdateVoiceLanguage = { vm.updateVoiceLanguage(it) },
                    onUpdateAiOptIn = { vm.updateOnDeviceAiOptIn(it) },
                    onLinkGoogle = { profile, pin, cb ->
                        vm.linkGoogleAccount(profile.sub, profile.email, profile.displayName, pin, cb)
                    },
                    onUnlinkGoogle = { pin, cb -> vm.unlinkGoogleAccount(pin, cb) }
                )
                null -> {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            state = state,
                            onAddEntry = { showQuickAddSheet = true },
                            onOpenCustomers = { openAddImmediately = false; subScreen = MoreDestination.CUSTOMERS },
                            onOpenVehicles = { subScreen = MoreDestination.VEHICLES },
                            onOpenTrips = { currentTab = MainTab.TRIPS },
                            onOpenExpenses = { openAddImmediately = false; subScreen = MoreDestination.EXPENSES },
                            onOpenLedger = { currentTab = MainTab.LEDGER },
                            onOpenReports = { currentTab = MainTab.REPORTS },
                            onOpenCalendar = { subScreen = MoreDestination.CALENDAR },
                            onOpenDocuments = { subScreen = MoreDestination.DOCUMENTS },
                            onOpenProfile = { subScreen = MoreDestination.OWNER_PROFILE },
                            onOpenAllModules = { subScreen = MoreDestination.ALL_MODULES },
                            onBuildAllDataXlsx = { start, end, label, cb -> vm.buildAllDataXlsx(start, end, label, cb) },
                            onMessage = { vm.emitMessage(it) },
                            onOpenVoiceEntry = {
                                showVoiceEntryHint = null
                                showVoiceEntry = true
                            },
                            onOpenAskLedger = { showAskLedger = true }
                        )
                        MainTab.LEDGER -> LedgerScreen(
                            state = state,
                            onRecordPayment = { pType, pId, date, amt, mode, ref, notes, isBulk, jType, jId, cb ->
                                vm.recordPayment(pType, pId, date, amt, mode, ref, notes, isBulk, jType, jId, cb)
                            },
                            onDeletePayment = { id -> vm.deletePayment(id) },
                            onOpenAddCustomer = { openAddImmediately = true; subScreen = MoreDestination.CUSTOMERS },
                            onOpenAddSupplier = { openAddImmediately = true; subScreen = MoreDestination.SUPPLIERS },
                            onBuildPartyXlsx = { pType, pName, pPhone, fLabel, invs, pays, sum, cb ->
                                vm.buildPartyStatementXlsx(pType, pName, pPhone, fLabel, invs, pays, sum, cb)
                            },
                            onMessage = { vm.emitMessage(it) },
                            onOpenVoiceEntry = {
                                showVoiceEntryHint = VoiceDraftKind.PAYMENT
                                showVoiceEntry = true
                            }
                        )
                        MainTab.TRIPS -> JobsScreen(
                            state = state,
                            initialTab = jobsInitialTab,
                            onAddTravel = { travelFormState = null to DateUtil.todayIso() },
                            onEditTravel = { job -> travelFormState = job to job.jobDate },
                            onAddLoad = { loadFormState = null to DateUtil.todayIso() },
                            onEditLoad = { load -> loadFormState = load to load.loadDate },
                            onAddTravelForDate = { iso -> travelFormState = null to iso },
                            onAddLoadForDate = { iso -> loadFormState = null to iso },
                            onOpenCalendar = { subScreen = MoreDestination.CALENDAR },
                            onOpenVoiceEntry = {
                                showVoiceEntryHint = if (jobsInitialTab == 1) VoiceDraftKind.MATERIAL else VoiceDraftKind.TRAVEL
                                showVoiceEntry = true
                            }
                        )
                        MainTab.REPORTS -> ReportsScreen(
                            state = state,
                            showBack = false,
                            onBuildReportXlsx = { report, cb -> vm.buildFilteredReportXlsx(report, cb) },
                            onMessage = { vm.emitMessage(it) }
                        )
                    }
                }
            }
        }
    }

    // Quick-Add Modal Bottom Sheet for center orange (+) button
    if (showQuickAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("quick_add_scroll"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.quickAddEntry,
                    style = MaterialTheme.typography.titleLarge,
                    color = KanakNavy
                )
                Surface(
                    onClick = {
                        showQuickAddSheet = false
                        showVoiceEntryHint = null
                        showVoiceEntry = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = KanakOrange,
                    modifier = Modifier.fillMaxWidth().testTag("quick_add_voice")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = s.voiceEntry, tint = Color.White, modifier = Modifier.size(26.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${s.voiceEntry} / குரல் பதிவு", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Text(s.voiceEntrySubtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }
                QuickAddOptionRow(
                    badgeKind = "bus",
                    title = s.addTravel,
                    subtitle = "Tourist van, bus, car trip with fare & advance",
                    testTag = "quick_add_travel",
                    onClick = {
                        showQuickAddSheet = false
                        jobsInitialTab = 0
                        travelFormState = null to DateUtil.todayIso()
                    }
                )
                QuickAddOptionRow(
                    badgeKind = "tipper",
                    title = "New Material Load",
                    subtitle = "Sand, M-Sand, blue metal, cement with buy & sell rates",
                    testTag = "quick_add_material",
                    onClick = {
                        showQuickAddSheet = false
                        jobsInitialTab = 1
                        loadFormState = null to DateUtil.todayIso()
                    }
                )
                QuickAddOptionRow(
                    badgeKind = "fuel",
                    title = "Add Expense",
                    subtitle = "Fuel, diesel, bata, toll, repair with bill photo",
                    testTag = "quick_add_expense",
                    onClick = {
                        showQuickAddSheet = false
                        openAddImmediately = true
                        subScreen = MoreDestination.EXPENSES
                    }
                )
                QuickAddOptionRow(
                    badgeKind = "ledger",
                    title = "Record Party Payment",
                    subtitle = "Receive from customer or pay supplier (FIFO bulk / invoice)",
                    testTag = "quick_add_payment",
                    onClick = {
                        showQuickAddSheet = false
                        currentTab = MainTab.LEDGER
                    }
                )
            }
        }
    }

    // Travel booking modal
    travelFormState?.let { (existing, initDate) ->
        TravelJobFormDialog(
            state = state,
            existing = existing,
            initialDateIso = initDate,
            onQuickAddCustomer = { c, cb -> vm.saveCustomer(c, cb) },
            onSave = { job, adv, mode, ref, cb -> vm.saveTravelJob(job, adv, mode, ref, cb) },
            onDelete = { id -> vm.deleteTravelJob(id) },
            onRecordAdditionalPayment = { partyId, jobId, amt, mode, ref ->
                vm.recordPayment(
                    PartyType.CUSTOMER, partyId, DateUtil.todayIso(), amt, mode, ref,
                    "Payment for travel #$jobId", isBulkSettlement = false,
                    specificJobType = JobType.TRAVEL, specificJobId = jobId
                )
            },
            onDismiss = { travelFormState = null }
        )
    }

    // Material load modal
    loadFormState?.let { (existing, initDate) ->
        MaterialLoadFormDialog(
            state = state,
            existing = existing,
            initialDateIso = initDate,
            onQuickAddCustomer = { c, cb -> vm.saveCustomer(c, cb) },
            onQuickAddSupplier = { sup, cb -> vm.saveSupplier(sup, cb) },
            onSave = { load, adv, mode, ref, cb -> vm.saveMaterialLoad(load, adv, mode, ref, cb) },
            onDelete = { id -> vm.deleteMaterialLoad(id) },
            onDismiss = { loadFormState = null }
        )
    }

    // Voice Entry Sheet (Tamil / Tanglish / English + deterministic draft review + TTS)
    if (showVoiceEntry) {
        VoiceEntrySheet(
            state = state,
            aiManager = vm.onDeviceAiManager,
            aiStatus = aiStatus,
            initialKindHint = showVoiceEntryHint,
            onVoiceLanguageChange = { vm.updateVoiceLanguage(it) },
            onSaveExpense = { exp, cb -> vm.saveExpense(exp, cb) },
            onSavePayment = { pType, pId, date, amt, mode, ref, notes, isBulk, cb ->
                vm.recordPayment(pType, pId, date, amt, mode, ref, notes, isBulk, null, null, cb)
            },
            onSaveTravel = { job, cb -> vm.saveTravelJob(job, 0L, com.example.domain.PaymentMode.CASH, "", cb) },
            onSaveMaterial = { load, cb -> vm.saveMaterialLoad(load, 0L, com.example.domain.PaymentMode.CASH, "", cb) },
            onMessage = { vm.emitMessage(it) },
            onDismiss = { showVoiceEntry = false }
        )
    }

    // Offline Deterministic Ask Your Ledger Q&A Sheet
    if (showAskLedger) {
        AskLedgerSheet(
            state = state,
            onMessage = { vm.emitMessage(it) },
            onDismiss = { showAskLedger = false }
        )
    }
}

@Composable
private fun KanakifyBottomBar(
    currentTab: MainTab,
    homeLabel: String,
    ledgerLabel: String,
    tripsLabel: String,
    reportsLabel: String,
    onSelectTab: (MainTab) -> Unit,
    onAddClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Surface(
            color = SurfaceWhite,
            shadowElevation = 10.dp,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                KanakNavItem(
                    tab = MainTab.HOME,
                    label = homeLabel,
                    selected = currentTab == MainTab.HOME,
                    onClick = { onSelectTab(MainTab.HOME) },
                    modifier = Modifier.weight(1f)
                )
                KanakNavItem(
                    tab = MainTab.LEDGER,
                    label = ledgerLabel,
                    selected = currentTab == MainTab.LEDGER,
                    onClick = { onSelectTab(MainTab.LEDGER) },
                    modifier = Modifier.weight(1f)
                )
                // Reserve center slot for raised orange (+) button
                Spacer(modifier = Modifier.width(68.dp))
                KanakNavItem(
                    tab = MainTab.TRIPS,
                    label = tripsLabel,
                    selected = currentTab == MainTab.TRIPS,
                    onClick = { onSelectTab(MainTab.TRIPS) },
                    modifier = Modifier.weight(1f)
                )
                KanakNavItem(
                    tab = MainTab.REPORTS,
                    label = reportsLabel,
                    selected = currentTab == MainTab.REPORTS,
                    onClick = { onSelectTab(MainTab.REPORTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Raised vibrant orange circular (+) primary button matching the design reference
        Surface(
            onClick = onAddClick,
            shape = CircleShape,
            color = KanakOrange,
            shadowElevation = 6.dp,
            border = BorderStroke(3.dp, SurfaceWhite),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-16).dp)
                .size(58.dp)
                .testTag("nav_add_fab")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add entry",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun KanakNavItem(
    tab: MainTab,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) Color.White else KanakRoyalBlue
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) KanakOrange else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .minimumInteractiveComponentSize()
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(tab.tag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = if (selected) Color.White else KanakNavy,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickAddOptionRow(
    badgeKind: String,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = KanakIcyBackground,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KanakifyMiniVectorBadge(kind = badgeKind, size = 46.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = KanakNavy)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
