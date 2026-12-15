package com.example.kthealthsync.wear.data

import android.content.Context
import android.util.Log
import androidx.wear.tiles.TileService
import com.example.kthealthsync.wear.presentation.WearLanguage
import com.example.kthealthsync.wear.tile.TodayTileService
import com.google.gson.Gson

object WatchTilePrefs {
    private const val TAG = "WatchTilePrefs"
    const val PREFS_NAME = "nutrius_wear_prefs"
    const val PREF_TODAY_SNAPSHOT = "today_snapshot_json"
    const val PREF_LANGUAGE = "language"
    const val PREF_TILE_SHOW_REMAINING = "tile_show_remaining"

    private val gson = Gson()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTodaySnapshot(context: Context): WearTodaySnapshot? {
        val json = prefs(context).getString(PREF_TODAY_SNAPSHOT, null) ?: return null
        return try {
            gson.fromJson(json, WearTodaySnapshot::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun saveTodaySnapshot(context: Context, snapshot: WearTodaySnapshot) {
        prefs(context).edit().putString(PREF_TODAY_SNAPSHOT, gson.toJson(snapshot)).apply()
    }

    fun saveTodaySnapshotJson(context: Context, json: String): WearTodaySnapshot? {
        return try {
            val snapshot = gson.fromJson(json, WearTodaySnapshot::class.java) ?: return null
            prefs(context).edit().putString(PREF_TODAY_SNAPSHOT, gson.toJson(snapshot)).apply()
            snapshot
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse today snapshot JSON: ${e.message}")
            null
        }
    }

    fun clearTodaySnapshot(context: Context) {
        prefs(context).edit().remove(PREF_TODAY_SNAPSHOT).apply()
    }

    fun loadLanguage(context: Context, fallbackCookie: String = ""): WearLanguage {
        WearLanguage.fromCode(prefs(context).getString(PREF_LANGUAGE, null))?.let { return it }
        return WearLanguage.resolveFallback(fallbackCookie)
    }

    fun saveLanguage(context: Context, code: String?): WearLanguage? {
        val parsed = WearLanguage.fromCode(code) ?: return null
        prefs(context).edit().putString(PREF_LANGUAGE, parsed.code).apply()
        return parsed
    }

    fun isTileShowRemaining(context: Context): Boolean =
        prefs(context).getBoolean(PREF_TILE_SHOW_REMAINING, true)

    fun toggleTileShowRemaining(context: Context): Boolean {
        val next = !isTileShowRemaining(context)
        prefs(context).edit().putBoolean(PREF_TILE_SHOW_REMAINING, next).apply()
        return next
    }

    fun requestTodayTileUpdate(context: Context) {
        try {
            TileService.getUpdater(context.applicationContext)
                .requestUpdate(TodayTileService::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to request TodayTileService update: ${e.message}")
        }
    }
}
