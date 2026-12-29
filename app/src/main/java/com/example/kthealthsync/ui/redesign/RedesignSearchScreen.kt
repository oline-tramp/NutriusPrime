package com.example.kthealthsync.ui.redesign

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.kthealthsync.AddFoodRequest
import com.example.kthealthsync.AutocompleteResponseItem
import com.example.kthealthsync.UnitOption
import com.example.kthealthsync.canToggleFavorite
import com.example.kthealthsync.domain.draft.FoodDraftParser
import com.example.kthealthsync.domain.model.AddedFoodInfo
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.util.BarcodeScannerHelper
import com.example.kthealthsync.domain.util.FoodPortionUtils
import com.example.kthealthsync.domain.util.MealTimeUtils
import com.example.kthealthsync.ui.draft.FoodDraftDialog
import com.example.kthealthsync.ui.draft.FoodDraftViewModel
import com.example.kthealthsync.ui.search.SearchViewModel
import com.example.kthealthsync.ui.search.components.CreateCustomFoodDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedesignSearchScreen(
    date: String,
    preselectedMealTimeGuid: String? = null,
    initialBarcode: String? = null,
    initialOpenDraft: Boolean = false,
    currentKcal: Double,
    currentProtein: Double,
    currentCarbs: Double,
    currentFat: Double,
    currentFiber: Double,
    currentSugar: Double,
    currentSalt: Double,
    viewModel: SearchViewModel = viewModel(),
    onBack: () -> Unit,
    onFoodsAdded: (List<AddedFoodInfo>) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val draftModel: FoodDraftViewModel = viewModel()
    val draftRows by draftModel.items.collectAsState()
    val draftSelectedId by draftModel.selectedId.collectAsState()
    val draftSelection = draftRows.find { it.id == draftSelectedId }

    var showDraft by rememberSaveable { mutableStateOf(initialOpenDraft) }
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val frequentItems by viewModel.frequentItems.collectAsState()
    val favoriteItems by viewModel.favoriteItems.collectAsState()
    val myMeals by viewModel.myMeals.collectAsState()
    val isRefreshingMeals by viewModel.isRefreshingMeals.collectAsState()
    val mealsError by viewModel.mealsError.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isFetchingDefaults by viewModel.isFetchingDefaults.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val nutrientGoals by viewModel.nutrientGoals.collectAsState()
    val togglingFavoriteIds by viewModel.togglingFavoriteIds.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    val timeOptions = remember(strings) { MealTimeUtils.getStandardMealOptions(strings) }
    var plateMealGuid by remember(date, preselectedMealTimeGuid) {
        mutableStateOf(preselectedMealTimeGuid ?: MealTimeUtils.getDefaultMealTimeGuid(date, timeOptions))
    }
    var stagedItems by remember { mutableStateOf<List<StagedPlateItem>>(emptyList()) }
    var previouslyLoggedPlateInfos by remember { mutableStateOf<List<AddedFoodInfo>>(emptyList()) }
    var isLoggingPlate by remember { mutableStateOf(false) }
    var showPlateMealPicker by remember { mutableStateOf(false) }
    var quickAddingIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var selectedItem by remember { mutableStateOf<AutocompleteResponseItem?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var customFoodInitialTitle by remember { mutableStateOf("") }
    // 0: Frequent, 1: Favorites, 2: My Meals
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(initialOpenDraft) {
        if (initialOpenDraft) {
            showDraft = true
        }
    }

    LaunchedEffect(initialBarcode) {
        if (!initialBarcode.isNullOrBlank()) {
            viewModel.searchBarcode(initialBarcode) { item ->
                selectedItem = item
                showAddSheet = true
            }
        }
    }

    LaunchedEffect(Unit) {
        if (initialBarcode.isNullOrBlank() && !initialOpenDraft) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { keyboardController?.hide() }
    }

    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val canLoadMore by viewModel.canLoadMore.collectAsState()
    val isLoadingMoreFrequent by viewModel.isLoadingMoreFrequent.collectAsState()
    val canLoadMoreFrequent by viewModel.canLoadMoreFrequent.collectAsState()
    val isLoadingMoreFavorites by viewModel.isLoadingMoreFavorites.collectAsState()
    val canLoadMoreFavorites by viewModel.canLoadMoreFavorites.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(selectedFilter) {
        listState.scrollToItem(0)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            lastVisible != null && totalItems > 0 && lastVisible.index >= totalItems - 2
        }
    }

    LaunchedEffect(shouldLoadMore, query, selectedFilter) {
        if (shouldLoadMore) {
            when {
                query.length >= 3 -> viewModel.loadNextPage()
                selectedFilter == 0 -> viewModel.loadNextFrequentPage()
                selectedFilter == 1 -> viewModel.loadNextFavoritePage()
            }
        }
    }

    // Running totals including currently staged items for accurate live Impact preview
    val stagedKcal = remember(stagedItems) { stagedItems.sumOf { it.kcal } }
    val stagedProtein = remember(stagedItems) { stagedItems.sumOf { it.protein } }
    val stagedCarbs = remember(stagedItems) { stagedItems.sumOf { it.carbs } }
    val stagedFat = remember(stagedItems) { stagedItems.sumOf { it.fat } }
    val stagedFiber = remember(stagedItems) { stagedItems.sumOf { it.fiber } }
    val stagedSugar = remember(stagedItems) { stagedItems.sumOf { it.sugar } }
    val stagedSalt = remember(stagedItems) { stagedItems.sumOf { it.salt } }

    fun handleQuickPlusClick(item: AutocompleteResponseItem) {
        val foodId = item.id
        if (draftSelection != null || foodId.isNullOrBlank()) {
            selectedItem = item
            showAddSheet = true
            return
        }
        val lastPortion = viewModel.getLastFoodPortion(foodId)
        if (lastPortion == null) {
            selectedItem = item
            showAddSheet = true
            return
        }
        if (foodId in quickAddingIds) return

        coroutineScope.launch {
            quickAddingIds = quickAddingIds + foodId
            try {
                val isPersonalMeal = item.clazz == "meal"
                val staged: StagedPlateItem? = if (isPersonalMeal) {
                    val form = viewModel.getPersonalMealForm(foodId)
                    val matchedUnit = QuickPortionLogic.findMatchingUnit(form.units, lastPortion) ?: form.defaultUnit
                    val unitId = matchedUnit.id
                    if (unitId != null) {
                        val portion = form.portion(unitId, lastPortion.amount, date, plateMealGuid)
                        val displayUnit = QuickPortionLogic.formatDisplayUnit(
                            lastPortion.amount,
                            matchedUnit.title ?: lastPortion.unitTitle
                        )
                        StagedPlateItem(
                            foodId = foodId,
                            title = item.title ?: "",
                            unitStr = displayUnit,
                            kcal = portion.kcal,
                            protein = portion.protein,
                            carbs = portion.carbs,
                            fat = portion.fat,
                            fiber = portion.fiber,
                            sugar = 0.0,
                            salt = 0.0,
                            lastPortion = lastPortion,
                            personalMealForm = form,
                            personalMealUnitId = unitId,
                            personalMealAmount = lastPortion.amount
                        )
                    } else null
                } else {
                    val formRes = viewModel.getFoodForm(foodId)
                    val opts = formRes.data?.unitOptions.orEmpty()
                    val matchedUnit = QuickPortionLogic.findMatchingUnit(opts, lastPortion)
                    val mult = matchedUnit?.multiplier ?: lastPortion.multiplier
                    val unitTitle = matchedUnit?.title?.takeIf { it.isNotBlank() } ?: lastPortion.unitTitle
                    val unitId = matchedUnit?.id?.takeIf { it.isNotBlank() } ?: lastPortion.unitId

                    val itemKcalPer100 = item.value?.replace(',', '.')?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0
                    val macros = if (item.url != null) {
                        runCatching { viewModel.getFoodMacros(item.url, formRes.data?.url) }.getOrDefault(emptyMap())
                    } else emptyMap()

                    val factor = (lastPortion.amount * mult) / 100.0
                    val request = if (unitId != null) {
                        AddFoodRequest(
                            guid = foodId,
                            title = item.title ?: "",
                            url = item.url ?: "",
                            date = date,
                            multiplier = FoodPortionUtils.formatAmount(lastPortion.amount),
                            diaryTimeGuid = plateMealGuid,
                            unitGuid = unitId,
                            unitOptions = listOf(UnitOption(unitId, unitTitle, mult))
                        )
                    } else {
                        AddFoodRequest(
                            guid = foodId,
                            title = item.title ?: "",
                            url = item.url ?: "",
                            date = date,
                            multiplier = FoodPortionUtils.formatAmount(lastPortion.amount * mult),
                            diaryTimeGuid = plateMealGuid
                        )
                    }

                    StagedPlateItem(
                        foodId = foodId,
                        title = item.title ?: "",
                        unitStr = QuickPortionLogic.formatDisplayUnit(lastPortion.amount, unitTitle),
                        kcal = itemKcalPer100 * factor,
                        protein = (macros["bílkoviny"] ?: 0.0) * factor,
                        carbs = (macros["sacharidy"] ?: 0.0) * factor,
                        fat = (macros["tuky"] ?: 0.0) * factor,
                        fiber = (macros["vláknina"] ?: 0.0) * factor,
                        sugar = (macros["cukry"] ?: 0.0) * factor,
                        salt = (macros["sůl"] ?: 0.0) * factor,
                        lastPortion = lastPortion,
                        standardRequest = request
                    )
                }

                if (staged != null) {
                    stagedItems = stagedItems + staged
                    Toast.makeText(
                        context,
                        "${strings.addedToPlateToast}: ${staged.title} (${staged.unitStr})",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    selectedItem = item
                    showAddSheet = true
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                selectedItem = item
                showAddSheet = true
            } finally {
                quickAddingIds = quickAddingIds - foodId
            }
        }
    }

    fun submitPlate(
        itemsToSubmit: List<StagedPlateItem> = stagedItems,
        targetMealGuid: String = plateMealGuid
    ) {
        if (itemsToSubmit.isEmpty() || isLoggingPlate) return
        coroutineScope.launch {
            isLoggingPlate = true
            val snapshot = itemsToSubmit.toList()
            val succeededInfos = mutableListOf<AddedFoodInfo>()
            val remaining = mutableListOf<StagedPlateItem>()

            for (entry in snapshot) {
                val ok = try {
                    val response = when {
                        entry.personalMealForm != null && entry.personalMealUnitId != null && entry.personalMealAmount != null -> {
                            val portion = entry.personalMealForm.portion(
                                entry.personalMealUnitId,
                                entry.personalMealAmount,
                                date,
                                targetMealGuid
                            )
                            viewModel.addPersonalMeal(portion.request)
                        }
                        entry.standardRequest != null -> {
                            val req = entry.standardRequest.copy(
                                date = date,
                                diaryTimeGuid = targetMealGuid
                            )
                            viewModel.addFood(req)
                        }
                        else -> null
                    }
                    response != null && (response.code == 0 || response.code == null)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    false
                }

                if (ok) {
                    entry.foodId?.let { id ->
                        entry.lastPortion?.let { viewModel.saveLastFoodPortion(id, it) }
                    }
                    succeededInfos.add(entry.toAddedFoodInfo(targetMealGuid))
                } else {
                    remaining.add(entry)
                }
            }

            isLoggingPlate = false
            stagedItems = remaining
            val allLoggedInfos = previouslyLoggedPlateInfos + succeededInfos

            if (remaining.isEmpty()) {
                previouslyLoggedPlateInfos = emptyList()
                keyboardController?.hide()
                viewModel.clearSearch()
                onFoodsAdded(allLoggedInfos)
            } else {
                previouslyLoggedPlateInfos = allLoggedInfos
                Toast.makeText(
                    context,
                    String.format(strings.platePartialErrorFormat, succeededInfos.size, snapshot.size),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Scaffold(
        containerColor = RedesignColors.Canvas,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = {
                    keyboardController?.hide()
                    draftModel.select(null)
                    viewModel.clearSearch()
                    if (previouslyLoggedPlateInfos.isNotEmpty()) {
                        val logged = previouslyLoggedPlateInfos
                        previouslyLoggedPlateInfos = emptyList()
                        onFoodsAdded(logged)
                    } else {
                        onBack()
                    }
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.cancel,
                        tint = RedesignColors.TextPrimary
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { viewModel.onQueryChange(it) },
                    placeholder = {
                        Text(
                            text = strings.searchPlaceholder,
                            color = RedesignColors.TextMuted,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = RedesignColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.clearSearch() },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = strings.clear,
                                        tint = RedesignColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    BarcodeScannerHelper.scanBarcode(
                                        context = context,
                                        onSuccess = { barcode ->
                                            viewModel.searchBarcode(barcode) { item ->
                                                selectedItem = item
                                                showAddSheet = true
                                            }
                                        }
                                    )
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.QrCodeScanner,
                                    contentDescription = strings.scanBarcode,
                                    tint = RedesignColors.Mint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RedesignColors.Card,
                        unfocusedContainerColor = RedesignColors.Card,
                        focusedBorderColor = RedesignColors.MintBorder,
                        unfocusedBorderColor = RedesignColors.Border,
                        focusedTextColor = RedesignColors.TextPrimary,
                        unfocusedTextColor = RedesignColors.TextPrimary,
                        cursorColor = RedesignColors.Mint
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )

                FilledTonalIconButton(
                    onClick = {
                        customFoodInitialTitle = query.trim()
                        showCreateCustomDialog = true
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RedesignColors.Card,
                        contentColor = RedesignColors.Mint
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.createCustomFood)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp)
            ) {
                // Active Draft selection banner
                draftSelection?.let { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RedesignColors.AiPurpleBg,
                        border = BorderStroke(1.dp, RedesignColors.AiPurple.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(
                                    strings.draftBannerFormat,
                                    "${row.name} ${row.amount} ${row.unit.label}"
                                ),
                                fontSize = 12.5.sp,
                                color = RedesignColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { draftModel.select(null) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(strings.regularSearchAction, fontSize = 12.sp, color = RedesignColors.AiPurple)
                            }
                        }
                    }
                }

                // Filter Pills Row: Frequent | ★ Favorites | My Meals | ✨ From text
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (query.length < 3) {
                        item {
                            SearchFilterPill(
                                label = strings.frequentTab,
                                selected = selectedFilter == 0,
                                onClick = { selectedFilter = 0 }
                            )
                        }
                        item {
                            SearchFilterPill(
                                label = "★ ${strings.favoritesTab}",
                                selected = selectedFilter == 1,
                                accentColor = RedesignColors.StarGold,
                                onClick = { selectedFilter = 1 }
                            )
                        }
                        item {
                            SearchFilterPill(
                                label = if (myMeals.isNotEmpty()) "${strings.myMealsTab} (${myMeals.size})" else strings.myMealsTab,
                                selected = selectedFilter == 2,
                                onClick = { selectedFilter = 2 }
                            )
                        }
                    }
                    item {
                        SearchFilterPill(
                            label = if (draftRows.isEmpty()) "✨ ${strings.fromTextTab}" else "✨ ${strings.fromTextTab} (${draftRows.size})",
                            selected = showDraft || draftRows.isNotEmpty(),
                            accentColor = RedesignColors.AiPurple,
                            onClick = {
                                keyboardController?.hide()
                                showDraft = true
                            }
                        )
                    }
                }

                if (errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(errorMessage!!, color = RedesignColors.Danger, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.retry() }) {
                            Text(strings.retry, color = RedesignColors.Mint)
                        }
                    }
                }

                if (query.trim().isNotEmpty()) {
                    Surface(
                        onClick = {
                            customFoodInitialTitle = query.trim()
                            showCreateCustomDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = RedesignColors.Card,
                        border = BorderStroke(1.dp, RedesignColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCircleOutline,
                                contentDescription = null,
                                tint = RedesignColors.Mint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = String.format(strings.customFoodPrompt, query.trim()),
                                fontSize = 13.sp,
                                color = RedesignColors.TextPrimary
                            )
                        }
                    }
                }

                if (selectedFilter == 2 && query.length < 3) {
                    if (isRefreshingMeals) {
                        LinearProgressIndicator(
                            color = RedesignColors.Mint,
                            trackColor = RedesignColors.Elevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        )
                    }
                    mealsError?.let {
                        Text(it, color = RedesignColors.Danger, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }

                if (isSearching || (isFetchingDefaults && query.length < 3 && selectedFilter != 2)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = RedesignColors.Mint)
                    }
                } else {
                    val listToShow = remember(query, results, selectedFilter, frequentItems, favoriteItems, myMeals) {
                        val raw = when {
                            query.length >= 3 -> results
                            selectedFilter == 0 -> frequentItems
                            selectedFilter == 1 -> favoriteItems
                            else -> myMeals
                        }
                        raw.distinctBy { redesignFoodKey(it) }
                    }

                    if (listToShow.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.noResults,
                                color = RedesignColors.TextMuted,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                bottom = if (stagedItems.isNotEmpty()) 170.dp else 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items = listToShow, key = { redesignFoodKey(it) }) { item ->
                                val canFavorite = item.canToggleFavorite()
                                val isTogglingFav = item.id != null && item.id in togglingFavoriteIds
                                val isQuickAdding = item.id != null && item.id in quickAddingIds
                                val lastPortion = remember(item.id, stagedItems.size) {
                                    item.id?.let { viewModel.getLastFoodPortion(it) }
                                }

                                RedesignSearchFoodRow(
                                    item = item,
                                    lastPortion = lastPortion,
                                    isTogglingFavorite = isTogglingFav,
                                    isQuickAdding = isQuickAdding,
                                    onToggleFavorite = if (canFavorite) {
                                        {
                                            coroutineScope.launch {
                                                val res = viewModel.toggleFavorite(item)
                                                if (res != null) {
                                                    val msg = res.fold(
                                                        onSuccess = { nowFav ->
                                                            if (nowFav) strings.addedToFavorites else strings.removedFromFavorites
                                                        },
                                                        onFailure = { strings.favoriteUpdateError }
                                                    )
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    } else null,
                                    onQuickAdd = { handleQuickPlusClick(item) },
                                    onClick = {
                                        selectedItem = item
                                        showAddSheet = true
                                    }
                                )
                            }

                            val showMoreSearch = query.length >= 3 && canLoadMore && results.isNotEmpty()
                            val showMoreFrequent = query.length < 3 && selectedFilter == 0 && canLoadMoreFrequent
                            val showMoreFavorite = query.length < 3 && selectedFilter == 1 && canLoadMoreFavorites
                            val isCurrentlyLoading = when {
                                query.length >= 3 -> isLoadingMore
                                selectedFilter == 0 -> isLoadingMoreFrequent
                                else -> isLoadingMoreFavorites
                            }

                            if (showMoreSearch || showMoreFrequent || showMoreFavorite) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isCurrentlyLoading) {
                                                when {
                                                    query.length >= 3 -> viewModel.loadNextPage()
                                                    selectedFilter == 0 -> viewModel.loadNextFrequentPage()
                                                    else -> viewModel.loadNextFavoritePage()
                                                }
                                            }
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCurrentlyLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.dp,
                                                color = RedesignColors.Mint
                                            )
                                        } else {
                                            Text(strings.loadMore, color = RedesignColors.Mint, fontSize = 13.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Staging Plate Bottom Bar
            AnimatedVisibility(
                visible = stagedItems.isNotEmpty(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val mealLabel = timeOptions.find { it.first == plateMealGuid }?.second ?: strings.meal
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RedesignColors.Elevated,
                    border = BorderStroke(1.dp, RedesignColors.MintBorder),
                    shadowElevation = 12.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top row: Plate title + Target Meal Pill + Clear
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = String.format(strings.plateItemsFormat, stagedItems.size),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RedesignColors.TextPrimary
                                )
                                Surface(
                                    onClick = { showPlateMealPicker = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = RedesignColors.MintBg,
                                    border = BorderStroke(1.dp, RedesignColors.MintBorder)
                                ) {
                                    Text(
                                        text = "$mealLabel ▾",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RedesignColors.Mint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${kotlin.math.round(stagedKcal).toLong()} ${strings.kcalUnit}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = RedesignColors.Mint,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }

                        // Horizontal chips of staged items
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(stagedItems, key = { it.uid }) { entry ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = RedesignColors.Card,
                                    border = BorderStroke(1.dp, RedesignColors.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${entry.title} · ${entry.unitStr}",
                                            fontSize = 11.5.sp,
                                            color = RedesignColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 170.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.deleteAction,
                                            tint = RedesignColors.TextMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !isLoggingPlate) {
                                                    stagedItems = stagedItems.filterNot { it.uid == entry.uid }
                                                }
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom row: Macros summary + Batch Log CTA
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${strings.proteinShort} ${kotlin.math.round(stagedProtein).toLong()}g",
                                    fontSize = 11.5.sp,
                                    color = RedesignColors.Protein,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    "${strings.carbsShort} ${kotlin.math.round(stagedCarbs).toLong()}g",
                                    fontSize = 11.5.sp,
                                    color = RedesignColors.Carbs,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    "${strings.fatShort} ${kotlin.math.round(stagedFat).toLong()}g",
                                    fontSize = 11.5.sp,
                                    color = RedesignColors.Fat,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            Button(
                                onClick = { submitPlate() },
                                enabled = !isLoggingPlate,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RedesignColors.Mint,
                                    contentColor = Color(0xFF061511)
                                ),
                                modifier = Modifier.height(38.dp)
                            ) {
                                if (isLoggingPlate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF061511)
                                    )
                                } else {
                                    Text(
                                        text = String.format(strings.logPlateFormat, stagedItems.size),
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

    if (showPlateMealPicker) {
        AlertDialog(
            onDismissRequest = { showPlateMealPicker = false },
            containerColor = RedesignColors.Card,
            title = { Text(strings.chooseMeal, fontWeight = FontWeight.Bold, color = RedesignColors.TextPrimary) },
            text = {
                MealGridSelector(
                    options = timeOptions,
                    selectedGuid = plateMealGuid,
                    onSelect = {
                        plateMealGuid = it
                        showPlateMealPicker = false
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showPlateMealPicker = false }) {
                    Text(strings.close, color = RedesignColors.Mint)
                }
            }
        )
    }

    if (showAddSheet && selectedItem != null) {
        RedesignAddFoodSheet(
            item = selectedItem!!,
            date = date,
            initialMealTimeGuid = plateMealGuid,
            draftPortion = draftSelection?.let(FoodDraftParser::portion),
            fromDraft = draftSelection != null,
            currentKcal = currentKcal + stagedKcal,
            currentProtein = currentProtein + stagedProtein,
            currentCarbs = currentCarbs + stagedCarbs,
            currentFat = currentFat + stagedFat,
            currentFiber = currentFiber + stagedFiber,
            currentSugar = currentSugar + stagedSugar,
            currentSalt = currentSalt + stagedSalt,
            nutrientGoals = nutrientGoals,
            viewModel = viewModel,
            stagedPlateCount = stagedItems.size,
            onDismiss = { showAddSheet = false },
            onAddToPlate = { staged, chosenMealGuid ->
                plateMealGuid = chosenMealGuid
                stagedItems = stagedItems + staged
                showAddSheet = false
                draftSelection?.let { draftModel.remove(it.id) }
                Toast.makeText(context, strings.addedToPlateToast, Toast.LENGTH_SHORT).show()
            },
            onAddAndLogPlate = { staged, chosenMealGuid ->
                plateMealGuid = chosenMealGuid
                val nextItems = stagedItems + staged
                stagedItems = nextItems
                showAddSheet = false
                draftSelection?.let { draftModel.remove(it.id) }
                submitPlate(itemsToSubmit = nextItems, targetMealGuid = chosenMealGuid)
            },
            onSuccess = { info ->
                keyboardController?.hide()
                showAddSheet = false
                draftSelection?.let { draftModel.remove(it.id) }
                viewModel.clearSearch()
                onFoodsAdded(listOf(info))
            }
        )
    }

    if (showDraft) {
        FoodDraftDialog(
            model = draftModel,
            onClose = { showDraft = false },
            onSearch = { row ->
                draftModel.select(row.id)
                viewModel.onQueryChange(row.name)
                showDraft = false
                keyboardController?.hide()
            }
        )
    }

    if (showCreateCustomDialog) {
        CreateCustomFoodDialog(
            initialTitle = customFoodInitialTitle,
            date = date,
            initialMealTimeGuid = plateMealGuid,
            viewModel = viewModel,
            onDismiss = { showCreateCustomDialog = false },
            onSuccess = { info ->
                keyboardController?.hide()
                showCreateCustomDialog = false
                viewModel.clearSearch()
                onFoodsAdded(listOf(info))
            }
        )
    }
}

private fun redesignFoodKey(item: AutocompleteResponseItem): String =
    item.id?.takeIf { it.isNotBlank() }
        ?: item.url?.takeIf { it.isNotBlank() }
        ?: "${item.title.orEmpty()}_${item.value.orEmpty()}_${item.unit.orEmpty()}"

@Composable
private fun SearchFilterPill(
    label: String,
    selected: Boolean,
    accentColor: Color = RedesignColors.Mint,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor.copy(alpha = 0.16f) else RedesignColors.Card,
        border = BorderStroke(
            1.dp,
            if (selected) accentColor.copy(alpha = 0.5f) else RedesignColors.Border
        )
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accentColor else RedesignColors.TextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun RedesignSearchFoodRow(
    item: AutocompleteResponseItem,
    lastPortion: com.example.kthealthsync.PreferencesManager.LastFoodPortion?,
    isTogglingFavorite: Boolean,
    isQuickAdding: Boolean,
    onToggleFavorite: (() -> Unit)?,
    onQuickAdd: () -> Unit,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isMeal = item.clazz == "meal"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = RedesignColors.Card,
        border = BorderStroke(1.dp, RedesignColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RedesignColors.Elevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.hasImage == true && !item.id.isNullOrBlank()) {
                    AsyncImage(
                        model = "https://www.kaloricketabulky.cz/file/image/foodstuff/${item.id}",
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Restaurant,
                        contentDescription = null,
                        tint = if (isMeal) RedesignColors.Mint else RedesignColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Title + kcal + remembered portion badge
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title ?: strings.unnamedFood,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RedesignColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val valueText = buildString {
                        item.value?.takeIf { it.isNotBlank() }?.let { append(it) }
                        item.unit?.takeIf { it.isNotBlank() }?.let {
                            if (isNotEmpty()) append(" ")
                            append(it)
                        }
                    }
                    if (valueText.isNotEmpty()) {
                        Text(
                            text = valueText,
                            fontSize = 12.sp,
                            color = RedesignColors.TextSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (lastPortion != null) {
                        val lastLabel = QuickPortionLogic.formatDisplayUnit(lastPortion.amount, lastPortion.unitTitle)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = RedesignColors.MintBg
                        ) {
                            Text(
                                text = lastLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = RedesignColors.Mint,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Direct Favorite Star toggle on every eligible row
            if (onToggleFavorite != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isTogglingFavorite, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    if (isTogglingFavorite) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = RedesignColors.StarGold
                        )
                    } else {
                        val isFav = item.favorite == true
                        Icon(
                            imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFav) strings.removeFromFavorites else strings.addToFavorites,
                            tint = if (isFav) RedesignColors.StarGold else RedesignColors.TextMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            // 1-tap Quick-Add (+) button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (lastPortion != null) RedesignColors.MintBg else RedesignColors.Elevated)
                    .clickable(enabled = !isQuickAdding, onClick = onQuickAdd),
                contentAlignment = Alignment.Center
            ) {
                if (isQuickAdding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = RedesignColors.Mint
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = strings.add,
                        tint = if (lastPortion != null) RedesignColors.Mint else RedesignColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
