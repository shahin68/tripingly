package com.falcon.tripingly.core.common.util

import kotlin.native.concurrent.ThreadLocal
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateIntervalFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.defaultTimeZone
import platform.Foundation.localeIdentifier

internal actual fun formatLocalized(date: LocalDate, skeleton: String): String {
    val nsDate = date.toNSDate() ?: return date.toString()
    val formatter = Formatters.dates.getOrPut(key(skeleton)) {
        NSDateFormatter().apply {
            locale = NSLocale.currentLocale
            setLocalizedDateFormatFromTemplate(skeleton)
        }
    }
    return formatter.stringFromDate(nsDate)
}

internal actual fun formatLocalizedRange(start: LocalDate, end: LocalDate, skeleton: String): String {
    val from = start.toNSDate() ?: return start.toString()
    val to = end.toNSDate() ?: return end.toString()
    val formatter = Formatters.ranges.getOrPut(key(skeleton)) {
        NSDateIntervalFormatter().apply {
            locale = NSLocale.currentLocale
            dateTemplate = skeleton
        }
    }
    return formatter.stringFromDate(from, toDate = to) ?: "$start – $end"
}

/**
 * Formatters are costly to make, so each is made once per thread (the map's state is built off the main thread),
 * locale, time zone and pattern; a new language or zone makes new ones.
 */
@ThreadLocal
private object Formatters {
    val dates = HashMap<String, NSDateFormatter>()
    val ranges = HashMap<String, NSDateIntervalFormatter>()
}

private fun key(skeleton: String) = "${NSLocale.currentLocale.localeIdentifier}|${NSTimeZone.defaultTimeZone.name}|$skeleton"

private fun LocalDate.toNSDate(): NSDate? = NSCalendar.currentCalendar.dateFromComponents(
    NSDateComponents().apply {
        year = this@toNSDate.year.toLong()
        month = this@toNSDate.month.number.toLong()
        day = this@toNSDate.day.toLong()
    },
)
