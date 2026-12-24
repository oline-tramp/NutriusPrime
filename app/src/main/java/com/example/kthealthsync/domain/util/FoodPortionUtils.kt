package com.example.kthealthsync.domain.util

import com.example.kthealthsync.FoodFormUnitOption
import com.example.kthealthsync.domain.model.PersonalMealForm
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

data class ParsedPortion(
    val amount: Double,
    val amountText: String,
    val unitHint: String?,
    val isFallbackDefault: Boolean = false
)

object FoodPortionUtils {

    const val MAX_REASONABLE_AMOUNT = 100_000.0
    const val DEFAULT_GRAM_UNIT_GUID = "0000000000000001"

    private val THOUSAND_SPACE_REGEX = "(\\d)\\s+(?=\\d{3}(?:\\b|[.,]|\\s|$))".toRegex()
    private val MULT_PATTERN = "^([\\d.]+)\\s*x\\s*(.+)$".toRegex(RegexOption.IGNORE_CASE)
    private val SIMPLE_PATTERN = "^([\\d.]+)\\s*([\\p{L}%].*)$".toRegex()
    private val NAMED_UNIT_PATTERN = "^([\\p{L}].*)$".toRegex()
    private val WHITESPACE_REGEX = "\\s+".toRegex()
    private val PCT_PATTERN = "([\\d\\s\\u00A0.,]+)\\s*%".toRegex()
    private val COUNT_PORTION_PATTERN =
        "([\\d\\s\\u00A0.,]+)\\s*(?:x\\s*)?(?:porce|porc|portion|порц)".toRegex(RegexOption.IGNORE_CASE)
    private val BARE_METRIC_UNITS = setOf(
        "g", "gr", "gram", "grams", "г",
        "ml", "мл",
        "kg", "кг",
        "l", "л",
        "mg", "мг",
        "%"
    )
    private val METRIC_WEIGHT_HINTS = setOf(
        "g", "gr", "gram", "grams", "г",
        "ml", "мл",
        "kg", "кг",
        "l", "л"
    )
    private val PORTION_UNIT_KEYWORDS = listOf("porce", "porc", "portion", "порц")

    /**
     * Parses a user-entered decimal number tolerating commas, spaces, and NBSP.
     * Returns null if blank, invalid, or non-finite.
     */
    fun parseNumberInput(text: String?): Double? {
        if (text.isNullOrBlank()) return null
        val normalized = text
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace(",", ".")
            .trim()
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() }
    }

    /**
     * Formats a numeric amount cleanly without Int overflow or trailing zeroes.
     * Examples: 12.0 -> "12", 12.50 -> "12.5", 12.25 -> "12.25", 12345.67 -> "12345.67".
     */
    fun formatAmount(value: Double): String {
        if (!value.isFinite()) return "0"
        val clean = if (abs(value) < 1e-9) 0.0 else value
        val roundedInt = round(clean)
        if (abs(clean - roundedInt) < 1e-4 && abs(roundedInt) <= Long.MAX_VALUE.toDouble()) {
            return roundedInt.roundToLong().toString()
        }
        val rounded2 = round(clean * 100.0) / 100.0
        val rounded2Int = round(rounded2)
        if (abs(rounded2 - rounded2Int) < 1e-4 && abs(rounded2Int) <= Long.MAX_VALUE.toDouble()) {
            return rounded2Int.roundToLong().toString()
        }
        return String.format(Locale.US, "%.2f", rounded2).trimEnd('0').trimEnd('.')
    }

    /**
     * Formats an optional positive nutrient value (> 0). Returns null for null, <= 0, or non-finite.
     */
    fun formatOptionalPositive(value: Double?): String? {
        if (value == null || !value.isFinite() || value <= 0.0) return null
        return formatAmount(value)
    }

    /**
     * Formats a non-negative value (>= 0). Returns null for null, < 0, or non-finite.
     */
    fun formatNonNegative(value: Double?): String? {
        if (value == null || !value.isFinite() || value < 0.0) return null
        return formatAmount(value)
    }

    /**
     * Removes thousand-separator spaces inside numbers (e.g. "1 200 g" -> "1200 g",
     * "1 234,5 x 1 g" -> "1234.5 x 1 g") while preserving spaces around units.
     */
    fun normalizeUnitString(unitStr: String): String {
        var s = unitStr.replace("\u00A0", " ").replace(",", ".").trim()
        // Repeatedly collapse thousand separators like "1 234 567"
        var prev: String
        do {
            prev = s
            s = s.replace(THOUSAND_SPACE_REGEX, "$1")
        } while (s != prev)
        return s.replace(WHITESPACE_REGEX, " ")
    }

    /**
     * Parses a Kalorické Tabulky diary unit string into initial numeric amount and unit hint.
     * Examples:
     * - "150 x 1 g" -> (150.0, "150", "1 g")
     * - "2 x 100 g" -> (2.0, "2", "100 g")
     * - "1,5 x kus (120 g)" -> (1.5, "1.5", "kus (120 g)")
     * - "1 200 g" -> (1200.0, "1200", "g")
     * - "125,5 g" -> (125.5, "125.5", "g")
     * - "0,5 kg" -> (0.5, "0.5", "kg")
     * - "1,5 ks" -> (1.5, "1.5", "ks")
     * - "porce" / "porce (150 g)" / "kus (120 g)" -> (1.0, "1", "<unit>") (KT omits "1 x " for single units)
     */
    fun parseInitialAmountAndUnit(unitStr: String?): ParsedPortion {
        if (unitStr.isNullOrBlank()) {
            return ParsedPortion(100.0, "100", null, isFallbackDefault = true)
        }
        val normalized = normalizeUnitString(unitStr)

        // 1. Multiplier pattern: "150 x 1 g", "2 x 100 g", "1.5 x kus (120 g)"
        val multMatch = MULT_PATTERN.find(normalized)
        if (multMatch != null) {
            val countDouble = multMatch.groupValues[1].toDoubleOrNull()
            val rest = multMatch.groupValues[2].trim()
            if (countDouble != null && countDouble.isFinite() && countDouble > 0.0) {
                return ParsedPortion(
                    amount = countDouble,
                    amountText = formatAmount(countDouble),
                    unitHint = rest.ifBlank { null },
                    isFallbackDefault = false
                )
            }
        }

        // 2. Simple pattern: "150 g", "125.5 g", "250 ml", "0.5 kg", "1.5 ks", "2 porce", "7.5%"
        val simpleMatch = SIMPLE_PATTERN.find(normalized)
        if (simpleMatch != null) {
            val amountDouble = simpleMatch.groupValues[1].toDoubleOrNull()
            val unit = simpleMatch.groupValues[2].trim()
            if (amountDouble != null && amountDouble.isFinite() && amountDouble > 0.0) {
                return ParsedPortion(
                    amount = amountDouble,
                    amountText = formatAmount(amountDouble),
                    unitHint = unit.ifBlank { null },
                    isFallbackDefault = false
                )
            }
        }

        // 3. Named unit without a leading count (KT omits "1 x " for a single unit, e.g. "porce", "porce (150 g)", "balení (1 000 ml)")
        if (NAMED_UNIT_PATTERN.matches(normalized) && normalized.lowercase(Locale.ROOT) !in BARE_METRIC_UNITS) {
            return ParsedPortion(
                amount = 1.0,
                amountText = "1",
                unitHint = normalized,
                isFallbackDefault = false
            )
        }

        // 4. Fallback: extract portion grams via NutrientParser (e.g. "(150 g)")
        val g = NutrientParser.parsePortionGrams(unitStr)
        if (g > 0.0) {
            return ParsedPortion(g, formatAmount(g), "g", isFallbackDefault = false)
        }

        return ParsedPortion(100.0, "100", null, isFallbackDefault = true)
    }

    /**
     * Resolves initial unit title and amount for a one-off custom food entry.
     * Falls back to 1 x "1 porce" whenever the diary unit is blank or unparseable (never 100 portions).
     */
    fun resolveCustomFoodPortion(foodUnit: String?): Pair<String, Double> {
        val parsed = parseInitialAmountAndUnit(foodUnit)
        if (foodUnit.isNullOrBlank() || parsed.isFallbackDefault) {
            return "1 porce" to 1.0
        }
        val unitTitle = parsed.unitHint?.takeIf { it.isNotBlank() } ?: "1 porce"
        val amount = parsed.amount.takeIf { it > 0.0 && it.isFinite() } ?: 1.0
        return unitTitle to amount
    }

    /**
     * Matches a diary entry's unit string (and optional logged kcal) to the best PersonalMealForm unit and amount.
     * Prevents pairing a fallback/mismatched numeric value (such as 100 or grams) with the "porce" unit.
     */
    fun matchPersonalMealUnitAndAmount(
        foodUnit: String?,
        form: PersonalMealForm,
        loggedKcal: Double? = null
    ): Pair<FoodFormUnitOption, Double> {
        val parsed = parseInitialAmountAndUnit(foodUnit)
        val portionUnit = form.units.find { it.multiplier == -2.0 }
        val percentUnit = form.units.find { it.multiplier == -1.0 }
        val gramUnit = form.units.find { it.multiplier == 1.0 }
            ?: form.units.find { (it.multiplier ?: 0.0) > 0.0 }

        if (!foodUnit.isNullOrBlank() && !parsed.isFallbackDefault) {
            val primaryHint = (parsed.unitHint ?: "")
                .lowercase(Locale.ROOT)
                .substringBefore("(")
                .trim()
                .removePrefix("1 ")
                .trim()

            when {
                primaryHint == "%" || primaryHint.startsWith("%") -> {
                    if (percentUnit != null) return percentUnit to parsed.amount
                }
                PORTION_UNIT_KEYWORDS.any { primaryHint.contains(it) } -> {
                    if (portionUnit != null) return portionUnit to parsed.amount
                }
                primaryHint in METRIC_WEIGHT_HINTS ||
                    primaryHint.endsWith(" g") ||
                    primaryHint.endsWith(" ml") ||
                    primaryHint.endsWith(" kg") ||
                    primaryHint.endsWith(" l") -> {
                    val grams = NutrientParser.parsePortionGrams(foodUnit)
                    val mult = gramUnit?.multiplier
                    if (gramUnit != null && grams > 0.0 && mult != null && mult > 0.0) {
                        return gramUnit to (grams / mult)
                    }
                }
            }
        }

        if (!foodUnit.isNullOrBlank()) {
            val pctVal = PCT_PATTERN.find(foodUnit)?.groupValues?.get(1)?.let { parseNumberInput(it) }
            if (percentUnit != null && pctVal != null && pctVal > 0.0) {
                return percentUnit to pctVal
            }

            val grams = NutrientParser.parsePortionGrams(foodUnit)
            val mult = gramUnit?.multiplier
            if (gramUnit != null && grams > 0.0 && mult != null && mult > 0.0) {
                return gramUnit to (grams / mult)
            }

            val portionCount = COUNT_PORTION_PATTERN.find(foodUnit)?.groupValues?.get(1)?.let { parseNumberInput(it) }
            if (portionUnit != null && portionCount != null && portionCount > 0.0) {
                return portionUnit to portionCount
            }

            val lower = foodUnit.lowercase(Locale.ROOT)
            if (portionUnit != null && PORTION_UNIT_KEYWORDS.any { lower.contains(it) }) {
                return portionUnit to 1.0
            }
        }

        val fallbackUnit = form.defaultUnit
        if (loggedKcal != null && loggedKcal > 0.0 && loggedKcal.isFinite()) {
            val unitId = fallbackUnit.id
            if (!unitId.isNullOrBlank()) {
                val oneUnitKcal = runCatching {
                    form.portion(unitId, 1.0, "01.01.2026", "1").kcal
                }.getOrNull()
                if (oneUnitKcal != null && oneUnitKcal > 0.0 && oneUnitKcal.isFinite()) {
                    val inferred = loggedKcal / oneUnitKcal
                    if (inferred > 0.0 && inferred <= MAX_REASONABLE_AMOUNT && inferred.isFinite()) {
                        return fallbackUnit to inferred
                    }
                }
            }
        }

        return fallbackUnit to form.defaultAmount
    }

    private fun normalizeOptionTitle(title: String?): String {
        if (title.isNullOrBlank()) return ""
        return normalizeUnitString(title).lowercase(Locale.ROOT)
    }

    private fun stripLeadingOneAndParens(normalizedTitle: String): String {
        return normalizedTitle
            .removePrefix("1 ")
            .substringBefore("(")
            .trim()
    }

    /**
     * Strictly matches a parsed diary portion to the best available FoodFormUnitOption.
     * Prevents substring bugs like "g" matching "100 g" or "kus (120 g)".
     * May adjust the returned amount (e.g. converting "0.5 kg" to 500 x "1 g" if no "kg" option exists).
     */
    fun matchUnitOption(
        parsed: ParsedPortion,
        rawUnitStr: String?,
        options: List<FoodFormUnitOption>
    ): Pair<FoodFormUnitOption, Double> {
        require(options.isNotEmpty()) { "options must not be empty" }

        val normHint = parsed.unitHint?.let { normalizeOptionTitle(it) }?.takeIf { it.isNotBlank() }

        if (normHint != null) {
            // 1. Exact normalized match ("1 g" == "1 g", "100 g" == "100 g", "kus (120 g)" == "kus (120 g)")
            options.firstOrNull { opt ->
                val normOpt = normalizeOptionTitle(opt.title)
                normOpt == normHint || normOpt == "1 $normHint" || normHint == "1 $normOpt"
            }?.let { return it to parsed.amount }

            // 2. Bare base metric units ("g", "ml"): strictly match multiplier == 1.0
            if (normHint == "g" || normHint == "gr" || normHint == "gram" || normHint == "г") {
                val oneGram = options.firstOrNull {
                    it.multiplier == 1.0 && normalizeOptionTitle(it.title).let { t ->
                        t == "1 g" || t == "g" || t.endsWith(" g")
                    }
                } ?: options.firstOrNull { it.multiplier == 1.0 }
                if (oneGram != null) return oneGram to parsed.amount
            }
            if (normHint == "ml" || normHint == "мл") {
                val oneMl = options.firstOrNull {
                    it.multiplier == 1.0 && normalizeOptionTitle(it.title).let { t ->
                        t == "1 ml" || t == "ml" || t.endsWith(" ml")
                    }
                } ?: options.firstOrNull { it.multiplier == 1.0 }
                if (oneMl != null) return oneMl to parsed.amount
            }

            // 3. Scaled metric units ("kg", "l")
            if (normHint == "kg" || normHint == "кг") {
                options.firstOrNull { it.multiplier == 1000.0 }?.let { return it to parsed.amount }
                options.firstOrNull { it.multiplier == 1.0 }?.let { return it to (parsed.amount * 1000.0) }
            }
            if (normHint == "l" || normHint == "л") {
                options.firstOrNull { it.multiplier == 1000.0 }?.let { return it to parsed.amount }
                options.firstOrNull { it.multiplier == 1.0 }?.let { return it to (parsed.amount * 1000.0) }
            }

            // 4. Named unit match (e.g. "kus" -> "kus (120 g)", "porce" -> "1 porce (200 g)")
            val hintBase = stripLeadingOneAndParens(normHint)
            if (hintBase.length >= 2) {
                options.firstOrNull { opt ->
                    val optBase = stripLeadingOneAndParens(normalizeOptionTitle(opt.title))
                    optBase.isNotEmpty() && (optBase == hintBase || optBase.startsWith("$hintBase ") || hintBase.startsWith("$optBase "))
                }?.let { return it to parsed.amount }
            }
        }

        // 5. Fallback: if rawUnitStr has parseable grams, pair with multiplier == 1.0 unit
        val grams = NutrientParser.parsePortionGrams(rawUnitStr)
        if (grams > 0.0) {
            options.firstOrNull { it.multiplier == 1.0 }?.let { return it to grams }
        }

        // 6. Final fallback
        val fallbackUnit = options.firstOrNull { it.multiplier == 1.0 } ?: options.first()
        return fallbackUnit to parsed.amount
    }

    /**
     * Converts the numeric amount when switching from one standard unit to another,
     * preserving the effective weight/volume (e.g. 150 x "1 g" -> 1.25 x "kus (120 g)").
     */
    fun convertAmountOnUnitChange(
        currentAmount: Double?,
        oldUnit: FoodFormUnitOption?,
        newUnit: FoodFormUnitOption
    ): Double? {
        val oldMult = oldUnit?.multiplier ?: return currentAmount
        val newMult = newUnit.multiplier ?: return currentAmount
        if (currentAmount == null || !currentAmount.isFinite() || currentAmount <= 0.0) return currentAmount
        if (oldMult <= 0.0 || newMult <= 0.0) return currentAmount
        if (abs(oldMult - newMult) < 1e-6) return currentAmount
        return (currentAmount * oldMult) / newMult
    }
}
