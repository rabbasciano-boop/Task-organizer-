package com.example.taskorganizer

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class TomorrowReminderRequest(val profileId: String, val taskId: String, val originalStart: Long) {
    fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION)
            .setData(Uri.Builder().scheme("taskorganizer").authority("reminder-tomorrow")
                .appendPath(profileId).appendPath(taskId).appendPath(originalStart.toString()).build())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    fun isCurrentProfile(): Boolean = LocalProfiles.mayAccess(profileId, LocalProfiles.currentId(), LocalProfiles.isSwitching())

    fun resolveStart(task: OrganizerTask, zone: ZoneId): LocalDateTime? {
        if (task.id != taskId || task.completed || task.deletedAt != 0L || !task.reminderEnabled ||
            task.reminderMinutesBefore != TomorrowReminderTiming.DAY_BEFORE_MINUTES
        ) return null
        return TomorrowReminderTiming.taskStart(task)?.takeIf { it.atZone(zone).toInstant().toEpochMilli() == originalStart }
    }

    companion object {
        private const val ACTION = "com.example.taskorganizer.REMIND_TOMORROW"

        fun from(intent: Intent): TomorrowReminderRequest? {
            val uri = intent.data ?: return null
            if (intent.action != ACTION || uri.scheme != "taskorganizer" || uri.authority != "reminder-tomorrow") return null
            val parts = uri.pathSegments
            if (parts.size != 3 || parts.any { it.isBlank() }) return null
            val start = parts[2].toLongOrNull()?.takeIf { it > 0L } ?: return null
            return TomorrowReminderRequest(parts[0], parts[1], start)
        }
    }
}

/** Null when nothing was saved; false when the time was saved but Android refused the alarm. */
private fun saveTomorrowReminder(context: Context, request: TomorrowReminderRequest, chosen: LocalTime): Boolean? {
    if (!request.isCurrentProfile()) return null
    val zone = ZoneId.systemDefault()
    val store = EncryptedTaskStore(context, profileId = request.profileId)
    val saved = store.updateIf { archive ->
        if (!request.isCurrentProfile()) return@updateIf null
        val task = archive.tasks.firstOrNull { it.id == request.taskId } ?: return@updateIf null
        val start = request.resolveStart(task, zone) ?: return@updateIf null
        val triggerAt = TomorrowReminderTiming.triggerAt(start, chosen, zone) ?: return@updateIf null
        if (triggerAt <= System.currentTimeMillis()) return@updateIf null
        archive.copy(tasks = archive.tasks.map { if (it.id == task.id) it.copy(reminderDeferredTime = chosen.toString()) else it })
    } ?: return null
    var scheduled = true
    if (request.isCurrentProfile()) {
        scheduled = TaskReminderScheduler.schedule(context, saved.tasks.first { it.id == request.taskId }, request.profileId)
        // Without a new alarm, the notification on screen is the only reminder left.
        if (scheduled) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            for (index in 0..TaskReminderScheduler.DEFERRED_INDEX) notifications.cancel(request.taskId, index)
        }
        context.sendBroadcast(Intent(ACTION_ARCHIVE_CHANGED).setPackage(context.packageName).putExtra(EXTRA_CHANGED_PROFILE, request.profileId))
    }
    return scheduled
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TomorrowReminderDialog(request: TomorrowReminderRequest, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()
    var start by remember(request) { mutableStateOf<LocalDateTime?>(null) }
    var saving by remember(request) { mutableStateOf(false) }
    var saveFailed by remember(request) { mutableStateOf(false) }
    LaunchedEffect(request) {
        val event = withContext(Dispatchers.IO) {
            if (!request.isCurrentProfile() || request.originalStart <= System.currentTimeMillis()) null
            else runCatching {
                val store = EncryptedTaskStore(context, profileId = request.profileId)
                store.load().tasks.firstOrNull { it.id == request.taskId }?.let { request.resolveStart(it, zone) }
            }.getOrNull()
        }
        if (event != null && request.isCurrentProfile()) start = event
        else {
            Toast.makeText(context, R.string.reminder_tomorrow_unavailable, Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    val event = start ?: return
    val initial = minOf(LocalTime.of(9, 0), event.toLocalTime())
    val picker = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    val chosen = LocalTime.of(picker.hour, picker.minute)
    val valid = (TomorrowReminderTiming.triggerAt(event, chosen, zone) ?: 0L) > System.currentTimeMillis()
    val locale = organizerLocale(LocalConfiguration.current.locales[0])
    val date = event.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val eventTime = event.format(DateTimeFormatter.ofPattern("HH:mm", locale))
    val savedMessage = stringResource(R.string.reminder_tomorrow_saved, chosen.toString())
    val unscheduledMessage = stringResource(R.string.quick_saved_no_reminder)

    AlertDialog(
        onDismissRequest = { if (!saving) onClose() },
        containerColor = CardBlue,
        title = { Text(stringResource(R.string.reminder_tomorrow_title), color = MainText) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.reminder_tomorrow_choose_time, date, eventTime), color = SoftText)
                TimePicker(state = picker)
                if (!valid) Text(stringResource(R.string.reminder_tomorrow_invalid_time), color = Danger)
                else if (saveFailed) Text(stringResource(R.string.reminder_tomorrow_save_error), color = Danger)
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = {
                saving = true
                saveFailed = false
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { saveTomorrowReminder(context.applicationContext, request, chosen) }.getOrNull()
                    }
                    saving = false
                    if (saved != null) {
                        Toast.makeText(context, if (saved) savedMessage else unscheduledMessage, if (saved) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                        onClose()
                    } else saveFailed = true
                }
            }) { Text(stringResource(R.string.task_editor_conferma), color = Gold) }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onClose) { Text(stringResource(R.string.cancel), color = SoftText) }
        }
    )
}
