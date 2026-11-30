package com.example.taskorganizer

import android.content.Context

internal class AndroidReminderText(private val context: Context) : ReminderText {
    private fun quantity(value: Long) = value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    override fun now(): String = context.getString(R.string.reminder_remaining_now)
    override fun days(value: Long): String =
        context.resources.getQuantityString(R.plurals.reminder_remaining_days, quantity(value), value)
    override fun minutes(value: Long): String =
        context.resources.getQuantityString(R.plurals.reminder_remaining_minutes, quantity(value), value)
    override fun hours(value: Long): String =
        context.resources.getQuantityString(R.plurals.reminder_remaining_hours, quantity(value), value)
    override fun hoursMinutes(hours: Long, minutes: Long): String =
        context.getString(R.string.reminder_remaining_hours_minutes, hours, minutes)
    override fun late(title: String): String = context.getString(R.string.reminder_text_late, title)
    override fun due(title: String): String = context.getString(R.string.reminder_text_due, title)
    override fun tomorrow(title: String): String = context.getString(R.string.reminder_text_tomorrow, title)
    override fun upcoming(label: String, title: String): String =
        context.getString(R.string.reminder_text_upcoming, label, title)
}
