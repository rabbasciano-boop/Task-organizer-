package com.example.taskorganizer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.KeyguardManager
import android.os.SystemClock
import android.util.Log
import java.time.ZoneId

internal const val WORK_TIMER_STOP_ACTION = "com.example.taskorganizer.STOP_WORK_TIMER"
internal const val WORK_TIMER_STOP_PROFILE = "stop_work_timer_profile"
internal const val WORK_TIMER_STOP_START = "stop_work_timer_start"

/** Returns null for an old action or when less than a minute has elapsed. */
internal fun stopWorkTimerFromNotification(archive: TaskArchive, expectedStart: Long, wallNow: Long, elapsedNow: Long, bootCount: Int?, zone: ZoneId): TaskArchive? {
    if (archive.activeWorkTimerStartedAt != expectedStart) return null
    val timer = archive.activeWorkTimerAutoStop ?: return null
    val elapsed = liveTimerElapsed(expectedStart, timer, wallNow, elapsedNow, bootCount)
    if (elapsed < 60_000L) return null
    val entries = timerWorkEntriesForElapsed(expectedStart, elapsed, timer, zone, autoStopped = elapsed >= WORK_TIMER_LIMIT_MILLIS)
    if (entries.isEmpty()) return null
    val existingIds = archive.workLogEntries.mapTo(mutableSetOf()) { it.id }
    return archive.copy(workLogEntries = archive.workLogEntries + entries.filterNot { it.id in existingIds }, activeWorkTimerStartedAt = null, activeWorkTimerAutoStop = null)
}

class WorkTimerStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WORK_TIMER_STOP_ACTION) return
        if (context.getSystemService(KeyguardManager::class.java).isDeviceLocked) return
        if (AppSecurity(context).hasPin()) return
        val profile = intent.getStringExtra(WORK_TIMER_STOP_PROFILE).orEmpty()
        val startedAt = intent.getLongExtra(WORK_TIMER_STOP_START, 0L)
        if (startedAt <= 0L || !LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return
        val result = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                val store = EncryptedTaskStore(appContext, profileId = profile)
                var tooShort = false
                val saved = store.updateIf { archive ->
                    if (!LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return@updateIf null
                    val timer = archive.activeWorkTimerAutoStop
                    if (archive.activeWorkTimerStartedAt == startedAt && timer != null) {
                        tooShort = liveTimerElapsed(startedAt, timer, System.currentTimeMillis(), SystemClock.elapsedRealtime(), WorkTimerAutoStopScheduler.currentBootCount(appContext)) < 60_000L
                    }
                    stopWorkTimerFromNotification(archive, startedAt, System.currentTimeMillis(), SystemClock.elapsedRealtime(), WorkTimerAutoStopScheduler.currentBootCount(appContext), ZoneId.systemDefault())
                }
                if (saved != null) {
                    WorkTimerNotification.dismiss(appContext, profile)
                    runCatching { WorkTimerAutoStopScheduler.cancel(appContext, profile, startedAt) }
                    runCatching { appContext.sendBroadcast(Intent(ACTION_ARCHIVE_CHANGED).setPackage(appContext.packageName).putExtra(EXTRA_CHANGED_PROFILE, profile)) }
                    WorkTimerNotification.showResult(appContext, profile, saved = true)
                } else if (tooShort) {
                    showErrorIfStillActive(appContext, store, profile, startedAt, R.string.work_timer_live_too_short)
                }
            } catch (error: Exception) {
                Log.e("WorkTimerStop", "Unable to save work timer", error)
                runCatching { showErrorIfStillActive(appContext, EncryptedTaskStore(appContext, profileId = profile), profile, startedAt, R.string.work_timer_live_save_failed) }
                WorkTimerNotification.showResult(appContext, profile, saved = false)
            } finally { result.finish() }
        }.start()
    }

    private fun showErrorIfStillActive(context: Context, store: EncryptedTaskStore, profile: String, startedAt: Long, message: Int) {
        if (!LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return
        val archive = store.load()
        if (archive.activeWorkTimerStartedAt == startedAt) WorkTimerNotification.show(context, profile, startedAt, archive.activeWorkTimerAutoStop, context.getString(message))
    }
}
