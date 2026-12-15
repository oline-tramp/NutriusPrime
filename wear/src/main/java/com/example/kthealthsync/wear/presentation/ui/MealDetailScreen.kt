package com.example.kthealthsync.wear.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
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
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.kthealthsync.wear.data.WatchDataManager
import com.example.kthealthsync.wear.data.WatchNutrientParser
import com.example.kthealthsync.wear.data.WearLoggedFood
import com.example.kthealthsync.wear.presentation.LocalWearStrings
import com.example.kthealthsync.wear.presentation.RotaryBus
import com.example.kthealthsync.wear.presentation.theme.EmeraldPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val DeleteRed = Color(0xFFEF5350)
private val MealCardBg = Color(0xFF1A1B20)
private val MutedGray = Color(0xFF9EA2AB)

@Composable
fun MealDetailScreen(
    mealId: String,
    dataManager: WatchDataManager,
    onAddToMeal: (String) -> Unit,
    onEditFood: (WearLoggedFood) -> Unit
) {
    val strings = LocalWearStrings.current
    val listState = rememberScalingLazyListState(
        initialCenterItemIndex = 0,
        initialCenterItemScrollOffset = 0
    )
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val snapshot by dataManager.todaySnapshot.collectAsState()
    val meal = remember(snapshot, mealId) {
        snapshot?.meals?.firstOrNull { it.id == mealId }
    }
    val mealName = remember(mealId, meal?.title, strings) {
        strings.mealSlotName(mealId, meal?.title.orEmpty())
    }

    var confirmingEntryId by remember { mutableStateOf<String?>(null) }
    var deletingEntryId by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2000)
            statusMessage = null
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RotaryBus.events.collect { delta ->
                listState.scrollBy(-delta * 80f)
            }
        }
    }

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onRotaryScrollEvent { event ->
                    scope.launch {
                        listState.scrollBy(event.verticalScrollPixels)
                    }
                    true
                }
        ) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                autoCentering = null,
                contentPadding = PaddingValues(top = 28.dp, bottom = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = mealName,
                                color = MaterialTheme.colors.primary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val totalKcal = meal?.kcal ?: 0
                            Text(
                                text = strings.kcalValue(totalKcal),
                                color = MutedGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                item(key = "add_cta") {
                    CompactChip(
                        onClick = { onAddToMeal(mealId) },
                        label = {
                            Text(
                                text = strings.addButton,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.addButton,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = ChipDefaults.chipColors(
                            backgroundColor = EmeraldPrimary,
                            contentColor = Color.Black
                        )
                    )
                }

                if (statusMessage != null) {
                    item(key = "status") {
                        Text(
                            text = statusMessage.orEmpty(),
                            fontSize = 11.sp,
                            color = EmeraldPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                    }
                }

                val itemsList = meal?.items.orEmpty()
                if (itemsList.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = strings.mealEmpty,
                            fontSize = 12.sp,
                            color = MutedGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    items(itemsList, key = { item -> "${item.id}_${item.title}_${item.kcal}" }) { food ->
                        val isEditable = food.id.isNotBlank() &&
                            !food.isPersonalMeal &&
                            WatchNutrientParser.parsePortionGrams(food.unit).roundToInt() > 0
                        LoggedFoodRow(
                            food = food,
                            kcalLabel = strings.unitKcal,
                            deleteConfirmLabel = strings.deleteConfirm,
                            deleteContentDescription = strings.deleteContentDescription,
                            isEditable = isEditable,
                            isConfirming = confirmingEntryId == food.id && food.id.isNotBlank(),
                            isDeleting = deletingEntryId == food.id && food.id.isNotBlank(),
                            onEditClick = {
                                if (isEditable && deletingEntryId == null) {
                                    confirmingEntryId = null
                                    onEditFood(food)
                                }
                            },
                            onRequestDelete = {
                                if (food.id.isNotBlank()) {
                                    confirmingEntryId = food.id
                                }
                            },
                            onConfirmDelete = {
                                if (food.id.isBlank() || deletingEntryId != null) return@LoggedFoodRow
                                confirmingEntryId = null
                                deletingEntryId = food.id
                                scope.launch {
                                    val res = dataManager.deleteFoodEntry(food.id)
                                    deletingEntryId = null
                                    statusMessage = res.message ?: if (res.success) strings.deletedSuccess else strings.genericError
                                }
                            },
                            onCancelConfirm = {
                                if (confirmingEntryId == food.id) confirmingEntryId = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoggedFoodRow(
    food: WearLoggedFood,
    kcalLabel: String,
    deleteConfirmLabel: String,
    deleteContentDescription: String,
    isEditable: Boolean,
    isConfirming: Boolean,
    isDeleting: Boolean,
    onEditClick: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelConfirm: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MealCardBg)
            .clickable(enabled = isConfirming || (isEditable && !isDeleting)) {
                if (isConfirming) onCancelConfirm() else onEditClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = food.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val subtitle = buildString {
                if (!food.unit.isNullOrBlank()) {
                    append(food.unit)
                    append(" · ")
                }
                append("${food.kcal} $kcalLabel")
            }
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = EmeraldPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (food.id.isNotBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            when {
                isDeleting -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        indicatorColor = DeleteRed
                    )
                }
                isConfirming -> {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DeleteRed)
                            .clickable(onClick = onConfirmDelete)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = deleteConfirmLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF282930))
                            .clickable(onClick = onRequestDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = deleteContentDescription,
                            tint = Color(0xFFB5B9C2),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
