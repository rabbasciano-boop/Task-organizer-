package com.example.taskorganizer

import android.app.NotificationManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat

internal fun liveTimerElapsed(startedAt: Long, timer: WorkTimerAutoStop?, nowWall: Long, nowElapsed: Long, bootCount: Int?): Long =
    if (timer == null) (nowWall - startedAt).coerceAtLeast(0L)
    else WORK_TIMER_LIMIT_MILLIS - workTimerRemaining(timer, nowWall, nowElapsed, bootCount)

internal fun buildLiveTimerNotification(context: Context, profile: String, startedAt: Long, timer: WorkTimerAutoStop?, now: Long, elapsedRealtime: Long, bootCount: Int?, message: String? = null): Notification {
    val elapsed = liveTimerElapsed(startedAt, timer, now, elapsedRealtime, bootCount)
    val remaining = timer?.let { WORK_TIMER_LIMIT_MILLIS - elapsed }
    val intent = Intent(context, MainActivity::class.java)
        .setData(Uri.parse("taskorganizer://work-timer-notification"))
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val builder = NotificationCompat.Builder(context, TaskReminderScheduler.REMINDER_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_task_organizer)
        .setContentTitle(context.getString(R.string.work_timer_live_notification_title))
        .setContentText(message ?: context.getString(R.string.work_timer_live_notification_body))
        .setWhen(now - elapsed)
        .setShowWhen(true)
        .setUsesChronometer(true)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setContentIntent(open)
    // With a PIN, the timer is stopped from the app instead of the notification.
    if (timer != null && !AppSecurity(context).hasPin()) {
        val stop = Intent(context, WorkTimerStopReceiver::class.java)
            .setAction(WORK_TIMER_STOP_ACTION)
            .setData(Uri.Builder().scheme("taskorganizer").authority("stop-work-timer").appendPath(profile).appendPath(startedAt.toString()).build())
            .putExtra(WORK_TIMER_STOP_PROFILE, profile).putExtra(WORK_TIMER_STOP_START, startedAt)
        val pending = PendingIntent.getBroadcast(context, 0, stop, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        builder.addAction(NotificationCompat.Action.Builder(0, context.getString(R.string.work_timer_live_stop), pending)
            .setAuthenticationRequired(true).build())
    }
    if (remaining != null) builder.setTimeoutAfter(remaining.coerceAtLeast(1L))
    return builder.build()
}

/** The clock is rendered by Android; it does not update the archive every second. */
internal object WorkTimerNotification {
    private const val ID = 99351

    fun show(context: Context, profile: String, startedAt: Long, timer: WorkTimerAutoStop?, message: String? = null) {
        if (!LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return
        if (!TaskReminderScheduler.notificationsAllowed(context)) return
        try {
            TaskReminderScheduler.ensureNotificationChannels(context)
            val now = System.currentTimeMillis()
            val notification = buildLiveTimerNotification(context, profile, startedAt, timer, now, SystemClock.elapsedRealtime(), WorkTimerAutoStopScheduler.currentBootCount(context), message)
            if (LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) {
                context.getSystemService(NotificationManager::class.java).notify(profile, ID, notification)
            }
        } catch (error: Exception) {
            // The timer must remain safely saved even when Android cannot display a notification.
            Log.w("WorkTimerNotification", "Unable to display timer", error)
        }
    }

    fun dismiss(context: Context, profile: String) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(profile, ID) }
            .onFailure { Log.w("WorkTimerNotification", "Unable to remove timer notification", it) }
    }

    fun showResult(context: Context, profile: String, saved: Boolean) {
        if (!LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching()) || !TaskReminderScheduler.notificationsAllowed(context)) return
        runCatching {
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context, TaskReminderScheduler.REMINDER_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_task_organizer)
                .setContentTitle(context.getString(if (saved) R.string.work_timer_live_saved_title else R.string.work_timer_live_notification_title))
                .setContentText(context.getString(if (saved) R.string.work_timer_live_saved_body else R.string.work_timer_live_save_failed))
                .setSilent(true).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(open).build()
            context.getSystemService(NotificationManager::class.java).notify(profile, 99352, notification)
        }.onFailure { Log.w("WorkTimerNotification", "Unable to show saved result", it) }
    }
}
