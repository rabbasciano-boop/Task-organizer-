package com.example.taskorganizer

import androidx.compose.ui.res.stringResource

import android.net.Uri
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import com.example.taskorganizer.ui.theme.OrganizerTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
@Composable
internal fun TaskOrganizerApp(
    selectedTheme: OrganizerTheme,
    followSystemTheme: Boolean,
    onThemeChanged: (OrganizerTheme) -> Unit,
    onFollowSystemThemeChanged: (Boolean) -> Unit,
    security: AppSecurity,
    biometricAvailable: Boolean,
    onRequestBiometric: ((Boolean, String?) -> Unit) -> Unit,
    openNewFromWidget: Boolean,
    onWidgetQuickAddHandled: () -> Unit,
    signedInAccount: SignedInAccount?,
    accountWorking: Boolean,
    accountMessage: String?,
    onGoogleSignIn: () -> Unit,
    onSignOut: (onFinished: () -> Unit) -> Unit,
    onDeleteAccount: (onFinished: (Boolean) -> Unit) -> Unit,
    notificationPermissionAllowed: Boolean,
    onRequestNotificationPermission: () -> Unit,
    pendingBackupImportUri: Uri?,
    onOpenBackupImport: () -> Unit,
    onBackupImportHandled: () -> Unit,
    pendingBackupExportUri: Uri?,
    onCreateBackupExport: (String, CharArray, String) -> Unit,
    takeBackupExportPassword: () -> CharArray?,
    onBackupExportHandled: () -> Unit,
    onExportWorkCsv: (String, String) -> Unit,
    onSecurityChanged: () -> Unit,
    profileId: String
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val store = remember(profileId) { EncryptedTaskStore(context, profileId = profileId) }
    // Saves must outlive this composition: the PIN lock and profile switches remove it from the tree.
    val appScope = (context as? ComponentActivity)?.lifecycleScope ?: rememberCoroutineScope()
    val cleanupScope = appScope
    val archiveUpdateMutex = remember(profileId) { archiveWriteLock(profileId) }
    val profile = remember(profileId) { context.getSharedPreferences("task_organizer_profile_$profileId", android.content.Context.MODE_PRIVATE) }
    var nickname by remember(profileId) {
        mutableStateOf(readProfileNickname(profile.getString(NICKNAME_KEY, null), profile.getBoolean(NICKNAME_EXPLICIT_KEY, false)))
    }
    var showNicknameTip by remember(profileId) {
        mutableStateOf(signedInAccount != null && !profile.getBoolean(NICKNAME_TIP_SEEN_KEY, false))
    }
    var archiveLoadResult by remember { mutableStateOf<TaskArchiveLoadResult?>(null) }
    LaunchedEffect(store) {
        archiveLoadResult = archiveUpdateMutex.withLock { withContext(Dispatchers.IO) { store.loadSafely() } }
    }
    if (archiveLoadResult == null) {
        OpeningScreen()
        return
    }
    if (archiveLoadResult is TaskArchiveLoadResult.Unreadable) {
        ArchiveRecoveryScreen(
            onRetry = {
                appScope.launch {
                    archiveLoadResult = withContext(Dispatchers.IO) { store.loadSafely() }
                }
            },
            onStartFresh = { onFinished ->
                appScope.launch {
                    val cleared = withContext(Dispatchers.IO) { store.preserveUnreadableArchiveAndClear() }
                    if (cleared) {
                        archiveLoadResult = withContext(Dispatchers.IO) { store.loadSafely() }
                    }
                    onFinished(cleared)
                }
            }
        )
        return
    }
    val archive = (archiveLoadResult as TaskArchiveLoadResult.Loaded).archive
    val tasks = remember(archiveLoadResult) { mutableStateListOf<OrganizerTask>().also { it.addAll(archive.tasks) } }
    var backupLastAt by remember(profileId) { mutableStateOf(profile.getLong(LAST_BACKUP_AT, 0L).takeIf { it > 0L }) }
    var backupLastSource by remember(profileId) { mutableStateOf(profile.getString(LAST_BACKUP_SOURCE, null)) }
    var backupSnoozedUntil by remember(profileId) { mutableStateOf(profile.getLong(BACKUP_CARD_SNOOZED_UNTIL, 0L).takeIf { it > 0L }) }
    val customCategories = remember(archiveLoadResult) { mutableStateListOf<String>().also { it.addAll(archive.customCategories) } }
    val customCategoryIcons = remember(archiveLoadResult) { mutableStateMapOf<String, String>().also { it.putAll(archive.customCategoryIcons) } }
    val deletedTasks = remember(archiveLoadResult) { mutableStateListOf<OrganizerTask>().also { it.addAll(archive.deletedTasks) } }
    val listItems = remember(archiveLoadResult) { mutableStateListOf<OrganizerListItem>().also { it.addAll(archive.listItems) } }
    val listGroups = remember(archiveLoadResult) { mutableStateListOf<OrganizerListGroup>().also { it.addAll(archive.listGroups) } }
    val workLogEntries = remember(archiveLoadResult) { mutableStateListOf<WorkLogEntry>().also { it.addAll(archive.workLogEntries) } }
    var workAbsences by remember(archiveLoadResult) { mutableStateOf(archive.workAbsences) }
    var workLogSettings by remember(archiveLoadResult) { mutableStateOf(archive.workLogSettings) }
    var activeWorkTimerStartedAt by remember(archiveLoadResult) { mutableStateOf(archive.activeWorkTimerStartedAt) }
    var activeWorkTimerAutoStop by remember(archiveLoadResult) { mutableStateOf(archive.activeWorkTimerAutoStop) }
    var selectedScreenIndex by rememberSaveable { mutableIntStateOf(0) }
    var tabHistory by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var openNicknameSettings by rememberSaveable { mutableStateOf(false) }
    var editorTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var duplicating by rememberSaveable { mutableStateOf(false) }
    val editorTask = editorTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    var privacyInfoOpen by rememberSaveable { mutableStateOf(false) }
    var storageError by remember { mutableStateOf<String?>(null) }
    var timerStartPending by remember { mutableStateOf(false) }
    val selectedScreen = OrganizerScreen.all[selectedScreenIndex.coerceIn(0, OrganizerScreen.all.lastIndex)]
    LaunchedEffect(profileId) {
        withContext(Dispatchers.IO) {
            runCatching { BackupReminder.schedule(context, profileId) }
            runCatching { AutomaticBackupJob.sync(context, profileId) }
        }
    }
    LaunchedEffect(profileId, activeWorkTimerStartedAt, activeWorkTimerAutoStop?.deadlineAt, notificationPermissionAllowed) {
        val timer = activeWorkTimerAutoStop
        if (activeWorkTimerStartedAt != null && timer != null) {
            withContext(Dispatchers.IO) { runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) } }
            while (true) {
                val remaining = workTimerRemaining(timer, System.currentTimeMillis(), android.os.SystemClock.elapsedRealtime(), WorkTimerAutoStopScheduler.currentBootCount(context))
                if (remaining == 0L) {
                    withContext(Dispatchers.IO) { runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) } }
                    break
                }
                kotlinx.coroutines.delay(remaining.coerceAtMost(60_000L))
            }
        } else if (activeWorkTimerStartedAt == null) {
            WorkTimerNotification.dismiss(context, profileId)
        } else {
            withContext(Dispatchers.IO) { runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) } }
        }
    }

    LaunchedEffect(pendingBackupImportUri, pendingBackupExportUri) {
        // The document picker briefly places the app in background. Once the PIN is entered,
        // return the person to Backup and resume the exact pending operation.
        if (pendingBackupImportUri != null || pendingBackupExportUri != null) backupOpen = true
    }

    fun navigateToTab(tab: Int) {
        if (tab != selectedScreenIndex) {
            tabHistory = if (tabHistory.lastOrNull() == tab) tabHistory.dropLast(1) else tabHistory + selectedScreenIndex
            selectedScreenIndex = tab
        }
    }


    fun applyArchive(updated: TaskArchive) {
        tasks.clear()
        tasks.addAll(updated.tasks)
        customCategories.clear()
        customCategories.addAll(updated.customCategories)
        customCategoryIcons.clear()
        customCategoryIcons.putAll(updated.customCategoryIcons)
        deletedTasks.clear()
        deletedTasks.addAll(updated.deletedTasks)
        listItems.clear()
        listItems.addAll(updated.listItems)
        listGroups.clear()
        listGroups.addAll(updated.listGroups)
        workLogEntries.clear()
        workLogEntries.addAll(updated.workLogEntries)
        workAbsences = updated.workAbsences
        workLogSettings = updated.workLogSettings
        activeWorkTimerStartedAt = updated.activeWorkTimerStartedAt
        activeWorkTimerAutoStop = updated.activeWorkTimerAutoStop
    }

    fun refreshWidgets() {
        appScope.launch(Dispatchers.IO) { TaskWidgetUpdater.updateAll(context) }
    }

    fun updateArchive(change: (TaskArchive) -> TaskArchive, onFailure: () -> Unit = {}, afterSaved: suspend (TaskArchive) -> Unit = {}) {
        appScope.launch {
            archiveUpdateMutex.withLock {
                val result = withContext(Dispatchers.IO) { runCatching { store.updateWithSnapshot(change) } }
                val savedSnapshot = result.getOrNull()
                val savedArchive = savedSnapshot?.archive
                if (savedArchive != null) {
                    applyArchive(savedArchive)
                    refreshWidgets()
                    appScope.launch(Dispatchers.IO) { runCatching { BackupReminder.schedule(context, profileId, snapshot = savedSnapshot) } }
                    afterSaved(savedArchive)
                } else {
                    storageError = resources.getString(R.string.storage_save_error)
                    onFailure()
                }
            }
        }
    }

    fun startWorkTimer(breakMinutes: Int, notes: String) {
        if (timerStartPending) return
        timerStartPending = true
        appScope.launch {
            archiveUpdateMutex.withLock {
                val startWall = System.currentTimeMillis()
                val timer = WorkTimerAutoStop(startWall + WORK_TIMER_LIMIT_MILLIS, breakMinutes, notes, android.os.SystemClock.elapsedRealtime(), WorkTimerAutoStopScheduler.currentBootCount(context))
                var started = false
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        WorkTimerAutoStopScheduler.arm(context, profileId, startWall, timer)
                        try {
                            store.update { disk ->
                                if (disk.activeWorkTimerStartedAt != null || !LocalProfiles.mayAccess(profileId, LocalProfiles.currentId(), LocalProfiles.isSwitching())) disk
                                else { started = true; disk.copy(activeWorkTimerStartedAt = startWall, activeWorkTimerAutoStop = timer) }
                            }.also {
                                if (!started) WorkTimerAutoStopScheduler.cancel(context, profileId, startWall)
                                else runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) }
                            }
                        } catch (error: Exception) {
                            runCatching { WorkTimerAutoStopScheduler.cancel(context, profileId, startWall) }
                            throw error
                        }
                    }
                }
                result.onSuccess { saved -> applyArchive(saved); refreshWidgets() }
                    .onFailure { storageError = resources.getString(R.string.work_timer_start_error) }
                timerStartPending = false
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, profileId) {
        fun reloadArchive() {
            appScope.launch {
                archiveUpdateMutex.withLock {
                    when (val latest = withContext(Dispatchers.IO) {
                        store.loadSafely().also { result ->
                            if (result is TaskArchiveLoadResult.Loaded) {
                                runCatching { BackupReminder.schedule(context, profileId) }
                                runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) }
                            }
                        }
                    }) {
                        is TaskArchiveLoadResult.Loaded -> applyArchive(latest.archive)
                        is TaskArchiveLoadResult.Unreadable -> archiveLoadResult = latest
                    }
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) reloadArchive()
        }
        val backupChanges = android.content.SharedPreferences.OnSharedPreferenceChangeListener { settings, key ->
            if (key == LAST_BACKUP_SOURCE || key == null) backupLastSource = settings.getString(LAST_BACKUP_SOURCE, null)
            if (key == LAST_BACKUP_AT || key == BACKUP_CARD_SNOOZED_UNTIL || key == null) {
                backupLastAt = settings.getLong(LAST_BACKUP_AT, 0L).takeIf { it > 0L }
                backupSnoozedUntil = settings.getLong(BACKUP_CARD_SNOOZED_UNTIL, 0L).takeIf { it > 0L }
            }
        }
        profile.registerOnSharedPreferenceChangeListener(backupChanges)
        val changes = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getStringExtra(EXTRA_CHANGED_PROFILE) == profileId) reloadArchive()
            }
        }
        ContextCompat.registerReceiver(context, changes, IntentFilter(ACTION_ARCHIVE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            profile.unregisterOnSharedPreferenceChangeListener(backupChanges)
            lifecycleOwner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(changes)
        }
    }

    LaunchedEffect(openNewFromWidget) {
        if (openNewFromWidget) {
            duplicating = false
            editorTaskId = null
            editorOpen = true
            onWidgetQuickAddHandled()
        }
    }

    fun saveTask(task: OrganizerTask) {
        updateArchive(change = { disk ->
            val index = disk.tasks.indexOfFirst { it.id == task.id }
            if (index < 0) disk.copy(tasks = disk.tasks + task)
            else {
                val deferredTime = TomorrowReminderTiming.retainDeferredTime(disk.tasks[index], task)
                disk.copy(tasks = disk.tasks.toMutableList().also { it[index] = task.copy(reminderDeferredTime = deferredTime) })
            }
        }) { saved ->
            withContext(Dispatchers.IO) {
                saved.tasks.firstOrNull { it.id == task.id }?.let { TaskReminderScheduler.schedule(context, it, profileId) }
            }
            editorOpen = false
            editorTaskId = null
            navigateToTab(1)
        }
    }

    fun quickAddTask(task: OrganizerTask, onFinished: (QuickTaskSaveResult) -> Unit) {
        updateArchive(change = { disk ->
            if (disk.tasks.any { it.id == task.id } || disk.deletedTasks.any { it.id == task.id }) disk
            else disk.copy(tasks = disk.tasks + task)
        }, onFailure = { onFinished(QuickTaskSaveResult.FAILED) }) { saved ->
            val actual = saved.tasks.firstOrNull { it.id == task.id }
            if (actual == null) {
                onFinished(QuickTaskSaveResult.FAILED)
            } else {
                val reminderScheduled = withContext(Dispatchers.IO) { runCatching { TaskReminderScheduler.schedule(context, actual, profileId) }.getOrDefault(false) }
                onFinished(if (reminderScheduled) QuickTaskSaveResult.SAVED else QuickTaskSaveResult.SAVED_WITHOUT_REMINDER)
            }
        }
    }

    fun toggleTaskById(taskId: String) {
        var becameCompleted = false
        updateArchive(change = { disk ->
            val wasCompleted = disk.tasks.firstOrNull { it.id == taskId }?.completed
            val updated = RecurrenceTiming.toggleTask(disk, taskId)
            becameCompleted = wasCompleted == false && updated.tasks.firstOrNull { it.id == taskId }?.completed == true
            updated
        }) { updated ->
            if (updated.tasks.any { it.id == taskId }) {
                withContext(Dispatchers.IO) {
                    RecurrenceTiming.reminderTasks(updated, taskId).forEach { TaskReminderScheduler.schedule(context, it, profileId) }
                }
            }
            if (becameCompleted) ThemeCompletionSound.play(context, selectedTheme)
        }
    }

    fun applyActivityChange(action: ActivityBatch, finished: (ActivityDelta?, Boolean) -> Unit) {
        var delta: ActivityDelta? = null
        updateArchive(change = { disk ->
            val result = disk.applyActivityBatch(action) ?: return@updateArchive disk
            delta = ActivityDelta.between(disk, result)
            result
        }, onFailure = { finished(null, false) }) {
            val changes = delta
            if (changes == null) {
                finished(null, false)
                return@updateArchive
            }
            val remindersOk = withContext(Dispatchers.IO) {
                var ok = true
                changes.ids.forEach { id ->
                    val remindersSet = runCatching {
                        when (changes.reminderChange(id)) {
                            ReminderChange.NONE -> true
                            ReminderChange.CANCEL -> { TaskReminderScheduler.cancel(context, id, profileId); true }
                            // Scheduling also cancels the previous alarms of the task.
                            ReminderChange.SCHEDULE -> TaskReminderScheduler.schedule(context, changes.after.getValue(id), profileId)
                        }
                    }.getOrDefault(false)
                    if (!remindersSet) ok = false
                }
                ok
            }
            if (action !is ActivityBatch.Undo && changes.after.values.any { it.completed && changes.before[it.id]?.completed == false }) {
                ThemeCompletionSound.play(context, selectedTheme)
            }
            finished(changes, remindersOk)
        }
    }

    fun toggleHomeSubtask(taskId: String, stepId: String, checked: Boolean) {
        updateArchive(change = { disk ->
            disk.copy(tasks = disk.tasks.map { current ->
                if (current.id != taskId) current else current.copy(subtasks = current.subtasks.map { step ->
                    if (step.id == stepId) step.copy(done = checked) else step
                })
            })
        })
    }

    fun postponeTask(taskId: String, onFinished: (TaskPostponement?, TaskPostponementResult) -> Unit) {
        var savedPostponement: TaskPostponement? = null
        var alreadyCopied = false
        updateArchive(change = { disk ->
            val task = disk.tasks.firstOrNull { it.id == taskId } ?: return@updateArchive disk
            val postponement = TaskPostponement.create(task, java.time.LocalDate.now()) ?: return@updateArchive disk
            val updated = postponement.addCopyTo(disk)
            if (updated == null) {
                alreadyCopied = true
                return@updateArchive disk
            }
            savedPostponement = postponement
            updated
        }, onFailure = { onFinished(null, TaskPostponementResult.FAILED) }) {
            val postponement = savedPostponement
            if (postponement == null) {
                onFinished(null, if (alreadyCopied) TaskPostponementResult.ALREADY_COPIED else TaskPostponementResult.FAILED)
            } else {
                val scheduled = withContext(Dispatchers.IO) {
                    runCatching { TaskReminderScheduler.schedule(context, postponement.postponedCopy, profileId) }.getOrDefault(false)
                }
                onFinished(postponement, if (scheduled) TaskPostponementResult.SUCCESS else TaskPostponementResult.REMINDER_ERROR)
            }
        }
    }

    fun undoTaskPostponement(postponement: TaskPostponement, onFinished: (TaskPostponementResult) -> Unit) {
        var removed = false
        updateArchive(change = { disk ->
            val updated = postponement.undo(disk) ?: return@updateArchive disk
            removed = true
            updated
        }, onFailure = { onFinished(TaskPostponementResult.FAILED) }) {
            if (!removed) {
                onFinished(TaskPostponementResult.FAILED)
            } else {
                val cancelled = withContext(Dispatchers.IO) {
                    runCatching { TaskReminderScheduler.cancel(context, postponement.postponedCopy, profileId) }.isSuccess
                }
                onFinished(if (cancelled) TaskPostponementResult.SUCCESS else TaskPostponementResult.REMINDER_ERROR)
            }
        }
    }

    fun completeTaskById(taskId: String) {
        var becameCompleted = false
        updateArchive(change = { disk ->
            val current = disk.tasks.firstOrNull { it.id == taskId } ?: return@updateArchive disk
            if (current.completed) disk else RecurrenceTiming.updateTask(disk, current.copy(completed = true)).also { becameCompleted = true }
        }) { updated ->
            if (updated.tasks.any { it.id == taskId }) {
                withContext(Dispatchers.IO) {
                    RecurrenceTiming.reminderTasks(updated, taskId).forEach { TaskReminderScheduler.schedule(context, it, profileId) }
                }
            }
            if (becameCompleted) ThemeCompletionSound.play(context, selectedTheme)
        }
    }

    fun deleteTaskById(taskId: String) {
        updateArchive(change = { disk ->
            val current = disk.tasks.firstOrNull { it.id == taskId } ?: return@updateArchive disk
            disk.copy(
                tasks = disk.tasks.filterNot { it.id == taskId },
                deletedTasks = disk.deletedTasks.filterNot { it.id == taskId } + current.copy(deletedAt = System.currentTimeMillis())
            )
        }) {
            withContext(Dispatchers.IO) { TaskReminderScheduler.cancel(context, taskId, profileId) }
        }
    }

    fun restoreTaskById(taskId: String) {
        updateArchive(change = { disk ->
            val current = disk.deletedTasks.firstOrNull { it.id == taskId } ?: return@updateArchive disk
            disk.copy(
                tasks = disk.tasks.filterNot { it.id == taskId } + current.copy(deletedAt = 0L),
                deletedTasks = disk.deletedTasks.filterNot { it.id == taskId }
            )
        }) { updated ->
            updated.tasks.firstOrNull { it.id == taskId }?.let { task ->
                withContext(Dispatchers.IO) { TaskReminderScheduler.schedule(context, task, profileId) }
            }
        }
    }

    fun permanentlyDeleteTaskById(taskId: String) {
        updateArchive(change = { disk ->
            disk.copy(deletedTasks = disk.deletedTasks.filterNot { it.id == taskId })
        })
    }

    fun restoreTasksById(taskIds: Set<String>) {
        if (taskIds.isEmpty()) return
        updateArchive(change = { disk ->
            val restored = disk.deletedTasks.filter { it.id in taskIds }.map { it.copy(deletedAt = 0L) }
            disk.copy(tasks = disk.tasks.filterNot { it.id in taskIds } + restored, deletedTasks = disk.deletedTasks.filterNot { it.id in taskIds })
        }) { updated ->
            withContext(Dispatchers.IO) {
                updated.tasks.filter { it.id in taskIds }.forEach { TaskReminderScheduler.schedule(context, it, profileId) }
            }
        }
    }

    fun permanentlyDeleteTasksById(taskIds: Set<String>) {
        if (taskIds.isEmpty()) return
        updateArchive(change = { disk -> disk.copy(deletedTasks = disk.deletedTasks.filterNot { it.id in taskIds }) })
    }

    fun clearLocalData(onFinished: (Boolean) -> Unit = {}) {
        val remindersToCancel = (tasks + deletedTasks).toList()
        val timerToCancel = activeWorkTimerStartedAt
        cleanupScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    cleanDriveBackupCopies(java.io.File(context.cacheDir, "backup-share"), all = true)
                    AutomaticBackup.disable(context, profileId)
                    store.clearAll()
                    LegacyProfileAssociation.deleteAssociatedLegacy(context, profileId)
                    check(profile.edit().clear().commit()) { resources.getString(R.string.profile_local_delete_failed) }
                    clearDeviceSettingsIfNoProfilesLeft(context)
                }
            }
            result.onSuccess { deviceSettingsCleared ->
                if (deviceSettingsCleared) onSecurityChanged()
                remindersToCancel.forEach { TaskReminderScheduler.cancel(context, it, profileId) }
                timerToCancel?.let { WorkTimerAutoStopScheduler.cancel(context, profileId, it) }
                WorkTimerNotification.dismiss(context, profileId)
                BackupReminder.cancel(context, profileId)
                backupLastAt = null
                backupLastSource = null
                backupSnoozedUntil = null
                tasks.clear()
                deletedTasks.clear()
                customCategories.clear()
                customCategoryIcons.clear()
                listItems.clear()
                listGroups.clear()
                workLogEntries.clear()
                workAbsences = emptyList()
                workLogSettings = WorkLogSettings()
                activeWorkTimerStartedAt = null
                activeWorkTimerAutoStop = null
                refreshWidgets()
                onFinished(true)
            }.onFailure {
                storageError = resources.getString(R.string.storage_clear_error)
                onFinished(false)
            }
        }
    }

    fun exitProfile(erase: Boolean) {
        if (erase) clearLocalData { cleared -> if (cleared) onSignOut {} }
        else onSignOut {}
    }

    storageError?.let { message ->
        AlertDialog(
            onDismissRequest = { storageError = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.task_organizer_app_salvataggio_non_riuscito), color = MainText) },
            text = { Text(message, color = SoftText) },
            confirmButton = { TextButton(onClick = { storageError = null }) { Text(stringResource(R.string.task_organizer_app_va_bene), color = Gold) } }
        )
    }

    BackHandler(
        enabled = storageError == null && (editorOpen || backupOpen || privacyInfoOpen || tabHistory.isNotEmpty())
    ) {
        when {
            editorOpen -> {
                editorOpen = false
                editorTaskId = null
            }
            backupOpen -> backupOpen = false
            privacyInfoOpen -> privacyInfoOpen = false
            tabHistory.isNotEmpty() -> {
                selectedScreenIndex = tabHistory.last()
                tabHistory = tabHistory.dropLast(1)
            }
        }
    }

    if (privacyInfoOpen) {
        PrivacyInfoScreen(onBack = { privacyInfoOpen = false })
        return
    }

    if (backupOpen) {
        BackupScreen(
            store = store,
            onBack = { backupOpen = false },
            pendingImportUri = pendingBackupImportUri,
            onChooseImport = onOpenBackupImport,
            onImportUriHandled = onBackupImportHandled,
            pendingExportUri = pendingBackupExportUri,
            onCreateExport = onCreateBackupExport,
            takeExportPassword = takeBackupExportPassword,
            onExportUriHandled = onBackupExportHandled,
            automaticBackupProfile = profileId,
            lastVerifiedAt = backupLastAt,
            lastVerifiedSource = BackupCopySource.entries.firstOrNull { it.name == backupLastSource },
            onExportSucceeded = { source ->
                val now = System.currentTimeMillis()
                val recorded = withContext(Dispatchers.IO) {
                    runCatching {
                        check(LocalProfiles.mayAccess(profileId, LocalProfiles.currentId(), LocalProfiles.isSwitching()))
                        BackupReminder.markBackup(context, profileId, now, source)
                    }.isSuccess
                }
                if (recorded) { backupLastAt = now; backupLastSource = source.name; backupSnoozedUntil = null }
                recorded
            },
            onImported = { importedArchive, onCompleted ->
                val previousTasks = (tasks + deletedTasks).toList()
                appScope.launch {
                    archiveUpdateMutex.withLock {
                        val result = withContext(Dispatchers.IO) {
                            restoreArchive(
                                write = { store.replaceArchiveWithSafetyCopy(importedArchive) },
                                refresh = {
                                    previousTasks.forEach { TaskReminderScheduler.cancel(context, it, profileId) }
                                    TomorrowReminderTiming.byFirstReminder(importedArchive.tasks, ZoneId.systemDefault()).forEach { TaskReminderScheduler.schedule(context, it, profileId) }
                                    runCatching { WorkTimerAutoStopScheduler.synchronize(context, profileId) }
                                    TaskWidgetUpdater.updateAll(context)
                                }
                            )
                        }
                        result.onSuccess { applyArchive(importedArchive) }
                        onCompleted(result)
                    }
                }
            }
        )
        return
    }

    if (editorOpen) {
        TaskEditorScreen(
            task = editorTask,
            duplicating = duplicating,
            customCategories = customCategories,
            customCategoryIcons = customCategoryIcons,
            onAddCustomCategory = { newCategory, icon ->
                updateArchive(change = { disk ->
                    disk.copy(
                        customCategories = (disk.customCategories + newCategory).distinct(),
                        customCategoryIcons = disk.customCategoryIcons + (newCategory to icon)
                    )
                })
            },
            onDeleteCustomCategory = { category ->
                updateArchive(change = { disk ->
                    disk.copy(
                        customCategories = disk.customCategories.filterNot { it == category },
                        customCategoryIcons = disk.customCategoryIcons.filterKeys { it != category }
                    )
                })
            },
            onCancel = {
                editorOpen = false
                editorTaskId = null
            },
            onSave = ::saveTask,
            notificationPermissionAllowed = notificationPermissionAllowed,
            onRequestNotificationPermission = onRequestNotificationPermission
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NightBlue,
        bottomBar = {
            if (selectedScreen != OrganizerScreen.TimeLog) {
                OrganizerNavigationBar(
                    selected = selectedScreen,
                    onSelected = { navigateToTab(OrganizerScreen.all.indexOf(it)) },
                    barColor = CardBlue,
                    mutedColor = SoftText,
                    selectedColor = Gold,
                    indicatorColor = CardBlueLight
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().organizerBackground().padding(padding).consumeWindowInsets(padding)) {
            val openNewTask = {
                duplicating = false
                editorTaskId = null
                editorOpen = true
            }
            val openEditTask: (OrganizerTask) -> Unit = {
                duplicating = false
                editorTaskId = it.id
                editorOpen = true
            }
            when (selectedScreen) {
                OrganizerScreen.Today -> TodayScreen(
                    onProfileExit = ::exitProfile,
                    tasks = tasks,
                    nickname = nickname,
                    signedInAccount = signedInAccount,
                    onAdd = openNewTask,
                    onQuickAdd = ::quickAddTask,
                    backupLastAt = backupLastAt,
                    backupSnoozedUntil = backupSnoozedUntil,
                    onOpenBackup = { backupOpen = true },
                    onSnoozeBackup = {
                        val until = System.currentTimeMillis() + BACKUP_CARD_SNOOZE
                        appScope.launch {
                            val saved = withContext(Dispatchers.IO) { profile.edit().putLong(BACKUP_CARD_SNOOZED_UNTIL, until).commit() }
                            if (saved) backupSnoozedUntil = until else storageError = resources.getString(R.string.backup_snooze_error)
                        }
                    },
                    onToggleTask = ::toggleTaskById,
                    onToggleSubtask = ::toggleHomeSubtask,
                    onCompleteTask = ::completeTaskById,
                    onDeleteTask = ::deleteTaskById,
                    onRestoreTask = ::restoreTaskById,
                    onPostponeTask = ::postponeTask,
                    onUndoTaskPostponement = ::undoTaskPostponement,
                    onEdit = openEditTask,
                    onOpenActivities = { navigateToTab(1) },
                    onOpenLists = { navigateToTab(2) },
                    onOpenCalendar = { navigateToTab(3) },
                    onOpenTimeLog = { navigateToTab(5) },
                    onManageAccount = { navigateToTab(4) },
                    onOpenPrivacy = { privacyInfoOpen = true },
                    onGoogleSignIn = onGoogleSignIn,
                    accountWorking = accountWorking,
                    accountMessage = accountMessage,
                    showNicknameTip = showNicknameTip,
                    onNicknameTipShown = {
                        profile.edit().putBoolean(NICKNAME_TIP_SEEN_KEY, true).apply()
                        showNicknameTip = false
                    },
                    onOpenNickname = {
                        openNicknameSettings = true
                        navigateToTab(4)
                    }
                )
                OrganizerScreen.Activities -> ActivitiesScreen(
                    tasks, deletedTasks, openNewTask, ::toggleTaskById, openEditTask, ::deleteTaskById,
                    ::restoreTaskById, ::permanentlyDeleteTaskById, ::restoreTasksById, ::permanentlyDeleteTasksById,
                    customCategories = customCategories,
                    customIcons = customCategoryIcons,
                    onBatch = ::applyActivityChange,
                    onToggleSubtask = ::toggleHomeSubtask,
                    onPostpone = ::postponeTask,
                    onUndoPostpone = ::undoTaskPostponement,
                    onDuplicate = { source ->
                        editorTaskId = source.id
                        duplicating = true
                        editorOpen = true
                    }
                )
                OrganizerScreen.Lists -> ShoppingListsScreen(
                    items = listItems,
                    groups = listGroups,
                    onSave = { change, finished ->
                        updateArchive(change, onFailure = { finished(false) }, afterSaved = { finished(true) })
                    }
                )
                OrganizerScreen.Calendar -> CalendarScreen(tasks, openNewTask, ::toggleTaskById, openEditTask)
                OrganizerScreen.TimeLog -> TimeLogScreen(
                    profileId = profileId,
                    entries = workLogEntries.toList(),
                    absences = workAbsences,
                    onSaveAbsence = { absence, onFinished ->
                        updateArchive(change = { disk ->
                            val index = disk.workAbsences.indexOfFirst { it.id == absence.id }
                            val updated = if (index >= 0) disk.workAbsences.toMutableList().also { it[index] = absence }
                            else disk.workAbsences + absence
                            disk.copy(workAbsences = updated)
                        }, onFailure = { onFinished(false) }) { onFinished(true) }
                    },
                    onDeleteAbsence = { id, onFinished ->
                        updateArchive(change = { disk ->
                            disk.copy(workAbsences = disk.workAbsences.filterNot { it.id == id })
                        }, onFailure = { onFinished(false) }) { onFinished(true) }
                    },
                    settings = workLogSettings,
                    activeTimerStartedAt = activeWorkTimerStartedAt,
                    activeTimerAutoStop = activeWorkTimerAutoStop,
                    notificationPermissionAllowed = notificationPermissionAllowed,
                    timerStartPending = timerStartPending,
                    onSaveEntry = { entry, onFinished ->
                        updateArchive(change = { disk ->
                            val index = disk.workLogEntries.indexOfFirst { it.id == entry.id }
                            disk.copy(workLogEntries = if (index >= 0) disk.workLogEntries.toMutableList().also { it[index] = entry } else disk.workLogEntries + entry)
                        }, onFailure = { onFinished(false) }) { onFinished(true) }
                    },
                    onDeleteEntry = { entryId, onFinished ->
                        updateArchive(change = { disk -> disk.copy(workLogEntries = disk.workLogEntries.filterNot { it.id == entryId }) }, onFailure = { onFinished(false) }) { onFinished(true) }
                    },
                    onSaveSettings = { settings -> updateArchive(change = { disk -> disk.copy(workLogSettings = settings) }) },
                    onStartTimer = ::startWorkTimer,
                    onTimerDraftChanged = { expectedStart, breakMinutes, notes ->
                        appScope.launch {
                            archiveUpdateMutex.withLock {
                                val saved = withContext(Dispatchers.IO) {
                                    runCatching {
                                        store.updateIf { disk -> applyWorkTimerDraft(disk, expectedStart, breakMinutes, notes) }
                                    }
                                }
                                saved.onSuccess { updated ->
                                    if (updated != null) {
                                        if (updated.activeWorkTimerStartedAt == expectedStart) activeWorkTimerAutoStop = updated.activeWorkTimerAutoStop
                                        else applyArchive(updated)
                                    }
                                }
                                    .onFailure { storageError = resources.getString(R.string.work_timer_draft_save_error) }
                            }
                        }
                    },
                    onStopTimer = { expectedStart, recordedEntries, onFinished ->
                        var stopped = false
                        updateArchive(change = { disk ->
                            if (disk.activeWorkTimerStartedAt != expectedStart) disk else {
                                stopped = true
                                val ids = recordedEntries.map { it.id }.toSet()
                                disk.copy(workLogEntries = disk.workLogEntries.filterNot { it.id in ids } + recordedEntries, activeWorkTimerStartedAt = null, activeWorkTimerAutoStop = null)
                            }
                        }, onFailure = { onFinished(false) }) {
                            if (stopped) withContext(Dispatchers.IO) {
                                WorkTimerNotification.dismiss(context, profileId)
                                WorkTimerAutoStopScheduler.cancel(context, profileId, expectedStart)
                            }
                            onFinished(stopped)
                        }
                    },
                    onExportCsv = onExportWorkCsv,
                    onBack = { navigateToTab(0) }
                )
                OrganizerScreen.Options -> SettingsScreen(
                    selectedTheme = selectedTheme,
                    followSystemTheme = followSystemTheme,
                    onThemeChanged = onThemeChanged,
                    onFollowSystemThemeChanged = onFollowSystemThemeChanged,
                    security = security,
                    biometricAvailable = biometricAvailable,
                    onRequestBiometric = onRequestBiometric,
                    onSecurityChanged = onSecurityChanged,
                    onOpenBackup = { backupOpen = true },
                    nickname = nickname,
                    onNicknameChanged = { newNickname ->
                        nickname = newNickname.trim()
                        profile.edit().apply {
                            if (nickname.isBlank()) remove(NICKNAME_KEY).remove(NICKNAME_EXPLICIT_KEY)
                            else putString(NICKNAME_KEY, nickname).putBoolean(NICKNAME_EXPLICIT_KEY, true)
                        }.apply()
                    },
                    openAccountProfile = openNicknameSettings,
                    onAccountProfileOpened = { openNicknameSettings = false },
                    signedInAccount = signedInAccount,
                    accountWorking = accountWorking,
                    accountMessage = accountMessage,
                    onGoogleSignIn = onGoogleSignIn,
                    onSignOut = ::exitProfile,
                    onDeleteAccount = { deleteLocalData ->
                        onDeleteAccount { deleted ->
                            if (deleted && deleteLocalData) {
                                clearLocalData()
                                nickname = ""
                            }
                        }
                    },
                    onDeleteGuestData = { clearLocalData { cleared -> if (cleared) nickname = "" } }
                )
            }
        }
    }
}


private val archiveWriteLocks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()

/** One lock per profile for the whole process, so a remounted screen waits for saves still in flight. */
internal fun archiveWriteLock(profileId: String): Mutex = archiveWriteLocks.computeIfAbsent(profileId) { Mutex() }
