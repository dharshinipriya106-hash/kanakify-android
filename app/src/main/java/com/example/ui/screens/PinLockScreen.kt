package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.auth.GoogleIdentityManager
import com.example.auth.GoogleSignInResult
import com.example.ui.components.KanakifyWordmark
import com.example.ui.components.PinKeypad
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import kotlinx.coroutines.launch

@Composable
fun PinLockScreen(
    businessName: String,
    linkedGoogleSub: String = "",
    linkedGoogleEmail: String = "",
    onAttemptUnlock: (String, (Boolean) -> Unit) -> Unit,
    onUnlockViaMatchedGoogle: (String) -> Unit = {}
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(KanakIcyBackground)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .testTag("pin_lock_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
        KanakifyWordmark(logoSize = 56.dp, showTagline = true)
        if (businessName.isNotBlank() && !businessName.equals("Kanakify", ignoreCase = true)) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = businessName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = KanakRoyalBlue,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "App locked",
            tint = KanakNavy.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = s.enterPin,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))

        PinKeypad(
            pinLength = pin.length,
            onDigit = {
                if (!checking && pin.length < 6) {
                    pin += it
                    errorMsg = null
                }
            },
            onBackspace = {
                if (!checking && pin.isNotEmpty()) pin = pin.dropLast(1)
            },
            onSubmit = {
                if (!checking && pin.length in 4..6) {
                    checking = true
                    onAttemptUnlock(pin) { ok ->
                        checking = false
                        if (!ok) {
                            errorMsg = s.wrongPin
                            pin = ""
                        }
                    }
                }
            },
            submitLabel = "Go",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                color = DangerRed,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                textAlign = TextAlign.Center
            )
        } else {
            Spacer(Modifier.height(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                if (checking) return@OutlinedButton
                errorMsg = null
                infoMsg = null
                checking = true
                scope.launch {
                    when (val res = GoogleIdentityManager.signInWithGoogle(context)) {
                        is GoogleSignInResult.Success -> {
                            when {
                                linkedGoogleSub.isBlank() -> {
                                    infoMsg = s.googlePinRequiredToLink
                                }
                                linkedGoogleSub == res.profile.sub -> {
                                    onUnlockViaMatchedGoogle(res.profile.sub)
                                }
                                else -> {
                                    errorMsg = s.googleWrongAccountError.format(
                                        linkedGoogleEmail.ifBlank { "owner" }
                                    )
                                }
                            }
                        }
                        GoogleSignInResult.NotConfigured -> {
                            infoMsg = s.googleConfigRequiredTitle + ": " + s.googleConfigRequiredBody
                        }
                        GoogleSignInResult.Cancelled -> {}
                        is GoogleSignInResult.Error -> {
                            errorMsg = res.message
                        }
                    }
                    checking = false
                }
            },
            enabled = !checking,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("lock_google_btn")
        ) {
            Text(s.continueWithGoogle)
        }
        infoMsg?.let { note ->
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = KanakSkyContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = KanakNavy,
                    modifier = Modifier.padding(10.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
    }
}
