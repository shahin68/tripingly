package com.falcon.tripingly.core.common.util

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.text.format.DateFormat
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

internal actual fun formatLocalized(date: LocalDate, skeleton: String): String {
    val locale = Locale.getDefault()
    val format = dateFormats.get()!!.getOrPut(key(locale, skeleton)) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale) }
    return format.format(date.toCalendar(locale).time)
}

internal actual fun formatLocalizedRange(start: LocalDate, end: LocalDate, skeleton: String): String {
    val locale = Locale.getDefault()
    val interval = DateInterval(start.toCalendar(locale).timeInMillis, end.toCalendar(locale).timeInMillis)
    return rangeFormats.get()!!.getOrPut(key(locale, skeleton)) { DateIntervalFormat.getInstance(skeleton, locale) }.format(interval)
}

// Formatters are costly to make, so each is made once per thread (one isn't safe on two at once: the map's state is
// built off the main thread), locale, time zone and pattern; a new language or zone makes new ones.
private val dateFormats = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
    override fun initialValue() = HashMap<String, SimpleDateFormat>()
}
private val rangeFormats = object : ThreadLocal<HashMap<String, DateIntervalFormat>>() {
    override fun initialValue() = HashMap<String, DateIntervalFormat>()
}

private fun key(locale: Locale, skeleton: String) = "${locale.toLanguageTag()}|${TimeZone.getDefault().id}|$skeleton"

private fun LocalDate.toCalendar(locale: Locale): Calendar = Calendar.getInstance(locale).apply {
    clear()
    set(year, month.number - 1, day)
}
