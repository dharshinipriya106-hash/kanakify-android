package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.ai.OnDeviceAiManager
import com.example.ai.OnDeviceAiStatus
import com.example.data.Customer
import com.example.data.Driver
import com.example.data.Expense
import com.example.data.MaterialLoad
import com.example.data.RepoResult
import com.example.data.Supplier
import com.example.data.TravelJob
import com.example.data.Vehicle
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.domain.ExpenseCategory
import com.example.domain.JobStatus
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.domain.Qty
import com.example.domain.VehicleCategory
import com.example.ui.LedgerUiState
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.SectionCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakPeachContainer
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextSecondary
import com.example.voice.SummaryTtsHelper
import com.example.voice.TtsResult
import com.example.voice.VoiceDraft
import com.example.voice.VoiceDraftKind
import com.example.voice.VoiceEntryManager
import com.example.voice.VoiceEntryParser
import com.example.voice.VoiceErrorKind
import com.example.voice.VoiceListenState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceEntrySheet(
    state: LedgerUiState,
    aiManager: OnDeviceAiManager,
    aiStatus: OnDeviceAiStatus,
    initialKindHint: VoiceDraftKind? = null,
    onVoiceLanguageChange: (String) -> Unit,
    onSaveExpense: (Expense, (RepoResult<Long>) -> Unit) -> Unit,
    onSavePayment: (
        PartyType, Long, String, Long, PaymentMode, String, String, Boolean, (RepoResult<Long>) -> Unit
    ) -> Unit,
    onSaveTravel: (TravelJob, (RepoResult<Long>) -> Unit) -> Unit,
    onSaveMaterial: (MaterialLoad, (RepoResult<Long>) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val isTa = LocalAppLanguage.current == AppLanguage.TAMIL
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var speechLang by remember(state.settings?.voiceLangCode) {
        mutableStateOf(
            state.settings?.voiceLangCode?.takeIf { it == "en-IN" || it == "ta-IN" }
                ?: if (isTa) "ta-IN" else "en-IN"
        )
    }
    var listenState by remember { mutableStateOf<VoiceListenState>(VoiceListenState.Idle) }
    var transcript by remember { mutableStateOf("") }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<VoiceDraft?>(null) }
    var aiAssisting by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // Editable draft fields (initialized when parsed)
    var dKind by remember { mutableStateOf(initialKindHint ?: VoiceDraftKind.EXPENSE) }
    var dDate by remember { mutableStateOf(DateUtil.todayIso()) }
    var dDateMissing by remember { mutableStateOf(false) }
    var dAmountText by remember { mutableStateOf("") }
    var dMode by remember { mutableStateOf(PaymentMode.CASH) }
    var dExpCat by remember { mutableStateOf<ExpenseCategory?>(null) }
    var dVehCat by remember { mutableStateOf<VehicleCategory?>(VehicleCategory.TOURIST_VAN) }
    var dVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var dDriver by remember { mutableStateOf<Driver?>(null) }
    var dCustomer by remember { mutableStateOf<Customer?>(null) }
    var dSupplier by remember { mutableStateOf<Supplier?>(null) }
    var dPartyType by remember { mutableStateOf(PartyType.CUSTOMER) }
    var dPickup by remember { mutableStateOf("") }
    var dDest by remember { mutableStateOf("") }
    var dMatName by remember { mutableStateOf("") }
    var dQtyText by remember { mutableStateOf("") }
    var dUnit by remember { mutableStateOf("Load") }
    var dNotes by remember { mutableStateOf("") }

    fun applyParsedDraft(parsed: VoiceDraft) {
        draft = parsed
        dKind = parsed.kind
        if (parsed.dateIso != null) {
            dDate = parsed.dateIso
            dDateMissing = false
        } else {
            dDateMissing = true
        }
        dAmountText = parsed.amountPaise?.let { Money.formatInput(it) } ?: ""
        dMode = parsed.paymentMode
        dExpCat = parsed.expenseCategory
        dVehCat = parsed.vehicleCategory ?: VehicleCategory.TOURIST_VAN
        dVehicle = parsed.matchedVehicle
        dDriver = parsed.matchedDriver
        dCustomer = parsed.matchedCustomer
        dSupplier = parsed.matchedSupplier
        dPartyType = parsed.partyType
        dPickup = parsed.pickupLocation.orEmpty()
        dDest = parsed.destination.orEmpty()
        dMatName = parsed.materialName.orEmpty()
        dQtyText = parsed.quantityMilli?.let { Qty.format(it) } ?: ""
        dUnit = parsed.unit
        dNotes = parsed.notes
    }

    fun parseCurrentTranscript(sourceText: String) {
        if (sourceText.isBlank()) {
            errorBanner = s.voiceNoSpeech
            return
        }
        errorBanner = null
        val parsed = VoiceEntryParser.parse(
            rawTranscript = sourceText,
            vehicles = state.vehicles,
            drivers = state.drivers,
            customers = state.customers,
            suppliers = state.suppliers,
            todayIso = DateUtil.todayIso()
        )
        applyParsedDraft(parsed)
    }

    val voiceManager = remember(context) {
        VoiceEntryManager(context) { next ->
            listenState = next
            when (next) {
                is VoiceListenState.Partial -> transcript = next.text
                is VoiceListenState.Result -> {
                    transcript = next.text
                    errorBanner = null
                    parseCurrentTranscript(next.text)
                }
                is VoiceListenState.Error -> {
                    errorBanner = when (next.kind) {
                        VoiceErrorKind.PERMISSION_DENIED -> s.voicePermissionDenied
                        VoiceErrorKind.UNAVAILABLE -> s.voiceNotAvailable
                        VoiceErrorKind.LANGUAGE_MISSING -> s.voiceLanguageMissing
                        VoiceErrorKind.NETWORK -> s.voiceNetworkError
                        VoiceErrorKind.NO_SPEECH -> s.voiceNoSpeech
                        VoiceErrorKind.OTHER -> s.voiceNotAvailable
                    }
                }
                else -> {}
            }
        }
    }

    val ttsHelper = remember(context) {
        SummaryTtsHelper(context) { speaking -> isSpeaking = speaking }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceManager.stopAndDestroy()
            ttsHelper.shutdown()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            errorBanner = null
            voiceManager.startListening(speechLang)
        } else {
            errorBanner = s.voicePermissionDenied
        }
    }

    val isListening = listenState is VoiceListenState.Listening || listenState is VoiceListenState.Partial
    val parsedAmountPaise = Money.parseRupeesToPaise(dAmountText)
    val parsedQtyMilli = Qty.parseToMilli(dQtyText)

    // Compute live missing required fields strictly from current editable values
    val liveMissing = remember(
        dKind, dDateMissing, dDate, parsedAmountPaise, dExpCat, dCustomer, dSupplier,
        dPartyType, dPickup, dDest, dMatName, parsedQtyMilli, isTa
    ) {
        val m = mutableListOf<String>()
        if (dDateMissing || dDate.isBlank()) m.add(if (isTa) "தேதி உறுதிப்படுத்தவும்" else "Confirm date")
        if (parsedAmountPaise == null || parsedAmountPaise <= 0L) m.add(if (isTa) "தொகை (₹)" else "Amount (₹)")
        when (dKind) {
            VoiceDraftKind.EXPENSE -> {
                if (dExpCat == null) m.add(if (isTa) "செலவு வகை" else "Expense category")
            }
            VoiceDraftKind.PAYMENT -> {
                if (dPartyType == PartyType.CUSTOMER && dCustomer == null) {
                    m.add(if (isTa) "வாடிக்கையாளர்" else "Customer")
                } else if (dPartyType == PartyType.SUPPLIER && dSupplier == null) {
                    m.add(if (isTa) "சப்ளையர்" else "Supplier")
                }
            }
            VoiceDraftKind.TRAVEL -> {
                if (dPickup.isBlank()) m.add(if (isTa) "புறப்படும் இடம்" else "Pickup")
                if (dDest.isBlank()) m.add(if (isTa) "செல்லும் இடம்" else "Destination")
                if (dCustomer == null) m.add(if (isTa) "வாடிக்கையாளர்" else "Customer")
            }
            VoiceDraftKind.MATERIAL -> {
                if (dMatName.isBlank()) m.add(if (isTa) "பொருள் பெயர்" else "Material")
                if (parsedQtyMilli == null || parsedQtyMilli <= 0L) m.add(if (isTa) "அளவு" else "Quantity")
                if (dDest.isBlank()) m.add(if (isTa) "இறக்கும் இடம்" else "Destination site")
                if (dCustomer == null) m.add(if (isTa) "வாடிக்கையாளர்" else "Customer")
            }
        }
        m
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = KanakIcyBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${s.voiceEntry} / குரல் பதிவு",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = KanakNavy
                        )
                        Text(
                            text = s.voiceEntrySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.close, tint = KanakNavy)
                    }
                }

                // Language switcher for Speech Recognition
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("ta-IN" to "தமிழ் (ta-IN)", "en-IN" to "English (en-IN)").forEach { (tag, label) ->
                        FilterChip(
                            selected = speechLang == tag,
                            onClick = {
                                speechLang = tag
                                onVoiceLanguageChange(tag)
                            },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Big Mic Control Card
                SectionCard(containerColor = SurfaceWhite) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (isListening) {
                                    voiceManager.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        errorBanner = null
                                        voiceManager.startListening(speechLang)
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = if (isListening) DangerRed else KanakOrange,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("voice_mic_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isListening) s.voiceStop else s.voiceTapToSpeak,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isListening) s.voiceListening else s.voiceTapToSpeak,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isListening) DangerRed else KanakNavy
                        )
                        if (voiceManager.isOnDeviceAvailable) {
                            Surface(shape = RoundedCornerShape(999.dp), color = MintContainer) {
                                Text(
                                    text = s.voiceOnDeviceActive,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = s.voiceExamplesHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Error banner (never hides keyboard fallback)
                errorBanner?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = KanakPeachContainer,
                        border = BorderStroke(1.dp, KanakOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = KanakOrange)
                            Text(err, style = MaterialTheme.typography.bodySmall, color = KanakNavy)
                        }
                    }
                }

                // Editable transcript (always available as keyboard fallback)
                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    label = { Text(s.voiceTranscriptLabel) },
                    placeholder = { Text(s.voiceKeyboardFallback) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { parseCurrentTranscript(transcript) },
                        colors = ButtonDefaults.buttonColors(containerColor = KanakRoyalBlue),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_parse_btn")
                    ) {
                        Text(s.voiceParseDraft)
                    }
                    if (state.settings?.onDeviceAiOptIn == true && aiStatus == OnDeviceAiStatus.AVAILABLE) {
                        OutlinedButton(
                            onClick = {
                                if (!aiAssisting && transcript.isNotBlank()) {
                                    aiAssisting = true
                                    scope.launch {
                                        val refined = aiManager.normalizeFreeFormDraftHint(transcript)
                                        aiAssisting = false
                                        if (!refined.isNullOrBlank()) {
                                            transcript = refined
                                            parseCurrentTranscript(refined)
                                        }
                                    }
                                }
                            },
                            enabled = !aiAssisting && transcript.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (aiAssisting) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Nano")
                            }
                        }
                    }
                }

                // Parsed Draft Review Card
                val curDraft = draft
                if (curDraft != null) {
                    HorizontalDivider()
                    SectionCard(containerColor = SurfaceWhite) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = RoundedCornerShape(10.dp), color = KanakSkyContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = s.voiceReviewBeforeSave,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = KanakRoyalBlue,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            // Draft Kind Selector
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    VoiceDraftKind.EXPENSE to (if (isTa) "செலவு" else "Expense"),
                                    VoiceDraftKind.PAYMENT to (if (isTa) "பணம்" else "Payment"),
                                    VoiceDraftKind.TRAVEL to (if (isTa) "பயணம்" else "Travel"),
                                    VoiceDraftKind.MATERIAL to (if (isTa) "பொருள்" else "Material")
                                ).forEach { (kind, lbl) ->
                                    FilterChip(
                                        selected = dKind == kind,
                                        onClick = { dKind = kind },
                                        label = { Text(lbl) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            // Ambiguity chips (from DB matches — NEVER guessed!)
                            if (curDraft.ambiguousVehicles.isNotEmpty()) {
                                Text(
                                    if (isTa) "வாகனம் தேர்வு செய்க:" else "Select matching vehicle:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KanakOrange
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    curDraft.ambiguousVehicles.forEach { v ->
                                        FilterChip(
                                            selected = dVehicle?.id == v.id,
                                            onClick = { dVehicle = v },
                                            label = { Text(v.displayLabel) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                            if (curDraft.ambiguousCustomers.isNotEmpty()) {
                                Text(
                                    if (isTa) "வாடிக்கையாளர் தேர்வு செய்க:" else "Select matching customer:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KanakOrange
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    curDraft.ambiguousCustomers.forEach { c ->
                                        FilterChip(
                                            selected = dCustomer?.id == c.id,
                                            onClick = { dCustomer = c },
                                            label = { Text(c.name) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                            if (curDraft.ambiguousSuppliers.isNotEmpty()) {
                                Text(
                                    if (isTa) "சப்ளையர் தேர்வு செய்க:" else "Select matching supplier:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KanakOrange
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    curDraft.ambiguousSuppliers.forEach { sup ->
                                        FilterChip(
                                            selected = dSupplier?.id == sup.id,
                                            onClick = { dSupplier = sup },
                                            label = { Text(sup.name) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }

                            // Common Date + Amount
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dDate,
                                    onValueChange = { dDate = it; dDateMissing = it.isBlank() },
                                    label = { Text(if (isTa) "தேதி (YYYY-MM-DD)" else "Date (YYYY-MM-DD)") },
                                    isError = dDateMissing,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dAmountText,
                                    onValueChange = { dAmountText = it },
                                    label = { Text(if (isTa) "தொகை (₹)" else "Amount (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = parsedAmountPaise == null || parsedAmountPaise <= 0L,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Kind-specific fields
                            when (dKind) {
                                VoiceDraftKind.EXPENSE -> {
                                    DropdownPickerField(
                                        label = if (isTa) "செலவு வகை *" else "Expense Category *",
                                        selectedLabel = dExpCat?.let { if (isTa) it.labelTa else it.labelEn } ?: if (isTa) "தேர்வு செய்க" else "Select...",
                                        options = ExpenseCategory.entries,
                                        optionLabel = { if (isTa) it.labelTa else it.labelEn },
                                        onOptionSelected = { dExpCat = it }
                                    )
                                    DropdownPickerField(
                                        label = if (isTa) "வாகனம் (விருப்பத்தேர்வு)" else "Vehicle (Optional)",
                                        selectedLabel = dVehicle?.displayLabel ?: (curDraft.rawVehicleHint?.let { "$it (not in DB)" } ?: if (isTa) "இல்லை" else "None"),
                                        options = listOf<Vehicle?>(null) + state.activeVehicles,
                                        optionLabel = { it?.displayLabel ?: if (isTa) "இல்லை" else "None" },
                                        onOptionSelected = { dVehicle = it }
                                    )
                                    DropdownPickerField(
                                        label = if (isTa) "பணம் செலுத்திய முறை" else "Payment Mode",
                                        selectedLabel = if (isTa) dMode.labelTa else dMode.labelEn,
                                        options = PaymentMode.entries,
                                        optionLabel = { if (isTa) it.labelTa else it.labelEn },
                                        onOptionSelected = { dMode = it }
                                    )
                                }

                                VoiceDraftKind.PAYMENT -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = dPartyType == PartyType.CUSTOMER,
                                            onClick = { dPartyType = PartyType.CUSTOMER },
                                            label = { Text(s.customers) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                        FilterChip(
                                            selected = dPartyType == PartyType.SUPPLIER,
                                            onClick = { dPartyType = PartyType.SUPPLIER },
                                            label = { Text(s.suppliers) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                    if (dPartyType == PartyType.CUSTOMER) {
                                        DropdownPickerField(
                                            label = "${s.customers} *",
                                            selectedLabel = dCustomer?.name ?: (curDraft.rawEntityHint?.let { "$it (select)" } ?: if (isTa) "தேர்வு செய்க" else "Select customer..."),
                                            options = state.activeCustomers,
                                            optionLabel = { "${it.name}${if (it.town.isNotBlank()) " (${it.town})" else ""}" },
                                            onOptionSelected = { dCustomer = it }
                                        )
                                    } else {
                                        DropdownPickerField(
                                            label = "${s.suppliers} *",
                                            selectedLabel = dSupplier?.name ?: (curDraft.rawEntityHint?.let { "$it (select)" } ?: if (isTa) "தேர்வு செய்க" else "Select supplier..."),
                                            options = state.activeSuppliers,
                                            optionLabel = { "${it.name}${if (it.town.isNotBlank()) " (${it.town})" else ""}" },
                                            onOptionSelected = { dSupplier = it }
                                        )
                                    }
                                    DropdownPickerField(
                                        label = if (isTa) "பணம் முறை" else "Payment Mode",
                                        selectedLabel = if (isTa) dMode.labelTa else dMode.labelEn,
                                        options = PaymentMode.entries,
                                        optionLabel = { if (isTa) it.labelTa else it.labelEn },
                                        onOptionSelected = { dMode = it }
                                    )
                                }

                                VoiceDraftKind.TRAVEL -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = dPickup,
                                            onValueChange = { dPickup = it },
                                            label = { Text(if (isTa) "புறப்படும் இடம் *" else "Pickup *") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = dDest,
                                            onValueChange = { dDest = it },
                                            label = { Text(if (isTa) "செல்லும் இடம் *" else "Destination *") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    DropdownPickerField(
                                        label = "${s.customers} *",
                                        selectedLabel = dCustomer?.name ?: if (isTa) "தேர்வு செய்க" else "Select customer...",
                                        options = state.activeCustomers,
                                        optionLabel = { it.name },
                                        onOptionSelected = { dCustomer = it }
                                    )
                                    DropdownPickerField(
                                        label = if (isTa) "வாகன வகை" else "Vehicle Category",
                                        selectedLabel = dVehCat?.let { if (isTa) it.labelTa else it.labelEn } ?: "-",
                                        options = VehicleCategory.entries,
                                        optionLabel = { if (isTa) it.labelTa else it.labelEn },
                                        onOptionSelected = { dVehCat = it }
                                    )
                                    DropdownPickerField(
                                        label = if (isTa) "வாகனம் (விருப்பத்தேர்வு)" else "Vehicle (Optional)",
                                        selectedLabel = dVehicle?.displayLabel ?: if (isTa) "பின்னர் ஒதுக்கு" else "Assign later",
                                        options = listOf<Vehicle?>(null) + state.activeVehicles,
                                        optionLabel = { it?.displayLabel ?: if (isTa) "பின்னர் ஒதுக்கு" else "Assign later" },
                                        onOptionSelected = { dVehicle = it }
                                    )
                                    DropdownPickerField(
                                        label = if (isTa) "ஓட்டுநர் (விருப்பத்தேர்வு)" else "Driver (Optional)",
                                        selectedLabel = dDriver?.name ?: if (isTa) "பின்னர் ஒதுக்கு" else "Assign later",
                                        options = listOf<Driver?>(null) + state.activeDrivers,
                                        optionLabel = { it?.name ?: if (isTa) "பின்னர் ஒதுக்கு" else "Assign later" },
                                        onOptionSelected = { dDriver = it }
                                    )
                                }

                                VoiceDraftKind.MATERIAL -> {
                                    OutlinedTextField(
                                        value = dMatName,
                                        onValueChange = { dMatName = it },
                                        label = { Text(if (isTa) "பொருள் பெயர் *" else "Material *") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = dQtyText,
                                            onValueChange = { dQtyText = it },
                                            label = { Text(if (isTa) "அளவு *" else "Quantity *") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = dUnit,
                                            onValueChange = { dUnit = it },
                                            label = { Text(if (isTa) "அலகு" else "Unit") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = dDest,
                                        onValueChange = { dDest = it },
                                        label = { Text(if (isTa) "இறக்கும் இடம் *" else "Destination Site *") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    DropdownPickerField(
                                        label = "${s.customers} *",
                                        selectedLabel = dCustomer?.name ?: if (isTa) "தேர்வு செய்க" else "Select customer...",
                                        options = state.activeCustomers,
                                        optionLabel = { it.name },
                                        onOptionSelected = { dCustomer = it }
                                    )
                                    DropdownPickerField(
                                        label = "${s.suppliers} (Optional)",
                                        selectedLabel = dSupplier?.name ?: if (isTa) "இல்லை" else "None",
                                        options = listOf<Supplier?>(null) + state.activeSuppliers,
                                        optionLabel = { it?.name ?: if (isTa) "இல்லை" else "None" },
                                        onOptionSelected = { dSupplier = it }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = dNotes,
                                onValueChange = { dNotes = it },
                                label = { Text(if (isTa) "குறிப்பு" else "Notes") },
                                singleLine = false,
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Live Missing Fields Banner
                            if (liveMissing.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = KanakPeachContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            s.voiceMissingFieldsTitle,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = KanakOrange
                                        )
                                        Text(
                                            liveMissing.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KanakNavy
                                        )
                                    }
                                }
                            }

                            // Read Aloud (TTS) Summary Button
                            val readoutText = remember(dKind, dDate, parsedAmountPaise, dExpCat, dCustomer, dSupplier, dPickup, dDest, dMatName, dQtyText, dUnit, dVehicle, isTa) {
                                VoiceDraft(
                                    kind = dKind,
                                    rawTranscript = dNotes,
                                    dateIso = if (dDateMissing) null else dDate,
                                    amountPaise = parsedAmountPaise,
                                    paymentMode = dMode,
                                    expenseCategory = dExpCat,
                                    vehicleCategory = dVehCat,
                                    pickupLocation = dPickup,
                                    destination = dDest,
                                    materialName = dMatName,
                                    quantityMilli = parsedQtyMilli,
                                    unit = dUnit,
                                    partyType = dPartyType,
                                    matchedVehicle = dVehicle,
                                    matchedDriver = dDriver,
                                    matchedCustomer = dCustomer,
                                    matchedSupplier = dSupplier
                                ).summaryText(isTa)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        if (isSpeaking) {
                                            ttsHelper.stop()
                                        } else {
                                            ttsHelper.speak(readoutText, if (isTa) "ta-IN" else "en-IN") { res ->
                                                when (res) {
                                                    TtsResult.ENGINE_UNAVAILABLE -> onMessage(s.ttsUnavailable)
                                                    TtsResult.LANGUAGE_MISSING -> onMessage(if (isTa) s.ttsTamilMissing else s.ttsUnavailable)
                                                    TtsResult.STARTED -> {}
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                        contentDescription = if (isSpeaking) s.stopSpeaking else s.speakSummary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isSpeaking) s.stopSpeaking else s.speakSummary)
                                }
                                Button(
                                    onClick = {
                                        if (isSaving || liveMissing.isNotEmpty() || parsedAmountPaise == null) return@Button
                                        isSaving = true
                                        val afterSave: (RepoResult<Long>) -> Unit = { res ->
                                            isSaving = false
                                            if (res is RepoResult.Success) onDismiss()
                                        }
                                        when (dKind) {
                                            VoiceDraftKind.EXPENSE -> onSaveExpense(
                                                Expense(
                                                    expenseDate = dDate,
                                                    vehicleId = dVehicle?.id,
                                                    driverId = dDriver?.id,
                                                    category = dExpCat!!.name,
                                                    amountPaise = parsedAmountPaise,
                                                    paymentMode = dMode.name,
                                                    notes = dNotes.trim()
                                                ),
                                                afterSave
                                            )
                                            VoiceDraftKind.PAYMENT -> {
                                                val partyId = if (dPartyType == PartyType.CUSTOMER) dCustomer!!.id else dSupplier!!.id
                                                onSavePayment(
                                                    dPartyType, partyId, dDate, parsedAmountPaise,
                                                    dMode, "", dNotes.trim(), true, afterSave
                                                )
                                            }
                                            VoiceDraftKind.TRAVEL -> onSaveTravel(
                                                TravelJob(
                                                    jobDate = dDate,
                                                    endDate = dDate,
                                                    vehicleCategory = (dVehCat ?: VehicleCategory.TOURIST_VAN).name,
                                                    vehicleId = dVehicle?.id,
                                                    driverId = dDriver?.id,
                                                    customerId = dCustomer!!.id,
                                                    customerNameSnapshot = dCustomer!!.name,
                                                    customerPhoneSnapshot = dCustomer!!.phone,
                                                    pickupLocation = dPickup.trim(),
                                                    destination = dDest.trim(),
                                                    agreedFarePaise = parsedAmountPaise,
                                                    notes = dNotes.trim(),
                                                    status = JobStatus.PLANNED.name
                                                ),
                                                afterSave
                                            )
                                            VoiceDraftKind.MATERIAL -> onSaveMaterial(
                                                MaterialLoad(
                                                    loadDate = dDate,
                                                    vehicleId = dVehicle?.id,
                                                    driverId = dDriver?.id,
                                                    materialName = dMatName.trim(),
                                                    quantityMilli = parsedQtyMilli!!,
                                                    unit = dUnit.trim().ifBlank { "Load" },
                                                    supplierId = dSupplier?.id,
                                                    supplierNameSnapshot = dSupplier?.name.orEmpty(),
                                                    customerId = dCustomer!!.id,
                                                    customerNameSnapshot = dCustomer!!.name,
                                                    destinationSite = dDest.trim(),
                                                    purchaseUnitRatePaise = 0L,
                                                    purchaseTotalPaise = 0L,
                                                    saleUnitRatePaise = if (parsedQtyMilli > 0L) (parsedAmountPaise * 1000L) / parsedQtyMilli else 0L,
                                                    saleTotalPaise = parsedAmountPaise,
                                                    notes = dNotes.trim(),
                                                    status = JobStatus.PLANNED.name
                                                ),
                                                afterSave
                                            )
                                        }
                                    },
                                    enabled = liveMissing.isEmpty() && !isSaving,
                                    colors = ButtonDefaults.buttonColors(containerColor = KanakOrange),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("voice_confirm_save_btn")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.voiceConfirmSave)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
