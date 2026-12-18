package com.example.taskorganizer

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class Subtask(val id: String = UUID.randomUUID().toString(), val title: String, val done: Boolean = false)

data class OrganizerTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: String,
    val time: String? = null,
    val endTime: String? = null,
    val category: String = "Personale",
    val categoryIcon: String? = null,
    val priority: String = "Media",
    val note: String = "",
    val completed: Boolean = false,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 15,
    val reminderRepeatMinutes: Int = 0,
    val alarmEnabled: Boolean = false,
    val cardColor: String = "default",
    val examStatus: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
    val recurrence: String = "none",
    val seriesId: String? = null,
    val recurrenceAnchorDate: String? = null,
    val subtasks: List<Subtask> = emptyList(),
    val reminderDeferredTime: String? = null
)

data class OrganizerListItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val listType: String = "todo",
    val amountCents: Long? = null,
    val completed: Boolean = false,
    /** todo, shopping, doing or done. Existing entries derive a safe default when read. */
    val kanbanStage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val groupId: String = "",
    val aisle: String = "",
    val quantity: Int = 1
)

data class OrganizerListGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val icon: String = "📋",
    val template: String = "",
    val sections: List<String> = emptyList(),
    val assignments: Map<String, String> = emptyMap()
)

/** A worked time interval. Dates and hours use the same ISO/24-hour format as activities. */
data class WorkLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val startTime: String,
    val endTime: String,
    val breakMinutes: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val autoStopped: Boolean = false
)

data class WorkTimerAutoStop(
    val deadlineAt: Long,
    val breakMinutes: Int = 0,
    val notes: String = "",
    val startedElapsedRealtime: Long? = null,
    val bootCount: Int? = null
)

data class WorkShiftPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val startTime: String,
    val endTime: String,
    val breakMinutes: Int = 0
)

data class WorkLogSettings(
    /** Stored as cents so money is never rounded by a floating-point calculation. */
    val hourlyRateCents: Long = 0L,
    val presets: List<WorkShiftPreset> = listOf(
        WorkShiftPreset(name = "Mattina", startTime = "09:00", endTime = "13:00"),
        WorkShiftPreset(name = "Pomeriggio", startTime = "14:00", endTime = "18:00"),
        WorkShiftPreset(name = "Giornata intera", startTime = "09:00", endTime = "18:00", breakMinutes = 60)
    )
)

private fun initialWorkLogSettings(context: Context): WorkLogSettings =
    WorkLogSettings().let { defaults ->
        val labels = listOf(R.string.shift_default_morning, R.string.shift_default_afternoon, R.string.shift_default_full_day)
        defaults.copy(presets = defaults.presets.zip(labels) { preset, label -> preset.copy(name = context.getString(label)) })
    }

/** A damaged imported entry must never make the whole encrypted archive unreadable. */
internal fun validWorkLogEntry(date: String, startTime: String, endTime: String): Boolean =
    runCatching { LocalDate.parse(date) }.isSuccess &&
        normalizeTime(startTime) != null && normalizeTime(endTime) != null

data class TaskArchive(
    val tasks: List<OrganizerTask> = emptyList(),
    val customCategories: List<String> = emptyList(),
    val customCategoryIcons: Map<String, String> = emptyMap(),
    val deletedTasks: List<OrganizerTask> = emptyList(),
    val listItems: List<OrganizerListItem> = emptyList(),
    val workLogEntries: List<WorkLogEntry> = emptyList(),
    val workLogSettings: WorkLogSettings = WorkLogSettings(),
    /** A running timer is persisted so elapsed time is correct after leaving or reopening the app. */
    val activeWorkTimerStartedAt: Long? = null,
    val activeWorkTimerAutoStop: WorkTimerAutoStop? = null,
    val listGroups: List<OrganizerListGroup> = emptyList(),
    val workAbsences: List<WorkAbsence> = emptyList()
)

/** Keeps the newest item for each id so a malformed imported archive cannot break lazy lists. */
internal fun normalizeArchiveIds(archive: TaskArchive): TaskArchive {
    fun newestTasks(items: List<OrganizerTask>): List<OrganizerTask> = items
        .groupBy { it.id }
        .values
        .map { duplicates -> duplicates.maxWithOrNull(compareBy<OrganizerTask> { it.createdAt }.thenBy { it.deletedAt })!! }

    val activeTasks = newestTasks(archive.tasks)
    val deletedTasks = newestTasks(archive.deletedTasks)
        .filterNot { deleted -> activeTasks.any { active -> active.id == deleted.id } }
    val listItems = archive.listItems
        .groupBy { it.id }
        .values
        .map { duplicates -> duplicates.maxByOrNull { it.createdAt }!! }
    val workLogEntries = archive.workLogEntries
        .groupBy { it.id }
        .values
        .map { duplicates -> duplicates.maxByOrNull { it.createdAt }!! }
    return archive.copy(
        tasks = activeTasks, deletedTasks = deletedTasks, listItems = listItems, workLogEntries = workLogEntries,
        workAbsences = archive.workAbsences.distinctBy { it.id }
    )
}

/** The UI must distinguish a new empty archive from an existing archive that cannot be read. */
sealed interface TaskArchiveLoadResult {
    data class Loaded(val archive: TaskArchive) : TaskArchiveLoadResult
    data class Unreadable(val error: Exception) : TaskArchiveLoadResult
}

/** [refreshFailed]: the archive was replaced, but reminders or widgets could not be refreshed afterwards. */
data class ArchiveRestoreOutcome(val safetyCopyCreated: Boolean, val refreshFailed: Boolean = false)

/**
 * A restore is only the archive write: once that has succeeded the previous data are already
 * replaced, so a failure in the steps that follow is reported apart instead of as "nothing changed".
 */
internal fun restoreArchive(write: () -> ArchiveRestoreOutcome, refresh: () -> Unit): Result<ArchiveRestoreOutcome> =
    runCatching { write() }.map { it.copy(refreshFailed = runCatching { refresh() }.isFailure) }

internal data class ArchiveSnapshot(val archive: TaskArchive, val revision: Long, val identity: String)

/** Stores the organizer only in the app-private folder, encrypted with an Android Keystore key. */
class EncryptedTaskStore(context: Context, keyAlias: String = KEY_ALIAS, profileId: String? = null) {
    private val appContext = context.applicationContext
    private val keyAlias = if (profileId == null) keyAlias else "$keyAlias.$profileId"
    private val storageDir = if (profileId == null) appContext.filesDir else {
        require(profileId.matches(Regex("[a-z0-9_]{1,80}"))) { appContext.getString(R.string.store_invalid_profile) }
        File(File(appContext.filesDir, "organizer-profiles"), profileId).apply {
            check(isDirectory || mkdirs()) { appContext.getString(R.string.store_profile_open_failed) }
        }
    }
    private val dataFile = File(storageDir, "task-organizer.enc")
    private val atomicFile = AtomicFile(dataFile)
    private val restoreSafetyFile = File(storageDir, "task-organizer-before-restore.enc")

    fun hasArchive(): Boolean = synchronized(archiveLock) {
        dataFile.exists() || File(dataFile.path + ".bak").exists() || File(dataFile.path + ".new").exists()
    }

    /** Copy without overwriting existing data; keep the original until explicitly removed. */
    internal fun copyIntoEmptyProfile(target: EncryptedTaskStore) = synchronized(archiveLock) {
        check(hasArchive()) { appContext.getString(R.string.store_no_legacy_archive) }
        val source = loadUnlocked()
        if (target.hasArchive()) {
            check(target.loadUnlocked() == source) { appContext.getString(R.string.store_target_not_empty) }
        } else {
            target.saveUnlocked(source)
        }
        check(target.loadUnlocked() == source) { appContext.getString(R.string.store_verify_copy_failed) }
    }

    fun load(): TaskArchive = synchronized(archiveLock) { loadUnlocked() }

    fun loadSafely(): TaskArchiveLoadResult = try {
        TaskArchiveLoadResult.Loaded(loadAndPruneExpiredTrash())
    } catch (error: Exception) {
        TaskArchiveLoadResult.Unreadable(error)
    }

    /**
     * Applies a small change to the latest archive while holding the same lock used by the widget.
     * This avoids writing an old in-memory copy over a change made from a widget.
     */
    fun update(transform: (TaskArchive) -> TaskArchive): TaskArchive = updateWithSnapshot(transform).archive

    internal fun updateWithSnapshot(transform: (TaskArchive) -> TaskArchive): ArchiveSnapshot = synchronized(archiveLock) {
        val updated = transform(loadUnlocked())
        saveUnlocked(updated)
        ArchiveSnapshot(updated, archiveRevision, dataFile.absolutePath + "|" + keyAlias)
    }

    /** A stale snapshot is reloaded while holding the same lock used by every archive writer. */
    internal fun <T> withSnapshotOrReload(snapshot: ArchiveSnapshot?, action: (TaskArchive) -> T): T = synchronized(archiveLock) {
        val archive = if (snapshot != null && snapshot.identity == dataFile.absolutePath + "|" + keyAlias && snapshot.revision == archiveRevision) snapshot.archive else loadUnlocked()
        action(archive)
    }

    /** Applies a conditional change without rewriting or recreating an archive for a stale action. */
    internal fun updateIf(transform: (TaskArchive) -> TaskArchive?): TaskArchive? = synchronized(archiveLock) {
        if (!hasArchive()) return@synchronized null
        val updated = transform(loadUnlocked()) ?: return@synchronized null
        saveUnlocked(updated)
        updated
    }

    /**
     * Creates a portable encrypted copy of organizer data. The export never contains the
     * password, local Keystore key, PIN, profile or sign-in state.
     */
    fun exportPasswordProtectedBackup(password: CharArray): ByteArray = synchronized(archiveLock) {
        require(password.size >= MIN_NEW_BACKUP_PASSWORD_LENGTH) { appContext.getString(R.string.store_backup_new_password_short) }
        encodePasswordProtectedBackup(loadUnlocked(), password)
    }

    internal fun exportAutomaticBackup(password: CharArray): ByteArray? = synchronized(archiveLock) {
        require(password.size >= MIN_NEW_BACKUP_PASSWORD_LENGTH) { appContext.getString(R.string.store_backup_new_password_short) }
        val archive = loadUnlocked()
        if (hasDataToBackUp(archive)) encodePasswordProtectedBackup(archive, password) else null
    }

    private fun encodePasswordProtectedBackup(archive: TaskArchive, password: CharArray): ByteArray {
        val salt = ByteArray(BACKUP_SALT_SIZE).also(SecureRandom()::nextBytes)
        val iv = ByteArray(BACKUP_IV_SIZE).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, backupSecretKey(password, salt, BACKUP_VERSION), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(
            encode(archive)
        )
        return ByteArrayOutputStream().use { output ->
            output.write(BACKUP_MAGIC)
            output.write(BACKUP_VERSION)
            output.write(salt.size)
            output.write(iv.size)
            output.write(salt)
            output.write(iv)
            output.write(encrypted)
            output.toByteArray()
        }
    }

    /** Decodes a verified backup without changing the local archive. */
    fun decodePasswordProtectedBackup(data: ByteArray, password: CharArray): TaskArchive = synchronized(archiveLock) {
        require(password.size >= MIN_BACKUP_PASSWORD_LENGTH) { appContext.getString(R.string.store_backup_password_short) }
        require(data.size >= BACKUP_MAGIC.size + 3) { appContext.getString(R.string.store_backup_invalid) }
        require(data.copyOfRange(0, BACKUP_MAGIC.size).contentEquals(BACKUP_MAGIC)) { appContext.getString(R.string.store_backup_wrong_format) }
        var position = BACKUP_MAGIC.size
        val version = data[position++].toInt()
        require(version == 1 || version == BACKUP_VERSION) { appContext.getString(R.string.store_backup_version_unsupported) }
        val saltSize = data[position++].toInt() and 0xFF
        val ivSize = data[position++].toInt() and 0xFF
        require(saltSize == BACKUP_SALT_SIZE && ivSize in 12..32 && data.size > position + saltSize + ivSize) { appContext.getString(R.string.store_backup_invalid) }
        val salt = data.copyOfRange(position, position + saltSize)
        position += saltSize
        val iv = data.copyOfRange(position, position + ivSize)
        position += ivSize
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, backupSecretKey(password, salt, version), GCMParameterSpec(128, iv))
        decode(cipher.doFinal(data.copyOfRange(position, data.size)))
    }

    /** Replaces local organizer data only after a complete, password-verified backup is decoded. */
    fun importPasswordProtectedBackup(data: ByteArray, password: CharArray): TaskArchive =
        decodePasswordProtectedBackup(data, password).also(::replaceArchive)

    /**
     * Keeps one encrypted, app-private copy of the current archive before a restore replaces it.
     * If the safety copy cannot be written, the restore is stopped and no existing data is touched.
     */
    fun replaceArchiveWithSafetyCopy(archive: TaskArchive): ArchiveRestoreOutcome = synchronized(archiveLock) {
        val safetyCopyCreated = if (dataFile.exists()) {
            copyCurrentArchiveForRestoreUnlocked()
            true
        } else {
            false
        }
        saveUnlocked(archive)
        ArchiveRestoreOutcome(safetyCopyCreated)
    }

    /** Used by the already verified portable-backup import API. UI restores use the safety-copy variant. */
    fun replaceArchive(archive: TaskArchive) = synchronized(archiveLock) { saveUnlocked(archive) }

    private fun copyCurrentArchiveForRestoreUnlocked() {
        val safetyAtomicFile = AtomicFile(restoreSafetyFile)
        val output = safetyAtomicFile.startWrite()
        try {
            dataFile.inputStream().use { input -> input.copyTo(output) }
            output.flush()
            output.fd.sync()
            safetyAtomicFile.finishWrite(output)
        } catch (error: Exception) {
            safetyAtomicFile.failWrite(output)
            throw error
        }
    }

    /** Removes items that have remained in the recycle bin for longer than 30 days. */
    private fun loadAndPruneExpiredTrash(now: Long = System.currentTimeMillis()): TaskArchive = synchronized(archiveLock) {
        val archive = loadUnlocked()
        val retained = archive.deletedTasks.filter { task ->
            val deletedAt = task.deletedAt.takeIf { it > 0L } ?: now
            now - deletedAt < TRASH_RETENTION_MILLIS
        }
        if (retained.size == archive.deletedTasks.size) return archive
        return archive.copy(deletedTasks = retained).also(::saveUnlocked)
    }

    /**
     * Used only after the person explicitly chooses to start again from the recovery screen.
     * The unreadable encrypted file is copied first and is never silently replaced.
     */
    fun preserveUnreadableArchiveAndClear(): Boolean = synchronized(archiveLock) {
        if (!dataFile.exists()) return true
        return try {
            val recoveryFile = File(
                dataFile.parentFile,
                "$RECOVERY_PREFIX${System.currentTimeMillis()}.enc"
            )
            dataFile.copyTo(recoveryFile)
            // Keep one recovery copy only: it is a last-resort safeguard, not a permanent archive.
            recoveryFiles().filter { it != recoveryFile }.forEach(File::delete)
            atomicFile.delete()
            archiveRevision++
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun loadUnlocked(): TaskArchive {
        // Never convert an unreadable existing archive into an empty list:
        // otherwise a later save could overwrite the user's real data.
        if (!hasArchive()) return TaskArchive(workLogSettings = initialWorkLogSettings(appContext))
        return atomicFile.openRead().use { decode(decrypt(it.readBytes())) }
    }

    fun save(
        tasks: List<OrganizerTask>,
        customCategories: List<String>,
        customCategoryIcons: Map<String, String>,
        deletedTasks: List<OrganizerTask> = emptyList(),
        listItems: List<OrganizerListItem> = emptyList()
    ) = synchronized(archiveLock) {
        saveUnlocked(TaskArchive(tasks, customCategories, customCategoryIcons, deletedTasks, listItems))
    }

    private fun saveUnlocked(archive: TaskArchive) {
        val stream = atomicFile.startWrite()
        try {
            stream.write(
                encrypt(
                    encode(archive)
                )
            )
            stream.flush()
            stream.fd.sync()
            atomicFile.finishWrite(stream)
            archiveRevision++
        } catch (error: Exception) {
            atomicFile.failWrite(stream)
            throw error
        }
    }

    /** Safety copies are a short-term safeguard, not an archive: they expire with the trash period. */
    fun pruneExpiredSafetyCopies(now: Long = System.currentTimeMillis()) = synchronized(archiveLock) {
        (recoveryFiles() + restoreSafetyFile)
            .filter { it.isFile && it.lastModified() > 0 && now - it.lastModified() >= TRASH_RETENTION_MILLIS }
            .forEach(File::delete)
    }

    /** Removes organizer files without touching the Keystore key. Safe for isolated test data. */
    fun clear() {
        synchronized(archiveLock) {
            atomicFile.delete()
            archiveRevision++
            recoveryFiles().forEach(File::delete)
            restoreSafetyFile.delete()
        }
    }

    /** Called only after an explicit confirmed deletion from the account screen. */
    fun clearAll() {
        synchronized(archiveLock) {
            atomicFile.delete()
            archiveRevision++
            recoveryFiles().forEach(File::delete)
            restoreSafetyFile.delete()
            // The encrypted files are already gone, so a Keystore failure must not prevent the
            // rest of the privacy cleanup (preferences and PIN) from continuing.
            runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(keyAlias) }
        }
    }

    private fun recoveryFiles(): List<File> = storageDir.listFiles()
        ?.filter { it.isFile && it.name.startsWith(RECOVERY_PREFIX) && it.name.endsWith(".enc") }
        .orEmpty()

    private fun encode(archive: TaskArchive): ByteArray {
        val tasks = archive.tasks
        val customCategories = archive.customCategories
        val customCategoryIcons = archive.customCategoryIcons
        val deletedTasks = archive.deletedTasks
        val listItems = archive.listItems
        val items = JSONArray()
        tasks.forEach { task -> items.put(taskJson(task)) }
        val deletedItems = JSONArray()
        deletedTasks.forEach { task -> deletedItems.put(taskJson(task)) }
        val listEntries = JSONArray()
        listItems.forEach { item ->
            listEntries.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("listType", item.listType)
                    .put("amountCents", item.amountCents ?: -1L)
                    .put("completed", item.completed)
                    .put("kanbanStage", item.kanbanStage)
                    .put("createdAt", item.createdAt)
                    .put("groupId", item.groupId)
                    .put("aisle", item.aisle)
                    .put("quantity", item.quantity)
            )
        }
        val categories = JSONArray()
        customCategories.distinct().forEach { categories.put(it) }
        val categoryIcons = JSONObject()
        customCategoryIcons.forEach { (category, icon) -> categoryIcons.put(category, icon) }
        val workLogEntries = JSONArray()
        archive.workLogEntries.forEach { entry ->
            workLogEntries.put(
                JSONObject()
                    .put("id", entry.id).put("date", entry.date)
                    .put("startTime", entry.startTime).put("endTime", entry.endTime)
                    .put("breakMinutes", entry.breakMinutes).put("notes", entry.notes)
                    .put("createdAt", entry.createdAt)
                    .put("autoStopped", entry.autoStopped)
            )
        }
        val presets = JSONArray()
        archive.workLogSettings.presets.forEach { preset ->
            presets.put(
                JSONObject()
                    .put("id", preset.id).put("name", preset.name)
                    .put("startTime", preset.startTime).put("endTime", preset.endTime)
                    .put("breakMinutes", preset.breakMinutes)
            )
        }
        val workLogSettings = JSONObject()
            .put("hourlyRateCents", archive.workLogSettings.hourlyRateCents)
            .put("presets", presets)
        val groups = JSONArray()
        archive.listGroups.forEach { group ->
            groups.put(JSONObject().put("id", group.id).put("name", group.name).put("icon", group.icon)
                .put("template", group.template).put("sections", JSONArray(group.sections))
                .put("assignments", JSONObject(group.assignments)))
        }
        return JSONObject().put("version", 11).put("tasks", items).put("deletedTasks", deletedItems).put("listItems", listEntries).put("listGroups", groups).put("customCategories", categories).put("customCategoryIcons", categoryIcons).put("workLogEntries", workLogEntries).put("workLogSettings", workLogSettings).put("activeWorkTimerStartedAt", archive.activeWorkTimerStartedAt ?: 0L).apply {
            if (archive.workAbsences.isNotEmpty()) put("workAbsences", JSONArray().apply {
                archive.workAbsences.forEach { absence ->
                    put(JSONObject()
                        .put("id", absence.id).put("kind", absence.kind.storageKey)
                        .put("firstDay", absence.firstDay.toString()).put("lastDay", absence.lastDay.toString())
                        .put("fromTime", absence.fromTime?.toString()).put("toTime", absence.toTime?.toString())
                        .put("notes", absence.notes))
                }
            })
            archive.activeWorkTimerAutoStop?.let { timer -> put("activeWorkTimerAutoStop", JSONObject().put("deadlineAt", timer.deadlineAt).put("breakMinutes", timer.breakMinutes).put("notes", timer.notes).put("startedElapsedRealtime", timer.startedElapsedRealtime ?: -1L).put("bootCount", timer.bootCount ?: -1)) }
        }.toString().toByteArray(Charsets.UTF_8)
    }

    private fun decode(bytes: ByteArray): TaskArchive {
        val archive = JSONObject(bytes.toString(Charsets.UTF_8))
        fun tasksFrom(items: JSONArray, deleted: Boolean = false): List<OrganizerTask> = List(items.length()) { index ->
            val item = items.getJSONObject(index)
            OrganizerTask(
                id = item.getString("id"),
                title = item.getString("title"),
                date = item.getString("date"),
                time = item.optString("time").ifBlank { null },
                endTime = item.optString("endTime").ifBlank { null },
                category = item.optString("category", "Personale"),
                categoryIcon = item.optString("categoryIcon").ifBlank { null },
                priority = item.optString("priority", "Media"),
                note = item.optString("note"),
                completed = item.optBoolean("completed"),
                reminderEnabled = item.optBoolean("reminderEnabled", true),
                reminderMinutesBefore = item.optInt("reminderMinutesBefore", 15),
                reminderRepeatMinutes = item.optInt("reminderRepeatMinutes", 0),
                alarmEnabled = item.optBoolean("alarmEnabled", false),
                cardColor = item.optString("cardColor", "default"),
                examStatus = item.optString("examStatus").ifBlank { null },
                createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                deletedAt = if (deleted) item.optLong("deletedAt", System.currentTimeMillis()) else 0L,
                recurrence = item.optString("recurrence", "none"),
                seriesId = item.optString("seriesId").ifBlank { null },
                recurrenceAnchorDate = item.optString("recurrenceAnchorDate").ifBlank { null },
                subtasks = decodeSubtasks(item.optJSONArray("subtasks")),
                reminderDeferredTime = item.optString("reminderDeferredTime").ifBlank { null }
            )
        }
        val tasks = tasksFrom(archive.getJSONArray("tasks"))
        val deletedTasks = archive.optJSONArray("deletedTasks")?.let { tasksFrom(it, deleted = true) }.orEmpty()
        val listItems = archive.optJSONArray("listItems")?.let { entries ->
            List(entries.length()) { index ->
                val item = entries.getJSONObject(index)
                OrganizerListItem(
                    id = item.getString("id"),
                    title = item.getString("title"),
                    listType = item.optString("listType", "todo"),
                    amountCents = item.optLong("amountCents", -1L).takeIf { it >= 0 },
                    completed = item.optBoolean("completed"),
                    kanbanStage = item.optString("kanbanStage"),
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                    groupId = item.optString("groupId"),
                    aisle = item.optString("aisle"),
                    quantity = item.optInt("quantity", 1).coerceIn(1, 9999)
                )
            }
        }.orEmpty()
        val customCategories = archive.optJSONArray("customCategories")?.let { categories ->
            List(categories.length()) { index -> categories.optString(index) }.filter { it.isNotBlank() }
        }.orEmpty()
        val customCategoryIcons = archive.optJSONObject("customCategoryIcons")?.let { icons ->
            buildMap {
                val keys = icons.keys()
                while (keys.hasNext()) {
                    val category = keys.next()
                    icons.optString(category).takeIf { it.isNotBlank() }?.let { put(category, it) }
                }
            }
        }.orEmpty()
        val workLogEntries = archive.optJSONArray("workLogEntries")?.let { entries ->
            (0 until entries.length()).mapNotNull { index ->
                val entry = entries.optJSONObject(index) ?: return@mapNotNull null
                val date = entry.optString("date")
                val startTime = normalizeTime(entry.optString("startTime"))
                val endTime = normalizeTime(entry.optString("endTime"))
                if (startTime == null || endTime == null || !validWorkLogEntry(date, startTime, endTime)) return@mapNotNull null
                WorkLogEntry(
                    id = entry.optString("id").ifBlank { UUID.randomUUID().toString() },
                    date = date,
                    startTime = startTime,
                    endTime = endTime,
                    breakMinutes = entry.optInt("breakMinutes").coerceIn(0, 480),
                    notes = entry.optString("notes"),
                    createdAt = entry.optLong("createdAt", System.currentTimeMillis()),
                    autoStopped = entry.optBoolean("autoStopped", false)
                )
            }
        }.orEmpty()
        val defaultWorkSettings = WorkLogSettings()
        val workLogSettingsJson = archive.optJSONObject("workLogSettings")
        val workLogSettings = WorkLogSettings(
            hourlyRateCents = workLogSettingsJson?.optLong("hourlyRateCents", defaultWorkSettings.hourlyRateCents)
                ?.coerceIn(0L, 9_999_999_00L) ?: defaultWorkSettings.hourlyRateCents,
            presets = workLogSettingsJson?.optJSONArray("presets")?.let { presets ->
                (0 until presets.length()).mapNotNull { index ->
                    val preset = presets.optJSONObject(index) ?: return@mapNotNull null
                    val name = preset.optString("name").trim()
                    val startTime = normalizeTime(preset.optString("startTime"))
                    val endTime = normalizeTime(preset.optString("endTime"))
                    if (name.isBlank() || startTime == null || endTime == null) return@mapNotNull null
                    WorkShiftPreset(
                        id = preset.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = name,
                        startTime = startTime,
                        endTime = endTime,
                        breakMinutes = preset.optInt("breakMinutes").coerceIn(0, 480)
                    )
                }
            } ?: defaultWorkSettings.presets
        )
        val activeWorkTimerStartedAt = archive.optLong("activeWorkTimerStartedAt", 0L).takeIf { it > 0L }
        val activeWorkTimerAutoStop = archive.optJSONObject("activeWorkTimerAutoStop")?.let { timer ->
            val deadline = timer.optLong("deadlineAt", 0L)
            if (activeWorkTimerStartedAt != null && deadline == activeWorkTimerStartedAt + WORK_TIMER_LIMIT_MILLIS) {
                WorkTimerAutoStop(deadline, timer.optInt("breakMinutes", 0).coerceIn(0, 480), timer.optString("notes"), timer.optLong("startedElapsedRealtime", -1L).takeIf { it >= 0L }, timer.optInt("bootCount", -1).takeIf { it >= 0 })
            } else null
        }
        val listGroups = archive.optJSONArray("listGroups")?.let { groups ->
            (0 until groups.length()).mapNotNull { index ->
                val group = groups.optJSONObject(index) ?: return@mapNotNull null
                val id = group.optString("id").trim()
                val name = group.optString("name").trim()
                // v10 and older have no template, section order or learned assignments.
                // Empty values preserve the original list and let the UI infer a compatible model.
                val sections = group.optJSONArray("sections")?.let { values ->
                    List(values.length()) { values.optString(it) }.filter { it.isNotBlank() }.distinct()
                }.orEmpty()
                val assignments = group.optJSONObject("assignments")?.let { values ->
                    values.keys().asSequence().associateWith { values.optString(it) }
                }.orEmpty()
                if (id.isEmpty() || name.isEmpty()) null else OrganizerListGroup(
                    id, name, group.optString("icon", "📋"), group.optString("template"), sections, assignments
                )
            }.distinctBy { it.id }
        }.orEmpty()
        val workAbsences = if (!archive.has("workAbsences")) emptyList() else {
            val absences = archive.getJSONArray("workAbsences")
            (0 until absences.length()).map { index ->
                val item = absences.getJSONObject(index)
                val kind = WorkAbsenceKind.entries.firstOrNull { it.storageKey == item.optString("kind") }
                    ?: error("Unknown absence kind at index $index")
                requireNotNull(
                    WorkAbsence(
                        kind = kind,
                        firstDay = LocalDate.parse(item.getString("firstDay")),
                        lastDay = LocalDate.parse(item.getString("lastDay")),
                        fromTime = item.optString("fromTime").takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                        toTime = item.optString("toTime").takeIf { it.isNotBlank() }?.let(LocalTime::parse),
                        notes = item.optString("notes"),
                        id = item.getString("id")
                    ).takeIf { it.id.isNotBlank() && it.isValid() }
                ) { "Invalid absence at index $index" }
            }
        }
        return normalizeArchiveIds(TaskArchive(tasks, customCategories, customCategoryIcons, deletedTasks, listItems, workLogEntries, workLogSettings, activeWorkTimerStartedAt, activeWorkTimerAutoStop, listGroups, workAbsences))
    }

    private fun taskJson(task: OrganizerTask): JSONObject = JSONObject()
        .put("id", task.id)
        .put("title", task.title)
        .put("date", task.date)
        .put("time", task.time ?: "")
        .put("endTime", task.endTime ?: "")
        .put("category", task.category)
        .put("categoryIcon", task.categoryIcon ?: "")
        .put("priority", task.priority)
        .put("note", task.note)
        .put("completed", task.completed)
        .put("reminderEnabled", task.reminderEnabled)
        .put("reminderMinutesBefore", task.reminderMinutesBefore)
        .put("reminderRepeatMinutes", task.reminderRepeatMinutes)
        .put("reminderDeferredTime", task.reminderDeferredTime)
        .put("alarmEnabled", task.alarmEnabled)
        .put("cardColor", task.cardColor)
        .put("examStatus", task.examStatus ?: "")
        .put("createdAt", task.createdAt)
        .put("deletedAt", task.deletedAt)
        .put("recurrence", task.recurrence)
        .put("seriesId", task.seriesId ?: "")
        .put("recurrenceAnchorDate", task.recurrenceAnchorDate ?: "")
        .apply {
            if (task.subtasks.isNotEmpty()) put("subtasks", JSONArray().apply {
                task.subtasks.forEach { subtask -> put(JSONObject().put("id", subtask.id).put("title", subtask.title).put("done", subtask.done)) }
            })
        }

    private fun encrypt(plainText: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = archiveCipherFinal(cipher, plainText)
        return byteArrayOf(cipher.iv.size.toByte()) + cipher.iv + encrypted
    }

    private fun decrypt(encryptedFile: ByteArray): ByteArray {
        require(encryptedFile.isNotEmpty()) { appContext.getString(R.string.store_archive_empty) }
        val ivSize = encryptedFile.first().toInt() and 0xFF
        require(ivSize in 12..32 && encryptedFile.size > ivSize + 1) { appContext.getString(R.string.store_archive_invalid) }
        val iv = encryptedFile.copyOfRange(1, ivSize + 1)
        val encrypted = encryptedFile.copyOfRange(ivSize + 1, encryptedFile.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return archiveCipherFinal(cipher, encrypted)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    // Version 1 backups keep their original work factor so they stay importable.
    private fun backupSecretKey(password: CharArray, salt: ByteArray, version: Int): SecretKey {
        val iterations = if (version == 1) 310_000 else BACKUP_ITERATIONS
        return SecretKeySpec(derivePasswordKey(password, salt, iterations, 256), "AES")
    }

    private companion object {
        const val KEY_ALIAS = "task_organizer_local_key"
        const val RECOVERY_PREFIX = "task-organizer-unreadable-"
        const val TRASH_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
        const val BACKUP_VERSION = 2
        const val BACKUP_SALT_SIZE = 32
        const val BACKUP_IV_SIZE = 12
        const val BACKUP_ITERATIONS = 600_000
        val BACKUP_MAGIC = byteArrayOf('T'.code.toByte(), 'O'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
        val archiveLock = Any()
        var archiveRevision = 0L
    }
}

/** NIST SP 800-63B-4 minimum for a password that alone protects data from offline guessing. */
internal const val MIN_NEW_BACKUP_PASSWORD_LENGTH = 15
internal const val MIN_BACKUP_PASSWORD_LENGTH = 8
