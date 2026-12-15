package com.example.kthealthsync.notification

import android.content.Context
import android.util.Log
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.data.repository.DiaryUpdateEvents
import com.example.kthealthsync.data.repository.KalorickeRepository
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.time.CalendarDayClock
import com.example.kthealthsync.domain.util.DailyNotificationHelper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Always owns today's progress, independently of the diary being browsed. */
class DailyProgressNotifications(
    private val context: Context,
    private val calendar: CalendarDayClock,
    private val scope: CoroutineScope,
    private val prefs: PreferencesManager = PreferencesManager(context),
    private val repository: KalorickeRepository = KalorickeRepository(prefs = prefs)
) {
    private data class Progress(val date: LocalDate, val summary: DailySummary?, val failed: Boolean = false)
    private val progress = MutableStateFlow<Progress?>(null)
    // Main-thread generation prevents an older fetch overwriting a newer optimistic update.
    private var generation = 0L
    private var activeRefresh: Deferred<Boolean>? = null
    private var activeGeneration = -1L
    private var activeDate: LocalDate? = null

    init {
        scope.launch {
            combine(calendar.day, prefs.dailyNotificationEnabledFlow, prefs.cookieFlow) { day, enabled, cookie ->
                Triple(day, enabled, cookie)
            }.collectLatest { (_, enabled, cookie) ->
                if (enabled && cookie.isNotBlank()) refreshNow()
                else {
                    generation++
                    progress.value = null
                    activeRefresh?.cancel()
                    DayRolloverReceiver.cancel(context)
                }
            }
        }
        scope.launch {
            // Add+delete replacements and batch operations may emit several updates.
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            DiaryUpdateEvents.events.debounce(300).collectLatest { refreshNow() }
        }
        scope.launch {
            val available = combine(prefs.dailyNotificationEnabledFlow, prefs.cookieFlow) { enabled, cookie ->
                enabled && cookie.isNotBlank()
            }
            combine(calendar.day, progress, prefs.nutrientGoalsFlow,
                prefs.resolvedLanguageFlow, available
            ) { day, snapshot, goals, language, enabled ->
                if (!enabled) {
                    DailyNotificationHelper.cancelNotification(context)
                } else if (snapshot?.date == day.date && snapshot.summary != null) {
                    DailyNotificationHelper.updateNotification(context, snapshot.summary, goals, language)
                } else {
                    DailyNotificationHelper.showPending(context, language, snapshot?.date == day.date && snapshot.failed)
                }
            }.collect {}
        }
    }

    fun refresh() { scope.launch { refreshNow() } }

    fun publish(date: LocalDate, summary: DailySummary) {
        if (date != calendar.refresh().date) return
        generation++
        progress.value = Progress(date, summary)
    }

    suspend fun refreshNow(): Boolean = withContext(Dispatchers.Main.immediate) {
        val date = calendar.refresh().date
        if (!prefs.dailyNotificationEnabledFlow.first() || prefs.cookieFlow.first().isBlank()) {
            DayRolloverReceiver.cancel(context)
            return@withContext true
        }
        DayRolloverReceiver.schedule(context, calendar)
        activeRefresh?.takeIf { it.isActive && activeDate == date && activeGeneration == generation }
            ?.let { return@withContext awaitRefresh(it) }
        activeRefresh?.cancel()
        activeDate = date
        val request = ++generation
        activeGeneration = request
        val task = scope.async { fetch(date, request) }
        activeRefresh = task
        awaitRefresh(task)
    }

    private suspend fun awaitRefresh(task: Deferred<Boolean>): Boolean = try {
        task.await()
    } catch (e: CancellationException) {
        // A newer refresh can replace this shared task without cancelling its callers.
        currentCoroutineContext().ensureActive()
        true
    }

    private suspend fun fetch(date: LocalDate, request: Long): Boolean {
        if (progress.value?.date != date) progress.value = Progress(date, null)
        return try {
            val (summary, _) = repository.getEnrichedDailySummary(
                date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), withMeals = false
            )
            if (generation == request && calendar.refresh().date == date) {
                progress.value = Progress(date, summary)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("NutriusNotif", "Today's progress refresh failed", e)
            if (generation == request && progress.value?.summary == null) {
                progress.value = Progress(date, null, failed = true)
            }
            false
        }
    }
}
