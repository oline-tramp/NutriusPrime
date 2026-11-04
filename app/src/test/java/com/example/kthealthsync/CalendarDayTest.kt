package com.example.kthealthsync

import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.model.getAppStrings
import com.example.kthealthsync.domain.time.CalendarDayClock
import com.example.kthealthsync.domain.time.DiaryDateState
import com.example.kthealthsync.domain.time.DiaryDay
import com.example.kthealthsync.domain.time.dateLabel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarDayTest {
    private val today = LocalDate.of(2026, 11, 4)
    private val prague = ZoneId.of("Europe/Prague")

    @Test fun todayFollowsTheCalendarEvenAfterSeveralDaysAway() {
        val state = DiaryDateState(today)
        assertTrue(state.reconcile(today.plusDays(4)))
        assertEquals(today.plusDays(4), state.displayedDate)
        assertEquals(DiaryDay.Today, state.selection)
    }

    @Test fun deliberatelySelectedHistoryStaysOnTheSameDate() {
        val state = DiaryDateState(today)
        state.select(today.minusDays(1), today)
        assertFalse(state.reconcile(today.plusDays(4)))
        assertEquals(today.minusDays(1), state.displayedDate)
    }

    @Test fun returningToCurrentDateResumesFollowingToday() {
        val state = DiaryDateState(today, DiaryDay.Fixed(today.minusDays(1)))
        state.select(today, today)
        state.reconcile(today.plusDays(1))
        assertEquals(today.plusDays(1), state.displayedDate)
    }

    @Test fun activeFormsKeepTheirDateUntilAllFormsAreClosed() {
        val state = DiaryDateState(today)
        val search = state.hold()
        val editor = state.hold()
        assertFalse(state.reconcile(today.plusDays(1)))
        state.release(editor)
        assertFalse(state.reconcile(today.plusDays(1)))
        assertEquals(today, state.displayedDate)
        state.release(search)
        assertTrue(state.reconcile(today.plusDays(1)))
        assertEquals(today.plusDays(1), state.displayedDate)
    }

    @Test fun closingAnEditorDoesNotMoveAnExplicitHistoricalSelection() {
        val date = today.minusDays(1)
        val state = DiaryDateState(today, DiaryDay.Fixed(date))
        val editor = state.hold()
        state.reconcile(today.plusDays(1))
        state.release(editor)
        assertFalse(state.reconcile(today.plusDays(1)))
        assertEquals(date, state.displayedDate)
    }

    @Test fun tomorrowCannotBeSelectedFromTheDiary() {
        val state = DiaryDateState(today)
        state.select(today.plusDays(1), today)
        assertEquals(today, state.displayedDate)
        assertEquals(DiaryDay.Today, state.selection)
    }

    @Test fun restoredHistoryDoesNotBecomeRelativeToTheNewToday() {
        val state = DiaryDateState(today.plusDays(3), DiaryDay.Fixed(today.minusDays(2)))
        assertEquals(today.minusDays(2), state.displayedDate)
    }

    @Test fun startOfNextDayUses23HoursWhenSummerTimeStarts() {
        val clock = Clock.fixed(Instant.parse("2026-03-28T23:00:00Z"), ZoneOffset.UTC)
        assertEquals(Duration.ofHours(23).toMillis(), CalendarDayClock(clock) { prague }.millisUntilNextDay())
    }

    @Test fun startOfNextDayUses25HoursWhenSummerTimeEnds() {
        val clock = Clock.fixed(Instant.parse("2026-10-24T22:00:00Z"), ZoneOffset.UTC)
        assertEquals(Duration.ofHours(25).toMillis(), CalendarDayClock(clock) { prague }.millisUntilNextDay())
    }

    @Test fun resumingRechecksDateAndZoneInsteadOfKeepingTheOldZone() {
        val clock = MutableClock(Instant.parse("2026-11-04T00:30:00Z"))
        var zone = prague
        val calendar = CalendarDayClock(clock) { zone }
        assertEquals(today, calendar.day.value.date)
        zone = ZoneId.of("America/Los_Angeles")
        assertEquals(today.minusDays(1), calendar.refresh().date)
        assertEquals(zone, calendar.day.value.zone)
        clock.current = Instant.parse("2026-11-07T12:00:00Z")
        assertEquals(today.plusDays(3), calendar.refresh().date)
    }

    @Test fun anOpenAppObservesMidnightWithoutAnotherUiEvent() = runTest {
        val clock = MutableClock(Instant.parse("2026-11-04T22:59:59Z"))
        val calendar = CalendarDayClock(clock) { prague }
        calendar.start(backgroundScope)
        runCurrent()
        clock.current = clock.current.plusSeconds(1)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(today.plusDays(1), calendar.day.value.date)
    }

    @Test fun timezoneChangeReschedulesTheMidnightTimer() = runTest {
        val clock = MutableClock(Instant.parse("2026-11-04T22:59:59Z"))
        var zone = prague
        val calendar = CalendarDayClock(clock) { zone }
        calendar.start(backgroundScope)
        runCurrent()
        zone = ZoneOffset.UTC
        calendar.refresh()
        runCurrent()
        clock.current = clock.current.plusSeconds(1)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(today, calendar.day.value.date)
        clock.current = Instant.parse("2026-11-05T00:00:00Z")
        advanceTimeBy(Duration.ofHours(1).toMillis())
        runCurrent()
        assertEquals(today.plusDays(1), calendar.day.value.date)
    }

    @Test fun changingTheClockWithinTheSameDateReschedulesMidnight() = runTest {
        val clock = MutableClock(Instant.parse("2026-11-04T12:00:00Z"))
        val calendar = CalendarDayClock(clock) { prague }
        calendar.start(backgroundScope)
        runCurrent()
        clock.current = Instant.parse("2026-11-04T22:59:59Z")
        calendar.recheck()
        runCurrent()
        clock.current = clock.current.plusSeconds(1)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(today.plusDays(1), calendar.day.value.date)
    }

    @Test fun relativeLabelsAreRecalculatedAndAlwaysContainTheActualDate() {
        for (language in listOf(AppLanguage.RU, AppLanguage.CS, AppLanguage.EN)) {
            val strings = getAppStrings(language)
            val initial = dateLabel(today, today, strings)
            assertTrue(initial.startsWith(strings.dateToday + ", "))
            assertTrue(initial.contains("4"))
            assertTrue(dateLabel(today, today.plusDays(1), strings).startsWith(strings.dateYesterday + ", "))
            val old = dateLabel(today, today.plusDays(2), strings)
            assertFalse(old.startsWith(strings.dateToday))
            assertFalse(old.startsWith(strings.dateYesterday))
        }
    }

    @Test fun datesFromAnotherYearShowTheYear() {
        assertTrue(dateLabel(today.minusYears(1), today, getAppStrings(AppLanguage.RU)).contains("2025"))
    }

    private class MutableClock(var current: Instant) : Clock() {
        override fun instant() = current
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(current, zone)
    }
}
