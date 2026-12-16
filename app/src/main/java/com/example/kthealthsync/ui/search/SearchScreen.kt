package com.example.kthealthsync.ui.search

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.kthealthsync.ui.search.components.CreateCustomFoodDialog
import com.example.kthealthsync.ui.draft.FoodDraftDialog
import com.example.kthealthsync.ui.draft.FoodDraftViewModel
import com.example.kthealthsync.domain.draft.FoodDraftParser
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.kthealthsync.AutocompleteResponseItem
import com.example.kthealthsync.canToggleFavorite
import com.example.kthealthsync.domain.model.AddedFoodInfo
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.ui.search.components.AddFoodDialog
import androidx.compose.material.icons.filled.QrCodeScanner
import com.example.kthealthsync.domain.util.BarcodeScannerHelper
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    date: String,
    preselectedMealTimeGuid: String? = null,
    initialBarcode: String? = null,
    currentKcal: Double,
    currentProtein: Double,
    currentCarbs: Double,
    currentFat: Double,
    currentFiber: Double,
    currentSugar: Double,
    currentSalt: Double,
    viewModel: SearchViewModel = viewModel(),
    onBack: () -> Unit,
    onFoodAdded: (AddedFoodInfo) -> Unit
) {
    val context = LocalContext.current
    val draftModel: FoodDraftViewModel = viewModel()
    val draftRows by draftModel.items.collectAsState()
    val draftSelectedId by draftModel.selectedId.collectAsState()
    val draftSelection = draftRows.find { it.id == draftSelectedId }
    var showDraft by rememberSaveable { mutableStateOf(false) }
    val strings = LocalAppStrings.current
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

    var selectedItem by remember { mutableStateOf<AutocompleteResponseItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var customFoodInitialTitle by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0: Frequent, 1: Favorites

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(initialBarcode) {
        if (!initialBarcode.isNullOrBlank()) {
            viewModel.searchBarcode(initialBarcode) { item ->
                selectedItem = item
                showAddDialog = true
            }
        }
    }

    LaunchedEffect(Unit) {
        if (initialBarcode.isNullOrBlank()) {
            withFrameNanos { }
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
        }
    }

    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val canLoadMore by viewModel.canLoadMore.collectAsState()
    val isLoadingMoreFrequent by viewModel.isLoadingMoreFrequent.collectAsState()
    val canLoadMoreFrequent by viewModel.canLoadMoreFrequent.collectAsState()
    val isLoadingMoreFavorites by viewModel.isLoadingMoreFavorites.collectAsState()
    val canLoadMoreFavorites by viewModel.canLoadMoreFavorites.collectAsState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(selectedTab) {
        listState.scrollToItem(0)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            lastVisibleItem != null && totalItems > 0 && lastVisibleItem.index >= totalItems - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            if (query.length >= 3) {
                viewModel.loadNextPage()
            } else if (selectedTab == 0) {
                viewModel.loadNextFrequentPage()
            } else if (selectedTab == 1) {
                viewModel.loadNextFavoritePage()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.searchPlaceholder.removeSuffix("...")) },
                navigationIcon = {
                    IconButton(onClick = {
                        keyboardController?.hide()
                        draftModel.select(null)
                        viewModel.clearSearch()
                        onBack()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel) }
                },
                actions = {
                    IconButton(onClick = {
                        customFoodInitialTitle = query.trim()
                        showCreateCustomDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = strings.createCustomFood)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .fillMaxSize()
                .padding(16.dp)
        ) {
            OutlinedButton(onClick = { keyboardController?.hide(); showDraft = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (draftRows.isEmpty()) "Из текста · альфа" else "Черновик еды (${draftRows.size})")
            }
            draftSelection?.let { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Черновик: ${row.name} ${row.amount} ${row.unit.label}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { draftModel.select(null) }) { Text("Обычный поиск") }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.onQueryChange(it) },
                label = { Text(strings.searchPlaceholder) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            BarcodeScannerHelper.scanBarcode(
                                context = context,
                                onSuccess = { barcode ->
                                    viewModel.searchBarcode(barcode) { item ->
                                        selectedItem = item
                                        showAddDialog = true
                                    }
                                }
                            )
                        }) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = strings.scanBarcode,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.clearSearch() }) {
                                Icon(Icons.Default.Clear, contentDescription = strings.clear)
                            }
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (errorMessage != null) {
                Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.retry() }) { Text(strings.retry) }
            }

            if (query.trim().isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable {
                            customFoodInitialTitle = query.trim()
                            showCreateCustomDialog = true
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = String.format(strings.customFoodPrompt, query.trim()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isSearching || (isFetchingDefaults && query.length < 3)) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                val listToShow = remember(query, results, selectedTab, frequentItems, favoriteItems, myMeals) {
                    val raw = if (query.length >= 3) {
                        results
                    } else {
                        if (selectedTab == 0) frequentItems else favoriteItems + myMeals
                    }
                    raw.distinctBy { foodItemKey(it) }
                }

                if (query.length < 3) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.frequentTab) })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.favoritesTab) })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (selectedTab == 1 && query.length < 3) {
                    if (isRefreshingMeals) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    mealsError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }

                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(items = listToShow, key = { foodItemKey(it) }) { item ->
                        val canFavorite = item.canToggleFavorite()
                        val isToggling = item.id != null && item.id in togglingFavoriteIds
                        FoodListItem(
                            item = item,
                            isTogglingFavorite = isToggling,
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
                            onClick = {
                                selectedItem = item
                                showAddDialog = true
                            }
                        )
                        HorizontalDivider()
                    }

                    val showMoreSearch = query.length >= 3 && canLoadMore && results.isNotEmpty()
                    val showMoreFrequent = query.length < 3 && selectedTab == 0 && canLoadMoreFrequent
                    val showMoreFavorite = query.length < 3 && selectedTab == 1 && canLoadMoreFavorites
                    val isCurrentlyLoading = when {
                        query.length >= 3 -> isLoadingMore
                        selectedTab == 0 -> isLoadingMoreFrequent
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
                                            selectedTab == 0 -> viewModel.loadNextFrequentPage()
                                            else -> viewModel.loadNextFavoritePage()
                                        }
                                    }
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCurrentlyLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                } else {
                                    Text(strings.loadMore, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && selectedItem != null) {
        AddFoodDialog(
            item = selectedItem!!,
            date = date,
            initialMealTimeGuid = preselectedMealTimeGuid,
            draftPortion = draftSelection?.let(FoodDraftParser::portion),
            fromDraft = draftSelection != null,
            currentKcal = currentKcal,
            currentProtein = currentProtein,
            currentCarbs = currentCarbs,
            currentFat = currentFat,
            currentFiber = currentFiber,
            currentSugar = currentSugar,
            currentSalt = currentSalt,
            nutrientGoals = nutrientGoals,
            viewModel = viewModel,
            onDismiss = { showAddDialog = false },
            onSuccess = { info ->
                keyboardController?.hide()
                showAddDialog = false
                draftSelection?.let { draftModel.remove(it.id) }
                viewModel.clearSearch()
                onFoodAdded(info)
            }
        )
    }
    if (showDraft) {
        FoodDraftDialog(model = draftModel, onClose = { showDraft = false }, onSearch = { row ->
            draftModel.select(row.id)
            viewModel.onQueryChange(row.name)
            showDraft = false
            keyboardController?.hide()
        })
    }
    if (showCreateCustomDialog) {
        CreateCustomFoodDialog(
            initialTitle = customFoodInitialTitle,
            date = date,
            initialMealTimeGuid = preselectedMealTimeGuid,
            viewModel = viewModel,
            onDismiss = { showCreateCustomDialog = false },
            onSuccess = { info ->
                keyboardController?.hide()
                showCreateCustomDialog = false
                viewModel.clearSearch()
                onFoodAdded(info)
            }
        )
    }
}

private fun foodItemKey(item: AutocompleteResponseItem): String =
    item.id?.takeIf { it.isNotBlank() }
        ?: item.url?.takeIf { it.isNotBlank() }
        ?: "${item.title.orEmpty()}_${item.value.orEmpty()}_${item.unit.orEmpty()}"

@Composable
fun FoodListItem(
    item: AutocompleteResponseItem,
    isTogglingFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .padding(end = 16.dp)
        ) {
            if (item.hasImage == true) {
                AsyncImage(
                    model = "https://www.kaloricketabulky.cz/file/image/foodstuff/${item.id}",
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            if (onToggleFavorite == null && item.favorite == true) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = strings.favoritesTab,
                    tint = Color(0xFFFFC107),
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title ?: "Unknown", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            item.value?.let { energy ->
                Text("$energy kcal / 100${item.unit ?: "g"}", color = Color.Gray, fontSize = 14.sp)
            }
        }
        if (onToggleFavorite != null) {
            IconButton(
                onClick = onToggleFavorite,
                enabled = !isTogglingFavorite
            ) {
                if (isTogglingFavorite) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    val isFav = item.favorite == true
                    Icon(
                        imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFav) strings.removeFromFavorites else strings.addToFavorites,
                        tint = if (isFav) Color(0xFFFFC107) else Color(0xFF888888)
                    )
                }
            }
        }
    }
}
