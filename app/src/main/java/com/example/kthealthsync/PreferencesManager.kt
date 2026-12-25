package com.example.kthealthsync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.security.CredentialCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesManager(
    private val context: Context,
    private val cipher: CredentialCipher = CredentialCipher()
) : com.example.kthealthsync.data.repository.RepositoryPreferences {
    companion object {
        val COOKIE_KEY = stringPreferencesKey("kt_cookie")
        val EMAIL_KEY = stringPreferencesKey("kt_email")
        val PASSWORD_HASH_KEY = stringPreferencesKey("kt_password_hash")
        val SYNC_HOUR_KEY = intPreferencesKey("sync_hour")
        val SYNC_MINUTE_KEY = intPreferencesKey("sync_minute")
        val AUTO_SYNC_ENABLED_KEY = booleanPreferencesKey("auto_sync_enabled")
        val DAILY_NOTIFICATION_ENABLED_KEY = booleanPreferencesKey("daily_notification_enabled")
        val APP_LANGUAGE_KEY = stringPreferencesKey("app_language")
        val LAST_UPDATE_CHECK_KEY = longPreferencesKey("last_update_check_time")
        val DISMISSED_UPDATE_TAG_KEY = stringPreferencesKey("dismissed_update_tag")
        val CACHED_UPDATE_TAG_KEY = stringPreferencesKey("cached_update_tag")
        val CACHED_UPDATE_URL_KEY = stringPreferencesKey("cached_update_url")
        val USE_NEW_UI_KEY = booleanPreferencesKey("use_new_ui")

        // Nutritional Goals Keys
        val GOAL_KCAL_KEY = doublePreferencesKey("goal_kcal")
        val GOAL_PROTEIN_KEY = doublePreferencesKey("goal_protein")
        val GOAL_CARBS_KEY = doublePreferencesKey("goal_carbs")
        val GOAL_FAT_KEY = doublePreferencesKey("goal_fat")
        val GOAL_FIBER_KEY = doublePreferencesKey("goal_fiber")
        val GOAL_SUGAR_KEY = doublePreferencesKey("goal_sugar")
        val GOAL_SALT_KEY = doublePreferencesKey("goal_salt")
        val GOAL_VEG_FRUIT_KEY = doublePreferencesKey("goal_veg_fruit")
        val GOAL_WATER_KEY = doublePreferencesKey("goal_water")

        private const val CATEGORY_CACHE_VERSION = 5
        private const val PREF_CATEGORY_CACHE_VERSION = "__cat_cache_ver__"
    }

    data class LastFoodPortion(
        val unitId: String?,
        val unitTitle: String,
        val multiplier: Double,
        val amount: Double
    )

    private val lastPortionPrefs by lazy {
        context.getSharedPreferences("last_food_portions", Context.MODE_PRIVATE)
    }

    private val categoryPrefs by lazy {
        val sharedPrefs = context.getSharedPreferences("food_categories", Context.MODE_PRIVATE)
        val currentVersion = sharedPrefs.getInt(PREF_CATEGORY_CACHE_VERSION, 1)
        if (currentVersion < CATEGORY_CACHE_VERSION) {
            sharedPrefs.edit()
                .clear()
                .putInt(PREF_CATEGORY_CACHE_VERSION, CATEGORY_CACHE_VERSION)
                .apply()
        }
        sharedPrefs
    }

    private fun encryptSafe(value: String): String =
        if (value.isEmpty()) "" else runCatching { cipher.encrypt(value) }.getOrDefault(value)

    private fun decryptSafe(stored: String?): String =
        if (stored.isNullOrEmpty()) "" else cipher.decrypt(stored)

    override val cookieFlow: Flow<String> = context.dataStore.data.map { decryptSafe(it[COOKIE_KEY]) }
    override val emailFlow: Flow<String> = context.dataStore.data.map { decryptSafe(it[EMAIL_KEY]) }
    override val passwordHashFlow: Flow<String> = context.dataStore.data.map { decryptSafe(it[PASSWORD_HASH_KEY]) }
    val syncHourFlow: Flow<Int> = context.dataStore.data.map { it[SYNC_HOUR_KEY] ?: 6 }
    val syncMinuteFlow: Flow<Int> = context.dataStore.data.map { it[SYNC_MINUTE_KEY] ?: 0 }
    val autoSyncEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[AUTO_SYNC_ENABLED_KEY] ?: false }
    val dailyNotificationEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[DAILY_NOTIFICATION_ENABLED_KEY] ?: true }
    val appLanguageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[APP_LANGUAGE_KEY])
    }
    val lastUpdateCheckTimeFlow: Flow<Long> = context.dataStore.data.map { it[LAST_UPDATE_CHECK_KEY] ?: 0L }
    val dismissedUpdateTagFlow: Flow<String> = context.dataStore.data.map { it[DISMISSED_UPDATE_TAG_KEY] ?: "" }
    val cachedUpdateTagFlow: Flow<String> = context.dataStore.data.map { it[CACHED_UPDATE_TAG_KEY] ?: "" }
    val cachedUpdateUrlFlow: Flow<String> = context.dataStore.data.map { it[CACHED_UPDATE_URL_KEY] ?: "" }
    val useNewUiFlow: Flow<Boolean> = context.dataStore.data.map { it[USE_NEW_UI_KEY] ?: true }
    val resolvedLanguageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        val userChoice = AppLanguage.fromCode(prefs[APP_LANGUAGE_KEY])
        if (userChoice == AppLanguage.AUTO) {
            AppLanguage.resolveAppLanguage(decryptSafe(prefs[COOKIE_KEY]))
        } else {
            userChoice
        }
    }

    override val nutrientGoalsFlow: Flow<NutrientGoals> = context.dataStore.data.map { prefs ->
        val defaults = NutrientGoals()
        NutrientGoals(
            kcal = prefs[GOAL_KCAL_KEY] ?: defaults.kcal,
            protein = prefs[GOAL_PROTEIN_KEY] ?: defaults.protein,
            carbs = prefs[GOAL_CARBS_KEY] ?: defaults.carbs,
            fat = prefs[GOAL_FAT_KEY] ?: defaults.fat,
            fiber = prefs[GOAL_FIBER_KEY] ?: defaults.fiber,
            sugar = prefs[GOAL_SUGAR_KEY] ?: defaults.sugar,
            salt = prefs[GOAL_SALT_KEY] ?: defaults.salt,
            vegFruit = prefs[GOAL_VEG_FRUIT_KEY] ?: defaults.vegFruit,
            water = prefs[GOAL_WATER_KEY] ?: defaults.water
        )
    }

    override suspend fun saveCookie(cookie: String) {
        context.dataStore.edit { it[COOKIE_KEY] = encryptSafe(cookie) }
    }

    suspend fun saveCredentials(email: String, passwordHash: String) {
        context.dataStore.edit {
            it[EMAIL_KEY] = encryptSafe(email)
            it[PASSWORD_HASH_KEY] = encryptSafe(passwordHash)
        }
    }

    suspend fun migratePlaintextCredentialsIfNeeded() {
        context.dataStore.edit { prefs ->
            listOf(COOKIE_KEY, EMAIL_KEY, PASSWORD_HASH_KEY).forEach { key ->
                val raw = prefs[key]
                if (!raw.isNullOrEmpty() && !cipher.isEncrypted(raw)) {
                    prefs[key] = encryptSafe(raw)
                }
            }
        }
    }

    suspend fun clearAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(COOKIE_KEY)
            prefs.remove(EMAIL_KEY)
            prefs.remove(PASSWORD_HASH_KEY)
        }
    }

    suspend fun saveSyncTime(hour: Int, minute: Int) {
        context.dataStore.edit { 
            it[SYNC_HOUR_KEY] = hour
            it[SYNC_MINUTE_KEY] = minute
        }
    }

    suspend fun setAutoSync(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_SYNC_ENABLED_KEY] = enabled }
    }

    suspend fun setDailyNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[DAILY_NOTIFICATION_ENABLED_KEY] = enabled }
    }

    suspend fun saveAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[APP_LANGUAGE_KEY] = language.code }
    }

    suspend fun saveLastUpdateCheckTime(timestamp: Long) {
        context.dataStore.edit { it[LAST_UPDATE_CHECK_KEY] = timestamp }
    }

    suspend fun saveDismissedUpdateTag(tag: String) {
        context.dataStore.edit { it[DISMISSED_UPDATE_TAG_KEY] = tag }
    }

    suspend fun saveCachedUpdate(tag: String, url: String) {
        context.dataStore.edit {
            it[CACHED_UPDATE_TAG_KEY] = tag
            it[CACHED_UPDATE_URL_KEY] = url
        }
    }

    override suspend fun saveNutrientGoals(goals: NutrientGoals) {
        context.dataStore.edit { prefs ->
            prefs[GOAL_KCAL_KEY] = goals.kcal
            prefs[GOAL_PROTEIN_KEY] = goals.protein
            prefs[GOAL_CARBS_KEY] = goals.carbs
            prefs[GOAL_FAT_KEY] = goals.fat
            prefs[GOAL_FIBER_KEY] = goals.fiber
            prefs[GOAL_SUGAR_KEY] = goals.sugar
            prefs[GOAL_SALT_KEY] = goals.salt
            prefs[GOAL_VEG_FRUIT_KEY] = goals.vegFruit
            prefs[GOAL_WATER_KEY] = goals.water
        }
    }

    override fun getFoodCategory(guidOrUrl: String): String? {
        return categoryPrefs.getString(guidOrUrl, null)
    }

    override fun saveFoodCategory(guidOrUrl: String, categoryName: String) {
        categoryPrefs.edit().putString(guidOrUrl, categoryName).apply()
    }

    suspend fun setUseNewUi(enabled: Boolean) {
        context.dataStore.edit { it[USE_NEW_UI_KEY] = enabled }
    }

    fun getLastFoodPortion(foodId: String): LastFoodPortion? {
        if (foodId.isBlank()) return null
        val raw = lastPortionPrefs.getString(foodId, null) ?: return null
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val amount = obj.optDouble("amount", Double.NaN)
            val multiplier = obj.optDouble("multiplier", Double.NaN)
            val unitTitle = obj.optString("unitTitle", "")
            val unitId = obj.optString("unitId", "").takeIf { it.isNotBlank() }
            if (!amount.isFinite() || amount <= 0.0 || !multiplier.isFinite() || multiplier <= 0.0 || unitTitle.isBlank()) {
                null
            } else {
                LastFoodPortion(
                    unitId = unitId,
                    unitTitle = unitTitle,
                    multiplier = multiplier,
                    amount = amount
                )
            }
        }.getOrNull()
    }

    fun saveLastFoodPortion(foodId: String, portion: LastFoodPortion) {
        if (foodId.isBlank() || !portion.amount.isFinite() || portion.amount <= 0.0) return
        val obj = org.json.JSONObject().apply {
            put("unitId", portion.unitId ?: "")
            put("unitTitle", portion.unitTitle)
            put("multiplier", portion.multiplier)
            put("amount", portion.amount)
        }
        lastPortionPrefs.edit().putString(foodId, obj.toString()).apply()
    }

    fun clearFoodCategories() {
        categoryPrefs.edit().clear().putInt(PREF_CATEGORY_CACHE_VERSION, CATEGORY_CACHE_VERSION).apply()
    }
}
