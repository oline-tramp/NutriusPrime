package com.example.kthealthsync.ui.dashboard

import android.app.Application
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kthealthsync.AddCustomFoodRequest
import com.example.kthealthsync.AddFoodRequest
import com.example.kthealthsync.DebugLogger
import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.FoodFormResponse
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.MealTime
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.UnitOption
import com.example.kthealthsync.data.repository.KalorickeRepository
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.model.DiaryEditResult
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.HydrationCalculator
import com.example.kthealthsync.domain.util.NutrientParser
import com.example.kthealthsync.sync.DailySummaryRecords
import com.example.kthealthsync.sync.HealthConnectManager
import com.example.kthealthsync.ui.LatestRequest
import java.time.LocalDate
import com.example.kthealthsync.NutriusApplication
import com.example.kthealthsync.domain.time.DiaryDay
import com.example.kthealthsync.domain.time.DiaryDateState
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DashboardUiState {
    data object Loading : DashboardUiState
    data class Success(
        val date: LocalDate,
        val summary: DailySummary,
        val diaryResponse: DiaryResponse? = null
    ) : DashboardUiState
    data class Error(val message: String) : DashboardUiState
}

class DashboardViewModel(application: Application, private val savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val app = application as NutriusApplication
    private val prefs get() = app.preferencesManager
    private val repository get() = app.repository
    private val healthConnectManager get() = app.healthConnectManager
    private val dailyRequest = LatestRequest()

    val calendarDay get() = app.calendar.day
    private val dateState = DiaryDateState(app.calendar.refresh().date,
        savedState.get<String>("diaryFixedDate")?.let { DiaryDay.Fixed(LocalDate.parse(it)) } ?: DiaryDay.Today)
    private val _selectedDate = MutableStateFlow(dateState.displayedDate)
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    /** Keep the date of an in-progress form stable across midnight and activity resumes. */
    fun holdDate(): () -> Unit {
        val token = dateState.hold()
        return {
            dateState.release(token)
            reconcileDay()
        }
    }

    fun reconcileDay(): Boolean {
        val today = app.calendar.refresh().date
        if (!dateState.reconcile(today)) return false
        _selectedDate.value = dateState.displayedDate
        loadDailyData()
        return true
    }

    fun onResume() {
        app.calendar.recheck()
        if (!reconcileDay()) refresh(silent = true)
        app.dailyProgress.refresh()
    }

    fun selectToday() = selectDate(app.calendar.refresh().date)

    private val _withMeals = MutableStateFlow(false)
    val withMeals: StateFlow<Boolean> = _withMeals.asStateFlow()

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val nutrientGoals: StateFlow<NutrientGoals> = prefs.nutrientGoalsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = NutrientGoals()
    )

    val cookie: StateFlow<String> = prefs.cookieFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    init {
        loadDailyData()
        viewModelScope.launch {
            calendarDay.collect { reconcileDay() }
        }
        viewModelScope.launch {
            com.example.kthealthsync.data.repository.DiaryUpdateEvents.events.collect {
                refresh(silent = true)
            }
        }
    }

    private fun syncGoals() {
        viewModelScope.launch {
            try {
                val currentCookie = prefs.cookieFlow.first()
                if (currentCookie.isNotEmpty()) {
                    val freshGoals = repository.fetchNutrientGoalsFromApi()
                    val currentState = _uiState.value
                    val today = app.calendar.refresh().date
                    if (freshGoals != null && currentState is DashboardUiState.Success && currentState.date == today) {
                        launch(Dispatchers.IO) {
                            app.wearSyncManager.syncTodaySummaryToWatch(
                                summary = currentState.summary,
                                diaryResponse = currentState.diaryResponse,
                                goals = freshGoals
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    fun selectDate(date: LocalDate) {
        val today = app.calendar.refresh().date
        if (!date.isAfter(today)) {
            dateState.select(date, today)
            savedState["diaryFixedDate"] = (dateState.selection as? DiaryDay.Fixed)?.date?.toString()
            _selectedDate.value = dateState.displayedDate
            loadDailyData()
        }
    }

    fun nextDay() {
        val next = _selectedDate.value.plusDays(1)
        selectDate(next)
    }

    fun prevDay() {
        val prev = _selectedDate.value.minusDays(1)
        selectDate(prev)
    }

    fun toggleWithMeals(withMeals: Boolean) {
        _withMeals.value = withMeals
        loadDailyData(silent = true)
    }

    fun refresh(silent: Boolean = false) {
        _isRefreshing.value = true
        val dateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(dateStr)
        viewModelScope.launch {
            repository.fetchNutrientGoalsFromApi(force = true)
        }
        loadDailyData(silent = silent)
    }

    fun addEntryOptimistic(
        title: String,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        fiber: Double,
        sugar: Double,
        salt: Double,
        unitStr: String,
        mealTimeId: String?
    ) {
        val currentState = _uiState.value
        if (currentState is DashboardUiState.Success && currentState.date == _selectedDate.value && currentState.diaryResponse?.data?.times != null) {
            val targetMealId = mealTimeId ?: "1"
            val tempId = "temp_${System.currentTimeMillis()}"
            val newFood = Foodstuff(
                id = tempId,
                title = title,
                name = title,
                energy = String.format(Locale.US, "%.1f", kcal),
                protein = String.format(Locale.US, "%.1f", protein),
                carbohydrate = String.format(Locale.US, "%.1f", carbs),
                fat = String.format(Locale.US, "%.1f", fat),
                fiber = String.format(Locale.US, "%.1f", fiber),
                sugar = String.format(Locale.US, "%.1f", sugar),
                salt = String.format(Locale.US, "%.1f", salt),
                unit = unitStr
            )

            val existingTimes = currentState.diaryResponse.data.times
            val hasTargetMeal = existingTimes.any { it.id == targetMealId }
            val mappedTimes = existingTimes.map { mealTime ->
                if (mealTime.id == targetMealId) {
                    val existing = mealTime.foodstuff ?: emptyList()
                    mealTime.copy(foodstuff = existing + newFood)
                } else {
                    mealTime
                }
            }
            val updatedTimes = if (hasTargetMeal) {
                mappedTimes
            } else {
                mappedTimes + MealTime(id = targetMealId, foodstuff = listOf(newFood))
            }

            val updatedDiary = currentState.diaryResponse.copy(
                data = currentState.diaryResponse.data.copy(times = updatedTimes)
            )

            val currentSummary = currentState.summary
            val updatedSummary = currentSummary.copy(
                kcal = currentSummary.kcal + kcal,
                protein = currentSummary.protein + protein,
                carb = currentSummary.carb + carbs,
                fat = currentSummary.fat + fat,
                fiber = currentSummary.fiber + fiber,
                sugar = currentSummary.sugar + sugar,
                salt = currentSummary.salt + salt
            )

            _uiState.value = currentState.copy(summary = updatedSummary, diaryResponse = updatedDiary)
            updateNotificationIfToday(updatedSummary, currentState.date)
            Log.d("NutriusAdd", "Optimistic add applied for $title ($kcal kcal to meal $targetMealId)")
            DebugLogger.addActionLog("Optimistic add: $title ($kcal kcal to meal $targetMealId)")
        }
    }

    fun deleteEntries(
        ids: Collection<String>,
        targetDate: LocalDate? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val targetIds = ids.filterNot { it.isBlank() || it.startsWith("temp_") }.toSet()
        if (targetIds.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        val effectiveDate = targetDate ?: _selectedDate.value
        val dateStr = effectiveDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

        // Optimistic UI update: only mutate UI state if it matches the exact target date
        val currentState = _uiState.value
        if (currentState is DashboardUiState.Success && currentState.date == effectiveDate && currentState.diaryResponse?.data?.times != null) {
            val allTimes = currentState.diaryResponse.data.times
            val removedFoods = allTimes.flatMap { it.foodstuff ?: emptyList() }.filter { targetIds.contains(it.id) }
            val updatedTimes = allTimes.map { mealTime ->
                val remaining = mealTime.foodstuff?.filterNot { targetIds.contains(it.id) }
                mealTime.copy(foodstuff = remaining)
            }
            val updatedDiary = currentState.diaryResponse.copy(
                data = currentState.diaryResponse.data.copy(times = updatedTimes)
            )
            val updatedSummary = recalculateOptimisticSummary(currentState.summary, removedFoods)
            _uiState.value = currentState.copy(summary = updatedSummary, diaryResponse = updatedDiary)
            updateNotificationIfToday(updatedSummary, currentState.date)
        }

        repository.invalidateDiaryCache(dateStr)
        viewModelScope.launch {
            val result = repository.deleteDiaryEntries(targetIds)
            // Invalidate again after server call in case an in-flight fetch repopulated pre-delete cache
            repository.invalidateDiaryCache(dateStr)
            if (_selectedDate.value == effectiveDate) {
                loadDailyData(silent = true)
            }
            onComplete?.invoke(result.isSuccess)
        }
    }

    fun moveEntries(
        ids: Collection<String>,
        targetTimeId: String,
        targetDate: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val targetIds = ids.filterNot { it.isBlank() || it.startsWith("temp_") }.toSet()
        if (targetIds.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        Log.d("NutriusDrag", "moveEntries called: targetIds=$targetIds, targetTimeId=$targetTimeId, targetDate=$targetDate")
        DebugLogger.addActionLog("moveEntries: $targetIds to meal $targetTimeId, date=$targetDate")

        val sourceDate = _selectedDate.value
        val dateStr = sourceDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(dateStr)
        if (!targetDate.isNullOrBlank()) {
            repository.invalidateDiaryCache(targetDate)
        }

        val currentState = _uiState.value
        val isDifferentDay = !targetDate.isNullOrBlank() && targetDate != dateStr

        if (currentState is DashboardUiState.Success && currentState.date == sourceDate && currentState.diaryResponse?.data?.times != null) {
            val allTimes = currentState.diaryResponse.data.times
            val movedFoods = allTimes.flatMap { it.foodstuff ?: emptyList() }.filter { targetIds.contains(it.id) }
            Log.d("NutriusDrag", "Found ${movedFoods.size} moved foods for optimistic update")

            val updatedTimes = if (isDifferentDay) {
                allTimes.map { mealTime ->
                    val remaining = mealTime.foodstuff?.filterNot { targetIds.contains(it.id) }
                    mealTime.copy(foodstuff = remaining)
                }
            } else {
                val hasTargetMeal = allTimes.any { it.id == targetTimeId }
                val mapped = allTimes.map { mealTime ->
                    val remaining = mealTime.foodstuff?.filterNot { targetIds.contains(it.id) } ?: emptyList()
                    if (mealTime.id == targetTimeId) {
                        mealTime.copy(foodstuff = remaining + movedFoods)
                    } else {
                        mealTime.copy(foodstuff = remaining)
                    }
                }
                if (hasTargetMeal) mapped else mapped + MealTime(id = targetTimeId, foodstuff = movedFoods)
            }

            val updatedDiary = currentState.diaryResponse.copy(
                data = currentState.diaryResponse.data.copy(times = updatedTimes)
            )
            val updatedSummary = if (isDifferentDay) {
                recalculateOptimisticSummary(currentState.summary, movedFoods)
            } else {
                currentState.summary
            }
            _uiState.value = currentState.copy(summary = updatedSummary, diaryResponse = updatedDiary)
            updateNotificationIfToday(updatedSummary, currentState.date)
            Log.d("NutriusDrag", "Optimistic UI state applied successfully")
        } else {
            Log.w("NutriusDrag", "Cannot apply optimistic update: currentState is not Success or times is null")
        }

        viewModelScope.launch {
            try {
                val result = repository.moveDiaryEntries(targetIds, targetTimeId, targetDate)
                Log.d("NutriusDrag", "repository.moveDiaryEntries result: isSuccess=${result.isSuccess}")
                repository.invalidateDiaryCache(dateStr)
                if (!targetDate.isNullOrBlank()) {
                    repository.invalidateDiaryCache(targetDate)
                }
                val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                if (currentSelectedStr == dateStr || currentSelectedStr == targetDate) {
                    loadDailyData(silent = true)
                }
                onComplete?.invoke(result.isSuccess)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("NutriusDrag", "repository.moveDiaryEntries exception: ${e.message}", e)
                DebugLogger.addActionLog("moveDiaryEntries error: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    suspend fun getFoodForm(guid: String): FoodFormResponse {
        return repository.getFoodForm(guid)
    }

    suspend fun getFoodMacros(itemUrl: String, formUrl: String?): Map<String, Double> {
        return repository.getFoodMacrosFromWeb(itemUrl, formUrl)
    }

    fun addFoodEntry(
        request: AddFoodRequest,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val dateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(dateStr)
        if (request.date.isNotBlank() && request.date != dateStr) {
            repository.invalidateDiaryCache(request.date)
        }
        viewModelScope.launch {
            try {
                val addResp = repository.addFoodstuff(request)
                repository.invalidateDiaryCache(dateStr)
                if (request.date.isNotBlank() && request.date != dateStr) {
                    repository.invalidateDiaryCache(request.date)
                }
                if (addResp.code == 0 || addResp.code == null) {
                    val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    if (currentSelectedStr == dateStr || currentSelectedStr == request.date) {
                        loadDailyData(silent = true)
                    }
                    onComplete?.invoke(true)
                } else {
                    DebugLogger.addActionLog("addFoodEntry failed to add: ${addResp.message}")
                    onComplete?.invoke(false)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("NutriusPrime", "addFoodEntry error: ${e.message}", e)
                DebugLogger.addActionLog("addFoodEntry error: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun applyOptimisticFoodEdit(
        oldEntryId: String,
        targetTimeId: String,
        targetDateStr: String?,
        updatedFood: Foodstuff
    ) {
        val dateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(dateStr)
        if (!targetDateStr.isNullOrBlank()) {
            repository.invalidateDiaryCache(targetDateStr)
        }
        val currentState = _uiState.value
        if (currentState is DashboardUiState.Success && currentState.date == _selectedDate.value && currentState.diaryResponse?.data?.times != null) {
            val allTimes = currentState.diaryResponse.data.times
            val oldFood = allTimes.flatMap { it.foodstuff ?: emptyList() }.firstOrNull { it.id == oldEntryId }
            if (oldFood == null) return

            val isDifferentDay = !targetDateStr.isNullOrBlank() &&
                    targetDateStr != _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

            val updatedTimes = if (isDifferentDay) {
                allTimes.map { mealTime ->
                    val remaining = mealTime.foodstuff?.filterNot { it.id == oldEntryId }
                    mealTime.copy(foodstuff = remaining)
                }
            } else {
                val hasTargetMeal = allTimes.any { it.id == targetTimeId }
                val mapped = allTimes.map { mealTime ->
                    val hasOld = mealTime.foodstuff?.any { it.id == oldEntryId } == true
                    if (mealTime.id == targetTimeId) {
                        if (hasOld) {
                            val newFoods = mealTime.foodstuff?.map {
                                if (it.id == oldEntryId) updatedFood else it
                            }
                            mealTime.copy(foodstuff = newFoods)
                        } else {
                            val remaining = mealTime.foodstuff?.filterNot { it.id == oldEntryId } ?: emptyList()
                            mealTime.copy(foodstuff = remaining + updatedFood)
                        }
                    } else {
                        val remaining = mealTime.foodstuff?.filterNot { it.id == oldEntryId }
                        mealTime.copy(foodstuff = remaining)
                    }
                }
                if (hasTargetMeal) mapped else mapped + MealTime(id = targetTimeId, foodstuff = listOf(updatedFood))
            }

            val diffSummary = if (isDifferentDay) {
                recalculateOptimisticSummary(currentState.summary, listOf(oldFood))
            } else {
                val oldKcal = NutrientParser.parseNutrient(oldFood.energy)
                val newKcal = NutrientParser.parseNutrient(updatedFood.energy)
                val oldProt = NutrientParser.parseNutrient(oldFood.protein)
                val newProt = NutrientParser.parseNutrient(updatedFood.protein)
                val oldFat = NutrientParser.parseNutrient(oldFood.fat)
                val newFat = NutrientParser.parseNutrient(updatedFood.fat)
                val oldCarb = NutrientParser.parseNutrient(oldFood.carbohydrate)
                val newCarb = NutrientParser.parseNutrient(updatedFood.carbohydrate)
                val oldSugar = NutrientParser.parseNutrient(oldFood.sugar)
                val newSugar = NutrientParser.parseNutrient(updatedFood.sugar)
                val oldSalt = NutrientParser.parseNutrient(oldFood.salt)
                val newSalt = NutrientParser.parseNutrient(updatedFood.salt)
                val oldFiber = NutrientParser.parseNutrient(oldFood.fiber)
                val newFiber = NutrientParser.parseNutrient(updatedFood.fiber)
                val oldWater = HydrationCalculator.parseLiquidVolumeMl(oldFood, repository::getFoodCategorySync)
                val newWater = HydrationCalculator.parseLiquidVolumeMl(updatedFood, repository::getFoodCategorySync)

                currentState.summary.copy(
                    kcal = (currentState.summary.kcal - oldKcal + newKcal).coerceAtLeast(0.0),
                    protein = (currentState.summary.protein - oldProt + newProt).coerceAtLeast(0.0),
                    fat = (currentState.summary.fat - oldFat + newFat).coerceAtLeast(0.0),
                    carb = (currentState.summary.carb - oldCarb + newCarb).coerceAtLeast(0.0),
                    sugar = (currentState.summary.sugar - oldSugar + newSugar).coerceAtLeast(0.0),
                    salt = (currentState.summary.salt - oldSalt + newSalt).coerceAtLeast(0.0),
                    fiber = (currentState.summary.fiber - oldFiber + newFiber).coerceAtLeast(0.0),
                    water = (currentState.summary.water - oldWater + newWater).coerceAtLeast(0.0)
                )
            }

            val updatedDiary = currentState.diaryResponse.copy(
                data = currentState.diaryResponse.data.copy(times = updatedTimes)
            )
            _uiState.value = currentState.copy(summary = diffSummary, diaryResponse = updatedDiary)
            updateNotificationIfToday(diffSummary, currentState.date)
        }
    }

    fun editFoodEntry(
        oldEntryId: String,
        request: AddFoodRequest,
        currentMealTimeId: String? = null,
        currentDate: String? = null,
        updatedFood: Foodstuff? = null,
        onComplete: (DiaryEditResult) -> Unit
    ) {
        val sourceDateStr = currentDate?.takeIf { it.isNotBlank() }
            ?: _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(sourceDateStr)
        if (request.date.isNotBlank() && request.date != sourceDateStr) {
            repository.invalidateDiaryCache(request.date)
        }
        if (updatedFood != null) {
            applyOptimisticFoodEdit(
                oldEntryId = oldEntryId,
                targetTimeId = request.diaryTimeGuid,
                targetDateStr = request.date,
                updatedFood = updatedFood
            )
        }
        viewModelScope.launch {
            val result = try {
                repository.editFoodEntry(oldEntryId, request, currentMealTimeId, currentDate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DebugLogger.addActionLog("editFoodEntry error: ${e.message}")
                DiaryEditResult.ADD_FAILED
            }
            repository.invalidateDiaryCache(sourceDateStr)
            if (request.date.isNotBlank() && request.date != sourceDateStr) {
                repository.invalidateDiaryCache(request.date)
            }
            val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            if (currentSelectedStr == sourceDateStr || currentSelectedStr == request.date) {
                // Refresh after partial success too, to show the actual server state.
                loadDailyData(silent = true)
            }
            onComplete(result)
        }
    }

    suspend fun getPersonalMealForm(guid: String): com.example.kthealthsync.domain.model.PersonalMealForm =
        repository.getPersonalMealForm(guid)

    fun addPersonalMeal(
        request: com.google.gson.JsonObject,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val currentDateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(currentDateStr)
        val reqDate = request.get("date")?.takeIf { !it.isJsonNull }?.asString
        if (!reqDate.isNullOrBlank() && reqDate != currentDateStr) {
            repository.invalidateDiaryCache(reqDate)
        }
        viewModelScope.launch {
            try {
                val resp = repository.addPersonalMeal(request)
                repository.invalidateDiaryCache(currentDateStr)
                if (!reqDate.isNullOrBlank() && reqDate != currentDateStr) {
                    repository.invalidateDiaryCache(reqDate)
                }
                if (resp.code == 0 || resp.code == null) {
                    val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    if (currentSelectedStr == currentDateStr || currentSelectedStr == reqDate) {
                        loadDailyData(silent = true)
                    }
                    onComplete?.invoke(true)
                } else {
                    DebugLogger.addActionLog("addPersonalMeal failed: ${resp.message}")
                    onComplete?.invoke(false)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                DebugLogger.addActionLog("addPersonalMeal error: ${e.message}")
                onComplete?.invoke(false)
            }
        }
    }

    fun editPersonalMealEntry(
        oldEntryId: String,
        request: com.google.gson.JsonObject,
        targetTimeId: String? = null,
        targetDateStr: String? = null,
        updatedFood: Foodstuff? = null,
        onComplete: (DiaryEditResult) -> Unit
    ) {
        val sourceDateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(sourceDateStr)
        if (!targetDateStr.isNullOrBlank() && targetDateStr != sourceDateStr) {
            repository.invalidateDiaryCache(targetDateStr)
        }
        if (updatedFood != null && targetTimeId != null) {
            applyOptimisticFoodEdit(
                oldEntryId = oldEntryId,
                targetTimeId = targetTimeId,
                targetDateStr = targetDateStr,
                updatedFood = updatedFood
            )
        }
        viewModelScope.launch {
            val result = try {
                repository.editPersonalMealEntry(oldEntryId, request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DebugLogger.addActionLog("editPersonalMealEntry error: ${e.message}")
                DiaryEditResult.ADD_FAILED
            }
            repository.invalidateDiaryCache(sourceDateStr)
            if (!targetDateStr.isNullOrBlank() && targetDateStr != sourceDateStr) {
                repository.invalidateDiaryCache(targetDateStr)
            }
            val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            if (currentSelectedStr == sourceDateStr || currentSelectedStr == targetDateStr) {
                loadDailyData(silent = true)
            }
            onComplete(result)
        }
    }

    suspend fun isPersonalMeal(food: Foodstuff): Boolean {
        if (food.isRecipe == true || !food.components.isNullOrEmpty() || !food.guidRecipe.isNullOrBlank() ||
            food.type == "meal" || food.guidType == "meal") return true
        val cookie = repository.getCookie()
        if (cookie.isEmpty()) return false
        val mealMap = repository.getMealMap(cookie)
        val name = food.title ?: food.name ?: food.nazev ?: ""
        val guid = food.guid ?: food.guidRecipe ?: ""
        return mealMap.containsKey(name) || (guid.isNotBlank() && mealMap.containsValue(guid))
    }

    suspend fun getPersonalMealGuid(food: Foodstuff): String? {
        val candidate = food.guidRecipe?.takeIf { it.isNotBlank() }
            ?: (if (food.guidType != "meal") food.guidType else null)?.takeIf { it.isNotBlank() }
            ?: (if (food.guid != "meal") food.guid else null)?.takeIf { it.isNotBlank() }
        val cookie = repository.getCookie()
        if (cookie.isEmpty()) return candidate
        val mealMap = repository.getMealMap(cookie)
        val name = food.title ?: food.name ?: food.nazev ?: ""
        return if (candidate != null && mealMap.containsValue(candidate)) candidate
            else mealMap[name] ?: candidate
    }

    suspend fun setFoodFavorite(guid: String, favorite: Boolean): Result<Boolean> =
        repository.setFoodFavorite(guid, favorite)

    fun isCustomFood(food: Foodstuff): Boolean {
        if (food.isRecipe == true || !food.components.isNullOrEmpty() || !food.guidRecipe.isNullOrBlank() ||
            food.type == "meal" || food.guidType == "meal") return false
        val guid = food.guidRecipe?.takeIf { it.isNotBlank() }
            ?: (if (food.guidType != "meal") food.guidType else null)?.takeIf { it.isNotBlank() }
            ?: (if (food.guid != "meal") food.guid else null)?.takeIf { it.isNotBlank() }
        return guid == null || guid == "0" || (guid.isBlank() && food.url.isNullOrBlank())
    }

    fun editCustomFoodEntry(
        oldEntryId: String,
        request: AddCustomFoodRequest,
        updatedFood: Foodstuff? = null,
        onResult: (DiaryEditResult) -> Unit
    ) {
        val sourceDateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(sourceDateStr)
        if (request.date.isNotBlank() && request.date != sourceDateStr) {
            repository.invalidateDiaryCache(request.date)
        }
        if (updatedFood != null) {
            applyOptimisticFoodEdit(
                oldEntryId = oldEntryId,
                targetTimeId = request.diaryTimeGuid,
                targetDateStr = request.date,
                updatedFood = updatedFood
            )
        }
        viewModelScope.launch {
            val result = repository.editCustomFoodEntry(oldEntryId, request)
            repository.invalidateDiaryCache(sourceDateStr)
            if (request.date.isNotBlank() && request.date != sourceDateStr) {
                repository.invalidateDiaryCache(request.date)
            }
            val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            if (currentSelectedStr == sourceDateStr || currentSelectedStr == request.date) {
                loadDailyData(silent = true)
            }
            onResult(result)
        }
    }

    fun addCustomFood(request: AddCustomFoodRequest, onResult: (Boolean) -> Unit) {
        val currentDateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(currentDateStr)
        if (request.date.isNotBlank() && request.date != currentDateStr) {
            repository.invalidateDiaryCache(request.date)
        }
        viewModelScope.launch {
            val resp = repository.addCustomFood(request)
            repository.invalidateDiaryCache(currentDateStr)
            if (request.date.isNotBlank() && request.date != currentDateStr) {
                repository.invalidateDiaryCache(request.date)
            }
            val success = resp.code == 0 || resp.code == null
            val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            if (currentSelectedStr == currentDateStr || currentSelectedStr == request.date) {
                loadDailyData(silent = true)
            }
            onResult(success)
        }
    }

    fun cloneEntries(
        foods: List<Foodstuff>,
        targetTimeId: String,
        targetDate: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val dateToUse = targetDate ?: _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val currentDateStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        repository.invalidateDiaryCache(currentDateStr)
        if (!targetDate.isNullOrBlank()) {
            repository.invalidateDiaryCache(targetDate)
        }

        // Optimistic UI update for snappy feedback
        val currentState = _uiState.value
        val isSameDay = targetDate.isNullOrBlank() ||
                targetDate == _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

        if (isSameDay && currentState is DashboardUiState.Success && currentState.date == _selectedDate.value && currentState.diaryResponse?.data?.times != null) {
            val allTimes = currentState.diaryResponse.data.times
            val baseTs = System.currentTimeMillis()
            val clonedFoods = foods.mapIndexed { idx, food ->
                food.copy(id = "temp_clone_${baseTs}_${idx}_${food.id ?: food.guid ?: ""}")
            }
            val hasTargetMeal = allTimes.any { it.id == targetTimeId }
            val mappedTimes = allTimes.map { mealTime ->
                val currentList = mealTime.foodstuff ?: emptyList()
                if (mealTime.id == targetTimeId) {
                    mealTime.copy(foodstuff = currentList + clonedFoods)
                } else {
                    mealTime
                }
            }
            val updatedTimes = if (hasTargetMeal) {
                mappedTimes
            } else {
                mappedTimes + MealTime(id = targetTimeId, foodstuff = clonedFoods)
            }
            val updatedDiary = currentState.diaryResponse.copy(
                data = currentState.diaryResponse.data.copy(times = updatedTimes)
            )
            val updatedSummary = recalculateOptimisticSummaryAdd(currentState.summary, foods)
            _uiState.value = currentState.copy(summary = updatedSummary, diaryResponse = updatedDiary)
            updateNotificationIfToday(updatedSummary, currentState.date)
        }

        viewModelScope.launch {
            try {
                var allSuccess = true
                for (food in foods) {
                    if (isPersonalMeal(food)) {
                        val mealGuid = getPersonalMealGuid(food)
                        if (!mealGuid.isNullOrBlank()) {
                            try {
                                val form = getPersonalMealForm(mealGuid)
                                val (selectedUnit, amount) = FoodPortionUtils.matchPersonalMealUnitAndAmount(
                                    foodUnit = food.unit,
                                    form = form,
                                    loggedKcal = NutrientParser.parseNutrient(food.energy)
                                )

                                val portion = form.portion(
                                    selectedUnit.id ?: "",
                                    amount,
                                    dateToUse,
                                    targetTimeId
                                )
                                val resp = repository.addPersonalMeal(portion.request)
                                if (resp.code != 0 && resp.code != null) {
                                    allSuccess = false
                                }
                                continue
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                Log.w("NutriusPrime", "Failed to clone as personal meal, trying standard food: ${e.message}")
                            }
                        }
                    } else if (isCustomFood(food)) {
                        val request = AddCustomFoodRequest(
                            guid = "0",
                            title = food.title ?: food.name ?: food.nazev ?: "",
                            diaryTimeGuid = targetTimeId,
                            date = dateToUse,
                            energy = FoodPortionUtils.formatNonNegative(NutrientParser.parseNutrient(food.energy)) ?: "0",
                            energyUnit = "kcal",
                            detailValues = true,
                            protein = FoodPortionUtils.formatNonNegative(NutrientParser.parseNutrient(food.protein)) ?: "0",
                            carbohydrate = FoodPortionUtils.formatNonNegative(NutrientParser.parseNutrient(food.carbohydrate)) ?: "0",
                            fat = FoodPortionUtils.formatNonNegative(NutrientParser.parseNutrient(food.fat)) ?: "0",
                            fiber = FoodPortionUtils.formatOptionalPositive(NutrientParser.parseNutrient(food.fiber)),
                            sugar = FoodPortionUtils.formatOptionalPositive(NutrientParser.parseNutrient(food.sugar)),
                            salt = FoodPortionUtils.formatOptionalPositive(NutrientParser.parseNutrient(food.salt)),
                            water = FoodPortionUtils.formatOptionalPositive(NutrientParser.parseNutrient(food.water))
                        )
                        val resp = repository.addCustomFood(request)
                        if (resp.code != 0 && resp.code != null) {
                            allSuccess = false
                        }
                        continue
                    }

                    val guid = (if (food.guidType != "meal") food.guidType else null)?.takeIf { it.isNotBlank() }
                        ?: (if (food.guid != "meal") food.guid else null)?.takeIf { it.isNotBlank() }
                        ?: food.guidRecipe?.takeIf { it.isNotBlank() }
                    if (guid.isNullOrBlank()) {
                        allSuccess = false
                        continue
                    }

                    val formUnitOptions = try {
                        repository.getFoodForm(guid).data?.unitOptions.orEmpty()
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        emptyList()
                    }

                    val request = if (formUnitOptions.isNotEmpty()) {
                        val parsed = FoodPortionUtils.parseInitialAmountAndUnit(food.unit)
                        val (chosenOpt, chosenAmt) = FoodPortionUtils.matchUnitOption(parsed, food.unit, formUnitOptions)
                        val opts = formUnitOptions.mapNotNull { opt ->
                            val id = opt.id ?: return@mapNotNull null
                            UnitOption(id, opt.title ?: "", opt.multiplier ?: 1.0)
                        }.ifEmpty {
                            listOf(UnitOption(chosenOpt.id ?: "0000000000000001", chosenOpt.title ?: "1 g", chosenOpt.multiplier ?: 1.0))
                        }
                        AddFoodRequest(
                            guid = guid,
                            title = food.title ?: food.name ?: food.nazev ?: "",
                            url = food.url ?: "",
                            date = dateToUse,
                            multiplier = FoodPortionUtils.formatAmount(chosenAmt),
                            diaryTimeGuid = targetTimeId,
                            unitGuid = chosenOpt.id ?: "0000000000000001",
                            unitOptions = opts
                        )
                    } else {
                        val portion = NutrientParser.parsePortionGrams(food.unit).takeIf { it > 0.0 } ?: 1.0
                        AddFoodRequest(
                            guid = guid,
                            title = food.title ?: food.name ?: food.nazev ?: "",
                            url = food.url ?: "",
                            date = dateToUse,
                            multiplier = FoodPortionUtils.formatAmount(portion),
                            diaryTimeGuid = targetTimeId,
                            unitGuid = "0000000000000001",
                            unitOptions = listOf(UnitOption("0000000000000001", "1 g", 1.0))
                        )
                    }
                    val resp = repository.addFoodstuff(request)
                    if (resp.code != 0 && resp.code != null) {
                        allSuccess = false
                    }
                }
                repository.invalidateDiaryCache(currentDateStr)
                if (dateToUse != currentDateStr) {
                    repository.invalidateDiaryCache(dateToUse)
                }
                val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                if (currentSelectedStr == currentDateStr || currentSelectedStr == dateToUse) {
                    loadDailyData(silent = true)
                }
                onComplete?.invoke(allSuccess)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("NutriusPrime", "cloneEntries error: ${e.message}", e)
                DebugLogger.addActionLog("cloneEntries error: ${e.message}")
                repository.invalidateDiaryCache(currentDateStr)
                if (dateToUse != currentDateStr) {
                    repository.invalidateDiaryCache(dateToUse)
                }
                val currentSelectedStr = _selectedDate.value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                if (currentSelectedStr == currentDateStr || currentSelectedStr == dateToUse) {
                    loadDailyData(silent = true)
                }
                onComplete?.invoke(false)
            }
        }
    }

    private fun recalculateOptimisticSummaryAdd(
        currentSummary: DailySummary,
        addedFoods: List<Foodstuff>
    ): DailySummary {
        var dKcal = 0.0
        var dProt = 0.0
        var dFat = 0.0
        var dCarb = 0.0
        var dSugar = 0.0
        var dSalt = 0.0
        var dWater = 0.0
        var dFiber = 0.0

        for (f in addedFoods) {
            dKcal += NutrientParser.parseNutrient(f.energy)
            dProt += NutrientParser.parseNutrient(f.protein)
            dFat += NutrientParser.parseNutrient(f.fat)
            dCarb += NutrientParser.parseNutrient(f.carbohydrate)
            dSugar += NutrientParser.parseNutrient(f.sugar)
            dSalt += NutrientParser.parseNutrient(f.salt)
            dWater += HydrationCalculator.parseLiquidVolumeMl(f, repository::getFoodCategorySync)
            dFiber += NutrientParser.parseNutrient(f.fiber)
        }

        return currentSummary.copy(
            kcal = (currentSummary.kcal + dKcal).coerceAtLeast(0.0),
            protein = (currentSummary.protein + dProt).coerceAtLeast(0.0),
            fat = (currentSummary.fat + dFat).coerceAtLeast(0.0),
            carb = (currentSummary.carb + dCarb).coerceAtLeast(0.0),
            sugar = (currentSummary.sugar + dSugar).coerceAtLeast(0.0),
            salt = (currentSummary.salt + dSalt).coerceAtLeast(0.0),
            water = (currentSummary.water + dWater).coerceAtLeast(0.0),
            fiber = (currentSummary.fiber + dFiber).coerceAtLeast(0.0)
        )
    }

    private fun recalculateOptimisticSummary(
        currentSummary: DailySummary,
        removedFoods: List<Foodstuff>
    ): DailySummary {
        var dKcal = 0.0
        var dProt = 0.0
        var dFat = 0.0
        var dCarb = 0.0
        var dSugar = 0.0
        var dSalt = 0.0
        var dWater = 0.0
        var dFiber = 0.0

        for (f in removedFoods) {
            dKcal += NutrientParser.parseNutrient(f.energy)
            dProt += NutrientParser.parseNutrient(f.protein)
            dFat += NutrientParser.parseNutrient(f.fat)
            dCarb += NutrientParser.parseNutrient(f.carbohydrate)
            dSugar += NutrientParser.parseNutrient(f.sugar)
            dSalt += NutrientParser.parseNutrient(f.salt)
            dWater += HydrationCalculator.parseLiquidVolumeMl(f, repository::getFoodCategorySync)
            dFiber += NutrientParser.parseNutrient(f.fiber)
        }

        return currentSummary.copy(
            kcal = (currentSummary.kcal - dKcal).coerceAtLeast(0.0),
            protein = (currentSummary.protein - dProt).coerceAtLeast(0.0),
            fat = (currentSummary.fat - dFat).coerceAtLeast(0.0),
            carb = (currentSummary.carb - dCarb).coerceAtLeast(0.0),
            sugar = (currentSummary.sugar - dSugar).coerceAtLeast(0.0),
            salt = (currentSummary.salt - dSalt).coerceAtLeast(0.0),
            water = (currentSummary.water - dWater).coerceAtLeast(0.0),
            fiber = (currentSummary.fiber - dFiber).coerceAtLeast(0.0)
        )
    }

    private fun updateNotificationIfToday(summary: DailySummary, date: LocalDate) {
        app.dailyProgress.publish(date, summary)
        if (date == app.calendar.refresh().date) {
            val diaryResponse = (_uiState.value as? DashboardUiState.Success)
                ?.takeIf { it.date == date }
                ?.diaryResponse
            val goals = nutrientGoals.value
            viewModelScope.launch(Dispatchers.IO) {
                app.wearSyncManager.syncTodaySummaryToWatch(summary, diaryResponse, goals)
            }
        }
    }

    private fun loadDailyData(silent: Boolean = false) {
        syncGoals()
        val date = _selectedDate.value
        val syncDate = date.atStartOfDay(calendarDay.value.zone)
        val withMeals = _withMeals.value
        val dateStr = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val version = DailySummaryRecords.nextVersion()

        val cached = repository.getCachedDailySummary(dateStr)
        if (cached != null) {
            _uiState.value = DashboardUiState.Success(date, cached.first, cached.second)
            updateNotificationIfToday(cached.first, date)
        } else if (!silent) {
            _uiState.value = DashboardUiState.Loading
        }
        dailyRequest.launch(
            scope = viewModelScope,
            load = {
                check(prefs.cookieFlow.first().isNotEmpty()) { "Please log in in Settings first." }
                DebugLogger.addActionLog("Fetching data from Kalorické Tabulky for $dateStr...")
                repository.getEnrichedDailySummary(dateStr, withMeals)
            },
            onSuccess = { (summary, diaryResponse) ->
                if (_selectedDate.value == date) {
                    _uiState.value = DashboardUiState.Success(date, summary, diaryResponse)
                    updateNotificationIfToday(summary, date)
                }
                if (date.isBefore(app.calendar.refresh().date)) {
                    try {
                        healthConnectManager.syncDailySummary(summary, syncDate, version)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // A sync failure must not discard a successfully loaded diary.
                        DebugLogger.addActionLog("Health Connect sync failed for $dateStr: ${e.message}")
                    }
                }
            },
            onError = { e ->
                val code = (e as? retrofit2.HttpException)?.code()
                val message = if (code == 302 || code == 401) {
                    "Session expired. Please log in again in Settings."
                } else "Error: ${e.message ?: "Unknown error"}"
                if (!silent || _uiState.value !is DashboardUiState.Success) {
                    _uiState.value = DashboardUiState.Error(message)
                }
                DebugLogger.addActionLog("Error loading $dateStr: ${e.message}")
            },
            onFinally = {
                _isRefreshing.value = false
            }
        )
    }
}
