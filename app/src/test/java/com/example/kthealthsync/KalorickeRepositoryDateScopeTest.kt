package com.example.kthealthsync

import com.example.kthealthsync.data.repository.KalorickeRepository
import com.example.kthealthsync.data.repository.RepositoryPreferences
import com.example.kthealthsync.domain.model.FoodCategory
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.time.DiaryDateState
import com.example.kthealthsync.domain.time.DiaryDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.Continuation

class KalorickeRepositoryDateScopeTest {

    private class FakePrefs : RepositoryPreferences {
        override val cookieFlow = MutableStateFlow("JSESSIONID=test_cookie")
        override val emailFlow = MutableStateFlow("")
        override val passwordHashFlow = MutableStateFlow("")
        override val nutrientGoalsFlow = MutableStateFlow(NutrientGoals())
        override suspend fun saveCookie(cookie: String) { cookieFlow.value = cookie }
        override suspend fun saveNutrientGoals(goals: NutrientGoals) { nutrientGoalsFlow.value = goals }
        override fun getFoodCategory(guidOrUrl: String): String? = null
        override fun saveFoodCategory(guidOrUrl: String, categoryName: String) {}
    }

    @Test
    fun deleteDiaryEntries_invalidatingTargetDate_neverCorruptsYesterdayCache() = runTest {
        val prefs = FakePrefs()
        val deletedCalls = CopyOnWriteArrayList<String>()
        val diaries = mutableMapOf(
            "25.12.2026" to mutableListOf(
                Foodstuff(id = "yest_d3", title = "Витамин D3", energy = "0")
            ),
            "26.12.2026" to mutableListOf(
                Foodstuff(id = "today_mandarin", title = "Мандаринка", energy = "53"),
                Foodstuff(id = "today_coffee", title = "Кофе", energy = "85")
            )
        )

        val api = Proxy.newProxyInstance(
            KalorickeApiService::class.java.classLoader,
            arrayOf(KalorickeApiService::class.java)
        ) { _, method, args ->
            val argList = args?.toList().orEmpty()
            val realArgs = if (argList.lastOrNull() is Continuation<*>) argList.dropLast(1) else argList
            when (method.name) {
                "getDiary" -> {
                    val date = realArgs[0] as String
                    DiaryResponse(
                        DiaryData(
                            times = listOf(MealTime(id = "1", title = "Snídaně", foodstuff = diaries[date].orEmpty().toList()))
                        )
                    )
                }
                "deleteFoodstuffDiary" -> {
                    val ids = realArgs[0] as String
                    deletedCalls.add(ids)
                    val idSet = ids.split(",").toSet()
                    diaries.values.forEach { list -> list.removeAll { it.id in idSet } }
                    DiaryActionResponse(code = 0, message = "OK")
                }
                else -> error("Unexpected API method: ${method.name}")
            }
        } as KalorickeApiService

        val repo = KalorickeRepository(api = api, prefs = prefs, nanoClient = null)

        // Fetch both days so both are cached
        val (_, yestBefore) = repo.getEnrichedDailySummary("25.12.2026", withMeals = false)
        val (_, todayBefore) = repo.getEnrichedDailySummary("26.12.2026", withMeals = false)
        assertEquals(listOf("yest_d3"), yestBefore.data?.times?.first()?.foodstuff?.map { it.id })
        assertEquals(listOf("today_mandarin", "today_coffee"), todayBefore.data?.times?.first()?.foodstuff?.map { it.id })
        assertNotNull(repo.getCachedDailySummary("25.12.2026"))
        assertNotNull(repo.getCachedDailySummary("26.12.2026"))

        // Delete today's mandarin and invalidate ONLY today's cache
        repo.invalidateDiaryCache("26.12.2026")
        val deleteResult = repo.deleteDiaryEntries(setOf("today_mandarin"))
        assertTrue(deleteResult.isSuccess)
        repo.invalidateDiaryCache("26.12.2026")

        assertEquals(listOf("today_mandarin"), deletedCalls)
        assertNull(repo.getCachedDailySummary("26.12.2026"))
        assertNotNull(repo.getCachedDailySummary("25.12.2026"))

        // Re-fetch both days and verify Yesterday is intact and Today no longer has mandarin
        val (todaySummaryAfter, todayAfter) = repo.getEnrichedDailySummary("26.12.2026", withMeals = false)
        val (_, yestAfter) = repo.getEnrichedDailySummary("25.12.2026", withMeals = false)
        assertEquals(listOf("today_coffee"), todayAfter.data?.times?.first()?.foodstuff?.map { it.id })
        assertEquals(85.0, todaySummaryAfter.kcal, 0.01)
        assertEquals(listOf("yest_d3"), yestAfter.data?.times?.first()?.foodstuff?.map { it.id })
    }

    @Test
    fun diaryDateState_holdPreventsMidnightSwitch_thenReconcilesCleanlyOnRelease() {
        val dec26 = LocalDate.of(2026, 12, 26)
        val dec27 = LocalDate.of(2026, 12, 27)
        val state = DiaryDateState(today = dec26, initial = DiaryDay.Today)

        assertEquals(dec26, state.displayedDate)

        // Hold date while Undo banner or Edit sheet is active
        val token = state.hold()
        assertFalse("Hold must pin displayedDate across midnight", state.reconcile(dec27))
        assertEquals(dec26, state.displayedDate)

        // Release hold -> date advances cleanly to Dec 27
        state.release(token)
        assertTrue("Release must reconcile to new day", state.reconcile(dec27))
        assertEquals(dec27, state.displayedDate)
    }

    @Test
    fun diaryDateState_fixedYesterday_neverJumpsOnMidnightRollover() {
        val dec25 = LocalDate.of(2026, 12, 25)
        val dec26 = LocalDate.of(2026, 12, 26)
        val dec27 = LocalDate.of(2026, 12, 27)
        val state = DiaryDateState(today = dec26, initial = DiaryDay.Today)

        state.select(dec25, today = dec26)
        assertEquals(dec25, state.displayedDate)
        assertEquals(DiaryDay.Fixed(dec25), state.selection)

        // Midnight passes while user is looking at Dec 25 -> must stay on Dec 25!
        assertFalse(state.reconcile(dec27))
        assertEquals(dec25, state.displayedDate)
    }
}
