package com.tanush.bouncer.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.*
import com.tanush.bouncer.ui.components.premium.OverAxisLabels
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.*
import kotlin.math.max
import com.tanush.bouncer.ui.theme.GoldPrimary
import java.util.Locale

/**
 * Run rate data for each over
 */
data class OverRunRate(
    val over: Int,
    val team1Runs: Int?,
    val team2Runs: Int?,
    /** The side's total when the over ended, which the rate is read from. */
    val team1Total: Int? = null,
    val team2Total: Int? = null,
)

/** A side's run rate after each over it has a total for: (over, runs per over). */
internal fun runRatesOf(overs: List<OverRunRate>, total: (OverRunRate) -> Int?): List<Pair<Int, Float>> =
    overs.mapNotNull { data -> total(data)?.takeIf { data.over > 0 }?.let { data.over to it.toFloat() / data.over } }

/**
 * Premium Run Rate Comparison Chart
 * Shows run rate progression for both teams across overs
 */
@Composable
fun RunRateComparisonCard(
    overData: List<OverRunRate>,
    team1Name: String,
    team2Name: String,
    team1Color: Color = GoldPrimary,
    team2Color: Color = StatusInfo,
    requiredRunRate: Double? = null,
    modifier: Modifier = Modifier
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    // The required rate is a reference line, not a live event, so it is drawn in
    // secondary ink rather than the live red.
    val requiredColor = colors.textSecondary
    // Ambient shimmer removed: it drove nothing that reported a state change.
    val team1RunRates = runRatesOf(overData) { it.team1Total }
    val team2RunRates = runRatesOf(overData) { it.team2Total }
    // The strip for the rates beside the plot, wide enough for "10.0" at the reader's font size.
    val gutter = 40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val lastOver = (overData.maxOfOrNull { it.over } ?: 1).coerceAtLeast(1)

    val maxRunRate = max(
        team1RunRates.maxOfOrNull { it.second } ?: 0f,
        team2RunRates.maxOfOrNull { it.second } ?: 0f
    ).coerceAtLeast(requiredRunRate?.toFloat() ?: 6f).coerceAtLeast(1f)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        shape = BouncerThemeV2.shapes.medium,
        border = BorderStroke(1.dp, colors.divider)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        stringResource(R.string.run_rate_comparison_title),
                        style = typography.titleSmall,
                        color = colors.onSurface
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Legend
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            ) {
                LegendDot(color = team1Color, label = team1Name)
                LegendDot(color = team2Color, label = team2Name)
                if (requiredRunRate != null) {
                    LegendDot(
                        color = requiredColor,
                        label = stringResource(
                            R.string.run_rate_required_legend,
                            String.format(Locale.US, "%.2f", requiredRunRate),
                        ),
                        dashed = true,
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                Canvas(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val width = size.width
                    val height = size.height
                    val chartPadding = gutter.toPx()
                    val chartWidth = width - chartPadding
                    val chartHeight = height - 30.dp.toPx()
                    
                    val xStep = chartWidth / lastOver
                    
                    // Draw grid lines
                    val gridLines = 5
                    for (i in 0..gridLines) {
                        val y = chartHeight - (chartHeight * i / gridLines)
                        drawLine(
                            color = colors.divider,
                            start = Offset(chartPadding, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    
                    // Draw required run rate line
                    if (requiredRunRate != null) {
                        val y = chartHeight - (chartHeight * (requiredRunRate.toFloat() / maxRunRate))
                        val dashPath = Path().apply {
                            moveTo(chartPadding, y)
                            lineTo(width, y)
                        }
                        drawPath(
                            path = dashPath,
                            color = requiredColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                            )
                        )
                    }
                    
                    // Draw Team 2 line (if available)
                    if (team2RunRates.isNotEmpty()) {
                        val team2Path = Path()
                        team2RunRates.forEachIndexed { index, (over, runRate) ->
                            val x = chartPadding + over * xStep
                            val y = chartHeight - (chartHeight * (runRate / maxRunRate))
                            if (index == 0) {
                                team2Path.moveTo(x, y)
                            } else {
                                team2Path.lineTo(x, y)
                            }
                        }
                        
                        // Draw area under curve
                        val team2AreaPath = Path().apply {
                            addPath(team2Path)
                            lineTo(chartPadding + team2RunRates.last().first * xStep, chartHeight)
                            lineTo(chartPadding + team2RunRates.first().first * xStep, chartHeight)
                            close()
                        }
                        drawPath(
                            path = team2AreaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    team2Color.copy(alpha = 0.2f),
                                    team2Color.copy(alpha = 0.02f)
                                )
                            )
                        )
                        
                        // Draw line
                        drawPath(
                            path = team2Path,
                            color = team2Color,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        
                        // Draw points
                        team2RunRates.forEach { (over, runRate) ->
                            val x = chartPadding + over * xStep
                            val y = chartHeight - (chartHeight * (runRate / maxRunRate))
                            drawCircle(team2Color, 4.dp.toPx(), Offset(x, y))
                            drawCircle(colors.surface, 2.dp.toPx(), Offset(x, y))
                        }
                    }
                    
                    // Draw Team 1 line
                    if (team1RunRates.isNotEmpty()) {
                        val team1Path = Path()
                        team1RunRates.forEachIndexed { index, (over, runRate) ->
                            val x = chartPadding + over * xStep
                            val y = chartHeight - (chartHeight * (runRate / maxRunRate))
                            if (index == 0) {
                                team1Path.moveTo(x, y)
                            } else {
                                team1Path.lineTo(x, y)
                            }
                        }
                        
                        // Draw area under curve
                        val team1AreaPath = Path().apply {
                            addPath(team1Path)
                            lineTo(chartPadding + team1RunRates.last().first * xStep, chartHeight)
                            lineTo(chartPadding + team1RunRates.first().first * xStep, chartHeight)
                            close()
                        }
                        drawPath(
                            path = team1AreaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    team1Color.copy(alpha = 0.25f),
                                    team1Color.copy(alpha = 0.02f)
                                )
                            )
                        )
                        
                        // Draw line (no glow pass: decoration, not data)
                        drawPath(
                            path = team1Path,
                            color = team1Color,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        
                        // Draw points
                        team1RunRates.forEach { (over, runRate) ->
                            val x = chartPadding + over * xStep
                            val y = chartHeight - (chartHeight * (runRate / maxRunRate))
                            drawCircle(team1Color, 5.dp.toPx(), Offset(x, y))
                            drawCircle(colors.surface, 2.5.dp.toPx(), Offset(x, y))
                        }
                    }
                }
                
                // Overlay labels
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        // Up half a line, so each rate is level with its grid line.
                        .offset(y = -with(LocalDensity.current) { typography.labelSmall.lineHeight.toDp() } / 2)
                        .width(gutter - 4.dp)
                ) {
                    for (i in 5 downTo 0) {
                        val value = maxRunRate * i / 5
                        Text(
                            String.format(Locale.US, "%.1f", value),
                            style = typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            
            OverAxisLabels(maxOvers = lastOver, modifier = Modifier.padding(start = gutter))

            Text(
                stringResource(R.string.run_rate_axis_overs),
                style = typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Current run rates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RunRateIndicator(
                    label = team1Name,
                    runRate = team1RunRates.lastOrNull()?.second,
                    color = team1Color
                )
                RunRateIndicator(
                    label = team2Name,
                    runRate = team2RunRates.lastOrNull()?.second,
                    color = team2Color
                )
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    dashed: Boolean = false
) {
    val colors = BouncerThemeV2.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dashed) {
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .drawBehind {
                        drawLine(
                            color = color,
                            start = Offset.Zero,
                            end = Offset(size.width, 0f),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape)
            )
        }
        Text(
            label,
            style = BouncerThemeV2.typography.labelMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun RunRateIndicator(
    label: String,
    runRate: Float?,
    color: Color
) {
    val colors = BouncerThemeV2.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Team identity comes from the chart colour swatch; the figure itself is
            // ink, because a team colour is not guaranteed to read on both themes.
            Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
            Text(
                label,
                style = BouncerThemeV2.typography.labelMedium,
                color = colors.textSecondary
            )
        }
        Text(
            runRate?.let { String.format(Locale.US, "%.2f", it) } ?: "–",
            style = BouncerThemeV2.typography.numeric,
            color = colors.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Compact run rate display for match cards
 */
@Composable
fun CompactRunRateDisplay(
    currentRunRate: Float,
    requiredRunRate: Float?,
    modifier: Modifier = Modifier
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Current RR
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                stringResource(R.string.stat_crr),
                style = typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                String.format(Locale.US, "%.2f", currentRunRate),
                style = typography.numericSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        
        // Required RR
        if (requiredRunRate != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(R.string.stat_rrr),
                    style = typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    String.format(Locale.US, "%.2f", requiredRunRate),
                    style = typography.numericSmall,
                    color = if (requiredRunRate > currentRunRate) colors.error else colors.win,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Run rate trend indicator with arrow
 */
@Composable
fun RunRateTrendIndicator(
    previousRunRate: Float,
    currentRunRate: Float,
    modifier: Modifier = Modifier
) {
    val colors = BouncerThemeV2.colors
    val trend = currentRunRate - previousRunRate
    val trendColor = when {
        trend > 0.5f -> colors.win
        trend < -0.5f -> colors.error
        else -> colors.textSecondary
    }
    val trendIcon = when {
        trend > 0.5f -> Icons.AutoMirrored.Filled.TrendingUp
        trend < -0.5f -> Icons.AutoMirrored.Filled.TrendingDown
        else -> Icons.AutoMirrored.Filled.TrendingFlat
    }
    
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            trendIcon,
            contentDescription = null,
            tint = trendColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            String.format(Locale.US, "%.2f", currentRunRate),
            style = BouncerThemeV2.typography.numericSmall,
            color = trendColor,
            fontWeight = FontWeight.Bold
        )
    }
}
