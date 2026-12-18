package com.example.taskorganizer

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.DocumentsContract
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CancellationException

internal data class AutomaticBackupStatus(
    val folder: Uri?,
    val lastVerifiedAt: Long,
    val lastResult: AutomaticBackupResult?
)

internal enum class AutomaticBackupResult { VERIFIED, EMPTY, FAILED, SKIPPED }

internal object AutomaticBackup {
    const val PERIOD_MILLIS = 7L * 24L * 60L * 60L * 1_000L
    private const val FOLDER = ".folder"
    private const val PASSWORD = ".password"
    private const val VERIFIED_AT = ".verifiedAt"
    private const val RESULT = ".result"
    private const val URI_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val fileTimestamp = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss", Locale.ROOT)

    // The original app can opt in for on-device testing while Pro billing is being prepared.
    fun hasAccess(context: Context): Boolean =
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 ||
            (BuildConfig.AUTOMATIC_BACKUP_PREVIEW && context.packageName == "com.example.taskorganizer")

    fun settings(context: Context): SharedPreferences =
        context.getSharedPreferences("task_organizer_automatic_backup", Context.MODE_PRIVATE)

    fun status(context: Context, profile: String): AutomaticBackupStatus {
        val prefs = settings(context)
        return AutomaticBackupStatus(
            folder = prefs.getString(profile + FOLDER, null)?.let(Uri::parse),
            lastVerifiedAt = prefs.getLong(profile + VERIFIED_AT, 0),
            lastResult = prefs.getString(profile + RESULT, null)?.let(AutomaticBackupResult::valueOf)
        )
    }

    fun isLocalFolder(uri: Uri): Boolean =
        uri.authority == "com.android.externalstorage.documents" && DocumentsContract.isTreeUri(uri)

    fun folderName(uri: Uri): String =
        DocumentsContract.getTreeDocumentId(uri).substringAfter(':').trimEnd('/').substringAfterLast('/')

    @Synchronized
    fun configure(context: Context, profile: String, folder: Uri, password: CharArray): Boolean {
        require(hasAccess(context) && mayAccess(profile))
        require(isLocalFolder(folder) && folderName(folder).isNotBlank())
        require(password.size >= MIN_NEW_BACKUP_PASSWORD_LENGTH)
        val previous = status(context, profile).folder
        val resolver = context.contentResolver
        resolver.takePersistableUriPermission(folder, URI_FLAGS)
        try {
            val sealed = AutomaticBackupPassword.seal(profile, password)
            check(mayAccess(profile))
            if (!AutomaticBackupJob.sync(context, profile, configuring = true)) {
                releaseUnusedFolder(context, folder)
                return false
            }
            check(
                settings(context).edit().putString(profile + FOLDER, folder.toString())
                    .putString(profile + PASSWORD, sealed)
                    .remove(profile + RESULT)
                    .remove(profile + VERIFIED_AT)
                    .commit()
            )
        } catch (error: Exception) {
            releaseUnusedFolder(context, folder)
            throw error
        }
        if (previous != null && previous != folder) releaseUnusedFolder(context, previous)
        return true
    }

    @Synchronized
    fun disable(context: Context, profile: String) {
        val folder = status(context, profile).folder ?: return
        check(
            settings(context).edit().remove(profile + FOLDER).remove(profile + PASSWORD)
                .remove(profile + VERIFIED_AT).remove(profile + RESULT).commit()
        )
        AutomaticBackupJob.cancel(context, profile)
        releaseUnusedFolder(context, folder)
        runCatching { AutomaticBackupPassword.remove(profile) }
    }

    @Synchronized
    fun copy(
        context: Context,
        profile: String,
        fromSchedule: Boolean = false,
        ensureRunning: () -> Unit = {}
    ): AutomaticBackupResult {
        if (!hasAccess(context) || !mayAccess(profile)) return AutomaticBackupResult.SKIPPED
        val status = status(context, profile)
        val folder = status.folder ?: return AutomaticBackupResult.SKIPPED
        val sinceLastCopy = System.currentTimeMillis() - status.lastVerifiedAt
        if (fromSchedule && sinceLastCopy in 0L until 60L * 60L * 1_000L) return AutomaticBackupResult.SKIPPED
        fun checkActive() {
            ensureRunning()
            if (!mayAccess(profile)) throw CancellationException()
        }
        val prefs = settings(context)
        val result = try {
            checkActive()
            val sealed = checkNotNull(prefs.getString(profile + PASSWORD, null))
            val password = AutomaticBackupPassword.open(profile, sealed)
            try {
                val store = EncryptedTaskStore(context, profileId = profile)
                val data = store.exportAutomaticBackup(password)
                if (data == null) {
                    AutomaticBackupResult.EMPTY
                } else {
                    checkActive()
                    val ownerKey = profile + ".backupOwner"
                    val owner = prefs.getString(ownerKey, null) ?: UUID.randomUUID().toString().also {
                        check(prefs.edit().putString(ownerKey, it).commit())
                    }
                    saveVerified(context, folder, owner, data, ::checkActive) { store.decodePasswordProtectedBackup(it, password) }
                    val now = System.currentTimeMillis()
                    prefs.edit().putLong(profile + VERIFIED_AT, now).apply()
                    if (mayAccess(profile)) runCatching { BackupReminder.markBackup(context, profile, now, BackupCopySource.AUTOMATIC) }
                    AutomaticBackupResult.VERIFIED
                }
            } finally {
                password.fill('\u0000')
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            AutomaticBackupResult.FAILED
        }
        prefs.edit().putString(profile + RESULT, result.name).apply()
        return result
    }

    private fun saveVerified(
        context: Context,
        folder: Uri,
        owner: String,
        data: ByteArray,
        checkActive: () -> Unit,
        decode: (ByteArray) -> Unit
    ) {
        require(data.size <= MAX_BACKUP_FILE_BYTES)
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val name = "TaskOrganizer-auto-$owner-${LocalDateTime.now().format(fileTimestamp)}-${UUID.randomUUID()}"
        val temporary = checkNotNull(DocumentsContract.createDocument(resolver, parent, "application/octet-stream", "$name.partial"))
        var document = temporary
        try {
            checkActive()
            checkNotNull(resolver.openOutputStream(document, "w")).use { it.write(data) }
            checkNotNull(resolver.openInputStream(document)).use { verifySavedBackup(it, data, decode) }
            checkActive()
            document = checkNotNull(DocumentsContract.renameDocument(resolver, document, "$name.tob"))
            checkActive()
        } catch (error: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, document) }
            throw error
        }
        runCatching { pruneAutomaticCopies(resolver, folder, owner, "$name.tob", checkActive) }
    }

    private fun mayAccess(profile: String): Boolean =
        LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())

    private fun releaseUnusedFolder(context: Context, uri: Uri) {
        if (settings(context).all.any { (key, value) -> key.endsWith(FOLDER) && value == uri.toString() }) return
        runCatching { context.contentResolver.releasePersistableUriPermission(uri, URI_FLAGS) }
    }
}
