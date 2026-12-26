package com.example.kthealthsync

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.VisibleForTesting
import com.example.kthealthsync.data.nano.NanoDraftClient
import com.example.kthealthsync.data.repository.KalorickeRepository
import com.example.kthealthsync.domain.time.CalendarDayClock
import com.example.kthealthsync.notification.DailyProgressNotifications
import com.example.kthealthsync.sync.HealthConnectManager
import com.example.kthealthsync.wear.WearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NutriusApplication : Application() {
    @Volatile
    var calendar = CalendarDayClock()
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val preferencesManager: PreferencesManager by lazy { PreferencesManager(this) }
    val nanoDraftClient: NanoDraftClient by lazy { NanoDraftClient() }

    @Volatile
    private var _repository: KalorickeRepository? = null
    val repository: KalorickeRepository
        get() = _repository ?: synchronized(this) {
            _repository ?: KalorickeRepository(
                prefs = preferencesManager,
                nanoClient = nanoDraftClient
            ).also { _repository = it }
        }

    val healthConnectManager: HealthConnectManager by lazy { HealthConnectManager(this) }
    val wearSyncManager: WearSyncManager by lazy { WearSyncManager(this, preferencesManager) }

    lateinit var dailyProgress: DailyProgressNotifications
        private set

    @VisibleForTesting
    fun installTestingDependencies(
        api: KalorickeApiService? = null,
        testCalendar: CalendarDayClock? = null
    ) {
        if (testCalendar != null) {
            calendar = testCalendar
        }
        synchronized(this) {
            _repository = KalorickeRepository(
                api = api ?: RetrofitClient.instance,
                prefs = preferencesManager,
                nanoClient = nanoDraftClient
            )
        }
        dailyProgress = DailyProgressNotifications(
            context = this,
            calendar = calendar,
            scope = scope,
            prefs = preferencesManager,
            repository = repository
        )
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) {
            runCatching { preferencesManager.migratePlaintextCredentialsIfNeeded() }
        }
        dailyProgress = DailyProgressNotifications(
            context = this,
            calendar = calendar,
            scope = scope,
            prefs = preferencesManager,
            repository = repository
        )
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
