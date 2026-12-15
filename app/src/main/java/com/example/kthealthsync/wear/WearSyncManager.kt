package com.example.kthealthsync.wear

import android.content.Context
import com.example.kthealthsync.AutocompleteResponseItem
import com.example.kthealthsync.DebugLogger
import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.model.NutrientGoals
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class WearSyncManager(
    private val context: Context,
    private val prefs: PreferencesManager = PreferencesManager(context.applicationContext)
) {
    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val messageClient by lazy { Wearable.getMessageClient(context) }
    private val nodeClient by lazy { Wearable.getNodeClient(context) }
    private val gson = Gson()

    suspend fun hasConnectedWatch(): Boolean = try {
        nodeClient.connectedNodes.await().isNotEmpty()
    } catch (_: Exception) {
        false
    }

    private fun untitledFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.CS -> "Bez názvu"
        AppLanguage.EN -> "Untitled"
        else -> "Без названия"
    }

    suspend fun syncDataToWatch(
        cookie: String,
        items: List<AutocompleteResponseItem>
    ) {
        if (cookie.isBlank()) return
        try {
            val resolvedLanguage = prefs.resolvedLanguageFlow.first()
            val untitled = untitledFor(resolvedLanguage)
            val wearItems = items.take(25).map { item ->
                WearFoodItem(
                    id = item.id ?: item.url.orEmpty(),
                    title = item.title ?: untitled,
                    energy = item.value,
                    unit = item.unit,
                    url = item.url
                )
            }
            val json = gson.toJson(wearItems)

            val email = prefs.emailFlow.first()
            val passHash = prefs.passwordHashFlow.first()

            val putDataMapReq = PutDataMapRequest.create(WearSyncConstants.PATH_SYNC_DATA).apply {
                dataMap.putString(WearSyncConstants.KEY_COOKIE, cookie)
                dataMap.putString(WearSyncConstants.KEY_EMAIL, email)
                dataMap.putString(WearSyncConstants.KEY_PASSWORD_HASH, passHash)
                dataMap.putString(WearSyncConstants.KEY_FAVORITES_JSON, json)
                dataMap.putString(WearSyncConstants.KEY_LANGUAGE, resolvedLanguage.code)
                dataMap.putBoolean(WearSyncConstants.KEY_LOGGED_OUT, false)
                dataMap.putLong(WearSyncConstants.KEY_TIMESTAMP, System.currentTimeMillis())
            }
            val request = putDataMapReq.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
            DebugLogger.addActionLog("WearSyncManager: Synced ${wearItems.size} items (lang=${resolvedLanguage.code}) to watch")
        } catch (e: Exception) {
            DebugLogger.addActionLog("WearSyncManager: Failed to sync data to watch: ${e.message}")
        }
    }

    suspend fun syncTodaySummaryToWatch(
        summary: DailySummary,
        diaryResponse: DiaryResponse?,
        goals: NutrientGoals
    ) {
        try {
            val resolvedLanguage = prefs.resolvedLanguageFlow.first()
            val now = System.currentTimeMillis()
            val snapshot = WearTodaySnapshotMapper.fromDailySummary(
                summary = summary,
                diaryResponse = diaryResponse,
                goals = goals,
                untitled = untitledFor(resolvedLanguage),
                updatedAt = now
            )
            val json = gson.toJson(snapshot)
            val putDataMapReq = PutDataMapRequest.create(WearSyncConstants.PATH_TODAY_SUMMARY).apply {
                dataMap.putString(WearSyncConstants.KEY_TODAY_JSON, json)
                dataMap.putBoolean(WearSyncConstants.KEY_LOGGED_OUT, false)
                dataMap.putLong(WearSyncConstants.KEY_TIMESTAMP, now)
            }
            dataClient.putDataItem(putDataMapReq.asPutDataRequest().setUrgent()).await()
            DebugLogger.addActionLog(
                "WearSyncManager: Synced today (${snapshot.date}, ${snapshot.kcal.roundToInt()}/${snapshot.kcalGoal.roundToInt()} kcal, ${snapshot.meals.size} meals) to watch"
            )
        } catch (e: Exception) {
            DebugLogger.addActionLog("WearSyncManager: Failed to sync today summary to watch: ${e.message}")
        }
    }

    suspend fun syncLanguageToWatch() {
        try {
            val resolvedLanguage = prefs.resolvedLanguageFlow.first()
            val putDataMapReq = PutDataMapRequest.create(WearSyncConstants.PATH_SYNC_LANGUAGE).apply {
                dataMap.putString(WearSyncConstants.KEY_LANGUAGE, resolvedLanguage.code)
                dataMap.putLong(WearSyncConstants.KEY_TIMESTAMP, System.currentTimeMillis())
            }
            dataClient.putDataItem(putDataMapReq.asPutDataRequest().setUrgent()).await()
            DebugLogger.addActionLog("WearSyncManager: Synced language=${resolvedLanguage.code} to watch")
        } catch (e: Exception) {
            DebugLogger.addActionLog("WearSyncManager: Failed to sync language to watch: ${e.message}")
        }
    }

    suspend fun clearWatchAuth() {
        try {
            val now = System.currentTimeMillis()
            val putDataMapReq = PutDataMapRequest.create(WearSyncConstants.PATH_SYNC_DATA).apply {
                dataMap.putString(WearSyncConstants.KEY_COOKIE, "")
                dataMap.putString(WearSyncConstants.KEY_EMAIL, "")
                dataMap.putString(WearSyncConstants.KEY_PASSWORD_HASH, "")
                dataMap.putString(WearSyncConstants.KEY_FAVORITES_JSON, "[]")
                dataMap.putBoolean(WearSyncConstants.KEY_LOGGED_OUT, true)
                dataMap.putLong(WearSyncConstants.KEY_TIMESTAMP, now)
            }
            dataClient.putDataItem(putDataMapReq.asPutDataRequest().setUrgent()).await()

            val clearTodayReq = PutDataMapRequest.create(WearSyncConstants.PATH_TODAY_SUMMARY).apply {
                dataMap.putString(WearSyncConstants.KEY_TODAY_JSON, "")
                dataMap.putBoolean(WearSyncConstants.KEY_LOGGED_OUT, true)
                dataMap.putLong(WearSyncConstants.KEY_TIMESTAMP, now)
            }
            dataClient.putDataItem(clearTodayReq.asPutDataRequest().setUrgent()).await()
            DebugLogger.addActionLog("WearSyncManager: Cleared watch auth & today data")
        } catch (e: Exception) {
            DebugLogger.addActionLog("WearSyncManager: Failed to clear watch auth: ${e.message}")
        }
    }

    suspend fun sendResult(nodeId: String, path: String, payload: ByteArray) {
        try {
            messageClient.sendMessage(nodeId, path, payload).await()
        } catch (e: Exception) {
            DebugLogger.addActionLog("WearSyncManager: Error sending result to $nodeId: ${e.message}")
        }
    }
}
