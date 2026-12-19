package com.example.taskorganizer

import android.app.AlarmManager
import android.app.LocaleManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.example.taskorganizer.ui.theme.SunsetDuskColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

enum class WidgetForm { SMALL, MEDIUM, LARGE }

/** App widgets can be rendered by a launcher using the phone's language. */
internal fun widgetLocaleContext(context: Context): Context {
    val appContext = context.applicationContext
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return appContext
    val locales = appContext.getSystemService(LocaleManager::class.java)?.applicationLocales
    if (locales == null || locales.isEmpty) return appContext
    val configuration = Configuration(appContext.resources.configuration)
    configuration.setLocales(locales)
    return appContext.createConfigurationContext(configuration)
}

/** Set labels explicitly because the launcher inflates XML using its own language. */
internal fun bindWidgetLabels(context: Context, views: RemoteViews, form: WidgetForm) {
    fun label(id: Int, text: Int) = views.setTextViewText(id, context.getString(text))
    when (form) {
        WidgetForm.SMALL -> {
            label(R.id.widget_title, R.string.app_name)
            label(R.id.widget_progress_label, R.string.widget_progress_today)
        }
        WidgetForm.MEDIUM -> {
            label(R.id.widget_title, R.string.app_name)
            label(R.id.widget_medium_heading, R.string.widget_medium_heading)
            label(R.id.widget_add, R.string.widget_add_medium)
            label(R.id.widget_progress_label, R.string.widget_today_label)
            label(R.id.widget_week_heading, R.string.widget_week_heading)
            label(R.id.widget_week_total_label, R.string.widget_week_total_label)
            label(R.id.widget_week_done_label, R.string.widget_week_done_label)
            label(R.id.widget_week_todo_label, R.string.widget_week_todo_label)
        }
        WidgetForm.LARGE -> {
            label(R.id.widget_title, R.string.widget_title_today)
            label(R.id.widget_add, R.string.widget_add_large)
            label(R.id.widget_filter_all, R.string.widget_filter_all)
            label(R.id.widget_filter_today, R.string.widget_filter_today)
            label(R.id.widget_filter_todo, R.string.widget_filter_todo)
            label(R.id.widget_filter_done, R.string.widget_filter_done)
        }
    }
}

/** Common behavior for the three Home-screen widgets. They use the encrypted local archive only. */
abstract class TaskOrganizerWidgetProvider : AppWidgetProvider() {
    protected abstract val form: WidgetForm

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateOnWorker {
            appWidgetIds.forEach { id -> TaskWidgetUpdater.update(context, appWidgetManager, id, form) }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) = updateOnWorker {
        TaskWidgetUpdater.update(context, appWidgetManager, appWidgetId, form)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SET_FILTER) {
            val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val filter = intent.getStringExtra(EXTRA_FILTER).orEmpty()
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && filter in setOf("all", "today", "todo", "done")) {
                context.getSharedPreferences(WIDGET_PREFERENCES, Context.MODE_PRIVATE)
                    .edit().putString("filter_$widgetId", filter).apply()
                updateOnWorker {
                    TaskWidgetUpdater.update(context, AppWidgetManager.getInstance(context), widgetId, WidgetForm.LARGE)
                }
            }
            return
        }
        if (intent.action != ACTION_TOGGLE_TASK) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
        val expectedProfile = intent.getStringExtra(EXTRA_PROFILE).orEmpty()
        if (taskId.isBlank()) return

        val pendingResult = goAsync()
        Thread {
            try {
                val appContext = context.applicationContext
                if (!LocalProfiles.mayAccess(expectedProfile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return@Thread
                if (AppSecurity(appContext).hasPin()) {
                    TaskWidgetUpdater.updateAll(appContext)
                    return@Thread
                }
                val store = EncryptedTaskStore(appContext, profileId = expectedProfile)
                val savedArchive = store.updateIf { archive ->
                    RecurrenceTiming.setCompleted(archive, taskId, intent.getBooleanExtra(EXTRA_COMPLETED, false)).takeIf { it !== archive }
                }
                if (savedArchive != null) {
                    RecurrenceTiming.reminderTasks(savedArchive, taskId).forEach { changed ->
                        if (changed.completed) TaskReminderScheduler.cancel(appContext, changed, expectedProfile)
                        else TaskReminderScheduler.schedule(appContext, changed, expectedProfile)
                    }
                }
                TaskWidgetUpdater.updateAll(appContext)
            } catch (_: Exception) {
                // Never replace unreadable data. Tell the person to open the app for safe recovery.
                TaskWidgetUpdater.updateAll(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    private fun updateOnWorker(action: () -> Unit) {
        val pendingResult = goAsync()
        Thread {
            try {
                action()
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.example.taskorganizer.widget.TOGGLE_TASK"
        const val ACTION_SET_FILTER = "com.example.taskorganizer.widget.SET_FILTER"
        const val EXTRA_TASK_ID = "widget_task_id"
        const val EXTRA_PROFILE = "widget_profile_id"
        const val EXTRA_COMPLETED = "widget_completed"
        const val EXTRA_WIDGET_ID = "widget_id"
        const val EXTRA_FILTER = "widget_filter"
        const val WIDGET_PREFERENCES = "task_organizer_widget"
    }
}

class TaskOrganizerProgressWidgetProvider : TaskOrganizerWidgetProvider() {
    override val form = WidgetForm.SMALL
}

class TaskOrganizerOverviewWidgetProvider : TaskOrganizerWidgetProvider() {
    override val form = WidgetForm.MEDIUM
}

class TaskOrganizerAgendaWidgetProvider : TaskOrganizerWidgetProvider() {
    override val form = WidgetForm.LARGE
}

/** Refresh translated surfaces without changing channel settings or saved organizer data. */
internal fun refreshLocaleSensitiveContent(context: Context) {
    TaskReminderScheduler.ensureNotificationChannels(context)
    val profile = LocalProfiles.currentId()
    val store = EncryptedTaskStore(context, profileId = profile)
    if (store.hasArchive()) {
        val archive = store.load()
        archive.activeWorkTimerStartedAt?.let { startedAt ->
            WorkTimerNotification.show(context, profile, startedAt, archive.activeWorkTimerAutoStop)
        }
    }
    TaskWidgetUpdater.updateAll(context)
}

/** Refreshes date-sensitive widget content even when the main app has not been opened. */
internal const val LOCALE_REFRESH_PREFERENCES = "task_organizer_locale_refresh"
internal const val LOCALE_REFRESH_LAST_TAGS = "last_language_tags"

class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Verifica che l'azione ricevuta sia attesa: protegge da intent spoofing
        val action = intent.action ?: return
        val expected = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            "com.example.taskorganizer.widget.MIDNIGHT_REFRESH"
        )
        if (action !in expected) return
        val pendingResult = goAsync()
        Thread {
            try {
                val appContext = context.applicationContext
                if (action == Intent.ACTION_LOCALE_CHANGED) {
                    val languageTag = widgetLocaleContext(appContext).resources.configuration.locales.toLanguageTags()
                    runCatching { refreshLocaleSensitiveContent(appContext) }
                        .onSuccess {
                            if (widgetLocaleContext(appContext).resources.configuration.locales.toLanguageTags() == languageTag) {
                                appContext.getSharedPreferences(LOCALE_REFRESH_PREFERENCES, Context.MODE_PRIVATE)
                                    .edit().putString(LOCALE_REFRESH_LAST_TAGS, languageTag).apply()
                            }
                        }
                        .onFailure { TaskWidgetUpdater.updateAll(appContext) }
                } else TaskWidgetUpdater.updateAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}

object TaskWidgetUpdater {
    private val renderLock = Any()
    private const val SETTINGS_PREFERENCES = "task_organizer_settings"
    private const val HIDE_TITLES_KEY = "hide_widget_titles"

    private data class WidgetPalette(
        val background: Int,
        val card: Int,
        val accent: Int,
        val text: Int,
        val muted: Int,
        val success: Int,
        val atelier: Boolean = false
    )

    fun updateAll(context: Context): Boolean = synchronized(renderLock) {
        val manager = AppWidgetManager.getInstance(context)
        val owner = LocalProfiles.currentId()
        val switching = LocalProfiles.isSwitching()
        val loadResult = if (switching) TaskArchiveLoadResult.Loaded(TaskArchive()) else EncryptedTaskStore(context, profileId = owner).loadSafely()
        var hasWidgets = false
        listOf(
            TaskOrganizerProgressWidgetProvider::class.java to WidgetForm.SMALL,
            TaskOrganizerOverviewWidgetProvider::class.java to WidgetForm.MEDIUM,
            TaskOrganizerAgendaWidgetProvider::class.java to WidgetForm.LARGE
        ).forEach { (provider, form) ->
            val component = ComponentName(context, provider)
            manager.getAppWidgetIds(component).forEach {
                hasWidgets = true
                when (loadResult) {
                    is TaskArchiveLoadResult.Loaded -> update(context, manager, it, form, loadResult.archive, owner, switching)
                    is TaskArchiveLoadResult.Unreadable -> updateUnreadable(context, manager, it, form)
                }
            }
        }
        WidgetMidnightRefresh.schedule(context, hasWidgets)
        WidgetThemeRefreshJob.schedule(context, hasWidgets)
        hasWidgets
    }

    // Privacy by default: whoever sets a PIN gets hidden titles unless they explicitly choose otherwise.
    fun areTaskTitlesHidden(context: Context): Boolean =
        context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE).getBoolean(HIDE_TITLES_KEY, AppSecurity(context).hasPin())

    fun setTaskTitlesHidden(context: Context, hidden: Boolean) {
        context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(HIDE_TITLES_KEY, hidden)
            .apply()
    }

    fun loadArchiveResult(context: Context): TaskArchiveLoadResult =
        LocalProfiles.currentStore(context).loadSafely()

    fun update(context: Context, manager: AppWidgetManager, appWidgetId: Int, form: WidgetForm) = synchronized(renderLock) {
        val owner = LocalProfiles.currentId()
        val switching = LocalProfiles.isSwitching()
        val result = if (switching) TaskArchiveLoadResult.Loaded(TaskArchive()) else EncryptedTaskStore(context, profileId = owner).loadSafely()
        when (result) {
            is TaskArchiveLoadResult.Loaded -> update(context, manager, appWidgetId, form, result.archive, owner, switching)
            is TaskArchiveLoadResult.Unreadable -> updateUnreadable(context, manager, appWidgetId, form)
        }
    }

    fun updateUnreadable(baseContext: Context, manager: AppWidgetManager, appWidgetId: Int, form: WidgetForm) {
        val context = widgetLocaleContext(baseContext)
        val palette = palette(context)
        fun build(layout: Int): RemoteViews {
            val views = RemoteViews(context.packageName, layout)
            applyColors(views, layout, palette)
            bindWidgetLabels(context, views, form)
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_task_organizer))
            views.setOnClickPendingIntent(R.id.widget_title, openAppIntent(context, addNew = false))
            views.setOnClickPendingIntent(R.id.widget_add, openAppIntent(context, addNew = false))
            views.setContentDescription(R.id.widget_add, context.getString(R.string.widget_apri_task_organizer))
            when (form) {
                WidgetForm.SMALL -> {
                    views.setTextViewText(R.id.widget_progress, "!")
                    views.setTextViewText(R.id.widget_progress_label, context.getString(R.string.widget_archivio_da_controllare))
                    views.setTextViewText(R.id.widget_summary, context.getString(R.string.widget_apri_l_app_per_verificare_i_dati))
                    views.setTextViewText(R.id.widget_motto, context.getString(R.string.widget_i_dati_non_sono_stati_modificati))
                }
                WidgetForm.MEDIUM -> {
                    views.setTextViewText(R.id.widget_medium_heading, context.getString(R.string.widget_archivio_da_controllare))
                    views.setTextViewText(R.id.widget_progress, "!")
                    views.setTextViewText(R.id.widget_progress_label, context.getString(R.string.widget_apri_l_app))
                    views.setTextViewText(R.id.widget_summary, context.getString(R.string.widget_verifica_i_dati))
                    views.setTextViewText(R.id.widget_week_heading, context.getString(R.string.widget_i_dati_non_sono_stati_modificati_2))
                    views.setTextViewText(R.id.widget_week_total, "")
                    views.setTextViewText(R.id.widget_week_done, "")
                    views.setTextViewText(R.id.widget_week_todo, "")
                    views.setTextViewText(R.id.widget_next_title, context.getString(R.string.widget_apri_task_organizer))
                    views.setTextViewText(R.id.widget_next_meta, context.getString(R.string.widget_per_controllare_o_ripristinare_l_archivio))
                    views.setTextViewText(R.id.widget_next_toggle, "→")
                    views.setOnClickPendingIntent(R.id.widget_next_toggle, openAppIntent(context, addNew = false))
                }
                WidgetForm.LARGE -> {
                    views.setTextViewText(R.id.widget_day, context.getString(R.string.widget_archivio_locale_da_controllare))
                    views.setTextViewText(R.id.widget_progress, "!")
                    views.setTextViewText(R.id.widget_total_counts, context.getString(R.string.widget_i_dati_non_sono_stati_modificati_2))
                    bindFilters(context, views, appWidgetId, "all", palette)
                    views.removeAllViews(R.id.widget_task_rows)
                    val row = RemoteViews(context.packageName, R.layout.widget_task_row)
                    row.setInt(R.id.widget_row_root, "setBackgroundColor", palette.card)
                    row.setTextColor(R.id.widget_row_title, palette.text)
                    row.setTextColor(R.id.widget_row_meta, palette.muted)
                    row.setTextColor(R.id.widget_row_toggle, palette.accent)
                    row.setTextViewText(R.id.widget_row_title, context.getString(R.string.widget_apri_l_app_per_controllare_i_dati))
                    row.setTextViewText(R.id.widget_row_meta, context.getString(R.string.widget_potrai_riprovare_o_avviare_il_recupero_in_sicurezz))
                    row.setTextViewText(R.id.widget_row_toggle, "→")
                    row.setOnClickPendingIntent(R.id.widget_row_root, openAppIntent(context, addNew = false))
                    row.setOnClickPendingIntent(R.id.widget_row_toggle, openAppIntent(context, addNew = false))
                    views.addView(R.id.widget_task_rows, row)
                }
            }
            return views
        }
        manager.updateAppWidget(appWidgetId, responsiveViews(form, ::build))
    }

    fun update(
        baseContext: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        form: WidgetForm,
        archive: TaskArchive,
        owner: String,
        switching: Boolean
    ) {
        val context = widgetLocaleContext(baseContext)
        if (LocalProfiles.currentId() != owner || LocalProfiles.isSwitching() != switching) return
        val palette = palette(context)
        val today = LocalDate.now()
        val tasks = archive.tasks
        val todayTasks = tasks.filter { it.date == today.toString() }.sortedWith(compareBy<OrganizerTask> { it.time == null }.thenBy { it.time ?: "" })
        val completed = todayTasks.count { it.completed }
        val progress = if (todayTasks.isEmpty()) 0 else (completed * 100 / todayTasks.size)
        val weekStart = today.with(DayOfWeek.MONDAY)
        val weekEnd = weekStart.plusDays(6)
        val weekTasks = tasks.filter { task ->
            runCatching {
                val date = LocalDate.parse(task.date)
                !date.isBefore(weekStart) && !date.isAfter(weekEnd)
            }.getOrDefault(false)
        }
        val nextTask = todayTasks.firstOrNull { !it.completed }
        val hideTaskTitles = areTaskTitlesHidden(context)
        val activeFilter = context.getSharedPreferences(TaskOrganizerWidgetProvider.WIDGET_PREFERENCES, Context.MODE_PRIVATE)
            .getString("filter_$appWidgetId", "all") ?: "all"
        val visibleTasks = widgetTasksForFilter(tasks, activeFilter, today)
        fun build(layout: Int): RemoteViews {
            val views = RemoteViews(context.packageName, layout)
            applyColors(views, layout, palette)
            bindWidgetLabels(context, views, form)
            views.setImageViewBitmap(R.id.widget_ring, progressRing(progress, palette))
            views.setTextViewText(R.id.widget_progress, "$progress%")
            views.setTextViewText(R.id.widget_summary, if (todayTasks.isEmpty()) context.getString(R.string.widget_no_tasks_today) else context.getString(R.string.widget_today_completed, completed, todayTasks.size))
            views.setOnClickPendingIntent(R.id.widget_add, openAppIntent(context, addNew = true))
            views.setContentDescription(R.id.widget_add, context.getString(R.string.widget_aggiungi_una_nuova_attivita))
            views.setOnClickPendingIntent(R.id.widget_title, openAppIntent(context, addNew = false))

            when (form) {
                WidgetForm.SMALL -> {
                    views.setTextViewText(R.id.widget_motto, context.getString(if (todayTasks.isEmpty()) R.string.widget_motto_empty else R.string.widget_motto_progress))
                }
                WidgetForm.MEDIUM -> {
                    views.setTextViewText(R.id.widget_summary, context.getString(R.string.widget_medium_done, completed, todayTasks.size))
                    views.setTextViewText(R.id.widget_week_total, weekTasks.size.toString())
                    views.setTextViewText(R.id.widget_week_done, weekTasks.count { it.completed }.toString())
                    views.setTextViewText(R.id.widget_week_todo, weekTasks.count { !it.completed }.toString())
                    bindNextTask(context, views, nextTask, palette, hideTaskTitles, owner)
                }
                WidgetForm.LARGE -> {
                    views.setTextViewText(R.id.widget_day, context.getString(R.string.widget_large_day, formatDate(today), completed, todayTasks.size))
                    views.setTextViewText(R.id.widget_total_counts, context.getString(R.string.widget_total_completed, tasks.count { it.completed }, tasks.size))
                    bindFilters(context, views, appWidgetId, activeFilter, palette)
                    val rows = R.id.widget_task_rows
                    views.removeAllViews(rows)
                    visibleTasks.take(4).forEach { task ->
                        val row = RemoteViews(context.packageName, R.layout.widget_task_row)
                        row.setInt(R.id.widget_row_root, "setBackgroundColor", palette.card)
                        row.setTextColor(R.id.widget_row_title, palette.text)
                        row.setTextColor(R.id.widget_row_meta, palette.muted)
                        row.setTextViewText(R.id.widget_row_title, taskTitleForWidget(context, task, hideTaskTitles))
                        row.setTextViewText(R.id.widget_row_meta, context.getString(R.string.widget_meta, categoryLabel(context.resources, task.category), task.time ?: context.getString(R.string.widget_no_time)))
                        row.setTextViewText(R.id.widget_row_toggle, if (task.completed) "✓" else "○")
                        row.setContentDescription(R.id.widget_row_toggle, context.getString(if (task.completed) R.string.widget_mark_todo else R.string.widget_mark_done))
                        row.setTextColor(R.id.widget_row_toggle, if (task.completed) palette.success else palette.accent)
                        row.setOnClickPendingIntent(R.id.widget_row_toggle, toggleIntent(context, task, owner))
                        row.setOnClickPendingIntent(R.id.widget_row_root, openAppIntent(context, addNew = false))
                        views.addView(rows, row)
                    }
                    if (visibleTasks.isEmpty()) {
                        val row = RemoteViews(context.packageName, R.layout.widget_task_row)
                        row.setInt(R.id.widget_row_root, "setBackgroundColor", palette.card)
                        row.setTextColor(R.id.widget_row_title, palette.text)
                        row.setTextColor(R.id.widget_row_meta, palette.muted)
                        row.setTextViewText(R.id.widget_row_title, context.getString(if (activeFilter == "today") R.string.widget_empty_day else R.string.widget_empty_list))
                        row.setTextViewText(R.id.widget_row_meta, context.getString(R.string.widget_tocca_per_pianificare_qualcosa))
                        row.setTextViewText(R.id.widget_row_toggle, "+")
                        row.setTextColor(R.id.widget_row_toggle, palette.accent)
                        row.setOnClickPendingIntent(R.id.widget_row_root, openAppIntent(context, addNew = true))
                        views.addView(rows, row)
                    }
                }
            }
            return views
        }
        val views = responsiveViews(form, ::build)
        if (LocalProfiles.currentId() == owner && LocalProfiles.isSwitching() == switching) manager.updateAppWidget(appWidgetId, views)
    }

    private fun bindNextTask(
        context: Context,
        views: RemoteViews,
        task: OrganizerTask?,
        palette: WidgetPalette,
        hideTaskTitles: Boolean,
        owner: String
    ) {
        if (task == null) {
            views.setTextViewText(R.id.widget_next_title, context.getString(R.string.widget_nessuna_attivita_in_programma))
            views.setTextViewText(R.id.widget_next_meta, context.getString(R.string.widget_tocca_per_aggiungerne_una))
            views.setTextViewText(R.id.widget_next_toggle, "+")
            views.setContentDescription(R.id.widget_next_toggle, context.getString(R.string.widget_aggiungi_una_nuova_attivita))
            views.setTextColor(R.id.widget_next_toggle, palette.accent)
            views.setOnClickPendingIntent(R.id.widget_next_toggle, openAppIntent(context, addNew = true))
        } else {
            views.setTextViewText(R.id.widget_next_title, taskTitleForWidget(context, task, hideTaskTitles))
            views.setTextViewText(R.id.widget_next_meta, context.getString(R.string.widget_next_meta_text, task.time ?: context.getString(R.string.widget_no_time), categoryLabel(context.resources, task.category)))
            views.setTextViewText(R.id.widget_next_toggle, "○")
            views.setContentDescription(R.id.widget_next_toggle, context.getString(R.string.widget_segna_attivita_come_completata))
            views.setTextColor(R.id.widget_next_toggle, palette.accent)
            views.setOnClickPendingIntent(R.id.widget_next_toggle, toggleIntent(context, task, owner))
        }
    }

    private fun taskTitleForWidget(context: Context, task: OrganizerTask, hidden: Boolean): String =
        if (hidden) context.getString(R.string.widget_hidden_title) else task.title

    private fun bindFilters(context: Context, views: RemoteViews, appWidgetId: Int, activeFilter: String, palette: WidgetPalette) {
        listOf(
            R.id.widget_filter_all to "all",
            R.id.widget_filter_today to "today",
            R.id.widget_filter_todo to "todo",
            R.id.widget_filter_done to "done"
        ).forEach { (viewId, filter) ->
            val selected = filter == activeFilter
            views.setInt(viewId, "setBackgroundColor", if (selected) palette.accent else palette.card)
            views.setTextColor(viewId, if (selected) palette.background else palette.muted)
            views.setOnClickPendingIntent(viewId, filterIntent(context, appWidgetId, filter))
        }
    }

    /** Android 12+ shows the largest layout that fits the widget's size; older versions always get the full layout. */
    private fun responsiveViews(form: WidgetForm, build: (Int) -> RemoteViews): RemoteViews {
        val full = when (form) {
            WidgetForm.SMALL -> R.layout.widget_small
            WidgetForm.MEDIUM -> R.layout.widget_medium
            WidgetForm.LARGE -> R.layout.widget_large
        }
        val compact = when (form) {
            WidgetForm.SMALL -> R.layout.widget_small_compact
            WidgetForm.MEDIUM -> R.layout.widget_medium_compact
            WidgetForm.LARGE -> null
        }
        if (compact == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return build(full)
        // Content sizes (dp, host padding excluded) the full layouts were measured to need.
        val fullMinimum = if (form == WidgetForm.SMALL) SizeF(180f, 230f) else SizeF(284f, 195f)
        return RemoteViews(mapOf(SizeF(0f, 0f) to build(compact), fullMinimum to build(full)))
    }

    private fun applyColors(views: RemoteViews, layout: Int, palette: WidgetPalette) {
        // Tint the dedicated rounded surface rather than the root view. This preserves
        // the 24dp corners on Android 7–11 as well as on modern Android releases.
        views.setViewVisibility(R.id.widget_atelier_background, if (palette.atelier) android.view.View.VISIBLE else android.view.View.GONE)
        views.setViewVisibility(R.id.widget_background, if (palette.atelier) android.view.View.GONE else android.view.View.VISIBLE)
        if (!palette.atelier) views.setInt(R.id.widget_background, "setColorFilter", palette.background)
        views.setTextColor(R.id.widget_title, palette.text)
        views.setTextColor(R.id.widget_add, palette.accent)
        views.setTextColor(R.id.widget_progress, palette.text)
        views.setTextColor(R.id.widget_progress_label, palette.muted)
        views.setTextColor(R.id.widget_summary, palette.muted)
        when (layout) {
            R.layout.widget_small, R.layout.widget_small_compact -> views.setTextColor(R.id.widget_motto, palette.muted)
            R.layout.widget_medium, R.layout.widget_medium_compact -> {
                views.setTextColor(R.id.widget_medium_heading, palette.text)
                views.setTextColor(R.id.widget_week_heading, palette.muted)
                views.setTextColor(R.id.widget_week_total, palette.accent)
                views.setTextColor(R.id.widget_week_done, palette.success)
                views.setTextColor(R.id.widget_week_todo, palette.accent)
                views.setTextColor(R.id.widget_week_total_label, palette.muted)
                views.setTextColor(R.id.widget_week_done_label, palette.muted)
                views.setTextColor(R.id.widget_week_todo_label, palette.muted)
                views.setTextColor(R.id.widget_next_title, palette.text)
                views.setTextColor(R.id.widget_next_meta, palette.muted)
            }
            else -> {
                views.setTextColor(R.id.widget_day, palette.muted)
                views.setTextColor(R.id.widget_total_counts, palette.muted)
            }
        }
    }

    private fun palette(context: Context): WidgetPalette {
        val preferences = context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)
        val mode = if (preferences.getBoolean("follow_system_theme", false)) {
            if (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
                "original_dark"
            } else {
                "carta_dorata"
            }
        } else {
            preferences.getString("theme_mode", if (preferences.contains("dark_theme")) {
                if (preferences.getBoolean("dark_theme", false)) "original_dark" else "carta_dorata"
            } else "aurora_nordic")
        }
        return when (mode) {
            "carta_dorata" -> WidgetPalette(Color.rgb(246, 240, 229), Color.rgb(255, 253, 248), Color.rgb(128, 92, 29), Color.rgb(20, 36, 59), Color.rgb(76, 88, 100), Color.rgb(30, 127, 87))
            "aurora_midnight" -> WidgetPalette(Color.rgb(7, 10, 24), Color.rgb(23, 24, 48), Color.rgb(56, 189, 248), Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), Color.rgb(74, 222, 128))
            "aurora_nordic" -> WidgetPalette(Color.rgb(238, 246, 248), Color.rgb(255, 255, 255), Color.rgb(8, 118, 109), Color.rgb(15, 23, 42), Color.rgb(51, 65, 85), Color.rgb(23, 107, 77))
            "atelier" -> WidgetPalette(Color.rgb(244, 247, 251), Color.rgb(255, 255, 255), Color.rgb(47, 99, 157), Color.rgb(18, 35, 56), Color.rgb(82, 101, 125), Color.rgb(14, 111, 92), atelier = true)
            "sunset_glow" -> WidgetPalette(Color.rgb(255, 246, 238), Color.rgb(255, 252, 249), Color.rgb(232, 93, 63), Color.rgb(43, 20, 30), Color.rgb(110, 67, 80), Color.rgb(24, 139, 124))
            "sunset_glow_dark" -> with(SunsetDuskColors) {
                WidgetPalette(background.toArgb(), surface.toArgb(), accent.toArgb(), text.toArgb(), muted.toArgb(), success.toArgb())
            }
            "agenda_reale" -> WidgetPalette(Color.rgb(35, 11, 46), Color.rgb(70, 23, 90), Color.rgb(255, 105, 180), Color.rgb(245, 248, 252), Color.rgb(200, 211, 224), Color.rgb(94, 234, 212))
            else -> WidgetPalette(Color.rgb(6, 11, 25), Color.rgb(15, 23, 42), Color.rgb(212, 175, 55), Color.rgb(248, 250, 252), Color.rgb(148, 163, 184), Color.rgb(52, 211, 153))
        }
    }

    private fun progressRing(progress: Int, palette: WidgetPalette): Bitmap {
        val size = 180
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val bounds = RectF(16f, 16f, (size - 16).toFloat(), (size - 16).toFloat())
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 14f; strokeCap = Paint.Cap.ROUND }
            stroke.color = palette.card
            canvas.drawArc(bounds, 0f, 360f, false, stroke)
            stroke.color = if (progress == 100) palette.success else palette.accent
            canvas.drawArc(bounds, -90f, progress * 3.6f, false, stroke)
        }
    }

    private fun openAppIntent(context: Context, addNew: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NEW_TASK, addNew)
        }
        return PendingIntent.getActivity(context, if (addNew) 601 else 600, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    internal fun toggleIntent(context: Context, task: OrganizerTask, owner: String): PendingIntent {
        // With a PIN, changes go through the lock screen instead of the home-screen widget.
        if (AppSecurity(context).hasPin()) return openAppIntent(context, addNew = false)
        // The wanted state is part of the intent, so a second quick tap repeats it instead of undoing it.
        val intent = Intent(context, TaskOrganizerProgressWidgetProvider::class.java).apply {
            action = TaskOrganizerWidgetProvider.ACTION_TOGGLE_TASK
            data = Uri.parse("taskorganizer://toggle/$owner/${task.id}/${if (task.completed) "reopen" else "complete"}")
            putExtra(TaskOrganizerWidgetProvider.EXTRA_TASK_ID, task.id)
            putExtra(TaskOrganizerWidgetProvider.EXTRA_PROFILE, owner)
            putExtra(TaskOrganizerWidgetProvider.EXTRA_COMPLETED, !task.completed)
        }
        return PendingIntent.getBroadcast(context, task.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun filterIntent(context: Context, appWidgetId: Int, filter: String): PendingIntent {
        val intent = Intent(context, TaskOrganizerProgressWidgetProvider::class.java).apply {
            action = TaskOrganizerWidgetProvider.ACTION_SET_FILTER
            data = Uri.parse("taskorganizer://filter/$appWidgetId/$filter")
            putExtra(TaskOrganizerWidgetProvider.EXTRA_WIDGET_ID, appWidgetId)
            putExtra(TaskOrganizerWidgetProvider.EXTRA_FILTER, filter)
        }
        return PendingIntent.getBroadcast(context, "$appWidgetId-$filter".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun formatDate(date: LocalDate): String = "${date.dayOfMonth.toString().padStart(2, '0')}/${date.monthValue.toString().padStart(2, '0')}"
}

/** Ordering shared by the widget layouts: current work always comes before old history. */
internal fun widgetTasksForFilter(tasks: List<OrganizerTask>, filter: String, today: LocalDate): List<OrganizerTask> {
    if (filter == "today") return tasks.filter { it.date == today.toString() }
        .sortedWith(compareBy<OrganizerTask> { it.time == null }.thenBy { it.time ?: "" })
    if (filter == "done") return tasks.filter { it.completed }
        .sortedWith(compareByDescending<OrganizerTask> { it.date }.thenByDescending { it.time ?: "" })

    val filtered = if (filter == "todo") tasks.filter { !it.completed } else tasks
    return filtered.sortedWith(
        compareBy<OrganizerTask> {
            when {
                !it.completed && runCatching { !LocalDate.parse(it.date).isBefore(today) }.getOrDefault(false) -> 0
                !it.completed -> 1
                else -> 2
            }
        }.thenBy { it.date }.thenBy { it.time ?: "" }
    )
}

/** A battery-friendly fallback for phones that delay the DATE_CHANGED broadcast. */
private object WidgetMidnightRefresh {
    private const val REQUEST_CODE = 703

    fun schedule(context: Context, widgetsInstalled: Boolean) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WidgetRefreshReceiver::class.java).setAction("com.example.taskorganizer.widget.MIDNIGHT_REFRESH"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!widgetsInstalled) {
            alarmManager.cancel(pendingIntent)
            return
        }
        val nextMidnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnight, pendingIntent)
    }
}
