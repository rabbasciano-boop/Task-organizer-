package com.example.taskorganizer

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class StaleReminderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @Test fun onlyAReminderWhoseTaskStillExistsIsShown() {
        val profile = LocalProfiles.currentId()
        val store = EncryptedTaskStore(context, profileId = profile)
        val kept = OrganizerTask(id = UUID.randomUUID().toString(), title = "Kept", date = LocalDate.now().plusDays(1).toString(), time = "12:00")
        val goneId = UUID.randomUUID().toString()
        fun send(taskId: String) = context.sendBroadcast(
            Intent(context, TaskReminderReceiver::class.java)
                .setAction("com.example.taskorganizer.REMINDER")
                .setData(Uri.parse("taskorganizer://reminder/$profile/$taskId/0"))
                .putExtra("task_id", taskId).putExtra("reminder_index", 0).putExtra("profile_id", profile)
                .putExtra("title", "Test").putExtra("time", "12:00")
        )
        fun shown(taskId: String) = manager.activeNotifications.count { it.tag == taskId }
        store.update { it.copy(tasks = it.tasks + kept) }
        try {
            send(goneId)
            send(kept.id)
            val deadline = SystemClock.elapsedRealtime() + 10_000
            while (shown(kept.id) == 0 && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            SystemClock.sleep(500)
            assertEquals("existing task", 1, shown(kept.id))
            assertEquals("removed task", 0, shown(goneId))
        } finally {
            manager.cancel(kept.id, 0)
            manager.cancel(goneId, 0)
            store.update { archive -> archive.copy(tasks = archive.tasks.filterNot { it.id == kept.id }) }
        }
    }
}
