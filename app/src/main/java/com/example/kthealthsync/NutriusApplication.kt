package com.example.kthealthsync

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.example.kthealthsync.domain.time.CalendarDayClock
import com.example.kthealthsync.notification.DailyProgressNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NutriusApplication : Application() {
    val calendar = CalendarDayClock()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var dailyProgress: DailyProgressNotifications
        private set

    override fun onCreate() {
        super.onCreate()
        dailyProgress = DailyProgressNotifications(this, calendar, scope)
        calendar.start(scope)
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                calendar.recheck()
                dailyProgress.refresh()
            }
        }, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }
}
