package com.example.kthealthsync.wear.presentation.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.kthealthsync.wear.data.WatchDataManager
import com.example.kthealthsync.wear.data.WatchMealTimeUtils
import com.example.kthealthsync.wear.data.WatchNutrientParser
import com.example.kthealthsync.wear.data.WearAddFoodRequest
import com.example.kthealthsync.wear.data.WearEditFoodRequest
import com.example.kthealthsync.wear.data.WearFoodItem
import com.example.kthealthsync.wear.presentation.LocalWearStrings
import com.example.kthealthsync.wear.presentation.RotaryBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun calculateFineStep(currentGrams: Int): Int {
    return when {
        currentGrams < 10 -> 1
        currentGrams < 50 -> 5
        else -> 10
    }
}

internal fun getGramPresets(selected: Int, maxGrams: Int = 2000): List<Int> {
    val upper = maxOf(2000, maxGrams)
    val set = sortedSetOf<Int>()
    // Below 10 by 1 down to 1
    for (i in 1..10) set.add(i)
    // 10 to 50 by 10
    for (i in 10..50 step 10) set.add(i)
    // 50 to 500 by 50
    for (i in 50..500 step 50) set.add(i)
    // 500 to 2000 by 100
    for (i in 500..2000 step 100) set.add(i)
    // Offsets around selected value
    if (selected in 1..upper) set.add(selected)
    for (k in 1..3) {
        if (selected - k * 50 in 1..upper) set.add(selected - k * 50)
        if (selected + k * 50 in 1..upper) set.add(selected + k * 50)
    }
    return set.toList()
}

@Composable
private fun RepeatingButton(
    icon: ImageVector,
    contentDescription: String,
    onSingleClick: () -> Unit,
    onRepeatStep: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (isPressed) Color(0xFF3C3C46) else Color(0xFF24242A))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        var isHeld = false
                        val repeatJob = coroutineScope.launch {
                            delay(400) // Initial hold threshold
                            isHeld = true
                            while (isActive) {
                                onRepeatStep()
                                delay(1000) // 50 every 1 second while held
                            }
                        }
                        val released = tryAwaitRelease()
                        repeatJob.cancel()
                        isPressed = false
                        if (released && !isHeld) {
                            onSingleClick()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

data class EditFoodContext(
    val entryId: String,
    val currentMealSlotId: String,
    val initialGrams: Int,
    val initialKcal: Int
)

@Composable
fun AddFoodScreen(
    food: WearFoodItem,
    dataManager: WatchDataManager,
    initialMealSlotId: String? = null,
    editContext: EditFoodContext? = null,
    onSuccess: () -> Unit
) {
    val isEditMode = editContext != null
    val strings = LocalWearStrings.current
    val listState = rememberScalingLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val maxGrams = remember(editContext?.initialGrams) {
        maxOf(2000, editContext?.initialGrams ?: 2000)
    }
    val parsedDefault = remember(food.unit, editContext?.initialGrams) {
        if (editContext != null && editContext.initialGrams > 0) {
            editContext.initialGrams
        } else {
            val p = WatchNutrientParser.parsePortionGrams(food.unit).roundToInt()
            if (p in 1..2000) p else null
        }
    }

    var grams by remember(food.id, editContext?.entryId) { mutableIntStateOf(parsedDefault ?: 100) }
    var userHasModifiedGrams by remember(food.id, editContext?.entryId) { mutableStateOf(false) }
    var stepMode by remember { mutableIntStateOf(10) }
    var isDrumFocused by remember { mutableStateOf(false) }
    var accumulatedRotaryForGrams by remember { mutableFloatStateOf(0f) }

    val isLiquidDefault = remember(food.unit) {
        WatchNutrientParser.isLiquidUnit(food.unit)
    }
    var baseUnitGuid by remember(food.id, editContext?.entryId) { mutableStateOf("0000000000000001") }
    var baseUnitTitle by remember(food.id, editContext?.entryId) {
        mutableStateOf(if (isLiquidDefault) "1 ml" else "1 g")
    }
    val unitLabel = remember(baseUnitTitle, strings.unitGram, strings.unitMl) {
        WatchNutrientParser.resolveUnitLabel(
            unitStr = baseUnitTitle,
            gramLabel = strings.unitGram,
            mlLabel = strings.unitMl
        )
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            isDrumFocused = false
        }
    }

    LaunchedEffect(food.id, editContext?.entryId) {
        if (food.id.isBlank()) return@LaunchedEffect
        val defaults = dataManager.getFoodFormDefaults(food.id)
        if (defaults != null) {
            defaults.baseUnitGuid?.takeIf { it.isNotBlank() }?.let { baseUnitGuid = it }
            defaults.baseUnitTitle?.takeIf { it.isNotBlank() }?.let { baseUnitTitle = it }
            val apiGrams = defaults.defaultGrams
            if (!isEditMode && apiGrams != null && apiGrams in 1..2000 && !userHasModifiedGrams) {
                grams = apiGrams
            }
        }
    }

    val effectiveInitialSlotId = editContext?.currentMealSlotId ?: initialMealSlotId
    var selectedSlotIndex by remember(effectiveInitialSlotId, editContext?.entryId) {
        val preselected = effectiveInitialSlotId?.let { target ->
            strings.mealSlots.indexOfFirst { it.id == target }.takeIf { it >= 0 }
        }
        mutableIntStateOf(preselected ?: WatchMealTimeUtils.getCurrentMealSlotIndex(strings.mealSlots))
    }

    var isSubmitting by remember { mutableStateOf(false) }
    var submitResult by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }

    val baseKcalPer100g = remember(food.energy, editContext) {
        if (editContext != null && editContext.initialGrams > 0) {
            editContext.initialKcal * 100.0 / editContext.initialGrams.toDouble()
        } else {
            WatchNutrientParser.parseEnergyKcal(food.energy)
        }
    }

    LaunchedEffect(Unit) {
        delay(150)
        try {
            focusRequester.requestFocus()
        } catch (e: Exception) {
            Log.w("AddFoodScreen", "Initial focus failed: ${e.message}")
        }
    }

    LaunchedEffect(lifecycleOwner, isDrumFocused, stepMode, maxGrams) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RotaryBus.events.collect { delta ->
                Log.d("AddFoodScreen", "RotaryBus event: delta=$delta, isDrumFocused=$isDrumFocused, stepMode=$stepMode")
                if (isDrumFocused) {
                    userHasModifiedGrams = true
                    if (delta < 0) {
                        grams = (grams + stepMode).coerceAtMost(maxGrams)
                    } else if (delta > 0) {
                        grams = (grams - stepMode).coerceAtLeast(1)
                    }
                } else {
                    val scrollPixels = -delta * 80f
                    listState.scrollBy(scrollPixels)
                }
            }
        }
    }

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        if (submitResult != null) {
            val (success, message) = submitResult!!
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        imageVector = if (success) Icons.Default.Check else Icons.Default.Remove,
                        contentDescription = "Status",
                        tint = if (success) MaterialTheme.colors.primary else Color.Red,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message ?: if (success) {
                            if (isEditMode) strings.savedSuccess else strings.addedSuccess
                        } else {
                            strings.genericError
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .focusable()
                    .onRotaryScrollEvent { event ->
                        Log.d("AddFoodScreen", "Rotary event: delta=${event.verticalScrollPixels}, drumFocused=$isDrumFocused")
                        if (isDrumFocused) {
                            userHasModifiedGrams = true
                            accumulatedRotaryForGrams += event.verticalScrollPixels
                            val threshold = 18f
                            while (accumulatedRotaryForGrams >= threshold) {
                                grams = (grams + stepMode).coerceAtMost(maxGrams)
                                accumulatedRotaryForGrams -= threshold
                            }
                            while (accumulatedRotaryForGrams <= -threshold) {
                                grams = (grams - stepMode).coerceAtLeast(1)
                                accumulatedRotaryForGrams += threshold
                            }
                            true
                        } else {
                            scope.launch {
                                listState.scrollBy(event.verticalScrollPixels)
                            }
                            true
                        }
                    }
            ) {
                ScalingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    autoCentering = null,
                    contentPadding = PaddingValues(top = 30.dp, bottom = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                // Title
                item {
                    Text(
                        text = food.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                    )
                }

                // Dynamic Calorie info
                item {
                    if (baseKcalPer100g != null) {
                        val computed = (baseKcalPer100g * (grams / 100.0)).roundToInt()
                        Text(
                            text = strings.approxKcal(computed),
                            fontSize = 12.sp,
                            color = MaterialTheme.colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (!food.energy.isNullOrBlank()) {
                        Text(
                            text = "${food.energy}",
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )
                    }
                }

                // Step Mode Selector (±1 / ±10)
                item {
                    Row(
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(1, 10).forEach { s ->
                            val isSelected = stepMode == s
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) MaterialTheme.colors.primary else Color(0xFF26262B))
                                    .clickable {
                                        stepMode = s
                                        isDrumFocused = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "±$s $unitLabel",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.Black else Color.White
                                )
                            }
                        }
                    }
                }

                // Fine-tuning Drum Wheel & Stepper (+ / -)
                item {
                    val step = stepMode
                    val currentStep by rememberUpdatedState(stepMode)
                    val previousGrams = (grams - step).coerceAtLeast(1)
                    val nextGrams = (grams + step).coerceAtMost(maxGrams)
                    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RepeatingButton(
                            icon = Icons.Default.Remove,
                            contentDescription = "-$step",
                            onSingleClick = {
                                userHasModifiedGrams = true
                                isDrumFocused = true
                                grams = (grams - stepMode).coerceAtLeast(1)
                            },
                            onRepeatStep = {
                                userHasModifiedGrams = true
                                val prev = if (grams % 50 == 0) grams - 50 else (grams / 50) * 50
                                grams = prev.coerceAtLeast(1)
                            }
                        )

                        // Alarm-clock style vertical drum picker
                        Column(
                            modifier = Modifier
                                .widthIn(min = 104.dp)
                                .padding(horizontal = 4.dp)
                                .pointerInput(maxGrams) {
                                    detectVerticalDragGestures(
                                        onDragStart = { accumulatedDrag = 0f },
                                        onDragEnd = { accumulatedDrag = 0f },
                                        onDragCancel = { accumulatedDrag = 0f },
                                        onVerticalDrag = { change, dragAmount ->
                                            userHasModifiedGrams = true
                                            isDrumFocused = true
                                            accumulatedDrag += dragAmount
                                            val thresholdPx = 16f
                                            val activeStep = currentStep
                                            while (accumulatedDrag <= -thresholdPx) {
                                                grams = (grams + activeStep).coerceAtMost(maxGrams)
                                                accumulatedDrag += thresholdPx
                                            }
                                            while (accumulatedDrag >= thresholdPx) {
                                                grams = (grams - activeStep).coerceAtLeast(1)
                                                accumulatedDrag -= thresholdPx
                                            }
                                            change.consume()
                                        }
                                    )
                                },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (previousGrams != grams) "$previousGrams" else "",
                                fontSize = 11.sp,
                                color = Color(0x66FFFFFF),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable {
                                    userHasModifiedGrams = true
                                    isDrumFocused = true
                                    grams = previousGrams
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDrumFocused) Color(0x3364FFDA) else Color(0x1A64FFDA))
                                    .then(
                                        if (isDrumFocused) Modifier.border(1.5.dp, MaterialTheme.colors.primary, RoundedCornerShape(8.dp))
                                        else Modifier
                                    )
                                    .clickable {
                                        isDrumFocused = !isDrumFocused
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$grams $unitLabel",
                                    fontSize = if (grams >= 1000) 17.sp else 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colors.primary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Text(
                                text = if (nextGrams != grams) "$nextGrams" else "",
                                fontSize = 11.sp,
                                color = Color(0x66FFFFFF),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable {
                                    userHasModifiedGrams = true
                                    isDrumFocused = true
                                    grams = nextGrams
                                }
                            )
                        }

                        RepeatingButton(
                            icon = Icons.Default.Add,
                            contentDescription = "+$step",
                            onSingleClick = {
                                userHasModifiedGrams = true
                                isDrumFocused = true
                                grams = (grams + stepMode).coerceAtMost(maxGrams)
                            },
                            onRepeatStep = {
                                userHasModifiedGrams = true
                                val next = if (grams % 50 == 0) grams + 50 else ((grams / 50) + 1) * 50
                                grams = next.coerceAtMost(maxGrams)
                            }
                        )
                    }
                }

                // Horizontal scrollable quick preset chips
                item {
                    val presetList = remember(grams, maxGrams) { getGramPresets(grams, maxGrams) }
                    val rowState = rememberLazyListState()

                    LaunchedEffect(grams) {
                        val index = presetList.indexOf(grams)
                        if (index >= 0) {
                            rowState.animateScrollToItem((index - 1).coerceAtLeast(0))
                        }
                    }

                    LazyRow(
                        state = rowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        items(presetList) { preset ->
                            CompactChip(
                                onClick = {
                                    userHasModifiedGrams = true
                                    grams = preset
                                },
                                label = {
                                    Text(
                                        text = "$preset",
                                        fontSize = 11.sp,
                                        fontWeight = if (grams == preset) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = ChipDefaults.chipColors(
                                    backgroundColor = if (grams == preset) MaterialTheme.colors.primary else Color(0xFF26262B),
                                    contentColor = if (grams == preset) Color.Black else Color.White
                                )
                            )
                        }
                    }
                }

                // Meal slot selector (Tap to cycle)
                item {
                    val slots = strings.mealSlots
                    val currentSlot = slots[selectedSlotIndex.coerceIn(slots.indices)]
                    Chip(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        onClick = {
                            selectedSlotIndex = (selectedSlotIndex + 1) % slots.size
                        },
                        label = {
                            Text(
                                text = strings.mealLabel(currentSlot.name),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = strings.tapToChange,
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        },
                        colors = ChipDefaults.chipColors(backgroundColor = Color(0xFF1E1E22))
                    )
                }

                // Confirm / Add or Save Button
                item {
                    val slots = strings.mealSlots
                    val currentSlot = slots[selectedSlotIndex.coerceIn(slots.indices)]
                    val buttonLabel = if (isEditMode) strings.saveButton else strings.addButton
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        onClick = {
                            if (isSubmitting) return@Button
                            isSubmitting = true
                            scope.launch {
                                val (success, message) = if (editContext != null) {
                                    val isLiquid = WatchNutrientParser.isLiquidUnit(baseUnitTitle)
                                    val optimisticUnitText = "$grams ${if (isLiquid) "ml" else "g"}"
                                    val req = WearEditFoodRequest(
                                        entryId = editContext.entryId,
                                        foodGuid = food.id,
                                        title = food.title,
                                        url = food.url.orEmpty(),
                                        multiplier = grams.toString(),
                                        unitGuid = baseUnitGuid,
                                        unitTitle = baseUnitTitle,
                                        currentMealSlotId = editContext.currentMealSlotId,
                                        targetMealSlotId = currentSlot.id,
                                        date = WatchMealTimeUtils.getTodayDateString()
                                    )
                                    val res = dataManager.editFoodEntry(
                                        request = req,
                                        optimisticGrams = grams,
                                        optimisticUnitText = optimisticUnitText,
                                        targetMealTitle = currentSlot.name
                                    )
                                    res.success to res.message
                                } else {
                                    val req = WearAddFoodRequest(
                                        guid = food.id,
                                        title = food.title,
                                        multiplier = grams.toString(),
                                        diaryTimeGuid = currentSlot.id,
                                        date = WatchMealTimeUtils.getTodayDateString(),
                                        unitGuid = baseUnitGuid,
                                        unitTitle = baseUnitTitle,
                                        url = food.url.orEmpty()
                                    )
                                    val res = dataManager.addFood(req)
                                    res.success to res.message
                                }
                                isSubmitting = false
                                submitResult = Pair(success, message)
                                if (success) {
                                    delay(1200)
                                    onSuccess()
                                } else {
                                    delay(2000)
                                    submitResult = null
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.primaryButtonColors()
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                indicatorColor = Color.Black
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, contentDescription = buttonLabel)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = buttonLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}
