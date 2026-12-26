package com.pindover.core.common.util

import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle

internal actual fun formatDecimal(value: Double, fractionDigits: Int): String {
    val formatter = NSNumberFormatter().apply {
        locale = appLocale()
        numberStyle = NSNumberFormatterDecimalStyle
        minimumFractionDigits = fractionDigits.toULong()
        maximumFractionDigits = fractionDigits.toULong()
    }
    return formatter.stringFromNumber(NSNumber(value)) ?: value.toString()
}
