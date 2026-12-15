package com.example.kthealthsync.wear.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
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
import com.example.kthealthsync.wear.data.WatchMealTimeUtils
import com.example.kthealthsync.wear.data.WearTodaySnapshot
import com.example.kthealthsync.wear.presentation.LocalWearStrings
import com.example.kthealthsync.wear.presentation.RotaryBus
import com.example.kthealthsync.wear.presentation.WearStrings
import com.example.kthealthsync.wear.presentation.theme.AmberSecondary
import com.example.kthealthsync.wear.presentation.theme.EmeraldPrimary
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private val ProteinColor = Color(0xFFE57373)
private val FatColor = Color(0xFFFFD54F)
private val CarbsColor = Color(0xFF64B5F6)
private val WaterColor = Color(0xFF29B6F6)
private val FiberColor = Color(0xFF81C784)
private val VegFruitColor = Color(0xFF66BB6A)
private val SugarColor = Color(0xFFCE93D8)
private val SaltColor = Color(0xFFB0BEC5)
private val SupplementColor = Color(0xFF26A69A)
private val OverLimitColor = Color(0xFFEF5350)
private val TrackColor = Color(0xFF23252A)
private val CardBgColor = Color(0xFF1A1B20)
private val MutedTextColor = Color(0xFF9EA2AB)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(
    dataManager: WatchDataManager,
    onAddClick: () -> Unit,
    onMealClick: (mealId: String) -> Unit
) {
    val strings = LocalWearStrings.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val listState = rememberScalingLazyListState(
        initialCenterItemIndex = 0,
        initialCenterItemScrollOffset = 0
    )
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val rawSnapshot by dataManager.todaySnapshot.collectAsState()
    val isRefreshing by dataManager.isRefreshingToday.collectAsState()
    val todayDate = remember { WatchMealTimeUtils.getTodayDateString() }
    val snapshot = remember(rawSnapshot, todayDate) {
        val current = rawSnapshot
        when {
            current == null -> WearTodaySnapshot.emptyForDate(todayDate)
            current.isForDate(todayDate) -> current
            else -> WearTodaySnapshot.emptyForDate(todayDate, goalsFrom = current)
        }
    }
    val hasSyncedToday = rawSnapshot?.isForDate(todayDate) == true
    var showRemaining by remember { mutableStateOf(true) }

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    suspend fun handleRotaryScroll(scrollPx: Float) {
        if (pagerState.currentPage == 0) {
            if (scrollPx > 0f && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(1)
            }
        } else {
            val consumed = listState.scrollBy(scrollPx)
            if (scrollPx < 0f && consumed == 0f && !listState.canScrollBackward && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RotaryBus.events.collect { delta ->
                handleRotaryScroll(-delta * 80f)
            }
        }
    }

    Scaffold(
        timeText = {
            if (pagerState.currentPage == 1) {
                TimeText()
            }
        },
        positionIndicator = {
            if (pagerState.currentPage == 1) {
                PositionIndicator(scalingLazyListState = listState)
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onRotaryScrollEvent { event ->
                    scope.launch {
                        handleRotaryScroll(event.verticalScrollPixels)
                    }
                    true
                }
        ) {
            VerticalPager(
                state = pagerState,
                beyondBoundsPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page == 0) {
                    // Page 0: Full-viewport Hero (swipe up flips cleanly to the canvas below)
                    TodayHeroViewport(
                        snapshot = snapshot,
                        strings = strings,
                        showRemaining = showRemaining,
                        isRefreshing = isRefreshing,
                        heightDp = screenHeight,
                        onToggleMode = { showRemaining = !showRemaining },
                        onAddClick = onAddClick
                    )
                } else {
                    // Page 1: Free-scrolling continuous canvas (Details, Meals, Sync Footer)
                    ScalingLazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        autoCentering = null,
                        contentPadding = PaddingValues(top = 14.dp, bottom = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val secondaryRows = buildSecondaryMetrics(snapshot, strings)
                        if (secondaryRows.isNotEmpty() || snapshot.supplementCount > 0) {
                            item(key = "details_header") {
                                ListHeader {
                                    Text(
                                        text = strings.detailsHeader,
                                        color = MaterialTheme.colors.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            items(secondaryRows, key = { "metric_${it.label}" }) { metric ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CardBgColor)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    SecondaryMetricRow(metric)
                                }
                            }

                            if (snapshot.supplementCount > 0) {
                                item(key = "metric_supplements") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(CardBgColor)
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.supplementsLabel,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${snapshot.supplementCount} ${strings.unitPieces}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SupplementColor
                                        )
                                    }
                                }
                            }
                        }

                        // Meals section
                        item(key = "meals_header") {
                            ListHeader {
                                Text(
                                    text = strings.mealsHeader,
                                    color = MaterialTheme.colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (snapshot.meals.isEmpty()) {
                            item(key = "meals_empty") {
                                Text(
                                    text = if (hasSyncedToday) strings.noMealsToday else strings.emptyTodayHint,
                                    fontSize = 11.sp,
                                    color = MutedTextColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            items(snapshot.meals, key = { "meal_${it.id}_${it.title}" }) { meal ->
                                val mealName = strings.mealSlotName(meal.id, meal.title)
                                Chip(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                    onClick = { onMealClick(meal.id) },
                                    label = {
                                        Text(
                                            text = mealName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    secondaryLabel = {
                                        Text(
                                            text = "${meal.kcal} ${strings.unitKcal} · ${meal.items.size}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = ChipDefaults.chipColors(backgroundColor = CardBgColor)
                                )
                            }
                        }

                        // Footer: Updated timestamp + Refresh button
                        item(key = "footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = strings.updatedAgo(if (hasSyncedToday) snapshot.updatedAt else 0L),
                                    fontSize = 10.sp,
                                    color = MutedTextColor,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                CompactChip(
                                    onClick = {
                                        scope.launch { dataManager.refreshToday() }
                                    },
                                    enabled = !isRefreshing,
                                    label = { Text(strings.refreshButton, fontSize = 11.sp) },
                                    icon = {
                                        if (isRefreshing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                indicatorColor = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = strings.refreshButton,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeroViewport(
    snapshot: WearTodaySnapshot,
    strings: WearStrings,
    showRemaining: Boolean,
    isRefreshing: Boolean,
    heightDp: androidx.compose.ui.unit.Dp,
    onToggleMode: () -> Unit,
    onAddClick: () -> Unit
) {
    val eaten = snapshot.kcal.roundToInt()
    val goal = snapshot.kcalGoal.roundToInt()
    val hasGoal = goal > 0
    val remaining = goal - eaten
    val ratio = if (hasGoal) (snapshot.kcal / snapshot.kcalGoal).toFloat() else 0f
    val ringColor = when {
        !hasGoal -> EmeraldPrimary
        ratio > 1.05f -> OverLimitColor
        ratio >= 0.90f -> AmberSecondary
        else -> EmeraldPrimary
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp),
        contentAlignment = Alignment.Center
    ) {
        // Outer concentric 270-degree circular kcal ring + bottom-edge curved pull-up handle
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val ringInsetPx = 6.dp.toPx()
            val strokePx = 6.dp.toPx()
            val diameter = min(size.width, size.height) - ringInsetPx * 2f - strokePx
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)
            val startAngle = 135f
            val fullSweep = 270f

            drawArc(
                color = TrackColor,
                startAngle = startAngle,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val clampedRatio = ratio.coerceIn(0f, 1f)
            if (clampedRatio > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = startAngle,
                    sweepAngle = fullSweep * clampedRatio,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Curved bottom-edge drawer grabber ("smile") hinting swipe-up to Details & Meals
            val handleInsetPx = 3.5.dp.toPx()
            val handleStrokePx = 3.dp.toPx()
            val handleDiameter = min(size.width, size.height) - handleInsetPx * 2f - handleStrokePx
            val handleTopLeft = Offset(
                x = (size.width - handleDiameter) / 2f,
                y = (size.height - handleDiameter) / 2f
            )
            drawArc(
                color = Color.White.copy(alpha = 0.34f),
                startAngle = 78f,
                sweepAngle = 24f,
                useCenter = false,
                topLeft = handleTopLeft,
                size = Size(handleDiameter, handleDiameter),
                style = Stroke(width = handleStrokePx, cap = StrokeCap.Round)
            )
        }

        // Center content inside ring
        val isLargeWatch = heightDp >= 220.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (isLargeWatch) 34.dp else 22.dp,
                    bottom = if (isLargeWatch) 22.dp else 14.dp,
                    start = 34.dp,
                    end = 34.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Kcal counter (tap toggles Remaining <-> Eaten)
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleMode)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val (bigNumber, bigColor, modeLabel) = when {
                    hasGoal && showRemaining && remaining >= 0 ->
                        Triple("$remaining", Color.White, strings.remainingLabel)
                    hasGoal && showRemaining ->
                        Triple("+${-remaining}", OverLimitColor, strings.overGoalLabel)
                    hasGoal ->
                        Triple("$eaten", Color.White, strings.eatenLabel)
                    else ->
                        Triple("$eaten", Color.White, strings.unitKcal)
                }

                Text(
                    text = bigNumber,
                    fontSize = if (isLargeWatch) 32.sp else 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = bigColor,
                    maxLines = 1,
                    lineHeight = if (isLargeWatch) 34.sp else 28.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = modeLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasGoal && showRemaining && remaining < 0) OverLimitColor else ringColor,
                        maxLines = 1
                    )
                    if (isRefreshing) {
                        Spacer(modifier = Modifier.width(4.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(9.dp),
                            strokeWidth = 1.5.dp,
                            indicatorColor = ringColor
                        )
                    }
                }
                if (hasGoal) {
                    val kcalPct = (ratio * 100f).roundToInt().coerceAtLeast(0)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MutedTextColor)) {
                                append(strings.kcalOfGoal(eaten, goal))
                                append(" \u00B7 ")
                            }
                            withStyle(SpanStyle(color = ringColor, fontWeight = FontWeight.SemiBold)) {
                                append(formatPercent(kcalPct))
                            }
                        },
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLargeWatch) 14.dp else 8.dp))

            // Compact 3-column B / F / C bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MacroMiniColumn(
                    modifier = Modifier.weight(1f),
                    shortLabel = strings.proteinShort,
                    current = snapshot.protein,
                    goal = snapshot.proteinGoal,
                    accentColor = ProteinColor
                )
                MacroMiniColumn(
                    modifier = Modifier.weight(1f),
                    shortLabel = strings.fatShort,
                    current = snapshot.fat,
                    goal = snapshot.fatGoal,
                    accentColor = FatColor
                )
                MacroMiniColumn(
                    modifier = Modifier.weight(1f),
                    shortLabel = strings.carbsShort,
                    current = snapshot.carb,
                    goal = snapshot.carbGoal,
                    accentColor = CarbsColor
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Primary + Add CTA pill centered in open bottom jaw of 270-deg arc
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(EmeraldPrimary)
                    .clickable(onClick = onAddClick)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = strings.addButton,
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = strings.addButton,
                    color = Color.Black,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MacroMiniColumn(
    modifier: Modifier,
    shortLabel: String,
    current: Double,
    goal: Double,
    accentColor: Color
) {
    val currentInt = current.roundToInt()
    val goalInt = goal.roundToInt()
    val ratio = if (goal > 0.0) (current / goal).toFloat() else 0f
    val progress = ratio.coerceIn(0f, 1f)
    val pct = if (goalInt > 0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (pct != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shortLabel,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = formatPercent(pct),
                    color = if (pct > 105) AmberSecondary else Color(0xFFB0BEC5),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)) {
                        append(shortLabel)
                    }
                    append(" ")
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append("$currentInt")
                    }
                },
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TrackColor)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
            }
        }
        if (goalInt > 0) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                        append("$currentInt")
                    }
                    withStyle(SpanStyle(color = MutedTextColor)) {
                        append("/$goalInt")
                    }
                },
                fontSize = 9.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private data class SecondaryMetric(
    val label: String,
    val valueText: String,
    val progress: Float,
    val color: Color,
    val percent: Int? = null,
    val isLimit: Boolean = false
)

private fun formatPercent(pct: Int): String = if (pct > 999) "999+%" else "$pct%"

private fun buildSecondaryMetrics(
    snapshot: WearTodaySnapshot,
    strings: WearStrings
): List<SecondaryMetric> {
    val rows = mutableListOf<SecondaryMetric>()

    if (snapshot.waterMl > 0.0 || snapshot.waterGoalMl > 0.0) {
        val valueText = if (snapshot.waterGoalMl > 0.0) {
            val curL = String.format(Locale.US, "%.1f", snapshot.waterMl / 1000.0)
            val goalL = String.format(Locale.US, "%.1f", snapshot.waterGoalMl / 1000.0)
            "$curL / $goalL ${strings.unitLiter}"
        } else if (snapshot.waterMl >= 1000.0) {
            "${String.format(Locale.US, "%.1f", snapshot.waterMl / 1000.0)} ${strings.unitLiter}"
        } else {
            "${snapshot.waterMl.roundToInt()} ${strings.unitMl}"
        }
        val ratio = if (snapshot.waterGoalMl > 0.0) (snapshot.waterMl / snapshot.waterGoalMl).toFloat() else 0f
        val pct = if (snapshot.waterGoalMl > 0.0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null
        rows += SecondaryMetric(strings.waterLabel, valueText, ratio.coerceIn(0f, 1f), WaterColor, pct)
    }

    if (snapshot.fiber > 0.0 || snapshot.fiberGoal > 0.0) {
        val text = formatGramGoal(snapshot.fiber, snapshot.fiberGoal, strings.unitGram)
        val ratio = if (snapshot.fiberGoal > 0.0) (snapshot.fiber / snapshot.fiberGoal).toFloat() else 0f
        val pct = if (snapshot.fiberGoal > 0.0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null
        rows += SecondaryMetric(strings.fiberLabel, text, ratio.coerceIn(0f, 1f), FiberColor, pct)
    }

    if (snapshot.vegFruitGrams > 0.0 || snapshot.vegFruitGoalGrams > 0.0) {
        val text = formatGramGoal(snapshot.vegFruitGrams, snapshot.vegFruitGoalGrams, strings.unitGram)
        val ratio = if (snapshot.vegFruitGoalGrams > 0.0) (snapshot.vegFruitGrams / snapshot.vegFruitGoalGrams).toFloat() else 0f
        val pct = if (snapshot.vegFruitGoalGrams > 0.0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null
        rows += SecondaryMetric(strings.vegFruitLabel, text, ratio.coerceIn(0f, 1f), VegFruitColor, pct)
    }

    if (snapshot.sugar > 0.0 || snapshot.sugarGoal > 0.0) {
        val text = formatGramGoal(snapshot.sugar, snapshot.sugarGoal, strings.unitGram)
        val ratio = if (snapshot.sugarGoal > 0.0) (snapshot.sugar / snapshot.sugarGoal).toFloat() else 0f
        val pct = if (snapshot.sugarGoal > 0.0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null
        val barColor = if (snapshot.sugarGoal > 0.0 && ratio > 1.0f) OverLimitColor else SugarColor
        rows += SecondaryMetric(strings.sugarLabel, text, ratio.coerceIn(0f, 1f), barColor, pct, isLimit = true)
    }

    if (snapshot.salt > 0.0 || snapshot.saltGoal > 0.0) {
        val cur = String.format(Locale.US, "%.1f", snapshot.salt)
        val text = if (snapshot.saltGoal > 0.0) {
            "$cur / ${String.format(Locale.US, "%.1f", snapshot.saltGoal)} ${strings.unitGram}"
        } else {
            "$cur ${strings.unitGram}"
        }
        val ratio = if (snapshot.saltGoal > 0.0) (snapshot.salt / snapshot.saltGoal).toFloat() else 0f
        val pct = if (snapshot.saltGoal > 0.0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null
        val barColor = if (snapshot.saltGoal > 0.0 && ratio > 1.0f) OverLimitColor else SaltColor
        rows += SecondaryMetric(strings.saltLabel, text, ratio.coerceIn(0f, 1f), barColor, pct, isLimit = true)
    }

    return rows
}

private fun formatGramGoal(value: Double, goal: Double, gramUnit: String): String {
    val cur = value.roundToInt()
    val g = goal.roundToInt()
    return if (g > 0) "$cur / $g $gramUnit" else "$cur $gramUnit"
}

@Composable
private fun SecondaryMetricRow(metric: SecondaryMetric) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metric.label,
                fontSize = 10.5.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = metric.valueText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = metric.color,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(TrackColor)
            ) {
                if (metric.progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(metric.progress)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(metric.color)
                    )
                }
            }
            if (metric.percent != null) {
                Spacer(modifier = Modifier.width(6.dp))
                val pctColor = when {
                    metric.isLimit && metric.percent > 100 -> OverLimitColor
                    !metric.isLimit && metric.percent > 105 -> AmberSecondary
                    else -> Color(0xFFB0BEC5)
                }
                Text(
                    text = formatPercent(metric.percent),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pctColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
