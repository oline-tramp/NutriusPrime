package com.example.kthealthsync.ui.dashboard

import android.app.DatePickerDialog
import android.content.DialogInterface
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.AddCustomFoodRequest
import com.example.kthealthsync.AddFoodRequest
import com.example.kthealthsync.FoodFormUnitOption
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.UnitOption
import com.example.kthealthsync.domain.model.DiaryEditResult
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.MealPortion
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.model.PersonalMealForm
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.domain.util.NutrientParser
import java.time.LocalDate
import com.example.kthealthsync.domain.time.LocalCalendarDay
import com.example.kthealthsync.domain.time.dateLabel
import com.example.kthealthsync.NutriusApplication
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditFoodDialog(
    food: Foodstuff,
    initialMealTimeId: String,
    currentDate: LocalDate,
    viewModel: DashboardViewModel,
    isClone: Boolean = false,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit,
    onDelete: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy") }

    val timeOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }

    val parsedInit = remember(food.unit) {
        FoodPortionUtils.parseInitialAmountAndUnit(food.unit)
    }

    var amountText by remember { mutableStateOf(parsedInit.amountText) }
    var selectedUnit by remember { mutableStateOf<FoodFormUnitOption?>(null) }
    var unitOptions by remember { mutableStateOf<List<FoodFormUnitOption>>(emptyList()) }
    var selectedTimeGuid by remember { mutableStateOf(initialMealTimeId) }
    var targetDate by remember { mutableStateOf(currentDate) }

    var isLoadingOptions by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needsOldEntryRemoval by remember { mutableStateOf(false) }

    if (needsOldEntryRemoval) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) onDismiss() },
            title = { Text(strings.saveError) },
            text = { Text(strings.editCleanupError) },
            confirmButton = {
                TextButton(enabled = !isSubmitting, onClick = {
                    isSubmitting = true
                    viewModel.deleteEntries(setOf(food.id.orEmpty())) { success ->
                        isSubmitting = false
                        if (success) onSuccess()
                    }
                }) { Text(strings.retry) }
            },
            dismissButton = {
                TextButton(enabled = !isSubmitting, onClick = onDismiss) { Text(strings.close) }
            }
        )
        return
    }

    // Macro density base per 100g (or per initial custom portion for custom foods)
    val initialPortionGrams = remember(food.unit) {
        val g = NutrientParser.parsePortionGrams(food.unit)
        if (g > 0.0) g else 100.0
    }
    var energyPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.energy) / initialPortionGrams * 100.0)
    }
    var proteinPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.protein) / initialPortionGrams * 100.0)
    }
    var carbsPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.carbohydrate) / initialPortionGrams * 100.0)
    }
    var fatPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.fat) / initialPortionGrams * 100.0)
    }
    var fiberPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.fiber) / initialPortionGrams * 100.0)
    }
    var sugarPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.sugar) / initialPortionGrams * 100.0)
    }
    var saltPer100 by remember {
        mutableDoubleStateOf(NutrientParser.parseNutrient(food.salt) / initialPortionGrams * 100.0)
    }

    val initKcal = remember(food.energy) { NutrientParser.parseNutrient(food.energy) }
    val initProt = remember(food.protein) { NutrientParser.parseNutrient(food.protein) }
    val initCarbs = remember(food.carbohydrate) { NutrientParser.parseNutrient(food.carbohydrate) }
    val initFat = remember(food.fat) { NutrientParser.parseNutrient(food.fat) }
    val initFiber = remember(food.fiber) { NutrientParser.parseNutrient(food.fiber) }
    val initSugar = remember(food.sugar) { NutrientParser.parseNutrient(food.sugar) }
    val initSalt = remember(food.salt) { NutrientParser.parseNutrient(food.salt) }
    val initWater = remember(food.water) { NutrientParser.parseNutrient(food.water) }

    var energyText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initKcal) ?: "0") }
    var proteinText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initProt) ?: "0") }
    var carbsText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initCarbs) ?: "0") }
    var fatText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initFat) ?: "0") }
    var fiberText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initFiber) ?: "0") }
    var sugarText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initSugar) ?: "0") }
    var saltText by remember { mutableStateOf(FoodPortionUtils.formatNonNegative(initSalt) ?: "0") }

    var isLinked by remember { mutableStateOf(true) }
    var hasCustomizedMacros by remember { mutableStateOf(false) }
    var showMoreDetails by remember { mutableStateOf(initSugar > 0.0 || initSalt > 0.0) }

    val isPersonalMealCandidate = food.isRecipe == true ||
            !food.components.isNullOrEmpty() ||
            !food.guidRecipe.isNullOrBlank() ||
            food.type == "meal" ||
            food.guidType == "meal"

    val rawCandidateGuid = food.guidRecipe?.takeIf { it.isNotBlank() }
        ?: (if (food.guidType != "meal") food.guidType else null)?.takeIf { it.isNotBlank() }
        ?: (if (food.guid != "meal") food.guid else null)?.takeIf { it.isNotBlank() }
        ?: ""

    val productGuid = rawCandidateGuid
    val isCustomFood = !isPersonalMealCandidate && (rawCandidateGuid.isBlank() || rawCandidateGuid == "0") && food.url.isNullOrBlank()
    var isMacroEditExpanded by remember(food) { mutableStateOf(isCustomFood) }
    var personalMealForm by remember { mutableStateOf<PersonalMealForm?>(null) }
    var isFavorite by remember(food) { mutableStateOf<Boolean?>(null) }
    var isTogglingFavorite by remember(food) { mutableStateOf(false) }
    var resolvedFavoriteGuid by remember(food) { mutableStateOf<String?>(null) }

    var activeEditingField by remember { mutableStateOf<String?>(null) }
    var baseAmount by remember { mutableStateOf<Double?>(null) }
    var baseEnergy by remember { mutableStateOf<Double?>(null) }
    var baseProtein by remember { mutableStateOf<Double?>(null) }
    var baseCarbs by remember { mutableStateOf<Double?>(null) }
    var baseFat by remember { mutableStateOf<Double?>(null) }
    var baseFiber by remember { mutableStateOf<Double?>(null) }
    var baseSugar by remember { mutableStateOf<Double?>(null) }
    var baseSalt by remember { mutableStateOf<Double?>(null) }

    val initialCustomAmount = remember(food.unit, parsedInit) {
        if (food.unit.isNullOrBlank()) 1.0 else parsedInit.amount.takeIf { it > 0.0 } ?: 1.0
    }

    fun recalculateStandardMacros(amt: Double, mult: Double) {
        val safeAmt = amt.coerceAtLeast(0.0)
        val effGrams = safeAmt * mult
        val scale = if (isCustomFood) {
            safeAmt / initialCustomAmount
        } else {
            effGrams / 100.0
        }
        energyText = FoodPortionUtils.formatNonNegative(energyPer100 * scale) ?: "0"
        proteinText = FoodPortionUtils.formatNonNegative(proteinPer100 * scale) ?: "0"
        carbsText = FoodPortionUtils.formatNonNegative(carbsPer100 * scale) ?: "0"
        fatText = FoodPortionUtils.formatNonNegative(fatPer100 * scale) ?: "0"
        fiberText = FoodPortionUtils.formatNonNegative(fiberPer100 * scale) ?: "0"
        sugarText = FoodPortionUtils.formatNonNegative(sugarPer100 * scale) ?: "0"
        saltText = FoodPortionUtils.formatNonNegative(saltPer100 * scale) ?: "0"
    }

    fun captureBaseline(field: String) {
        val candidate = when (field) {
            "amount" -> FoodPortionUtils.parseNumberInput(amountText)
            "energy" -> FoodPortionUtils.parseNumberInput(energyText)
            "protein" -> FoodPortionUtils.parseNumberInput(proteinText)
            "carbs" -> FoodPortionUtils.parseNumberInput(carbsText)
            "fat" -> FoodPortionUtils.parseNumberInput(fatText)
            "fiber" -> FoodPortionUtils.parseNumberInput(fiberText)
            "sugar" -> FoodPortionUtils.parseNumberInput(sugarText)
            "salt" -> FoodPortionUtils.parseNumberInput(saltText)
            else -> null
        }
        activeEditingField = field
        // Only overwrite the proportional baseline when the active field has a positive reference value
        if (candidate != null && candidate > 0.0) {
            baseAmount = FoodPortionUtils.parseNumberInput(amountText)
            baseEnergy = FoodPortionUtils.parseNumberInput(energyText)
            baseProtein = FoodPortionUtils.parseNumberInput(proteinText)
            baseCarbs = FoodPortionUtils.parseNumberInput(carbsText)
            baseFat = FoodPortionUtils.parseNumberInput(fatText)
            baseFiber = FoodPortionUtils.parseNumberInput(fiberText)
            baseSugar = FoodPortionUtils.parseNumberInput(sugarText)
            baseSalt = FoodPortionUtils.parseNumberInput(saltText)
        }
    }

    fun onFieldChange(field: String, newText: String) {
        errorMsg = null
        if (field != "amount") {
            hasCustomizedMacros = true
        }

        when (field) {
            "amount" -> amountText = newText
            "energy" -> energyText = newText
            "protein" -> proteinText = newText
            "carbs" -> carbsText = newText
            "fat" -> fatText = newText
            "fiber" -> fiberText = newText
            "sugar" -> sugarText = newText
            "salt" -> saltText = newText
        }

        if (!isLinked) return

        // For non-customized standard/custom foods, compute directly from base density to prevent 0/rounding drift
        if (field == "amount" && !hasCustomizedMacros && personalMealForm == null) {
            val newAmt = FoodPortionUtils.parseNumberInput(newText)
            val mult = selectedUnit?.multiplier ?: 1.0
            if (newAmt != null && newAmt >= 0.0) {
                recalculateStandardMacros(newAmt, mult)
            } else if (newText.isBlank()) {
                recalculateStandardMacros(0.0, mult)
            }
            return
        }

        if (activeEditingField != field) {
            captureBaseline(field)
        }

        val newNum = FoodPortionUtils.parseNumberInput(newText)
        val baseNum = when (field) {
            "amount" -> baseAmount
            "energy" -> baseEnergy
            "protein" -> baseProtein
            "carbs" -> baseCarbs
            "fat" -> baseFat
            "fiber" -> baseFiber
            "sugar" -> baseSugar
            "salt" -> baseSalt
            else -> null
        }

        if (newNum != null && newNum >= 0.0 && baseNum != null && baseNum > 0.0) {
            val ratio = newNum / baseNum
            if (field != "amount") baseAmount?.let { amountText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "energy") baseEnergy?.let { energyText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "protein") baseProtein?.let { proteinText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "carbs") baseCarbs?.let { carbsText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "fat") baseFat?.let { fatText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "fiber") baseFiber?.let { fiberText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "sugar") baseSugar?.let { sugarText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
            if (field != "salt") baseSalt?.let { saltText = FoodPortionUtils.formatNonNegative(it * ratio) ?: "" }
        }
    }

    suspend fun loadStandardFoodForm(guid: String) {
        val res = viewModel.getFoodForm(guid)
        val opts = res.data?.unitOptions ?: emptyList()
        if (opts.isEmpty()) {
            throw IllegalStateException("Food form returned no unit options")
        }
        unitOptions = opts
        resolvedFavoriteGuid = res.data?.guid?.takeIf { it.isNotBlank() && it != "0" }
            ?: guid.takeIf { it.isNotBlank() && it != "0" }
        isFavorite = res.data?.favorite ?: false

        val (matchedOpt, matchedAmount) = FoodPortionUtils.matchUnitOption(
            parsed = parsedInit,
            rawUnitStr = food.unit,
            options = opts
        )
        selectedUnit = matchedOpt
        amountText = FoodPortionUtils.formatAmount(matchedAmount)

        // Refine per-100g density from matched unit & actual effective grams
        val matchedEffGrams = matchedAmount * (matchedOpt.multiplier ?: 1.0)
        if (matchedEffGrams > 0.0) {
            energyPer100 = initKcal / matchedEffGrams * 100.0
            proteinPer100 = initProt / matchedEffGrams * 100.0
            carbsPer100 = initCarbs / matchedEffGrams * 100.0
            fatPer100 = initFat / matchedEffGrams * 100.0
            fiberPer100 = initFiber / matchedEffGrams * 100.0
            sugarPer100 = initSugar / matchedEffGrams * 100.0
            saltPer100 = initSalt / matchedEffGrams * 100.0
        }

        if (!food.url.isNullOrBlank()) {
            val macros = viewModel.getFoodMacros(food.url, res.data?.url)
            if (macros.isNotEmpty()) {
                macros["energie"]?.let { energyPer100 = it }
                macros["bílkoviny"]?.let { proteinPer100 = it }
                macros["sacharidy"]?.let { carbsPer100 = it }
                macros["tuky"]?.let { fatPer100 = it }
                macros["vláknina"]?.let { fiberPer100 = it }
                macros["cukry"]?.let { sugarPer100 = it }
                macros["sůl"]?.let { saltPer100 = it }

                if (!hasCustomizedMacros) {
                    val mult = matchedOpt.multiplier ?: 1.0
                    recalculateStandardMacros(matchedAmount, mult)
                }
            }
        }
    }

    LaunchedEffect(food) {
        if (isCustomFood) {
            val baseUnitTitle = parsedInit.unitHint?.takeIf { it.isNotBlank() } ?: "1 porce"
            unitOptions = listOf(
                FoodFormUnitOption(FoodPortionUtils.DEFAULT_GRAM_UNIT_GUID, baseUnitTitle, 1.0)
            )
            selectedUnit = unitOptions.first()
            amountText = if (food.unit.isNullOrBlank()) "1" else parsedInit.amountText
            energyPer100 = initKcal
            proteinPer100 = initProt
            carbsPer100 = initCarbs
            fatPer100 = initFat
            fiberPer100 = initFiber
            sugarPer100 = initSugar
            saltPer100 = initSalt
            if (!hasCustomizedMacros) {
                energyText = FoodPortionUtils.formatNonNegative(initKcal) ?: "0"
                proteinText = FoodPortionUtils.formatNonNegative(initProt) ?: "0"
                carbsText = FoodPortionUtils.formatNonNegative(initCarbs) ?: "0"
                fatText = FoodPortionUtils.formatNonNegative(initFat) ?: "0"
                fiberText = FoodPortionUtils.formatNonNegative(initFiber) ?: "0"
                sugarText = FoodPortionUtils.formatNonNegative(initSugar) ?: "0"
                saltText = FoodPortionUtils.formatNonNegative(initSalt) ?: "0"
            }
            isLoadingOptions = false
            return@LaunchedEffect
        }

        val candidateGuid = rawCandidateGuid

        if (candidateGuid.isNotBlank() || isPersonalMealCandidate) {
            try {
                val isMeal = isPersonalMealCandidate || viewModel.isPersonalMeal(food)
                if (isMeal) {
                    try {
                        val mealGuid = food.guidRecipe?.takeIf { it.isNotBlank() }
                            ?: viewModel.getPersonalMealGuid(food)
                            ?: candidateGuid
                        val form = viewModel.getPersonalMealForm(mealGuid)
                        personalMealForm = form
                        unitOptions = form.units

                        val matchedOpt = if (!food.unit.isNullOrBlank()) {
                            val unitLower = food.unit.lowercase()
                            when {
                                unitLower.contains("%") -> form.units.find { it.multiplier == -1.0 }
                                unitLower.contains("porce") || unitLower.contains("porc") || unitLower.contains("portion") ->
                                    form.units.find { it.multiplier == -2.0 }
                                unitLower.contains("g") -> form.units.find { it.multiplier == 1.0 } ?: form.units.find { it.multiplier != null && it.multiplier > 0 }
                                else -> null
                            }
                        } else null

                        selectedUnit = matchedOpt ?: form.defaultUnit

                        if (amountText.isBlank() || (food.unit.isNullOrBlank() && amountText == "100")) {
                            amountText = FoodPortionUtils.formatAmount(form.defaultAmount)
                        }
                    } catch (e: Exception) {
                        loadStandardFoodForm(candidateGuid)
                    }
                } else {
                    loadStandardFoodForm(candidateGuid)
                }
            } catch (e: Exception) {
                // If standard food form failed or had no units, attempt personal meal form:
                try {
                    val mealGuid = viewModel.getPersonalMealGuid(food) ?: candidateGuid
                    val form = viewModel.getPersonalMealForm(mealGuid)
                    personalMealForm = form
                    unitOptions = form.units
                    selectedUnit = form.defaultUnit
                    if (amountText.isBlank() || (food.unit.isNullOrBlank() && amountText == "100")) {
                        amountText = FoodPortionUtils.formatAmount(form.defaultAmount)
                    }
                } catch (_: Exception) {
                    unitOptions = listOf(
                        FoodFormUnitOption(FoodPortionUtils.DEFAULT_GRAM_UNIT_GUID, "1 g", 1.0),
                        FoodFormUnitOption("100g", "100 g", 100.0)
                    )
                    val (matchedOpt, matchedAmount) = FoodPortionUtils.matchUnitOption(
                        parsed = parsedInit,
                        rawUnitStr = food.unit,
                        options = unitOptions
                    )
                    selectedUnit = matchedOpt
                    amountText = FoodPortionUtils.formatAmount(matchedAmount)
                }
            } finally {
                isLoadingOptions = false
            }
        } else {
            isLoadingOptions = false
        }
    }

    val title = food.title ?: food.name ?: food.nazev ?: strings.editTitle

    // Calculate current preview nutrition based on user input
    val currentAmountVal = FoodPortionUtils.parseNumberInput(amountText) ?: 0.0

    val currentMealPortion = remember(personalMealForm, selectedUnit, currentAmountVal, targetDate, selectedTimeGuid) {
        if (personalMealForm != null && selectedUnit != null && currentAmountVal > 0) {
            runCatching {
                personalMealForm!!.portion(
                    selectedUnit!!.id ?: "",
                    currentAmountVal,
                    targetDate.format(formatter),
                    selectedTimeGuid
                )
            }.getOrNull()
        } else null
    }

    LaunchedEffect(currentMealPortion) {
        if (!hasCustomizedMacros && currentMealPortion != null) {
            energyText = FoodPortionUtils.formatNonNegative(currentMealPortion.kcal) ?: "0"
            proteinText = FoodPortionUtils.formatNonNegative(currentMealPortion.protein) ?: "0"
            carbsText = FoodPortionUtils.formatNonNegative(currentMealPortion.carbs) ?: "0"
            fatText = FoodPortionUtils.formatNonNegative(currentMealPortion.fat) ?: "0"
            fiberText = FoodPortionUtils.formatNonNegative(currentMealPortion.fiber) ?: "0"
            val ratio = if (initKcal > 0) currentMealPortion.kcal / initKcal else 1.0
            sugarText = FoodPortionUtils.formatNonNegative(initSugar * ratio) ?: "0"
            saltText = FoodPortionUtils.formatNonNegative(initSalt * ratio) ?: "0"
        }
    }

    val maxVal = FoodPortionUtils.MAX_REASONABLE_AMOUNT
    val parsedAmount = FoodPortionUtils.parseNumberInput(amountText)
    val isAmountValid = parsedAmount != null && parsedAmount > 0.0 && parsedAmount <= maxVal

    val energyVal = FoodPortionUtils.parseNumberInput(energyText)
    val proteinVal = FoodPortionUtils.parseNumberInput(proteinText)
    val carbsVal = FoodPortionUtils.parseNumberInput(carbsText)
    val fatVal = FoodPortionUtils.parseNumberInput(fatText)
    val fiberVal = FoodPortionUtils.parseNumberInput(fiberText)
    val sugarVal = FoodPortionUtils.parseNumberInput(sugarText)
    val saltVal = FoodPortionUtils.parseNumberInput(saltText)

    val shouldSaveAsCustomNow = isCustomFood || hasCustomizedMacros
    val areMacrosValid = !shouldSaveAsCustomNow || (
            energyVal != null && energyVal in 0.0..maxVal &&
            proteinVal != null && proteinVal in 0.0..maxVal &&
            carbsVal != null && carbsVal in 0.0..maxVal &&
            fatVal != null && fatVal in 0.0..maxVal &&
            (fiberText.isBlank() || (fiberVal != null && fiberVal in 0.0..maxVal)) &&
            (sugarText.isBlank() || (sugarVal != null && sugarVal in 0.0..maxVal)) &&
            (saltText.isBlank() || (saltVal != null && saltVal in 0.0..maxVal))
    )

    val canToggleFavorite = !isLoadingOptions &&
        !isCustomFood &&
        personalMealForm == null &&
        resolvedFavoriteGuid != null &&
        isFavorite != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isClone) strings.cloneTitle else strings.editTitle,
                        fontSize = 13.sp,
                        color = if (isClone) Color(0xFF81C784) else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canToggleFavorite) {
                    val favGuid = resolvedFavoriteGuid!!
                    val favNow = isFavorite == true
                    IconButton(
                        onClick = {
                            if (!isTogglingFavorite) {
                                coroutineScope.launch {
                                    isTogglingFavorite = true
                                    try {
                                        val targetFav = !favNow
                                        viewModel.setFoodFavorite(favGuid, targetFav)
                                            .onSuccess { nowFav ->
                                                isFavorite = nowFav
                                                Toast.makeText(
                                                    context,
                                                    if (nowFav) strings.addedToFavorites else strings.removedFromFavorites,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, strings.favoriteUpdateError, Toast.LENGTH_SHORT).show()
                                            }
                                    } finally {
                                        isTogglingFavorite = false
                                    }
                                }
                            }
                        },
                        enabled = !isTogglingFavorite
                    ) {
                        if (isTogglingFavorite) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (favNow) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (favNow) strings.removeFromFavorites else strings.addToFavorites,
                                tint = if (favNow) Color(0xFFFFC107) else Color(0xFF888888)
                            )
                        }
                    }
                }
            }
        },
        text = {
            if (isLoadingOptions) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }

                    // Amount and Unit Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Amount TextField
                        Column(modifier = Modifier.weight(0.45f)) {
                            Text(
                                text = strings.amountLabel,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                            )
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { onFieldChange("amount", it) },
                                isError = amountText.isNotBlank() && !isAmountValid,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Unit Dropdown
                        var unitExpanded by remember { mutableStateOf(false) }
                        Column(modifier = Modifier.weight(0.55f)) {
                            Text(
                                text = strings.unitLabel,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                            )
                            ExposedDropdownMenuBox(
                                expanded = unitExpanded,
                                onExpandedChange = { unitExpanded = !unitExpanded }
                            ) {
                                OutlinedTextField(
                                    readOnly = true,
                                    value = selectedUnit?.title ?: "1 g",
                                    onValueChange = {},
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                    singleLine = true,
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = unitExpanded,
                                    onDismissRequest = { unitExpanded = false }
                                ) {
                                    unitOptions.forEach { opt ->
                                        DropdownMenuItem(
                                            text = { Text(opt.title ?: "") },
                                            onClick = {
                                                val previousUnit = selectedUnit
                                                selectedUnit = opt
                                                unitExpanded = false
                                                activeEditingField = null
                                                if (personalMealForm != null) {
                                                    amountText = FoodPortionUtils.formatAmount(personalMealForm!!.suggestedAmount(opt))
                                                } else {
                                                    val converted = FoodPortionUtils.convertAmountOnUnitChange(
                                                        currentAmount = FoodPortionUtils.parseNumberInput(amountText),
                                                        oldUnit = previousUnit,
                                                        newUnit = opt
                                                    )
                                                    val effectiveAmount = if (converted != null && converted > 0.0) {
                                                        amountText = FoodPortionUtils.formatAmount(converted)
                                                        converted
                                                    } else {
                                                        FoodPortionUtils.parseNumberInput(amountText) ?: 1.0
                                                    }
                                                    if (!hasCustomizedMacros) {
                                                        recalculateStandardMacros(effectiveAmount, opt.multiplier ?: 1.0)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Meal Time Dropdown
                    var mealExpanded by remember { mutableStateOf(false) }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.mealTimeLabel,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                        ExposedDropdownMenuBox(
                            expanded = mealExpanded,
                            onExpandedChange = { mealExpanded = !mealExpanded }
                        ) {
                            OutlinedTextField(
                                readOnly = true,
                                value = timeOptions.find { it.first == selectedTimeGuid }?.second ?: "",
                                onValueChange = {},
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mealExpanded) },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = mealExpanded,
                                onDismissRequest = { mealExpanded = false }
                            ) {
                                timeOptions.forEach { (guid, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            selectedTimeGuid = guid
                                            mealExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Date Selection Chips
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = dateLabel(targetDate, LocalCalendarDay.current.date, strings),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FilterChip(
                                selected = targetDate == currentDate,
                                onClick = { targetDate = currentDate },
                                label = { Text(strings.dateThisDay, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                            FilterChip(
                                selected = targetDate == LocalCalendarDay.current.date,
                                onClick = { targetDate = (context.applicationContext as NutriusApplication).calendar.refresh().date },
                                label = { Text(strings.dateToday, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                            FilterChip(
                                selected = targetDate == LocalCalendarDay.current.date.minusDays(1),
                                onClick = { targetDate = (context.applicationContext as NutriusApplication).calendar.refresh().date.minusDays(1) },
                                label = { Text(strings.dateYesterday, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                        }

                        TextButton(
                            onClick = {
                                val dialog = DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        targetDate = LocalDate.of(year, month + 1, dayOfMonth)
                                    },
                                    targetDate.year,
                                    targetDate.monthValue - 1,
                                    targetDate.dayOfMonth
                                )
                                dialog.setButton(DialogInterface.BUTTON_NEUTRAL, strings.dateToday) { _, _ ->
                                    targetDate = (context.applicationContext as NutriusApplication).calendar.refresh().date
                                }
                                dialog.show()
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.chooseAnotherDate, fontSize = 12.sp)
                        }
                    }

                    // Nutrition Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF262626)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Text(
                                        text = strings.portionTotal.substringBefore("|").trim(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.LightGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasCustomizedMacros || isCustomFood) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = strings.customMacrosBadge,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                if (isMacroEditExpanded) {
                                    IconButton(
                                        onClick = {
                                            isLinked = !isLinked
                                            activeEditingField = null
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLinked) Icons.Default.Link else Icons.Default.LinkOff,
                                            contentDescription = if (isLinked) strings.proportionalLinked else strings.proportionalUnlinked,
                                            tint = if (isLinked) MaterialTheme.colorScheme.primary else Color(0xFFAAAAAA),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Compact Nutrition Summary Preview — wraps cleanly for large / decimal values
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${energyText.ifBlank { "0" }} ${strings.kcalUnit}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${strings.proteinShort}: ${proteinText.ifBlank { "0" }}g",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64B5F6),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "${strings.carbsShort}: ${carbsText.ifBlank { "0" }}g",
                                        fontSize = 12.sp,
                                        color = Color(0xFFFFD54F),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "${strings.fatShort}: ${fatText.ifBlank { "0" }}g",
                                        fontSize = 12.sp,
                                        color = Color(0xFFFF8A65),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (fiberText.isNotBlank() && fiberText != "0") {
                                        Text(
                                            text = "${strings.fiberShort}: ${fiberText}g",
                                            fontSize = 12.sp,
                                            color = Color(0xFF81C784),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Spoiler trigger to customize macros
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isMacroEditExpanded = !isMacroEditExpanded }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = if (isMacroEditExpanded || hasCustomizedMacros) MaterialTheme.colorScheme.primary else Color.Gray,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isMacroEditExpanded) strings.collapseNutritionLabel else strings.customizeNutritionLabel,
                                        fontSize = 12.sp,
                                        color = if (isMacroEditExpanded || hasCustomizedMacros) MaterialTheme.colorScheme.primary else Color.Gray,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = if (isMacroEditExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isMacroEditExpanded || hasCustomizedMacros) MaterialTheme.colorScheme.primary else Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = isMacroEditExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Energy (kcal)
                                    OutlinedTextField(
                                        value = energyText,
                                        onValueChange = { onFieldChange("energy", it) },
                                        label = { Text("${strings.energy} (${strings.kcalUnit})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        isError = energyText.isNotBlank() && (energyVal == null || energyVal !in 0.0..maxVal),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // 2-column grid for macros so large / non-round numbers never clip
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = proteinText,
                                            onValueChange = { onFieldChange("protein", it) },
                                            label = { Text("${strings.proteinShort} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            isError = proteinText.isNotBlank() && (proteinVal == null || proteinVal !in 0.0..maxVal),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = carbsText,
                                            onValueChange = { onFieldChange("carbs", it) },
                                            label = { Text("${strings.carbsShort} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            isError = carbsText.isNotBlank() && (carbsVal == null || carbsVal !in 0.0..maxVal),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = fatText,
                                            onValueChange = { onFieldChange("fat", it) },
                                            label = { Text("${strings.fatShort} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            isError = fatText.isNotBlank() && (fatVal == null || fatVal !in 0.0..maxVal),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = fiberText,
                                            onValueChange = { onFieldChange("fiber", it) },
                                            label = { Text("${strings.fiberShort} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            isError = fiberText.isNotBlank() && (fiberVal == null || fiberVal !in 0.0..maxVal),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // More details expander (Sugar, Salt)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showMoreDetails = !showMoreDetails }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            strings.moreDetails,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = if (showMoreDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = showMoreDetails) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = sugarText,
                                                onValueChange = { onFieldChange("sugar", it) },
                                                label = { Text("${strings.sugar} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                isError = sugarText.isNotBlank() && (sugarVal == null || sugarVal !in 0.0..maxVal),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = saltText,
                                                onValueChange = { onFieldChange("salt", it) },
                                                label = { Text("${strings.salt} (g)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                isError = saltText.isNotBlank() && (saltVal == null || saltVal !in 0.0..maxVal),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalAmount = FoodPortionUtils.parseNumberInput(amountText)
                    if (finalAmount == null || finalAmount <= 0.0 || finalAmount > maxVal) {
                        errorMsg = strings.invalidAmountError
                        return@Button
                    }
                    if (!isClone && food.id.isNullOrBlank()) {
                        errorMsg = strings.idNotFoundError
                        return@Button
                    }
                    val shouldSaveAsCustom = isCustomFood || hasCustomizedMacros
                    if (shouldSaveAsCustom && !areMacrosValid) {
                        errorMsg = strings.invalidAmountError
                        return@Button
                    }
                    if (!isCustomFood && !hasCustomizedMacros && personalMealForm == null && productGuid.isBlank()) {
                        errorMsg = strings.idNotFoundError
                        return@Button
                    }

                    isSubmitting = true
                    errorMsg = null

                    coroutineScope.launch {
                        val unitGuid = selectedUnit?.id ?: FoodPortionUtils.DEFAULT_GRAM_UNIT_GUID
                        val unitMult = selectedUnit?.multiplier ?: 1.0
                        val unitTitle = selectedUnit?.title ?: "1 g"
                        val formattedDate = targetDate.format(formatter)

                        val amountFormatted = FoodPortionUtils.formatAmount(finalAmount)

                        val displayUnit = if (unitTitle.equals("1 g", ignoreCase = true)) {
                            "$amountFormatted g"
                        } else if (unitTitle.equals("1 ml", ignoreCase = true)) {
                            "$amountFormatted ml"
                        } else if (unitTitle.startsWith("1 ") && unitTitle.length > 2) {
                            "$amountFormatted ${unitTitle.substring(2)}"
                        } else {
                            "$amountFormatted x $unitTitle"
                        }

                        val optimisticFood = food.copy(
                            title = title,
                            unit = displayUnit,
                            energy = if (energyText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(energyVal) ?: "0"} kcal" else food.energy,
                            protein = if (proteinText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(proteinVal) ?: "0"} g" else food.protein,
                            carbohydrate = if (carbsText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(carbsVal) ?: "0"} g" else food.carbohydrate,
                            fat = if (fatText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(fatVal) ?: "0"} g" else food.fat,
                            fiber = if (fiberText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(fiberVal) ?: "0"} g" else food.fiber,
                            sugar = if (sugarText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(sugarVal) ?: "0"} g" else food.sugar,
                            salt = if (saltText.isNotBlank()) "${FoodPortionUtils.formatNonNegative(saltVal) ?: "0"} g" else food.salt
                        )

                        if (personalMealForm != null && currentMealPortion != null && !hasCustomizedMacros) {
                            if (isClone) {
                                viewModel.addPersonalMeal(currentMealPortion.request) { success ->
                                    isSubmitting = false
                                    if (success) {
                                        onSuccess()
                                    } else {
                                        errorMsg = strings.cloneError
                                    }
                                }
                            } else {
                                viewModel.editPersonalMealEntry(
                                    oldEntryId = food.id ?: "",
                                    request = currentMealPortion.request,
                                    targetTimeId = selectedTimeGuid,
                                    targetDateStr = formattedDate,
                                    updatedFood = optimisticFood
                                ) { result ->
                                    isSubmitting = false
                                    when (result) {
                                        DiaryEditResult.SUCCESS -> onSuccess()
                                        DiaryEditResult.ADD_FAILED -> errorMsg = strings.saveError
                                        DiaryEditResult.DELETE_FAILED -> needsOldEntryRemoval = true
                                    }
                                }
                            }
                            return@launch
                        }

                        if (shouldSaveAsCustom) {
                            val waterRatio = if (isCustomFood) {
                                finalAmount / initialCustomAmount
                            } else {
                                val currentGrams = finalAmount * unitMult
                                if (initialPortionGrams > 0.0) currentGrams / initialPortionGrams else 1.0
                            }
                            val customRequest = AddCustomFoodRequest(
                                guid = "0",
                                title = title,
                                diaryTimeGuid = selectedTimeGuid,
                                date = formattedDate,
                                energy = FoodPortionUtils.formatNonNegative(energyVal) ?: "0",
                                energyUnit = "kcal",
                                detailValues = true,
                                protein = FoodPortionUtils.formatNonNegative(proteinVal) ?: "0",
                                carbohydrate = FoodPortionUtils.formatNonNegative(carbsVal) ?: "0",
                                fat = FoodPortionUtils.formatNonNegative(fatVal) ?: "0",
                                fiber = FoodPortionUtils.formatOptionalPositive(fiberVal),
                                sugar = FoodPortionUtils.formatOptionalPositive(sugarVal),
                                salt = FoodPortionUtils.formatOptionalPositive(saltVal),
                                water = FoodPortionUtils.formatOptionalPositive(initWater * waterRatio)
                            )
                            if (isClone) {
                                viewModel.addCustomFood(customRequest) { success ->
                                    isSubmitting = false
                                    if (success) onSuccess() else errorMsg = strings.cloneError
                                }
                            } else {
                                viewModel.editCustomFoodEntry(
                                    oldEntryId = food.id ?: "",
                                    request = customRequest,
                                    updatedFood = optimisticFood
                                ) { result ->
                                    isSubmitting = false
                                    when (result) {
                                        DiaryEditResult.SUCCESS -> onSuccess()
                                        DiaryEditResult.ADD_FAILED -> errorMsg = strings.saveError
                                        DiaryEditResult.DELETE_FAILED -> needsOldEntryRemoval = true
                                    }
                                }
                            }
                            return@launch
                        }

                        val request = AddFoodRequest(
                            guid = productGuid,
                            title = title,
                            url = food.url ?: "",
                            date = formattedDate,
                            multiplier = amountFormatted,
                            diaryTimeGuid = selectedTimeGuid,
                            unitGuid = unitGuid,
                            unitOptions = listOf(UnitOption(unitGuid, unitTitle, unitMult))
                        )

                        if (isClone) {
                            viewModel.addFoodEntry(request = request) { success ->
                                isSubmitting = false
                                if (success) {
                                    onSuccess()
                                } else {
                                    errorMsg = strings.cloneError
                                }
                            }
                        } else {
                            viewModel.editFoodEntry(
                                oldEntryId = food.id ?: "",
                                request = request,
                                currentMealTimeId = initialMealTimeId,
                                currentDate = currentDate.format(formatter),
                                updatedFood = optimisticFood
                            ) { result ->
                                isSubmitting = false
                                when (result) {
                                    DiaryEditResult.SUCCESS -> onSuccess()
                                    DiaryEditResult.ADD_FAILED -> errorMsg = strings.saveError
                                    DiaryEditResult.DELETE_FAILED -> needsOldEntryRemoval = true
                                }
                            }
                        }
                    }
                },
                enabled = !isLoadingOptions && !isSubmitting && isAmountValid && areMacrosValid && (personalMealForm == null || currentMealPortion != null),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isClone) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                    contentColor = if (isClone) Color.White else Color.Black
                )
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = if (isClone) Color.White else Color.Black
                    )
                } else {
                    Text(if (isClone) strings.cloneAction else strings.save, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (isClone) {
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel, color = Color.LightGray)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showDeleteConfirmation = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = strings.deleteAction,
                            tint = Color(0xFFEF5350),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancel, color = Color.LightGray)
                    }
                }
            }
        }
    )

    if (!isClone && showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = {
                val displayName = food.title ?: food.name ?: food.nazev ?: strings.unnamedFood
                Text(String.format(strings.deleteSingleConfirmText, displayName))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                ) {
                    Text(strings.deleteAction, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
