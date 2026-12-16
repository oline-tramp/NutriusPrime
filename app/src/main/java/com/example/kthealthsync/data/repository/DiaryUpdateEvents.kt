package com.example.kthealthsync.data.repository

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object DiaryUpdateEvents {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyDiaryUpdated() {
        _events.tryEmit(Unit)
    }
}

data class FavoriteUpdateEvent(
    val guid: String,
    val isFavorite: Boolean
)

object FavoriteUpdateEvents {
    private val _events = MutableSharedFlow<FavoriteUpdateEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<FavoriteUpdateEvent> = _events.asSharedFlow()

    fun notifyFavoriteUpdated(guid: String, isFavorite: Boolean) {
        _events.tryEmit(FavoriteUpdateEvent(guid = guid, isFavorite = isFavorite))
    }
}
