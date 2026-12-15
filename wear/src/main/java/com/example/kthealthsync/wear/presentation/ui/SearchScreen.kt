package com.example.kthealthsync.wear.presentation.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.kthealthsync.wear.data.WatchDataManager
import com.example.kthealthsync.wear.data.WatchNutrientParser
import com.example.kthealthsync.wear.data.WearFoodItem
import com.example.kthealthsync.wear.presentation.LocalWearStrings
import com.example.kthealthsync.wear.presentation.RotaryBus

@Composable
fun SearchScreen(
    initialQuery: String,
    dataManager: WatchDataManager,
    onFoodSelected: (WearFoodItem) -> Unit
) {
    val strings = LocalWearStrings.current
    var query by remember { mutableStateOf(initialQuery) }
    var searchVersion by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var results by remember { mutableStateOf<List<WearFoodItem>>(emptyList()) }
    val listState = rememberScalingLazyListState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RotaryBus.events.collect { delta ->
                val scrollPixels = -delta * 80f
                listState.scrollBy(scrollPixels)
            }
        }
    }

    LaunchedEffect(query, searchVersion) {
        isLoading = true
        results = dataManager.searchFood(query)
        isLoading = false
    }

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        indicatorColor = MaterialTheme.colors.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.searching(query),
                        fontSize = 12.sp,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                ScalingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    autoCentering = androidx.wear.compose.foundation.lazy.AutoCenteringParams(itemIndex = 0),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        WearSearchBar(
                            placeholder = strings.searchPlaceholder,
                            onSubmit = { newQuery ->
                                query = newQuery
                                searchVersion++
                            }
                        )
                    }

                    item {
                        ListHeader {
                            Text(
                                text = strings.resultsHeader(query),
                                color = MaterialTheme.colors.primary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (results.isEmpty()) {
                        item {
                            Text(
                                text = strings.nothingFound,
                                fontSize = 13.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            )
                        }
                    } else {
                        items(results) { food ->
                            Chip(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                onClick = { onFoodSelected(food) },
                                label = {
                                    Text(
                                        text = food.title,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                secondaryLabel = {
                                    val subtitle = WatchNutrientParser.formatFoodSubtitle(
                                        energy = food.energy,
                                        unit = food.unit,
                                        kcalLabel = strings.unitKcal,
                                        gramLabel = strings.unitGram,
                                        mlLabel = strings.unitMl
                                    )
                                    if (subtitle.isNotEmpty()) {
                                        Text(
                                            text = subtitle,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                colors = ChipDefaults.chipColors(
                                    backgroundColor = Color(0xFF1E1E22)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
