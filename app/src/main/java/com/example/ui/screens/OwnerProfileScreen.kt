package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ReceiptStorageHelper
import com.example.data.RepoResult
import com.example.data.toBusinessType
import com.example.domain.BusinessType
import com.example.domain.PhoneUtil
import com.example.ui.LedgerUiState
import com.example.ui.components.DropdownPickerField
import com.example.ui.components.SectionCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.MintGreen
import com.example.ui.theme.SurfaceWhite
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerProfileScreen(
    state: LedgerUiState,
    receiptStorage: ReceiptStorageHelper,
    onSaveProfile: (
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        logoPath: String,
        phone: String,
        email: String,
        address: String,
        gstin: String,
        onDone: (RepoResult<Unit>) -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val s = LocalStrings.current
    val cur = state.settings
    var ownerName by remember(cur?.ownerName) { mutableStateOf(cur?.ownerName ?: "") }
    var businessName by remember(cur?.businessName) { mutableStateOf(cur?.businessName ?: "Kanakify") }
    var businessType by remember(cur?.businessType) { mutableStateOf(cur?.businessType?.toBusinessType() ?: BusinessType.BOTH) }
    var logoPath by remember(cur?.companyLogoPath) { mutableStateOf(cur?.companyLogoPath ?: "") }
    var phone by remember(cur?.contactPhone) { mutableStateOf(cur?.contactPhone ?: "") }
    var email by remember(cur?.contactEmail) { mutableStateOf(cur?.contactEmail ?: "") }
    var address by remember(cur?.businessAddress) { mutableStateOf(cur?.businessAddress ?: "") }
    var gstin by remember(cur?.gstin) { mutableStateOf(cur?.gstin ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = receiptStorage.copyLogoToPrivateStorage(uri)
            if (saved != null) logoPath = saved
            else err = "Could not load selected image"
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = KanakIcyBackground,
        topBar = {
            TopAppBar(
                title = { Text(s.ownerProfile) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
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
                .testTag("owner_profile_scroll"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = KanakRoyalBlue,
                            modifier = Modifier.size(92.dp)
                        ) {
                            if (logoPath.isNotEmpty() && File(logoPath).exists()) {
                                AsyncImage(
                                    model = File(logoPath),
                                    contentDescription = "Company Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.AccountCircle,
                                        contentDescription = "Default avatar",
                                        tint = SurfaceWhite,
                                        modifier = Modifier.size(58.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Pick Logo / Photo")
                            }
                            if (logoPath.isNotEmpty()) {
                                TextButton(onClick = { logoPath = "" }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Remove", color = DangerRed)
                                }
                            }
                        }
                        Text(
                            "Stored privately on this device only.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val linkedEmail = cur?.linkedGoogleEmail.orEmpty()
                        if (cur?.linkedGoogleSub?.isNotBlank() == true && linkedEmail.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = s.googleLinkedFormat.format(linkedEmail),
                                style = MaterialTheme.typography.labelMedium,
                                color = MintGreen
                            )
                        }
                    }
                }
            }

            item {
                SectionCard {
                    Text("Owner & Brand Identity", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Owner Name (shown on dashboard greeting)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_owner_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it; err = null },
                        label = { Text("Business / Company Name *") },
                        leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_business_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    DropdownPickerField(
                        label = "Business Type",
                        selectedLabel = businessType.labelEn,
                        options = BusinessType.entries,
                        optionLabel = { it.labelEn },
                        onOptionSelected = { businessType = it }
                    )
                }
            }

            item {
                SectionCard {
                    Text("Contact & Tax Details (Optional)", style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Business Phone (India)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Business Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Business Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase() },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            err?.let {
                item { Text(it, color = DangerRed, style = MaterialTheme.typography.bodySmall) }
            }

            item {
                Button(
                    onClick = {
                        if (businessName.isBlank()) {
                            err = "Business / company name is required"
                            return@Button
                        }
                        if (!PhoneUtil.isValidIndianPhone(phone)) {
                            err = "Enter a valid 10-digit Indian phone number (or leave blank)"
                            return@Button
                        }
                        onSaveProfile(
                            ownerName,
                            businessName,
                            businessType,
                            logoPath,
                            PhoneUtil.normalize(phone),
                            email,
                            address,
                            gstin
                        ) { res ->
                            if (res is RepoResult.Success) onBack()
                            else if (res is RepoResult.Error) err = res.message
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KanakOrange),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("profile_save_btn")
                ) {
                    Text(s.saveProfile)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
