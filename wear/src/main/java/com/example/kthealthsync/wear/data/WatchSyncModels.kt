package com.example.kthealthsync.wear.data

data class WearFoodItem(
    val id: String,
    val title: String,
    val energy: String? = null,
    val protein: String? = null,
    val carbohydrate: String? = null,
    val fat: String? = null,
    val unit: String? = null,
    val multiplier: Double = 1.0,
    val url: String? = null
)

data class WearAddFoodRequest(
    val guid: String,
    val title: String,
    val multiplier: String,
    val diaryTimeGuid: String,
    val date: String,
    val unitGuid: String = "0000000000000001",
    val unitTitle: String = "1 g",
    val url: String = ""
)

data class WearAddFoodResult(
    val success: Boolean,
    val message: String? = null
)

data class WearLoggedFood(
    val id: String,
    val title: String,
    val kcal: Int,
    val unit: String? = null,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carb: Double = 0.0,
    val foodGuid: String = "",
    val url: String = "",
    val isPersonalMeal: Boolean = false
)

data class WearMealSummary(
    val id: String,
    val title: String,
    val kcal: Int,
    val items: List<WearLoggedFood> = emptyList()
)

data class WearTodaySnapshot(
    val date: String,
    val updatedAt: Long,
    val kcal: Double,
    val kcalGoal: Double,
    val protein: Double,
    val proteinGoal: Double,
    val fat: Double,
    val fatGoal: Double,
    val carb: Double,
    val carbGoal: Double,
    val fiber: Double = 0.0,
    val fiberGoal: Double = 0.0,
    val sugar: Double = 0.0,
    val sugarGoal: Double = 0.0,
    val salt: Double = 0.0,
    val saltGoal: Double = 0.0,
    val waterMl: Double = 0.0,
    val waterGoalMl: Double = 0.0,
    val vegFruitGrams: Double = 0.0,
    val vegFruitGoalGrams: Double = 0.0,
    val supplementCount: Int = 0,
    val meals: List<WearMealSummary> = emptyList()
) {
    fun isForDate(targetDate: String): Boolean = date == targetDate

    fun withoutEntry(entryId: String): WearTodaySnapshot {
        if (entryId.isBlank()) return this
        var removedItem: WearLoggedFood? = null
        val updatedMeals = meals.mapNotNull { meal ->
            val kept = meal.items.filter { item ->
                if (item.id == entryId && removedItem == null) {
                    removedItem = item
                    false
                } else {
                    true
                }
            }
            if (kept.isEmpty()) null
            else meal.copy(kcal = kept.sumOf { it.kcal }, items = kept)
        }
        val removed = removedItem ?: return this
        return copy(
            kcal = (kcal - removed.kcal).coerceAtLeast(0.0),
            protein = (protein - removed.protein).coerceAtLeast(0.0),
            fat = (fat - removed.fat).coerceAtLeast(0.0),
            carb = (carb - removed.carb).coerceAtLeast(0.0),
            meals = updatedMeals
        )
    }

    fun withUpdatedEntry(
        entryId: String,
        targetMealId: String,
        targetMealTitle: String,
        newGrams: Int,
        newUnitText: String
    ): WearTodaySnapshot {
        if (entryId.isBlank() || newGrams <= 0) return this
        var foundItem: WearLoggedFood? = null
        var sourceMealId: String? = null

        val strippedMeals = meals.mapNotNull { meal ->
            val kept = mutableListOf<WearLoggedFood>()
            for (item in meal.items) {
                if (item.id == entryId && foundItem == null) {
                    foundItem = item
                    sourceMealId = meal.id
                } else {
                    kept += item
                }
            }
            if (kept.isEmpty()) null else meal.copy(kcal = kept.sumOf { it.kcal }, items = kept)
        }

        val oldItem = foundItem ?: return this
        val oldGrams = WatchNutrientParser.parsePortionGrams(oldItem.unit).takeIf { it > 0.0 }
        val scale = if (oldGrams != null) newGrams.toDouble() / oldGrams else 1.0
        val newItem = oldItem.copy(
            kcal = kotlin.math.round(oldItem.kcal * scale).toInt().coerceAtLeast(0),
            unit = newUnitText,
            protein = (oldItem.protein * scale).coerceAtLeast(0.0),
            fat = (oldItem.fat * scale).coerceAtLeast(0.0),
            carb = (oldItem.carb * scale).coerceAtLeast(0.0)
        )

        val resolvedTargetMealId = targetMealId.ifBlank { sourceMealId.orEmpty() }
        val targetExists = strippedMeals.any { it.id == resolvedTargetMealId }
        val updatedMeals = if (targetExists) {
            strippedMeals.map { meal ->
                if (meal.id == resolvedTargetMealId) {
                    val merged = meal.items + newItem
                    meal.copy(kcal = merged.sumOf { it.kcal }, items = merged)
                } else {
                    meal
                }
            }
        } else {
            (strippedMeals + WearMealSummary(
                id = resolvedTargetMealId,
                title = targetMealTitle,
                kcal = newItem.kcal,
                items = listOf(newItem)
            )).sortedBy { it.id.toIntOrNull() ?: Int.MAX_VALUE }
        }

        return copy(
            kcal = (kcal - oldItem.kcal + newItem.kcal).coerceAtLeast(0.0),
            protein = (protein - oldItem.protein + newItem.protein).coerceAtLeast(0.0),
            fat = (fat - oldItem.fat + newItem.fat).coerceAtLeast(0.0),
            carb = (carb - oldItem.carb + newItem.carb).coerceAtLeast(0.0),
            meals = updatedMeals
        )
    }

    companion object {
        fun emptyForDate(targetDate: String, goalsFrom: WearTodaySnapshot? = null): WearTodaySnapshot =
            WearTodaySnapshot(
                date = targetDate,
                updatedAt = 0L,
                kcal = 0.0,
                kcalGoal = goalsFrom?.kcalGoal ?: 0.0,
                protein = 0.0,
                proteinGoal = goalsFrom?.proteinGoal ?: 0.0,
                fat = 0.0,
                fatGoal = goalsFrom?.fatGoal ?: 0.0,
                carb = 0.0,
                carbGoal = goalsFrom?.carbGoal ?: 0.0,
                fiber = 0.0,
                fiberGoal = goalsFrom?.fiberGoal ?: 0.0,
                sugar = 0.0,
                sugarGoal = goalsFrom?.sugarGoal ?: 0.0,
                salt = 0.0,
                saltGoal = goalsFrom?.saltGoal ?: 0.0,
                waterMl = 0.0,
                waterGoalMl = goalsFrom?.waterGoalMl ?: 0.0,
                vegFruitGrams = 0.0,
                vegFruitGoalGrams = goalsFrom?.vegFruitGoalGrams ?: 0.0,
                supplementCount = 0,
                meals = emptyList()
            )
    }
}

data class WearDeleteFoodRequest(
    val entryId: String,
    val date: String
)

data class WearDeleteFoodResult(
    val success: Boolean,
    val message: String? = null
)

data class WearEditFoodRequest(
    val entryId: String,
    val foodGuid: String = "",
    val title: String,
    val url: String = "",
    val multiplier: String,
    val unitGuid: String = "0000000000000001",
    val unitTitle: String = "1 g",
    val currentMealSlotId: String,
    val targetMealSlotId: String,
    val date: String
)

data class WearEditFoodResult(
    val success: Boolean,
    val message: String? = null
)

object WearSyncConstants {
    const val PATH_SYNC_DATA = "/nutrius/sync"
    const val PATH_TODAY_SUMMARY = "/nutrius/today"
    const val PATH_ADD_FOOD = "/nutrius/add_food"
    const val PATH_ADD_FOOD_RESULT = "/nutrius/add_food_result"
    const val PATH_EDIT_FOOD = "/nutrius/edit_food"
    const val PATH_EDIT_FOOD_RESULT = "/nutrius/edit_food_result"
    const val PATH_DELETE_FOOD = "/nutrius/delete_food"
    const val PATH_DELETE_FOOD_RESULT = "/nutrius/delete_food_result"
    const val PATH_SEARCH = "/nutrius/search"
    const val PATH_SEARCH_RESULT = "/nutrius/search_result"
    const val PATH_REQUEST_SYNC = "/nutrius/request_sync"
    const val PATH_SYNC_LANGUAGE = "/nutrius/language"

    const val KEY_COOKIE = "cookie"
    const val KEY_EMAIL = "email"
    const val KEY_PASSWORD_HASH = "password_hash"
    const val KEY_FAVORITES_JSON = "favorites_json"
    const val KEY_TODAY_JSON = "today_json"
    const val KEY_LANGUAGE = "language"
    const val KEY_TIMESTAMP = "timestamp"
    const val KEY_LOGGED_OUT = "logged_out"
}
