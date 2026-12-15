package com.example.kthealthsync.wear

import com.example.kthealthsync.DiaryData
import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.MealTime
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.model.NutrientGoals
import org.junit.Assert.assertEquals
import org.junit.Test

class WearTodaySnapshotMapperTest {

    @Test
    fun mapsSummaryGoalsAndNonEmptyMeals() {
        val summary = DailySummary(
            kcal = 1420.5,
            protein = 98.2,
            fat = 44.0,
            carb = 140.8,
            sugar = 22.5,
            salt = 3.1,
            water = 1600.0,
            fiber = 18.4,
            date = "10.12.2026",
            vegGrams = 180.0,
            fruitGrams = 90.0,
            supplementCount = 2
        )
        val goals = NutrientGoals(
            kcal = 2200.0,
            protein = 140.0,
            carbs = 230.0,
            fat = 70.0,
            fiber = 30.0,
            sugar = 50.0,
            salt = 5.0,
            vegFruit = 400.0,
            water = 2500.0
        )
        val diary = DiaryResponse(
            data = DiaryData(
                times = listOf(
                    MealTime(
                        id = "1",
                        title = "Snídaně",
                        foodstuff = listOf(
                            Foodstuff(
                                id = "entry-1",
                                guid = "food-guid-1",
                                url = "/potraviny/ovesna-kase",
                                title = "Ovesná kaše",
                                energy = "320 kcal",
                                protein = "12,5 g",
                                fat = "6 g",
                                carbohydrate = "52 g",
                                unit = "80 g"
                            ),
                            Foodstuff(
                                id = "entry-2",
                                guidRecipe = "recipe-guid-2",
                                isRecipe = true,
                                name = "Banán",
                                energy = "105",
                                unit = "120 g"
                            )
                        )
                    ),
                    MealTime(
                        id = "2",
                        title = "Svačina",
                        foodstuff = emptyList()
                    ),
                    MealTime(
                        id = "3",
                        title = "Oběd",
                        foodstuff = listOf(
                            Foodstuff(
                                id = "entry-3",
                                title = "  ",
                                energy = "610 kcal"
                            )
                        )
                    )
                )
            )
        )

        val snapshot = WearTodaySnapshotMapper.fromDailySummary(
            summary = summary,
            diaryResponse = diary,
            goals = goals,
            untitled = "Без названия",
            updatedAt = 123456789L
        )

        assertEquals("10.12.2026", snapshot.date)
        assertEquals(123456789L, snapshot.updatedAt)
        assertEquals(1420.5, snapshot.kcal, 0.01)
        assertEquals(2200.0, snapshot.kcalGoal, 0.01)
        assertEquals(98.2, snapshot.protein, 0.01)
        assertEquals(140.0, snapshot.proteinGoal, 0.01)
        assertEquals(270.0, snapshot.vegFruitGrams, 0.01)
        assertEquals(400.0, snapshot.vegFruitGoalGrams, 0.01)
        assertEquals(1600.0, snapshot.waterMl, 0.01)
        assertEquals(2500.0, snapshot.waterGoalMl, 0.01)
        assertEquals(2, snapshot.supplementCount)

        // Empty meal slot "2" should be omitted
        assertEquals(2, snapshot.meals.size)
        assertEquals("1", snapshot.meals[0].id)
        assertEquals(425, snapshot.meals[0].kcal)
        assertEquals(2, snapshot.meals[0].items.size)
        assertEquals("entry-1", snapshot.meals[0].items[0].id)
        assertEquals("food-guid-1", snapshot.meals[0].items[0].foodGuid)
        assertEquals("/potraviny/ovesna-kase", snapshot.meals[0].items[0].url)
        assertEquals(false, snapshot.meals[0].items[0].isPersonalMeal)
        assertEquals("Ovesná kaše", snapshot.meals[0].items[0].title)
        assertEquals(320, snapshot.meals[0].items[0].kcal)
        assertEquals("80 g", snapshot.meals[0].items[0].unit)
        assertEquals(12.5, snapshot.meals[0].items[0].protein, 0.01)
        assertEquals("Banán", snapshot.meals[0].items[1].title)
        assertEquals("recipe-guid-2", snapshot.meals[0].items[1].foodGuid)
        assertEquals(true, snapshot.meals[0].items[1].isPersonalMeal)

        // Blank title falls back to localized untitled
        assertEquals("3", snapshot.meals[1].id)
        assertEquals("Без названия", snapshot.meals[1].items[0].title)
        assertEquals(610, snapshot.meals[1].kcal)
    }
}
