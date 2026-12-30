package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Copies picked receipt photos (via zero-permission Photo Picker or camera intent)
 * into app-private files/receipts/ storage.
 */
class ReceiptStorageHelper(private val context: Context) {

    private fun receiptsDir(): File {
        val dir = File(context.filesDir, "receipts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun copyUriToPrivateStorage(uri: Uri): String? {
        return try {
            val dest = File(receiptsDir(), "rcpt_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun createTempCameraCaptureUri(): Pair<Uri, String> {
        val file = File(receiptsDir(), "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file.absolutePath
    }

    private fun brandingDir(): File {
        val dir = File(context.filesDir, "branding")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun copyLogoToPrivateStorage(uri: Uri): String? {
        return try {
            val dest = File(brandingDir(), "company_logo_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteIfOwned(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            val canon = file.canonicalPath
            if (file.exists() && (
                canon.startsWith(receiptsDir().canonicalPath) ||
                    canon.startsWith(brandingDir().canonicalPath)
                )
            ) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
