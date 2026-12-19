package com.example.taskorganizer

import android.app.Notification
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class WorkTimerNotificationTest {
    @Test fun liveNotificationShowsChronometerAndAppIconWithoutPrivateNotes() {
        val context = italianContext(InstrumentationRegistry.getInstrumentation().targetContext)
        val start = 1_000_000L
        val timer = WorkTimerAutoStop(start + WORK_TIMER_LIMIT_MILLIS, 10, "Nota riservata", 100L, 2)
        val notification = buildLiveTimerNotification(context, "guest", start, timer, start + 20_000L, 20_100L, 2)
        assertEquals(R.drawable.ic_stat_task_organizer, notification.smallIcon.resId)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(start, notification.`when`)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertFalse(notification.extras.toString().contains("Nota riservata"))
        assertEquals("Termina", notification.actions.single().title.toString())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) assertTrue(notification.actions.single().isAuthenticationRequired)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) assertEquals(WORK_TIMER_LIMIT_MILLIS - 20_000L, notification.timeoutAfter)
    }

    @Test fun oldTimerWithoutSavedDraftDoesNotOfferStopAction() {
        val context = italianContext(InstrumentationRegistry.getInstrumentation().targetContext)
        val notification = buildLiveTimerNotification(context, "guest", 1_000_000L, null, 1_020_000L, 20_000L, null)
        assertTrue(notification.actions.isNullOrEmpty())
    }

    @Test fun liveNotificationHasNoStopActionWhileThePinIsSet() {
        val context = italianContext(InstrumentationRegistry.getInstrumentation().targetContext)
        val security = AppSecurity(context)
        val hadPin = security.hasPin()
        val start = 1_000_000L
        val timer = WorkTimerAutoStop(start + WORK_TIMER_LIMIT_MILLIS, 10, "", 100L, 2)
        try {
            security.setPin("482915")
            assertTrue(buildLiveTimerNotification(context, "guest", start, timer, start + 20_000L, 20_100L, 2).actions.isNullOrEmpty())
        } finally {
            security.clear()
            if (hadPin) security.setPin("482915")
        }
    }
}
