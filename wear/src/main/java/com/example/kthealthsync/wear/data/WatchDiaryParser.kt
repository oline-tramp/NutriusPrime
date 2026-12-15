package com.example.kthealthsync.wear.data

import kotlin.math.roundToInt

data class DirectDiaryResponse(
    val data: DirectDiaryData? = null
)

data class DirectDiaryData(
    val times: List<DirectMealTime>? = null
)

data class DirectMealTime(
    val id: String? = null,
    val title: String? = null,
    val name: String? = null,
    val foodstuff: List<DirectFoodstuff>? = null
)

data class DirectFoodstuff(
    val id: String? = null,
    val title: String? = null,
    val name: String? = null,
    val nazev: String? = null,
    val energy: String? = null,
    val protein: String? = null,
    val carbohydrate: String? = null,
    val fat: String? = null,
    val sugar: String? = null,
    val salt: String? = null,
    val water: String? = null,
    val fiber: String? = null,
    val unit: String? = null,
    val guid: String? = null,
    val guidRecipe: String? = null,
    val guidType: String? = null,
    val type: String? = null,
    val isRecipe: Boolean? = null,
    val url: String? = null
)

data class DirectDiaryActionResponse(
    val code: Int? = null,
    val message: String? = null
)

object WatchDiaryParser {

    fun fromDirectDiary(
        date: String,
        diary: DirectDiaryResponse,
        previousSnapshot: WearTodaySnapshot? = null,
        untitled: String = "Untitled",
        updatedAt: Long = System.currentTimeMillis()
    ): WearTodaySnapshot {
        var totalKcal = 0.0
        var totalProtein = 0.0
        var totalFat = 0.0
        var totalCarb = 0.0
        var totalFiber = 0.0
        var totalSugar = 0.0
        var totalSalt = 0.0
        var totalWaterMl = 0.0

        val meals = diary.data?.times.orEmpty().mapNotNull { mealTime ->
            val foods = mealTime.foodstuff.orEmpty()
            if (foods.isEmpty()) return@mapNotNull null

            val mappedItems = foods.map { food ->
                val kcal = WatchNutrientParser.parseEnergyKcal(food.energy) ?: 0.0
                val protein = WatchNutrientParser.parseEnergyKcal(food.protein) ?: 0.0
                val fat = WatchNutrientParser.parseEnergyKcal(food.fat) ?: 0.0
                val carb = WatchNutrientParser.parseEnergyKcal(food.carbohydrate) ?: 0.0
                val fiber = WatchNutrientParser.parseEnergyKcal(food.fiber) ?: 0.0
                val sugar = WatchNutrientParser.parseEnergyKcal(food.sugar) ?: 0.0
                val salt = WatchNutrientParser.parseEnergyKcal(food.salt) ?: 0.0
                val waterFromField = WatchNutrientParser.parseEnergyKcal(food.water) ?: 0.0
                val waterMl = when {
                    waterFromField > 0.0 -> if (waterFromField < 10.0) waterFromField * 1000.0 else waterFromField
                    WatchNutrientParser.isLiquidUnit(food.unit) -> WatchNutrientParser.parsePortionGrams(food.unit)
                    else -> 0.0
                }

                totalKcal += kcal
                totalProtein += protein
                totalFat += fat
                totalCarb += carb
                totalFiber += fiber
                totalSugar += sugar
                totalSalt += salt
                totalWaterMl += waterMl

                val title = (food.title ?: food.name ?: food.nazev)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: untitled

                val isPersonalMeal = food.isRecipe == true ||
                    !food.guidRecipe.isNullOrBlank() ||
                    food.type == "meal" ||
                    food.guidType == "meal"
                val foodGuid = food.guidRecipe?.takeIf { it.isNotBlank() }
                    ?: food.guidType?.takeIf { it.isNotBlank() && it != "meal" }
                    ?: food.guid?.takeIf { it.isNotBlank() && it != "meal" }
                    ?: ""

                WearLoggedFood(
                    id = food.id.orEmpty(),
                    title = title,
                    kcal = kcal.roundToInt(),
                    unit = food.unit?.trim()?.takeIf { it.isNotEmpty() },
                    protein = protein,
                    fat = fat,
                    carb = carb,
                    foodGuid = foodGuid,
                    url = food.url.orEmpty(),
                    isPersonalMeal = isPersonalMeal
                )
            }

            WearMealSummary(
                id = mealTime.id?.trim().orEmpty(),
                title = (mealTime.title ?: mealTime.name)?.trim().orEmpty(),
                kcal = mappedItems.sumOf { it.kcal },
                items = mappedItems
            )
        }

        val goals = previousSnapshot
        val preserveSameDayExtras = previousSnapshot?.date == date

        return WearTodaySnapshot(
            date = date,
            updatedAt = updatedAt,
            kcal = totalKcal,
            kcalGoal = goals?.kcalGoal ?: 0.0,
            protein = totalProtein,
            proteinGoal = goals?.proteinGoal ?: 0.0,
            fat = totalFat,
            fatGoal = goals?.fatGoal ?: 0.0,
            carb = totalCarb,
            carbGoal = goals?.carbGoal ?: 0.0,
            fiber = totalFiber,
            fiberGoal = goals?.fiberGoal ?: 0.0,
            sugar = totalSugar,
            sugarGoal = goals?.sugarGoal ?: 0.0,
            salt = totalSalt,
            saltGoal = goals?.saltGoal ?: 0.0,
            waterMl = totalWaterMl,
            waterGoalMl = goals?.waterGoalMl ?: 0.0,
            vegFruitGrams = if (preserveSameDayExtras) previousSnapshot.vegFruitGrams else 0.0,
            vegFruitGoalGrams = goals?.vegFruitGoalGrams ?: 0.0,
            supplementCount = if (preserveSameDayExtras) previousSnapshot.supplementCount else 0,
            meals = meals
        )
    }
}
