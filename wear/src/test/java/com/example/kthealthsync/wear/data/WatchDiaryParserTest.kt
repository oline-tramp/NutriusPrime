package com.example.kthealthsync.wear.data

import com.example.kthealthsync.wear.presentation.WearCsStrings
import com.example.kthealthsync.wear.presentation.WearEnStrings
import com.example.kthealthsync.wear.presentation.WearRuStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchDiaryParserTest {

    @Test
    fun parsesDirectDiaryAndPreservesGoals() {
        val previous = WearTodaySnapshot(
            date = "10.12.2026",
            updatedAt = 100L,
            kcal = 500.0,
            kcalGoal = 2200.0,
            protein = 30.0,
            proteinGoal = 140.0,
            fat = 10.0,
            fatGoal = 70.0,
            carb = 60.0,
            carbGoal = 230.0,
            fiberGoal = 30.0,
            sugarGoal = 50.0,
            saltGoal = 5.0,
            waterGoalMl = 2500.0,
            vegFruitGrams = 220.0,
            vegFruitGoalGrams = 400.0,
            supplementCount = 2
        )

        val diary = DirectDiaryResponse(
            data = DirectDiaryData(
                times = listOf(
                    DirectMealTime(
                        id = "1",
                        title = "Snídaně",
                        foodstuff = listOf(
                            DirectFoodstuff(
                                id = "e1",
                                title = "Tvaroh",
                                energy = "210 kcal",
                                protein = "24,5 g",
                                fat = "4,2 g",
                                carbohydrate = "8 g",
                                fiber = "0 g",
                                sugar = "7,5 g",
                                salt = "0,3 g",
                                unit = "200 g"
                            ),
                            DirectFoodstuff(
                                id = "e2",
                                name = "Voda",
                                energy = "0",
                                unit = "300 ml"
                            )
                        )
                    ),
                    DirectMealTime(
                        id = "2",
                        title = "Svačina",
                        foodstuff = emptyList()
                    )
                )
            )
        )

        val result = WatchDiaryParser.fromDirectDiary(
            date = "10.12.2026",
            diary = diary,
            previousSnapshot = previous,
            untitled = "Untitled",
            updatedAt = 999L
        )

        assertEquals("10.12.2026", result.date)
        assertEquals(999L, result.updatedAt)
        assertEquals(210.0, result.kcal, 0.01)
        assertEquals(2200.0, result.kcalGoal, 0.01)
        assertEquals(24.5, result.protein, 0.01)
        assertEquals(140.0, result.proteinGoal, 0.01)
        assertEquals(300.0, result.waterMl, 0.01)
        assertEquals(2500.0, result.waterGoalMl, 0.01)
        // Same-day enriched extras preserved
        assertEquals(220.0, result.vegFruitGrams, 0.01)
        assertEquals(2, result.supplementCount)
        // Empty meal omitted
        assertEquals(1, result.meals.size)
        assertEquals(2, result.meals[0].items.size)
    }

    @Test
    fun resetsExtrasOnNewDateRollover() {
        val yesterday = WearTodaySnapshot(
            date = "09.12.2026",
            updatedAt = 100L,
            kcal = 2100.0,
            kcalGoal = 2200.0,
            protein = 130.0,
            proteinGoal = 140.0,
            fat = 60.0,
            fatGoal = 70.0,
            carb = 200.0,
            carbGoal = 230.0,
            vegFruitGrams = 350.0,
            vegFruitGoalGrams = 400.0,
            supplementCount = 3
        )

        val emptyToday = WearTodaySnapshot.emptyForDate("10.12.2026", goalsFrom = yesterday)
        assertTrue(emptyToday.isForDate("10.12.2026"))
        assertFalse(yesterday.isForDate("10.12.2026"))
        assertEquals(0.0, emptyToday.kcal, 0.01)
        assertEquals(2200.0, emptyToday.kcalGoal, 0.01)
        assertEquals(140.0, emptyToday.proteinGoal, 0.01)
        assertEquals(0.0, emptyToday.vegFruitGrams, 0.01)
        assertEquals(400.0, emptyToday.vegFruitGoalGrams, 0.01)
        assertEquals(0, emptyToday.supplementCount)
    }

    @Test
    fun withoutEntryRemovesItemAndSubtractsTotals() {
        val snapshot = WearTodaySnapshot(
            date = "10.12.2026",
            updatedAt = 500L,
            kcal = 520.0,
            kcalGoal = 2000.0,
            protein = 40.0,
            proteinGoal = 120.0,
            fat = 15.0,
            fatGoal = 60.0,
            carb = 55.0,
            carbGoal = 200.0,
            meals = listOf(
                WearMealSummary(
                    id = "1",
                    title = "Breakfast",
                    kcal = 520,
                    items = listOf(
                        WearLoggedFood("id1", "Eggs", 320, "150 g", protein = 25.0, fat = 12.0, carb = 2.0),
                        WearLoggedFood("id2", "Bread", 200, "80 g", protein = 15.0, fat = 3.0, carb = 53.0)
                    )
                )
            )
        )

        val afterOne = snapshot.withoutEntry("id1")
        assertEquals(200.0, afterOne.kcal, 0.01)
        assertEquals(15.0, afterOne.protein, 0.01)
        assertEquals(1, afterOne.meals.size)
        assertEquals(200, afterOne.meals[0].kcal)
        assertEquals(1, afterOne.meals[0].items.size)

        val afterBoth = afterOne.withoutEntry("id2")
        assertEquals(0.0, afterBoth.kcal, 0.01)
        assertTrue(afterBoth.meals.isEmpty())
    }

    @Test
    fun formatsUpdatedAgoAndMealSlotNamesInAllLanguages() {
        val now = 1_700_000_000_000L
        assertEquals("Обновлено только что", WearRuStrings.updatedAgo(now - 20_000L, now))
        assertEquals("Обновлено 5 мин назад", WearRuStrings.updatedAgo(now - 5 * 60_000L, now))
        assertEquals("Před 2 h", WearCsStrings.updatedAgo(now - 2 * 3_600_000L, now))
        assertEquals("No data for today", WearEnStrings.updatedAgo(0L, now))

        assertEquals("Завтрак", WearRuStrings.mealSlotName("1"))
        assertEquals("Oběd", WearCsStrings.mealSlotName("3"))
        assertEquals("Dinner", WearEnStrings.mealSlotName("5"))
    }

    @Test
    fun withUpdatedEntryScalesSameMealEntryAndTotals() {
        val snapshot = WearTodaySnapshot(
            date = "10.12.2026",
            updatedAt = 500L,
            kcal = 520.0,
            kcalGoal = 2000.0,
            protein = 40.0,
            proteinGoal = 120.0,
            fat = 15.0,
            fatGoal = 60.0,
            carb = 55.0,
            carbGoal = 200.0,
            meals = listOf(
                WearMealSummary(
                    id = "1",
                    title = "Breakfast",
                    kcal = 520,
                    items = listOf(
                        WearLoggedFood("id1", "Eggs", 320, "100 g", protein = 25.0, fat = 12.0, carb = 2.0, foodGuid = "guid-1"),
                        WearLoggedFood("id2", "Bread", 200, "80 g", protein = 15.0, fat = 3.0, carb = 53.0)
                    )
                )
            )
        )

        val updated = snapshot.withUpdatedEntry(
            entryId = "id1",
            targetMealId = "1",
            targetMealTitle = "Breakfast",
            newGrams = 150,
            newUnitText = "150 g"
        )

        assertEquals(680.0, updated.kcal, 0.01)
        assertEquals(52.5, updated.protein, 0.01)
        assertEquals(21.0, updated.fat, 0.01)
        assertEquals(56.0, updated.carb, 0.01)
        assertEquals(1, updated.meals.size)
        assertEquals(680, updated.meals[0].kcal)
        val edited = updated.meals[0].items.first { it.id == "id1" }
        assertEquals(480, edited.kcal)
        assertEquals("150 g", edited.unit)
        assertEquals("guid-1", edited.foodGuid)
    }

    @Test
    fun withUpdatedEntryMovesAcrossMealsAndDropsEmptySourceMeal() {
        val snapshot = WearTodaySnapshot(
            date = "10.12.2026",
            updatedAt = 500L,
            kcal = 300.0,
            kcalGoal = 2000.0,
            protein = 20.0,
            proteinGoal = 120.0,
            fat = 10.0,
            fatGoal = 60.0,
            carb = 30.0,
            carbGoal = 200.0,
            meals = listOf(
                WearMealSummary(
                    id = "1",
                    title = "Breakfast",
                    kcal = 300,
                    items = listOf(
                        WearLoggedFood("id1", "Yogurt", 300, "200 g", protein = 20.0, fat = 10.0, carb = 30.0)
                    )
                )
            )
        )

        val moved = snapshot.withUpdatedEntry(
            entryId = "id1",
            targetMealId = "3",
            targetMealTitle = "Lunch",
            newGrams = 100,
            newUnitText = "100 g"
        )

        assertEquals(150.0, moved.kcal, 0.01)
        assertEquals(10.0, moved.protein, 0.01)
        assertEquals(1, moved.meals.size)
        assertEquals("3", moved.meals[0].id)
        assertEquals("Lunch", moved.meals[0].title)
        assertEquals(150, moved.meals[0].kcal)
        assertEquals("100 g", moved.meals[0].items[0].unit)

        // Unknown entry is a no-op
        val unchanged = moved.withUpdatedEntry("missing", "1", "Breakfast", 50, "50 g")
        assertEquals(moved, unchanged)
    }

    @Test
    fun parsesFoodGuidUrlAndPersonalMealFlag() {
        val diary = DirectDiaryResponse(
            data = DirectDiaryData(
                times = listOf(
                    DirectMealTime(
                        id = "3",
                        title = "Oběd",
                        foodstuff = listOf(
                            DirectFoodstuff(
                                id = "e1",
                                guid = "food-guid-1",
                                url = "/potraviny/kure",
                                title = "Kuře",
                                energy = "200 kcal",
                                unit = "150 g"
                            ),
                            DirectFoodstuff(
                                id = "e2",
                                guidRecipe = "recipe-guid-2",
                                isRecipe = true,
                                title = "Moje jídlo",
                                energy = "500 kcal",
                                unit = "1 porce"
                            )
                        )
                    )
                )
            )
        )

        val result = WatchDiaryParser.fromDirectDiary("10.12.2026", diary, null, "Untitled")
        val items = result.meals[0].items
        assertEquals("food-guid-1", items[0].foodGuid)
        assertEquals("/potraviny/kure", items[0].url)
        assertFalse(items[0].isPersonalMeal)

        assertEquals("recipe-guid-2", items[1].foodGuid)
        assertTrue(items[1].isPersonalMeal)
    }
}
