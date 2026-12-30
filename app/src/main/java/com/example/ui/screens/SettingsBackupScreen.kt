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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.RepoResult
import com.example.data.XlsxWorkbookWriter
import com.example.data.toBusinessType
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.DateUtil
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.SectionCard
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.OnDeviceAiManager
import com.example.ai.OnDeviceAiStatus
import com.example.auth.GoogleIdentityManager
import com.example.auth.GoogleIdentityProfile
import com.example.auth.GoogleSignInResult
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ExcelGreen
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakPeachContainer
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.SurfaceWhite
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBackupScreen(
    state: LedgerUiState,
    onOpenOwnerProfile: () -> Unit,
    onUpdateWeekStart: (Boolean) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateReminders: (enabledGlobal: Boolean, defaultDaysCsv: String) -> Unit,
    onChangePin: (String, String, (RepoResult<Unit>) -> Unit) -> Unit,
    onLockApp: () -> Unit,
    onBuildAllDataXlsx: (start: String, end: String, label: String, (ByteArray) -> Unit) -> Unit,
    onBuildJsonBackup: ((String) -> Unit) -> Unit,
    onBuildJobsCsv: ((String) -> Unit) -> Unit,
    onRestoreJson: (String, (RepoResult<Unit>) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
    aiManager: OnDeviceAiManager? = null,
    onUpdateVoiceLanguage: (String) -> Unit = {},
    onUpdateAiOptIn: (Boolean) -> Unit = {},
    onLinkGoogle: (GoogleIdentityProfile, String, (RepoResult<Unit>) -> Unit) -> Unit = { _, _, cb -> cb(RepoResult.Error("Unavailable")) },
    onUnlinkGoogle: (String, (RepoResult<Unit>) -> Unit) -> Unit = { _, cb -> cb(RepoResult.Error("Unavailable")) }
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    val aiStatus = aiManager?.status?.collectAsStateWithLifecycle()?.value ?: OnDeviceAiStatus.UNAVAILABLE
    val aiProgress = aiManager?.downloadProgress?.collectAsStateWithLifecycle()?.value
    val aiError = aiManager?.lastError?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(aiManager) { aiManager?.refreshCapability() }

    var pendingLinkProfile by remember { mutableStateOf<GoogleIdentityProfile?>(null) }
    var showUnlinkPinDialog by remember { mutableStateOf(false) }
    var googleStatusMsg by remember { mutableStateOf<String?>(null) }

    val cur = state.settings
    var weekStartsMon by remember(cur?.weekStartsMonday) { mutableStateOf(cur?.weekStartsMonday ?: true) }
    var remindersEnabled by remember(cur?.remindersEnabledGlobal) { mutableStateOf(cur?.remindersEnabledGlobal ?: true) }
    val parsedDays = remember(cur?.defaultReminderDaysCsv) {
        (cur?.defaultReminderDaysCsv ?: "30,15,7")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }
    var selectedDays by remember(parsedDays) { mutableStateOf(parsedDays) }
    var showChangePin by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxWorkbookWriter.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            onBuildAllDataXlsx("1970-01-01", "2100-12-31", "All Dates") { bytes ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    onMessage("Excel workbook (.xlsx) exported")
                } catch (e: Exception) {
                    onMessage("Excel export failed: ${e.message}")
                }
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onBuildJsonBackup { json ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    onMessage("JSON backup saved (PIN not exported)")
                } catch (e: Exception) {
                    onMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onBuildJobsCsv { csv ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    onMessage("Jobs CSV exported")
                } catch (e: Exception) {
                    onMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!raw.isNullOrBlank()) {
                    pendingRestoreJson = raw
                } else {
                    onMessage("Selected file is empty")
                }
            } catch (e: Exception) {
                onMessage("Could not read file: ${e.message}")
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = KanakIcyBackground,
        topBar = {
            TopAppBar(
                title = { Text(s.settingsAndData, color = KanakNavy) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = KanakNavy)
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
                .testTag("settings_scroll_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Owner & Company Profile shortcut
            item {
                SectionCard(
                    onClick = onOpenOwnerProfile,
                    containerColor = SurfaceWhite
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("settings_owner_profile_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = KanakRoyalBlue)
                        Column(Modifier.weight(1f)) {
                            Text("Owner & Company Profile", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                            val ownerLabel = cur?.ownerName?.takeIf { it.isNotBlank() } ?: "Add owner name"
                            val bizLabel = cur?.businessName?.takeIf { it.isNotBlank() } ?: "Kanakify"
                            val typeLabel = cur?.businessType?.toBusinessType()?.labelEn ?: BusinessType.BOTH.labelEn
                            Text(
                                "$ownerLabel · $bizLabel ($typeLabel)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Language, Currency & Calendar Preferences
            item {
                SectionCard {
                    Text("Preferences", style = MaterialTheme.typography.titleMedium, color = KanakRoyalBlue)
                    Spacer(Modifier.height(10.dp))
                    Text("Language / மொழி", style = MaterialTheme.typography.labelLarge, color = KanakNavy)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.language == lang,
                                onClick = { onUpdateLanguage(lang) },
                                label = { Text(lang.displayName) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.currencyLabel, style = MaterialTheme.typography.bodyMedium, color = KanakNavy)
                        Text(s.currencyValueInr, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = KanakRoyalBlue)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.weekStartsMonday, style = MaterialTheme.typography.bodyMedium, color = KanakNavy)
                        Switch(
                            checked = weekStartsMon,
                            onCheckedChange = {
                                weekStartsMon = it
                                onUpdateWeekStart(it)
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = KanakOrange)
                        Text("${s.voiceEntry} (${s.language})", style = MaterialTheme.typography.labelLarge, color = KanakNavy)
                    }
                    Spacer(Modifier.height(4.dp))
                    val curVoice = cur?.voiceLangCode ?: "ta-IN"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ta-IN" to "தமிழ் (ta-IN)", "en-IN" to "English (en-IN)").forEach { (tag, label) ->
                            FilterChip(
                                selected = curVoice == tag,
                                onClick = { onUpdateVoiceLanguage(tag) },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Global Document Reminder Preferences
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = KanakOrange)
                        Text("Document Reminders", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Enable local expiry alerts", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Restored after device reboot (requires notification permission on Android 13+; battery optimization may delay exact timing).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = remindersEnabled,
                            onCheckedChange = {
                                remindersEnabled = it
                                val csv = selectedDays.sortedDescending().joinToString(",")
                                onUpdateReminders(it, csv.ifBlank { "30,15,7" })
                            },
                            modifier = Modifier.testTag("settings_reminders_switch")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Default lead days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 15, 7).forEach { day ->
                            val isSel = day in selectedDays
                            FilterChip(
                                selected = isSel,
                                enabled = remindersEnabled,
                                onClick = {
                                    val next = if (isSel && selectedDays.size > 1) selectedDays - day else selectedDays + day
                                    selectedDays = next
                                    onUpdateReminders(remindersEnabled, next.sortedDescending().joinToString(","))
                                },
                                label = { Text("${day}d before") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Security / PIN
            item {
                SectionCard {
                    Text("Owner PIN Security", style = MaterialTheme.typography.titleMedium, color = KanakRoyalBlue)
                    Text(
                        "Your PIN is securely hashed locally (PBKDF2) and never leaves this device or appears in backups or Excel exports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showChangePin = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_change_pin_btn")
                        ) {
                            Icon(Icons.Default.LockReset, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.changePin)
                        }
                        OutlinedButton(
                            onClick = onLockApp,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lock_app_btn")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.lockNow)
                        }
                    }
                }
            }

            // Optional Google Identity (Non-Firebase Credential Manager readiness)
            item {
                val linkedEmail = cur?.linkedGoogleEmail.orEmpty()
                val isLinked = cur?.linkedGoogleSub?.isNotBlank() == true
                SectionCard {
                    Text(s.googleAccountSection, style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    Spacer(Modifier.height(4.dp))
                    Text(s.googleIdentityOnlyNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (!GoogleIdentityManager.isConfigured) {
                        androidx.compose.material3.Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            color = KanakPeachContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(s.googleConfigRequiredTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = KanakOrange)
                                Text(s.googleConfigRequiredBody, style = MaterialTheme.typography.bodySmall, color = KanakNavy)
                                Text(
                                    "Package: ${GoogleIdentityManager.PACKAGE_NAME}\nSHA-1: ${GoogleIdentityManager.DEBUG_SHA1}\nSHA-256: ${GoogleIdentityManager.DEBUG_SHA256}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KanakNavy
                                )
                            }
                        }
                    } else {
                        Text(s.googleClientOnlyNote, style = MaterialTheme.typography.labelSmall, color = MintGreen)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (isLinked) {
                        Text(s.googleLinkedFormat.format(linkedEmail.ifBlank { "Google Account" }), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MintGreen)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { showUnlinkPinDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(s.googleUnlinkBtn)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                googleStatusMsg = null
                                scope.launch {
                                    when (val res = GoogleIdentityManager.signInWithGoogle(context)) {
                                        is GoogleSignInResult.Success -> pendingLinkProfile = res.profile
                                        GoogleSignInResult.NotConfigured -> googleStatusMsg = s.googleConfigRequiredTitle
                                        GoogleSignInResult.Cancelled -> {}
                                        is GoogleSignInResult.Error -> googleStatusMsg = res.message
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_google_link_btn")
                        ) {
                            Text(s.googleLinkBtn)
                        }
                    }
                    googleStatusMsg?.let { msg ->
                        Spacer(Modifier.height(4.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                    }
                }
            }

            // Optional On-Device AI (ML Kit GenAI Prompt API / Gemini Nano via AICore)
            item {
                val aiOptIn = cur?.onDeviceAiOptIn == true
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = KanakRoyalBlue)
                        Text(s.onDeviceAiTitle, style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    }
                    Spacer(Modifier.height(6.dp))
                    val statusText = when (aiStatus) {
                        OnDeviceAiStatus.API_TOO_LOW -> s.onDeviceAiStatusApiTooLow
                        OnDeviceAiStatus.UNAVAILABLE -> s.onDeviceAiStatusUnavailable
                        OnDeviceAiStatus.DOWNLOADABLE -> s.onDeviceAiStatusDownloadable
                        OnDeviceAiStatus.DOWNLOADING -> s.onDeviceAiStatusDownloading + (aiProgress?.let { " ($it)" } ?: "")
                        OnDeviceAiStatus.AVAILABLE -> s.onDeviceAiStatusAvailable
                    }
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        color = if (aiStatus == OnDeviceAiStatus.AVAILABLE) MintContainer else KanakSkyContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (aiStatus == OnDeviceAiStatus.AVAILABLE) MintGreen else KanakNavy,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    aiError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = DangerRed)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.onDeviceAiOptInLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = aiOptIn,
                            onCheckedChange = onUpdateAiOptIn,
                            enabled = aiStatus == OnDeviceAiStatus.AVAILABLE || aiStatus == OnDeviceAiStatus.DOWNLOADABLE
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { scope.launch { aiManager?.refreshCapability() } },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(s.onDeviceAiRefreshBtn, maxLines = 1)
                        }
                        if (aiStatus == OnDeviceAiStatus.DOWNLOADABLE) {
                            Button(
                                onClick = { scope.launch { aiManager?.downloadModelIfSupported() } },
                                colors = ButtonDefaults.buttonColors(containerColor = KanakRoyalBlue),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(s.onDeviceAiDownloadBtn, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s.onDeviceAiDisclosure,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Data Export & Backup / Restore
            item {
                SectionCard(containerColor = KanakSkyContainer.copy(alpha = 0.55f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.GridOn, contentDescription = null, tint = ExcelGreen)
                        Text("Excel Export & Backup", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Export a real .xlsx workbook with 16 worksheets (Company, Summary, Vehicles, Drivers, Customers, Suppliers, Trips, Material Loads, Expenses, Payments, Allocations, Documents, Maintenance, Weekly & Per-Vehicle reports).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { xlsxExportLauncher.launch("Kanakify_AllData_${DateUtil.todayIso()}.xlsx") },
                        colors = ButtonDefaults.buttonColors(containerColor = ExcelGreen),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("settings_export_xlsx_btn")
                    ) {
                        Icon(Icons.Default.GridOn, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export All Data (.xlsx)")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { jsonExportLauncher.launch("Kanakify_Backup_${DateUtil.todayIso()}.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = KanakRoyalBlue),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_export_json_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export JSON Backup")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { csvExportLauncher.launch("Kanakify_Jobs_${DateUtil.todayIso()}.csv") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Jobs CSV")
                        }
                        OutlinedButton(
                            onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_restore_json_btn")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }
                }
            }

            // Privacy & On-Device Storage Info
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = KanakNavy)
                        Text("Privacy & On-Device Data", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Kanakify runs 100% offline with a single-owner local SQLite database. No cloud account, external AI API, analytics, or payment gateway is used.\n\n" +
                            "Exports never include your PIN or hash, and private receipt photos stay in app storage (only optional filename references appear in Excel).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showChangePin) {
        ChangePinDialog(
            onSubmit = { curPin, next, onErr ->
                onChangePin(curPin, next) { res ->
                    if (res is RepoResult.Success) showChangePin = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDismiss = { showChangePin = false }
        )
    }

    pendingRestoreJson?.let { raw ->
        ConfirmActionDialog(
            title = "Overwrite All Records?",
            message = "Restoring from this backup will REPLACE all current vehicles, drivers, customers, suppliers, jobs, payments, expenses, documents, and service logs. Your current Owner PIN will remain unchanged. Continue?",
            confirmLabel = "Overwrite & Restore",
            isDestructive = true,
            onConfirm = {
                onRestoreJson(raw) { pendingRestoreJson = null }
            },
            onDismiss = { pendingRestoreJson = null }
        )
    }

    pendingLinkProfile?.let { profile ->
        PinConfirmDialog(
            title = s.googleLinkBtn,
            message = "${s.googlePinRequiredToLink}\n\n${profile.email}",
            confirmLabel = s.googleLinkBtn,
            onSubmit = { pin, onErr ->
                onLinkGoogle(profile, pin) { res ->
                    if (res is RepoResult.Success) pendingLinkProfile = null
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDismiss = { pendingLinkProfile = null }
        )
    }

    if (showUnlinkPinDialog) {
        PinConfirmDialog(
            title = s.googleUnlinkBtn,
            message = s.googlePinRequiredToLink,
            confirmLabel = s.googleUnlinkBtn,
            onSubmit = { pin, onErr ->
                onUnlinkGoogle(pin) { res ->
                    if (res is RepoResult.Success) showUnlinkPinDialog = false
                    else if (res is RepoResult.Error) onErr(res.message)
                }
            },
            onDismiss = { showUnlinkPinDialog = false }
        )
    }
}

@Composable
private fun PinConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onSubmit: (String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(message, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it; err = null },
                    label = { Text(s.enterPin) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                err?.let { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(pin) { err = it } },
                colors = ButtonDefaults.buttonColors(containerColor = KanakOrange),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun ChangePinDialog(
    onSubmit: (String, String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Owner PIN") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) currentPin = it; err = null },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newPin = it; err = null },
                    label = { Text("New PIN (4-6 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) confirmPin = it; err = null },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                err?.let { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin != confirmPin) { err = "New PINs do not match"; return@Button }
                    onSubmit(currentPin, newPin) { err = it }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KanakOrange),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Update PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
