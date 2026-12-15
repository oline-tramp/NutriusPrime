package com.example.kthealthsync.wear.presentation

import androidx.compose.runtime.compositionLocalOf
import com.example.kthealthsync.wear.data.MealSlot
import java.util.Locale

enum class WearLanguage(val code: String) {
    RU("ru"),
    CS("cs"),
    EN("en");

    companion object {
        private val COOKIE_LOCALE_REGEX = Regex("""CookieLocaleResolver\.LOCALE=([a-zA-Z_]+)""")

        fun fromCode(code: String?): WearLanguage? {
            return when (code?.trim()?.lowercase()) {
                "ru", "uk", "be" -> RU
                "cs", "cz", "sk" -> CS
                "en" -> EN
                else -> null
            }
        }

        fun resolveFallback(cookie: String?, systemLanguage: String = Locale.getDefault().language): WearLanguage {
            if (!cookie.isNullOrBlank()) {
                val match = COOKIE_LOCALE_REGEX.find(cookie)
                val cookieLang = match?.groupValues?.getOrNull(1)?.lowercase()?.take(2)
                fromCode(cookieLang)?.let { return it }
            }
            val sys = systemLanguage.lowercase()
            return when {
                sys.startsWith("ru") || sys.startsWith("uk") || sys.startsWith("be") -> RU
                sys.startsWith("cs") || sys.startsWith("sk") -> CS
                else -> EN
            }
        }
    }
}

data class WearStrings(
    val language: WearLanguage,
    val searchPlaceholder: String,
    val searchContentDescription: String,
    val favoritesHeader: String,
    val emptyFavorites: String,
    val syncButton: String,
    val refreshList: String,
    val searchingPrefix: String,
    val resultsPrefix: String,
    val nothingFound: String,
    val mealPrefix: String,
    val tapToChange: String,
    val addButton: String,
    val addedSuccess: String,
    val saveButton: String,
    val savedSuccess: String,
    val genericError: String,
    val errorPrefix: String,
    val sessionExpired: String,
    val connectionError: String,
    val noConnection: String,
    val untitled: String,
    val unitGram: String,
    val unitMl: String,
    val unitLiter: String,
    val unitKcal: String,
    val unitPieces: String,
    val mealSlots: List<MealSlot>,
    // Today Dashboard & Meal Detail
    val todayTitle: String,
    val remainingLabel: String,
    val overGoalLabel: String,
    val eatenLabel: String,
    val proteinShort: String,
    val fatShort: String,
    val carbsShort: String,
    val detailsHeader: String,
    val waterLabel: String,
    val fiberLabel: String,
    val vegFruitLabel: String,
    val sugarLabel: String,
    val saltLabel: String,
    val supplementsLabel: String,
    val mealsHeader: String,
    val noMealsToday: String,
    val notSyncedYet: String,
    val emptyTodayHint: String,
    val refreshButton: String,
    val updatedJustNow: String,
    val updatedMinTemplate: String,
    val updatedHourTemplate: String,
    val deleteConfirm: String,
    val deletedSuccess: String,
    val deleteContentDescription: String,
    val mealEmpty: String
) {
    fun searching(query: String): String = "$searchingPrefix: \"$query\""
    fun resultsHeader(query: String): String = "$resultsPrefix: $query"
    fun mealLabel(name: String): String = "$mealPrefix: $name"
    fun approxKcal(value: Int): String = "≈ $value $unitKcal"
    fun errorCode(code: Int?): String = if (code != null) "$errorPrefix $code" else genericError
    fun kcalOfGoal(eaten: Int, goal: Int): String = "$eaten / $goal $unitKcal"
    fun kcalValue(value: Int): String = "$value $unitKcal"
    fun updatedAgo(updatedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (updatedAtMs <= 0L) return notSyncedYet
        val diffMin = ((nowMs - updatedAtMs).coerceAtLeast(0L) / 60_000L).toInt()
        return when {
            diffMin < 1 -> updatedJustNow
            diffMin < 60 -> updatedMinTemplate.replace("%d", diffMin.toString())
            else -> updatedHourTemplate.replace("%d", (diffMin / 60).toString())
        }
    }
    fun mealSlotName(slotId: String, fallback: String = ""): String {
        mealSlots.firstOrNull { it.id == slotId }?.let { return it.name }
        return fallback.ifBlank { "$mealPrefix $slotId".trim() }
    }
}

val WearRuStrings = WearStrings(
    language = WearLanguage.RU,
    searchPlaceholder = "Поиск продукта…",
    searchContentDescription = "Поиск",
    favoritesHeader = "Любимые и частые",
    emptyFavorites = "Список пуст.\nОткройте Nutrius на телефоне для синхронизации.",
    syncButton = "Синхронизировать",
    refreshList = "Обновить список",
    searchingPrefix = "Поиск",
    resultsPrefix = "Результаты",
    nothingFound = "Ничего не найдено",
    mealPrefix = "Приём",
    tapToChange = "Нажмите для смены",
    addButton = "Добавить",
    addedSuccess = "Добавлено!",
    saveButton = "Сохранить",
    savedSuccess = "Сохранено!",
    genericError = "Ошибка",
    errorPrefix = "Ошибка",
    sessionExpired = "Сессия истекла. Откройте приложение на телефоне",
    connectionError = "Ошибка соединения",
    noConnection = "Нет соединения с телефоном или сетью",
    untitled = "Без названия",
    unitGram = "г",
    unitMl = "мл",
    unitLiter = "л",
    unitKcal = "ккал",
    unitPieces = "шт",
    mealSlots = listOf(
        MealSlot("1", "Завтрак"),
        MealSlot("2", "2-й завтрак"),
        MealSlot("3", "Обед"),
        MealSlot("4", "Полдник"),
        MealSlot("5", "Ужин"),
        MealSlot("6", "2-й ужин")
    ),
    todayTitle = "Сегодня",
    remainingLabel = "осталось",
    overGoalLabel = "сверх цели",
    eatenLabel = "съедено",
    proteinShort = "Б",
    fatShort = "Ж",
    carbsShort = "У",
    detailsHeader = "Показатели",
    waterLabel = "Вода",
    fiberLabel = "Клетчатка",
    vegFruitLabel = "Овощи и фрукты",
    sugarLabel = "Сахар",
    saltLabel = "Соль",
    supplementsLabel = "Добавки",
    mealsHeader = "Приёмы пищи",
    noMealsToday = "Сегодня пока пусто",
    notSyncedYet = "Нет данных за сегодня",
    emptyTodayHint = "Откройте Nutrius на телефоне или нажмите Обновить",
    refreshButton = "Обновить",
    updatedJustNow = "Обновлено только что",
    updatedMinTemplate = "Обновлено %d мин назад",
    updatedHourTemplate = "Обновлено %d ч назад",
    deleteConfirm = "Удалить?",
    deletedSuccess = "Удалено",
    deleteContentDescription = "Удалить",
    mealEmpty = "Нет записей"
)

val WearCsStrings = WearStrings(
    language = WearLanguage.CS,
    searchPlaceholder = "Hledat potravinu…",
    searchContentDescription = "Hledat",
    favoritesHeader = "Oblíbené a časté",
    emptyFavorites = "Seznam je prázdný.\nOtevřete Nutrius v telefonu pro synchronizaci.",
    syncButton = "Synchronizovat",
    refreshList = "Obnovit seznam",
    searchingPrefix = "Hledání",
    resultsPrefix = "Výsledky",
    nothingFound = "Nic nenalezeno",
    mealPrefix = "Jídlo",
    tapToChange = "Klepněte pro změnu",
    addButton = "Přidat",
    addedSuccess = "Přidáno!",
    saveButton = "Uložit",
    savedSuccess = "Uloženo!",
    genericError = "Chyba",
    errorPrefix = "Chyba",
    sessionExpired = "Relace vypršela. Otevřete aplikaci v telefonu",
    connectionError = "Chyba připojení",
    noConnection = "Žádné připojení k telefonu ani síti",
    untitled = "Bez názvu",
    unitGram = "g",
    unitMl = "ml",
    unitLiter = "l",
    unitKcal = "kcal",
    unitPieces = "ks",
    mealSlots = listOf(
        MealSlot("1", "Snídaně"),
        MealSlot("2", "Dopolední svačina"),
        MealSlot("3", "Oběd"),
        MealSlot("4", "Odpolední svačina"),
        MealSlot("5", "Večeře"),
        MealSlot("6", "Druhá večeře")
    ),
    todayTitle = "Dnes",
    remainingLabel = "zbývá",
    overGoalLabel = "nad cíl",
    eatenLabel = "snědeno",
    proteinShort = "B",
    fatShort = "T",
    carbsShort = "S",
    detailsHeader = "Přehled",
    waterLabel = "Voda",
    fiberLabel = "Vláknina",
    vegFruitLabel = "Zelenina a ovoce",
    sugarLabel = "Cukr",
    saltLabel = "Sůl",
    supplementsLabel = "Doplňky",
    mealsHeader = "Jídla",
    noMealsToday = "Dnes zatím prázdno",
    notSyncedYet = "Žádná dnešní data",
    emptyTodayHint = "Otevřete Nutrius v telefonu nebo klepněte na Obnovit",
    refreshButton = "Obnovit",
    updatedJustNow = "Aktualizováno právě teď",
    updatedMinTemplate = "Před %d min",
    updatedHourTemplate = "Před %d h",
    deleteConfirm = "Smazat?",
    deletedSuccess = "Smazáno",
    deleteContentDescription = "Smazat",
    mealEmpty = "Žádné záznamy"
)

val WearEnStrings = WearStrings(
    language = WearLanguage.EN,
    searchPlaceholder = "Search food…",
    searchContentDescription = "Search",
    favoritesHeader = "Favorites & frequent",
    emptyFavorites = "List is empty.\nOpen Nutrius on your phone to sync.",
    syncButton = "Sync",
    refreshList = "Refresh list",
    searchingPrefix = "Searching",
    resultsPrefix = "Results",
    nothingFound = "Nothing found",
    mealPrefix = "Meal",
    tapToChange = "Tap to change",
    addButton = "Add",
    addedSuccess = "Added!",
    saveButton = "Save",
    savedSuccess = "Saved!",
    genericError = "Error",
    errorPrefix = "Error",
    sessionExpired = "Session expired. Open the app on your phone",
    connectionError = "Connection error",
    noConnection = "No phone or network connection",
    untitled = "Untitled",
    unitGram = "g",
    unitMl = "ml",
    unitLiter = "L",
    unitKcal = "kcal",
    unitPieces = "pcs",
    mealSlots = listOf(
        MealSlot("1", "Breakfast"),
        MealSlot("2", "Morning snack"),
        MealSlot("3", "Lunch"),
        MealSlot("4", "Afternoon snack"),
        MealSlot("5", "Dinner"),
        MealSlot("6", "Second dinner")
    ),
    todayTitle = "Today",
    remainingLabel = "left",
    overGoalLabel = "over goal",
    eatenLabel = "eaten",
    proteinShort = "P",
    fatShort = "F",
    carbsShort = "C",
    detailsHeader = "Details",
    waterLabel = "Water",
    fiberLabel = "Fiber",
    vegFruitLabel = "Veg & Fruit",
    sugarLabel = "Sugar",
    saltLabel = "Salt",
    supplementsLabel = "Supplements",
    mealsHeader = "Meals",
    noMealsToday = "Nothing logged today",
    notSyncedYet = "No data for today",
    emptyTodayHint = "Open Nutrius on your phone or tap Refresh",
    refreshButton = "Refresh",
    updatedJustNow = "Updated just now",
    updatedMinTemplate = "Updated %dm ago",
    updatedHourTemplate = "Updated %dh ago",
    deleteConfirm = "Delete?",
    deletedSuccess = "Deleted",
    deleteContentDescription = "Delete",
    mealEmpty = "No items"
)

fun getWearStrings(language: WearLanguage): WearStrings = when (language) {
    WearLanguage.RU -> WearRuStrings
    WearLanguage.CS -> WearCsStrings
    WearLanguage.EN -> WearEnStrings
}

val LocalWearStrings = compositionLocalOf { WearEnStrings }
