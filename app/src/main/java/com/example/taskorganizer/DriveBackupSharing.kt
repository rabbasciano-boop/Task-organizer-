package com.example.taskorganizer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

private const val DRIVE_PACKAGE = "com.google.android.apps.docs"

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
    val file = File.createTempFile("task-organizer-backup-", ".tob", directory)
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
