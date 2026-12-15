package com.example.kthealthsync.ui.search.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kthealthsync.domain.util.FoodPortionUtils
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

private fun formatCompactMetric(value: Double): String {
    if (!value.isFinite()) return "0"
    val safe = value.coerceAtLeast(0.0)
    if (safe >= 10_000.0) {
        val k = safe / 1000.0
        return String.format(Locale.US, "%.1fk", k).replace(".0k", "k")
    }
    val roundedInt = round(safe)
    if (abs(safe - roundedInt) < 0.05) {
        return roundedInt.roundToLong().toString()
    }
    return String.format(Locale.US, "%.1f", safe).trimEnd('0').trimEnd('.')
}

@Composable
fun CircularImpactIndicator(
    title: String,
    current: Double,
    added: Double,
    max: Double,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val safeMax = if (max > 0) max else 1.0
    val safeAdded = if (added.isFinite() && added > 0) added else 0.0
    val safeCurrent = if (current.isFinite() && current > 0) current else 0.0
    val currentSweep = ((safeCurrent / safeMax) * 360f).toFloat().coerceIn(0f, 360f)
    val addedSweep = ((safeAdded / safeMax) * 360f).toFloat().coerceIn(0f, 360f - currentSweep)
    val totalPct = if (safeAdded > 0) ((safeAdded / safeMax) * 100.0).roundToLong() else 0L
    val pctText = when {
        totalPct > 999L -> "+999%"
        else -> "+$totalPct%"
    }
    val pctFontSize = when {
        pctText.length >= 5 -> 8.5.sp
        pctText.length == 4 -> 9.sp
        else -> 10.sp
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.widthIn(min = 72.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        val addedText = formatCompactMetric(safeAdded)
        Text(
            text = "+$addedText",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = if (addedText.length >= 6) 12.sp else 14.sp,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(50.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 5.dp.toPx()
                // 1. Track: remainder until daily norm (dark unfilled background)
                drawArc(
                    color = Color(0xFF2C2C2C),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(strokeW)
                )
                // 2. Current: already eaten today (solid bright color)
                if (currentSweep > 0.5f) {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = currentSweep,
                        useCenter = false,
                        style = Stroke(strokeW, cap = if (currentSweep >= 360f) StrokeCap.Square else StrokeCap.Round)
                    )
                }
                // 3. Added: added by this food (semi-transparent color)
                if (addedSweep > 0.5f) {
                    drawArc(
                        color = color.copy(alpha = 0.5f),
                        startAngle = -90f + currentSweep,
                        sweepAngle = addedSweep,
                        useCenter = false,
                        style = Stroke(strokeW, cap = if (currentSweep + addedSweep >= 360f) StrokeCap.Square else StrokeCap.Round)
                    )
                }
            }
            Text(
                text = pctText,
                style = MaterialTheme.typography.bodySmall,
                color = if (safeAdded > 0) color else color.copy(alpha = 0.5f),
                fontSize = pctFontSize,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        val maxText = FoodPortionUtils.formatAmount(max.coerceAtLeast(0.0))
        Text(
            text = "/ $maxText $unit",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
