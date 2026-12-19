package com.example.taskorganizer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object TaskReminderScheduler {
    internal const val REMINDER_CHANNEL = "task_reminders"
    private const val OLD_ALARM_CHANNEL = "task_alarm_reminders"
    private const val ALARM_CHANNEL = "task_alarm_reminders_v2"
    private val alarmPattern = longArrayOf(0, 500, 250, 500, 250, 700)

    internal fun alarmChannelId(manager: NotificationManager): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return ALARM_CHANNEL
        if (manager.getNotificationChannel(ALARM_CHANNEL) != null) return ALARM_CHANNEL
        val old = manager.getNotificationChannel(OLD_ALARM_CHANNEL) ?: return ALARM_CHANNEL
        // Android freezes channel sounds. Only replace the unchanged original defaults.
        val unchanged = old.importance == NotificationManager.IMPORTANCE_HIGH &&
            old.sound != null && (old.sound == RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ||
                (Build.VERSION.SDK_INT >= 30 && old.audioAttributes?.usage == AudioAttributes.USAGE_ALARM)) &&
            old.shouldVibrate() && alarmPattern.contentEquals(old.vibrationPattern) &&
            !old.canBypassDnd() && !old.shouldShowLights() && old.canShowBadge() &&
            (Build.VERSION.SDK_INT < 30 || !old.hasUserSetSound()) &&
            (Build.VERSION.SDK_INT < 29 || !old.hasUserSetImportance())
        return if (unchanged && runCatching {
            manager.activeNotifications.none { it.notification.channelId == OLD_ALARM_CHANNEL }
        }.getOrDefault(false))
            ALARM_CHANNEL else OLD_ALARM_CHANNEL
    }
    internal const val SUGGESTIONS_CHANNEL = "organizer_suggestions_v1"
    private const val ACTION_REMINDER = "com.example.taskorganizer.REMINDER"
    private const val EXTRA_TASK_ID = "task_id"
    private const val EXTRA_INDEX = "reminder_index"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_TIME = "time"
    private const val EXTRA_TASK_START = "task_start"
    private const val EXTRA_ALARM = "alarm"
    private const val EXTRA_PROFILE = "profile_id"
    private const val EXTRA_SNOOZE_COUNT = "snooze_count"
    private const val EXTRA_DAY_BEFORE = "day_before"
    private const val EXTRA_DEFERRED_AT = "deferred_at"
    private const val EXTRA_LOCAL_TRIGGER = "deferred_local"
    internal const val SNOOZE_INDEX = 48
    internal const val DEFERRED_INDEX = 49

    // Display-only hint for the short, non-persistent snooze. Never store titles or change alarm delivery.
    private val pendingSnoozes = MutableStateFlow<Map<Pair<String, String>, Long>>(emptyMap())
    internal val snoozes = pendingSnoozes.asStateFlow()

    /**
     * Schedules the requested reminders and always keeps the final, most useful alert.
     * Returns false when Android refused some of them, for example at its limit of 500 alarms per app.
     */
    fun schedule(context: Context, task: OrganizerTask, profileId: String = LocalProfiles.currentId()): Boolean {
        cancel(context, task.id, profileId)
        if (LocalProfiles.currentId() != profileId) return true
        if (task.deletedAt > 0L || !task.reminderEnabled || task.completed || task.time == null) return true
        val taskMoment = TomorrowReminderTiming.taskStart(task) ?: return true
        val zone = ZoneId.systemDefault()
        val taskStartAt = taskMoment.atZone(zone).toInstant().toEpochMilli()
        val deferredAt = TomorrowReminderTiming.savedTriggerAt(task, taskMoment, zone)
        val triggerTimes = TomorrowReminderTiming.regularTriggers(taskStartAt, deferredAt, task.reminderMinutesBefore, task.reminderRepeatMinutes)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val exactAllowed = canUseExactAlarms(alarmManager)
        val regularRegistered = ReminderTiming.registerNearestFirst(triggerTimes, now) { index, triggerAt ->
            // Keep the final user-selected reminder precise when Android allows it;
            // intermediate repetitions remain inexact to limit battery use.
            val useExactAlarm = ReminderTiming.useExactForReminder(index, triggerTimes.lastIndex, exactAllowed)
            registerAlarm(alarmManager, useExactAlarm, triggerAt, reminderIntent(context, task, index, taskStartAt, profileId))
        }
        val deferredRegistered = deferredAt == null || deferredAt <= now ||
            registerAlarm(alarmManager, exactAllowed, deferredAt, reminderIntent(context, task, DEFERRED_INDEX, taskStartAt, profileId, deferredAt = deferredAt))
        return regularRegistered && deferredRegistered
    }

    /**
     * Android refuses an alarm once the app already holds 500 of them, and an exact alarm without
     * the permission. There is nothing to retry here, so the caller is told instead of the app crashing.
     */
    private fun registerAlarm(alarms: AlarmManager, exact: Boolean, triggerAt: Long, pending: PendingIntent): Boolean = try {
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        true
    } catch (error: RuntimeException) {
        Log.w("TaskReminder", "Reminder refused by the system", error)
        false
    }

    /** Cancels only PendingIntents that already exist. */
    fun cancel(context: Context, task: OrganizerTask, profileId: String = LocalProfiles.currentId()) = cancel(context, task.id, profileId)

    /** Cancels all reminders identified by one task id. */
    fun cancel(context: Context, taskId: String, profileId: String = LocalProfiles.currentId()) {
        pendingSnoozes.update { if (it.isEmpty()) it else it - (profileId to taskId) }
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        for (index in 0..DEFERRED_INDEX) {
            existingReminderIntent(context, taskId, index, profileId)?.let { pendingIntent ->
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    internal fun scheduleSnooze(context: Context, task: OrganizerTask, profileId: String, count: Int, now: Long) {
        if (!LocalProfiles.mayAccess(profileId, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return
        val startAt = TomorrowReminderTiming.taskStart(task)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: return
        val pending = reminderIntent(context, task, SNOOZE_INDEX, startAt, profileId, count)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val triggerAt = snoozeTriggerAt(now)
        if (canUseExactAlarms(alarms)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        // Snoozes are intentionally not persisted across a phone reboot.
        pendingSnoozes.update { it.filterValues { at -> at > now } + ((profileId to task.id) to triggerAt) }
    }

    fun rescheduleAll(context: Context) {
        val profileId = LocalProfiles.currentId()
        val tasks = EncryptedTaskStore(context, profileId = profileId).load().tasks
        try {
            // Nearest first: when Android's alarm limit is reached, the farthest reminders are the ones left out.
            TomorrowReminderTiming.byFirstReminder(tasks, ZoneId.systemDefault()).forEach { schedule(context, it, profileId) }
            BackupReminder.schedule(context, profileId)
        } finally {
            WorkTimerAutoStopScheduler.synchronize(context, profileId)
        }
    }

    @Synchronized
    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL, context.getString(R.string.notification_reminder_channel), manager.getNotificationChannel(REMINDER_CHANNEL)?.importance ?: NotificationManager.IMPORTANCE_HIGH)
        )
        val alarmId = alarmChannelId(manager)
        val alarmChannel = NotificationChannel(alarmId, context.getString(R.string.notification_alarm_channel), manager.getNotificationChannel(alarmId)?.importance ?: NotificationManager.IMPORTANCE_HIGH).apply {
            description = context.getString(R.string.notification_alarm_description)
            enableVibration(true)
            vibrationPattern = alarmPattern
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            )
        }
        manager.createNotificationChannel(alarmChannel)
        if (alarmId == ALARM_CHANNEL && manager.getNotificationChannel(OLD_ALARM_CHANNEL) != null) {
            manager.deleteNotificationChannel(OLD_ALARM_CHANNEL)
        }
        val suggestionImportance = manager.getNotificationChannel(SUGGESTIONS_CHANNEL)?.importance
            ?: if (manager.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) {
                NotificationManager.IMPORTANCE_NONE
            } else NotificationManager.IMPORTANCE_DEFAULT
        manager.createNotificationChannel(NotificationChannel(SUGGESTIONS_CHANNEL, context.getString(R.string.suggestions_channel), suggestionImportance))
        manager.deleteNotificationChannel("optional_inactivity_reminders")
        manager.deleteNotificationChannel("optional_routine_notices")
    }

    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return permissionGranted && manager.areNotificationsEnabled()
    }

    fun canUseExactAlarms(context: Context): Boolean = canUseExactAlarms(context.getSystemService(AlarmManager::class.java))

    private fun canUseExactAlarms(alarmManager: AlarmManager): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun reminderIntent(
        context: Context,
        task: OrganizerTask,
        index: Int,
        taskStartAt: Long,
        profileId: String,
        snoozeCount: Int = 0,
        deferredAt: Long = 0
    ): PendingIntent {
        val intent = reminderBroadcastIntent(context, task.id, index, profileId)
            .putExtra(EXTRA_TITLE, task.title)
            .putExtra(EXTRA_TIME, task.time)
            .putExtra(EXTRA_TASK_START, taskStartAt)
            .putExtra(EXTRA_ALARM, task.alarmEnabled)
            .putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            .putExtra(EXTRA_DAY_BEFORE, task.reminderMinutesBefore == TomorrowReminderTiming.DAY_BEFORE_MINUTES)
            .putExtra(EXTRA_DEFERRED_AT, deferredAt)
        if (index == DEFERRED_INDEX) intent.putExtra(EXTRA_LOCAL_TRIGGER, TomorrowReminderTiming.localKey(task))
        // Il request code combina l'ID della task con l'indice per evitare collisioni
        // tra PendingIntent di task diverse con lo stesso indice di promemoria.
        return PendingIntent.getBroadcast(context, reminderRequestCode(task.id, index), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun existingReminderIntent(context: Context, taskId: String, index: Int, profileId: String): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            reminderRequestCode(taskId, index),
            reminderBroadcastIntent(context, taskId, index, profileId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

    /** Combina l'hash dell'ID task con l'indice per garantire unicità del request code. */
    private fun reminderRequestCode(taskId: String, index: Int): Int =
        (taskId.hashCode() * 31 + index) and Int.MAX_VALUE

    private fun reminderBroadcastIntent(context: Context, taskId: String, index: Int, profileId: String): Intent =
        Intent(context, TaskReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .setData(android.net.Uri.parse("taskorganizer://reminder/$profileId/$taskId/$index"))
            .putExtra(EXTRA_TASK_ID, taskId)
            .putExtra(EXTRA_INDEX, index)
            .putExtra(EXTRA_PROFILE, profileId)

    internal fun taskId(intent: Intent) = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
    internal fun reminderIndex(intent: Intent) = intent.getIntExtra(EXTRA_INDEX, 0)
    internal fun title(intent: Intent) = intent.getStringExtra(EXTRA_TITLE).orEmpty()
    internal fun time(intent: Intent) = intent.getStringExtra(EXTRA_TIME).orEmpty()
    internal fun taskStartAt(intent: Intent) = intent.getLongExtra(EXTRA_TASK_START, 0L)
    internal fun isAlarm(intent: Intent) = intent.getBooleanExtra(EXTRA_ALARM, false)
    internal fun profileId(intent: Intent) = intent.getStringExtra(EXTRA_PROFILE).orEmpty()
    internal fun snoozeCount(intent: Intent) = intent.getIntExtra(EXTRA_SNOOZE_COUNT, 0)
    internal fun isDayBeforeReminder(intent: Intent) = intent.getBooleanExtra(EXTRA_DAY_BEFORE, false)
    internal fun deferredAt(intent: Intent) = intent.getLongExtra(EXTRA_DEFERRED_AT, 0L)
    internal fun localTrigger(intent: Intent) = intent.getStringExtra(EXTRA_LOCAL_TRIGGER)
    internal fun refreshStart(intent: Intent, millis: Long) { intent.putExtra(EXTRA_TASK_START, millis) }
    internal fun isForCurrentProfile(intent: Intent): Boolean =
        LocalProfiles.mayAccess(intent.getStringExtra(EXTRA_PROFILE), LocalProfiles.currentId(), LocalProfiles.isSwitching())

}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val index = TaskReminderScheduler.reminderIndex(intent)
        val pendingResult = goAsync()
        Thread {
            try {
                if (!TaskReminderScheduler.isForCurrentProfile(intent)) return@Thread
                val current = try {
                    val store = EncryptedTaskStore(context.applicationContext, profileId = TaskReminderScheduler.profileId(intent))
                    if (store.hasArchive()) store.load().tasks.firstOrNull { it.id == TaskReminderScheduler.taskId(intent) } else null
                } catch (error: Exception) {
                    if (index == TaskReminderScheduler.SNOOZE_INDEX || index == TaskReminderScheduler.DEFERRED_INDEX) throw error
                    // An unreadable archive must not silence the reminders the person chose.
                    android.util.Log.e("TaskReminder", "Could not verify reminder", error)
                    show(context, intent)
                    return@Thread
                }
                // Alarms can outlive their task, for example after starting over from an unreadable archive.
                if (current == null || current.completed || current.deletedAt != 0L || !current.reminderEnabled || current.time == null) return@Thread
                if (index == TaskReminderScheduler.DEFERRED_INDEX) {
                    val start = TomorrowReminderTiming.taskStart(current) ?: return@Thread
                    val zone = ZoneId.systemDefault()
                    val saved = TomorrowReminderTiming.savedTriggerAt(current, start, zone) ?: return@Thread
                    val key = TaskReminderScheduler.localTrigger(intent)
                    if (key == null) {
                        if (saved != TaskReminderScheduler.deferredAt(intent)) return@Thread
                    } else if (key != TomorrowReminderTiming.localKey(current)) return@Thread
                    if (saved > System.currentTimeMillis()) {
                        TaskReminderScheduler.schedule(context, current, TaskReminderScheduler.profileId(intent))
                        return@Thread
                    }
                    TaskReminderScheduler.refreshStart(intent, start.atZone(zone).toInstant().toEpochMilli())
                }
                show(context, intent)
            } catch (error: Exception) {
                android.util.Log.e("TaskReminder", "Could not deliver reminder", error)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    private fun show(context: Context, intent: Intent) {
        if (!TaskReminderScheduler.isForCurrentProfile(intent)) return
        if (!TaskReminderScheduler.notificationsAllowed(context)) return
        TaskReminderScheduler.ensureNotificationChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val isAlarm = TaskReminderScheduler.isAlarm(intent)
        val channelId = if (isAlarm) TaskReminderScheduler.alarmChannelId(manager) else TaskReminderScheduler.REMINDER_CHANNEL
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val publicVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, channelId) else Notification.Builder(context)
        publicVersion
            .setSmallIcon(R.drawable.ic_stat_task_organizer)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notification_public_reminder))

        val message = ReminderTiming.notificationText(TaskReminderScheduler.taskStartAt(intent), System.currentTimeMillis(), TaskReminderScheduler.title(intent), AndroidReminderText(context))
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, channelId) else Notification.Builder(context)
        val notificationDefaults = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> 0
            isAlarm -> Notification.DEFAULT_VIBRATE
            else -> Notification.DEFAULT_SOUND
        }
        if (isAlarm && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder
                .setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
        }
        builder
            .setSmallIcon(R.drawable.ic_stat_task_organizer)
            .setContentTitle(context.getString(if (isAlarm) R.string.notification_important_reminder else R.string.notification_task_reminder))
            .setContentText(context.getString(R.string.notification_message_time, message, TaskReminderScheduler.time(intent)))
            .setStyle(Notification.BigTextStyle().bigText(context.getString(R.string.notification_message_time, message, TaskReminderScheduler.time(intent))))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion.build())
            .setCategory(if (isAlarm) Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
            .setDefaults(notificationDefaults)
        ReminderNotificationActions.add(context, builder, intent)
        val notification = builder.build()
        manager.notify(TaskReminderScheduler.taskId(intent), TaskReminderScheduler.reminderIndex(intent), notification)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Verifica che l'azione ricevuta sia attesa: protegge da intent spoofing
        val action = intent.action ?: return
        val expected = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED,
            // ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED è API 31+; usiamo la stringa letterale
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
        if (action !in expected) return
        val pendingResult = goAsync()
        Thread {
            try {
                LocalProfiles.clearUnscopedNotificationsOnce(context.applicationContext)
                TaskReminderScheduler.rescheduleAll(context.applicationContext)
            } catch (_: Exception) {
                // The encrypted archive remains untouched; recovery is available when the app opens.
                runCatching { BackupReminder.retryAfterFailure(context.applicationContext, LocalProfiles.currentId()) }
            } finally {
                runCatching { InactivityNotifications.reschedule(context.applicationContext) }
                runCatching { RoutineNotifications.rescheduleAll(context.applicationContext) }
                pendingResult.finish()
            }
        }.start()
    }
}
