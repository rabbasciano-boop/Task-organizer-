package com.example.taskorganizer

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun taskDurationText(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.task_duration_short, minutes)
    minutes % 60 == 0 -> stringResource(R.string.task_duration_hour, minutes / 60)
    else -> stringResource(R.string.task_duration_full, minutes / 60, minutes % 60)
}

@Composable
internal fun ExpandedTaskDetails(
    task: OrganizerTask, title: Color, muted: Color,
    onToggleSubtask: (String, Boolean) -> Unit
) {
    val locale = organizerLocale(LocalResources.current.configuration.locales[0])
    val day = runCatching { taskDayLabel(LocalDate.parse(task.date), locale) }.getOrDefault(task.date)
    val timeLabel = formatTimeRange(task) ?: stringResource(R.string.home_card_no_time_titlecase)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        HorizontalDivider(color = muted.copy(alpha = .25f))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_nav_calendar), null, Modifier.size(17.dp), tint = title)
                Spacer(Modifier.width(6.dp))
                Text("$day · $timeLabel", color = title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            taskDurationMinutes(task.time, task.endTime)?.let {
                Text(taskDurationText(it), color = title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (task.reminderEnabled && !task.completed && task.time != null) {
            NextTaskReminder(task, title, locale)
        }
        if (task.subtasks.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.subtasks_title), Modifier.weight(1f), color = title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtaskCount(task.subtasks).orEmpty(), color = title, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(title.copy(alpha = .09f), RoundedCornerShape(16.dp)).padding(horizontal = 9.dp, vertical = 3.dp))
            }
            Column {
                task.subtasks.forEach { step ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home_step_${step.id}")
                            .toggleable(value = step.done, role = Role.Checkbox, onValueChange = { onToggleSubtask(step.id, it) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = step.done, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = title, uncheckedColor = muted,
                                checkmarkColor = if (title.luminance() > .18f) Color.Black else Color.White))
                        Spacer(Modifier.width(10.dp))
                        Text(step.title, color = if (step.done) muted else title, modifier = Modifier.weight(1f),
                            textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None)
                    }
                }
            }
        }
        HorizontalDivider(color = muted.copy(alpha = .25f))
    }
}

private fun alertsEnabled(context: Context, alarm: Boolean): Boolean {
    if (!TaskReminderScheduler.notificationsAllowed(context)) return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
    val channel = if (alarm) TaskReminderScheduler.alarmChannelId(context.getSystemService(NotificationManager::class.java)) else TaskReminderScheduler.REMINDER_CHANNEL
    return context.getSystemService(NotificationManager::class.java).getNotificationChannel(channel)?.importance !=
        NotificationManager.IMPORTANCE_NONE
}

@Composable
private fun NextTaskReminder(task: OrganizerTask, title: Color, locale: Locale) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val snoozes by TaskReminderScheduler.snoozes.collectAsState()
    val snooze = snoozes[LocalProfiles.currentId() to task.id]
    var next by remember(task, snooze) { mutableStateOf<Long?>(null) }
    var enabled by remember(task) { mutableStateOf(true) }
    LaunchedEffect(owner, task, snooze) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            enabled = alertsEnabled(context, task.alarmEnabled)
            while (true) {
                val now = System.currentTimeMillis()
                val trigger = task.nextTaskReminder(now, ZoneId.systemDefault(), snooze)
                next = trigger
                if (trigger == null) break
                delay((trigger - now).coerceIn(1L, 60_000L))
            }
        }
    }
    val moment = next?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) } ?: return
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier.fillMaxWidth().background(title.copy(alpha = .055f), shape)
            .border(1.dp, title.copy(alpha = .18f), shape).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(painterResource(R.drawable.ic_task_bell), null, Modifier.size(20.dp), tint = title)
        Column {
            Text(stringResource(if (!enabled) R.string.task_notifications_disabled else if (task.alarmEnabled)
                R.string.task_next_alarm else R.string.task_next_reminder), color = title, fontSize = 12.sp)
            val date = taskDayLabel(moment.toLocalDate(), locale).replaceFirstChar { it.titlecase(locale) }
            Text(stringResource(R.string.task_alert_at, date, moment.format(DateTimeFormatter.ofPattern("HH:mm", locale))),
                color = title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
