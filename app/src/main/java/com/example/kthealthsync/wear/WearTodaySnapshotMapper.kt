package com.example.kthealthsync.wear

import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.util.NutrientParser
import kotlin.math.roundToInt

object WearTodaySnapshotMapper {

    fun fromDailySummary(
        summary: DailySummary,
        diaryResponse: DiaryResponse?,
        goals: NutrientGoals,
        untitled: String = "Untitled",
        updatedAt: Long = System.currentTimeMillis()
    ): WearTodaySnapshot {
        val meals = diaryResponse?.data?.times.orEmpty().mapNotNull { mealTime ->
            val foods = mealTime.foodstuff.orEmpty()
            if (foods.isEmpty()) return@mapNotNull null

            val mappedItems = foods.map { food ->
                val title = (food.title ?: food.name ?: food.nazev)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: untitled
                val isPersonalMeal = food.isRecipe == true ||
                    !food.components.isNullOrEmpty() ||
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
                    kcal = NutrientParser.parseNutrient(food.energy).roundToInt(),
                    unit = food.unit?.trim()?.takeIf { it.isNotEmpty() },
                    protein = NutrientParser.parseNutrient(food.protein),
                    fat = NutrientParser.parseNutrient(food.fat),
                    carb = NutrientParser.parseNutrient(food.carbohydrate),
                    foodGuid = foodGuid,
                    url = food.url.orEmpty(),
                    isPersonalMeal = isPersonalMeal
                )
            }
            val mealId = mealTime.id?.trim().orEmpty()
            val mealTitle = (mealTime.title ?: mealTime.name)?.trim().orEmpty()
            WearMealSummary(
                id = mealId,
                title = mealTitle,
                kcal = mappedItems.sumOf { it.kcal },
                items = mappedItems
            )
        }

        return WearTodaySnapshot(
            date = summary.date,
            updatedAt = updatedAt,
            kcal = summary.kcal,
            kcalGoal = goals.kcal,
            protein = summary.protein,
            proteinGoal = goals.protein,
            fat = summary.fat,
            fatGoal = goals.fat,
            carb = summary.carb,
            carbGoal = goals.carbs,
            fiber = summary.fiber,
            fiberGoal = goals.fiber,
            sugar = summary.sugar,
            sugarGoal = goals.sugar,
            salt = summary.salt,
            saltGoal = goals.salt,
            waterMl = summary.water,
            waterGoalMl = goals.water,
            vegFruitGrams = summary.vegGrams + summary.fruitGrams,
            vegFruitGoalGrams = goals.vegFruit,
            supplementCount = summary.supplementCount,
            meals = meals
        )
    }
}
