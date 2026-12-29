package com.example.kthealthsync.ui.redesign

import com.example.kthealthsync.FoodFormUnitOption
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.domain.util.FoodPortionUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

object QuickPortionLogic {

    /**
     * Reorders unit options so the last-used unit appears first (when present),
     * preserving the relative order of all remaining options without duplicates.
     */
    fun orderUnitOptions(
        options: List<FoodFormUnitOption>,
        lastUsed: PreferencesManager.LastFoodPortion?
    ): List<FoodFormUnitOption> {
        if (options.isEmpty() || lastUsed == null) return options
        val matchIdx = findMatchingUnitIndex(options, lastUsed)
        if (matchIdx <= 0) return options
        val matched = options[matchIdx]
        return buildList(options.size) {
            add(matched)
            options.forEachIndexed { idx, opt ->
                if (idx != matchIdx) add(opt)
            }
        }
    }

    fun findMatchingUnit(
        options: List<FoodFormUnitOption>,
        lastUsed: PreferencesManager.LastFoodPortion?
    ): FoodFormUnitOption? {
        if (options.isEmpty() || lastUsed == null) return null
        val idx = findMatchingUnitIndex(options, lastUsed)
        return if (idx >= 0) options[idx] else null
    }

    private fun findMatchingUnitIndex(
        options: List<FoodFormUnitOption>,
        lastUsed: PreferencesManager.LastFoodPortion
    ): Int {
        if (!lastUsed.unitId.isNullOrBlank()) {
            val byId = options.indexOfFirst { it.id == lastUsed.unitId }
            if (byId >= 0) return byId
        }
        val byTitle = options.indexOfFirst {
            it.title?.trim().equals(lastUsed.unitTitle.trim(), ignoreCase = true)
        }
        if (byTitle >= 0) return byTitle
        return options.indexOfFirst {
            val m = it.multiplier
            m != null && abs(m - lastUsed.multiplier) < 0.01
        }
    }

    /**
     * Adaptive quick presets based on unit multiplier:
     * - Base gram/ml units (multiplier <= 1.0): 50, 100, 150, 200, 250
     * - Countable/portion/pack units (multiplier > 1.0): 0.5, 1, 2, 3, 4
     */
    fun presetsForUnit(unit: FoodFormUnitOption?): List<Double> {
        val mult = unit?.multiplier ?: 1.0
        return if (mult <= 1.0) {
            listOf(50.0, 100.0, 150.0, 200.0, 250.0)
        } else {
            listOf(0.5, 1.0, 2.0, 3.0, 4.0)
        }
    }

    /**
     * Step delta for the [-] / [+] quantity stepper.
     */
    fun stepDeltaForUnit(unit: FoodFormUnitOption?, currentAmount: Double): Double {
        val mult = unit?.multiplier ?: 1.0
        return if (mult <= 1.0) {
            if (currentAmount < 50.0) 10.0 else 25.0
        } else {
            if (currentAmount < 2.0) 0.5 else 1.0
        }
    }

    fun applyStep(currentAmount: Double, delta: Double): Double {
        val raw = currentAmount + delta
        val minVal = if (abs(delta) < 1.0) 0.5 else 1.0
        val clamped = raw.coerceIn(minVal, FoodPortionUtils.MAX_REASONABLE_AMOUNT)
        // Round to 1 decimal place to avoid floating-point artifacts like 1.5000000001
        return kotlin.math.round(clamped * 10.0) / 10.0
    }

    /**
     * Returns the 7 days (Monday..Sunday) of the ISO week containing [selectedDate].
     */
    fun weekDatesFor(selectedDate: LocalDate): List<LocalDate> {
        val monday = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { monday.plusDays(it) }
    }

    /**
     * Optional secondary hint showing gram equivalent for non-1g units
     * when not already mentioned in the unit title (e.g. "55 g" for "1 ks M").
     */
    fun formatUnitSubtitle(unit: FoodFormUnitOption): String? {
        val mult = unit.multiplier ?: return null
        if (mult <= 1.0) return null
        val title = unit.title.orEmpty()
        val gramsInt = kotlin.math.round(mult).toLong()
        val formatted = FoodPortionUtils.formatAmount(mult)
        if (title.contains("${gramsInt}g", ignoreCase = true) ||
            title.contains("$gramsInt g", ignoreCase = true) ||
            title.contains("${gramsInt}ml", ignoreCase = true) ||
            title.contains("$gramsInt ml", ignoreCase = true)
        ) {
            return null
        }
        return "${formatted}g"
    }

    fun formatDisplayUnit(amount: Double, unitTitle: String): String {
        val formattedDisplayAmt = FoodPortionUtils.formatAmount(amount)
        return when {
            unitTitle.equals("1 g", ignoreCase = true) -> "$formattedDisplayAmt g"
            unitTitle.equals("1 ml", ignoreCase = true) -> "$formattedDisplayAmt ml"
            unitTitle.startsWith("1 ") && unitTitle.length > 2 -> "$formattedDisplayAmt ${unitTitle.substring(2)}"
            else -> "$formattedDisplayAmt x $unitTitle"
        }
    }

    fun stripEmojiPrefix(label: String): String {
        val idx = label.indexOf(' ')
        if (idx <= 0 || idx > 4) return label.trim()
        val prefix = label.substring(0, idx)
        val hasLetterOrDigit = prefix.any { it.isLetterOrDigit() }
        return if (!hasLetterOrDigit) label.substring(idx + 1).trim() else label.trim()
    }

    enum class AddSheetPrimaryAction {
        /** Plate is empty: primary CTA logs only the current food and returns to the diary. */
        LOG_SINGLE,
        /** Plate already has items: primary CTA adds the current food and logs the whole plate. */
        ADD_AND_LOG_PLATE
    }

    fun resolveAddSheetPrimaryAction(
        stagedPlateCount: Int,
        canAddAndLogPlate: Boolean
    ): AddSheetPrimaryAction {
        return if (stagedPlateCount > 0 && canAddAndLogPlate) {
            AddSheetPrimaryAction.ADD_AND_LOG_PLATE
        } else {
            AddSheetPrimaryAction.LOG_SINGLE
        }
    }
}
