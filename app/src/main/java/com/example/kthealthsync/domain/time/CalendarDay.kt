package com.example.kthealthsync.domain.time

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class CalendarDay(val date: LocalDate, val zone: ZoneId)

/** Wall-clock dates are rechecked on resume and whenever the system clock changes. */
class CalendarDayClock(
    private val clock: Clock = Clock.systemUTC(),
    private val zone: () -> ZoneId = { ZoneId.systemDefault() }
) {
    private val _day = MutableStateFlow(read())
    private val timerRevision = MutableStateFlow(0L)
    val day = _day.asStateFlow()

    private fun read(): CalendarDay {
        val currentZone = zone()
        return CalendarDay(clock.instant().atZone(currentZone).toLocalDate(), currentZone)
    }

    fun refresh(): CalendarDay = read().also { _day.value = it }

    /** Even a same-date clock adjustment changes the delay until local midnight. */
    fun recheck() {
        refresh()
        timerRevision.value++
    }

    fun millisUntilNextDay(): Long {
        val current = read()
        val midnight = current.date.plusDays(1).atStartOfDay(current.zone).toInstant()
        return Duration.between(clock.instant(), midnight).toMillis().coerceAtLeast(1)
    }

    fun start(scope: CoroutineScope) = scope.launch {
        combine(day, timerRevision) { day, revision -> day to revision }.collectLatest {
            delay(millisUntilNextDay())
            refresh()
        }
    }
}

sealed interface DiaryDay {
    data object Today : DiaryDay
    data class Fixed(val date: LocalDate) : DiaryDay

    fun resolve(today: LocalDate): LocalDate = when (this) {
        Today -> today
        is Fixed -> date
    }

    companion object {
        fun select(date: LocalDate, today: LocalDate): DiaryDay =
            if (date == today) Today else Fixed(date)
    }
}

/** Selection intent survives a day change; a form can temporarily pin the displayed date. */
class DiaryDateState(today: LocalDate, initial: DiaryDay = DiaryDay.Today) {
    var selection: DiaryDay = initial
        private set
    var displayedDate: LocalDate = initial.resolve(today)
        private set
    private val holds = mutableSetOf<Any>()

    fun select(date: LocalDate, today: LocalDate) {
        if (date.isAfter(today)) return
        selection = DiaryDay.select(date, today)
        displayedDate = date
    }

    fun hold(): Any = Any().also { holds.add(it) }
    fun release(token: Any) { holds.remove(token) }

    fun reconcile(today: LocalDate): Boolean {
        if (holds.isNotEmpty()) return false
        val date = selection.resolve(today)
        if (date == displayedDate) return false
        displayedDate = date
        return true
    }
}
