package com.example.kthealthsync.ui.redesign

import android.app.DatePickerDialog
import android.content.DialogInterface
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.*
import com.example.kthealthsync.domain.model.DiaryEditResult
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.PersonalMealForm
import com.example.kthealthsync.domain.time.LocalCalendarDay
import com.example.kthealthsync.domain.time.dateLabel
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.domain.util.NutrientParser
import com.example.kthealthsync.ui.dashboard.DashboardViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RedesignEditFoodSheet(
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val timeOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }
    val parsedInit = remember(food.unit) { FoodPortionUtils.parseInitialAmountAndUnit(food.unit) }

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

    val initialPortionGrams = remember(food.unit) {
        val g = NutrientParser.parsePortionGrams(food.unit)
        if (g > 0.0) g else 100.0
    }
    var energyPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.energy) / initialPortionGrams * 100.0) }
    var proteinPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.protein) / initialPortionGrams * 100.0) }
    var carbsPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.carbohydrate) / initialPortionGrams * 100.0) }
    var fatPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.fat) / initialPortionGrams * 100.0) }
    var fiberPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.fiber) / initialPortionGrams * 100.0) }
    var sugarPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.sugar) / initialPortionGrams * 100.0) }
    var saltPer100 by remember { mutableDoubleStateOf(NutrientParser.parseNutrient(food.salt) / initialPortionGrams * 100.0) }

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

    val initialCustomPortion = remember(food.unit) { FoodPortionUtils.resolveCustomFoodPortion(food.unit) }
    val initialCustomAmount = initialCustomPortion.second

    fun recalculateStandardMacros(amt: Double, mult: Double) {
        val safeAmt = amt.coerceAtLeast(0.0)
        val effGrams = safeAmt * mult
        val scale = if (isCustomFood) safeAmt / initialCustomAmount else effGrams / 100.0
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
        if (field != "amount") hasCustomizedMacros = true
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
        if (activeEditingField != field) captureBaseline(field)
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
        if (opts.isEmpty()) throw IllegalStateException("Food form returned no unit options")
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
                    recalculateStandardMacros(matchedAmount, matchedOpt.multiplier ?: 1.0)
                }
            }
        }
    }

    LaunchedEffect(food) {
        if (isCustomFood) {
            val (baseUnitTitle, baseAmountVal) = initialCustomPortion
            unitOptions = listOf(FoodFormUnitOption(FoodPortionUtils.DEFAULT_GRAM_UNIT_GUID, baseUnitTitle, 1.0))
            selectedUnit = unitOptions.first()
            amountText = FoodPortionUtils.formatAmount(baseAmountVal)
            energyPer100 = initKcal
            proteinPer100 = initProt
            carbsPer100 = initCarbs
            fatPer100 = initFat
            fiberPer100 = initFiber
            sugarPer100 = initSugar
            saltPer100 = initSalt
            isLoadingOptions = false
            return@LaunchedEffect
        }

        if (rawCandidateGuid.isNotBlank() || isPersonalMealCandidate) {
            try {
                val isMeal = isPersonalMealCandidate || viewModel.isPersonalMeal(food)
                if (isMeal) {
                    try {
                        val mealGuid = food.guidRecipe?.takeIf { it.isNotBlank() }
                            ?: viewModel.getPersonalMealGuid(food)
                            ?: rawCandidateGuid
                        val form = viewModel.getPersonalMealForm(mealGuid)
                        personalMealForm = form
                        unitOptions = form.units
                        val (matchedOpt, matchedAmount) = FoodPortionUtils.matchPersonalMealUnitAndAmount(
                            foodUnit = food.unit,
                            form = form,
                            loggedKcal = initKcal
                        )
                        selectedUnit = matchedOpt
                        amountText = FoodPortionUtils.formatAmount(matchedAmount)
                    } catch (_: Exception) {
                        loadStandardFoodForm(rawCandidateGuid)
                    }
                } else {
                    loadStandardFoodForm(rawCandidateGuid)
                }
            } catch (_: Exception) {
                try {
                    val mealGuid = viewModel.getPersonalMealGuid(food) ?: rawCandidateGuid
                    val form = viewModel.getPersonalMealForm(mealGuid)
                    personalMealForm = form
                    unitOptions = form.units
                    val (matchedOpt, matchedAmount) = FoodPortionUtils.matchPersonalMealUnitAndAmount(
                        foodUnit = food.unit,
                        form = form,
                        loggedKcal = initKcal
                    )
                    selectedUnit = matchedOpt
                    amountText = FoodPortionUtils.formatAmount(matchedAmount)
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

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = RedesignColors.Card,
        contentColor = RedesignColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(RedesignColors.BorderStrong)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = QuickPortionLogic.stripEmojiPrefix(if (isClone) strings.cloneTitle else strings.editTitle),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isClone) RedesignColors.Success else RedesignColors.Mint
                    )
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = RedesignColors.TextPrimary,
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
                                        viewModel.setFoodFavorite(favGuid, !favNow)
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
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = RedesignColors.Mint
                            )
                        } else {
                            Icon(
                                imageVector = if (favNow) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (favNow) strings.removeFromFavorites else strings.addToFavorites,
                                tint = if (favNow) RedesignColors.StarGold else RedesignColors.TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isLoadingOptions) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RedesignColors.Mint)
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = RedesignColors.Danger, fontSize = 12.sp)
                    }

                    // 1. Unit chips (unless single custom unit)
                    if (unitOptions.size > 1) {
                        UnitChipSelector(
                            unitOptions = unitOptions,
                            selectedUnit = selectedUnit,
                            onSelectUnit = { opt ->
                                val prevUnit = selectedUnit
                                selectedUnit = opt
                                if (personalMealForm != null) {
                                    amountText = FoodPortionUtils.formatAmount(personalMealForm!!.suggestedAmount(opt))
                                } else if (amountText.isNotBlank()) {
                                    val converted = FoodPortionUtils.convertAmountOnUnitChange(
                                        currentAmount = FoodPortionUtils.parseNumberInput(amountText),
                                        oldUnit = prevUnit,
                                        newUnit = opt
                                    )
                                    if (converted != null && converted > 0.0) {
                                        amountText = FoodPortionUtils.formatAmount(converted)
                                        if (!hasCustomizedMacros) {
                                            recalculateStandardMacros(converted, opt.multiplier ?: 1.0)
                                        }
                                    }
                                }
                                activeEditingField = null
                            }
                        )
                    }

                    // 2. Amount stepper + adaptive presets
                    AmountStepperAndPresets(
                        amountText = amountText,
                        placeholderText = "100",
                        isError = amountText.isNotBlank() && !isAmountValid,
                        selectedUnit = selectedUnit,
                        onAmountTextChange = { onFieldChange("amount", it) },
                        onStepApply = { onFieldChange("amount", FoodPortionUtils.formatAmount(it)) }
                    )

                    // 3. Date selector chips
                    val today = LocalCalendarDay.current.date
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RedesignSectionLabel(
                            text = dateLabel(targetDate, today, strings),
                            trailing = {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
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
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, tint = RedesignColors.Mint, modifier = Modifier.size(14.dp))
                                    Text(strings.chooseAnotherDate, fontSize = 11.5.sp, color = RedesignColors.Mint)
                                }
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DateQuickChip(strings.dateThisDay, targetDate == currentDate) { targetDate = currentDate }
                            DateQuickChip(strings.dateToday, targetDate == today) {
                                targetDate = (context.applicationContext as NutriusApplication).calendar.refresh().date
                            }
                            DateQuickChip(strings.dateYesterday, targetDate == today.minusDays(1)) {
                                targetDate = (context.applicationContext as NutriusApplication).calendar.refresh().date.minusDays(1)
                            }
                        }
                    }

                    // 4. All 6 Meals grid
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RedesignSectionLabel(text = strings.mealTimeLabel)
                        MealGridSelector(
                            options = timeOptions,
                            selectedGuid = selectedTimeGuid,
                            onSelect = { selectedTimeGuid = it }
                        )
                    }

                    // 5. Macro Summary + Expandable Manual Macro Editor (proportional link toggle)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RedesignColors.Input,
                        border = BorderStroke(1.dp, RedesignColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${energyText.ifBlank { "0" }} ${strings.kcalUnit}",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RedesignColors.TextPrimary
                                        )
                                        if (hasCustomizedMacros || isCustomFood) {
                                            Surface(
                                                color = RedesignColors.MintBg,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = strings.customMacrosBadge,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = RedesignColors.Mint,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("${strings.proteinShort} ${proteinText.ifBlank { "0" }}g", fontSize = 12.sp, color = RedesignColors.Protein)
                                        Text("${strings.carbsShort} ${carbsText.ifBlank { "0" }}g", fontSize = 12.sp, color = RedesignColors.Carbs)
                                        Text("${strings.fatShort} ${fatText.ifBlank { "0" }}g", fontSize = 12.sp, color = RedesignColors.Fat)
                                        if (fiberText.isNotBlank() && fiberText != "0") {
                                            Text("${strings.fiberShort} ${fiberText}g", fontSize = 12.sp, color = RedesignColors.Fiber)
                                        }
                                    }
                                }

                                if (isMacroEditExpanded) {
                                    IconButton(
                                        onClick = {
                                            isLinked = !isLinked
                                            activeEditingField = null
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLinked) Icons.Default.Link else Icons.Default.LinkOff,
                                            contentDescription = if (isLinked) strings.proportionalLinked else strings.proportionalUnlinked,
                                            tint = if (isLinked) RedesignColors.Mint else RedesignColors.TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { isMacroEditExpanded = !isMacroEditExpanded }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = if (isMacroEditExpanded || hasCustomizedMacros) RedesignColors.Mint else RedesignColors.TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isMacroEditExpanded) strings.collapseNutritionLabel else strings.customizeNutritionLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isMacroEditExpanded || hasCustomizedMacros) RedesignColors.Mint else RedesignColors.TextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (isMacroEditExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isMacroEditExpanded || hasCustomizedMacros) RedesignColors.Mint else RedesignColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = isMacroEditExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MacroDecimalField(
                                        value = energyText,
                                        label = "${strings.energy} (${strings.kcalUnit})",
                                        isError = energyText.isNotBlank() && (energyVal == null || energyVal !in 0.0..maxVal),
                                        onValueChange = { onFieldChange("energy", it) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MacroDecimalField(
                                            value = proteinText,
                                            label = "${strings.proteinShort} (g)",
                                            isError = proteinText.isNotBlank() && (proteinVal == null || proteinVal !in 0.0..maxVal),
                                            onValueChange = { onFieldChange("protein", it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        MacroDecimalField(
                                            value = carbsText,
                                            label = "${strings.carbsShort} (g)",
                                            isError = carbsText.isNotBlank() && (carbsVal == null || carbsVal !in 0.0..maxVal),
                                            onValueChange = { onFieldChange("carbs", it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MacroDecimalField(
                                            value = fatText,
                                            label = "${strings.fatShort} (g)",
                                            isError = fatText.isNotBlank() && (fatVal == null || fatVal !in 0.0..maxVal),
                                            onValueChange = { onFieldChange("fat", it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        MacroDecimalField(
                                            value = fiberText,
                                            label = "${strings.fiberShort} (g)",
                                            isError = fiberText.isNotBlank() && (fiberVal == null || fiberVal !in 0.0..maxVal),
                                            onValueChange = { onFieldChange("fiber", it) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showMoreDetails = !showMoreDetails }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(strings.moreDetails, fontSize = 12.sp, color = RedesignColors.Mint)
                                        Icon(
                                            imageVector = if (showMoreDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = RedesignColors.Mint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    AnimatedVisibility(visible = showMoreDetails) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MacroDecimalField(
                                                value = sugarText,
                                                label = "${QuickPortionLogic.stripEmojiPrefix(strings.sugar)} (g)",
                                                isError = sugarText.isNotBlank() && (sugarVal == null || sugarVal !in 0.0..maxVal),
                                                onValueChange = { onFieldChange("sugar", it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            MacroDecimalField(
                                                value = saltText,
                                                label = "${QuickPortionLogic.stripEmojiPrefix(strings.salt)} (g)",
                                                isError = saltText.isNotBlank() && (saltVal == null || saltVal !in 0.0..maxVal),
                                                onValueChange = { onFieldChange("salt", it) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Footer: Delete (if edit) + Cancel + Primary Save/Clone
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isClone) {
                        FilledTonalIconButton(
                            onClick = { showDeleteConfirmation = true },
                            enabled = !isSubmitting,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = RedesignColors.DangerBg,
                                contentColor = RedesignColors.Danger
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, modifier = Modifier.size(20.dp))
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RedesignColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RedesignColors.TextSecondary),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(strings.cancel)
                    }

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
                                val displayUnit = QuickPortionLogic.formatDisplayUnit(finalAmount, unitTitle)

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
                                            if (success) onSuccess() else errorMsg = strings.cloneError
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
                                        if (success) onSuccess() else errorMsg = strings.cloneError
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
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isClone) RedesignColors.Success else RedesignColors.Mint,
                            contentColor = Color(0xFF061511)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF061511)
                            )
                        } else {
                            Text(
                                text = if (isClone) strings.cloneAction else strings.save,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (!isClone && showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = { Text(String.format(strings.deleteSingleConfirmText, title)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedesignColors.Danger)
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

@Composable
private fun DateQuickChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) RedesignColors.MintBg else RedesignColors.Input,
        border = BorderStroke(1.dp, if (selected) RedesignColors.MintBorder else RedesignColors.Border)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) RedesignColors.Mint else RedesignColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MacroDecimalField(
    value: String,
    label: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = RedesignColors.Card,
            unfocusedContainerColor = RedesignColors.Card,
            focusedBorderColor = RedesignColors.Mint,
            unfocusedBorderColor = RedesignColors.BorderStrong
        ),
        modifier = modifier
    )
}
