package com.example.taskorganizer

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationChannelsTest {
    @Test fun registersReminderAlarmAndSuggestionsChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        val fresh = manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)) == null
        TaskReminderScheduler.ensureNotificationChannels(context)
        if (fresh) assertEquals(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI,
            manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)).sound)
        assertNotNull(manager.getNotificationChannel(TaskReminderScheduler.REMINDER_CHANNEL))
        assertNotNull(manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)))
        assertNotNull(manager.getNotificationChannel(TaskReminderScheduler.SUGGESTIONS_CHANNEL))
        assertNull(manager.getNotificationChannel("optional_inactivity_reminders"))
        assertNull(manager.getNotificationChannel("optional_routine_notices"))
        val existingSound = manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)).sound
        val existingImportance = manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)).importance
        val suggestionsImportance = manager.getNotificationChannel(TaskReminderScheduler.SUGGESTIONS_CHANNEL).importance
        TaskReminderScheduler.ensureNotificationChannels(context)
        assertEquals(existingSound, manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)).sound)
        assertEquals(existingImportance, manager.getNotificationChannel(TaskReminderScheduler.alarmChannelId(manager)).importance)
        assertEquals(suggestionsImportance, manager.getNotificationChannel(TaskReminderScheduler.SUGGESTIONS_CHANNEL).importance)
    }
}
