package com.example.kthealthsync.wear

import com.example.kthealthsync.AddFoodRequest
import com.example.kthealthsync.DebugLogger
import com.example.kthealthsync.NutriusApplication
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.UnitOption
import com.example.kthealthsync.data.repository.KalorickeRepository
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.model.DiaryEditResult
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class PhoneWearableListenerService : WearableListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()

    private val app: NutriusApplication? get() = applicationContext as? NutriusApplication
    private val prefs: PreferencesManager get() = app?.preferencesManager ?: PreferencesManager(applicationContext)
    private val repo: KalorickeRepository get() = app?.repository ?: KalorickeRepository(prefs = prefs)
    private val syncManager: WearSyncManager get() = app?.wearSyncManager ?: WearSyncManager(applicationContext, prefs)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val path = messageEvent.path
        val senderNodeId = messageEvent.sourceNodeId
        val payload = messageEvent.data

        when (path) {
            WearSyncConstants.PATH_ADD_FOOD -> {
                scope.launch {
                    handleAddFood(senderNodeId, payload)
                }
            }
            WearSyncConstants.PATH_EDIT_FOOD -> {
                scope.launch {
                    handleEditFood(senderNodeId, payload)
                }
            }
            WearSyncConstants.PATH_DELETE_FOOD -> {
                scope.launch {
                    handleDeleteFood(senderNodeId, payload)
                }
            }
            WearSyncConstants.PATH_SEARCH -> {
                scope.launch {
                    handleSearch(senderNodeId, payload)
                }
            }
            WearSyncConstants.PATH_REQUEST_SYNC -> {
                scope.launch {
                    handleRequestSync()
                }
            }
            else -> super.onMessageReceived(messageEvent)
        }
    }

    private suspend fun handleAddFood(senderNodeId: String, payload: ByteArray) {
        try {
            val json = String(payload, Charsets.UTF_8)
            val request = gson.fromJson(json, WearAddFoodRequest::class.java)
            DebugLogger.addActionLog("Wear request received: Add food ${request.title}, multiplier=${request.multiplier}")

            val resolvedUnitTitle = request.unitTitle.takeIf { !it.isNullOrBlank() } ?: "1 g"
            val addRequest = AddFoodRequest(
                guid = request.guid,
                title = request.title,
                url = request.url,
                date = request.date,
                multiplier = request.multiplier,
                diaryTimeGuid = request.diaryTimeGuid,
                unitGuid = request.unitGuid,
                unitOptions = listOf(UnitOption(request.unitGuid, resolvedUnitTitle, 1.0))
            )

            val lang = prefs.resolvedLanguageFlow.first()
            val response = repo.addFoodstuff(addRequest)
            val isSuccess = response.code == 0 || response.code == 200
            val defaultMsg = when (lang) {
                AppLanguage.CS -> if (isSuccess) "Přidáno!" else "Chyba ${response.code}"
                AppLanguage.EN -> if (isSuccess) "Added!" else "Error ${response.code}"
                else -> if (isSuccess) "Добавлено!" else "Ошибка ${response.code}"
            }
            val result = WearAddFoodResult(
                success = isSuccess,
                message = response.message ?: defaultMsg
            )
            val responseJson = gson.toJson(result).toByteArray(Charsets.UTF_8)
            syncManager.sendResult(senderNodeId, WearSyncConstants.PATH_ADD_FOOD_RESULT, responseJson)
            DebugLogger.addActionLog("Wear add food result sent: success=$isSuccess")
            if (isSuccess) {
                pushTodaySummaryToWatch()
            }
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear add food failed: ${e.message}")
            val lang = runCatching { prefs.resolvedLanguageFlow.first() }
                .getOrDefault(AppLanguage.EN)
            val code = (e as? retrofit2.HttpException)?.code()
            val userMsg = if (code == 302 || code == 401) {
                when (lang) {
                    AppLanguage.CS -> "Relace vypršela. Otevřete aplikaci v telefonu"
                    AppLanguage.EN -> "Session expired. Open the app on your phone"
                    else -> "Сессия истекла. Откройте приложение на телефоне"
                }
            } else {
                e.message ?: when (lang) {
                    AppLanguage.CS -> "Chyba přidání"
                    AppLanguage.EN -> "Failed to add"
                    else -> "Ошибка добавления"
                }
            }
            val errorResult = WearAddFoodResult(success = false, message = userMsg)
            syncManager.sendResult(
                senderNodeId,
                WearSyncConstants.PATH_ADD_FOOD_RESULT,
                gson.toJson(errorResult).toByteArray(Charsets.UTF_8)
            )
        }
    }

    private suspend fun handleEditFood(senderNodeId: String, payload: ByteArray) {
        val lang = runCatching { prefs.resolvedLanguageFlow.first() }.getOrDefault(AppLanguage.EN)
        try {
            val json = String(payload, Charsets.UTF_8)
            val request = gson.fromJson(json, WearEditFoodRequest::class.java)
            DebugLogger.addActionLog(
                "Wear request received: Edit food ${request.entryId} (${request.title}), " +
                    "multiplier=${request.multiplier}, slot=${request.currentMealSlotId}->${request.targetMealSlotId}"
            )

            if (request.entryId.isBlank()) {
                val fail = WearEditFoodResult(false, "Missing entry ID")
                syncManager.sendResult(
                    senderNodeId,
                    WearSyncConstants.PATH_EDIT_FOOD_RESULT,
                    gson.toJson(fail).toByteArray(Charsets.UTF_8)
                )
                return
            }

            var resolvedUnitGuid = request.unitGuid.ifBlank { "0000000000000001" }
            var resolvedUnitTitle = request.unitTitle.ifBlank { "1 g" }
            if (request.foodGuid.isNotBlank() &&
                resolvedUnitGuid == "0000000000000001" &&
                resolvedUnitTitle.contains("ml", ignoreCase = true)
            ) {
                runCatching {
                    val opts = repo.getFoodForm(request.foodGuid).data?.unitOptions.orEmpty()
                    val base = opts.firstOrNull { it.multiplier == 1.0 && !it.id.isNullOrBlank() }
                    if (base != null) {
                        resolvedUnitGuid = base.id!!
                        base.title?.takeIf { it.isNotBlank() }?.let { resolvedUnitTitle = it }
                    }
                }
            }

            val editRequest = AddFoodRequest(
                guid = request.foodGuid,
                title = request.title,
                url = request.url,
                date = request.date,
                multiplier = request.multiplier,
                diaryTimeGuid = request.targetMealSlotId,
                unitGuid = resolvedUnitGuid,
                unitOptions = listOf(UnitOption(resolvedUnitGuid, resolvedUnitTitle, 1.0))
            )

            val editRes = repo.editFoodEntry(
                oldEntryId = request.entryId,
                request = editRequest,
                currentMealTimeId = request.currentMealSlotId.takeIf { it.isNotBlank() },
                currentDate = request.date.takeIf { it.isNotBlank() }
            )

            val isSuccess = editRes == DiaryEditResult.SUCCESS
            val msg = if (isSuccess) {
                when (lang) {
                    AppLanguage.CS -> "Uloženo!"
                    AppLanguage.EN -> "Saved!"
                    else -> "Сохранено!"
                }
            } else {
                when (lang) {
                    AppLanguage.CS -> "Chyba uložení"
                    AppLanguage.EN -> "Failed to save"
                    else -> "Ошибка сохранения"
                }
            }
            val result = WearEditFoodResult(success = isSuccess, message = msg)
            syncManager.sendResult(
                senderNodeId,
                WearSyncConstants.PATH_EDIT_FOOD_RESULT,
                gson.toJson(result).toByteArray(Charsets.UTF_8)
            )
            DebugLogger.addActionLog("Wear edit food result sent: success=$isSuccess ($editRes)")
            if (isSuccess) {
                pushTodaySummaryToWatch()
            }
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear edit food failed: ${e.message}")
            val code = (e as? retrofit2.HttpException)?.code()
            val userMsg = if (code == 302 || code == 401) {
                when (lang) {
                    AppLanguage.CS -> "Relace vypršela. Otevřete aplikaci v telefonu"
                    AppLanguage.EN -> "Session expired. Open the app on your phone"
                    else -> "Сессия истекла. Откройте приложение на телефоне"
                }
            } else {
                e.message ?: when (lang) {
                    AppLanguage.CS -> "Chyba uložení"
                    AppLanguage.EN -> "Failed to save"
                    else -> "Ошибка сохранения"
                }
            }
            val fail = WearEditFoodResult(false, userMsg)
            syncManager.sendResult(
                senderNodeId,
                WearSyncConstants.PATH_EDIT_FOOD_RESULT,
                gson.toJson(fail).toByteArray(Charsets.UTF_8)
            )
        }
    }

    private suspend fun handleDeleteFood(senderNodeId: String, payload: ByteArray) {
        val lang = runCatching { prefs.resolvedLanguageFlow.first() }.getOrDefault(AppLanguage.EN)
        try {
            val json = String(payload, Charsets.UTF_8)
            val request = gson.fromJson(json, WearDeleteFoodRequest::class.java)
            DebugLogger.addActionLog("Wear request received: Delete food ${request.entryId}")

            if (request.entryId.isBlank()) {
                val fail = WearDeleteFoodResult(false, "Missing entry ID")
                syncManager.sendResult(
                    senderNodeId,
                    WearSyncConstants.PATH_DELETE_FOOD_RESULT,
                    gson.toJson(fail).toByteArray(Charsets.UTF_8)
                )
                return
            }

            val deleteRes = repo.deleteDiaryEntries(setOf(request.entryId))
            if (deleteRes.isSuccess) {
                if (request.date.isNotBlank()) {
                    repo.invalidateDiaryCache(request.date)
                }
                val msg = when (lang) {
                    AppLanguage.CS -> "Smazáno"
                    AppLanguage.EN -> "Deleted"
                    else -> "Удалено"
                }
                val ok = WearDeleteFoodResult(true, msg)
                syncManager.sendResult(
                    senderNodeId,
                    WearSyncConstants.PATH_DELETE_FOOD_RESULT,
                    gson.toJson(ok).toByteArray(Charsets.UTF_8)
                )
                pushTodaySummaryToWatch()
            } else {
                val errMsg = deleteRes.exceptionOrNull()?.message ?: when (lang) {
                    AppLanguage.CS -> "Chyba mazání"
                    AppLanguage.EN -> "Delete failed"
                    else -> "Ошибка удаления"
                }
                val fail = WearDeleteFoodResult(false, errMsg)
                syncManager.sendResult(
                    senderNodeId,
                    WearSyncConstants.PATH_DELETE_FOOD_RESULT,
                    gson.toJson(fail).toByteArray(Charsets.UTF_8)
                )
            }
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear delete food failed: ${e.message}")
            val errMsg = e.message ?: when (lang) {
                AppLanguage.CS -> "Chyba mazání"
                AppLanguage.EN -> "Delete failed"
                else -> "Ошибка удаления"
            }
            val fail = WearDeleteFoodResult(false, errMsg)
            syncManager.sendResult(
                senderNodeId,
                WearSyncConstants.PATH_DELETE_FOOD_RESULT,
                gson.toJson(fail).toByteArray(Charsets.UTF_8)
            )
        }
    }

    private suspend fun handleSearch(senderNodeId: String, payload: ByteArray) {
        try {
            val query = String(payload, Charsets.UTF_8).trim()
            if (query.isBlank()) return

            val lang = prefs.resolvedLanguageFlow.first()
            val results = repo.searchFood(query, emptyList(), page = 0, language = lang)
            val untitled = when (lang) {
                AppLanguage.CS -> "Bez názvu"
                AppLanguage.EN -> "Untitled"
                else -> "Без названия"
            }

            val wearItems = results.take(15).map { item ->
                WearFoodItem(
                    id = item.id ?: item.url.orEmpty(),
                    title = item.title ?: untitled,
                    energy = item.value,
                    unit = item.unit,
                    url = item.url
                )
            }

            val responseJson = gson.toJson(wearItems).toByteArray(Charsets.UTF_8)
            syncManager.sendResult(senderNodeId, WearSyncConstants.PATH_SEARCH_RESULT, responseJson)
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear search error: ${e.message}")
        }
    }

    private suspend fun handleRequestSync() {
        syncManager.syncLanguageToWatch()
        val cookie = prefs.cookieFlow.first()
        if (cookie.isBlank()) return

        try {
            val frequent = repo.getFrequentFoodstuff(limit = 15)
            val favorites = repo.getFavoriteFoodstuff(limit = 15)
            val combined = (frequent + favorites).distinctBy { it.id }
            val freshCookie = prefs.cookieFlow.first().ifBlank { cookie }
            syncManager.syncDataToWatch(freshCookie, combined)
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear handleRequestSync favorites error: ${e.message}")
        }

        pushTodaySummaryToWatch()
    }

    private suspend fun pushTodaySummaryToWatch() {
        val cookie = prefs.cookieFlow.first()
        if (cookie.isBlank()) return
        try {
            val today = app?.calendar?.refresh()?.date ?: LocalDate.now()
            val todayStr = today.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            val (summary, diary) = repo.getEnrichedDailySummary(todayStr, withMeals = false)
            val goals = repo.fetchNutrientGoalsFromApi() ?: prefs.nutrientGoalsFlow.first()
            syncManager.syncTodaySummaryToWatch(summary, diary, goals)
        } catch (e: Exception) {
            DebugLogger.addActionLog("Wear pushTodaySummaryToWatch error: ${e.message}")
        }
    }
}
