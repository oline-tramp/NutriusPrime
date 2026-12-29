package com.example.kthealthsync.ui.redesign

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.*
import com.example.kthealthsync.domain.draft.DraftPortion
import com.example.kthealthsync.domain.draft.FoodDraftParser
import com.example.kthealthsync.domain.model.AddedFoodInfo
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.model.PersonalMealForm
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.ui.search.SearchViewModel
import com.example.kthealthsync.ui.search.components.CircularImpactIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RedesignAddFoodSheet(
    item: AutocompleteResponseItem,
    date: String,
    initialMealTimeGuid: String? = null,
    draftPortion: DraftPortion? = null,
    fromDraft: Boolean = false,
    currentKcal: Double,
    currentProtein: Double,
    currentCarbs: Double,
    currentFat: Double,
    currentFiber: Double,
    currentSugar: Double,
    currentSalt: Double,
    nutrientGoals: NutrientGoals,
    viewModel: SearchViewModel,
    stagedPlateCount: Int = 0,
    onDismiss: () -> Unit,
    onAddToPlate: ((StagedPlateItem, mealTimeGuid: String) -> Unit)? = null,
    onAddAndLogPlate: ((StagedPlateItem, mealTimeGuid: String) -> Unit)? = null,
    onSuccess: (AddedFoodInfo) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val timeOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }
    val lastPortion = remember(item.id) { item.id?.let { viewModel.getLastFoodPortion(it) } }

    var unitOptions by remember { mutableStateOf<List<FoodFormUnitOption>>(emptyList()) }
    var selectedUnit by remember { mutableStateOf<FoodFormUnitOption?>(null) }
    var amountText by remember { mutableStateOf("") }
    var draftHint by remember { mutableStateOf<String?>(null) }
    var actualDefaultBaseAmount by remember { mutableStateOf(100.0) }
    var selectedTimeGuid by remember(date, initialMealTimeGuid) {
        mutableStateOf(initialMealTimeGuid ?: MealTimeUtils.getDefaultMealTimeGuid(date, timeOptions))
    }

    val isPersonalMeal = item.clazz == "meal"
    val canFavorite = !isPersonalMeal && item.canToggleFavorite()
    var isFavorite by remember(item.id) { mutableStateOf(item.favorite == true) }
    var userToggledFavorite by remember(item.id) { mutableStateOf(false) }
    val togglingFavoriteIds by viewModel.togglingFavoriteIds.collectAsState()
    val isTogglingFavorite = item.id != null && item.id in togglingFavoriteIds

    var personalMealForm by remember(item.id) { mutableStateOf<PersonalMealForm?>(null) }
    var isLoadingOptions by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var proteinPer100 by remember { mutableDoubleStateOf(0.0) }
    var carbsPer100 by remember { mutableDoubleStateOf(0.0) }
    var fatPer100 by remember { mutableDoubleStateOf(0.0) }
    var fiberPer100 by remember { mutableDoubleStateOf(0.0) }
    var sugarPer100 by remember { mutableDoubleStateOf(0.0) }
    var saltPer100 by remember { mutableDoubleStateOf(0.0) }
    var showImpactDetails by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        try {
            if (isPersonalMeal) {
                val form = viewModel.getPersonalMealForm(requireNotNull(item.id))
                personalMealForm = form
                val ordered = QuickPortionLogic.orderUnitOptions(form.units, lastPortion)
                unitOptions = ordered
                val matchedLast = if (!fromDraft) QuickPortionLogic.findMatchingUnit(ordered, lastPortion) else null
                if (matchedLast != null && lastPortion != null) {
                    selectedUnit = matchedLast
                    amountText = FoodPortionUtils.formatAmount(lastPortion.amount)
                } else {
                    selectedUnit = form.defaultUnit
                    amountText = FoodPortionUtils.formatAmount(form.defaultAmount)
                }
            } else {
                val res = viewModel.getFoodForm(requireNotNull(item.id))
                if (!userToggledFavorite && res.data?.favorite != null) {
                    isFavorite = res.data.favorite
                }
                val rawOpts = res.data?.unitOptions ?: emptyList()
                val ordered = QuickPortionLogic.orderUnitOptions(rawOpts, lastPortion)
                unitOptions = ordered

                if (ordered.isNotEmpty()) {
                    val nonGramOpt = ordered.firstOrNull { it.multiplier != 1.0 }
                    actualDefaultBaseAmount = nonGramOpt?.multiplier ?: 100.0
                    val matchedLast = if (!fromDraft) QuickPortionLogic.findMatchingUnit(ordered, lastPortion) else null
                    if (matchedLast != null && lastPortion != null) {
                        selectedUnit = matchedLast
                        amountText = FoodPortionUtils.formatAmount(lastPortion.amount)
                    } else {
                        selectedUnit = ordered.find { it.multiplier == 1.0 } ?: ordered.first()
                    }
                }

                if (item.url != null) {
                    val macros = viewModel.getFoodMacros(item.url, res.data?.url)
                    proteinPer100 = macros["bílkoviny"] ?: 0.0
                    carbsPer100 = macros["sacharidy"] ?: 0.0
                    fatPer100 = macros["tuky"] ?: 0.0
                    fiberPer100 = macros["vláknina"] ?: 0.0
                    sugarPer100 = macros["cukry"] ?: 0.0
                    saltPer100 = macros["sůl"] ?: 0.0
                }
            }
            if (fromDraft) {
                val match = draftPortion?.let { FoodDraftParser.matchUnit(it, unitOptions) }
                amountText = match?.let { FoodPortionUtils.formatAmount(it.amount) }.orEmpty()
                if (match != null) selectedUnit = match.unit
                draftHint = if (match != null) strings.draftCheckHint else strings.draftNoMatchHint
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorMsg = e.message ?: "Failed to load form details"
        } finally {
            isLoadingOptions = false
        }
    }

    val parsedAmount = FoodPortionUtils.parseNumberInput(amountText)
    val isAmountInvalid = when {
        amountText.isBlank() -> fromDraft || isPersonalMeal
        else -> parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > FoodPortionUtils.MAX_REASONABLE_AMOUNT
    }

    val itemKcalPer100 = remember(item.value) {
        item.value?.replace(',', '.')?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0
    }
    val mult = selectedUnit?.multiplier ?: 1.0
    val placeholderVal = if (mult == 1.0) actualDefaultBaseAmount else 1.0
    val effectiveAmount = when {
        amountText.isBlank() -> if (fromDraft || isPersonalMeal) 0.0 else placeholderVal
        else -> (parsedAmount ?: 0.0).coerceAtLeast(0.0)
    }

    val mealPortionPreview = remember(personalMealForm, selectedUnit, effectiveAmount, date, selectedTimeGuid) {
        if (personalMealForm != null && selectedUnit?.id != null && effectiveAmount > 0.0) {
            runCatching {
                personalMealForm!!.portion(selectedUnit!!.id!!, effectiveAmount, date, selectedTimeGuid)
            }.getOrNull()
        } else null
    }

    val factor = (effectiveAmount * mult) / 100.0
    val addedKcal = mealPortionPreview?.kcal ?: (factor * itemKcalPer100)
    val addedProtein = mealPortionPreview?.protein ?: (proteinPer100 * factor)
    val addedCarbs = mealPortionPreview?.carbs ?: (carbsPer100 * factor)
    val addedFat = mealPortionPreview?.fat ?: (fatPer100 * factor)
    val addedFiber = mealPortionPreview?.fiber ?: (fiberPer100 * factor)
    val addedSugar = if (isPersonalMeal) 0.0 else sugarPer100 * factor
    val addedSalt = if (isPersonalMeal) 0.0 else saltPer100 * factor

    fun resolveSubmitAmount(): Double? {
        val raw = if (amountText.isBlank() && !fromDraft && !isPersonalMeal) placeholderVal else parsedAmount
        if (raw == null || !raw.isFinite() || raw <= 0.0 || raw > FoodPortionUtils.MAX_REASONABLE_AMOUNT) {
            errorMsg = strings.invalidAmountError
            return null
        }
        return raw
    }

    fun buildStandardRequest(inputVal: Double): AddFoodRequest {
        val unitId = selectedUnit?.id?.takeIf { it.isNotBlank() }
        val unitTitle = selectedUnit?.title?.takeIf { it.isNotBlank() } ?: "1 g"
        return if (unitId != null) {
            AddFoodRequest(
                guid = requireNotNull(item.id),
                title = item.title ?: "",
                url = item.url ?: "",
                date = date,
                multiplier = FoodPortionUtils.formatAmount(inputVal),
                diaryTimeGuid = selectedTimeGuid,
                unitGuid = unitId,
                unitOptions = listOf(UnitOption(unitId, unitTitle, mult))
            )
        } else {
            AddFoodRequest(
                guid = requireNotNull(item.id),
                title = item.title ?: "",
                url = item.url ?: "",
                date = date,
                multiplier = FoodPortionUtils.formatAmount(inputVal * mult),
                diaryTimeGuid = selectedTimeGuid
            )
        }
    }

    fun buildLastPortion(inputVal: Double): PreferencesManager.LastFoodPortion {
        val unitTitle = selectedUnit?.title?.takeIf { it.isNotBlank() } ?: "1 g"
        return PreferencesManager.LastFoodPortion(
            unitId = selectedUnit?.id?.takeIf { it.isNotBlank() },
            unitTitle = unitTitle,
            multiplier = mult,
            amount = inputVal
        )
    }

    fun buildStagedPlateItem(inputVal: Double): StagedPlateItem {
        val unitTitle = selectedUnit?.title?.takeIf { it.isNotBlank() } ?: "1 g"
        val displayUnit = QuickPortionLogic.formatDisplayUnit(inputVal, unitTitle)
        val portionToSave = buildLastPortion(inputVal)
        val mealPortion = personalMealForm?.let { form ->
            selectedUnit?.id?.let { unitId ->
                runCatching { form.portion(unitId, inputVal, date, selectedTimeGuid) }.getOrNull()
            }
        }
        val finalFactor = (inputVal * mult) / 100.0
        return StagedPlateItem(
            foodId = item.id,
            title = item.title ?: "",
            unitStr = displayUnit,
            kcal = mealPortion?.kcal ?: (finalFactor * itemKcalPer100),
            protein = mealPortion?.protein ?: (proteinPer100 * finalFactor),
            carbs = mealPortion?.carbs ?: (carbsPer100 * finalFactor),
            fat = mealPortion?.fat ?: (fatPer100 * finalFactor),
            fiber = mealPortion?.fiber ?: (fiberPer100 * finalFactor),
            sugar = if (isPersonalMeal) 0.0 else sugarPer100 * finalFactor,
            salt = if (isPersonalMeal) 0.0 else saltPer100 * finalFactor,
            lastPortion = portionToSave,
            standardRequest = if (isPersonalMeal) null else buildStandardRequest(inputVal),
            personalMealForm = if (isPersonalMeal) personalMealForm else null,
            personalMealUnitId = if (isPersonalMeal) selectedUnit?.id else null,
            personalMealAmount = if (isPersonalMeal) inputVal else null
        )
    }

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
            // Header: Title + Favorite Star
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title ?: strings.add,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = RedesignColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isPersonalMeal && itemKcalPer100 > 0) {
                        Text(
                            text = "${kotlin.math.round(itemKcalPer100).toLong()} ${strings.kcalUnit} / 100g",
                            fontSize = 12.sp,
                            color = RedesignColors.TextSecondary
                        )
                    }
                }
                if (canFavorite) {
                    IconButton(
                        onClick = {
                            userToggledFavorite = true
                            coroutineScope.launch {
                                val res = viewModel.toggleFavorite(item, isFavorite)
                                if (res != null) {
                                    res.onSuccess { nowFav ->
                                        isFavorite = nowFav
                                        Toast.makeText(
                                            context,
                                            if (nowFav) strings.addedToFavorites else strings.removedFromFavorites,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }.onFailure {
                                        Toast.makeText(context, strings.favoriteUpdateError, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        enabled = !isTogglingFavorite
                    ) {
                        if (isTogglingFavorite) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = RedesignColors.Mint
                            )
                        } else {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                                tint = if (isFavorite) RedesignColors.StarGold else RedesignColors.TextMuted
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
                    draftHint?.let {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = RedesignColors.MintBg,
                            border = BorderStroke(1.dp, RedesignColors.MintBorder)
                        ) {
                            Text(
                                text = it,
                                color = RedesignColors.Mint,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // 1. Unit selector (horizontal chips + All N)
                    if (unitOptions.isNotEmpty()) {
                        UnitChipSelector(
                            unitOptions = unitOptions,
                            selectedUnit = selectedUnit,
                            lastUsedUnitId = lastPortion?.unitId,
                            onSelectUnit = { opt ->
                                val previousUnit = selectedUnit
                                selectedUnit = opt
                                if (fromDraft) {
                                    amountText = ""
                                } else if (personalMealForm != null) {
                                    amountText = FoodPortionUtils.formatAmount(personalMealForm!!.suggestedAmount(opt))
                                } else if (amountText.isNotBlank()) {
                                    val converted = FoodPortionUtils.convertAmountOnUnitChange(
                                        currentAmount = FoodPortionUtils.parseNumberInput(amountText),
                                        oldUnit = previousUnit,
                                        newUnit = opt
                                    )
                                    if (converted != null && converted > 0.0) {
                                        amountText = FoodPortionUtils.formatAmount(converted)
                                    }
                                }
                                errorMsg = null
                            }
                        )
                    }

                    // 2. Quantity stepper + 5 adaptive presets
                    AmountStepperAndPresets(
                        amountText = amountText,
                        placeholderText = FoodPortionUtils.formatAmount(placeholderVal),
                        isError = amountText.isNotBlank() && isAmountInvalid,
                        selectedUnit = selectedUnit,
                        onAmountTextChange = {
                            amountText = it
                            errorMsg = null
                        },
                        onStepApply = { newAmount ->
                            amountText = FoodPortionUtils.formatAmount(newAmount)
                            errorMsg = null
                        }
                    )

                    // 3. Live Macro Summary + Compact Impact Chips
                    LiveMacroSummaryCard(
                        kcal = addedKcal,
                        protein = addedProtein,
                        carbs = addedCarbs,
                        fat = addedFat,
                        fiber = addedFiber,
                        trailing = {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showImpactDetails = !showImpactDetails }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (nutrientGoals.kcal > 0) {
                                        val pct = kotlin.math.round(addedKcal / nutrientGoals.kcal * 100.0).toLong()
                                        "+${pct}%"
                                    } else strings.nutritionImpactTitle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RedesignColors.Mint
                                )
                                Icon(
                                    imageVector = if (showImpactDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = strings.nutritionImpactTitle,
                                    tint = RedesignColors.Mint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )

                    // Inline warning badges if sugar or salt crosses goal
                    if (!isPersonalMeal && (addedSugar > 0.5 || addedSalt > 0.1)) {
                        val sugarOver = nutrientGoals.sugar > 0 && (currentSugar + addedSugar) > nutrientGoals.sugar
                        val saltOver = nutrientGoals.salt > 0 && (currentSalt + addedSalt) > nutrientGoals.salt
                        if (sugarOver || saltOver) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (sugarOver) {
                                    ImpactAlertPill(
                                        text = "${QuickPortionLogic.stripEmojiPrefix(strings.sugar)} +${FoodPortionUtils.formatNonNegative(addedSugar)}g",
                                        color = RedesignColors.Warn,
                                        bg = RedesignColors.WarnBg
                                    )
                                }
                                if (saltOver) {
                                    ImpactAlertPill(
                                        text = "${QuickPortionLogic.stripEmojiPrefix(strings.salt)} +${FoodPortionUtils.formatNonNegative(addedSalt)}g",
                                        color = RedesignColors.Danger,
                                        bg = RedesignColors.DangerBg
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showImpactDetails) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RedesignColors.Input)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isPersonalMeal) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                    CircularImpactIndicator(
                                        title = strings.energy,
                                        current = currentKcal,
                                        added = addedKcal,
                                        max = nutrientGoals.kcal,
                                        unit = strings.kcalUnit,
                                        color = RedesignColors.Carbs
                                    )
                                }
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircularImpactIndicator(strings.energy, currentKcal, addedKcal, nutrientGoals.kcal, strings.kcalUnit, RedesignColors.Carbs, Modifier.weight(1f))
                                    CircularImpactIndicator(strings.protein, currentProtein, addedProtein, nutrientGoals.protein, "g", RedesignColors.Protein, Modifier.weight(1f))
                                    CircularImpactIndicator(strings.carbs, currentCarbs, addedCarbs, nutrientGoals.carbs, "g", RedesignColors.Carbs, Modifier.weight(1f))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircularImpactIndicator(strings.fat, currentFat, addedFat, nutrientGoals.fat, "g", RedesignColors.Fat, Modifier.weight(1f))
                                    CircularImpactIndicator(QuickPortionLogic.stripEmojiPrefix(strings.fiber), currentFiber, addedFiber, nutrientGoals.fiber, "g", RedesignColors.Fiber, Modifier.weight(1f))
                                    CircularImpactIndicator(QuickPortionLogic.stripEmojiPrefix(strings.sugar), currentSugar, addedSugar, nutrientGoals.sugar, "g", RedesignColors.Sugar, Modifier.weight(1f))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircularImpactIndicator(QuickPortionLogic.stripEmojiPrefix(strings.salt), currentSalt, addedSalt, nutrientGoals.salt, "g", RedesignColors.Danger, Modifier.weight(1f))
                                    Spacer(modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // 4. All 6 Meals in 3x2 grid (1-tap)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RedesignSectionLabel(text = strings.mealTimeLabel)
                        MealGridSelector(
                            options = timeOptions,
                            selectedGuid = selectedTimeGuid,
                            onSelect = { selectedTimeGuid = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Footer CTAs: [+ To plate] and [Log now] (or [Log all (N+1)] when plate is active)
                val actionEnabled = !isSubmitting && !isLoadingOptions && selectedUnit != null && !isAmountInvalid &&
                    (!isPersonalMeal || personalMealForm != null)
                val primaryAction = QuickPortionLogic.resolveAddSheetPrimaryAction(
                    stagedPlateCount = stagedPlateCount,
                    canAddAndLogPlate = onAddAndLogPlate != null
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onAddToPlate != null) {
                        OutlinedButton(
                            onClick = {
                                val inputVal = resolveSubmitAmount() ?: return@OutlinedButton
                                val staged = buildStagedPlateItem(inputVal)
                                item.id?.let { id -> staged.lastPortion?.let { viewModel.saveLastFoodPortion(id, it) } }
                                onAddToPlate(staged, selectedTimeGuid)
                            },
                            enabled = actionEnabled,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RedesignColors.MintBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = RedesignColors.Mint
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = strings.addToPlateAction,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val inputVal = resolveSubmitAmount() ?: return@Button
                            if (primaryAction == QuickPortionLogic.AddSheetPrimaryAction.ADD_AND_LOG_PLATE) {
                                val staged = buildStagedPlateItem(inputVal)
                                item.id?.let { id -> staged.lastPortion?.let { viewModel.saveLastFoodPortion(id, it) } }
                                onAddAndLogPlate?.invoke(staged, selectedTimeGuid)
                            } else {
                                coroutineScope.launch {
                                    isSubmitting = true
                                    errorMsg = null
                                    try {
                                        val unitTitle = selectedUnit?.title?.takeIf { it.isNotBlank() } ?: "1 g"
                                        val mealPortion = personalMealForm?.portion(
                                            requireNotNull(selectedUnit?.id),
                                            inputVal,
                                            date,
                                            selectedTimeGuid
                                        )
                                        val response = if (mealPortion != null) {
                                            viewModel.addPersonalMeal(mealPortion.request)
                                        } else {
                                            viewModel.addFood(buildStandardRequest(inputVal))
                                        }
                                        if (response.code == 0 || response.code == null) {
                                            item.id?.let { viewModel.saveLastFoodPortion(it, buildLastPortion(inputVal)) }
                                            val displayUnit = QuickPortionLogic.formatDisplayUnit(inputVal, unitTitle)
                                            val finalFactor = (inputVal * mult) / 100.0
                                            val addedInfo = AddedFoodInfo(
                                                title = item.title ?: "",
                                                kcal = mealPortion?.kcal ?: (finalFactor * itemKcalPer100),
                                                protein = mealPortion?.protein ?: (proteinPer100 * finalFactor),
                                                carbs = mealPortion?.carbs ?: (carbsPer100 * finalFactor),
                                                fat = mealPortion?.fat ?: (fatPer100 * finalFactor),
                                                fiber = mealPortion?.fiber ?: (fiberPer100 * finalFactor),
                                                sugar = if (isPersonalMeal) 0.0 else sugarPer100 * finalFactor,
                                                salt = if (isPersonalMeal) 0.0 else saltPer100 * finalFactor,
                                                unitStr = displayUnit,
                                                mealTimeId = selectedTimeGuid
                                            )
                                            onSuccess(addedInfo)
                                        } else {
                                            errorMsg = response.message ?: "Failed with code ${response.code}"
                                        }
                                    } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                        errorMsg = e.message ?: strings.saveError
                                    } finally {
                                        isSubmitting = false
                                    }
                                }
                            }
                        },
                        enabled = actionEnabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RedesignColors.Mint,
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
                            val primaryLabel = if (primaryAction == QuickPortionLogic.AddSheetPrimaryAction.ADD_AND_LOG_PLATE) {
                                String.format(strings.logAllPlateFormat, stagedPlateCount + 1)
                            } else {
                                strings.logNowAction
                            }
                            Text(
                                text = primaryLabel,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImpactAlertPill(text: String, color: Color, bg: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
