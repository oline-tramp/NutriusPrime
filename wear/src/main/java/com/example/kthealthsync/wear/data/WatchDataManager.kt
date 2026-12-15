package com.example.kthealthsync.wear.data

import android.content.Context
import android.util.Log
import com.example.kthealthsync.wear.presentation.WearLanguage
import com.example.kthealthsync.wear.presentation.getWearStrings
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataItemBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val TAG = "WatchDataManager"
private const val PREFS_NAME = "nutrius_wear_prefs"
private const val PREF_COOKIE = "cookie"
private const val PREF_EMAIL = "email"
private const val PREF_PASSWORD_HASH = "password_hash"
private const val PREF_FAVORITES = "favorites_json"
private const val PREF_TODAY_SNAPSHOT = "today_snapshot_json"
private const val PREF_LANGUAGE = "language"

const val KT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Pixel 7 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
const val KT_ACCEPT = "application/json, text/plain, */*"

data class DirectUnitOption(
    val id: String = "0000000000000001",
    val title: String = "1 g",
    val multiplier: Double = 1.0
)

data class DirectAddFoodRequest(
    val guid: String,
    val title: String,
    val url: String,
    val date: String,
    val multiplier: String,
    val diaryTimeGuid: String,
    val unitGuid: String = "0000000000000001",
    val unitOptions: List<DirectUnitOption> = listOf(DirectUnitOption())
)

data class DirectLoginRequest(val email: String, val password: String)
data class DirectLoginResponse(val code: Int?, val message: String?)

data class DirectSearchItem(
    val id: String?,
    val title: String?,
    val value: String?,
    val unit: String?,
    val url: String?
)

data class DirectAddResponse(
    val code: Int?,
    val message: String?
)

data class DirectFoodFormUnitOption(
    val id: String?,
    val title: String?,
    val multiplier: Double?
)

data class DirectFoodFormData(
    val title: String?,
    val url: String?,
    val unitGuid: String?,
    val multiplier: Double?,
    val unitOptions: List<DirectFoodFormUnitOption>?
)

data class DirectFoodFormResponse(
    val code: Int?,
    val message: String?,
    val data: DirectFoodFormData?
)

data class DirectEditFoodUnitRequest(
    val diaryGuid: String,
    val multiplier: Double,
    val unitGuid: String
)

interface DirectKtApi {
    @GET("user/diary/{date}/get?format=json")
    suspend fun getDiary(
        @retrofit2.http.Path("date") date: String,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT,
        @Header("Accept-Encoding") acceptEncoding: String = "identity"
    ): DirectDiaryResponse

    @GET("user/diary/foodstuff/delete/{ids}?format=json")
    suspend fun deleteFoodstuffDiary(
        @retrofit2.http.Path("ids") ids: String,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): DirectDiaryActionResponse

    @POST("user/diary/foodstuff/unit/edit?format=json")
    suspend fun editFoodstuffUnit(
        @Body request: DirectEditFoodUnitRequest,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): DirectDiaryActionResponse

    @GET("user/diary/{id}/{timeId}/{date}/dragndrop?format=json")
    suspend fun moveFoodstuffDiary(
        @retrofit2.http.Path("id") id: String,
        @retrofit2.http.Path("timeId") timeId: String,
        @retrofit2.http.Path("date") date: String,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): DirectDiaryActionResponse

    @GET("autocomplete/foodstuff-activity-meal?format=json")
    suspend fun searchFood(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): Response<List<DirectSearchItem>>

    @GET("user/foodstuff/add/form/{guid}?format=json")
    suspend fun getFoodForm(
        @retrofit2.http.Path("guid") guid: String,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): DirectFoodFormResponse

    @POST("user/foodstuff/add?format=json")
    suspend fun addFoodstuff(
        @Body request: DirectAddFoodRequest,
        @Header("Cookie") cookie: String,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): DirectAddResponse

    @POST("login/create?format=json")
    suspend fun login(
        @Body request: DirectLoginRequest,
        @Header("User-Agent") userAgent: String = KT_USER_AGENT,
        @Header("Accept") accept: String = KT_ACCEPT
    ): Response<DirectLoginResponse>
}

class WatchDataManager(
    private val context: Context,
    private val cipher: WatchCredentialCipher = WatchCredentialCipher()
) :
    DataClient.OnDataChangedListener,
    MessageClient.OnMessageReceivedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val messageClient by lazy { Wearable.getMessageClient(context) }
    private val nodeClient by lazy { Wearable.getNodeClient(context) }

    private fun readSecret(key: String): String {
        val raw = prefs.getString(key, "") ?: ""
        return if (raw.isEmpty()) "" else cipher.decrypt(raw)
    }

    private fun encryptSecret(value: String): String =
        if (value.isEmpty()) "" else runCatching { cipher.encrypt(value) }.getOrDefault(value)

    private val _cookie = MutableStateFlow(readSecret(PREF_COOKIE))
    val cookie: StateFlow<String> = _cookie.asStateFlow()

    private val _favoriteFoods = MutableStateFlow<List<WearFoodItem>>(loadSavedFavorites())
    val favoriteFoods: StateFlow<List<WearFoodItem>> = _favoriteFoods.asStateFlow()

    private val _todaySnapshot = MutableStateFlow<WearTodaySnapshot?>(loadSavedTodaySnapshot())
    val todaySnapshot: StateFlow<WearTodaySnapshot?> = _todaySnapshot.asStateFlow()

    private val _isRefreshingToday = MutableStateFlow(false)
    val isRefreshingToday: StateFlow<Boolean> = _isRefreshingToday.asStateFlow()

    private val _language = MutableStateFlow(loadSavedLanguage())
    val language: StateFlow<WearLanguage> = _language.asStateFlow()

    private val _isPhoneConnected = MutableStateFlow(false)
    val isPhoneConnected: StateFlow<Boolean> = _isPhoneConnected.asStateFlow()

    private var pendingAddResult: CompletableDeferred<WearAddFoodResult>? = null
    private var pendingEditResult: CompletableDeferred<WearEditFoodResult>? = null
    private var pendingDeleteResult: CompletableDeferred<WearDeleteFoodResult>? = null
    private var pendingSearchResult: CompletableDeferred<List<WearFoodItem>>? = null
    @Volatile
    private var pendingTodayRefresh: CompletableDeferred<WearTodaySnapshot>? = null
    @Volatile
    private var pendingTodayMinTimestamp: Long = 0L

    // Exact OkHttpClient template as main app RetrofitClient
    private val directApi: DirectKtApi by lazy {
        val client = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl("https://www.kaloricketabulky.cz/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DirectKtApi::class.java)
    }

    init {
        migratePlaintextSecretsIfNeeded()
        dataClient.addListener(this)
        messageClient.addListener(this)
        loadCachedDataItems()
        checkConnectedNodes()
    }

    private fun loadSavedLanguage(): WearLanguage {
        WearLanguage.fromCode(prefs.getString(PREF_LANGUAGE, null))?.let { return it }
        return WearLanguage.resolveFallback(_cookie.value)
    }

    private fun applyLanguageCode(code: String?, editor: android.content.SharedPreferences.Editor? = null) {
        val parsed = WearLanguage.fromCode(code) ?: return
        val changed = _language.value != parsed
        _language.value = parsed
        if (editor != null) {
            editor.putString(PREF_LANGUAGE, parsed.code)
        } else {
            prefs.edit().putString(PREF_LANGUAGE, parsed.code).apply()
        }
        if (changed) {
            WatchTilePrefs.requestTodayTileUpdate(context)
        }
    }

    fun reloadFromPrefs() {
        val savedSnapshot = loadSavedTodaySnapshot()
        if (savedSnapshot != null &&
            (_todaySnapshot.value == null || savedSnapshot.updatedAt > (_todaySnapshot.value?.updatedAt ?: 0L))
        ) {
            _todaySnapshot.value = savedSnapshot
        }
        val savedLanguage = loadSavedLanguage()
        if (_language.value != savedLanguage) {
            _language.value = savedLanguage
        }
    }

    private fun migratePlaintextSecretsIfNeeded() {
        val editor = prefs.edit()
        var changed = false
        for (key in listOf(PREF_COOKIE, PREF_EMAIL, PREF_PASSWORD_HASH)) {
            val raw = prefs.getString(key, null)
            if (!raw.isNullOrEmpty() && !raw.startsWith(WatchCredentialCipher.PREFIX)) {
                editor.putString(key, encryptSecret(raw))
                changed = true
            }
        }
        if (changed) editor.apply()
    }

    fun onDestroy() {
        dataClient.removeListener(this)
        messageClient.removeListener(this)
        scope.cancel()
    }

    private fun loadSavedFavorites(): List<WearFoodItem> {
        val json = prefs.getString(PREF_FAVORITES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<WearFoodItem>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadSavedTodaySnapshot(): WearTodaySnapshot? {
        val json = prefs.getString(PREF_TODAY_SNAPSHOT, null) ?: return null
        return try {
            gson.fromJson(json, WearTodaySnapshot::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveTodaySnapshot(snapshot: WearTodaySnapshot) {
        _todaySnapshot.value = snapshot
        prefs.edit().putString(PREF_TODAY_SNAPSHOT, gson.toJson(snapshot)).apply()
        WatchTilePrefs.requestTodayTileUpdate(context)
        if (snapshot.updatedAt >= pendingTodayMinTimestamp) {
            pendingTodayRefresh?.complete(snapshot)
        }
    }

    private fun loadCachedDataItems() {
        scope.launch {
            var buffer: DataItemBuffer? = null
            try {
                buffer = dataClient.dataItems.await()
                var latestLangCode: String? = null
                var latestLangTs = Long.MIN_VALUE
                for (item in buffer) {
                    val path = item.uri.path
                    when (path) {
                        WearSyncConstants.PATH_SYNC_DATA -> {
                            val dataMap = DataMapItem.fromDataItem(item).dataMap
                            val langCode = dataMap.getString(WearSyncConstants.KEY_LANGUAGE)
                            val ts = dataMap.getLong(WearSyncConstants.KEY_TIMESTAMP, 0L)
                            if (!langCode.isNullOrBlank() && ts >= latestLangTs) {
                                latestLangCode = langCode
                                latestLangTs = ts
                            }
                            applySyncDataItem(item, applyLanguage = false)
                        }
                        WearSyncConstants.PATH_SYNC_LANGUAGE -> {
                            val dataMap = DataMapItem.fromDataItem(item).dataMap
                            val langCode = dataMap.getString(WearSyncConstants.KEY_LANGUAGE)
                            val ts = dataMap.getLong(WearSyncConstants.KEY_TIMESTAMP, 0L)
                            if (!langCode.isNullOrBlank() && ts >= latestLangTs) {
                                latestLangCode = langCode
                                latestLangTs = ts
                            }
                        }
                        WearSyncConstants.PATH_TODAY_SUMMARY -> {
                            applyTodayDataItem(item)
                        }
                    }
                }
                if (!latestLangCode.isNullOrBlank()) {
                    applyLanguageCode(latestLangCode)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load cached data items: ${e.message}")
            } finally {
                buffer?.release()
            }
        }
    }

    fun checkConnectedNodes() {
        scope.launch {
            try {
                val nodes = nodeClient.connectedNodes.await()
                _isPhoneConnected.value = nodes.isNotEmpty()
                if (nodes.isNotEmpty()) {
                    requestSyncFromPhone()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to query connected nodes: ${e.message}")
            }
        }
    }

    fun requestSyncFromPhone() {
        scope.launch {
            try {
                val nodes = nodeClient.connectedNodes.await()
                for (node in nodes) {
                    messageClient.sendMessage(node.id, WearSyncConstants.PATH_REQUEST_SYNC, ByteArray(0)).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Request sync failed: ${e.message}")
            }
        }
    }

    fun refreshTodayIfStale(maxAgeMs: Long = 2 * 60 * 1000L) {
        val current = _todaySnapshot.value
        val today = WatchMealTimeUtils.getTodayDateString()
        val isStale = current == null ||
            !current.isForDate(today) ||
            (System.currentTimeMillis() - current.updatedAt) > maxAgeMs
        if (isStale) {
            scope.launch { refreshToday() }
        }
    }

    suspend fun refreshToday(): Boolean {
        if (_isRefreshingToday.value) return false
        _isRefreshingToday.value = true
        try {
            val today = WatchMealTimeUtils.getTodayDateString()
            val previousUpdatedAt = _todaySnapshot.value?.updatedAt ?: 0L
            // 1. Try via phone first
            val phoneDelivered = try {
                val nodes = nodeClient.connectedNodes.await()
                _isPhoneConnected.value = nodes.isNotEmpty()
                if (nodes.isNotEmpty()) {
                    val deferred = CompletableDeferred<WearTodaySnapshot>()
                    pendingTodayMinTimestamp = previousUpdatedAt + 1L
                    pendingTodayRefresh = deferred
                    for (node in nodes) {
                        messageClient.sendMessage(node.id, WearSyncConstants.PATH_REQUEST_SYNC, ByteArray(0)).await()
                    }
                    val updated = withTimeoutOrNull(4500) { deferred.await() }
                    pendingTodayRefresh = null
                    updated != null && updated.isForDate(today)
                } else {
                    false
                }
            } catch (e: Exception) {
                pendingTodayRefresh = null
                Log.w(TAG, "Phone today refresh failed: ${e.message}")
                false
            }
            if (phoneDelivered) return true

            // 2. Direct API fallback
            return refreshTodayDirectOnly()
        } finally {
            _isRefreshingToday.value = false
        }
    }

    private suspend fun refreshTodayDirectOnly(): Boolean {
        var currentCookie = _cookie.value
        if (currentCookie.isBlank()) {
            currentCookie = attemptAutoLogin().orEmpty()
        }
        if (currentCookie.isBlank()) return false

        val today = WatchMealTimeUtils.getTodayDateString()
        val strings = getWearStrings(_language.value)

        for (attempt in 1..2) {
            try {
                val diary = directApi.getDiary(date = today, cookie = currentCookie)
                if (diary.data?.times == null) {
                    if (attempt == 1) {
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                    }
                    return false
                }
                val snapshot = WatchDiaryParser.fromDirectDiary(
                    date = today,
                    diary = diary,
                    previousSnapshot = _todaySnapshot.value,
                    untitled = strings.untitled
                )
                saveTodaySnapshot(snapshot)
                return true
            } catch (e: Exception) {
                val code = (e as? HttpException)?.code()
                if ((code == 302 || code == 401) && attempt == 1) {
                    val newCookie = attemptAutoLogin()
                    if (newCookie != null) {
                        currentCookie = newCookie
                        continue
                    }
                }
                Log.w(TAG, "Direct getDiary failed (HTTP $code): ${e.message}")
                return false
            }
        }
        return false
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            val path = event.dataItem.uri.path
            when (path) {
                WearSyncConstants.PATH_SYNC_LANGUAGE -> {
                    if (event.type == DataEvent.TYPE_CHANGED) {
                        val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                        applyLanguageCode(dataMap.getString(WearSyncConstants.KEY_LANGUAGE))
                    }
                }
                WearSyncConstants.PATH_SYNC_DATA -> {
                    if (event.type == DataEvent.TYPE_DELETED) {
                        clearLocalAuth()
                        continue
                    }
                    if (event.type == DataEvent.TYPE_CHANGED) {
                        applySyncDataItem(event.dataItem, applyLanguage = true)
                    }
                }
                WearSyncConstants.PATH_TODAY_SUMMARY -> {
                    if (event.type == DataEvent.TYPE_DELETED) {
                        _todaySnapshot.value = null
                        prefs.edit().remove(PREF_TODAY_SNAPSHOT).apply()
                        continue
                    }
                    if (event.type == DataEvent.TYPE_CHANGED) {
                        applyTodayDataItem(event.dataItem)
                    }
                }
            }
        }
    }

    private fun applyTodayDataItem(item: DataItem) {
        val dataMap = DataMapItem.fromDataItem(item).dataMap
        if (dataMap.getBoolean(WearSyncConstants.KEY_LOGGED_OUT, false)) {
            _todaySnapshot.value = null
            prefs.edit().remove(PREF_TODAY_SNAPSHOT).apply()
            return
        }
        val json = dataMap.getString(WearSyncConstants.KEY_TODAY_JSON).orEmpty()
        if (json.isBlank()) return
        try {
            val parsed = gson.fromJson(json, WearTodaySnapshot::class.java) ?: return
            val existing = _todaySnapshot.value
            if (existing == null || parsed.updatedAt >= existing.updatedAt || parsed.date != existing.date) {
                saveTodaySnapshot(parsed)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing today snapshot JSON", e)
        }
    }

    private fun applySyncDataItem(item: DataItem, applyLanguage: Boolean) {
        val dataMap = DataMapItem.fromDataItem(item).dataMap
        if (dataMap.getBoolean(WearSyncConstants.KEY_LOGGED_OUT, false)) {
            clearLocalAuth()
            return
        }
        val newCookie = dataMap.getString(WearSyncConstants.KEY_COOKIE).orEmpty()
        val email = dataMap.getString(WearSyncConstants.KEY_EMAIL).orEmpty()
        val passHash = dataMap.getString(WearSyncConstants.KEY_PASSWORD_HASH).orEmpty()
        val favJson = dataMap.getString(WearSyncConstants.KEY_FAVORITES_JSON).orEmpty()
        val syncedLang = dataMap.getString(WearSyncConstants.KEY_LANGUAGE)

        val editor = prefs.edit()
        if (newCookie.isNotBlank()) {
            _cookie.value = newCookie
            editor.putString(PREF_COOKIE, encryptSecret(newCookie))
        }
        if (email.isNotBlank()) {
            editor.putString(PREF_EMAIL, encryptSecret(email))
        }
        if (passHash.isNotBlank()) {
            editor.putString(PREF_PASSWORD_HASH, encryptSecret(passHash))
        }
        if (applyLanguage && !syncedLang.isNullOrBlank()) {
            applyLanguageCode(syncedLang, editor)
        } else if (prefs.getString(PREF_LANGUAGE, null).isNullOrBlank() && newCookie.isNotBlank()) {
            _language.value = WearLanguage.resolveFallback(newCookie)
        }

        if (favJson.isNotBlank()) {
            try {
                val type = object : TypeToken<List<WearFoodItem>>() {}.type
                val list: List<WearFoodItem> = gson.fromJson(favJson, type) ?: emptyList()
                _favoriteFoods.value = list
                editor.putString(PREF_FAVORITES, favJson)
            } catch (e: Exception) {
                Log.e(TAG, "Error parsing favorites JSON", e)
            }
        }
        editor.apply()
    }

    private fun clearLocalAuth() {
        _cookie.value = ""
        _favoriteFoods.value = emptyList()
        _todaySnapshot.value = null
        prefs.edit()
            .remove(PREF_COOKIE)
            .remove(PREF_EMAIL)
            .remove(PREF_PASSWORD_HASH)
            .remove(PREF_FAVORITES)
            .remove(PREF_TODAY_SNAPSHOT)
            .apply()
        WatchTilePrefs.requestTodayTileUpdate(context)
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            WearSyncConstants.PATH_ADD_FOOD_RESULT -> {
                try {
                    val json = String(messageEvent.data, Charsets.UTF_8)
                    val result = gson.fromJson(json, WearAddFoodResult::class.java)
                    pendingAddResult?.complete(result)
                } catch (e: Exception) {
                    pendingAddResult?.complete(WearAddFoodResult(false, e.message))
                }
            }
            WearSyncConstants.PATH_EDIT_FOOD_RESULT -> {
                try {
                    val json = String(messageEvent.data, Charsets.UTF_8)
                    val result = gson.fromJson(json, WearEditFoodResult::class.java)
                    pendingEditResult?.complete(result)
                } catch (e: Exception) {
                    pendingEditResult?.complete(WearEditFoodResult(false, e.message))
                }
            }
            WearSyncConstants.PATH_DELETE_FOOD_RESULT -> {
                try {
                    val json = String(messageEvent.data, Charsets.UTF_8)
                    val result = gson.fromJson(json, WearDeleteFoodResult::class.java)
                    pendingDeleteResult?.complete(result)
                } catch (e: Exception) {
                    pendingDeleteResult?.complete(WearDeleteFoodResult(false, e.message))
                }
            }
            WearSyncConstants.PATH_SEARCH_RESULT -> {
                try {
                    val json = String(messageEvent.data, Charsets.UTF_8)
                    val type = object : TypeToken<List<WearFoodItem>>() {}.type
                    val items: List<WearFoodItem> = gson.fromJson(json, type) ?: emptyList()
                    pendingSearchResult?.complete(items)
                } catch (e: Exception) {
                    pendingSearchResult?.complete(emptyList())
                }
            }
        }
    }

    suspend fun attemptAutoLogin(): String? {
        val email = readSecret(PREF_EMAIL)
        val passHash = readSecret(PREF_PASSWORD_HASH)
        if (email.isBlank() || passHash.isBlank()) {
            Log.w(TAG, "Auto-login skipped: credentials missing on watch")
            return null
        }

        return try {
            Log.i(TAG, "Attempting watch auto-login...")
            val resp = directApi.login(DirectLoginRequest(email, passHash))
            if (resp.isSuccessful && resp.body()?.code == 0) {
                val jsessionCookie = resp.headers().values("Set-Cookie").firstOrNull { it.contains("JSESSIONID") }
                if (jsessionCookie != null) {
                    val newCookie = jsessionCookie.substringBefore(";")
                    _cookie.value = newCookie
                    prefs.edit().putString(PREF_COOKIE, encryptSecret(newCookie)).apply()
                    Log.i(TAG, "Watch auto-login successful, new cookie saved")
                    newCookie
                } else {
                    Log.w(TAG, "Auto-login response missing JSESSIONID cookie")
                    null
                }
            } else {
                Log.w(TAG, "Auto-login failed: HTTP ${resp.code()}, code=${resp.body()?.code}")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Auto-login exception: ${e.message}", e)
            null
        }
    }

    suspend fun searchFood(query: String): List<WearFoodItem> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val strings = getWearStrings(_language.value)

        // 1. Try via phone MessageClient first
        try {
            val nodes = nodeClient.connectedNodes.await()
            if (nodes.isNotEmpty()) {
                val deferred = CompletableDeferred<List<WearFoodItem>>()
                pendingSearchResult = deferred
                val phoneNode = nodes.first()
                messageClient.sendMessage(phoneNode.id, WearSyncConstants.PATH_SEARCH, trimmed.toByteArray(Charsets.UTF_8)).await()

                val result = withTimeoutOrNull(4000) { deferred.await() }
                if (result != null) return result
            }
        } catch (e: Exception) {
            Log.w(TAG, "Phone search failed or timed out: ${e.message}")
        }

        // 2. Direct API fallback using exact template
        var currentCookie = _cookie.value
        if (currentCookie.isNotBlank()) {
            for (attempt in 1..2) {
                try {
                    val response = directApi.searchFood(
                        query = trimmed,
                        page = 0,
                        cookie = currentCookie
                    )
                    if (!response.isSuccessful) {
                        throw HttpException(response)
                    }
                    if (hasExpiredSessionCookie(response.headers(), currentCookie) && attempt == 1) {
                        Log.w(TAG, "Direct search received anonymous Set-Cookie JSESSIONID, attempting auto-login...")
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                    }
                    val apiResults = response.body().orEmpty()
                    return apiResults.map {
                        WearFoodItem(
                            id = it.id ?: it.url.orEmpty(),
                            title = it.title ?: strings.untitled,
                            energy = it.value,
                            unit = it.unit,
                            url = it.url
                        )
                    }
                } catch (e: Exception) {
                    val code = (e as? HttpException)?.code()
                    if ((code == 302 || code == 401) && attempt == 1) {
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                    }
                    Log.e(TAG, "Direct search failed (HTTP $code): ${e.message}")
                    return emptyList()
                }
            }
        }

        return emptyList()
    }

    private fun hasExpiredSessionCookie(headers: okhttp3.Headers, sentCookie: String): Boolean {
        val newJsession = headers.values("Set-Cookie")
            .firstOrNull { it.contains("JSESSIONID=", ignoreCase = true) }
            ?.substringBefore(";")
            ?.trim()
            ?: return false
        val sentJsession = sentCookie.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("JSESSIONID=", ignoreCase = true) }
        return sentJsession == null || !newJsession.equals(sentJsession, ignoreCase = true)
    }

    suspend fun addFood(request: WearAddFoodRequest): WearAddFoodResult {
        val strings = getWearStrings(_language.value)

        // 1. Try via phone MessageClient
        try {
            val nodes = nodeClient.connectedNodes.await()
            if (nodes.isNotEmpty()) {
                val deferred = CompletableDeferred<WearAddFoodResult>()
                pendingAddResult = deferred
                val phoneNode = nodes.first()
                val json = gson.toJson(request).toByteArray(Charsets.UTF_8)
                messageClient.sendMessage(phoneNode.id, WearSyncConstants.PATH_ADD_FOOD, json).await()

                val result = withTimeoutOrNull(6000) { deferred.await() }
                if (result != null) return result
            }
        } catch (e: Exception) {
            Log.w(TAG, "Phone addFood failed or timed out: ${e.message}")
        }

        // 2. Direct API fallback matching main app AddFoodRequest template
        var currentCookie = _cookie.value
        if (currentCookie.isNotBlank()) {
            val resolvedUnitTitle = request.unitTitle.ifBlank { "1 g" }
            val directReq = DirectAddFoodRequest(
                guid = request.guid,
                title = request.title,
                url = request.url,
                date = request.date,
                multiplier = request.multiplier,
                diaryTimeGuid = request.diaryTimeGuid,
                unitGuid = request.unitGuid,
                unitOptions = listOf(DirectUnitOption(request.unitGuid, resolvedUnitTitle, 1.0))
            )

            for (attempt in 1..2) {
                try {
                    val resp = directApi.addFoodstuff(directReq, currentCookie)
                    val success = resp.code == 0 || resp.code == 200
                    if (success) {
                        scope.launch { refreshTodayDirectOnly() }
                    }
                    return WearAddFoodResult(success, resp.message ?: if (success) strings.addedSuccess else strings.errorCode(resp.code))
                } catch (e: Exception) {
                    val httpEx = e as? HttpException
                    val code = httpEx?.code()
                    if (httpEx != null && (code == 302 || code == 401)) {
                        val location = httpEx.response()?.headers()?.get("Location")
                        // If KT redirects anywhere other than login/prihlaseni, it might be an action redirect
                        if (location != null && !location.contains("login") && !location.contains("prihlaseni")) {
                            scope.launch { refreshTodayDirectOnly() }
                            return WearAddFoodResult(true, strings.addedSuccess)
                        }
                        if (attempt == 1) {
                            Log.w(TAG, "Direct addFood received HTTP 302/401, attempting auto-login...")
                            val newCookie = attemptAutoLogin()
                            if (newCookie != null) {
                                currentCookie = newCookie
                                continue
                            }
                        }
                        Log.e(TAG, "Direct addFood session expired (HTTP $code)")
                        return WearAddFoodResult(false, strings.sessionExpired)
                    }
                    Log.e(TAG, "Direct addFood failed (HTTP $code): ${e.message}")
                    return WearAddFoodResult(false, e.message ?: strings.connectionError)
                }
            }
        }

        return WearAddFoodResult(false, strings.noConnection)
    }

    suspend fun editFoodEntry(
        request: WearEditFoodRequest,
        optimisticGrams: Int,
        optimisticUnitText: String,
        targetMealTitle: String
    ): WearEditFoodResult {
        val strings = getWearStrings(_language.value)
        if (request.entryId.isBlank()) return WearEditFoodResult(false, strings.genericError)

        fun applyOptimisticUpdate() {
            _todaySnapshot.value?.withUpdatedEntry(
                entryId = request.entryId,
                targetMealId = request.targetMealSlotId,
                targetMealTitle = targetMealTitle,
                newGrams = optimisticGrams,
                newUnitText = optimisticUnitText
            )?.let { saveTodaySnapshot(it) }
        }

        // 1. Try via phone MessageClient first
        try {
            val nodes = nodeClient.connectedNodes.await()
            if (nodes.isNotEmpty()) {
                val deferred = CompletableDeferred<WearEditFoodResult>()
                pendingEditResult = deferred
                val phoneNode = nodes.first()
                val json = gson.toJson(request).toByteArray(Charsets.UTF_8)
                messageClient.sendMessage(phoneNode.id, WearSyncConstants.PATH_EDIT_FOOD, json).await()

                val result = withTimeoutOrNull(6000) { deferred.await() }
                if (result != null) {
                    if (result.success) {
                        applyOptimisticUpdate()
                    }
                    return result
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Phone editFood failed or timed out: ${e.message}")
        }

        // 2. Direct API fallback (editFoodstuffUnit + optional moveFoodstuffDiary)
        var currentCookie = _cookie.value
        if (currentCookie.isNotBlank()) {
            val multiplierNum = request.multiplier.replace(',', '.').toDoubleOrNull()
                ?: optimisticGrams.toDouble()
            for (attempt in 1..2) {
                try {
                    val editResp = directApi.editFoodstuffUnit(
                        DirectEditFoodUnitRequest(
                            diaryGuid = request.entryId,
                            multiplier = multiplierNum,
                            unitGuid = request.unitGuid.ifBlank { "0000000000000001" }
                        ),
                        currentCookie
                    )
                    val editOk = editResp.code == 0 || editResp.code == null || editResp.code == 200
                    if (!editOk) {
                        return WearEditFoodResult(false, editResp.message ?: strings.errorCode(editResp.code))
                    }

                    val needsMove = request.targetMealSlotId.isNotBlank() &&
                        request.targetMealSlotId != request.currentMealSlotId
                    if (needsMove) {
                        val moveResp = directApi.moveFoodstuffDiary(
                            id = request.entryId,
                            timeId = request.targetMealSlotId,
                            date = request.date,
                            cookie = currentCookie
                        )
                        val moveOk = moveResp.code == 0 || moveResp.code == null || moveResp.code == 200
                        if (!moveOk) {
                            return WearEditFoodResult(false, moveResp.message ?: strings.errorCode(moveResp.code))
                        }
                    }

                    applyOptimisticUpdate()
                    scope.launch { refreshTodayDirectOnly() }
                    return WearEditFoodResult(true, strings.savedSuccess)
                } catch (e: Exception) {
                    val code = (e as? HttpException)?.code()
                    if ((code == 302 || code == 401) && attempt == 1) {
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                        return WearEditFoodResult(false, strings.sessionExpired)
                    }
                    Log.e(TAG, "Direct editFood failed (HTTP $code): ${e.message}")
                    return WearEditFoodResult(false, e.message ?: strings.connectionError)
                }
            }
        }

        return WearEditFoodResult(false, strings.noConnection)
    }

    suspend fun deleteFoodEntry(
        entryId: String,
        date: String = WatchMealTimeUtils.getTodayDateString()
    ): WearDeleteFoodResult {
        val strings = getWearStrings(_language.value)
        if (entryId.isBlank()) return WearDeleteFoodResult(false, strings.genericError)

        // 1. Try via phone MessageClient first
        try {
            val nodes = nodeClient.connectedNodes.await()
            if (nodes.isNotEmpty()) {
                val deferred = CompletableDeferred<WearDeleteFoodResult>()
                pendingDeleteResult = deferred
                val phoneNode = nodes.first()
                val req = WearDeleteFoodRequest(entryId = entryId, date = date)
                val json = gson.toJson(req).toByteArray(Charsets.UTF_8)
                messageClient.sendMessage(phoneNode.id, WearSyncConstants.PATH_DELETE_FOOD, json).await()

                val result = withTimeoutOrNull(6000) { deferred.await() }
                if (result != null) {
                    if (result.success) {
                        _todaySnapshot.value?.withoutEntry(entryId)?.let { saveTodaySnapshot(it) }
                    }
                    return result
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Phone deleteFood failed or timed out: ${e.message}")
        }

        // 2. Direct API fallback
        var currentCookie = _cookie.value
        if (currentCookie.isNotBlank()) {
            for (attempt in 1..2) {
                try {
                    val resp = directApi.deleteFoodstuffDiary(entryId, currentCookie)
                    val success = resp.code == 0 || resp.code == null || resp.code == 200
                    if (success) {
                        _todaySnapshot.value?.withoutEntry(entryId)?.let { saveTodaySnapshot(it) }
                        scope.launch { refreshTodayDirectOnly() }
                    }
                    return WearDeleteFoodResult(
                        success = success,
                        message = resp.message ?: if (success) strings.deletedSuccess else strings.errorCode(resp.code)
                    )
                } catch (e: Exception) {
                    val code = (e as? HttpException)?.code()
                    if ((code == 302 || code == 401) && attempt == 1) {
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                        return WearDeleteFoodResult(false, strings.sessionExpired)
                    }
                    Log.e(TAG, "Direct deleteFood failed (HTTP $code): ${e.message}")
                    return WearDeleteFoodResult(false, e.message ?: strings.connectionError)
                }
            }
        }

        return WearDeleteFoodResult(false, strings.noConnection)
    }

    data class FoodFormDefaults(
        val defaultGrams: Int?,
        val baseUnitGuid: String?,
        val baseUnitTitle: String?
    )

    suspend fun getFoodFormDefaults(guid: String): FoodFormDefaults? {
        var currentCookie = _cookie.value
        if (currentCookie.isNotBlank()) {
            for (attempt in 1..2) {
                try {
                    val resp = directApi.getFoodForm(guid, currentCookie)
                    val opts = resp.data?.unitOptions ?: emptyList()
                    val baseUnit = opts.firstOrNull { it.multiplier == 1.0 && !it.id.isNullOrBlank() }
                    val realPortion = opts.firstOrNull {
                        val m = it.multiplier
                        m != null && m > 0 && m != 1.0 && m != 100.0 && m != 1000.0
                    }
                    val anyNonBase = opts.firstOrNull { it.multiplier != null && it.multiplier != 1.0 }
                    val defaultPortion = realPortion?.multiplier
                        ?: resp.data?.multiplier?.takeIf { it > 1.0 }
                        ?: anyNonBase?.multiplier
                        ?: resp.data?.multiplier
                    val grams = if (defaultPortion != null && defaultPortion > 0) {
                        defaultPortion.roundToInt()
                    } else null
                    return FoodFormDefaults(
                        defaultGrams = grams,
                        baseUnitGuid = baseUnit?.id,
                        baseUnitTitle = baseUnit?.title
                    )
                } catch (e: Exception) {
                    val code = (e as? HttpException)?.code()
                    if ((code == 302 || code == 401) && attempt == 1) {
                        val newCookie = attemptAutoLogin()
                        if (newCookie != null) {
                            currentCookie = newCookie
                            continue
                        }
                    }
                    Log.w(TAG, "getFoodFormDefaults failed: ${e.message}")
                    return null
                }
            }
        }
        return null
    }

    suspend fun getFoodDefaultGrams(guid: String): Int? = getFoodFormDefaults(guid)?.defaultGrams
}
