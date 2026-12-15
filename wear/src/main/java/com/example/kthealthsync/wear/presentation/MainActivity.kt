package com.example.kthealthsync.wear.presentation

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.example.kthealthsync.wear.data.WatchDataManager
import com.example.kthealthsync.wear.data.WatchNutrientParser
import com.example.kthealthsync.wear.data.WearFoodItem
import com.example.kthealthsync.wear.presentation.theme.NutriusWearTheme
import com.example.kthealthsync.wear.presentation.ui.AddFoodScreen
import com.example.kthealthsync.wear.presentation.ui.EditFoodContext
import com.example.kthealthsync.wear.presentation.ui.HomeScreen
import com.example.kthealthsync.wear.presentation.ui.MealDetailScreen
import com.example.kthealthsync.wear.presentation.ui.SearchScreen
import com.example.kthealthsync.wear.presentation.ui.TodayScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_START_ROUTE = "start_route"
        const val ROUTE_TODAY = "today"
        const val ROUTE_PICKER = "picker"
    }

    private lateinit var dataManager: WatchDataManager
    private val pendingRoute = MutableStateFlow<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        dataManager = WatchDataManager(applicationContext)
        dispatchStartRoute(intent)

        setContent {
            val language by dataManager.language.collectAsState()
            val wearStrings = remember(language) { getWearStrings(language) }
            val routeRequest by pendingRoute.collectAsState()

            NutriusWearTheme {
                CompositionLocalProvider(LocalWearStrings provides wearStrings) {
                    val navController = rememberSwipeDismissableNavController()
                    var selectedFood by remember { mutableStateOf<WearFoodItem?>(null) }
                    var selectedMealSlotId by remember { mutableStateOf<String?>(null) }
                    var editingContext by remember { mutableStateOf<EditFoodContext?>(null) }

                    LaunchedEffect(routeRequest) {
                        val (_, targetRoute) = routeRequest ?: return@LaunchedEffect
                        when (targetRoute) {
                            ROUTE_PICKER -> {
                                selectedMealSlotId = null
                                editingContext = null
                                navController.popBackStack(ROUTE_TODAY, inclusive = false)
                                if (navController.currentDestination?.route != ROUTE_PICKER) {
                                    navController.navigate(ROUTE_PICKER) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                            ROUTE_TODAY -> {
                                selectedMealSlotId = null
                                editingContext = null
                                navController.popBackStack(ROUTE_TODAY, inclusive = false)
                            }
                        }
                        pendingRoute.value = null
                    }

                    SwipeDismissableNavHost(
                        navController = navController,
                        startDestination = ROUTE_TODAY
                    ) {
                        composable(ROUTE_TODAY) {
                            TodayScreen(
                                dataManager = dataManager,
                                onAddClick = {
                                    selectedMealSlotId = null
                                    editingContext = null
                                    navController.navigate(ROUTE_PICKER)
                                },
                                onMealClick = { mealId ->
                                    navController.navigate("meal/${Uri.encode(mealId)}")
                                }
                            )
                        }

                        composable("meal/{mealId}") { backStackEntry ->
                            val mealId = Uri.decode(backStackEntry.arguments?.getString("mealId").orEmpty())
                            MealDetailScreen(
                                mealId = mealId,
                                dataManager = dataManager,
                                onAddToMeal = { targetMealId ->
                                    selectedMealSlotId = targetMealId
                                    editingContext = null
                                    navController.navigate(ROUTE_PICKER)
                                },
                                onEditFood = { loggedFood ->
                                    val initialGrams = WatchNutrientParser.parsePortionGrams(loggedFood.unit)
                                        .roundToInt()
                                        .coerceAtLeast(1)
                                    selectedFood = WearFoodItem(
                                        id = loggedFood.foodGuid,
                                        title = loggedFood.title,
                                        energy = "${loggedFood.kcal} kcal",
                                        unit = loggedFood.unit,
                                        url = loggedFood.url.takeIf { it.isNotBlank() }
                                    )
                                    selectedMealSlotId = mealId
                                    editingContext = EditFoodContext(
                                        entryId = loggedFood.id,
                                        currentMealSlotId = mealId,
                                        initialGrams = initialGrams,
                                        initialKcal = loggedFood.kcal
                                    )
                                    navController.navigate("add_food")
                                }
                            )
                        }

                        composable(ROUTE_PICKER) {
                            HomeScreen(
                                dataManager = dataManager,
                                onFoodSelected = { food ->
                                    selectedFood = food
                                    editingContext = null
                                    navController.navigate("add_food")
                                },
                                onSearchQuery = { query ->
                                    navController.navigate("search/${Uri.encode(query)}")
                                }
                            )
                        }

                        composable("search/{query}") { backStackEntry ->
                            val query = Uri.decode(backStackEntry.arguments?.getString("query").orEmpty())
                            SearchScreen(
                                initialQuery = query,
                                dataManager = dataManager,
                                onFoodSelected = { food ->
                                    selectedFood = food
                                    editingContext = null
                                    navController.navigate("add_food")
                                }
                            )
                        }

                        composable("add_food") {
                            selectedFood?.let { food ->
                                val activeEdit = editingContext
                                AddFoodScreen(
                                    food = food,
                                    dataManager = dataManager,
                                    initialMealSlotId = selectedMealSlotId,
                                    editContext = activeEdit,
                                    onSuccess = {
                                        if (activeEdit != null) {
                                            editingContext = null
                                            navController.popBackStack()
                                        } else {
                                            selectedMealSlotId = null
                                            navController.popBackStack(ROUTE_TODAY, inclusive = false)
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

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchStartRoute(intent)
    }

    private fun dispatchStartRoute(intent: Intent?) {
        val target = intent?.getStringExtra(EXTRA_START_ROUTE)?.takeIf { it.isNotBlank() } ?: return
        pendingRoute.value = System.nanoTime() to target
    }

    override fun onResume() {
        super.onResume()
        dataManager.reloadFromPrefs()
        dataManager.checkConnectedNodes()
        dataManager.refreshTodayIfStale()
    }

    override fun onGenericMotionEvent(event: android.view.MotionEvent?): Boolean {
        if (event?.action == android.view.MotionEvent.ACTION_SCROLL &&
            event.isFromSource(android.view.InputDevice.SOURCE_ROTARY_ENCODER)
        ) {
            val delta = event.getAxisValue(android.view.MotionEvent.AXIS_SCROLL)
            android.util.Log.d("MainActivity", "Rotary motion forwarded: axis_scroll=$delta")
            RotaryBus.emit(delta)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        dataManager.onDestroy()
    }
}
