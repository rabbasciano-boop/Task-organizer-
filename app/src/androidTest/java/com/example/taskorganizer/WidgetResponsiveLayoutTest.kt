package com.example.taskorganizer

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Hosts the real widgets (the test host adds 8dp padding per side): small sizes must get the compact layout instead of a clipped progress ring. */
class WidgetResponsiveLayoutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, 7311)

    @Before fun setUp() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        setBinding("grantbind")
        instrumentation.runOnMainSync { host.startListening() }
    }

    @After fun tearDown() {
        instrumentation.runOnMainSync { host.stopListening() }
        try {
            host.deleteHost()
        } finally {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setBinding("revokebind")
        }
    }

    private fun setBinding(action: String) {
        val command = "appwidget $action --package ${context.packageName} --user 0"
        val result = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command)
        ).bufferedReader().use { it.readText() }
        check(result.isBlank()) { result }
    }

    private fun render(provider: Class<*>, widthDp: Float, heightDp: Float): View {
        val id = host.allocateAppWidgetId()
        check(manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, provider))) { "Widget binding not allowed" }
        var view: AppWidgetHostView? = null
        instrumentation.runOnMainSync {
            view = host.createView(context, id, manager.getAppWidgetInfo(id)).apply { updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp))) }
        }
        TaskWidgetUpdater.updateAll(context)
        val deadline = System.currentTimeMillis() + 5_000
        var progress: TextView? = null
        val density = context.resources.displayMetrics.density
        // Keep laying out for a while: the host may first apply a layout chosen before it knew its size.
        val settled = System.currentTimeMillis() + 1_500
        while (System.currentTimeMillis() < deadline) {
            instrumentation.runOnMainSync {
                // A launcher lays the widget out at its cell size; the host view picks the layout from that size.
                view!!.measure(View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((heightDp * density).toInt(), View.MeasureSpec.EXACTLY))
                view!!.layout(0, 0, view!!.measuredWidth, view!!.measuredHeight)
                progress = view!!.findViewById(R.id.widget_progress)
            }
            if (!progress?.text.isNullOrEmpty() && System.currentTimeMillis() > settled) break
            Thread.sleep(100)
        }
        assertNotNull("The widget never received its content", progress?.text?.takeIf { it.isNotEmpty() })
        return view!!
    }

    private fun assertInside(host: View, id: Int) {
        val view = host.findViewById<View>(id)
        var bottom = view.bottom
        var parent = view.parent as View
        while (parent !== host) { bottom += parent.top; parent = parent.parent as View }
        assertTrue("${host.resources.getResourceEntryName(id)} is clipped", bottom <= host.height - host.paddingBottom)
    }

    @Test fun smallWidgetUsesCompactLayoutWhenShort() {
        val compact = render(TaskOrganizerProgressWidgetProvider::class.java, 110f, 110f)
        assertNull(compact.findViewById<View>(R.id.widget_ring))
        assertInside(compact, R.id.widget_summary)
        val full = render(TaskOrganizerProgressWidgetProvider::class.java, 200f, 250f)
        assertNotNull(full.findViewById<View>(R.id.widget_ring))
        assertInside(full, R.id.widget_motto)
    }

    @Test fun mediumWidgetKeepsNextTaskWhenCompact() {
        val compact = render(TaskOrganizerOverviewWidgetProvider::class.java, 250f, 110f)
        assertNull(compact.findViewById<View>(R.id.widget_week_heading))
        assertEquals(View.VISIBLE, compact.findViewById<View>(R.id.widget_next_toggle).visibility)
        assertInside(compact, R.id.widget_summary)
        val full = render(TaskOrganizerOverviewWidgetProvider::class.java, 320f, 220f)
        assertNotNull(full.findViewById<View>(R.id.widget_week_heading))
        assertInside(full, R.id.widget_next_title)
    }
}
