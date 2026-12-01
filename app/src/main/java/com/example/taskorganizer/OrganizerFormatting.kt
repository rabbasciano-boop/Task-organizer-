package com.example.taskorganizer

import android.content.res.Resources
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.Currency

/** Unsupported languages use the app's Italian default. */
fun organizerLocale(locale: Locale = Locale.getDefault()): Locale =
    if (locale.language == "en") locale else Locale.ITALY

val ItalianDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ITALY)
    .withResolverStyle(ResolverStyle.STRICT)
val ItalianSlashDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ITALY)
    .withResolverStyle(ResolverStyle.STRICT)

fun parseItalianDate(value: String): LocalDate? = sequenceOf(ItalianDateFormatter, ItalianSlashDateFormatter)
    .mapNotNull { formatter -> runCatching { LocalDate.parse(value.trim(), formatter) }.getOrNull() }
    .firstOrNull()

fun formatItalianDate(isoDate: String): String = runCatching {
    LocalDate.parse(isoDate).format(ItalianDateFormatter)
}.getOrDefault(isoDate)

fun formatDisplayDate(isoDate: String, locale: Locale): String = runCatching {
    val effectiveLocale = organizerLocale(locale)
    if (effectiveLocale.language == "en") LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("d MMM yyyy", effectiveLocale))
    else formatItalianDate(isoDate)
}.getOrDefault(isoDate)

fun formatMonthKey(monthKey: String, locale: Locale = Locale.getDefault()): String = runCatching {
    YearMonth.parse(monthKey).format(DateTimeFormatter.ofPattern("MMMM yyyy", organizerLocale(locale)))
}.getOrDefault(monthKey)

fun formatTimeRange(task: OrganizerTask): String? = task.time?.let { start ->
    task.endTime?.let { end -> "$start – $end" } ?: start
}

fun parseAmountCents(value: String, locale: Locale = Locale.ITALY): Long? {
    val raw = value.trim().replace("€", "").trim()
    val entered = if (organizerLocale(locale).language == "en") {
        if (!raw.matches(Regex("(?:\\d+|\\d{1,3}(?:,\\d{3})+)(?:\\.\\d{1,2})?"))) return null
        raw.replace(",", "")
    } else {
        val withoutThousands = if (raw.matches(Regex("\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?"))) raw.replace(".", "") else raw
        withoutThousands.replace(',', '.')
    }
    if (entered.isBlank() || !entered.matches(Regex("\\d+(\\.\\d{1,2})?"))) return null
    val parts = entered.split('.')
    val euros = parts[0].toLongOrNull() ?: return null
    if (euros > 9_999_999L) return null
    val cents = parts.getOrNull(1)?.padEnd(2, '0')?.toLongOrNull() ?: 0L
    return euros * 100 + cents
}

fun formatCurrency(cents: Long, locale: Locale = Locale.getDefault()): String =
    NumberFormat.getCurrencyInstance(organizerLocale(locale)).apply { currency = Currency.getInstance("EUR") }.format(cents / 100.0)

fun formatAmountForInput(cents: Long, locale: Locale): String =
    NumberFormat.getNumberInstance(organizerLocale(locale)).apply {
        isGroupingUsed = false
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(cents / 100.0)

fun normalizeTime(value: String): String? {
    val enteredTime = value.trim()
    if (enteredTime.isBlank()) return null
    val completeTime = if (enteredTime.matches(Regex("\\d{1,2}"))) "$enteredTime:00" else enteredTime
    return runCatching {
        LocalTime.parse(completeTime, DateTimeFormatter.ofPattern("H:mm")).format(DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrNull()
}

fun greetingFor(nickname: String, resources: Resources): String {
    val hour = LocalTime.now().hour
    val greetingId = when {
        hour in 5..13 -> R.string.home_greeting_morning
        hour in 14..19 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    return resources.getString(greetingId, nickname.ifBlank { resources.getString(R.string.home_greeting_default_user) })
}
