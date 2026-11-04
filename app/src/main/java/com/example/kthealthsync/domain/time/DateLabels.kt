package com.example.kthealthsync.domain.time

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.kthealthsync.domain.model.AppStrings
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val LocalCalendarDay = staticCompositionLocalOf {
    CalendarDay(LocalDate.now(), ZoneId.systemDefault())
}

fun dateLabel(date: LocalDate, today: LocalDate, strings: AppStrings, compact: Boolean = false): String {
    val relative = when (date) {
        today -> strings.dateToday
        today.minusDays(1) -> strings.dateYesterday
        today.plusDays(1) -> strings.dateTomorrow
        else -> null
    }
    if (compact && relative != null) return relative
    val pattern = if (date.year == today.year) "d MMM" else "d MMM yyyy"
    val absolute = date.format(DateTimeFormatter.ofPattern(pattern, strings.language.toLocale()))
    return if (relative != null) "$relative, $absolute" else
        date.format(DateTimeFormatter.ofPattern("EEE, $pattern", strings.language.toLocale()))
}
