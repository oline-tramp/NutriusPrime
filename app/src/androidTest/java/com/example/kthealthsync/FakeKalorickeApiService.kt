package com.example.kthealthsync

import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stateful in-memory fake of KalorickeApiService for deterministic, zero-risk E2E testing
 * on the Android emulator without touching any real Kaloricke Tabulky account.
 */
class FakeKalorickeApiService(
    private val today: LocalDate
) : KalorickeApiService {

    private val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val nextEntryId = AtomicInteger(5000)
    private val lock = Any()

    // date ("dd.MM.yyyy") -> list of (mealId, Foodstuff)
    private val diaryByDate = LinkedHashMap<String, MutableList<Pair<String, Foodstuff>>>()

    val fetchedDates = CopyOnWriteArrayList<String>()
    val deletedIdBatches = CopyOnWriteArrayList<Set<String>>()
    val addedFoodRequests = CopyOnWriteArrayList<AddFoodRequest>()
    val movedRequests = CopyOnWriteArrayList<Triple<String, String, String>>()
    val editedUnits = CopyOnWriteArrayList<EditDiaryFoodstuffUnitRequest>()

    @Volatile
    var networkDelayMs: Long = 0L

    private val catalog = listOf(
        AutocompleteResponseItem(
            id = "guid_tvaroh",
            title = "Творог 5% классический",
            url = "tvaroh-5",
            unit = "100 г",
            isLiquid = false,
            value = "121",
            favorite = true,
            hasImage = false,
            clazz = "foodstuff"
        ),
        AutocompleteResponseItem(
            id = "guid_banana",
            title = "Банан спелый",
            url = "banan",
            unit = "100 г",
            isLiquid = false,
            value = "89",
            favorite = false,
            hasImage = false,
            clazz = "foodstuff"
        ),
        AutocompleteResponseItem(
            id = "guid_water",
            title = "Вода чистая",
            url = "voda-cista",
            unit = "250 мл",
            isLiquid = true,
            value = "0",
            favorite = true,
            hasImage = false,
            clazz = "foodstuff"
        )
    )

    init {
        seedDefaultTwoDays()
    }

    fun seedDefaultTwoDays() {
        synchronized(lock) {
            diaryByDate.clear()
            fetchedDates.clear()
            deletedIdBatches.clear()
            addedFoodRequests.clear()
            movedRequests.clear()
            editedUnits.clear()

            val yesterdayStr = today.minusDays(1).format(fmt)
            val todayStr = today.format(fmt)

            // Yesterday: slot #0 in Breakfast is Vitamin D3 (reproduces user's exact bug scenario!)
            diaryByDate[yesterdayStr] = mutableListOf(
                "1" to Foodstuff(
                    id = "yest_d3",
                    guid = "guid_d3",
                    guidType = "guid_d3",
                    title = "Витамин D3 2000 IU",
                    name = "Витамин D3 2000 IU",
                    energy = "0",
                    protein = "0",
                    carbohydrate = "0",
                    fat = "0",
                    unit = "1 шт",
                    url = "vitamin-d3"
                ),
                "1" to Foodstuff(
                    id = "yest_oats",
                    guid = "guid_oats",
                    guidType = "guid_oats",
                    title = "Овсяная каша с ягодами",
                    name = "Овсяная каша с ягодами",
                    energy = "340",
                    protein = "12",
                    carbohydrate = "56",
                    fat = "7",
                    fiber = "6",
                    sugar = "9",
                    salt = "0.4",
                    unit = "250 г",
                    url = "ovsena-kase"
                ),
                "3" to Foodstuff(
                    id = "yest_chicken",
                    guid = "guid_chicken",
                    guidType = "guid_chicken",
                    title = "Куриная грудка гриль",
                    name = "Куриная грудка гриль",
                    energy = "420",
                    protein = "54",
                    carbohydrate = "4",
                    fat = "18",
                    salt = "1.2",
                    unit = "220 г",
                    url = "kureci-prsa"
                )
            )

            // Today: slot #0 in Breakfast is Tangerine ("Мандаринка")
            diaryByDate[todayStr] = mutableListOf(
                "1" to Foodstuff(
                    id = "today_tangerine",
                    guid = "guid_tangerine",
                    guidType = "guid_tangerine",
                    title = "Мандаринка",
                    name = "Мандаринка",
                    energy = "53",
                    protein = "0.8",
                    carbohydrate = "13.3",
                    fat = "0.3",
                    fiber = "1.8",
                    sugar = "10.6",
                    unit = "100 г",
                    url = "mandarinka"
                ),
                "1" to Foodstuff(
                    id = "today_coffee",
                    guid = "guid_coffee",
                    guidType = "guid_coffee",
                    title = "Кофе с молоком",
                    name = "Кофе с молоком",
                    energy = "85",
                    protein = "4.2",
                    carbohydrate = "6.1",
                    fat = "4.5",
                    water = "220",
                    unit = "250 мл",
                    url = "kava-s-mlekem"
                ),
                "3" to Foodstuff(
                    id = "today_salmon",
                    guid = "guid_salmon",
                    guidType = "guid_salmon",
                    title = "Лосось с рисом басмати",
                    name = "Лосось с рисом басмати",
                    energy = "610",
                    protein = "42",
                    carbohydrate = "58",
                    fat = "22",
                    fiber = "2.5",
                    salt = "1.1",
                    unit = "320 г",
                    url = "losos-s-ryzi"
                ),
                "3" to Foodstuff(
                    id = "today_salad",
                    guid = "guid_salad",
                    guidType = "guid_salad",
                    title = "Салат огурцы и томаты",
                    name = "Салат огурцы и томаты",
                    energy = "110",
                    protein = "2.5",
                    carbohydrate = "10",
                    fat = "6.5",
                    fiber = "3.4",
                    sugar = "5.0",
                    unit = "200 г",
                    url = "salat"
                )
            )
        }
    }

    fun getEntryIdsForDate(date: LocalDate): List<String> = synchronized(lock) {
        diaryByDate[date.format(fmt)].orEmpty().mapNotNull { it.second.id }
    }

    fun allDeletedIds(): Set<String> = deletedIdBatches.flatten().toSet()

    private fun mealTitle(id: String): String = when (id) {
        "1" -> "Snídaně"
        "2" -> "Dopolední svačina"
        "3" -> "Oběd"
        "4" -> "Odpolední svačina"
        "5" -> "Večeře"
        "6" -> "Druhá večeře"
        else -> "Jídlo"
    }

    override suspend fun getDiary(
        date: String,
        cookie: String,
        userAgent: String,
        accept: String,
        acceptLanguage: String?,
        acceptEncoding: String
    ): DiaryResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        fetchedDates.add(date)
        val entries = synchronized(lock) { diaryByDate[date].orEmpty().toList() }
        val grouped = entries.groupBy({ it.first }, { it.second })
        val times = listOf("1", "2", "3", "4", "5", "6").map { id ->
            MealTime(
                id = id,
                title = mealTitle(id),
                name = mealTitle(id),
                foodstuff = grouped[id].orEmpty()
            )
        }
        return DiaryResponse(DiaryData(times = times))
    }

    override suspend fun login(
        request: LoginRequest,
        userAgent: String,
        accept: String
    ): Response<LoginResponse> = Response.success(LoginResponse(0, "OK"))

    override suspend fun getMealList(
        cookie: String,
        userAgent: String,
        accept: String,
        page: Int,
        limit: Int
    ): MealListResponse = MealListResponse(data = emptyList(), count = 0)

    override suspend fun getRecipeDetail(
        guid: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): RecipeDetailResponse = RecipeDetailResponse(null)

    override suspend fun getFrequentFoodstuff(
        page: Int,
        limit: Int,
        cookie: String,
        userAgent: String,
        accept: String
    ): Response<List<AutocompleteResponseItem>> = Response.success(if (page == 0) catalog else emptyList())

    override suspend fun getFavoriteFoodstuff(
        page: Int,
        limit: Int,
        cookie: String,
        userAgent: String,
        accept: String
    ): Response<List<AutocompleteResponseItem>> =
        Response.success(if (page == 0) catalog.filter { it.favorite == true } else emptyList())

    override suspend fun getMyMeals(
        page: Int,
        limit: Int,
        cookie: String,
        userAgent: String,
        accept: String
    ): List<AutocompleteResponseItem> = emptyList()

    override suspend fun getPersonalMealForm(
        guid: String,
        cookie: String
    ): PersonalMealFormResponse = PersonalMealFormResponse(0, null, JsonObject())

    override suspend fun addPersonalMeal(
        request: JsonObject,
        cookie: String
    ): AddFoodResponse = AddFoodResponse(0, "OK")

    override suspend fun getFoodForm(
        guid: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): FoodFormResponse {
        val matched = catalog.firstOrNull { it.id == guid }
        val title = matched?.title ?: when (guid) {
            "guid_coffee" -> "Кофе с молоком"
            "guid_salmon" -> "Лосось с рисом басмати"
            "guid_tangerine" -> "Мандаринка"
            else -> "Продукт"
        }
        return FoodFormResponse(
            code = 0,
            message = null,
            data = FoodFormData(
                guid = guid,
                title = title,
                url = matched?.url ?: "food-$guid",
                unitGuid = "0000000000000001",
                multiplier = 100.0,
                unitOptions = listOf(
                    FoodFormUnitOption(id = "0000000000000001", title = "1 g", multiplier = 1.0),
                    FoodFormUnitOption(id = "unit_100g", title = "100 g", multiplier = 100.0),
                    FoodFormUnitOption(id = "unit_portion", title = "1 порция (150 g)", multiplier = 150.0)
                ),
                favorite = matched?.favorite ?: false
            )
        )
    }

    override suspend fun searchFood(
        query: String,
        page: Int,
        cookie: String,
        userAgent: String,
        accept: String,
        language: String?
    ): Response<List<AutocompleteResponseItem>> {
        if (page > 0) return Response.success(emptyList())
        val matches = catalog.filter {
            it.title?.contains(query, ignoreCase = true) == true
        }
        return Response.success(matches)
    }

    override suspend fun addFoodstuff(
        request: AddFoodRequest,
        cookie: String,
        userAgent: String,
        accept: String
    ): AddFoodResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        addedFoodRequests.add(request)
        val newId = "srv_${nextEntryId.incrementAndGet()}"
        val grams = request.multiplier.replace(",", ".").toDoubleOrNull() ?: 100.0
        val baseKcalPer100 = when (request.guid) {
            "guid_tvaroh" -> 121.0
            "guid_banana" -> 89.0
            "guid_salmon" -> 190.0
            "guid_coffee" -> 34.0
            else -> 120.0
        }
        val kcal = (baseKcalPer100 * grams / 100.0).toInt().toString()
        val food = Foodstuff(
            id = newId,
            guid = request.guid,
            guidType = request.guid,
            title = request.title,
            name = request.title,
            energy = kcal,
            protein = String.format(java.util.Locale.US, "%.1f", grams * 0.16),
            carbohydrate = String.format(java.util.Locale.US, "%.1f", grams * 0.04),
            fat = String.format(java.util.Locale.US, "%.1f", grams * 0.05),
            unit = "${grams.toInt()} г",
            url = request.url
        )
        synchronized(lock) {
            val list = diaryByDate.getOrPut(request.date) { mutableListOf() }
            list.add(request.diaryTimeGuid to food)
        }
        return AddFoodResponse(0, "OK")
    }

    override suspend fun addCustomFood(
        request: AddCustomFoodRequest,
        cookie: String,
        userAgent: String,
        accept: String
    ): AddFoodResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        val newId = "srv_custom_${nextEntryId.incrementAndGet()}"
        val food = Foodstuff(
            id = newId,
            guid = "0",
            title = request.title,
            name = request.title,
            energy = request.energy,
            protein = request.protein,
            carbohydrate = request.carbohydrate,
            fat = request.fat,
            fiber = request.fiber,
            sugar = request.sugar,
            salt = request.salt,
            water = request.water,
            unit = "1 порция"
        )
        synchronized(lock) {
            val list = diaryByDate.getOrPut(request.date) { mutableListOf() }
            list.add(request.diaryTimeGuid to food)
        }
        return AddFoodResponse(0, "OK")
    }

    override suspend fun getFoodHtml(
        url: String,
        cookie: String,
        userAgent: String
    ): ResponseBody = "<html><body></body></html>".toResponseBody("text/html".toMediaType())

    override suspend fun getUserProfileForm(
        cookie: String,
        userAgent: String,
        accept: String,
        acceptEncoding: String
    ): UserProfileFormResponse = UserProfileFormResponse(
        code = 0,
        message = null,
        data = UserProfileFormData(
            ownTargetEnergy = 2200.0,
            computedTargetEnergy = "2200",
            drinkRegime = 2.5,
            ownNutrients = listOf(
                OwnNutrientItem("PROTEIN", "Bílkoviny", 150.0, "150", true),
                OwnNutrientItem("CARBOHYDRATE", "Sacharidy", 230.0, "230", true),
                OwnNutrientItem("FAT", "Tuky", 70.0, "70", true),
                OwnNutrientItem("FIBER", "Vláknina", 30.0, "30", true),
                OwnNutrientItem("SUGAR", "Cukry", 50.0, "50", true),
                OwnNutrientItem("SALT", "Sůl", 5.0, "5", true)
            )
        )
    )

    override suspend fun deleteFoodstuffDiary(
        ids: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): DiaryActionResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        val idSet = ids.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        deletedIdBatches.add(idSet)
        synchronized(lock) {
            diaryByDate.values.forEach { list ->
                list.removeAll { (_, food) -> food.id in idSet }
            }
        }
        return DiaryActionResponse(0, "OK")
    }

    override suspend fun moveFoodstuffDiary(
        id: String,
        timeId: String,
        date: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): DiaryActionResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        movedRequests.add(Triple(id, timeId, date))
        synchronized(lock) {
            var movedFood: Foodstuff? = null
            var sourceDateKey: String? = null
            diaryByDate.entries.forEach { (dateKey, list) ->
                val idx = list.indexOfFirst { it.second.id == id }
                if (idx >= 0) {
                    movedFood = list.removeAt(idx).second
                    sourceDateKey = dateKey
                }
            }
            movedFood?.let { food ->
                val targetKey = if (date.isBlank() || date == "0") {
                    sourceDateKey ?: today.format(fmt)
                } else {
                    date
                }
                val dest = diaryByDate.getOrPut(targetKey) { mutableListOf() }
                dest.add(timeId to food)
            }
        }
        return DiaryActionResponse(0, "OK")
    }

    override suspend fun editFoodstuffUnit(
        request: EditDiaryFoodstuffUnitRequest,
        cookie: String,
        userAgent: String,
        accept: String
    ): DiaryActionResponse {
        if (networkDelayMs > 0) delay(networkDelayMs)
        editedUnits.add(request)
        synchronized(lock) {
            diaryByDate.values.forEach { list ->
                for (i in list.indices) {
                    val (mealId, food) = list[i]
                    if (food.id == request.diaryGuid) {
                        val grams = request.multiplier.toInt()
                        list[i] = mealId to food.copy(unit = "$grams г")
                    }
                }
            }
        }
        return DiaryActionResponse(0, "OK")
    }

    override suspend fun addFavoriteFoodstuff(
        guid: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): Response<ResponseBody> = Response.success("{}".toResponseBody("application/json".toMediaType()))

    override suspend fun removeFavoriteFoodstuff(
        guid: String,
        cookie: String,
        userAgent: String,
        accept: String
    ): Response<ResponseBody> = Response.success("{}".toResponseBody("application/json".toMediaType()))
}
