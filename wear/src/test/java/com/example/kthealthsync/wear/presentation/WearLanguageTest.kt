package com.example.kthealthsync.wear.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WearLanguageTest {

    @Test
    fun fromCode_mapsSupportedAndRelatedLocales() {
        assertEquals(WearLanguage.RU, WearLanguage.fromCode("ru"))
        assertEquals(WearLanguage.RU, WearLanguage.fromCode("RU"))
        assertEquals(WearLanguage.RU, WearLanguage.fromCode("uk"))
        assertEquals(WearLanguage.CS, WearLanguage.fromCode("cs"))
        assertEquals(WearLanguage.CS, WearLanguage.fromCode("cz"))
        assertEquals(WearLanguage.CS, WearLanguage.fromCode("sk"))
        assertEquals(WearLanguage.EN, WearLanguage.fromCode("en"))
        assertNull(WearLanguage.fromCode(null))
        assertNull(WearLanguage.fromCode(""))
        assertNull(WearLanguage.fromCode("de"))
    }

    @Test
    fun resolveFallback_prefersCookieLocaleOverSystemLocale() {
        assertEquals(
            WearLanguage.RU,
            WearLanguage.resolveFallback("JSESSIONID=abc; CookieLocaleResolver.LOCALE=ru_RU", systemLanguage = "en")
        )
        assertEquals(
            WearLanguage.CS,
            WearLanguage.resolveFallback("CookieLocaleResolver.LOCALE=cs_CZ", systemLanguage = "en")
        )
        assertEquals(
            WearLanguage.EN,
            WearLanguage.resolveFallback("JSESSIONID=abc", systemLanguage = "en")
        )
        assertEquals(
            WearLanguage.CS,
            WearLanguage.resolveFallback(null, systemLanguage = "cs")
        )
        assertEquals(
            WearLanguage.RU,
            WearLanguage.resolveFallback("", systemLanguage = "ru")
        )
    }

    @Test
    fun wearStrings_allLanguagesHaveSixMealSlots() {
        for (lang in WearLanguage.entries) {
            val strings = getWearStrings(lang)
            assertEquals(6, strings.mealSlots.size)
            assertEquals(listOf("1", "2", "3", "4", "5", "6"), strings.mealSlots.map { it.id })
        }
    }
}
