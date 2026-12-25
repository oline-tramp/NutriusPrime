package com.example.kthealthsync.ui.redesign

import android.app.DatePickerDialog
import android.content.DialogInterface
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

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
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current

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

    val snackbarHostState = remember { SnackbarHostState() }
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

    val dateSensitiveInteraction = showMoveDialog || showDeleteDialog || showCloneDialog ||
        showEditSheet || selectedEntryIds.isNotEmpty()
    DisposableEffect(dateSensitiveInteraction) {
        val release = if (dateSensitiveInteraction) viewModel.holdDate() else null
        onDispose { release?.invoke() }
    }

    val allValidFoods = remember(uiState) {
        (uiState as? DashboardUiState.Success)?.diaryResponse?.data?.times
            ?.flatMap { it.foodstuff ?: emptyList() } ?: emptyList()
    }
    val allValidIds = remember(allValidFoods) {
        allValidFoods.mapNotNull { it.id }.toSet()
    }
    LaunchedEffect(allValidIds) {
        selectedEntryIds = selectedEntryIds.intersect(allValidIds)
    }

    val activePopupData = remember(activePopupKey, uiState, strings) {
        val summary = (uiState as? DashboardUiState.Success)?.summary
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

    Scaffold(
        containerColor = RedesignColors.Canvas,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 78.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = RedesignColors.Elevated,
                    contentColor = RedesignColors.TextPrimary,
                    actionColor = RedesignColors.Mint,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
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
                                    viewModel.selectDate(LocalDate.of(year, month + 1, dayOfMonth))
                                },
                                selectedDate.year,
                                selectedDate.monthValue - 1,
                                selectedDate.dayOfMonth
                            )
                            dialog.datePicker.maxDate = System.currentTimeMillis()
                            dialog.setButton(DialogInterface.BUTTON_NEUTRAL, strings.dateToday) { _, _ ->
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
                            onClick = { viewModel.selectToday() },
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
                                if (uiState is DashboardUiState.Success) showShareDialog = true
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
                                .clickable(onClick = onDebugClick),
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
                            .clickable(onClick = onSettingsClick),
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
                onRefresh = { viewModel.refresh(silent = true) },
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
                modifier = Modifier.fillMaxSize()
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
                        onSelectDate = { viewModel.selectDate(it) },
                        onPrevWeek = { viewModel.selectDate(selectedDate.minusDays(7)) },
                        onNextWeek = {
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
                            val summary = state.summary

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
                                diaryResponse = state.diaryResponse,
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
                                onAddFoodToMeal = { mealId -> onAddFoodClick(mealId) },
                                onEditFood = { food, mealId ->
                                    editTarget = food to mealId
                                    showEditSheet = true
                                },
                                onSwipeClone = { food, mealId ->
                                    editTarget = null
                                    singleCloneTargetFood = food
                                    showCloneDialog = true
                                },
                                onSwipeDelete = { food, mealId ->
                                    val entryId = food.id ?: return@RedesignMealsSection
                                    val foodTitle = food.title ?: food.name ?: food.nazev ?: strings.unnamedFood
                                    viewModel.deleteEntries(setOf(entryId)) { success ->
                                        if (success) {
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val res = snackbarHostState.showSnackbar(
                                                    message = String.format(strings.entryDeletedUndo, foodTitle),
                                                    actionLabel = strings.undoAction,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    viewModel.cloneEntries(listOf(food), mealId, null) { restored ->
                                                        if (!restored) {
                                                            Toast.makeText(context, strings.saveError, Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Toast.makeText(context, strings.deleteError, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(92.dp))
                }
            }

            // Floating Thumb-Zone Quick-Log Dock (when not multi-selecting)
            AnimatedVisibility(
                visible = selectedEntryIds.isEmpty(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                QuickLogDock(
                    onSearchClick = { onAddFoodClick(null) },
                    onAiClick = { onAiDraftClick(null) },
                    onScanClick = { onScanBarcodeClick(null) }
                )
            }

            // Floating Multi-Select Action Bar (replaces Quick-Log Dock when items are selected)
            AnimatedVisibility(
                visible = selectedEntryIds.isNotEmpty(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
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
                        summary = state.summary,
                        goals = nutrientGoals,
                        diaryResponse = state.diaryResponse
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
            val allTimes = (uiState as? DashboardUiState.Success)?.diaryResponse?.data?.times.orEmpty()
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
                    val entryId = food.id
                    if (!entryId.isNullOrBlank()) {
                        viewModel.deleteEntries(setOf(entryId)) { success ->
                            Toast.makeText(
                                context,
                                if (success) strings.deleteSuccess else strings.deleteError,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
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
                            viewModel.deleteEntries(targetIds) { success ->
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
    onSwipeDelete: (Foodstuff, String) -> Unit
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
                                    val inMultiSelect = selectedEntryIds.isNotEmpty()
                                    val isSelected = foodId.isNotBlank() && foodId in selectedEntryIds

                                    RedesignFoodEntryRow(
                                        food = food,
                                        inMultiSelect = inMultiSelect,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (inMultiSelect && foodId.isNotBlank()) {
                                                onToggleSelect(foodId)
                                            } else {
                                                onEditFood(food, mealId)
                                            }
                                        },
                                        onLongClick = {
                                            if (foodId.isNotBlank()) onLongPressSelect(foodId)
                                        },
                                        onSwipeClone = { onSwipeClone(food, mealId) },
                                        onSwipeDelete = { onSwipeDelete(food, mealId) }
                                    )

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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun RedesignFoodEntryRow(
    food: Foodstuff,
    inMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeClone: () -> Unit,
    onSwipeDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val title = food.title ?: food.name ?: food.nazev ?: strings.unnamedFood
    val kcal = round(NutrientParser.parseNutrient(food.energy)).toLong()
    val protein = round(NutrientParser.parseNutrient(food.protein)).toLong()
    val carbs = round(NutrientParser.parseNutrient(food.carbohydrate)).toLong()
    val fat = round(NutrientParser.parseNutrient(food.fat)).toLong()

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeDelete()
                    false
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeClone()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { it * 0.35f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !inMultiSelect,
        enableDismissFromEndToStart = !inMultiSelect,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> RedesignColors.SuccessBg
                SwipeToDismissBoxValue.EndToStart -> RedesignColors.DangerBg
                else -> Color.Transparent
            }
            val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = alignment
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = strings.cloneAction, tint = RedesignColors.Success, modifier = Modifier.size(18.dp))
                            Text(strings.cloneAction, color = RedesignColors.Success, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(strings.deleteAction, color = RedesignColors.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Default.Delete, contentDescription = strings.deleteAction, tint = RedesignColors.Danger, modifier = Modifier.size(18.dp))
                        }
                    }
                    else -> {}
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isSelected) RedesignColors.MintBg else RedesignColors.Card)
                .combinedClickable(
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
private fun QuickLogDock(
    onSearchClick: () -> Unit,
    onAiClick: () -> Unit,
    onScanClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val outerRadius = 24.dp
    val dockPadding = 6.dp
    val innerShape = RoundedCornerShape(outerRadius - dockPadding) // exact concentric 18dp

    Surface(
        shape = RoundedCornerShape(outerRadius),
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
            // Equal 1:1:1 width symmetrical buttons without noisy double borders
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(innerShape)
                    .background(RedesignColors.Card)
                    .clickable(onClick = onSearchClick),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = strings.quickSearchAction,
                        tint = RedesignColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.quickSearchAction,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedesignColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(innerShape)
                    .background(RedesignColors.AiPurpleBg)
                    .clickable(onClick = onAiClick),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = strings.quickAiAction,
                        tint = RedesignColors.AiPurple,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = strings.quickAiAction,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RedesignColors.AiPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(innerShape)
                    .background(RedesignColors.Mint)
                    .clickable(onClick = onScanClick),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.QrCodeScanner,
                        contentDescription = strings.scanBarcode,
                        tint = Color(0xFF061511),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.quickScanAction,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF061511),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
