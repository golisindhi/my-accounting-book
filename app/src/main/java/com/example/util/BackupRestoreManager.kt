package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.AccountingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val filesIncluded: Int,
    val timestamp: Long
)

object BackupRestoreManager {
    private const val DB_ENTRY_PATH = "database/${AccountingDatabase.DATABASE_NAME}"
    private const val ATTACHMENTS_PREFIX = "attachments/"
    private const val SQLITE_HEADER = "SQLite format 3\u0000"

    suspend fun createBackupZip(context: Context, destinationUri: Uri): Result<BackupResult> = withContext(Dispatchers.IO) {
        try {
            // Ensure Room flushes and closes cleanly before reading the SQLite database file
            AccountingDatabase.closeAndReset()

            val dbFile = context.getDatabasePath(AccountingDatabase.DATABASE_NAME)
            if (!dbFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Database file not found."))
            }

            var fileCount = 0
            val now = System.currentTimeMillis()
            context.contentResolver.openOutputStream(destinationUri)?.use { outStream ->
                ZipOutputStream(outStream).use { zos ->
                    // 1. Add SQLite DB file
                    addFileToZip(zos, dbFile, DB_ENTRY_PATH)
                    fileCount++

                    // 2. Add all bill and payment proof images
                    val attachmentsRoot = ImageStorageManager.getAttachmentsRoot(context)
                    if (attachmentsRoot.exists()) {
                        attachmentsRoot.walkTopDown()
                            .filter { it.isFile }
                            .forEach { file ->
                                val relPath = file.relativeTo(attachmentsRoot).path.replace("\\", "/")
                                addFileToZip(zos, file, "$ATTACHMENTS_PREFIX$relPath")
                                fileCount++
                            }
                    }

                    // 3. Add manifest metadata
                    val manifest = """{"app":"My Accounting Book","version":1,"timestamp":$now,"files":$fileCount}"""
                    zos.putNextEntry(ZipEntry("manifest.json"))
                    zos.write(manifest.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open backup destination."))

            // Re-open DB singleton
            AccountingDatabase.getInstance(context)
            Result.success(BackupResult(filesIncluded = fileCount, timestamp = now))
        } catch (e: Exception) {
            AccountingDatabase.getInstance(context)
            Result.failure(e)
        }
    }

    suspend fun restoreBackupZip(context: Context, sourceUri: Uri): Result<BackupResult> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "restore_stage_${System.currentTimeMillis()}")
        try {
            tempDir.mkdirs()
            val tempCanonical = tempDir.canonicalPath + File.separator
            var restoredFiles = 0

            context.contentResolver.openInputStream(sourceUri)?.use { inStream ->
                ZipInputStream(inStream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val outFile = File(tempDir, entry.name)
                            // Guard against Zip Slip path traversal
                            val outCanonical = outFile.canonicalPath
                            if (!outCanonical.startsWith(tempCanonical)) {
                                throw SecurityException("Invalid backup archive path.")
                            }
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos)
                            }
                            restoredFiles++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open backup file."))

            val stagedDb = File(tempDir, DB_ENTRY_PATH)
            if (!stagedDb.exists() || !isValidSqliteFile(stagedDb)) {
                return@withContext Result.failure(IllegalArgumentException("Backup archive does not contain a valid accounting database."))
            }

            // Close active DB before replacing
            AccountingDatabase.closeAndReset()

            val targetDb = context.getDatabasePath(AccountingDatabase.DATABASE_NAME)
            targetDb.parentFile?.mkdirs()
            // Remove any leftover journal/wal/shm files
            File("${targetDb.path}-journal").delete()
            File("${targetDb.path}-wal").delete()
            File("${targetDb.path}-shm").delete()

            stagedDb.copyTo(targetDb, overwrite = true)

            // Restore attachments safely into app-private attachments directory
            val stagedAttachments = File(tempDir, "attachments")
            val targetAttachments = ImageStorageManager.getAttachmentsRoot(context)
            val targetAttachCanonical = targetAttachments.canonicalPath + File.separator
            if (stagedAttachments.exists()) {
                stagedAttachments.walkTopDown()
                    .filter { it.isFile }
                    .forEach { file ->
                        val relPath = file.relativeTo(stagedAttachments).path
                        val dest = File(targetAttachments, relPath)
                        if (dest.canonicalPath.startsWith(targetAttachCanonical)) {
                            dest.parentFile?.mkdirs()
                            file.copyTo(dest, overwrite = true)
                        }
                    }
            }

            // Re-open Room DB
            AccountingDatabase.getInstance(context)
            Result.success(BackupResult(filesIncluded = restoredFiles, timestamp = System.currentTimeMillis()))
        } catch (e: Exception) {
            AccountingDatabase.getInstance(context)
            Result.failure(e)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis ->
            fis.copyTo(zos)
        }
        zos.closeEntry()
    }

    private fun isValidSqliteFile(file: File): Boolean {
        if (file.length() < 16) return false
        val header = ByteArray(16)
        FileInputStream(file).use { fis ->
            if (fis.read(header) != 16) return false
        }
        return String(header, Charsets.US_ASCII) == SQLITE_HEADER
    }
}
