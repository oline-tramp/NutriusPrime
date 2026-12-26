package com.example.kthealthsync.ui.redesign

import android.app.DatePickerDialog
import android.content.DialogInterface
import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.BuildConfig
import com.example.kthealthsync.Foodstuff
import com.example.kthealthsync.MealTime
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.domain.model.DailySummary
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.time.LocalCalendarDay
import com.example.kthealthsync.domain.time.dateLabel
import com.example.kthealthsync.domain.util.DailyShareFormatter
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.domain.util.NutrientParser
import com.example.kthealthsync.ui.dashboard.CloneEntriesDialog
import com.example.kthealthsync.ui.dashboard.DashboardSkeleton
import com.example.kthealthsync.ui.dashboard.DashboardUiState
import com.example.kthealthsync.ui.dashboard.DashboardViewModel
import com.example.kthealthsync.ui.dashboard.MoveEntriesDialog
import com.example.kthealthsync.ui.dashboard.RecursiveBreakdownItem
import com.example.kthealthsync.ui.dashboard.ShareOptionsDialog
import com.example.kthealthsync.ui.dashboard.rememberShimmerBrush
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedesignDashboardScreen(
    viewModel: DashboardViewModel,
    onSettingsClick: () -> Unit,
    onDebugClick: () -> Unit,
    onAddFoodClick: (mealTimeGuid: String?) -> Unit,
    onAiDraftClick: (mealTimeGuid: String?) -> Unit,
    onScanBarcodeClick: (mealTimeGuid: String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current

    val selectedDate by viewModel.selectedDate.collectAsState()
    val withMeals by viewModel.withMeals.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val nutrientGoals by viewModel.nutrientGoals.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()

    val today = LocalCalendarDay.current.date
    val isToday = selectedDate == today
    val dateDisplay = dateLabel(selectedDate, today, strings, compact = true)
    val dateStr = selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    var activePopupKey by remember { mutableStateOf<String?>(null) }
    var showShareDialog by remember { mutableStateOf(false) }

    var selectedEntryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var singleMoveTargetId by remember { mutableStateOf<String?>(null) }
    var singleDeleteTargetId by remember { mutableStateOf<String?>(null) }
    var showCloneDialog by remember { mutableStateOf(false) }
    var singleCloneTargetFood by remember { mutableStateOf<Foodstuff?>(null) }
    var showEditSheet by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Pair<Foodstuff, String>?>(null) }

    // Deferred deletion queue for Telegram-style Undo banner (strictly scoped to LocalDate)
    var pendingDeletes by remember { mutableStateOf<List<PendingDeletion>>(emptyList()) }
    var undoSessionKey by remember { mutableIntStateOf(0) }
    val latestPendingDeletes by rememberUpdatedState(pendingDeletes)

    fun flushPendingDeletes(onlyOtherThanDate: LocalDate? = null) {
        val current = latestPendingDeletes
        if (current.isEmpty()) return
        val (toFlush, toKeep) = if (onlyOtherThanDate == null) {
            current to emptyList()
        } else {
            current.partition { it.date != onlyOtherThanDate }
        }
        if (toFlush.isEmpty()) return
        pendingDeletes = toKeep
        toFlush.groupBy { it.date }.forEach { (entryDate, group) ->
            val realIds = filterRealEntryIds(group.map { it.entryId })
            if (realIds.isNotEmpty()) {
                viewModel.deleteEntries(realIds, targetDate = entryDate) { success ->
                    if (!success) {
                        Toast.makeText(context, strings.deleteError, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    fun enqueuePendingDelete(food: Foodstuff, entryDate: LocalDate, mealId: String, mealName: String) {
        val entryId = food.id ?: return
        if (isOptimisticTempId(entryId)) return
        if (pendingDeletes.any { it.entryId == entryId && it.date == entryDate }) return
        val title = food.title ?: food.name ?: food.nazev ?: strings.unnamedFood
        val kcal = round(NutrientParser.parseNutrient(food.energy)).toLong()
        pendingDeletes = pendingDeletes + PendingDeletion(
            entryId = entryId,
            date = entryDate,
            food = food,
            mealId = mealId,
            mealName = mealName,
            title = title,
            kcal = kcal
        )
        undoSessionKey++
    }

    val latestFlushPendingDeletes by rememberUpdatedState { flushPendingDeletes() }

    // Whenever selectedDate changes (from swipe, picker, week strip, or midnight rollover),
    // immediately commit any pending deletions belonging to another date and reset ephemeral selections.
    LaunchedEffect(selectedDate) {
        flushPendingDeletes(onlyOtherThanDate = selectedDate)
        selectedEntryIds = emptySet()
        activePopupKey = null
        singleMoveTargetId = null
        singleDeleteTargetId = null
        singleCloneTargetFood = null
    }

    DisposableEffect(Unit) {
        onDispose {
            latestPendingDeletes.groupBy { it.date }.forEach { (entryDate, group) ->
                val realIds = filterRealEntryIds(group.map { it.entryId })
                if (realIds.isNotEmpty()) {
                    viewModel.deleteEntries(realIds, targetDate = entryDate)
                }
            }
        }
    }

    val daySwipeBlocked = showMoveDialog || showDeleteDialog || showCloneDialog ||
        showEditSheet || selectedEntryIds.isNotEmpty()
    val dateSensitiveInteraction = daySwipeBlocked || pendingDeletes.isNotEmpty()
    DisposableEffect(dateSensitiveInteraction) {
        val release = if (dateSensitiveInteraction) viewModel.holdDate() else null
        onDispose { release?.invoke() }
    }

    // Strictly gate displayed diary & summary to selectedDate so data from another day can NEVER render or be swiped under a new date.
    val currentDaySuccessState = (uiState as? DashboardUiState.Success)?.takeIf { it.date == selectedDate }
    val pendingForSelectedDate = remember(pendingDeletes, selectedDate) {
        pendingDeletesForDate(pendingDeletes, selectedDate)
    }
    val pendingIdsForSelectedDate = remember(pendingForSelectedDate) {
        pendingForSelectedDate.map { it.entryId }.toSet()
    }
    val pendingFoodsForSelectedDate = remember(pendingForSelectedDate) {
        pendingForSelectedDate.map { it.food }
    }

    val effectiveDiaryResponse = remember(currentDaySuccessState?.diaryResponse, pendingIdsForSelectedDate) {
        filterPendingFoodsFromDiary(currentDaySuccessState?.diaryResponse, pendingIdsForSelectedDate)
    }
    val effectiveSummary = remember(currentDaySuccessState?.summary, pendingFoodsForSelectedDate) {
        currentDaySuccessState?.summary?.let { subtractPendingFoodsFromSummary(it, pendingFoodsForSelectedDate) }
    }

    val allValidFoods = remember(effectiveDiaryResponse) {
        effectiveDiaryResponse?.data?.times
            ?.flatMap { it.foodstuff ?: emptyList() }
            ?.filterNot { isOptimisticTempId(it.id) } ?: emptyList()
    }
    val allValidIds = remember(allValidFoods) {
        allValidFoods.mapNotNull { it.id }.toSet()
    }
    LaunchedEffect(allValidIds) {
        selectedEntryIds = selectedEntryIds.intersect(allValidIds)
    }

    val activePopupData = remember(activePopupKey, effectiveSummary, strings) {
        val summary = effectiveSummary
        if (activePopupKey == null || summary == null) null
        else when (activePopupKey) {
            "energy" -> Triple("${strings.energy} (${strings.kcalUnit})", summary.kcalBreakdown, strings.kcalUnit)
            "protein" -> Triple(strings.protein, summary.proteinBreakdown, "g")
            "fat" -> Triple(strings.fat, summary.fatBreakdown, "g")
            "carbs" -> Triple(strings.carbs, summary.carbBreakdown, "g")
            "water" -> Triple(strings.water, summary.waterBreakdown, "ml")
            "fiber" -> Triple(strings.fiber, summary.fiberBreakdown, "g")
            "sugar" -> Triple(strings.sugar, summary.sugarBreakdown, "g")
            "salt" -> Triple(strings.salt, summary.saltBreakdown, "g")
            "veg" -> Triple(strings.veg, summary.vegBreakdown, "g")
            "fruit" -> Triple(strings.fruit, summary.fruitBreakdown, "g")
            "veg_fruit" -> Triple(strings.vegFruitTotal, summary.vegFruitBreakdown, "g")
            "supps" -> Triple(strings.supps, summary.supplementBreakdown, strings.pcs)
            else -> null
        }
    }

    val displayLocale = remember(strings.language) {
        when (strings.language) {
            AppLanguage.CS -> Locale("cs")
            AppLanguage.EN -> Locale.ENGLISH
            else -> Locale("ru")
        }
    }

    // Horizontal day-swipe state (restored from classic dashboard with strict angle lock)
    var daySwipeDragPx by remember { mutableFloatStateOf(0f) }
    val daySwipeThresholdPx = with(density) { 72.dp.toPx() }
    val latestSelectedDate by rememberUpdatedState(selectedDate)
    val latestToday by rememberUpdatedState(today)
    val latestDaySwipeBlocked by rememberUpdatedState(daySwipeBlocked)

    Scaffold(
        containerColor = RedesignColors.Canvas,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            val dialog = DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    flushPendingDeletes()
                                    viewModel.selectDate(LocalDate.of(year, month + 1, dayOfMonth))
                                },
                                selectedDate.year,
                                selectedDate.monthValue - 1,
                                selectedDate.dayOfMonth
                            )
                            dialog.datePicker.maxDate = System.currentTimeMillis()
                            dialog.setButton(DialogInterface.BUTTON_NEUTRAL, strings.dateToday) { _, _ ->
                                flushPendingDeletes()
                                viewModel.selectToday()
                            }
                            dialog.show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = RedesignColors.Card,
                        border = BorderStroke(1.dp, RedesignColors.Border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = dateDisplay,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = RedesignColors.TextPrimary,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = RedesignColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (!isToday) {
                        Surface(
                            onClick = {
                                flushPendingDeletes()
                                viewModel.selectToday()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = RedesignColors.MintBg,
                            border = BorderStroke(1.dp, RedesignColors.MintBorder)
                        ) {
                            Text(
                                text = strings.dateToday,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RedesignColors.Mint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RedesignColors.Card)
                            .border(1.dp, RedesignColors.Border, RoundedCornerShape(10.dp))
                            .clickable {
                                if (currentDaySuccessState != null) showShareDialog = true
                                else Toast.makeText(context, strings.noDiaryEntries, Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = strings.shareDayTitle,
                            tint = RedesignColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (BuildConfig.DEBUG) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RedesignColors.Card)
                                .border(1.dp, RedesignColors.Border, RoundedCornerShape(10.dp))
                                .clickable {
                                    flushPendingDeletes()
                                    onDebugClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = "Debug",
                                tint = RedesignColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RedesignColors.Card)
                            .border(1.dp, RedesignColors.Border, RoundedCornerShape(10.dp))
                            .clickable {
                                flushPendingDeletes()
                                onSettingsClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = strings.settingsTitle,
                            tint = RedesignColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize()
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    flushPendingDeletes()
                    viewModel.refresh(silent = true)
                },
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                        containerColor = RedesignColors.Elevated,
                        color = RedesignColors.Mint
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(viewConfig.touchSlop, daySwipeThresholdPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestDaySwipeBlocked) return@awaitEachGesture
                            val pointerId = down.id
                            var totalDx = 0f
                            var totalDy = 0f
                            var axis = SwipeLockAxis.UNDECIDED
                            var wasArmed = false

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        if (axis == SwipeLockAxis.HORIZONTAL) {
                                            val canGoForward = latestSelectedDate.isBefore(latestToday)
                                            if (totalDx >= daySwipeThresholdPx) {
                                                latestFlushPendingDeletes()
                                                viewModel.prevDay()
                                            } else if (totalDx <= -daySwipeThresholdPx && canGoForward) {
                                                latestFlushPendingDeletes()
                                                viewModel.nextDay()
                                            }
                                        }
                                        break
                                    }

                                    // If a child (food row swipe or vertical scroll) already consumed this event, yield immediately.
                                    if (change.isConsumed && axis != SwipeLockAxis.HORIZONTAL) {
                                        break
                                    }

                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y

                                    if (axis == SwipeLockAxis.UNDECIDED) {
                                        axis = classifySwipeAxis(
                                            totalDx = totalDx,
                                            totalDy = totalDy,
                                            touchSlop = viewConfig.touchSlop,
                                            horizontalSlopMultiplier = 2.0f,
                                            horizontalDominanceRatio = 2.2f
                                        )
                                        if (axis == SwipeLockAxis.VERTICAL) {
                                            break
                                        }
                                    }

                                    if (axis == SwipeLockAxis.HORIZONTAL) {
                                        change.consume()
                                        val canGoForward = latestSelectedDate.isBefore(latestToday)
                                        val effectiveDx = if (totalDx < 0f && !canGoForward) totalDx * 0.14f else totalDx
                                        daySwipeDragPx = effectiveDx
                                        val isArmed = totalDx >= daySwipeThresholdPx ||
                                            (totalDx <= -daySwipeThresholdPx && canGoForward)
                                        if (isArmed != wasArmed) {
                                            wasArmed = isArmed
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            } finally {
                                daySwipeDragPx = 0f
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Interactive 7-day Week Strip
                    WeekDayStrip(
                        selectedDate = selectedDate,
                        today = today,
                        locale = displayLocale,
                        onSelectDate = {
                            flushPendingDeletes()
                            viewModel.selectDate(it)
                        },
                        onPrevWeek = {
                            flushPendingDeletes()
                            viewModel.selectDate(selectedDate.minusDays(7))
                        },
                        onNextWeek = {
                            flushPendingDeletes()
                            val next = selectedDate.plusDays(7)
                            viewModel.selectDate(if (next.isAfter(today)) today else next)
                        }
                    )

                    when (val state = uiState) {
                        is DashboardUiState.Loading -> {
                            DashboardSkeleton(rememberShimmerBrush())
                        }

                        is DashboardUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = RedesignColors.Card,
                                border = BorderStroke(1.dp, RedesignColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        color = RedesignColors.Danger,
                                        fontSize = 14.sp
                                    )
                                    Button(
                                        onClick = { viewModel.refresh() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedesignColors.Mint,
                                            contentColor = Color(0xFF061511)
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(strings.retry, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        is DashboardUiState.Success -> {
                            if (state.date != selectedDate) {
                                // Never render stale data from a previous day while the newly selected day is loading
                                DashboardSkeleton(rememberShimmerBrush())
                            } else {
                                val summary = effectiveSummary ?: state.summary

                                // 2. Compact Horizontal Hero Card (Energy + 3 Macros)
                                HeroEnergyMacroCard(
                                    summary = summary,
                                    goals = nutrientGoals,
                                    onOpenPopup = { key -> activePopupKey = key }
                                )

                                // 3. ALL 8 Micronutrients & Supplements (2x4 Telemetry Grid, ALWAYS visible)
                                MicronutrientTelemetryGrid(
                                    summary = summary,
                                    goals = nutrientGoals,
                                    onOpenPopup = { key -> activePopupKey = key }
                                )

                                // 4. Expanded Meals directly on Dashboard (no outer DailyDiarySpoiler)
                                RedesignMealsSection(
                                    diaryResponse = effectiveDiaryResponse ?: state.diaryResponse,
                                    dateStr = dateStr,
                                    isToday = isToday,
                                    selectedEntryIds = selectedEntryIds,
                                    onToggleSelect = { id ->
                                        selectedEntryIds = if (id in selectedEntryIds) selectedEntryIds - id else selectedEntryIds + id
                                    },
                                    onLongPressSelect = { id ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedEntryIds = selectedEntryIds + id
                                    },
                                    onAddFoodToMeal = { mealId ->
                                        flushPendingDeletes()
                                        onAddFoodClick(mealId)
                                    },
                                    onEditFood = { food, mealId ->
                                        editTarget = food to mealId
                                        showEditSheet = true
                                    },
                                    onSwipeClone = { food, _ ->
                                        editTarget = null
                                        singleCloneTargetFood = food
                                        showCloneDialog = true
                                    },
                                    onSwipeDelete = { food, mealId, mealName ->
                                        enqueuePendingDelete(food, state.date, mealId, mealName)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (pendingForSelectedDate.isNotEmpty()) 164.dp else 92.dp))
                }
            }

            // Subtle floating day-switch indicator while swiping horizontally across dashboard
            val showDaySwipeIndicator = abs(daySwipeDragPx) > 12f &&
                (daySwipeDragPx > 0f || selectedDate.isBefore(today))
            AnimatedVisibility(
                visible = showDaySwipeIndicator,
                enter = fadeIn(tween(110)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
            ) {
                val goingPrev = daySwipeDragPx > 0f
                val targetDate = if (goingPrev) selectedDate.minusDays(1) else selectedDate.plusDays(1)
                val targetLabel = dateLabel(targetDate, today, strings, compact = true)
                val isArmed = abs(daySwipeDragPx) >= daySwipeThresholdPx
                val pillOffsetX = (daySwipeDragPx * 0.16f).coerceIn(-32f, 32f)
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232D3D).copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.dp,
                        if (isArmed) RedesignColors.Mint.copy(alpha = 0.7f) else Color(0x3DFFFFFF)
                    ),
                    shadowElevation = 14.dp,
                    modifier = Modifier.offset { IntOffset(pillOffsetX.roundToInt(), 0) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (goingPrev) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = if (isArmed) RedesignColors.Mint else RedesignColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = targetLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isArmed) RedesignColors.Mint else RedesignColors.TextPrimary
                        )
                        if (!goingPrev) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (isArmed) RedesignColors.Mint else RedesignColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Bottom floating stack: Telegram-style Undo Banner cleanly ABOVE QuickLogDock / Multi-Select Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = pendingForSelectedDate.isNotEmpty(),
                    enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
                ) {
                    TelegramUndoBanner(
                        pendingDeletes = pendingForSelectedDate,
                        sessionKey = undoSessionKey,
                        onUndo = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pendingDeletes = pendingDeletes.filterNot { it.date == selectedDate }
                        },
                        onTimeout = {
                            flushPendingDeletes()
                        }
                    )
                }

                // Floating Thumb-Zone Quick-Log Dock (when not multi-selecting)
                AnimatedVisibility(
                    visible = selectedEntryIds.isEmpty(),
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    QuickLogDock(
                        onSearchClick = {
                            flushPendingDeletes()
                            onAddFoodClick(null)
                        },
                        onAiClick = {
                            flushPendingDeletes()
                            onAiDraftClick(null)
                        },
                        onScanClick = {
                            flushPendingDeletes()
                            onScanBarcodeClick(null)
                        }
                    )
                }

                // Floating Multi-Select Action Bar (replaces Quick-Log Dock when items are selected)
                AnimatedVisibility(
                    visible = selectedEntryIds.isNotEmpty(),
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = RedesignColors.Elevated,
                        border = BorderStroke(1.dp, RedesignColors.BorderStrong),
                        shadowElevation = 16.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = String.format(strings.selectedCount, selectedEntryIds.size),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = RedesignColors.TextPrimary
                                )
                                Text(
                                    text = if (selectedEntryIds.size == allValidIds.size) strings.deselectAll else String.format(strings.selectAll, allValidIds.size),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RedesignColors.Mint,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedEntryIds = if (selectedEntryIds.size == allValidIds.size) emptySet() else allValidIds
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RedesignColors.Protein.copy(alpha = 0.2f))
                                        .clickable {
                                            singleMoveTargetId = null
                                            showMoveDialog = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = strings.moveAction,
                                        tint = RedesignColors.Protein,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RedesignColors.SuccessBg)
                                        .clickable {
                                            singleCloneTargetFood = null
                                            showCloneDialog = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = strings.cloneAction,
                                        tint = RedesignColors.Success,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RedesignColors.DangerBg)
                                        .clickable {
                                            singleDeleteTargetId = null
                                            showDeleteDialog = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = strings.deleteAction,
                                        tint = RedesignColors.Danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Breakdown Popup (reusing RecursiveBreakdownItem)
    activePopupData?.let { (title, breakdownList, unitStr) ->
        AlertDialog(
            onDismissRequest = { activePopupKey = null },
            containerColor = RedesignColors.Card,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        color = RedesignColors.TextPrimary
                    )
                    IconButton(onClick = { viewModel.toggleWithMeals(!withMeals) }) {
                        Icon(
                            imageVector = if (withMeals) Icons.Default.AccountTree else Icons.AutoMirrored.Filled.List,
                            contentDescription = if (withMeals) "Grouped" else "Ungrouped",
                            tint = if (withMeals) RedesignColors.Mint else RedesignColors.TextSecondary
                        )
                    }
                }
            },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    val total = breakdownList.sumOf { it.amount }
                    items(breakdownList) { item ->
                        RecursiveBreakdownItem(
                            item = item,
                            unitStr = unitStr,
                            grandTotal = total,
                            depth = 0,
                            onAddFood = { breakdown ->
                                val food = breakdown.originalFood ?: allValidFoods.find { f ->
                                    (f.name != null && f.name.equals(breakdown.name, ignoreCase = true)) ||
                                        (f.title != null && f.title.equals(breakdown.name, ignoreCase = true))
                                } ?: Foodstuff(name = breakdown.name, title = breakdown.name)
                                singleCloneTargetFood = food
                                showCloneDialog = true
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activePopupKey = null }) {
                    Text(strings.close, color = RedesignColors.Mint)
                }
            }
        )
    }

    // Share Dialog
    if (showShareDialog) {
        val state = uiState
        if (state is DashboardUiState.Success) {
            ShareOptionsDialog(
                dateDisplay = dateDisplay,
                onDismiss = { showShareDialog = false },
                onOptionSelected = { format, copyOnly ->
                    val shareText = DailyShareFormatter.formatDailyShareText(
                        type = format,
                        dateStr = state.date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                        summary = effectiveSummary ?: state.summary,
                        goals = nutrientGoals,
                        diaryResponse = effectiveDiaryResponse ?: state.diaryResponse
                    )
                    if (copyOnly) {
                        clipboardManager.setText(AnnotatedString(shareText))
                        Toast.makeText(context, strings.saveSuccess, Toast.LENGTH_SHORT).show()
                    } else {
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, shareText)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, format.title))
                    }
                    showShareDialog = false
                }
            )
        }
    }

    // Move Dialog
    if (showMoveDialog) {
        val targetIds = singleMoveTargetId?.let { setOf(it) } ?: selectedEntryIds
        if (targetIds.isNotEmpty()) {
            MoveEntriesDialog(
                count = targetIds.size,
                currentDate = selectedDate,
                onDismiss = {
                    showMoveDialog = false
                    singleMoveTargetId = null
                },
                onConfirm = { targetTimeId, targetDateStr ->
                    viewModel.moveEntries(targetIds, targetTimeId, targetDateStr) { success ->
                        Toast.makeText(
                            context,
                            if (success) strings.moveSuccess else strings.moveError,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    showMoveDialog = false
                    singleMoveTargetId = null
                    selectedEntryIds = emptySet()
                }
            )
        }
    }

    // Clone Dialog / Single Clone Bottom Sheet
    if (showCloneDialog) {
        val targetFoods = singleCloneTargetFood?.let { listOf(it) }
            ?: allValidFoods.filter { selectedEntryIds.contains(it.id) }
        if (targetFoods.size == 1) {
            val food = targetFoods.first()
            val allTimes = effectiveDiaryResponse?.data?.times.orEmpty()
            val currentMealId = allTimes.find { time ->
                !food.id.isNullOrBlank() && time.foodstuff?.any { it.id == food.id } == true
            }?.id ?: "1"

            RedesignEditFoodSheet(
                food = food,
                initialMealTimeId = currentMealId,
                currentDate = selectedDate,
                viewModel = viewModel,
                isClone = true,
                onDismiss = {
                    showCloneDialog = false
                    singleCloneTargetFood = null
                },
                onSuccess = {
                    Toast.makeText(context, strings.cloneSuccess, Toast.LENGTH_SHORT).show()
                    showCloneDialog = false
                    singleCloneTargetFood = null
                    selectedEntryIds = emptySet()
                    activePopupKey = null
                }
            )
        } else if (targetFoods.size > 1) {
            CloneEntriesDialog(
                count = targetFoods.size,
                currentDate = selectedDate,
                onDismiss = {
                    showCloneDialog = false
                    singleCloneTargetFood = null
                },
                onConfirm = { targetTimeId, targetDateStr ->
                    viewModel.cloneEntries(targetFoods, targetTimeId, targetDateStr) { success ->
                        Toast.makeText(
                            context,
                            if (success) strings.cloneSuccess else strings.cloneError,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    showCloneDialog = false
                    singleCloneTargetFood = null
                    selectedEntryIds = emptySet()
                }
            )
        }
    }

    // Edit Food Bottom Sheet
    if (showEditSheet) {
        editTarget?.let { (food, mealTimeId) ->
            RedesignEditFoodSheet(
                food = food,
                initialMealTimeId = mealTimeId,
                currentDate = selectedDate,
                viewModel = viewModel,
                onDismiss = {
                    showEditSheet = false
                    editTarget = null
                },
                onSuccess = {
                    Toast.makeText(context, strings.saveSuccess, Toast.LENGTH_SHORT).show()
                    showEditSheet = false
                    editTarget = null
                },
                onDelete = {
                    val matchedMeal = effectiveDiaryResponse?.data?.times?.firstOrNull { it.id == mealTimeId }
                    val mealName = if (matchedMeal != null) {
                        MealTimeUtils.getMealTimeDisplayName(matchedMeal, strings)
                    } else {
                        MealTimeUtils.getStandardMealOptions(strings)
                            .firstOrNull { it.first == mealTimeId }?.second ?: strings.meal
                    }
                    enqueuePendingDelete(food, selectedDate, mealTimeId, mealName)
                    showEditSheet = false
                    editTarget = null
                }
            )
        }
    }

    // Multi-Delete Confirmation Dialog
    if (showDeleteDialog) {
        val targetIds = singleDeleteTargetId?.let { setOf(it) } ?: selectedEntryIds
        if (targetIds.isNotEmpty()) {
            val singleFoodTitle = if (targetIds.size == 1) {
                val targetId = targetIds.first()
                val matched = allValidFoods.firstOrNull { it.id == targetId }
                matched?.title ?: matched?.name ?: matched?.nazev ?: strings.unnamedFood
            } else ""

            AlertDialog(
                onDismissRequest = {
                    showDeleteDialog = false
                    singleDeleteTargetId = null
                },
                containerColor = RedesignColors.Card,
                title = { Text(strings.deleteConfirmTitle, color = RedesignColors.TextPrimary) },
                text = {
                    Text(
                        if (targetIds.size == 1) String.format(strings.deleteSingleConfirmText, singleFoodTitle)
                        else String.format(strings.deleteMultiConfirmText, targetIds.size),
                        color = RedesignColors.TextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteEntries(targetIds, targetDate = selectedDate) { success ->
                                Toast.makeText(
                                    context,
                                    if (success) strings.deleteSuccess else strings.deleteError,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            showDeleteDialog = false
                            singleDeleteTargetId = null
                            selectedEntryIds = emptySet()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RedesignColors.Danger)
                    ) {
                        Text(strings.deleteAction, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        singleDeleteTargetId = null
                    }) {
                        Text(strings.cancel, color = RedesignColors.TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun WeekDayStrip(
    selectedDate: LocalDate,
    today: LocalDate,
    locale: Locale,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit
) {
    val weekDays = remember(selectedDate) { QuickPortionLogic.weekDatesFor(selectedDate) }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
    val canGoNextWeek = weekDays.last().isBefore(today)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onPrevWeek),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = RedesignColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weekDays.forEach { day ->
                val isSelected = day == selectedDate
                val isTodayCell = day == today
                val isFuture = day.isAfter(today)
                val dow = remember(day, dayFmt) {
                    day.format(dayFmt).replace(".", "").take(2).uppercase(locale)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) RedesignColors.MintBg else Color.Transparent)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.dp, RedesignColors.MintBorder, RoundedCornerShape(12.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = !isFuture) { onSelectDate(day) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = dow,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = when {
                                isSelected -> RedesignColors.Mint
                                isFuture -> RedesignColors.TextMuted.copy(alpha = 0.45f)
                                else -> RedesignColors.TextMuted
                            },
                            maxLines = 1
                        )
                        Text(
                            text = day.dayOfMonth.toString(),
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected || isTodayCell) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> RedesignColors.Mint
                                isFuture -> RedesignColors.TextMuted.copy(alpha = 0.4f)
                                else -> RedesignColors.TextPrimary
                            },
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isTodayCell) RedesignColors.Mint else Color.Transparent
                                )
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = canGoNextWeek, onClick = onNextWeek),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (canGoNextWeek) RedesignColors.TextSecondary else RedesignColors.TextMuted.copy(alpha = 0.3f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HeroEnergyMacroCard(
    summary: DailySummary,
    goals: NutrientGoals,
    onOpenPopup: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val kcal = round(summary.kcal).toLong()
    val goalKcal = round(goals.kcal).toLong()
    val diff = goalKcal - kcal
    val isOver = goalKcal > 0 && diff < 0
    val progress = if (goals.kcal > 0) (summary.kcal / goals.kcal).toFloat().coerceIn(0f, 1f) else 0f
    val pct = if (goals.kcal > 0) round(summary.kcal / goals.kcal * 100.0).toLong() else 0L
    val ringColor = if (isOver) RedesignColors.Danger else RedesignColors.Mint

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = RedesignColors.Card,
        border = BorderStroke(1.dp, RedesignColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top horizontal Energy hero
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (summary.kcalBreakdown.isNotEmpty()) onOpenPopup("energy")
                    }
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (goalKcal > 0) {
                            if (isOver) strings.overGoalLabel else strings.remainingLabel
                        } else strings.eatenLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isOver) RedesignColors.Danger else RedesignColors.TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (goalKcal > 0) {
                                if (isOver) "+${abs(diff)}" else "$diff"
                            } else "$kcal",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOver) RedesignColors.Danger else RedesignColors.TextPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.alignByBaseline()
                        )
                        Text(
                            text = strings.kcalUnit,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = RedesignColors.TextSecondary,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                    if (goalKcal > 0) {
                        Text(
                            text = "$kcal / $goalKcal ${strings.kcalUnit}",
                            fontSize = 12.sp,
                            color = RedesignColors.TextMuted,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }

                // Properly inset 64dp circular progress ring (zero edge clipping)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(64.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 6.dp.toPx()
                        val half = strokeW / 2f
                        val arcTopLeft = Offset(half, half)
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        drawArc(
                            color = RedesignColors.Elevated,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(strokeW)
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Text(
                        text = if (pct > 999) "999%" else "$pct%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ringColor,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            // 3 distinct framed Macro columns so percentages & bars never bleed into neighbors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroMacroBar(
                    label = strings.protein,
                    amount = summary.protein,
                    goal = goals.protein,
                    color = RedesignColors.Protein,
                    modifier = Modifier.weight(1f),
                    onClick = { if (summary.proteinBreakdown.isNotEmpty()) onOpenPopup("protein") }
                )
                HeroMacroBar(
                    label = strings.carbs,
                    amount = summary.carb,
                    goal = goals.carbs,
                    color = RedesignColors.Carbs,
                    modifier = Modifier.weight(1f),
                    onClick = { if (summary.carbBreakdown.isNotEmpty()) onOpenPopup("carbs") }
                )
                HeroMacroBar(
                    label = strings.fat,
                    amount = summary.fat,
                    goal = goals.fat,
                    color = RedesignColors.Fat,
                    modifier = Modifier.weight(1f),
                    onClick = { if (summary.fatBreakdown.isNotEmpty()) onOpenPopup("fat") }
                )
            }
        }
    }
}

@Composable
private fun HeroMacroBar(
    label: String,
    amount: Double,
    goal: Double,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val amtInt = round(amount).toLong()
    val goalInt = round(goal).toLong()
    val progress = if (goal > 0) (amount / goal).toFloat().coerceIn(0f, 1f) else 0f
    val pct = if (goal > 0) round(amount / goal * 100.0).toLong() else null

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RedesignColors.Input)
            .border(1.dp, RedesignColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (pct != null) {
                Text(
                    text = if (pct > 999) "999%" else "$pct%",
                    fontSize = 10.5.sp,
                    color = RedesignColors.TextMuted,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = RedesignColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)) {
                    append("$amtInt")
                }
                withStyle(SpanStyle(color = RedesignColors.TextMuted, fontWeight = FontWeight.Normal, fontSize = 11.sp)) {
                    append(if (goalInt > 0) "/${goalInt}g" else "g")
                }
            },
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(RedesignColors.Elevated)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        }
    }
}

/**
 * Uniform 2x4 Telemetry Grid keeping ALL 8 micronutrients & supplements always visible on first screen.
 * Every tile shares identical height, left-aligned axis, two-tone tabular value, and bottom progress track.
 */
@Composable
private fun MicronutrientTelemetryGrid(
    summary: DailySummary,
    goals: NutrientGoals,
    onOpenPopup: (String) -> Unit
) {
    val strings = LocalAppStrings.current

    val waterLiters = summary.water / 1000.0
    val waterGoalLiters = if (goals.water >= 50.0) goals.water / 1000.0 else goals.water
    val waterPrimary = String.format(Locale.US, "%.1f", waterLiters)
    val waterSuffix = if (waterGoalLiters >= 0.5) String.format(Locale.US, "/%.1fL", waterGoalLiters) else "L"
    val waterProg = if (waterGoalLiters > 0.0) (waterLiters / waterGoalLiters).toFloat() else 0f

    val fiberPrimary = "${summary.fiber.toInt()}"
    val fiberSuffix = if (goals.fiber > 0) "/${goals.fiber.toInt()}g" else "g"
    val fiberProg = if (goals.fiber > 0) (summary.fiber / goals.fiber).toFloat() else 0f

    val sugarOver = goals.sugar > 0 && summary.sugar > goals.sugar
    val sugarPrimary = "${summary.sugar.toInt()}"
    val sugarSuffix = if (goals.sugar > 0) "/${goals.sugar.toInt()}g" else "g"
    val sugarProg = if (goals.sugar > 0) (summary.sugar / goals.sugar).toFloat() else 0f

    val saltOver = goals.salt > 0 && summary.salt > goals.salt
    val saltPrimary = String.format(Locale.US, "%.1f", summary.salt)
    val saltSuffix = if (goals.salt > 0) String.format(Locale.US, "/%.1fg", goals.salt) else "g"
    val saltProg = if (goals.salt > 0) (summary.salt / goals.salt).toFloat() else 0f

    val vfTarget = if (goals.vegFruit > 0) goals.vegFruit else 400.0
    val vfTotal = (summary.vegGrams + summary.fruitGrams).toInt()
    val vegProg = (summary.vegGrams / vfTarget).toFloat()
    val fruitProg = (summary.fruitGrams / vfTarget).toFloat()
    val vfProg = (vfTotal / vfTarget).toFloat()
    val suppProg = if (summary.supplementCount > 0) 1f else 0f

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Row 1: Water, Fiber, Sugar, Salt
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryTile(
                label = strings.water,
                primaryValue = waterPrimary,
                suffix = waterSuffix,
                progress = waterProg,
                accentColor = RedesignColors.Water,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.waterBreakdown.isNotEmpty()) onOpenPopup("water") }
            )
            TelemetryTile(
                label = strings.fiber,
                primaryValue = fiberPrimary,
                suffix = fiberSuffix,
                progress = fiberProg,
                accentColor = RedesignColors.Fiber,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.fiberBreakdown.isNotEmpty()) onOpenPopup("fiber") }
            )
            TelemetryTile(
                label = strings.sugar,
                primaryValue = sugarPrimary,
                suffix = sugarSuffix,
                progress = sugarProg,
                accentColor = if (sugarOver) RedesignColors.Danger else RedesignColors.Sugar,
                isAlert = sugarOver,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.sugarBreakdown.isNotEmpty()) onOpenPopup("sugar") }
            )
            TelemetryTile(
                label = strings.salt,
                primaryValue = saltPrimary,
                suffix = saltSuffix,
                progress = saltProg,
                accentColor = if (saltOver) RedesignColors.Danger else RedesignColors.Salt,
                isAlert = saltOver,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.saltBreakdown.isNotEmpty()) onOpenPopup("salt") }
            )
        }

        // Row 2: Veg, Fruit, Veg+Fruit Total, Supps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryTile(
                label = strings.veg,
                primaryValue = "${summary.vegGrams.toInt()}",
                suffix = "g",
                progress = vegProg,
                accentColor = RedesignColors.Veg,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.vegBreakdown.isNotEmpty()) onOpenPopup("veg") }
            )
            TelemetryTile(
                label = strings.fruit,
                primaryValue = "${summary.fruitGrams.toInt()}",
                suffix = "g",
                progress = fruitProg,
                accentColor = RedesignColors.Fruit,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.fruitBreakdown.isNotEmpty()) onOpenPopup("fruit") }
            )
            TelemetryTile(
                label = strings.vegFruitTotal,
                primaryValue = "$vfTotal",
                suffix = "/${vfTarget.toInt()}g",
                progress = vfProg,
                accentColor = RedesignColors.Veg,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.vegFruitBreakdown.isNotEmpty()) onOpenPopup("veg_fruit") }
            )
            TelemetryTile(
                label = strings.supps,
                primaryValue = "${summary.supplementCount}",
                suffix = " ${strings.pcs}",
                progress = suppProg,
                accentColor = RedesignColors.Supp,
                isAlert = false,
                modifier = Modifier.weight(1f),
                onClick = { if (summary.supplementBreakdown.isNotEmpty()) onOpenPopup("supps") }
            )
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    primaryValue: String,
    suffix: String,
    progress: Float,
    accentColor: Color,
    isAlert: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tileShape = RoundedCornerShape(12.dp)
    val bgColor = if (isAlert) RedesignColors.DangerBg else RedesignColors.Card
    val borderColor = if (isAlert) RedesignColors.Danger.copy(alpha = 0.55f) else RedesignColors.Border

    Column(
        modifier = modifier
            .height(66.dp)
            .clip(tileShape)
            .background(bgColor)
            .border(1.dp, borderColor, tileShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = RedesignColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = if (isAlert) RedesignColors.Danger else RedesignColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                ) {
                    append(primaryValue)
                }
                withStyle(
                    SpanStyle(
                        color = if (isAlert) RedesignColors.Danger.copy(alpha = 0.8f) else RedesignColors.TextMuted,
                        fontWeight = FontWeight.Normal,
                        fontSize = 10.sp
                    )
                ) {
                    append(suffix)
                }
            },
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(RedesignColors.Elevated)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
private fun RedesignMealsSection(
    diaryResponse: com.example.kthealthsync.DiaryResponse?,
    dateStr: String,
    isToday: Boolean,
    selectedEntryIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onLongPressSelect: (String) -> Unit,
    onAddFoodToMeal: (String) -> Unit,
    onEditFood: (Foodstuff, String) -> Unit,
    onSwipeClone: (Foodstuff, String) -> Unit,
    onSwipeDelete: (Foodstuff, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val standardOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }
    val activeMealId = remember(dateStr, standardOptions) {
        MealTimeUtils.getDefaultMealTimeGuid(dateStr, standardOptions)
    }

    val rawTimes = diaryResponse?.data?.times.orEmpty()
    val mergedMeals = remember(rawTimes, standardOptions) {
        val byId = rawTimes.associateBy { it.id ?: "" }
        val result = standardOptions.map { (id, fallbackLabel) ->
            byId[id] ?: MealTime(id = id, title = fallbackLabel, foodstuff = emptyList())
        }.toMutableList()
        // Include any extra meal times returned by KT beyond 1..6
        rawTimes.forEach { t ->
            val tid = t.id ?: ""
            if (tid.isNotBlank() && result.none { it.id == tid }) {
                result.add(t)
            }
        }
        result
    }

    var showEmptyMeals by rememberSaveable(dateStr) { mutableStateOf(false) }
    var collapsedMealIds by rememberSaveable(dateStr) { mutableStateOf<Set<String>>(emptySet()) }

    val primaryMeals = remember(mergedMeals, activeMealId, isToday) {
        mergedMeals.filter { m ->
            !m.foodstuff.isNullOrEmpty() || (isToday && m.id == activeMealId)
        }
    }
    val emptyMealsCount = mergedMeals.size - primaryMeals.size
    val visibleMeals = if (showEmptyMeals || primaryMeals.isEmpty()) mergedMeals else primaryMeals

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        visibleMeals.forEach { meal ->
            val mealId = meal.id ?: "1"
            key(dateStr, mealId) {
                val foods = meal.foodstuff.orEmpty()
                val isActiveNow = isToday && mealId == activeMealId
                val isExpanded = mealId !in collapsedMealIds
                val mealKcal = remember(foods) {
                    round(foods.sumOf { NutrientParser.parseNutrient(it.energy) }).toLong()
                }
                val displayName = remember(meal, strings) {
                    MealTimeUtils.getMealTimeDisplayName(meal, strings)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RedesignColors.Card,
                    border = BorderStroke(
                        1.dp,
                        if (isActiveNow) RedesignColors.MintBorder else RedesignColors.Border
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Meal Header (consistent 2-line height & non-bloated 32dp + action)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    collapsedMealIds = if (isExpanded) collapsedMealIds + mealId else collapsedMealIds - mealId
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = displayName,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RedesignColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActiveNow) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = RedesignColors.MintBg
                                        ) {
                                            Text(
                                                text = strings.activeMealBadge,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = RedesignColors.Mint,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (foods.isNotEmpty()) {
                                        Text(
                                            text = "${foods.size}",
                                            fontSize = 11.5.sp,
                                            color = RedesignColors.TextMuted
                                        )
                                    }
                                }
                                Text(
                                    text = "$mealKcal ${strings.kcalUnit}",
                                    fontSize = 12.sp,
                                    fontWeight = if (foods.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (foods.isNotEmpty()) RedesignColors.Mint else RedesignColors.TextMuted,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RedesignColors.MintBg)
                                    .clickable { onAddFoodToMeal(mealId) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = strings.add,
                                    tint = RedesignColors.Mint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = RedesignColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(color = RedesignColors.Border, thickness = 0.5.dp)
                                if (foods.isEmpty()) {
                                    Text(
                                        text = strings.noEntriesInMeal,
                                        fontSize = 12.sp,
                                        color = RedesignColors.TextMuted,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                } else {
                                    foods.forEachIndexed { idx, food ->
                                        val foodId = food.id ?: ""
                                        val isSyncing = isOptimisticTempId(food.id)
                                        val inMultiSelect = selectedEntryIds.isNotEmpty()
                                        val isSelected = !isSyncing && foodId in selectedEntryIds

                                        key(dateStr, mealId, foodId.ifBlank { "idx_$idx" }) {
                                            RedesignFoodEntryRow(
                                                food = food,
                                                dateStr = dateStr,
                                                mealId = mealId,
                                                isSyncing = isSyncing,
                                                inMultiSelect = inMultiSelect,
                                                isSelected = isSelected,
                                                onClick = {
                                                    if (isSyncing) return@RedesignFoodEntryRow
                                                    if (inMultiSelect) {
                                                        onToggleSelect(foodId)
                                                    } else {
                                                        onEditFood(food, mealId)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!isSyncing) onLongPressSelect(foodId)
                                                },
                                                onSwipeClone = {
                                                    if (!isSyncing) onSwipeClone(food, mealId)
                                                },
                                                onSwipeDelete = {
                                                    if (!isSyncing) onSwipeDelete(food, mealId, displayName)
                                                }
                                            )
                                        }

                                        if (idx < foods.lastIndex) {
                                            HorizontalDivider(
                                                color = RedesignColors.Border,
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(horizontal = 14.dp)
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

        if (emptyMealsCount > 0 && primaryMeals.isNotEmpty()) {
            TextButton(
                onClick = { showEmptyMeals = !showEmptyMeals },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = if (showEmptyMeals) strings.hideEmptyMeals
                    else String.format(strings.showEmptyMeals, mergedMeals.size),
                    fontSize = 12.5.sp,
                    color = RedesignColors.TextSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RedesignFoodEntryRow(
    food: Foodstuff,
    dateStr: String,
    mealId: String,
    isSyncing: Boolean,
    inMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeClone: () -> Unit,
    onSwipeDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val coroutineScope = rememberCoroutineScope()

    val title = food.title ?: food.name ?: food.nazev ?: strings.unnamedFood
    val kcal = round(NutrientParser.parseNutrient(food.energy)).toLong()
    val protein = round(NutrientParser.parseNutrient(food.protein)).toLong()
    val carbs = round(NutrientParser.parseNutrient(food.carbohydrate)).toLong()
    val fat = round(NutrientParser.parseNutrient(food.fat)).toLong()

    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var visualOffsetPx by remember(dateStr, mealId, food.id) { mutableFloatStateOf(0f) }
    var rawPullPx by remember(dateStr, mealId, food.id) { mutableFloatStateOf(0f) }
    var snapJob by remember(dateStr, mealId, food.id) { mutableStateOf<Job?>(null) }

    val minDeleteThresholdPx = with(density) { 136.dp.toPx() }
    val minCloneThresholdPx = with(density) { 112.dp.toPx() }
    val maxVisualPx = with(density) { 164.dp.toPx() }

    val deleteThresholdPx = computeDeleteThresholdPx(rowWidthPx, minDeleteThresholdPx)
    val cloneThresholdPx = computeCloneThresholdPx(rowWidthPx, minCloneThresholdPx)

    val isSwipingDelete = visualOffsetPx < -0.5f
    val isSwipingClone = visualOffsetPx > 0.5f
    val deleteProgress = ((-rawPullPx) / deleteThresholdPx).coerceIn(0f, 1f)
    val cloneProgress = (rawPullPx / cloneThresholdPx).coerceIn(0f, 1f)
    val isDeleteArmed = isSwipingDelete && (-rawPullPx) >= deleteThresholdPx
    val isCloneArmed = isSwipingClone && rawPullPx >= cloneThresholdPx

    val deleteBadgeScale by animateFloatAsState(
        targetValue = if (isDeleteArmed) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "deleteBadgeScale"
    )
    val cloneBadgeScale by animateFloatAsState(
        targetValue = if (isCloneArmed) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "cloneBadgeScale"
    )

    val latestOnSwipeDelete by rememberUpdatedState(onSwipeDelete)
    val latestOnSwipeClone by rememberUpdatedState(onSwipeClone)
    val latestDeleteThresholdPx by rememberUpdatedState(deleteThresholdPx)
    val latestCloneThresholdPx by rememberUpdatedState(cloneThresholdPx)

    fun animateBackToRest() {
        snapJob?.cancel()
        val startVisual = visualOffsetPx
        rawPullPx = 0f
        if (abs(startVisual) < 0.5f) {
            visualOffsetPx = 0f
            return
        }
        snapJob = coroutineScope.launch {
            animate(
                initialValue = startVisual,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
            ) { value, _ ->
                visualOffsetPx = value
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .pointerInput(dateStr, mealId, food.id, isSyncing, inMultiSelect, viewConfig.touchSlop) {
                if (inMultiSelect || isSyncing) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    var totalDx = 0f
                    var totalDy = 0f
                    var axis = SwipeLockAxis.UNDECIDED
                    var wasArmed = false
                    var triggered = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                if (axis == SwipeLockAxis.HORIZONTAL) {
                                    change.consume()
                                    val armedDelete = (-totalDx) >= latestDeleteThresholdPx
                                    val armedClone = totalDx >= latestCloneThresholdPx
                                    if (armedDelete) {
                                        triggered = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        rawPullPx = 0f
                                        visualOffsetPx = 0f
                                        latestOnSwipeDelete()
                                    } else if (armedClone) {
                                        triggered = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        animateBackToRest()
                                        latestOnSwipeClone()
                                    }
                                }
                                break
                            }

                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y

                            if (axis == SwipeLockAxis.UNDECIDED) {
                                axis = classifySwipeAxis(
                                    totalDx = totalDx,
                                    totalDy = totalDy,
                                    touchSlop = viewConfig.touchSlop,
                                    horizontalSlopMultiplier = 1.6f,
                                    horizontalDominanceRatio = 2.2f
                                )
                                if (axis == SwipeLockAxis.VERTICAL) {
                                    break
                                }
                                if (axis == SwipeLockAxis.HORIZONTAL) {
                                    snapJob?.cancel()
                                }
                            }

                            if (axis == SwipeLockAxis.HORIZONTAL) {
                                change.consume()
                                rawPullPx = totalDx
                                val threshold = if (totalDx < 0f) latestDeleteThresholdPx else latestCloneThresholdPx
                                visualOffsetPx = applyRubberBandResistance(
                                    rawOffsetPx = totalDx,
                                    thresholdPx = threshold,
                                    maxVisualPx = maxVisualPx
                                )
                                val isArmedNow = if (totalDx < 0f) {
                                    (-totalDx) >= latestDeleteThresholdPx
                                } else {
                                    totalDx >= latestCloneThresholdPx
                                }
                                if (isArmedNow != wasArmed) {
                                    wasArmed = isArmedNow
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } finally {
                        if (!triggered && (abs(visualOffsetPx) > 0.5f || abs(rawPullPx) > 0.5f)) {
                            animateBackToRest()
                        }
                    }
                }
            }
    ) {
        // Telegram-style directional reveal with circular arming progress ring
        if (isSwipingDelete || isSwipingClone) {
            val activeBg = when {
                isSwipingDelete -> RedesignColors.Danger.copy(
                    alpha = if (isDeleteArmed) 0.24f else 0.05f + 0.12f * deleteProgress
                )
                else -> RedesignColors.Success.copy(
                    alpha = if (isCloneArmed) 0.22f else 0.05f + 0.11f * cloneProgress
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(activeBg)
                    .padding(horizontal = 16.dp),
                contentAlignment = if (isSwipingClone) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (isSwipingClone) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SwipeActionBadge(
                            progress = cloneProgress,
                            isArmed = isCloneArmed,
                            accentColor = RedesignColors.Success,
                            icon = Icons.Default.ContentCopy,
                            contentDescription = strings.cloneAction,
                            modifier = Modifier.scale(cloneBadgeScale)
                        )
                        Text(
                            text = strings.cloneAction,
                            color = if (isCloneArmed) RedesignColors.TextPrimary else RedesignColors.Success,
                            fontSize = 12.sp,
                            fontWeight = if (isCloneArmed) FontWeight.Bold else FontWeight.SemiBold,
                            modifier = Modifier.alpha((cloneProgress * 1.4f).coerceIn(0.35f, 1f))
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.deleteAction,
                            color = if (isDeleteArmed) RedesignColors.TextPrimary else RedesignColors.Danger,
                            fontSize = 12.sp,
                            fontWeight = if (isDeleteArmed) FontWeight.Bold else FontWeight.SemiBold,
                            modifier = Modifier.alpha((deleteProgress * 1.4f).coerceIn(0.35f, 1f))
                        )
                        SwipeActionBadge(
                            progress = deleteProgress,
                            isArmed = isDeleteArmed,
                            accentColor = RedesignColors.Danger,
                            icon = Icons.Default.Delete,
                            contentDescription = strings.deleteAction,
                            modifier = Modifier.scale(deleteBadgeScale)
                        )
                    }
                }
            }
        }

        // Foreground food row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(visualOffsetPx.roundToInt(), 0) }
                .alpha(if (isSyncing) 0.65f else 1f)
                .background(if (isSelected) RedesignColors.MintBg else RedesignColors.Card)
                .combinedClickable(
                    enabled = !isSyncing,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (inMultiSelect) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) RedesignColors.Mint else RedesignColors.TextMuted,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = RedesignColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    food.unit?.takeIf { it.isNotBlank() }?.let { unit ->
                        Text(
                            text = unit,
                            fontSize = 11.5.sp,
                            color = RedesignColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${strings.proteinShort}$protein · ${strings.carbsShort}$carbs · ${strings.fatShort}$fat",
                        fontSize = 11.sp,
                        color = RedesignColors.TextMuted,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = RedesignColors.Mint
                )
            }

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = RedesignColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)) {
                        append("$kcal")
                    }
                    withStyle(SpanStyle(color = RedesignColors.TextMuted, fontWeight = FontWeight.Normal, fontSize = 11.sp)) {
                        append(" ${strings.kcalUnit}")
                    }
                },
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SwipeActionBadge(
    progress: Float,
    isArmed: Boolean,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.2.dp.toPx()
            if (isArmed) {
                drawCircle(color = accentColor)
            } else {
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f),
                    style = Stroke(width = strokePx)
                )
                val inset = strokePx / 2f
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isArmed) Color.White else accentColor,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun TelegramUndoBanner(
    pendingDeletes: List<PendingDeletion>,
    sessionKey: Int,
    onUndo: () -> Unit,
    onTimeout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val latestOnTimeout by rememberUpdatedState(onTimeout)
    val durationMs = 5000L
    var remainingFraction by remember(sessionKey) { mutableFloatStateOf(1f) }

    // Use real monotonic wall-clock time instead of Compose Animatable so Android's
    // "Remove animations" / animator_duration_scale=0 (or 0.5x) NEVER collapses or
    // shortens the 5-second Undo safety window.
    LaunchedEffect(sessionKey) {
        remainingFraction = 1f
        val startMs = SystemClock.elapsedRealtime()
        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - startMs
            if (elapsed >= durationMs) {
                remainingFraction = 0f
                break
            }
            remainingFraction = ((durationMs - elapsed).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            delay(50L)
        }
        latestOnTimeout()
    }

    val secondsLeft = ceil(remainingFraction * (durationMs / 1000f)).toInt().coerceIn(1, 5)
    val primaryText: String
    val secondaryText: String
    if (pendingDeletes.size == 1) {
        val item = pendingDeletes.first()
        primaryText = item.title
        secondaryText = "${String.format(strings.deletedFromMealFormat, item.mealName)} · ${item.kcal} ${strings.kcalUnit}"
    } else {
        primaryText = String.format(strings.entriesDeletedUndoCount, pendingDeletes.size)
        val distinctMeals = pendingDeletes.map { it.mealName }.distinct()
        val namesJoined = pendingDeletes.joinToString(", ") { it.title }
        secondaryText = if (distinctMeals.size == 1) {
            "${String.format(strings.deletedFromMealFormat, distinctMeals.first())}: $namesJoined"
        } else {
            namesJoined
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF232D3D),
        border = BorderStroke(1.dp, Color(0x42FFFFFF)),
        shadowElevation = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Telegram-style circular countdown timer with live numeric seconds
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 2.4.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = Color(0x2EFFFFFF),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx)
                    )
                    drawArc(
                        color = RedesignColors.Mint,
                        startAngle = -90f,
                        sweepAngle = 360f * remainingFraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = secondsLeft.toString(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedesignColors.TextPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RedesignColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = secondaryText,
                    fontSize = 12.sp,
                    color = Color(0xFFB5C3D6),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Surface(
                onClick = onUndo,
                shape = RoundedCornerShape(10.dp),
                color = RedesignColors.Mint.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, RedesignColors.Mint.copy(alpha = 0.45f))
            ) {
                Text(
                    text = strings.undoAction,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = RedesignColors.Mint,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickLogDock(
    onSearchClick: () -> Unit,
    onAiClick: () -> Unit,
    onScanClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dockPadding = 6.dp
    val controlHeight = 44.dp

    Surface(
        shape = CircleShape,
        color = RedesignColors.Elevated.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, RedesignColors.BorderStrong),
        shadowElevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dockPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Wide Search bar pill
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(controlHeight)
                    .clip(CircleShape)
                    .background(RedesignColors.Card)
                    .clickable(onClick = onSearchClick)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = strings.quickSearchAction,
                    tint = RedesignColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = strings.searchPlaceholder,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = RedesignColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Compact circular AI icon button
            Box(
                modifier = Modifier
                    .size(controlHeight)
                    .clip(CircleShape)
                    .background(RedesignColors.AiPurpleBg)
                    .clickable(onClick = onAiClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = strings.quickAiAction,
                    tint = RedesignColors.AiPurple,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Compact circular primary Scan icon button
            Box(
                modifier = Modifier
                    .size(controlHeight)
                    .clip(CircleShape)
                    .background(RedesignColors.Mint)
                    .clickable(onClick = onScanClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.QrCodeScanner,
                    contentDescription = strings.scanBarcode,
                    tint = Color(0xFF061511),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
