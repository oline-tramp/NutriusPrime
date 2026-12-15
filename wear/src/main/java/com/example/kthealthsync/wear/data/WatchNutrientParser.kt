package com.example.kthealthsync.wear.data

object WatchNutrientParser {

    private val DIGIT_SPACE_DIGIT_REGEX = "(\\d)\\s+(\\d)".toRegex()
    private val FIRST_NUMBER_REGEX = "(\\d+(?:\\.\\d+)?)".toRegex()
    private val GRAM_UNIT_REGEX = "\\b(g|г|kg|кг)\\b".toRegex(RegexOption.IGNORE_CASE)
    private val LIQUID_UNIT_REGEX = "\\b(ml|мл|l|л)\\b".toRegex(RegexOption.IGNORE_CASE)
    private val HAS_ENERGY_UNIT_REGEX = "(kcal|ккал|kj|кдж)".toRegex(RegexOption.IGNORE_CASE)
    private val MULT_PAREN_REGEX = "([\\d.]+)\\s*x[^(]*\\(([\\d.]+)\\s*(g|kg|ml|l)\\)".toRegex(RegexOption.IGNORE_CASE)
    private val PAREN_REGEX = "\\(([\\d.]+)\\s*(g|kg|ml|l)\\)".toRegex(RegexOption.IGNORE_CASE)
    private val MULT_REGEX = "([\\d.]+)\\s*x\\s*([\\d.]+)?\\s*(g|kg|ml|l)\\b".toRegex(RegexOption.IGNORE_CASE)
    private val SIMPLE_REGEX = "([\\d.]+)\\s*(g|kg|ml|l)\\b".toRegex(RegexOption.IGNORE_CASE)

    fun parseEnergyKcal(energyStr: String?): Double? {
        if (energyStr.isNullOrBlank()) return null
        val normalized = energyStr.replace("\u00a0", " ").replace(",", ".").trim()
        val cleaned = normalized.replace(DIGIT_SPACE_DIGIT_REGEX, "$1$2")
        return FIRST_NUMBER_REGEX.find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    fun isLiquidUnit(unitStr: String?): Boolean {
        if (unitStr.isNullOrBlank()) return false
        val normalized = unitStr.replace("\u00a0", " ").trim()
        if (GRAM_UNIT_REGEX.containsMatchIn(normalized)) return false
        return LIQUID_UNIT_REGEX.containsMatchIn(normalized)
    }

    fun resolveUnitLabel(
        unitStr: String?,
        gramLabel: String = "г",
        mlLabel: String = "мл"
    ): String {
        return if (isLiquidUnit(unitStr)) mlLabel else gramLabel
    }

    fun formatFoodSubtitle(
        energy: String?,
        unit: String?,
        kcalLabel: String = "ккал",
        gramLabel: String = "г",
        mlLabel: String = "мл"
    ): String {
        val trimmedEnergy = energy?.trim().orEmpty()
        val formattedEnergy = when {
            trimmedEnergy.isEmpty() -> ""
            HAS_ENERGY_UNIT_REGEX.containsMatchIn(trimmedEnergy) -> trimmedEnergy
            else -> "$trimmedEnergy $kcalLabel"
        }
        val trimmedUnit = unit?.trim().orEmpty()
        val formattedUnit = when (trimmedUnit.lowercase()) {
            "" -> ""
            "g", "г" -> "/ 100 $gramLabel"
            "ml", "мл" -> "/ 100 $mlLabel"
            else -> "/ $trimmedUnit"
        }
        return "$formattedEnergy $formattedUnit".trim()
    }

    fun parsePortionGrams(unitStr: String?): Double {
        if (unitStr.isNullOrBlank()) return 0.0
        val normalized = unitStr.replace("\u00a0", " ").replace(",", ".").trim()
        val cleaned = normalized.replace(DIGIT_SPACE_DIGIT_REGEX, "$1$2")

        // 1. Multiplier with paren: '2 x kus (150 g)' or '1 x balení (0.5 kg)'
        val multParen = MULT_PAREN_REGEX.find(cleaned)
        if (multParen != null) {
            val count = multParen.groupValues[1].toDoubleOrNull() ?: 1.0
            val amt = multParen.groupValues[2].toDoubleOrNull() ?: 0.0
            val unit = multParen.groupValues[3].lowercase()
            val scale = if (unit == "kg" || unit == "l") 1000.0 else 1.0
            return count * amt * scale
        }

        // 2. Paren only: 'kus (150 g)' or 'balení (0.5 kg)'
        val paren = PAREN_REGEX.find(cleaned)
        if (paren != null) {
            val amt = paren.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = paren.groupValues[2].lowercase()
            val scale = if (unit == "kg" || unit == "l") 1000.0 else 1.0
            return amt * scale
        }

        // 3. Multiplier: '150 x 1 g' or '2 x 100 g' or '0.5 x 1 kg'
        val mult = MULT_REGEX.find(cleaned)
        if (mult != null) {
            val count = mult.groupValues[1].toDoubleOrNull() ?: 1.0
            val amt = mult.groupValues[2].takeIf { it.isNotBlank() }?.toDoubleOrNull() ?: 1.0
            val unit = mult.groupValues[3].lowercase()
            val scale = if (unit == "kg" || unit == "l") 1000.0 else 1.0
            return count * amt * scale
        }

        // 4. Simple: '150 g' or '0.5 kg' or '200 ml'
        val simple = SIMPLE_REGEX.find(cleaned)
        if (simple != null) {
            val amt = simple.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = simple.groupValues[2].lowercase()
            val scale = if (unit == "kg" || unit == "l") 1000.0 else 1.0
            return amt * scale
        }

        return 0.0
    }
}
