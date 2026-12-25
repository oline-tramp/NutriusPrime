package com.example.kthealthsync.ui.redesign

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.AddFoodRequest
import com.example.kthealthsync.FoodFormUnitOption
import com.example.kthealthsync.PreferencesManager
import com.example.kthealthsync.domain.model.AddedFoodInfo
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.PersonalMealForm
import com.example.kthealthsync.domain.util.FoodPortionUtils
import java.util.UUID

/**
 * Item staged on the search Staging Plate before batch-logging to KT.
 */
data class StagedPlateItem(
    val uid: String = UUID.randomUUID().toString(),
    val foodId: String?,
    val title: String,
    val unitStr: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sugar: Double,
    val salt: Double,
    val lastPortion: PreferencesManager.LastFoodPortion?,
    val standardRequest: AddFoodRequest? = null,
    val personalMealForm: PersonalMealForm? = null,
    val personalMealUnitId: String? = null,
    val personalMealAmount: Double? = null
) {
    fun toAddedFoodInfo(mealTimeId: String): AddedFoodInfo = AddedFoodInfo(
        title = title,
        kcal = kcal,
        protein = protein,
        carbs = carbs,
        fat = fat,
        fiber = fiber,
        sugar = sugar,
        salt = salt,
        unitStr = unitStr,
        mealTimeId = mealTimeId
    )
}

@Composable
fun RedesignSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = RedesignColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

/**
 * 3x2 grid displaying all 6 standard meal slots in 1 tap (no dropdowns).
 */
@Composable
fun MealGridSelector(
    options: List<Pair<String, String>>,
    selectedGuid: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(options) { options.chunked(3) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { (guid, label) ->
                    val selected = guid == selectedGuid
                    Surface(
                        onClick = { onSelect(guid) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) RedesignColors.MintBg else RedesignColors.Input,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) RedesignColors.MintBorder else RedesignColors.Border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) RedesignColors.Mint else RedesignColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Horizontally scrollable unit chips with last-used floated first, plus an expandable
 * vertical list ("All (N)") when there are > 4 units (e.g. eggs, packs, slices).
 */
@Composable
fun UnitChipSelector(
    unitOptions: List<FoodFormUnitOption>,
    selectedUnit: FoodFormUnitOption?,
    lastUsedUnitId: String? = null,
    onSelectUnit: (FoodFormUnitOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showAllExpanded by remember(unitOptions) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RedesignSectionLabel(
            text = strings.unitLabel,
            trailing = if (unitOptions.size > 4) {
                {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAllExpanded = !showAllExpanded }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showAllExpanded) strings.lessUnitsLabel
                            else String.format(strings.allUnitsFormat, unitOptions.size),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RedesignColors.Mint
                        )
                        Icon(
                            imageVector = if (showAllExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = RedesignColors.Mint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else null
        )

        if (!showAllExpanded) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(unitOptions) { opt ->
                    val isSelected = selectedUnit == opt ||
                        (selectedUnit?.id != null && opt.id != null && selectedUnit.id == opt.id)
                    val subtitle = remember(opt) { QuickPortionLogic.formatUnitSubtitle(opt) }
                    val isLast = lastUsedUnitId != null && opt.id == lastUsedUnitId

                    Surface(
                        onClick = { onSelectUnit(opt) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) RedesignColors.MintBg else RedesignColors.Input,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) RedesignColors.MintBorder else RedesignColors.Border
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = opt.title ?: "",
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) RedesignColors.Mint else RedesignColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    fontSize = 11.sp,
                                    color = if (isSelected) RedesignColors.Mint.copy(alpha = 0.8f) else RedesignColors.TextMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (isLast && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(RedesignColors.Mint)
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showAllExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RedesignColors.Input)
                    .border(1.dp, RedesignColors.Border, RoundedCornerShape(12.dp))
                    .padding(vertical = 4.dp)
            ) {
                unitOptions.forEachIndexed { idx, opt ->
                    val isSelected = selectedUnit == opt ||
                        (selectedUnit?.id != null && opt.id != null && selectedUnit.id == opt.id)
                    val subtitle = remember(opt) { QuickPortionLogic.formatUnitSubtitle(opt) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectUnit(opt)
                                showAllExpanded = false
                            }
                            .background(if (isSelected) RedesignColors.MintBg else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = opt.title ?: "",
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) RedesignColors.Mint else RedesignColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    fontSize = 11.5.sp,
                                    color = RedesignColors.TextMuted
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = RedesignColors.Mint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (idx < unitOptions.lastIndex) {
                        HorizontalDivider(color = RedesignColors.Border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

/**
 * [-] [ numeric input ] [+] stepper paired with 5 context-aware quick preset chips.
 */
@Composable
fun AmountStepperAndPresets(
    amountText: String,
    placeholderText: String,
    isError: Boolean,
    selectedUnit: FoodFormUnitOption?,
    onAmountTextChange: (String) -> Unit,
    onStepApply: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val presets = remember(selectedUnit) { QuickPortionLogic.presetsForUnit(selectedUnit) }
    val currentVal = FoodPortionUtils.parseNumberInput(amountText)
        ?: FoodPortionUtils.parseNumberInput(placeholderText)
        ?: 0.0

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RedesignSectionLabel(text = strings.amountLabel)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    val delta = QuickPortionLogic.stepDeltaForUnit(selectedUnit, currentVal)
                    onStepApply(QuickPortionLogic.applyStep(currentVal, -delta))
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = RedesignColors.Elevated,
                    contentColor = RedesignColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(20.dp))
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = onAmountTextChange,
                isError = isError,
                singleLine = true,
                placeholder = {
                    Text(
                        text = placeholderText,
                        color = RedesignColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                textStyle = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedesignColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RedesignColors.Input,
                    unfocusedContainerColor = RedesignColors.Input,
                    focusedBorderColor = RedesignColors.Mint,
                    unfocusedBorderColor = RedesignColors.BorderStrong,
                    errorBorderColor = RedesignColors.Danger,
                    cursorColor = RedesignColors.Mint
                ),
                modifier = Modifier.weight(1f)
            )

            FilledTonalIconButton(
                onClick = {
                    val delta = QuickPortionLogic.stepDeltaForUnit(selectedUnit, currentVal)
                    onStepApply(QuickPortionLogic.applyStep(currentVal, delta))
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = RedesignColors.Elevated,
                    contentColor = RedesignColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(20.dp))
            }
        }

        // 5 adaptive quick presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                val formatted = FoodPortionUtils.formatAmount(preset)
                val active = FoodPortionUtils.parseNumberInput(amountText)?.let {
                    kotlin.math.abs(it - preset) < 0.001
                } == true
                Surface(
                    onClick = { onStepApply(preset) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) RedesignColors.MintBg else RedesignColors.Input,
                    border = BorderStroke(
                        1.dp,
                        if (active) RedesignColors.MintBorder else RedesignColors.Border
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = formatted,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) RedesignColors.Mint else RedesignColors.TextSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMacroSummaryCard(
    kcal: Double,
    protein: Double,
    carbs: Double,
    fat: Double,
    fiber: Double,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RedesignColors.Input,
        border = BorderStroke(1.dp, RedesignColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${FoodPortionUtils.formatNonNegative(kcal) ?: "0"} ${strings.kcalUnit}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedesignColors.TextPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MacroPillText(strings.proteinShort, protein, RedesignColors.Protein)
                    MacroPillText(strings.carbsShort, carbs, RedesignColors.Carbs)
                    MacroPillText(strings.fatShort, fat, RedesignColors.Fat)
                    if (fiber > 0.05) {
                        MacroPillText(strings.fiberShort, fiber, RedesignColors.Fiber)
                    }
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun MacroPillText(label: String, grams: Double, color: Color) {
    Text(
        text = "$label ${FoodPortionUtils.formatNonNegative(grams) ?: "0"}g",
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        style = TextStyle(fontFeatureSettings = "tnum"),
        maxLines = 1,
        softWrap = false
    )
}
