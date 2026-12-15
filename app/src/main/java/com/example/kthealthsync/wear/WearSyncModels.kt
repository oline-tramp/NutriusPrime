package com.example.kthealthsync.wear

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
)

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
