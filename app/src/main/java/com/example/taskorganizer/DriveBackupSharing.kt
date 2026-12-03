package com.example.taskorganizer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val DRIVE_PACKAGE = "com.google.android.apps.docs"
private const val TEMP_BACKUP_RETENTION_MS = 7L * 24 * 60 * 60 * 1000

internal fun cleanDriveBackupCopies(directory: File, now: Long = System.currentTimeMillis(), all: Boolean = false) {
    if (!directory.exists()) return
    val files = checkNotNull(directory.listFiles()) { "Cannot list temporary backup directory" }
    files.filter { it.isFile && (all || (it.lastModified() > 0 && now - it.lastModified() >= TEMP_BACKUP_RETENTION_MS)) }
        .forEach { check(it.delete() || !it.exists()) { "Cannot delete temporary backup" } }
}

private fun newDriveBackupFile(directory: File): File {
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
    for (number in 0..999) {
        val suffix = if (number == 0) "" else "-$number"
        val file = File(directory, "task-organizer-backup-$stamp$suffix.tob")
        if (file.createNewFile()) return file
    }
    error("Cannot create a unique temporary backup")
}

internal fun driveBackupIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "application/octet-stream"
    setPackage(DRIVE_PACKAGE)
    putExtra(Intent.EXTRA_STREAM, uri)
    clipData = ClipData.newRawUri("encrypted backup", uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

internal fun driveCanReceiveBackup(context: Context): Boolean =
    driveBackupIntent(Uri.parse("content://${context.packageName}.backupshare/encrypted_backup/test.tob"))
        .resolveActivity(context.packageManager) != null

/** Prepare only an encrypted copy and verify it before temporarily sharing it. */
internal fun prepareDriveBackup(context: Context, store: EncryptedTaskStore, password: CharArray): Uri {
    val directory = File(context.cacheDir, "backup-share")
    check(directory.isDirectory || directory.mkdirs())
    runCatching { cleanDriveBackupCopies(directory) }
    val file = newDriveBackupFile(directory)
    try {
        val encrypted = store.exportPasswordProtectedBackup(password)
        file.outputStream().use { it.write(encrypted) }
        file.inputStream().use { input ->
            verifySavedBackup(input, encrypted) { store.decodePasswordProtectedBackup(it, password) }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.backupshare", file)
    } catch (error: Exception) {
        file.delete()
        throw error
    }
}
