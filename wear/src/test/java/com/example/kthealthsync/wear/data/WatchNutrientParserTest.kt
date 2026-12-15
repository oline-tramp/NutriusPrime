package com.example.kthealthsync.wear.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchNutrientParserTest {

    @Test
    fun parsePortionGrams_variousFormats() {
        assertEquals(20.0, WatchNutrientParser.parsePortionGrams("kus (20 g)"), 0.01)
        assertEquals(20.0, WatchNutrientParser.parsePortionGrams("1 kus (20 g)"), 0.01)
        assertEquals(300.0, WatchNutrientParser.parsePortionGrams("2 x kus (150 g)"), 0.01)
        assertEquals(500.0, WatchNutrientParser.parsePortionGrams("balení (0.5 kg)"), 0.01)
        assertEquals(250.0, WatchNutrientParser.parsePortionGrams("250 ml"), 0.01)
        assertEquals(900.0, WatchNutrientParser.parsePortionGrams("900 ml"), 0.01)
        assertEquals(1000.0, WatchNutrientParser.parsePortionGrams("1 l"), 0.01)
        assertEquals(2.0, WatchNutrientParser.parsePortionGrams("2 g"), 0.01)
        assertEquals(1.5, WatchNutrientParser.parsePortionGrams("1 tableta (1,5 g)"), 0.01)
        assertEquals(0.0, WatchNutrientParser.parsePortionGrams(null), 0.01)
        assertEquals(0.0, WatchNutrientParser.parsePortionGrams(""), 0.01)
    }

    @Test
    fun parseEnergyKcal_handlesCzechCommaAndNbsp() {
        assertEquals(94.0, WatchNutrientParser.parseEnergyKcal("94")!!, 0.001)
        assertEquals(89.4, WatchNutrientParser.parseEnergyKcal("89,4 kcal")!!, 0.001)
        assertEquals(1234.5, WatchNutrientParser.parseEnergyKcal("1\u00a0234,5 kcal")!!, 0.001)
        assertEquals(0.0, WatchNutrientParser.parseEnergyKcal("0")!!, 0.001)
        assertEquals(null, WatchNutrientParser.parseEnergyKcal(""))
        assertEquals(null, WatchNutrientParser.parseEnergyKcal(null))
    }

    @Test
    fun resolveUnitLabel_respectsWordBoundaries() {
        assertEquals("г", WatchNutrientParser.resolveUnitLabel("g"))
        assertEquals("г", WatchNutrientParser.resolveUnitLabel("100 g"))
        assertEquals("г", WatchNutrientParser.resolveUnitLabel("1 lžíce (15 g)"))
        assertEquals("г", WatchNutrientParser.resolveUnitLabel("1 lžíce"))
        assertEquals("мл", WatchNutrientParser.resolveUnitLabel("ml"))
        assertEquals("мл", WatchNutrientParser.resolveUnitLabel("100 ml"))
        assertEquals("мл", WatchNutrientParser.resolveUnitLabel("0.5 l"))
        assertEquals("мл", WatchNutrientParser.resolveUnitLabel("1 л"))
        assertEquals("г", WatchNutrientParser.resolveUnitLabel(null))
    }

    @Test
    fun formatFoodSubtitle_formatsBareUnitsAsPer100() {
        assertEquals("94 ккал / 100 г", WatchNutrientParser.formatFoodSubtitle("94", "g"))
        assertEquals("0 ккал / 100 мл", WatchNutrientParser.formatFoodSubtitle("0", "ml"))
        assertEquals("89,4 ккал / 100 г", WatchNutrientParser.formatFoodSubtitle("89,4", "g"))
        assertEquals("120 kcal / 1 kus (90 g)", WatchNutrientParser.formatFoodSubtitle("120 kcal", "1 kus (90 g)"))
        assertEquals("", WatchNutrientParser.formatFoodSubtitle(null, null))
    }

    @Test
    fun formatFoodSubtitle_and_resolveUnitLabel_supportLocalizedLabels() {
        assertEquals("g", WatchNutrientParser.resolveUnitLabel("100 g", gramLabel = "g", mlLabel = "ml"))
        assertEquals("ml", WatchNutrientParser.resolveUnitLabel("250 ml", gramLabel = "g", mlLabel = "ml"))
        assertEquals(true, WatchNutrientParser.isLiquidUnit("250 ml"))
        assertEquals(true, WatchNutrientParser.isLiquidUnit("1 l"))
        assertEquals(false, WatchNutrientParser.isLiquidUnit("1 lžíce (15 g)"))
        assertEquals(
            "94 kcal / 100 g",
            WatchNutrientParser.formatFoodSubtitle("94", "g", kcalLabel = "kcal", gramLabel = "g", mlLabel = "ml")
        )
        assertEquals(
            "45 kcal / 100 ml",
            WatchNutrientParser.formatFoodSubtitle("45", "ml", kcalLabel = "kcal", gramLabel = "g", mlLabel = "ml")
        )
    }
}
