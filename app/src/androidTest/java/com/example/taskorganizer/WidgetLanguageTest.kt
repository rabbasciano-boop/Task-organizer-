package com.example.taskorganizer

import android.content.Context
import android.content.res.Configuration
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import android.view.View
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLanguageTest {
    @Test fun decorativeWidgetImagesAreHiddenFromAccessibility() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        listOf(R.layout.widget_small, R.layout.widget_medium, R.layout.widget_large).forEach { layout ->
            val root = RemoteViews(context.packageName, layout).apply(context, FrameLayout(context))
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, root.findViewById<View>(R.id.widget_background).importantForAccessibility)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, root.findViewById<View>(R.id.widget_ring).importantForAccessibility)
        }
    }

    @Test fun widgetLabelsUseAppLanguageWhenLauncherUsesAnotherLanguage() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        fun withLocale(locale: Locale): Context = app.createConfigurationContext(
            Configuration(app.resources.configuration).apply { setLocale(locale) }
        )
        val english = withLocale(Locale.ENGLISH)
        val italianHost = withLocale(Locale.ITALIAN)
        val forms = listOf(
            Triple(WidgetForm.SMALL, R.layout.widget_small, listOf(R.id.widget_progress_label to R.string.widget_progress_today)),
            Triple(WidgetForm.MEDIUM, R.layout.widget_medium, listOf(
                R.id.widget_medium_heading to R.string.widget_medium_heading,
                R.id.widget_add to R.string.widget_add_medium,
                R.id.widget_progress_label to R.string.widget_today_label,
                R.id.widget_week_heading to R.string.widget_week_heading,
                R.id.widget_week_total_label to R.string.widget_week_total_label,
                R.id.widget_week_done_label to R.string.widget_week_done_label,
                R.id.widget_week_todo_label to R.string.widget_week_todo_label
            )),
            Triple(WidgetForm.LARGE, R.layout.widget_large, listOf(
                R.id.widget_title to R.string.widget_title_today,
                R.id.widget_add to R.string.widget_add_large,
                R.id.widget_filter_all to R.string.widget_filter_all,
                R.id.widget_filter_today to R.string.widget_filter_today,
                R.id.widget_filter_todo to R.string.widget_filter_todo,
                R.id.widget_filter_done to R.string.widget_filter_done
            ))
        )
        forms.forEach { (form, layout, labels) ->
            val views = RemoteViews(app.packageName, layout)
            bindWidgetLabels(english, views, form)
            val root = views.apply(italianHost, FrameLayout(italianHost))
            labels.forEach { (id, text) ->
                assertEquals(english.getString(text), root.findViewById<TextView>(id).text.toString())
            }
        }
    }
}
