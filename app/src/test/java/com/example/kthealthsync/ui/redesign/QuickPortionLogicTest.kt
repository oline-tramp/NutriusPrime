package com.example.kthealthsync.ui.redesign

import com.example.kthealthsync.FoodFormUnitOption
import com.example.kthealthsync.PreferencesManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class QuickPortionLogicTest {

    @Test
    fun orderUnitOptions_movesLastUsedByIdToFirstWithoutDuplicates() {
        val options = listOf(
            FoodFormUnitOption("g", "1 g", 1.0),
            FoodFormUnitOption("egg_s", "1 ks S", 50.0),
            FoodFormUnitOption("egg_m", "1 ks M", 55.0),
            FoodFormUnitOption("egg_l", "1 ks L", 60.0)
        )
        val last = PreferencesManager.LastFoodPortion("egg_m", "1 ks M", 55.0, 2.0)

        val ordered = QuickPortionLogic.orderUnitOptions(options, last)
        assertEquals(listOf("egg_m", "g", "egg_s", "egg_l"), ordered.map { it.id })
    }

    @Test
    fun orderUnitOptions_fallsBackToTitleOrMultiplier() {
        val options = listOf(
            FoodFormUnitOption("g", "1 g", 1.0),
            FoodFormUnitOption("pack", "1 balení", 250.0)
        )
        val last = PreferencesManager.LastFoodPortion(null, "1 balení", 250.0, 1.0)

        val ordered = QuickPortionLogic.orderUnitOptions(options, last)
        assertEquals("pack", ordered.first().id)
        assertEquals(2, ordered.size)
    }

    @Test
    fun presetsForUnit_adaptsToMultiplier() {
        val gramUnit = FoodFormUnitOption("g", "1 g", 1.0)
        val pieceUnit = FoodFormUnitOption("pcs", "1 ks", 55.0)

        assertEquals(listOf(50.0, 100.0, 150.0, 200.0, 250.0), QuickPortionLogic.presetsForUnit(gramUnit))
        assertEquals(listOf(0.5, 1.0, 2.0, 3.0, 4.0), QuickPortionLogic.presetsForUnit(pieceUnit))
    }

    @Test
    fun stepDeltaAndApplyStep_handlesGramsAndPieces() {
        val gramUnit = FoodFormUnitOption("g", "1 g", 1.0)
        val pieceUnit = FoodFormUnitOption("pcs", "1 ks", 55.0)

        assertEquals(10.0, QuickPortionLogic.stepDeltaForUnit(gramUnit, 30.0), 0.001)
        assertEquals(25.0, QuickPortionLogic.stepDeltaForUnit(gramUnit, 100.0), 0.001)
        assertEquals(0.5, QuickPortionLogic.stepDeltaForUnit(pieceUnit, 1.0), 0.001)
        assertEquals(1.0, QuickPortionLogic.stepDeltaForUnit(pieceUnit, 3.0), 0.001)

        assertEquals(1.5, QuickPortionLogic.applyStep(1.0, 0.5), 0.001)
        assertEquals(0.5, QuickPortionLogic.applyStep(0.5, -0.5), 0.001)
        assertEquals(1.0, QuickPortionLogic.applyStep(5.0, -25.0), 0.001)
    }

    @Test
    fun weekDatesFor_returnsMondayThroughSundayContainingSelectedDate() {
        // 2026-12-25 is a Friday
        val friday = LocalDate.of(2026, 12, 25)
        val week = QuickPortionLogic.weekDatesFor(friday)

        assertEquals(7, week.size)
        assertEquals(DayOfWeek.MONDAY, week.first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, week.last().dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 21), week.first())
        assertEquals(LocalDate.of(2026, 12, 27), week.last())
    }

    @Test
    fun formatUnitSubtitle_hidesDuplicateGramsAndShowsMissingGrams() {
        assertNull(QuickPortionLogic.formatUnitSubtitle(FoodFormUnitOption("g", "1 g", 1.0)))
        assertNull(QuickPortionLogic.formatUnitSubtitle(FoodFormUnitOption("p", "1 porce (150 g)", 150.0)))
        assertEquals("55g", QuickPortionLogic.formatUnitSubtitle(FoodFormUnitOption("egg", "1 ks M", 55.0)))
    }

    @Test
    fun formatDisplayUnit_formatsCommonUnitsCleanly() {
        assertEquals("150 g", QuickPortionLogic.formatDisplayUnit(150.0, "1 g"))
        assertEquals("250 ml", QuickPortionLogic.formatDisplayUnit(250.0, "1 ml"))
        assertEquals("2 ks M", QuickPortionLogic.formatDisplayUnit(2.0, "1 ks M"))
        assertEquals("1.5 x 100 g", QuickPortionLogic.formatDisplayUnit(1.5, "100 g"))
    }

    @Test
    fun stripEmojiPrefix_removesLeadingEmojiOnly() {
        assertEquals("Соль", QuickPortionLogic.stripEmojiPrefix("🧂 Соль"))
        assertEquals("Fiber", QuickPortionLogic.stripEmojiPrefix("🌾 Fiber"))
        assertEquals("Protein", QuickPortionLogic.stripEmojiPrefix("Protein"))
    }

    @Test
    fun resolveAddSheetPrimaryAction_usesSingleLogWhenPlateEmptyAndBatchLogWhenPlateActive() {
        assertEquals(
            QuickPortionLogic.AddSheetPrimaryAction.LOG_SINGLE,
            QuickPortionLogic.resolveAddSheetPrimaryAction(stagedPlateCount = 0, canAddAndLogPlate = true)
        )
        assertEquals(
            QuickPortionLogic.AddSheetPrimaryAction.ADD_AND_LOG_PLATE,
            QuickPortionLogic.resolveAddSheetPrimaryAction(stagedPlateCount = 1, canAddAndLogPlate = true)
        )
        assertEquals(
            QuickPortionLogic.AddSheetPrimaryAction.ADD_AND_LOG_PLATE,
            QuickPortionLogic.resolveAddSheetPrimaryAction(stagedPlateCount = 4, canAddAndLogPlate = true)
        )
        assertEquals(
            QuickPortionLogic.AddSheetPrimaryAction.LOG_SINGLE,
            QuickPortionLogic.resolveAddSheetPrimaryAction(stagedPlateCount = 2, canAddAndLogPlate = false)
        )
    }
}
