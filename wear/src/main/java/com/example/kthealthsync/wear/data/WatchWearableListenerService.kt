package com.example.kthealthsync.wear.data

import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

class WatchWearableListenerService : WearableListenerService() {

    companion object {
        private const val TAG = "WatchWearableListener"
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var shouldUpdateTile = false
        try {
            for (event in dataEvents) {
                val path = event.dataItem.uri.path ?: continue
                when (path) {
                    WearSyncConstants.PATH_TODAY_SUMMARY -> {
                        if (event.type == DataEvent.TYPE_CHANGED) {
                            val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                            val json = dataMap.getString(WearSyncConstants.KEY_TODAY_JSON).orEmpty()
                            if (json.isNotBlank() && WatchTilePrefs.saveTodaySnapshotJson(this, json) != null) {
                                shouldUpdateTile = true
                                Log.d(TAG, "Saved background today snapshot from phone")
                            }
                        } else if (event.type == DataEvent.TYPE_DELETED) {
                            WatchTilePrefs.clearTodaySnapshot(this)
                            shouldUpdateTile = true
                        }
                    }

                    WearSyncConstants.PATH_SYNC_LANGUAGE -> {
                        if (event.type == DataEvent.TYPE_CHANGED) {
                            val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                            val lang = dataMap.getString(WearSyncConstants.KEY_LANGUAGE)
                            if (WatchTilePrefs.saveLanguage(this, lang) != null) {
                                shouldUpdateTile = true
                            }
                        }
                    }

                    WearSyncConstants.PATH_SYNC_DATA -> {
                        if (event.type == DataEvent.TYPE_CHANGED) {
                            val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                            val lang = dataMap.getString(WearSyncConstants.KEY_LANGUAGE)
                            if (WatchTilePrefs.saveLanguage(this, lang) != null) {
                                shouldUpdateTile = true
                            }
                        } else if (event.type == DataEvent.TYPE_DELETED) {
                            WatchTilePrefs.clearTodaySnapshot(this)
                            shouldUpdateTile = true
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error handling background data change: ${e.message}", e)
        } finally {
            dataEvents.release()
        }

        if (shouldUpdateTile) {
            WatchTilePrefs.requestTodayTileUpdate(this)
        }
    }
}
