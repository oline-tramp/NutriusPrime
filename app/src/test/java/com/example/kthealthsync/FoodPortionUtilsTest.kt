package com.example.kthealthsync

import com.example.kthealthsync.domain.util.FoodPortionUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodPortionUtilsTest {

    @Test
    fun parseNumberInputHandlesCommasSpacesAndInvalidValues() {
        assertEquals(1234.5, FoodPortionUtils.parseNumberInput("1 234,5")!!, 1e-6)
        assertEquals(1234.5, FoodPortionUtils.parseNumberInput("1\u00A0234,5")!!, 1e-6)
        assertEquals(0.25, FoodPortionUtils.parseNumberInput("0,25")!!, 1e-6)
        assertEquals(99999.75, FoodPortionUtils.parseNumberInput(" 99999.75 ")!!, 1e-6)
        assertNull(FoodPortionUtils.parseNumberInput(""))
        assertNull(FoodPortionUtils.parseNumberInput("   "))
        assertNull(FoodPortionUtils.parseNumberInput("abc"))
        assertNull(FoodPortionUtils.parseNumberInput("NaN"))
        assertNull(FoodPortionUtils.parseNumberInput("Infinity"))
    }

    @Test
    fun formatAmountAvoidsOverflowAndStripsFloatingPointNoise() {
        assertEquals("0", FoodPortionUtils.formatAmount(-0.0))
        assertEquals("12", FoodPortionUtils.formatAmount(12.0))
        assertEquals("12.5", FoodPortionUtils.formatAmount(12.5000001))
        assertEquals("12.25", FoodPortionUtils.formatAmount(12.25))
        assertEquals("1234.5", FoodPortionUtils.formatAmount(1234.5))
        assertEquals("3000000000", FoodPortionUtils.formatAmount(3_000_000_000.0))
        assertEquals("0", FoodPortionUtils.formatAmount(Double.NaN))
        assertEquals("0", FoodPortionUtils.formatAmount(Double.POSITIVE_INFINITY))
    }

    @Test
    fun formatOptionalPositiveAndNonNegative() {
        assertNull(FoodPortionUtils.formatOptionalPositive(null))
        assertNull(FoodPortionUtils.formatOptionalPositive(0.0))
        assertNull(FoodPortionUtils.formatOptionalPositive(-5.0))
        assertEquals("0.25", FoodPortionUtils.formatOptionalPositive(0.25))

        assertNull(FoodPortionUtils.formatNonNegative(null))
        assertNull(FoodPortionUtils.formatNonNegative(-1.0))
        assertEquals("0", FoodPortionUtils.formatNonNegative(0.0))
        assertEquals("1234.5", FoodPortionUtils.formatNonNegative(1234.5))
    }

    @Test
    fun parseInitialAmountAndUnitHandlesLargeSpacesDecimalsAndMultipliers() {
        val p1 = FoodPortionUtils.parseInitialAmountAndUnit("1 200 g")
        assertEquals(1200.0, p1.amount, 1e-6)
        assertEquals("1200", p1.amountText)
        assertEquals("g", p1.unitHint)

        val p2 = FoodPortionUtils.parseInitialAmountAndUnit("1\u00A0234,5 x 1 g")
        assertEquals(1234.5, p2.amount, 1e-6)
        assertEquals("1234.5", p2.amountText)
        assertEquals("1 g", p2.unitHint)

        val p3 = FoodPortionUtils.parseInitialAmountAndUnit("2 x 100 g")
        assertEquals(2.0, p3.amount, 1e-6)
        assertEquals("2", p3.amountText)
        assertEquals("100 g", p3.unitHint)

        val p4 = FoodPortionUtils.parseInitialAmountAndUnit("1,5 x kus (120 g)")
        assertEquals(1.5, p4.amount, 1e-6)
        assertEquals("1.5", p4.amountText)
        assertEquals("kus (120 g)", p4.unitHint)

        val p5 = FoodPortionUtils.parseInitialAmountAndUnit("0,25 g")
        assertEquals(0.25, p5.amount, 1e-6)
        assertEquals("0.25", p5.amountText)
        assertEquals("g", p5.unitHint)

        val p6 = FoodPortionUtils.parseInitialAmountAndUnit("1,5 ks")
        assertEquals(1.5, p6.amount, 1e-6)
        assertEquals("1.5", p6.amountText)
        assertEquals("ks", p6.unitHint)
    }

    @Test
    fun matchUnitOptionNeverMatchesBareGramTo100gOrKus() {
        val options = listOf(
            FoodFormUnitOption("u100", "100 g", 100.0),
            FoodFormUnitOption("ukus", "1 kus (120 g)", 120.0),
            FoodFormUnitOption("u1", "1 g", 1.0)
        )

        val parsed125 = FoodPortionUtils.parseInitialAmountAndUnit("125,5 g")
        val (opt125, amt125) = FoodPortionUtils.matchUnitOption(parsed125, "125,5 g", options)
        assertEquals("u1", opt125.id)
        assertEquals(125.5, amt125, 1e-6)

        val parsed1200 = FoodPortionUtils.parseInitialAmountAndUnit("1 200 g")
        val (opt1200, amt1200) = FoodPortionUtils.matchUnitOption(parsed1200, "1 200 g", options)
        assertEquals("u1", opt1200.id)
        assertEquals(1200.0, amt1200, 1e-6)

        val parsed2x100 = FoodPortionUtils.parseInitialAmountAndUnit("2 x 100 g")
        val (opt2x100, amt2x100) = FoodPortionUtils.matchUnitOption(parsed2x100, "2 x 100 g", options)
        assertEquals("u100", opt2x100.id)
        assertEquals(2.0, amt2x100, 1e-6)

        val parsedKus = FoodPortionUtils.parseInitialAmountAndUnit("1,5 x kus (120 g)")
        val (optKus, amtKus) = FoodPortionUtils.matchUnitOption(parsedKus, "1,5 x kus (120 g)", options)
        assertEquals("ukus", optKus.id)
        assertEquals(1.5, amtKus, 1e-6)

        val parsedKg = FoodPortionUtils.parseInitialAmountAndUnit("0,5 kg")
        val (optKg, amtKg) = FoodPortionUtils.matchUnitOption(parsedKg, "0,5 kg", options)
        assertEquals("u1", optKg.id)
        assertEquals(500.0, amtKg, 1e-6)

        val parsedImplicitKus = FoodPortionUtils.parseInitialAmountAndUnit("kus (120 g)")
        val (optImplicitKus, amtImplicitKus) = FoodPortionUtils.matchUnitOption(parsedImplicitKus, "kus (120 g)", options)
        assertEquals("ukus", optImplicitKus.id)
        assertEquals(1.0, amtImplicitKus, 1e-6)
    }

    @Test
    fun parseInitialAmountAndUnitHandlesImplicitSingleNamedUnitsAndFallbackFlag() {
        val barePortion = FoodPortionUtils.parseInitialAmountAndUnit("porce")
        assertEquals(1.0, barePortion.amount, 1e-6)
        assertEquals("1", barePortion.amountText)
        assertEquals("porce", barePortion.unitHint)
        assertEquals(false, barePortion.isFallbackDefault)

        val portionWithGrams = FoodPortionUtils.parseInitialAmountAndUnit("porce (150 g)")
        assertEquals(1.0, portionWithGrams.amount, 1e-6)
        assertEquals("1", portionWithGrams.amountText)
        assertEquals("porce (150 g)", portionWithGrams.unitHint)
        assertEquals(false, portionWithGrams.isFallbackDefault)

        val blank = FoodPortionUtils.parseInitialAmountAndUnit("")
        assertEquals(true, blank.isFallbackDefault)

        val dash = FoodPortionUtils.parseInitialAmountAndUnit("-")
        assertEquals(true, dash.isFallbackDefault)

        val bareGram = FoodPortionUtils.parseInitialAmountAndUnit("g")
        assertEquals(true, bareGram.isFallbackDefault)
    }

    @Test
    fun resolveCustomFoodPortionNeverDefaultsTo100Portions() {
        assertEquals("1 porce" to 1.0, FoodPortionUtils.resolveCustomFoodPortion(null))
        assertEquals("1 porce" to 1.0, FoodPortionUtils.resolveCustomFoodPortion(""))
        assertEquals("1 porce" to 1.0, FoodPortionUtils.resolveCustomFoodPortion("-"))
        assertEquals("porce" to 1.0, FoodPortionUtils.resolveCustomFoodPortion("porce"))
        assertEquals("porce" to 1.0, FoodPortionUtils.resolveCustomFoodPortion("1 porce"))
        assertEquals("porce" to 2.0, FoodPortionUtils.resolveCustomFoodPortion("2 porce"))
        assertEquals("порция" to 1.0, FoodPortionUtils.resolveCustomFoodPortion("порция"))
        assertEquals("g" to 150.0, FoodPortionUtils.resolveCustomFoodPortion("150 g"))
    }

    @Test
    fun matchPersonalMealUnitAndAmountHandlesSinglePortionWithoutPrefilling100() {
        val form = com.example.kthealthsync.domain.model.PersonalMealForm(
            com.google.gson.JsonParser().parse(
                """
                {"guid":"charlotte","title":"Шарлотка","portionsMax":8,"selectedUnitGuid":"portion","selectedUnitMultiplier":1,
                 "units":[{"id":"portion","title":"porce","multiplier":-2},{"id":"percent","title":"%","multiplier":-1},{"id":"g","title":"1 g","multiplier":1}],
                 "foodstuff":[
                  {"guid":"a","selected":true,"countOriginal":1200,"count":1200,"weight":1200,"energy":2,"selectedUnitGuid":"g","selectedUnitGuidOriginal":"g","units":[{"id":"g","multiplier":1}]}
                 ]}
                """.trimIndent()
            ).asJsonObject
        )

        // Single portion strings KT can return in diary
        for (unitStr in listOf("porce", "1 porce", "1 x porce", "1 x 1 porce", "porce (150 g)", "1 x porce (150 g)", "порция", "1 порция")) {
            val (unit, amount) = FoodPortionUtils.matchPersonalMealUnitAndAmount(unitStr, form, loggedKcal = 300.0)
            assertEquals("Failed unit for '$unitStr'", "portion", unit.id)
            assertEquals("Failed amount for '$unitStr'", 1.0, amount, 1e-6)
        }

        // Fractional portions
        val (fracUnit, fracAmt) = FoodPortionUtils.matchPersonalMealUnitAndAmount("1,5 porce", form, loggedKcal = 450.0)
        assertEquals("portion", fracUnit.id)
        assertEquals(1.5, fracAmt, 1e-6)

        // Grams with parenthetical portion label must match grams, not 100 portions
        val (gramParenUnit, gramParenAmt) = FoodPortionUtils.matchPersonalMealUnitAndAmount("100 g (1 porce)", form, loggedKcal = 200.0)
        assertEquals("g", gramParenUnit.id)
        assertEquals(100.0, gramParenAmt, 1e-6)

        // Regular grams and percent
        val (gramUnit, gramAmt) = FoodPortionUtils.matchPersonalMealUnitAndAmount("150 g", form, loggedKcal = 300.0)
        assertEquals("g", gramUnit.id)
        assertEquals(150.0, gramAmt, 1e-6)

        val (pctUnit, pctAmt) = FoodPortionUtils.matchPersonalMealUnitAndAmount("12,5%", form, loggedKcal = 300.0)
        assertEquals("percent", pctUnit.id)
        assertEquals(12.5, pctAmt, 1e-6)

        // Blank or unparseable diary unit infers portion count from logged kcal (300 kcal = 1 portion, 600 kcal = 2 portions)
        val (blankUnit1, blankAmt1) = FoodPortionUtils.matchPersonalMealUnitAndAmount("", form, loggedKcal = 300.0)
        assertEquals("portion", blankUnit1.id)
        assertEquals(1.0, blankAmt1, 1e-6)

        val (dashUnit2, dashAmt2) = FoodPortionUtils.matchPersonalMealUnitAndAmount("-", form, loggedKcal = 600.0)
        assertEquals("portion", dashUnit2.id)
        assertEquals(2.0, dashAmt2, 1e-6)
    }

    @Test
    fun convertAmountOnUnitChangePreservesEffectiveWeight() {
        val gram = FoodFormUnitOption("u1", "1 g", 1.0)
        val kus = FoodFormUnitOption("ukus", "1 kus (120 g)", 120.0)
        val hundredG = FoodFormUnitOption("u100", "100 g", 100.0)

        val gToKus = FoodPortionUtils.convertAmountOnUnitChange(150.0, gram, kus)
        assertEquals(1.25, gToKus!!, 1e-6)

        val kusToG = FoodPortionUtils.convertAmountOnUnitChange(1.25, kus, gram)
        assertEquals(150.0, kusToG!!, 1e-6)

        val gTo100 = FoodPortionUtils.convertAmountOnUnitChange(1234.5, gram, hundredG)
        assertEquals(12.345, gTo100!!, 1e-6)

        assertNull(FoodPortionUtils.convertAmountOnUnitChange(null, gram, kus))
        assertEquals(0.0, FoodPortionUtils.convertAmountOnUnitChange(0.0, gram, kus)!!, 1e-6)
    }
}
