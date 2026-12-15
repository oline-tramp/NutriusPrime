package com.example.kthealthsync.wear.tile

import android.util.Log
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.EventBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.kthealthsync.wear.data.WatchMealTimeUtils
import com.example.kthealthsync.wear.data.WatchTilePrefs
import com.example.kthealthsync.wear.data.WearSyncConstants
import com.example.kthealthsync.wear.data.WearTodaySnapshot
import com.example.kthealthsync.wear.presentation.MainActivity
import com.example.kthealthsync.wear.presentation.WearStrings
import com.example.kthealthsync.wear.presentation.getWearStrings
import com.google.android.gms.wearable.Wearable
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class TodayTileService : TileService() {

    companion object {
        private const val TAG = "TodayTileService"
        private const val RESOURCES_VERSION = "1"
        private const val CLICK_ID_OPEN_TODAY = "open_today"
        private const val CLICK_ID_OPEN_PICKER = "open_picker"
        private const val CLICK_ID_TOGGLE_MODE = "toggle_kcal_mode"
        private const val FRESHNESS_INTERVAL_MS = 15 * 60 * 1000L
        private const val ENTER_STALE_MS = 2 * 60 * 1000L

        private const val COLOR_BG = 0xFF000000.toInt()
        private const val COLOR_EMERALD = 0xFF10B981.toInt()
        private const val COLOR_AMBER = 0xFFF59E0B.toInt()
        private const val COLOR_RED = 0xFFEF5350.toInt()
        private const val COLOR_TRACK = 0xFF23252A.toInt()
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val COLOR_BLACK = 0xFF000000.toInt()
        private const val COLOR_MUTED = 0xFF9EA2AB.toInt()
        private const val COLOR_PCT = 0xFFB0BEC5.toInt()
        private const val COLOR_PROTEIN = 0xFFE57373.toInt()
        private const val COLOR_FAT = 0xFFFFD54F.toInt()
        private const val COLOR_CARBS = 0xFF64B5F6.toInt()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        if (requestParams.currentState.lastClickableId == CLICK_ID_TOGGLE_MODE) {
            WatchTilePrefs.toggleTileShowRemaining(applicationContext)
        }

        val todayDate = WatchMealTimeUtils.getTodayDateString()
        val cached = WatchTilePrefs.loadTodaySnapshot(applicationContext)
        val snapshot = when {
            cached != null && cached.isForDate(todayDate) -> cached
            else -> WearTodaySnapshot.emptyForDate(todayDate, goalsFrom = cached)
        }
        val language = WatchTilePrefs.loadLanguage(applicationContext)
        val strings = getWearStrings(language)
        val showRemaining = WatchTilePrefs.isTileShowRemaining(applicationContext)

        val screenWidthDp = requestParams.deviceConfiguration.screenWidthDp
            .takeIf { it > 0 }?.toFloat() ?: 227f
        val screenHeightDp = requestParams.deviceConfiguration.screenHeightDp
            .takeIf { it > 0 }?.toFloat() ?: screenWidthDp

        val rootLayout = buildTileLayout(
            snapshot = snapshot,
            strings = strings,
            showRemaining = showRemaining,
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp
        )

        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(
                        LayoutElementBuilders.Layout.Builder()
                            .setRoot(rootLayout)
                            .build()
                    )
                    .build()
            )
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(FRESHNESS_INTERVAL_MS)
            .setTileTimeline(timeline)
            .build()

        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        )
    }

    override fun onTileEnterEvent(requestParams: EventBuilders.TileEnterEvent) {
        super.onTileEnterEvent(requestParams)
        val todayDate = WatchMealTimeUtils.getTodayDateString()
        val cached = WatchTilePrefs.loadTodaySnapshot(applicationContext)
        val isStale = cached == null ||
            !cached.isForDate(todayDate) ||
            (System.currentTimeMillis() - cached.updatedAt) > ENTER_STALE_MS
        if (isStale) {
            serviceScope.launch {
                try {
                    val nodes = Wearable.getNodeClient(applicationContext).connectedNodes.await()
                    val messageClient = Wearable.getMessageClient(applicationContext)
                    for (node in nodes) {
                        messageClient.sendMessage(
                            node.id,
                            WearSyncConstants.PATH_REQUEST_SYNC,
                            ByteArray(0)
                        ).await()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Tile enter sync request failed: ${e.message}")
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun buildTileLayout(
        snapshot: WearTodaySnapshot,
        strings: WearStrings,
        showRemaining: Boolean,
        screenWidthDp: Float,
        screenHeightDp: Float
    ): LayoutElementBuilders.LayoutElement {
        val eaten = snapshot.kcal.roundToInt()
        val goal = snapshot.kcalGoal.roundToInt()
        val hasGoal = goal > 0
        val remaining = goal - eaten
        val ratio = if (hasGoal) (snapshot.kcal / snapshot.kcalGoal).toFloat() else 0f
        val clampedRatio = ratio.coerceIn(0f, 1f)
        val ringColor = when {
            !hasGoal -> COLOR_EMERALD
            ratio > 1.05f -> COLOR_RED
            ratio >= 0.90f -> COLOR_AMBER
            else -> COLOR_EMERALD
        }

        val (bigNumber, bigColor, modeLabel) = when {
            hasGoal && showRemaining && remaining >= 0 ->
                Triple("$remaining", COLOR_WHITE, strings.remainingLabel)
            hasGoal && showRemaining ->
                Triple("+${-remaining}", COLOR_RED, strings.overGoalLabel)
            hasGoal ->
                Triple("$eaten", COLOR_WHITE, strings.eatenLabel)
            else ->
                Triple("$eaten", COLOR_WHITE, strings.unitKcal)
        }
        val modeLabelColor = if (hasGoal && showRemaining && remaining < 0) COLOR_RED else ringColor

        val macroBarWidthDp = (((screenWidthDp - 68f) - 16f) / 3f).coerceIn(34f, 48f)
        val isLargeWatch = screenHeightDp >= 220f
        val topPadDp = if (isLargeWatch) 34f else 22f
        val bottomPadDp = if (isLargeWatch) 22f else 14f
        val gapAfterKcalDp = if (isLargeWatch) 14f else 8f
        val bigNumberSp = if (isLargeWatch) 32f else 26f

        val openTodayClickable = launchActivityClickable(
            id = CLICK_ID_OPEN_TODAY,
            route = MainActivity.ROUTE_TODAY
        )
        val openPickerClickable = launchActivityClickable(
            id = CLICK_ID_OPEN_PICKER,
            route = MainActivity.ROUTE_PICKER
        )
        val toggleModeClickable = ModifiersBuilders.Clickable.Builder()
            .setId(CLICK_ID_TOGGLE_MODE)
            .setOnClick(ActionBuilders.LoadAction.Builder().build())
            .build()

        val rootBox = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(COLOR_BG))
                            .build()
                    )
                    .setClickable(openTodayClickable)
                    .build()
            )

        // Outer 270-degree track arc (ProtoLayout 0 deg = 12 o'clock; -135 deg = 7:30 clockwise to 4:30)
        rootBox.addContent(
            LayoutElementBuilders.Arc.Builder()
                .setAnchorAngle(degrees(-135f))
                .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setPadding(
                            ModifiersBuilders.Padding.Builder()
                                .setAll(dp(6f))
                                .build()
                        )
                        .build()
                )
                .addContent(
                    LayoutElementBuilders.ArcLine.Builder()
                        .setLength(degrees(270f))
                        .setThickness(dp(6f))
                        .setColor(argb(COLOR_TRACK))
                        .setStrokeCap(LayoutElementBuilders.STROKE_CAP_ROUND)
                        .build()
                )
                .build()
        )

        if (clampedRatio > 0f) {
            val sweepDeg = (270f * clampedRatio).coerceAtLeast(3f)
            rootBox.addContent(
                LayoutElementBuilders.Arc.Builder()
                    .setAnchorAngle(degrees(-135f))
                    .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setPadding(
                                ModifiersBuilders.Padding.Builder()
                                    .setAll(dp(6f))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.ArcLine.Builder()
                            .setLength(degrees(sweepDeg))
                            .setThickness(dp(6f))
                            .setColor(argb(ringColor))
                            .setStrokeCap(LayoutElementBuilders.STROKE_CAP_ROUND)
                            .build()
                    )
                    .build()
            )
        }

        // Kcal counter block (tap toggles Remaining <-> Eaten inside the Tile)
        val kcalColumn = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(toggleModeClickable)
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(12f))
                            .setEnd(dp(12f))
                            .setTop(dp(2f))
                            .setBottom(dp(2f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                styledText(
                    text = bigNumber,
                    sizeSp = bigNumberSp,
                    colorArgb = bigColor,
                    weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                )
            )
            .addContent(
                styledText(
                    text = modeLabel,
                    sizeSp = 11f,
                    colorArgb = modeLabelColor,
                    weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                )
            )

        if (hasGoal) {
            val kcalPct = (ratio * 100f).roundToInt().coerceAtLeast(0)
            kcalColumn.addContent(
                LayoutElementBuilders.Row.Builder()
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(
                        styledText(
                            text = "${strings.kcalOfGoal(eaten, goal)} \u00B7 ",
                            sizeSp = 10f,
                            colorArgb = COLOR_MUTED
                        )
                    )
                    .addContent(
                        styledText(
                            text = formatPercent(kcalPct),
                            sizeSp = 10f,
                            colorArgb = ringColor,
                            weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                        )
                    )
                    .build()
            )
        }

        // Compact 3-column B / F / C bars
        val macrosRow = LayoutElementBuilders.Row.Builder()
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                buildMacroColumn(
                    shortLabel = strings.proteinShort,
                    current = snapshot.protein,
                    goal = snapshot.proteinGoal,
                    accentColor = COLOR_PROTEIN,
                    barWidthDp = macroBarWidthDp
                )
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setWidth(dp(8f))
                    .build()
            )
            .addContent(
                buildMacroColumn(
                    shortLabel = strings.fatShort,
                    current = snapshot.fat,
                    goal = snapshot.fatGoal,
                    accentColor = COLOR_FAT,
                    barWidthDp = macroBarWidthDp
                )
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setWidth(dp(8f))
                    .build()
            )
            .addContent(
                buildMacroColumn(
                    shortLabel = strings.carbsShort,
                    current = snapshot.carb,
                    goal = snapshot.carbGoal,
                    accentColor = COLOR_CARBS,
                    barWidthDp = macroBarWidthDp
                )
            )
            .build()

        // Bottom "+ Add" pill launching picker directly (matches Hero 32dp height)
        val addPill = LayoutElementBuilders.Box.Builder()
            .setWidth(wrap())
            .setHeight(dp(32f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(COLOR_EMERALD))
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(16f))
                                    .build()
                            )
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(16f))
                            .setEnd(dp(16f))
                            .build()
                    )
                    .setClickable(openPickerClickable)
                    .build()
            )
            .addContent(
                styledText(
                    text = "+ ${strings.addButton}",
                    sizeSp = 12f,
                    colorArgb = COLOR_BLACK,
                    weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                )
            )
            .build()

        val centerColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setTop(dp(topPadDp))
                            .setBottom(dp(bottomPadDp))
                            .setStart(dp(24f))
                            .setEnd(dp(24f))
                            .build()
                    )
                    .build()
            )
            .addContent(kcalColumn.build())
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(dp(gapAfterKcalDp))
                    .build()
            )
            .addContent(macrosRow)
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(expand())
                    .build()
            )
            .addContent(addPill)
            .build()

        rootBox.addContent(centerColumn)
        return rootBox.build()
    }

    private fun buildMacroColumn(
        shortLabel: String,
        current: Double,
        goal: Double,
        accentColor: Int,
        barWidthDp: Float
    ): LayoutElementBuilders.LayoutElement {
        val currentInt = current.roundToInt()
        val goalInt = goal.roundToInt()
        val ratio = if (goal > 0.0) (current / goal).toFloat() else 0f
        val fillRatio = ratio.coerceIn(0f, 1f)
        val fillWidthDp = if (fillRatio > 0f) (barWidthDp * fillRatio).coerceAtLeast(3f) else 0f
        val pct = if (goalInt > 0) (ratio * 100f).roundToInt().coerceAtLeast(0) else null

        val barBox = LayoutElementBuilders.Box.Builder()
            .setWidth(dp(barWidthDp))
            .setHeight(dp(4f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(COLOR_TRACK))
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(2f))
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )

        if (fillWidthDp > 0f) {
            barBox.addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(dp(fillWidthDp))
                    .setHeight(dp(4f))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(argb(accentColor))
                                    .setCorner(
                                        ModifiersBuilders.Corner.Builder()
                                            .setRadius(dp(2f))
                                            .build()
                                    )
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
        }

        val labelRow = if (pct != null) {
            LayoutElementBuilders.Row.Builder()
                .setWidth(dp(barWidthDp))
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(
                    styledText(
                        text = shortLabel,
                        sizeSp = 10f,
                        colorArgb = accentColor,
                        weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                    )
                )
                .addContent(
                    LayoutElementBuilders.Spacer.Builder()
                        .setWidth(expand())
                        .build()
                )
                .addContent(
                    styledText(
                        text = formatPercent(pct),
                        sizeSp = 9f,
                        colorArgb = if (pct > 105) COLOR_AMBER else COLOR_PCT,
                        weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                    )
                )
                .build()
        } else {
            LayoutElementBuilders.Row.Builder()
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(
                    styledText(
                        text = shortLabel,
                        sizeSp = 10f,
                        colorArgb = accentColor,
                        weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                    )
                )
                .addContent(
                    LayoutElementBuilders.Spacer.Builder()
                        .setWidth(dp(2f))
                        .build()
                )
                .addContent(
                    styledText(
                        text = "$currentInt",
                        sizeSp = 10f,
                        colorArgb = COLOR_WHITE,
                        weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                    )
                )
                .build()
        }

        val col = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(labelRow)
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(dp(3f))
                    .build()
            )
            .addContent(barBox.build())

        if (goalInt > 0) {
            col.addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(dp(2f))
                    .build()
            )
            col.addContent(
                LayoutElementBuilders.Row.Builder()
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(
                        styledText(
                            text = "$currentInt",
                            sizeSp = 9f,
                            colorArgb = COLOR_WHITE,
                            weight = LayoutElementBuilders.FONT_WEIGHT_BOLD
                        )
                    )
                    .addContent(
                        styledText(
                            text = "/$goalInt",
                            sizeSp = 9f,
                            colorArgb = COLOR_MUTED
                        )
                    )
                    .build()
            )
        }

        return col.build()
    }

    private fun formatPercent(pct: Int): String = if (pct > 999) "999+%" else "$pct%"

    private fun styledText(
        text: String,
        sizeSp: Float,
        colorArgb: Int,
        weight: Int = LayoutElementBuilders.FONT_WEIGHT_NORMAL
    ): LayoutElementBuilders.Text {
        return LayoutElementBuilders.Text.Builder()
            .setText(text)
            .setMaxLines(1)
            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(sizeSp))
                    .setColor(argb(colorArgb))
                    .setWeight(weight)
                    .build()
            )
            .build()
    }

    private fun launchActivityClickable(
        id: String,
        route: String
    ): ModifiersBuilders.Clickable {
        val activity = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(MainActivity::class.java.name)
            .addKeyToExtraMapping(
                MainActivity.EXTRA_START_ROUTE,
                ActionBuilders.AndroidStringExtra.Builder()
                    .setValue(route)
                    .build()
            )
            .build()

        return ModifiersBuilders.Clickable.Builder()
            .setId(id)
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(activity)
                    .build()
            )
            .build()
    }
}
