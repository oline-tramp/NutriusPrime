package com.example.kthealthsync.ui.redesign

import com.example.kthealthsync.DiaryData
import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.MealTime
import com.example.kthealthsync.domain.model.DailySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class RedesignGestureHelpersTest {

    @Test
    fun classifySwipeAxis_diagonalThumbScroll_alwaysLocksVertical() {
        val touchSlop = 24f
        // Typical diagonal thumb scroll upward while drifting left: dy = -30, dx = -38 (ratio ~1.26)
        val axis = classifySwipeAxis(totalDx = -38f, totalDy = -30f, touchSlop = touchSlop)
        assertEquals(SwipeLockAxis.VERTICAL, axis)
    }

    @Test
    fun classifySwipeAxis_steepVerticalScroll_locksVerticalEarly() {
        val touchSlop = 24f
        val axis = classifySwipeAxis(totalDx = -8f, totalDy = -20f, touchSlop = touchSlop)
        assertEquals(SwipeLockAxis.VERTICAL, axis)
    }

    @Test
    fun classifySwipeAxis_intentionalHorizontalSwipe_locksHorizontal() {
        val touchSlop = 24f
        // Clearly intentional horizontal pull (> 1.6 * 24 = 38.4 and > 2.2 * 10 = 22)
        val axis = classifySwipeAxis(totalDx = -48f, totalDy = 10f, touchSlop = touchSlop)
        assertEquals(SwipeLockAxis.HORIZONTAL, axis)
    }

    @Test
    fun classifySwipeAxis_smallJitter_staysUndecided() {
        val touchSlop = 24f
        val axis = classifySwipeAxis(totalDx = -14f, totalDy = 10f, touchSlop = touchSlop)
        assertEquals(SwipeLockAxis.UNDECIDED, axis)
    }

    @Test
    fun applyRubberBandResistance_isMonotonicAndBounded() {
        val threshold = 400f
        val maxVisual = 480f
        val before = abs(applyRubberBandResistance(-200f, threshold, maxVisual))
        val atThreshold = abs(applyRubberBandResistance(-400f, threshold, maxVisual))
        val farPast = abs(applyRubberBandResistance(-1200f, threshold, maxVisual))

        assertTrue(before > 0f && before < atThreshold)
        assertTrue(atThreshold < farPast)
        assertTrue(farPast <= maxVisual)
    }

    @Test
    fun filterPendingFoodsFromDiary_hidesPendingAndRestoresOnEmpty() {
        val f1 = Foodstuff(id = "1", title = "Chicken", energy = "200")
        val f2 = Foodstuff(id = "2", title = "Rice", energy = "300")
        val diary = DiaryResponse(
            data = DiaryData(
                times = listOf(MealTime(id = "3", title = "Lunch", foodstuff = listOf(f1, f2)))
            )
        )

        val filtered = filterPendingFoodsFromDiary(diary, setOf("1"))
        val remaining = filtered?.data?.times?.first()?.foodstuff.orEmpty()
        assertEquals(1, remaining.size)
        assertEquals("2", remaining.first().id)

        val restored = filterPendingFoodsFromDiary(diary, emptySet())
        assertEquals(2, restored?.data?.times?.first()?.foodstuff?.size)
    }

    @Test
    fun subtractPendingFoodsFromSummary_subtractsAccuratelyAndClampsAtZero() {
        val summary = DailySummary(
            kcal = 500.0,
            protein = 40.0,
            fat = 15.0,
            carb = 50.0,
            sugar = 10.0,
            salt = 2.0,
            water = 1000.0,
            fiber = 8.0,
            date = "26.12.2026"
        )
        val removed = listOf(
            Foodstuff(
                id = "1",
                energy = "240",
                protein = "35",
                fat = "20", // exceeds summary fat to test clamping at 0
                carbohydrate = "10",
                sugar = "2",
                salt = "0.5",
                fiber = "3",
                water = "100"
            )
        )

        val updated = subtractPendingFoodsFromSummary(summary, removed)
        assertEquals(260.0, updated.kcal, 0.01)
        assertEquals(5.0, updated.protein, 0.01)
        assertEquals(0.0, updated.fat, 0.01)
        assertEquals(40.0, updated.carb, 0.01)
        assertEquals(8.0, updated.sugar, 0.01)
        assertEquals(1.5, updated.salt, 0.01)
        assertEquals(5.0, updated.fiber, 0.01)
        assertEquals(900.0, updated.water, 0.01)
    }

    @Test
    fun isOptimisticTempId_andFilterRealEntryIds_rejectTemporaryAndBlankIds() {
        assertTrue(isOptimisticTempId(null))
        assertTrue(isOptimisticTempId(""))
        assertTrue(isOptimisticTempId("   "))
        assertTrue(isOptimisticTempId("temp_1735200000000"))
        assertTrue(isOptimisticTempId("temp_clone_1735200000000_0"))
        assertFalse(isOptimisticTempId("98412345"))
        assertFalse(isOptimisticTempId("abc-123"))

        val filtered = filterRealEntryIds(
            listOf("temp_123", "", "98412345", "temp_clone_456_0", "777", "  ")
        )
        assertEquals(setOf("98412345", "777"), filtered)
    }

    @Test
    fun pendingDeletesForDate_strictlyIsolatesEntriesByDate() {
        val yesterday = LocalDate.of(2026, 12, 25)
        val today = LocalDate.of(2026, 12, 26)
        val vitaminD3 = PendingDeletion(
            entryId = "101",
            date = yesterday,
            food = Foodstuff(id = "101", title = "Vitamin D3", energy = "0"),
            mealId = "1",
            mealName = "Breakfast",
            title = "Vitamin D3",
            kcal = 0L
        )
        val tangerine = PendingDeletion(
            entryId = "202",
            date = today,
            food = Foodstuff(id = "202", title = "Tangerine", energy = "53"),
            mealId = "1",
            mealName = "Breakfast",
            title = "Tangerine",
            kcal = 53L
        )

        val all = listOf(vitaminD3, tangerine)
        assertEquals(listOf(vitaminD3), pendingDeletesForDate(all, yesterday))
        assertEquals(listOf(tangerine), pendingDeletesForDate(all, today))
        assertTrue(pendingDeletesForDate(all, today.plusDays(1)).isEmpty())
    }

    @Test
    fun resolveDaySwipePillSnapshot_rightSwipeRelease_freezesSnapshotWithoutFlippingOrFlashingTomorrow() {
        val today = LocalDate.of(2026, 12, 26)
        val yesterday = LocalDate.of(2026, 12, 25)

        // 1. Active right swipe on Today (armed past threshold) -> shows "< Yesterday"
        val armed = resolveDaySwipePillSnapshot(
            daySwipeDragPx = 220f,
            thresholdPx = 180f,
            selectedDate = today,
            today = today,
            previousSnapshot = null
        )
        requireNotNull(armed)
        assertTrue(armed.goingPrev)
        assertEquals(yesterday, armed.targetDate)
        assertTrue(armed.isArmed)
        assertEquals(32f, armed.pillOffsetX, 0.01f)

        // 2. Finger lifts -> daySwipeDragPx resets to 0f while AnimatedVisibility runs fadeOut.
        // Snapshot MUST remain identical (no flip to goingPrev=false, no offset snap, no 27 Dec flash!).
        val onRelease = resolveDaySwipePillSnapshot(
            daySwipeDragPx = 0f,
            thresholdPx = 180f,
            selectedDate = today,
            today = today,
            previousSnapshot = armed
        )
        assertEquals(armed, onRelease)

        // 3. Even if selectedDate already changed to yesterday during fadeOut, pill stays frozen!
        val afterDateSwitch = resolveDaySwipePillSnapshot(
            daySwipeDragPx = 0f,
            thresholdPx = 180f,
            selectedDate = yesterday,
            today = today,
            previousSnapshot = armed
        )
        assertEquals(armed, afterDateSwitch)
    }

    @Test
    fun resolveDaySwipePillSnapshot_leftSwipeBlockedOnToday_allowedOnPastDay() {
        val today = LocalDate.of(2026, 12, 26)
        val yesterday = LocalDate.of(2026, 12, 25)

        // Left swipe on Today must never produce a tomorrow pill
        val blockedOnToday = resolveDaySwipePillSnapshot(
            daySwipeDragPx = -120f,
            thresholdPx = 180f,
            selectedDate = today,
            today = today,
            previousSnapshot = null
        )
        assertEquals(null, blockedOnToday)

        // Left swipe on Yesterday shows "Today >"
        val allowedOnYesterday = resolveDaySwipePillSnapshot(
            daySwipeDragPx = -120f,
            thresholdPx = 180f,
            selectedDate = yesterday,
            today = today,
            previousSnapshot = null
        )
        requireNotNull(allowedOnYesterday)
        assertFalse(allowedOnYesterday.goingPrev)
        assertEquals(today, allowedOnYesterday.targetDate)
        assertFalse(allowedOnYesterday.isArmed)
        assertEquals(-19.2f, allowedOnYesterday.pillOffsetX, 0.01f)
    }

    @Test
    fun resolveMealDropTarget_splitsLeftMoveAndRightCloneCorrectly() {
        val bounds = mapOf(
            "1" to MealHitRect(left = 0f, top = 100f, right = 400f, bottom = 300f),
            "3" to MealHitRect(left = 0f, top = 320f, right = 400f, bottom = 520f)
        )

        // Left half of source meal ("1") -> MOVE, invalid (same meal)
        val sameMealMove = resolveMealDropTarget(
            pointerX = 100f,
            pointerY = 200f,
            sourceMealId = "1",
            mealBounds = bounds
        )
        assertEquals(RedesignDropTarget("1", RedesignDropAction.MOVE, isValid = false), sameMealMove)

        // Right half of source meal ("1") -> CLONE, valid (duplicate in same meal)
        val sameMealClone = resolveMealDropTarget(
            pointerX = 250f,
            pointerY = 200f,
            sourceMealId = "1",
            mealBounds = bounds
        )
        assertEquals(RedesignDropTarget("1", RedesignDropAction.CLONE, isValid = true), sameMealClone)

        // Left half of another meal ("3") -> MOVE, valid
        val otherMealMove = resolveMealDropTarget(
            pointerX = 120f,
            pointerY = 400f,
            sourceMealId = "1",
            mealBounds = bounds
        )
        assertEquals(RedesignDropTarget("3", RedesignDropAction.MOVE, isValid = true), otherMealMove)

        // Right half of another meal ("3") -> CLONE, valid
        val otherMealClone = resolveMealDropTarget(
            pointerX = 350f,
            pointerY = 400f,
            sourceMealId = "1",
            mealBounds = bounds
        )
        assertEquals(RedesignDropTarget("3", RedesignDropAction.CLONE, isValid = true), otherMealClone)

        // Outside all meal bounds -> null
        val outside = resolveMealDropTarget(
            pointerX = 150f,
            pointerY = 310f,
            sourceMealId = "1",
            mealBounds = bounds
        )
        assertEquals(null, outside)
    }

    @Test
    fun classifyEnergyGoalZone_treatsSmallOveragesLikePlus2KcalAsOnTarget() {
        // Under goal
        assertEquals(EnergyGoalZone.UNDER_GOAL, classifyEnergyGoalZone(2500.0, 3000.0))
        // Unset goal
        assertEquals(EnergyGoalZone.UNDER_GOAL, classifyEnergyGoalZone(2500.0, 0.0))
        // Exact goal & +2 kcal (3002 / 3000 = 100.07%) must be ON_TARGET, NOT red alarm
        assertEquals(EnergyGoalZone.ON_TARGET, classifyEnergyGoalZone(3000.0, 3000.0))
        assertEquals(EnergyGoalZone.ON_TARGET, classifyEnergyGoalZone(3002.0, 3000.0))
        // Boundary +5% (3150 / 3000)
        assertEquals(EnergyGoalZone.ON_TARGET, classifyEnergyGoalZone(3150.0, 3000.0))
        // Slight surplus (+5%..+12%): soft amber warning
        assertEquals(EnergyGoalZone.SLIGHTLY_OVER, classifyEnergyGoalZone(3200.0, 3000.0))
        assertEquals(EnergyGoalZone.SLIGHTLY_OVER, classifyEnergyGoalZone(3360.0, 3000.0))
        // Significant surplus (>+12%): danger accent
        assertEquals(EnergyGoalZone.OVER_GOAL, classifyEnergyGoalZone(3400.0, 3000.0))
    }
}
