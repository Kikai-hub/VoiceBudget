package com.voicebudget.utils

import java.text.SimpleDateFormat
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Localized "Month Year" label, e.g. "September 2026" / "Сентябрь 2026". */
fun formatMonthYear(yearMonth: YearMonth): String {
    val locale = currentAppLocale() ?: Locale.getDefault()
    val date = Date.from(yearMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant())
    val label = SimpleDateFormat("LLLL yyyy", locale).format(date)
    return label.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

/** Short localized month for chart axes, e.g. "Sep" / "сент.". */
fun formatMonthShort(yearMonth: YearMonth): String {
    val locale = currentAppLocale() ?: Locale.getDefault()
    val date = Date.from(yearMonth.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant())
    val label = SimpleDateFormat("LLL", locale).format(date)
    return label.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}
