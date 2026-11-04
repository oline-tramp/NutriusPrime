package com.example.kthealthsync.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.kthealthsync.NutriusApplication
import com.example.kthealthsync.domain.time.CalendarDayClock

/** Inexact background wakeup; foreground/resume also reconcile the actual local date. */
class DayRolloverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as NutriusApplication
        app.calendar.recheck()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "daily-progress-rollover", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DailyProgressWorker>().build()
        )
    }

    companion object {
        private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(context, 1002,
            Intent(context, DayRolloverReceiver::class.java).setAction("com.example.kthealthsync.DAY_ROLLOVER"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun cancel(context: Context) {
            context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
        }

        fun schedule(context: Context, calendar: CalendarDayClock) {
            val day = calendar.refresh()
            val trigger = day.date.plusDays(1).atStartOfDay(day.zone).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java)
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent(context))
        }
    }
}

class DailyProgressWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as NutriusApplication
        return if (app.dailyProgress.refreshNow()) Result.success() else Result.retry()
    }
}
