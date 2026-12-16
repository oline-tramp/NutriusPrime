package com.example.kthealthsync.ui.search.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.*
import com.example.kthealthsync.domain.model.AddedFoodInfo
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.ui.search.SearchViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.example.kthealthsync.domain.model.PersonalMealForm

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodDialog(
    item: AutocompleteResponseItem,
    date: String,
    initialMealTimeGuid: String? = null,
    draftPortion: com.example.kthealthsync.domain.draft.DraftPortion? = null,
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
    onDismiss: () -> Unit,
    onSuccess: (AddedFoodInfo) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val timeOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }

    var unitOptions by remember { mutableStateOf<List<FoodFormUnitOption>>(emptyList()) }
    var selectedUnit by remember { mutableStateOf<FoodFormUnitOption?>(null) }
    var amountText by remember { mutableStateOf("") }
    var draftHint by remember { mutableStateOf<String?>(null) }
    var actualDefaultBaseAmount by remember { mutableStateOf(1.0) }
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

    var proteinPer100 by remember { mutableStateOf(0.0) }
    var carbsPer100 by remember { mutableStateOf(0.0) }
    var fatPer100 by remember { mutableStateOf(0.0) }
    var fiberPer100 by remember { mutableStateOf(0.0) }
    var sugarPer100 by remember { mutableStateOf(0.0) }
    var saltPer100 by remember { mutableStateOf(0.0) }
    var showImpactPreview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            if (isPersonalMeal) {
                val form = viewModel.getPersonalMealForm(requireNotNull(item.id))
                personalMealForm = form
                unitOptions = form.units
                selectedUnit = form.defaultUnit
                amountText = FoodPortionUtils.formatAmount(form.defaultAmount)
            } else {
                val res = viewModel.getFoodForm(item.id!!)
                if (!userToggledFavorite && res.data?.favorite != null) {
                    isFavorite = res.data.favorite
                }
                val opts = res.data?.unitOptions ?: emptyList()
                unitOptions = opts

                if (opts.isNotEmpty()) {
                    val nonGramOpt = opts.firstOrNull { it.multiplier != 1.0 }
                    actualDefaultBaseAmount = nonGramOpt?.multiplier ?: 1.0
                    selectedUnit = opts.find { it.multiplier == 1.0 } ?: opts.first()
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
                val match = draftPortion?.let { com.example.kthealthsync.domain.draft.FoodDraftParser.matchUnit(it, unitOptions) }
                amountText = match?.let { FoodPortionUtils.formatAmount(it.amount) }.orEmpty()
                if (match != null) selectedUnit = match.unit
                draftHint = if (match != null) "Количество из черновика. Проверьте продукт, единицу и порцию перед добавлением."
                    else "Порция из черновика не подставлена: выберите подходящую единицу и введите количество."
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    item.title ?: "Add item",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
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
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                                tint = if (isFavorite) Color(0xFFFFC107) else Color(0xFF888888)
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
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    CircularProgressIndicator()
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
                    draftHint?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Amount
                        Column(modifier = Modifier.weight(0.45f)) {
                            Text(
                                strings.amountLabel,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                            )
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = {
                                    amountText = it
                                    errorMsg = null
                                },
                                isError = amountText.isNotBlank() && isAmountInvalid,
                                placeholder = {
                                    val mult = selectedUnit?.multiplier ?: 1.0
                                    val pVal = if (mult == 1.0) actualDefaultBaseAmount else 1.0
                                    Text(FoodPortionUtils.formatAmount(pVal), maxLines = 1, softWrap = false)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Unit Dropdown
                        var unitExpanded by remember { mutableStateOf(false) }
                        Column(modifier = Modifier.weight(0.55f)) {
                            Text(
                                strings.unitLabel,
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
                                    value = selectedUnit?.title ?: "",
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
                                                unitExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Meal Dropdown
                    var mealExpanded by remember { mutableStateOf(false) }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            strings.mealTimeLabel,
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

                    val itemKcal = item.value?.replace(',', '.')?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0
                    val mult = selectedUnit?.multiplier ?: 1.0
                    val pVal = if (mult == 1.0) actualDefaultBaseAmount else 1.0
                    val inputVal = when {
                        amountText.isBlank() -> if (fromDraft || isPersonalMeal) 0.0 else pVal
                        else -> (parsedAmount ?: 0.0).coerceAtLeast(0.0)
                    }

                    val factor = (inputVal * mult) / 100.0
                    val addedKcal = personalMealForm?.let { form ->
                        if (inputVal > 0.0) {
                            runCatching { form.portion(requireNotNull(selectedUnit?.id), inputVal, date, selectedTimeGuid).kcal }.getOrDefault(0.0)
                        } else 0.0
                    } ?: (factor * itemKcal)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showImpactPreview = !showImpactPreview }
                            .padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            strings.nutritionImpactTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Icon(
                            imageVector = if (showImpactPreview) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.LightGray
                        )
                    }

                    if (showImpactPreview && isPersonalMeal) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            CircularImpactIndicator(title = strings.energy, current = currentKcal, added = addedKcal, max = nutrientGoals.kcal, unit = strings.kcalUnit, color = Color(0xFFFFCA28))
                        }
                    }
                    if (showImpactPreview && !isPersonalMeal) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CircularImpactIndicator(title = strings.energy, current = currentKcal, added = addedKcal, max = nutrientGoals.kcal, unit = strings.kcalUnit, color = Color(0xFFFFCA28), modifier = Modifier.weight(1f))
                                CircularImpactIndicator(title = strings.protein, current = currentProtein, added = proteinPer100 * factor, max = nutrientGoals.protein, unit = "g", color = Color(0xFFEF5350), modifier = Modifier.weight(1f))
                                CircularImpactIndicator(title = strings.carbs, current = currentCarbs, added = carbsPer100 * factor, max = nutrientGoals.carbs, unit = "g", color = Color(0xFFFFCA28), modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CircularImpactIndicator(title = strings.fat, current = currentFat, added = fatPer100 * factor, max = nutrientGoals.fat, unit = "g", color = Color(0xFF66BB6A), modifier = Modifier.weight(1f))
                                CircularImpactIndicator(title = strings.fiber.replace("🌾", "").trim(), current = currentFiber, added = fiberPer100 * factor, max = nutrientGoals.fiber, unit = "g", color = Color(0xFFFFCA28), modifier = Modifier.weight(1f))
                                CircularImpactIndicator(title = strings.sugar.replace("🍬", "").trim(), current = currentSugar, added = sugarPer100 * factor, max = nutrientGoals.sugar, unit = "g", color = Color(0xFF66BB6A), modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CircularImpactIndicator(title = strings.salt.replace("🧂", "").trim(), current = currentSalt, added = saltPer100 * factor, max = nutrientGoals.salt, unit = "g", color = Color(0xFFEF5350), modifier = Modifier.weight(1f))
                                Spacer(modifier = Modifier.weight(1f))
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mult = selectedUnit?.multiplier ?: 1.0
                    val pVal = if (mult == 1.0) actualDefaultBaseAmount else 1.0
                    val inputVal = if (amountText.isBlank() && !fromDraft && !isPersonalMeal) pVal else parsedAmount
                    if (inputVal == null || !inputVal.isFinite() || inputVal <= 0.0 || inputVal > FoodPortionUtils.MAX_REASONABLE_AMOUNT) {
                        errorMsg = strings.invalidAmountError
                        return@Button
                    }

                    coroutineScope.launch {
                        isSubmitting = true
                        errorMsg = null
                        try {
                            val factor = (inputVal * mult) / 100.0
                            val itemKcal = item.value?.replace(',', '.')?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0
                            val mealPortion = personalMealForm?.portion(requireNotNull(selectedUnit?.id), inputVal, date, selectedTimeGuid)
                            val addedKcal = mealPortion?.kcal ?: (factor * itemKcal)

                            val unitId = selectedUnit?.id?.takeIf { it.isNotBlank() }
                            val unitTitle = selectedUnit?.title?.takeIf { it.isNotBlank() } ?: "1 g"
                            val request = if (unitId != null) {
                                AddFoodRequest(
                                    guid = item.id!!,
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
                                    guid = item.id!!,
                                    title = item.title ?: "",
                                    url = item.url ?: "",
                                    date = date,
                                    multiplier = FoodPortionUtils.formatAmount(inputVal * mult),
                                    diaryTimeGuid = selectedTimeGuid
                                )
                            }
                            val response = if (mealPortion != null) viewModel.addPersonalMeal(mealPortion.request)
                                else viewModel.addFood(request)
                            if (response.code == 0 || response.code == null) {
                                val formattedDisplayAmt = FoodPortionUtils.formatAmount(inputVal)
                                val displayUnit = when {
                                    unitTitle.equals("1 g", ignoreCase = true) -> "$formattedDisplayAmt g"
                                    unitTitle.equals("1 ml", ignoreCase = true) -> "$formattedDisplayAmt ml"
                                    unitTitle.startsWith("1 ") && unitTitle.length > 2 -> "$formattedDisplayAmt ${unitTitle.substring(2)}"
                                    else -> "$formattedDisplayAmt x $unitTitle"
                                }
                                val addedInfo = AddedFoodInfo(
                                    title = item.title ?: "",
                                    kcal = addedKcal,
                                    protein = proteinPer100 * factor,
                                    carbs = carbsPer100 * factor,
                                    fat = fatPer100 * factor,
                                    fiber = fiberPer100 * factor,
                                    sugar = sugarPer100 * factor,
                                    salt = saltPer100 * factor,
                                    unitStr = displayUnit,
                                    mealTimeId = selectedTimeGuid
                                )
                                onSuccess(addedInfo)
                            } else {
                                errorMsg = response.message ?: "Failed with code ${response.code}"
                            }
                        } catch (e: Exception) {
                            errorMsg = e.message ?: strings.saveError
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting && !isLoadingOptions && selectedUnit != null && !isAmountInvalid &&
                    (!isPersonalMeal || personalMealForm != null)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(strings.save)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(strings.cancel)
            }
        }
    )
}
