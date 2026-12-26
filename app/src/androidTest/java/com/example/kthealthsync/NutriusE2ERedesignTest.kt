package com.example.kthealthsync

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.time.CalendarDayClock
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class NutriusE2ERedesignTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @get:Rule
    val notificationPermissionRule: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            GrantPermissionRule.grant()
        }

    private class MutableClock(
        @Volatile var currentInstant: Instant,
        private val zoneId: ZoneId
    ) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    private val zone = ZoneId.of("Europe/Prague")
    private val fixedToday = LocalDate.of(2026, 12, 26)
    private val fixedYesterday = fixedToday.minusDays(1)

    private lateinit var app: NutriusApplication
    private lateinit var mutableClock: MutableClock
    private lateinit var testCalendar: CalendarDayClock
    private lateinit var fakeApi: FakeKalorickeApiService
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        app = instrumentation.targetContext.applicationContext as NutriusApplication
        mutableClock = MutableClock(
            fixedToday.atTime(10, 0).atZone(zone).toInstant(),
            zone
        )
        testCalendar = CalendarDayClock(clock = mutableClock, zone = { zone })
        fakeApi = FakeKalorickeApiService(today = fixedToday)

        runBlocking {
            app.preferencesManager.saveCookie("JSESSIONID=fake_test_session_12345")
            app.preferencesManager.saveAppLanguage(AppLanguage.RU)
            app.preferencesManager.setUseNewUi(true)
        }
        app.installTestingDependencies(api = fakeApi, testCalendar = testCalendar)
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    private fun launchApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String, substring: Boolean = false, timeoutMs: Long = 10_000) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithText(text, substring = substring)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitUntilGone(text: String, substring: Boolean = false, timeoutMs: Long = 10_000) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithText(text, substring = substring)
                .fetchSemanticsNodes().isEmpty()
        }
    }

    private fun saveScreenshot(filename: String) {
        Thread.sleep(350)
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        uiAutomation.executeShellCommand("mkdir -p /sdcard/Download/nutrius_screenshots").use { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        uiAutomation.executeShellCommand("screencap -p /sdcard/Download/nutrius_screenshots/$filename").use { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
    }

    private fun swipeRowLeft(itemText: String) {
        val nodeBounds = composeRule.onNodeWithText(itemText).fetchSemanticsNode().boundsInRoot
        val y = nodeBounds.center.y
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(right - 80f, y),
                end = Offset(left + 80f, y),
                durationMillis = 380
            )
        }
    }

    private fun swipeRowRight(itemText: String) {
        val nodeBounds = composeRule.onNodeWithText(itemText).fetchSemanticsNode().boundsInRoot
        val y = nodeBounds.center.y
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(left + 80f, y),
                end = Offset(right - 80f, y),
                durationMillis = 380
            )
        }
    }

    /**
     * Regression test for the exact critical bug reported by the user:
     * Switching from Yesterday (Breakfast slot #0 = Витамин D3 2000 IU)
     * to Today (Breakfast slot #0 = Мандаринка), then:
     * 1) Diagonal thumb scroll must NOT trigger accidental deletion
     * 2) Intentional left-swipe deletes ONLY Мандаринка with Telegram Undo banner
     * 3) Undo restores Мандаринка with ZERO server delete calls
     * 4) Re-swiping Мандаринка + switching to Yesterday flushes ONLY today_tangerine
     *    to the server, leaving Yesterday's Витамин D3 2000 IU completely untouched!
     */
    @Test
    fun test01_yesterdayToToday_swipeDeleteTangerine_neverDeletesYesterdayVitaminD3() {
        launchApp()

        // 1. Wait for Today's diary to load and capture OLED v2 Today screenshot
        waitForText("Мандаринка")
        composeRule.onNodeWithText("Витамин D3 2000 IU").assertDoesNotExist()
        saveScreenshot("01_today_dashboard_oled.png")

        // 2. Switch to Yesterday by tapping "25" in WeekDayStrip
        composeRule.onNodeWithText("25").performClick()
        waitForText("Витамин D3 2000 IU")
        composeRule.onNodeWithText("Мандаринка").assertDoesNotExist()
        saveScreenshot("02_yesterday_diary.png")

        // 3. Switch back to Today ("Сегодня" chip in TopBar)
        composeRule.onNodeWithText("Сегодня").performClick()
        waitForText("Мандаринка")
        composeRule.onNodeWithText("Витамин D3 2000 IU").assertDoesNotExist()

        // 4. Diagonal thumb scroll on Мандаринка must NOT trigger delete
        val rowY = composeRule.onNodeWithText("Мандаринка").fetchSemanticsNode().boundsInRoot.center.y
        composeRule.onRoot().performTouchInput {
            down(Offset(centerX, rowY))
            moveBy(Offset(-90f, -150f), delayMillis = 80)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Мандаринка").assertIsDisplayed()
        composeRule.onNodeWithText("Отменить").assertDoesNotExist()
        assertTrue("No server deletes should happen on diagonal scroll", fakeApi.deletedIdBatches.isEmpty())

        // 5. Intentional full-width horizontal left-swipe on Мандаринка (> delete threshold)
        swipeRowLeft("Мандаринка")

        // Verify Telegram Undo banner appears with Мандаринка (NOT Витамин D3!)
        waitForText("Отменить")
        composeRule.onNodeWithText("Витамин D3 2000 IU").assertDoesNotExist()
        composeRule.onNodeWithText("Из «", substring = true).assertIsDisplayed()
        saveScreenshot("03_telegram_undo_banner.png")

        // Lossless Undo: server must NOT have received any delete call yet!
        assertTrue(
            "Deferred delete must NOT hit server while Undo timer is active",
            fakeApi.deletedIdBatches.isEmpty()
        )

        // 6. Tap Undo -> Мандаринка returns immediately, banner disappears, still 0 server deletes
        composeRule.onNodeWithText("Отменить").performClick()
        waitUntilGone("Отменить")
        composeRule.onNodeWithText("Мандаринка").assertIsDisplayed()
        assertTrue(
            "Undone delete must NEVER hit server",
            fakeApi.deletedIdBatches.isEmpty()
        )

        // 7. Swipe-delete Мандаринка again, then IMMEDIATELY switch to Yesterday before 5s timeout
        swipeRowLeft("Мандаринка")
        waitForText("Отменить")

        composeRule.onNodeWithText("25").performClick()
        waitForText("Витамин D3 2000 IU")
        waitUntilGone("Отменить")

        // Wait briefly for async deleteEntries network call to complete
        composeRule.waitUntil(timeoutMillis = 5_000) {
            fakeApi.allDeletedIds().contains("today_tangerine")
        }

        // CRITICAL ASSERTIONS:
        // - ONLY today_tangerine was deleted on server
        // - yest_d3 was NEVER deleted and is STILL in Yesterday's diary on UI & server!
        assertEquals(setOf("today_tangerine"), fakeApi.allDeletedIds())
        assertTrue(
            "Yesterday's Vitamin D3 must remain intact on server",
            fakeApi.getEntryIdsForDate(fixedYesterday).contains("yest_d3")
        )
        assertFalse(
            "Today's Tangerine must be removed on server",
            fakeApi.getEntryIdsForDate(fixedToday).contains("today_tangerine")
        )
        composeRule.onNodeWithText("Витамин D3 2000 IU").assertIsDisplayed()

        // 8. Switch back to Today and confirm Мандаринка stays gone (no stale cache resurrection!)
        composeRule.onNodeWithText("Сегодня").performClick()
        waitForText("Кофе с молоком")
        composeRule.onNodeWithText("Мандаринка").assertDoesNotExist()
    }

    @Test
    fun test02_editFoodSheet_andSwipeCloneFlow() {
        launchApp()
        waitForText("Кофе с молоком")

        // Open Edit sheet by tapping a food row
        composeRule.onNodeWithText("Кофе с молоком").performClick()
        waitForText("Сохранить")
        saveScreenshot("04_edit_food_sheet.png")

        // Delete from inside Edit sheet -> confirmation dialog -> triggers Telegram Undo banner
        composeRule.onNodeWithContentDescription("Удалить").performClick()
        waitForText("Удалить запись?")
        composeRule.onNodeWithText("Удалить").performClick()
        waitForText("Отменить")
        // Cancel via Undo so we verify EditSheet delete is also lossless
        composeRule.onNodeWithText("Отменить").performClick()
        waitUntilGone("Отменить")
        composeRule.onNodeWithText("Кофе с молоком").assertIsDisplayed()
        assertTrue(fakeApi.allDeletedIds().isEmpty())

        // Right-swipe on Лосось с рисом басмати -> opens Clone sheet
        // Scroll comfortably above the floating QuickLogDock before swiping
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.72f, endY = top + (bottom - top) * 0.30f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        swipeRowRight("Лосось с рисом басмати")
        waitForText("Клон")
        composeRule.onNodeWithText("Клон").performClick()

        // Wait for server addFoodstuff call from clone
        composeRule.waitUntil(timeoutMillis = 6_000) {
            fakeApi.addedFoodRequests.any { it.guid == "guid_salmon" }
        }
        assertTrue(
            "Clone must target Today's date",
            fakeApi.addedFoodRequests.any { it.guid == "guid_salmon" && it.date == "26.12.2026" }
        )
    }

    @Test
    fun test03_longPressMultiSelect_andBatchDeleteIsolatedToSelectedDate() {
        launchApp()
        waitForText("Мандаринка")

        // Long-press Мандаринка to enter Multi-Select mode
        composeRule.onNodeWithText("Мандаринка").performTouchInput {
            longClick(center)
        }
        waitForText("Выбрано: 1")

        // Tap Кофе с молоком to add to batch selection
        composeRule.onNodeWithText("Кофе с молоком").performClick()
        waitForText("Выбрано: 2")
        saveScreenshot("05_multiselect_bar.png")

        // Tap Delete icon button in floating multi-select bar -> confirmation dialog
        composeRule.onNodeWithContentDescription("Удалить").performClick()
        waitForText("Удалить запись?")
        // Confirm delete
        composeRule.onNodeWithText("Удалить").performClick()

        composeRule.waitUntil(timeoutMillis = 6_000) {
            fakeApi.allDeletedIds().containsAll(setOf("today_tangerine", "today_coffee"))
        }

        assertEquals(setOf("today_tangerine", "today_coffee"), fakeApi.allDeletedIds())
        assertEquals(
            "Yesterday's entries must be 100% untouched by Today's batch delete",
            listOf("yest_d3", "yest_oats", "yest_chicken"),
            fakeApi.getEntryIdsForDate(fixedYesterday)
        )
    }

    @Test
    fun test04_searchAndAddFoodFlow_logsToTodayDiary() {
        launchApp()
        waitForText("Поиск продуктов...")

        // Tap Search pill in QuickLogDock
        composeRule.onNodeWithText("Поиск продуктов...").performClick()
        waitForText("Творог 5% классический")
        saveScreenshot("06_search_screen.png")

        // Tap result to open Quick Portion sheet and log it ("Записать")
        composeRule.onNodeWithText("Творог 5% классический").performClick()
        waitForText("Записать")
        composeRule.onNodeWithText("Записать").performClick()

        // Verify server received addFoodstuff for Today's date
        composeRule.waitUntil(timeoutMillis = 6_000) {
            fakeApi.addedFoodRequests.any { it.guid == "guid_tvaroh" }
        }
        val added = fakeApi.addedFoodRequests.first { it.guid == "guid_tvaroh" }
        assertEquals("26.12.2026", added.date)
    }

    @Test
    fun test05_settingsScreen_andOldNewUiSwitch() {
        launchApp()
        waitForText("Мандаринка")

        // Open Settings via TopBar gear icon
        composeRule.onNodeWithContentDescription("Настройки").performClick()
        waitForText("Новый интерфейс (v2)")
        saveScreenshot("07_settings_screen.png")

        // Toggle switch to Old Classic UI
        composeRule.onNodeWithText("Новый интерфейс (v2)").performClick()
        composeRule.waitForIdle()

        // Go back to Dashboard -> Classic UI should render!
        // On Classic UI, DailyDiarySpoiler ("Приёмы пищи") is collapsed by default.
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Приёмы пищи", timeoutMs = 10_000)
        composeRule.onNodeWithText("Белки").assertIsDisplayed()
        composeRule.onNodeWithText("Поиск продуктов...").assertDoesNotExist()
        saveScreenshot("08_classic_ui_dashboard.png")

        // Switch back to New OLED v2 UI so we leave preferences clean
        runBlocking { app.preferencesManager.setUseNewUi(true) }
    }

    @Test
    fun test06_midnightRollover_holdsDateDuringActiveUndoThenAdvancesCleanly() {
        launchApp()
        waitForText("Мандаринка")

        // Swipe-delete Мандаринка so Telegram Undo banner holds the active date (26.12.2026)
        swipeRowLeft("Мандаринка")
        waitForText("Отменить")

        // Advance clock past midnight to 27.12.2026 while Undo banner is active!
        mutableClock.currentInstant = fixedToday.plusDays(1).atTime(0, 5).atZone(zone).toInstant()
        testCalendar.recheck()
        composeRule.waitForIdle()

        // Because holdDate() is active while pendingDeletes is non-empty,
        // the screen must stay pinned on 26.12.2026 and Undo must still belong to 26.12.2026!
        composeRule.onNodeWithText("Отменить").assertIsDisplayed()
        composeRule.onNodeWithText("Кофе с молоком").assertIsDisplayed()

        // Tap Undo -> releases holdDate() -> Dashboard cleanly reconciles to the new day (27.12.2026)!
        composeRule.onNodeWithText("Отменить").performClick()
        waitUntilGone("Отменить")
        waitUntilGone("Кофе с молоком")

        // Zero deletes hit server, and 26.12.2026 diary is completely intact!
        assertTrue(fakeApi.allDeletedIds().isEmpty())
        assertTrue(fakeApi.getEntryIdsForDate(fixedToday).contains("today_tangerine"))
        assertTrue(
            "New day 27.12.2026 must have been fetched after rollover",
            fakeApi.fetchedDates.contains("27.12.2026")
        )
    }

    @Test
    fun test07_oledSkeleton_displayedOnUncachedDaySwitch() {
        launchApp()
        waitForText("Мандаринка")

        // Delay the next uncached day fetch so we can verify & capture the OLED v2 skeleton
        fakeApi.networkDelayMs = 2_000L
        composeRule.onNodeWithText("24").performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("redesign_dashboard_skeleton")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("redesign_dashboard_skeleton").assertIsDisplayed()
        saveScreenshot("09_oled_v2_skeleton.png")

        // Once network responds, skeleton disappears cleanly
        fakeApi.networkDelayMs = 0L
        composeRule.waitUntil(timeoutMillis = 6_000) {
            composeRule.onAllNodesWithTag("redesign_dashboard_skeleton")
                .fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun test08_oledDragAndDrop_moveToAutoExpandedMeal_andCloneInSameMeal() {
        launchApp()
        waitForText("Мандаринка")

        // Scroll Breakfast & meals comfortably into the middle of the screen so we don't hit the bottom edge auto-scroll zone
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.72f, endY = top + (bottom - top) * 0.34f, durationMillis = 250)
        }
        composeRule.waitForIdle()

        // 1. Drag Мандаринка from Breakfast ("1") onto the LEFT half of auto-expanded Morning Snack ("2") -> MOVE
        val handleBounds = composeRule.onNodeWithTag("drag_handle_today_tangerine")
            .fetchSemanticsNode().boundsInRoot
        val startOffset = handleBounds.center

        // Hold past long-press timeout to initiate drag, which also reveals empty meals (e.g. meal_card_2)
        composeRule.onRoot().performTouchInput {
            down(startOffset)
            advanceEventTime(700)
            moveBy(Offset(2f, 2f), delayMillis = 50)
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("redesign_drag_ghost")
                .fetchSemanticsNodes().isNotEmpty()
        }
        // Empty meal_card_2 must auto-expand while dragging!
        composeRule.onNodeWithTag("meal_card_2").assertIsDisplayed()
        // Multi-select must NOT have been triggered by holding the drag handle
        composeRule.onNodeWithText("Выбрано:", substring = true).assertDoesNotExist()

        val targetMeal2 = composeRule.onNodeWithTag("meal_card_2").fetchSemanticsNode().boundsInRoot
        val moveTargetOffset = Offset(
            x = targetMeal2.left + targetMeal2.width * 0.25f,
            y = targetMeal2.center.y
        )
        composeRule.onRoot().performTouchInput {
            moveTo(moveTargetOffset, delayMillis = 220)
        }
        composeRule.waitForIdle()
        saveScreenshot("10_oled_v2_drag_move.png")

        composeRule.onRoot().performTouchInput {
            up()
        }

        // Server must receive a same-day MOVE ("0") of today_tangerine -> meal "2"
        composeRule.waitUntil(timeoutMillis = 6_000) {
            fakeApi.movedRequests.any { it.first == "today_tangerine" && it.second == "2" }
        }
        assertTrue(
            "Drag-Move must target meal 2 on same day ('0')",
            fakeApi.movedRequests.any {
                it.first == "today_tangerine" && it.second == "2" && it.third == "0"
            }
        )

        // 2. Drag Кофе с молоком onto the RIGHT half of its own Breakfast card ("1") -> CLONE
        val coffeeHandle = composeRule.onNodeWithTag("drag_handle_today_coffee")
            .fetchSemanticsNode().boundsInRoot
        val meal1Bounds = composeRule.onNodeWithTag("meal_card_1")
            .fetchSemanticsNode().boundsInRoot
        val cloneTargetOffset = Offset(
            x = meal1Bounds.left + meal1Bounds.width * 0.78f,
            y = meal1Bounds.center.y
        )

        composeRule.onRoot().performTouchInput {
            down(coffeeHandle.center)
            advanceEventTime(700)
            moveTo(cloneTargetOffset, delayMillis = 240)
        }
        composeRule.waitForIdle()
        saveScreenshot("11_oled_v2_drag_clone.png")

        composeRule.onRoot().performTouchInput {
            up()
        }

        // Server must receive a CLONE (addFoodstuff) of guid_coffee into meal "1" on Today's date
        composeRule.waitUntil(timeoutMillis = 6_000) {
            fakeApi.addedFoodRequests.any { it.guid == "guid_coffee" && it.diaryTimeGuid == "1" }
        }
        assertTrue(
            "Drag-Clone must target meal 1 on 26.12.2026",
            fakeApi.addedFoodRequests.any {
                it.guid == "guid_coffee" && it.diaryTimeGuid == "1" && it.date == "26.12.2026"
            }
        )
    }
}
