package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Driver
import com.example.data.PinSecurityManager
import com.example.data.RepoResult
import com.example.data.Vehicle
import com.example.domain.AppLanguage
import com.example.domain.BusinessType
import com.example.domain.PhoneUtil
import com.example.domain.VehicleCategory
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.auth.GoogleIdentityManager
import com.example.auth.GoogleIdentityProfile
import com.example.auth.GoogleSignInResult
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.KanakifyWordmark
import com.example.ui.components.PinKeypad
import com.example.ui.components.SectionCard
import com.example.ui.i18n.LocalStrings
import kotlinx.coroutines.launch
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.SurfaceWhite

@Composable
fun OnboardingScreen(
    onComplete: (
        businessName: String,
        businessType: BusinessType,
        ownerName: String,
        pin: String,
        language: AppLanguage,
        vehicles: List<Vehicle>,
        drivers: List<Driver>,
        onResult: (RepoResult<Unit>) -> Unit
    ) -> Unit,
    onLanguagePreview: (AppLanguage) -> Unit,
    onGoogleLinked: (GoogleIdentityProfile) -> Unit = {}
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingGoogle by remember { mutableStateOf<GoogleIdentityProfile?>(null) }
    var googleNotice by remember { mutableStateOf<String?>(null) }
    var googleBusy by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) } // 0=Business, 1=Create PIN, 2=Confirm PIN, 3=Vehicles & Drivers (skippable)
    var businessName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var businessType by remember { mutableStateOf(BusinessType.BOTH) }
    var language by remember { mutableStateOf(AppLanguage.ENGLISH) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val draftVehicles = remember { mutableStateListOf<Vehicle>() }
    val draftDrivers = remember { mutableStateListOf<Driver>() }

    var newVehReg by remember { mutableStateOf("") }
    var newVehNick by remember { mutableStateOf("") }
    var newVehCat by remember { mutableStateOf(VehicleCategory.TOURIST_VAN) }

    var newDriverName by remember { mutableStateOf("") }
    var newDriverPhone by remember { mutableStateOf("") }

    val isTa = language == AppLanguage.TAMIL
    val isPreview = LocalInspectionMode.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KanakIcyBackground)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Header row with back + progress + language toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (step > 0) {
                IconButton(onClick = {
                    errorMsg = null
                    step--
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KanakNavy)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            Text(
                text = "Step ${step + 1} of 4",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                val next = if (language == AppLanguage.ENGLISH) AppLanguage.TAMIL else AppLanguage.ENGLISH
                language = next
                onLanguagePreview(next)
            }) {
                Text(if (isTa) "EN" else "தமிழ்", fontWeight = FontWeight.Bold, color = KanakRoyalBlue)
            }
        }
        LinearProgressIndicator(
            progress = { (step + 1) / 4f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = KanakOrange,
            trackColor = KanakSkyContainer
        )
        Spacer(Modifier.height(16.dp))

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "onboarding_step"
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
                    .testTag("onboarding_scroll_step_$currentStep"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (currentStep) {
                    0 -> {
                        KanakifyWordmark(logoSize = 52.dp, showTagline = true)

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = KanakSkyContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_fleet_banner_1798608310986,
                                contentDescription = "Kanakify fleet and transport illustration",
                                contentScale = ContentScale.Crop,
                                placeholder = if (isPreview) painterResource(R.drawable.img_fleet_banner_1798608310986) else null,
                                error = painterResource(R.drawable.img_fleet_banner_1798608310986),
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        SectionCard {
                            Text(
                                text = if (isTa) "உரிமையாளர் & நிறுவனம்" else "Owner & Business Details",
                                style = MaterialTheme.typography.titleMedium,
                                color = KanakNavy
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ownerName,
                                onValueChange = { ownerName = it },
                                label = { Text(if (isTa) "உரிமையாளர் பெயர் (விருப்பத்தேர்வு)" else "Your Name (Optional)") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_owner_name")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = {
                                    businessName = it
                                    errorMsg = null
                                },
                                label = { Text(if (isTa) "நிறுவனத்தின் பெயர் *" else "Business / Brand Name *") },
                                leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_business_name")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (!googleBusy) {
                                        googleBusy = true
                                        googleNotice = null
                                        scope.launch {
                                            when (val res = GoogleIdentityManager.signInWithGoogle(context)) {
                                                is GoogleSignInResult.Success -> {
                                                    pendingGoogle = res.profile
                                                    if (ownerName.isBlank() && res.profile.displayName.isNotBlank()) {
                                                        ownerName = res.profile.displayName
                                                    }
                                                    onGoogleLinked(res.profile)
                                                    googleNotice = s.googleLinkedFormat.format(res.profile.email)
                                                }
                                                GoogleSignInResult.NotConfigured -> {
                                                    googleNotice = s.googleConfigRequiredBody
                                                }
                                                GoogleSignInResult.Cancelled -> {}
                                                is GoogleSignInResult.Error -> {
                                                    googleNotice = res.message
                                                }
                                            }
                                            googleBusy = false
                                        }
                                    }
                                },
                                enabled = !googleBusy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_google_btn")
                            ) {
                                Text(
                                    pendingGoogle?.let { s.googleLinkedFormat.format(it.email) }
                                        ?: s.continueWithGoogle
                                )
                            }
                            Text(
                                text = s.googleIdentityOnlyNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            googleNotice?.let { notice ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = KanakSkyContainer,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                ) {
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KanakNavy,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        SectionCard {
                            Text(
                                text = if (isTa) "தொழில் வகை" else "Business Type",
                                style = MaterialTheme.typography.titleMedium,
                                color = KanakNavy
                            )
                            Spacer(Modifier.height(10.dp))
                            BusinessType.entries.forEach { bt ->
                                val selected = bt == businessType
                                val icon = when (bt) {
                                    BusinessType.TRAVELS -> Icons.Default.DirectionsBus
                                    BusinessType.MATERIALS -> Icons.Default.LocalShipping
                                    BusinessType.BOTH -> Icons.Default.CheckCircle
                                }
                                Surface(
                                    onClick = { businessType = bt },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) KanakSkyContainer else SurfaceWhite,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) KanakRoyalBlue else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .testTag("business_type_${bt.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = if (selected) KanakRoyalBlue else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = if (isTa) bt.labelTa else bt.labelEn,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = when (bt) {
                                                    BusinessType.TRAVELS -> "Tourist vans, buses, cars & trip bookings"
                                                    BusinessType.MATERIALS -> "Sand, M-Sand, blue metal, cement & supplier ledgers"
                                                    BusinessType.BOTH -> "Combined fleet trips and building material loads"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SectionCard {
                            Text(
                                text = if (isTa) "பயன்பாட்டு மொழி" else "App Language",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = {
                                            language = lang
                                            onLanguagePreview(lang)
                                        },
                                        label = { Text(lang.displayName) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }

                        errorMsg?.let {
                            Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                if (businessName.isBlank()) {
                                    errorMsg = "Please enter your business or brand name"
                                } else {
                                    errorMsg = null
                                    step = 1
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("onboarding_next_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = KanakOrange)
                        ) {
                            Text(if (isTa) "தொடரவும்" else "Continue")
                        }
                    }

                    1 -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isTa) "உரிமையாளர் PIN உருவாக்குக" else "Create Owner PIN",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isTa)
                                    "4 முதல் 6 இலக்க எண். இந்த சாதனத்தில் மட்டுமே பாதுகாப்பாக சேமிக்கப்படும்."
                                else
                                    "Choose a 4 to 6 digit PIN. Stored securely hashed only on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            PinKeypad(
                                pinLength = pin.length,
                                onDigit = {
                                    if (pin.length < 6) pin += it
                                    errorMsg = null
                                },
                                onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                                onSubmit = {
                                    if (PinSecurityManager.isValidPinFormat(pin)) {
                                        confirmPin = ""
                                        errorMsg = null
                                        step = 2
                                    } else {
                                        errorMsg = "PIN must be 4 to 6 digits"
                                    }
                                },
                                submitLabel = "Next"
                            )
                            errorMsg?.let {
                                Spacer(Modifier.height(10.dp))
                                Text(it, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    2 -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isTa) "PIN உறுதிப்படுத்தவும்" else "Confirm Owner PIN",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isTa) "மீண்டும் அதே PIN-ஐ உள்ளிடுக." else "Re-enter the same PIN to confirm.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            PinKeypad(
                                pinLength = confirmPin.length,
                                onDigit = {
                                    if (confirmPin.length < 6) confirmPin += it
                                    errorMsg = null
                                },
                                onBackspace = { if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1) },
                                onSubmit = {
                                    if (confirmPin != pin) {
                                        errorMsg = "PINs do not match. Try again."
                                        confirmPin = ""
                                    } else {
                                        errorMsg = null
                                        step = 3
                                    }
                                },
                                submitLabel = "OK"
                            )
                            errorMsg?.let {
                                Spacer(Modifier.height(10.dp))
                                Text(it, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    3 -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = KanakSkyContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_materials_ledger_1798608312123,
                                contentDescription = "Kanakify materials and ledger illustration",
                                contentScale = ContentScale.Crop,
                                placeholder = if (isPreview) painterResource(R.drawable.img_materials_ledger_1798608312123) else null,
                                error = painterResource(R.drawable.img_materials_ledger_1798608312123),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = if (isTa) "வாகனங்கள் & ஓட்டுநர்கள் (விருப்பத்தேர்வு)" else "Add Fleet & Drivers (Optional)",
                            style = MaterialTheme.typography.headlineSmall,
                            color = KanakNavy
                        )
                        Text(
                            text = if (isTa)
                                "இப்போது சேர்க்கலாம் அல்லது தவிர்த்துப் பிறகு சேர்க்கலாம். எந்த மாதிரி தரவும் தானாக சேர்க்கப்படாது."
                            else
                                "Add your own vehicles and drivers now, or skip and add them anytime from Home or Menu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Add Vehicle inline
                        SectionCard {
                            Text(if (isTa) "வாகனம் சேர்" else "Add Vehicle", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newVehReg,
                                onValueChange = { newVehReg = it.uppercase() },
                                label = { Text("Registration No. (e.g. TN 58 AB 1234)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) {
                                    DropdownPickerField(
                                        label = "Category",
                                        selectedLabel = if (isTa) newVehCat.labelTa else newVehCat.labelEn,
                                        options = VehicleCategory.entries,
                                        optionLabel = { if (isTa) it.labelTa else it.labelEn },
                                        onOptionSelected = { newVehCat = it }
                                    )
                                }
                                OutlinedTextField(
                                    value = newVehNick,
                                    onValueChange = { newVehNick = it },
                                    label = { Text("Nickname") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val reg = newVehReg.trim().uppercase()
                                    if (reg.isNotEmpty() && draftVehicles.none { it.regNumber == reg }) {
                                        draftVehicles.add(Vehicle(regNumber = reg, category = newVehCat.name, nickname = newVehNick.trim()))
                                        newVehReg = ""
                                        newVehNick = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add to list")
                            }
                            draftVehicles.forEachIndexed { idx, v ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(v.displayLabel, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { draftVehicles.removeAt(idx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove vehicle", tint = DangerRed)
                                    }
                                }
                            }
                        }

                        // Add Driver inline
                        SectionCard {
                            Text(if (isTa) "ஓட்டுநர் சேர்" else "Add Driver", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newDriverName,
                                onValueChange = { newDriverName = it },
                                label = { Text("Driver Name") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newDriverPhone,
                                onValueChange = { newDriverPhone = it },
                                label = { Text("Phone Number (India)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (newDriverName.isNotBlank()) {
                                        draftDrivers.add(Driver(name = newDriverName.trim(), phone = PhoneUtil.normalize(newDriverPhone)))
                                        newDriverName = ""
                                        newDriverPhone = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add to list")
                            }
                            draftDrivers.forEachIndexed { idx, d ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${d.name}${if (d.phone.isNotBlank()) " · ${d.phone}" else ""}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    IconButton(onClick = { draftDrivers.removeAt(idx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove driver", tint = DangerRed)
                                    }
                                }
                            }
                        }

                        errorMsg?.let { Text(it, color = DangerRed) }

                        Button(
                            onClick = {
                                if (!isSaving) {
                                    isSaving = true
                                    onComplete(
                                        businessName.trim(),
                                        businessType,
                                        ownerName.trim(),
                                        pin,
                                        language,
                                        draftVehicles.toList(),
                                        draftDrivers.toList()
                                    ) { res ->
                                        isSaving = false
                                        if (res is RepoResult.Error) errorMsg = res.message
                                    }
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("onboarding_finish_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = KanakOrange)
                        ) {
                            Text(
                                if (draftVehicles.isEmpty() && draftDrivers.isEmpty())
                                    (if (isTa) "தவிர்த்து தொடங்குக" else "Skip & Start Kanakify")
                                else
                                    (if (isTa) "சேமித்து தொடங்குக" else "Save & Open Kanakify")
                            )
                        }
                    }
                }
            }
        }
    }
}
