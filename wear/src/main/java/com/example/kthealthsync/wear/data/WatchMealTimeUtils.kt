package com.example.kthealthsync.wear.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class MealSlot(
    val id: String,
    val name: String
)

object WatchMealTimeUtils {
    fun getCurrentMealSlotId(): String {
        val hour = LocalTime.now().hour
        return when {
            hour < 10 -> "1"
            hour < 12 -> "2"
            hour < 15 -> "3"
            hour < 18 -> "4"
            hour < 21 -> "5"
            else -> "6"
        }
    }

    fun getCurrentMealSlotIndex(slots: List<MealSlot>): Int {
        val targetId = getCurrentMealSlotId()
        return slots.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
    }

    fun getTodayDateString(): String {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }
}
