package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

data class GoogleIdentityProfile(
    val sub: String,
    val email: String,
    val displayName: String
)

sealed class GoogleSignInResult {
    data class Success(val profile: GoogleIdentityProfile) : GoogleSignInResult()
    data object Cancelled : GoogleSignInResult()
    data object NotConfigured : GoogleSignInResult()
    data class Error(val message: String) : GoogleSignInResult()
}

/**
 * Non-Firebase Android Credential Manager Google Sign-In readiness wrapper.
 * - Reads Web OAuth Client ID exclusively from BuildConfig.GOOGLE_WEB_CLIENT_ID (AI Studio Secrets / .env).
 * - Never hardcodes OAuth client IDs or secrets.
 * - Never fakes a signed-in user when GOOGLE_WEB_CLIENT_ID is empty.
 * - Client-side identity check only (no Firebase backend or cloud data sync).
 */
object GoogleIdentityManager {
    const val PACKAGE_NAME = "com.aistudio.vehicleledger.tnvlrx"
    const val DEBUG_SHA1 = "B9:45:EC:65:13:D9:62:90:BE:FE:B6:4E:1C:FA:6D:90:BB:0E:B5:FB"
    const val DEBUG_SHA256 = "02:A2:F2:47:97:50:0D:2A:3B:34:9A:1E:FD:AA:A1:E8:4B:F7:A8:C8:53:15:94:09:FE:29:C5:76:C3:55:6D:6B"

    val configuredWebClientId: String
        get() = try {
            BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        } catch (_: Throwable) {
            ""
        }

    val isConfigured: Boolean
        get() = configuredWebClientId.isNotBlank() &&
            !configuredWebClientId.equals("null", ignoreCase = true) &&
            !configuredWebClientId.startsWith("MY_")

    suspend fun signInWithGoogle(context: Context): GoogleSignInResult {
        if (!isConfigured) return GoogleSignInResult.NotConfigured
        val activity = context.findActivity()
            ?: return GoogleSignInResult.Error("Unable to open Google Sign-In from this screen context.")

        return try {
            val nonceBytes = ByteArray(16)
            SecureRandom().nextBytes(nonceBytes)
            val nonce = Base64.encodeToString(nonceBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

            val googleOption = GetSignInWithGoogleOption.Builder(configuredWebClientId)
                .setNonce(nonce)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val claims = decodeJwtClaims(googleCred.idToken)
                val sub = claims?.optString("sub").orEmpty().ifBlank { googleCred.id }
                val email = claims?.optString("email").orEmpty().ifBlank { googleCred.id }
                val name = claims?.optString("name").orEmpty().ifBlank { googleCred.displayName.orEmpty() }
                if (sub.isBlank()) {
                    GoogleSignInResult.Error("Google ID token did not contain an account identifier.")
                } else {
                    GoogleSignInResult.Success(
                        GoogleIdentityProfile(
                            sub = sub,
                            email = email,
                            displayName = name
                        )
                    )
                }
            } else {
                GoogleSignInResult.Error("Unexpected credential type returned by Google.")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInResult.Error("No Google account available on this device.")
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInResult.Error("Could not parse Google ID token: ${e.message ?: "invalid format"}")
        } catch (e: GetCredentialException) {
            GoogleSignInResult.Error(e.message ?: "Google Sign-In failed on this device.")
        } catch (t: Throwable) {
            GoogleSignInResult.Error(t.message ?: "Google Sign-In unavailable.")
        }
    }

    /**
     * Parses JWT payload claims solely to read sub/email/name for local single-owner display & matching.
     * Note: Full cryptographic signature verification requires a backend server (no Firebase/backend linked).
     */
    internal fun decodeJwtClaims(idToken: String): JSONObject? {
        return try {
            val parts = idToken.split(".")
            if (parts.size < 2) return null
            val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val json = String(payloadBytes, StandardCharsets.UTF_8)
            JSONObject(json)
        } catch (_: Throwable) {
            null
        }
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
