package com.example.kthealthsync.ui.redesign

import com.example.kthealthsync.DiaryResponse
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.util.NutrientParser
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign

internal enum class SwipeLockAxis {
    UNDECIDED,
    HORIZONTAL,
    VERTICAL
}

internal data class PendingDeletion(
    val entryId: String,
    val date: LocalDate,
    val food: Foodstuff,
    val mealId: String,
    val mealName: String,
    val title: String,
    val kcal: Long
)

internal fun isOptimisticTempId(id: String?): Boolean =
    id.isNullOrBlank() || id.startsWith("temp_")

internal fun filterRealEntryIds(ids: Collection<String>): Set<String> =
    ids.filterNot { isOptimisticTempId(it) }.toSet()

internal fun pendingDeletesForDate(
    pendingDeletes: List<PendingDeletion>,
    date: LocalDate
): List<PendingDeletion> = pendingDeletes.filter { it.date == date }

/**
 * Classifies an ongoing touch gesture as strictly horizontal or vertical.
 * Vertical scrolling wins early and generously so diagonal thumb scrolling
 * never accidentally initiates a row swipe or day switch.
 */
internal fun classifySwipeAxis(
    totalDx: Float,
    totalDy: Float,
    touchSlop: Float,
    horizontalSlopMultiplier: Float = 1.6f,
    horizontalDominanceRatio: Float = 2.2f,
    verticalSlopMultiplier: Float = 0.75f,
    verticalDominanceRatio: Float = 1.4f
): SwipeLockAxis {
    val absX = abs(totalDx)
    val absY = abs(totalDy)
    if (absY > touchSlop * verticalSlopMultiplier && absY * verticalDominanceRatio >= absX) {
        return SwipeLockAxis.VERTICAL
    }
    if (absX > touchSlop * horizontalSlopMultiplier && absX > absY * horizontalDominanceRatio) {
        return SwipeLockAxis.HORIZONTAL
    }
    return SwipeLockAxis.UNDECIDED
}

internal fun computeDeleteThresholdPx(
    rowWidthPx: Float,
    minThresholdPx: Float,
    fraction: Float = 0.42f
): Float = max(minThresholdPx, rowWidthPx * fraction)

internal fun computeCloneThresholdPx(
    rowWidthPx: Float,
    minThresholdPx: Float,
    fraction: Float = 0.35f
): Float = max(minThresholdPx, rowWidthPx * fraction)

/**
 * Applies deliberate, weighty resistance to a horizontal swipe offset.
 * Before the arming threshold, movement is gently damped so rows never feel
 * slippery; past the threshold, rubber-band resistance signals arming.
 */
internal fun applyRubberBandResistance(
    rawOffsetPx: Float,
    thresholdPx: Float,
    maxVisualPx: Float
): Float {
    val absRaw = abs(rawOffsetPx)
    if (absRaw <= 0f || thresholdPx <= 0f || maxVisualPx <= 0f) return 0f
    val dir = sign(rawOffsetPx)
    val visualAtThreshold = (thresholdPx * 0.82f).coerceAtMost(maxVisualPx * 0.78f)
    val visual = if (absRaw <= thresholdPx) {
        (absRaw / thresholdPx) * visualAtThreshold
    } else {
        val excess = absRaw - thresholdPx
        val remainingRoom = (maxVisualPx - visualAtThreshold).coerceAtLeast(0f)
        visualAtThreshold + remainingRoom * (excess / (excess + thresholdPx * 0.9f))
    }
    return dir * visual.coerceAtMost(maxVisualPx)
}

internal fun filterPendingFoodsFromDiary(
    diaryResponse: DiaryResponse?,
    pendingIds: Set<String>
): DiaryResponse? {
    if (diaryResponse == null || pendingIds.isEmpty()) return diaryResponse
    val times = diaryResponse.data?.times ?: return diaryResponse
    val filteredTimes = times.map { meal ->
        val remaining = meal.foodstuff?.filterNot { it.id != null && it.id in pendingIds }
        meal.copy(foodstuff = remaining)
    }
    return diaryResponse.copy(
        data = diaryResponse.data.copy(times = filteredTimes)
    )
}

internal fun subtractPendingFoodsFromSummary(
    summary: DailySummary,
    pendingFoods: List<Foodstuff>
): DailySummary {
    if (pendingFoods.isEmpty()) return summary
    var dKcal = 0.0
    var dProt = 0.0
    var dFat = 0.0
    var dCarb = 0.0
    var dSugar = 0.0
    var dSalt = 0.0
    var dFiber = 0.0
    var dWater = 0.0

    for (f in pendingFoods) {
        dKcal += NutrientParser.parseNutrient(f.energy)
        dProt += NutrientParser.parseNutrient(f.protein)
        dFat += NutrientParser.parseNutrient(f.fat)
        dCarb += NutrientParser.parseNutrient(f.carbohydrate)
        dSugar += NutrientParser.parseNutrient(f.sugar)
        dSalt += NutrientParser.parseNutrient(f.salt)
        dFiber += NutrientParser.parseNutrient(f.fiber)
        dWater += NutrientParser.parseNutrient(f.water)
    }

    return summary.copy(
        kcal = (summary.kcal - dKcal).coerceAtLeast(0.0),
        protein = (summary.protein - dProt).coerceAtLeast(0.0),
        fat = (summary.fat - dFat).coerceAtLeast(0.0),
        carb = (summary.carb - dCarb).coerceAtLeast(0.0),
        sugar = (summary.sugar - dSugar).coerceAtLeast(0.0),
        salt = (summary.salt - dSalt).coerceAtLeast(0.0),
        fiber = (summary.fiber - dFiber).coerceAtLeast(0.0),
        water = (summary.water - dWater).coerceAtLeast(0.0)
    )
}
