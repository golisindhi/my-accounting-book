package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageManager {
    private const val ATTACHMENTS_DIR = "attachments"
    private const val BILLS_SUBDIR = "bills"
    private const val PAYMENTS_SUBDIR = "payments"

    fun getAttachmentsRoot(context: Context): File {
        val dir = File(context.filesDir, ATTACHMENTS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getBillsDir(context: Context): File {
        val dir = File(getAttachmentsRoot(context), BILLS_SUBDIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getPaymentsDir(context: Context): File {
        val dir = File(getAttachmentsRoot(context), PAYMENTS_SUBDIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun createBillPhotoFile(context: Context): File {
        val name = "bill_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        return File(getBillsDir(context), name)
    }

    fun copyUriToInternalStorage(context: Context, uri: Uri, isBill: Boolean): String? {
        return try {
            val targetDir = if (isBill) getBillsDir(context) else getPaymentsDir(context)
            val prefix = if (isBill) "bill" else "proof"
            val file = File(targetDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun isPathInsideAppStorage(context: Context, filePath: String): Boolean {
        return try {
            val rootCanonical = getAttachmentsRoot(context).canonicalPath + File.separator
            val fileCanonical = File(filePath).canonicalPath
            fileCanonical.startsWith(rootCanonical)
        } catch (_: Exception) {
            false
        }
    }
}
