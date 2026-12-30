package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.LedgerUiState
import com.example.ui.components.SectionCard
import com.example.ui.i18n.LocalStrings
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
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOrange
import com.example.ui.theme.SurfaceWhite

enum class MoreDestination {
    ALL_MODULES,
    OWNER_PROFILE,
    CALENDAR,
    VEHICLES,
    DRIVERS,
    CUSTOMERS,
    SUPPLIERS,
    EXPENSES,
    DOCUMENTS,
    REPORTS,
    SETTINGS_BACKUP
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: LedgerUiState,
    onNavigate: (MoreDestination) -> Unit,
    onLockApp: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler { onBack() }
    val s = LocalStrings.current
    val dueCount = state.dueDocuments(30).size

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = KanakIcyBackground,
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text(s.allModules, color = KanakNavy) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = KanakNavy)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite)
                )
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    state.settings?.businessName?.ifBlank { "Kanakify" } ?: "Kanakify",
                    style = MaterialTheme.typography.titleLarge,
                    color = KanakNavy
                )
                Text(
                    s.brandTagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = KanakOrange
                )
                Spacer(Modifier.height(4.dp))
            }

            item { Text("Account & Schedule", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                MoreMenuRow(
                    icon = Icons.Default.AccountCircle,
                    title = s.ownerProfile,
                    subtitle = state.settings?.ownerName?.takeIf { it.isNotBlank() } ?: "Owner name, logo, GSTIN, contact details",
                    tint = KanakRoyalBlue,
                    bg = KanakSkyContainer,
                    onClick = { onNavigate(MoreDestination.OWNER_PROFILE) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.CalendarMonth,
                    title = s.navCalendar,
                    subtitle = "Monthly & weekly trip schedule with overlap alerts",
                    tint = KanakOrange,
                    bg = KanakPeachContainer,
                    onClick = { onNavigate(MoreDestination.CALENDAR) }
                )
            }

            item { Spacer(Modifier.height(4.dp)); Text("Finance & Compliance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Assessment,
                    title = s.reports,
                    subtitle = "Operating profit vs cash flow, trip sheet & Excel (.xlsx)",
                    tint = LavenderPurple,
                    bg = LavenderContainer,
                    onClick = { onNavigate(MoreDestination.REPORTS) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.ReceiptLong,
                    title = s.expenses,
                    subtitle = "${state.expenses.size} entries · fuel, bata, repair, bills",
                    tint = RoseOrange,
                    bg = RoseContainer,
                    onClick = { onNavigate(MoreDestination.EXPENSES) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Description,
                    title = s.documents,
                    subtitle = if (dueCount > 0) "$dueCount due within 30 days / expired" else "${state.documents.size} certificates tracked",
                    tint = if (dueCount > 0) KanakOrange else MintGreen,
                    bg = if (dueCount > 0) KanakPeachContainer else MintContainer,
                    onClick = { onNavigate(MoreDestination.DOCUMENTS) }
                )
            }

            item { Spacer(Modifier.height(4.dp)); Text("Masters", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                MoreMenuRow(
                    icon = Icons.Default.DirectionsBus,
                    title = s.vehicles,
                    subtitle = "${state.activeVehicles.size} active vehicles & service history",
                    tint = KanakRoyalBlue,
                    bg = KanakSkyContainer,
                    onClick = { onNavigate(MoreDestination.VEHICLES) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Person,
                    title = s.drivers,
                    subtitle = "${state.activeDrivers.size} active drivers",
                    tint = LavenderPurple,
                    bg = LavenderContainer,
                    onClick = { onNavigate(MoreDestination.DRIVERS) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Groups,
                    title = s.customers,
                    subtitle = "${state.activeCustomers.size} active customers & contractors",
                    tint = MintGreen,
                    bg = MintContainer,
                    onClick = { onNavigate(MoreDestination.CUSTOMERS) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Store,
                    title = s.suppliers,
                    subtitle = "${state.activeSuppliers.size} quarries & material suppliers",
                    tint = KanakOrange,
                    bg = KanakPeachContainer,
                    onClick = { onNavigate(MoreDestination.SUPPLIERS) }
                )
            }

            item { Spacer(Modifier.height(4.dp)); Text("App & Security", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Settings,
                    title = "${s.settings} & ${s.backupRestore}",
                    subtitle = "Language, INR, reminders, PIN, Excel (.xlsx) & JSON backup",
                    tint = KanakRoyalBlue,
                    bg = KanakSkyContainer,
                    onClick = { onNavigate(MoreDestination.SETTINGS_BACKUP) }
                )
            }
            item {
                MoreMenuRow(
                    icon = Icons.Default.Lock,
                    title = s.lockApp,
                    subtitle = "Require owner PIN to reopen",
                    tint = KanakNavy,
                    bg = MaterialTheme.colorScheme.surfaceVariant,
                    onClick = onLockApp
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit
) {
    SectionCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = KanakNavy)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
