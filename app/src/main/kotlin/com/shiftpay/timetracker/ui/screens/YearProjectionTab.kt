package com.shiftpay.timetracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.CumulativeProjectionPoint
import com.shiftpay.timetracker.domain.YearProjectionCalculator
import com.shiftpay.timetracker.domain.YearProjectionSummary
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintDark
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintLight
import com.shiftpay.timetracker.ui.theme.HeroCobaltEnd
import com.shiftpay.timetracker.ui.theme.HeroEmeraldStart
import com.shiftpay.timetracker.ui.theme.HeroTealMid
import com.shiftpay.timetracker.ui.theme.IndigoTintDark
import com.shiftpay.timetracker.ui.theme.IndigoTintLight
import com.shiftpay.timetracker.ui.theme.LocationBlue
import com.shiftpay.timetracker.ui.theme.LocationBlueDark
import com.shiftpay.timetracker.ui.theme.NegativeRed
import com.shiftpay.timetracker.ui.theme.NegativeRedDark
import com.shiftpay.timetracker.ui.theme.OvertimeAmber
import com.shiftpay.timetracker.ui.theme.OvertimeAmberDark
import com.shiftpay.timetracker.ui.theme.OvertimeTintDark
import com.shiftpay.timetracker.ui.theme.OvertimeTintLight
import com.shiftpay.timetracker.ui.theme.PositiveGreen
import com.shiftpay.timetracker.ui.theme.PositiveGreenDark
import com.shiftpay.timetracker.ui.theme.RothPurple
import com.shiftpay.timetracker.ui.theme.RothPurpleDark
import com.shiftpay.timetracker.ui.theme.SkyTintDark
import com.shiftpay.timetracker.ui.theme.SkyTintLight
import com.shiftpay.timetracker.ui.theme.TaxIndigo
import com.shiftpay.timetracker.ui.theme.TaxIndigoDark
import com.shiftpay.timetracker.ui.theme.VioletTintDark
import com.shiftpay.timetracker.ui.theme.VioletTintLight
import kotlin.math.roundToInt

@Composable
fun YearProjectionTab(
    uiState: ShiftPayUiState,
    onSelectProjectionYear: (Int) -> Unit,
    onNavigateToShiftPay: () -> Unit,
    onNavigateToInvest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val projection = uiState.yearProjection
    val darkTheme = isSystemInDarkTheme()

    val emerald = if (darkTheme) PositiveGreenDark else PositiveGreen
    val cobalt = if (darkTheme) LocationBlueDark else HeroCobaltEnd
    val skyAccent = if (darkTheme) LocationBlueDark else LocationBlue
    val rose = if (darkTheme) NegativeRedDark else NegativeRed
    val violet = if (darkTheme) RothPurpleDark else RothPurple
    val amber = if (darkTheme) OvertimeAmberDark else OvertimeAmber
    val indigo = if (darkTheme) TaxIndigoDark else TaxIndigo

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!projection.hasData) {
            item {
                EmptyYearProjectionCard(
                    projection = projection,
                    onSelectProjectionYear = onSelectProjectionYear,
                    onNavigateToShiftPay = onNavigateToShiftPay
                )
            }
        } else {
            // 1. Gradient Year Projection Hero Card
            item {
                YearProjectionHeroCard(
                    projection = projection,
                    onSelectProjectionYear = onSelectProjectionYear
                )
            }

            // 2. Average Return & Pace Card
            item {
                AverageReturnAndPaceCard(
                    projection = projection,
                    emerald = emerald,
                    cobalt = skyAccent,
                    violet = violet,
                    amber = amber,
                    onNavigateToInvest = onNavigateToInvest
                )
            }

            // 3. Chart 1: Annual Paycheck Split Donut Chart
            item {
                AnnualPaycheckSplitDonutCard(
                    projection = projection,
                    emerald = emerald,
                    rose = rose,
                    violet = violet,
                    amber = amber
                )
            }

            // 4. Chart 2: 12-Month Cumulative Projection Chart (Jan–Dec)
            item {
                CumulativeProjectionChartCard(
                    projection = projection,
                    cobalt = cobalt,
                    emerald = emerald,
                    rose = rose,
                    violet = violet
                )
            }

            // 5. Chart 3: Projected Taxes & 401(k) Breakdown Horizontal Bars
            item {
                ProjectedTaxesAnd401kBreakdownCard(
                    projection = projection,
                    emerald = emerald,
                    cobalt = skyAccent,
                    indigo = indigo,
                    rose = rose,
                    violet = violet,
                    amber = amber
                )
            }
        }
    }
}

@Composable
private fun YearSwitcherPill(
    selectedYear: Int,
    availableYears: List<Int>,
    onSelectYear: (Int) -> Unit,
    onLightBackground: Boolean
) {
    val currentIdx = availableYears.indexOf(selectedYear)
    val canGoPrev = currentIdx > 0
    val canGoNext = currentIdx >= 0 && currentIdx < availableYears.lastIndex
    val containerColor = if (onLightBackground) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.White.copy(alpha = 0.2f)
    }
    val contentColor = if (onLightBackground) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        Color.White
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (availableYears.size > 1) 4.dp else 12.dp, vertical = 2.dp)
        ) {
            if (availableYears.size > 1) {
                IconButton(
                    onClick = { if (canGoPrev) onSelectYear(availableYears[currentIdx - 1]) },
                    enabled = canGoPrev,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous year",
                        tint = contentColor.copy(alpha = if (canGoPrev) 1f else 0.38f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = selectedYear.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            if (availableYears.size > 1) {
                IconButton(
                    onClick = { if (canGoNext) onSelectYear(availableYears[currentIdx + 1]) },
                    enabled = canGoNext,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next year",
                        tint = contentColor.copy(alpha = if (canGoNext) 1f else 0.38f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyYearProjectionCard(
    projection: YearProjectionSummary,
    onSelectProjectionYear: (Int) -> Unit,
    onNavigateToShiftPay: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (projection.availableYears.size > 1) {
                YearSwitcherPill(
                    selectedYear = projection.year,
                    availableYears = projection.availableYears,
                    onSelectYear = onSelectProjectionYear,
                    onLightBackground = true
                )
                Spacer(Modifier.height(16.dp))
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroCobaltEnd, HeroTealMid, HeroEmeraldStart)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "No ${projection.year} Shifts Logged Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Log shifts on Shift Pay to unlock live full-year gross, net take-home, progressive tax, and 401(k) projections.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onNavigateToShiftPay,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HeroEmeraldStart)
            ) {
                Text(
                    text = "Go to Shift Pay",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun YearProjectionHeroCard(
    projection: YearProjectionSummary,
    onSelectProjectionYear: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroCobaltEnd, HeroTealMid, HeroEmeraldStart)
                    )
                )
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${projection.year} Annual Projection",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val periodWord = if (projection.ytdActivePeriods == 1) "pay period" else "pay periods"
                        val shiftWord = if (projection.ytdShiftCount == 1) "shift" else "shifts"
                        Text(
                            text = "${projection.ytdActivePeriods} active $periodWord · ${projection.ytdShiftCount} $shiftWord logged",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    YearSwitcherPill(
                        selectedYear = projection.year,
                        availableYears = projection.availableYears,
                        onSelectYear = onSelectProjectionYear,
                        onLightBackground = false
                    )
                }

                Spacer(Modifier.height(14.dp))

                // 2x2 Grid of Projected Annual Metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroProjectionTile(
                        title = "Projected Net",
                        value = Formatters.wholeCurrency(projection.projectedAnnualNet),
                        subtitle = "YTD ${Formatters.currency(projection.ytdNet)}",
                        modifier = Modifier.weight(1f)
                    )
                    HeroProjectionTile(
                        title = "Projected Gross",
                        value = Formatters.wholeCurrency(projection.projectedAnnualGross),
                        subtitle = "YTD ${Formatters.currency(projection.ytdGross)}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroProjectionTile(
                        title = "Projected Taxes",
                        value = Formatters.wholeCurrency(projection.projectedAnnualTaxes),
                        subtitle = "${Formatters.percent(projection.effectiveTaxRatePercent)} eff. · YTD ${Formatters.compactCurrency(projection.ytdTotalTaxes)}",
                        modifier = Modifier.weight(1f)
                    )
                    HeroProjectionTile(
                        title = "Projected 401(k)",
                        value = Formatters.wholeCurrency(projection.projectedAnnual401k),
                        subtitle = "YTD ${Formatters.currency(projection.ytdTotal401k)}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroProjectionTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AverageReturnAndPaceCard(
    projection: YearProjectionSummary,
    emerald: Color,
    cobalt: Color,
    violet: Color,
    amber: Color,
    onNavigateToInvest: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val emeraldTint = MaterialTheme.colorScheme.primaryContainer
    val skyTint = if (darkTheme) SkyTintDark else SkyTintLight
    val amberTint = if (darkTheme) OvertimeTintDark else OvertimeTintLight
    val indigoTint = if (darkTheme) IndigoTintDark else IndigoTintLight
    val violetTint = if (darkTheme) VioletTintDark else VioletTintLight

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = emerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Average Return & Pace",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PaceStatTile(
                    label = "Avg / Shift (Net)",
                    value = Formatters.currency(projection.avgNetPerShift),
                    subtext = "Gross ${Formatters.currency(projection.avgGrossPerShift)}",
                    containerColor = emeraldTint,
                    accentColor = emerald,
                    modifier = Modifier.weight(1f)
                )
                PaceStatTile(
                    label = "Avg / Week (Net)",
                    value = Formatters.currency(projection.avgNetPerWeek),
                    subtext = "Gross ${Formatters.currency(projection.avgGrossPerWeek)}",
                    containerColor = skyTint,
                    accentColor = cobalt,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PaceStatTile(
                    label = "Avg / Month (Net)",
                    value = Formatters.currency(projection.avgMonthlyNet),
                    subtext = "Gross ${Formatters.currency(projection.avgMonthlyGross)}",
                    containerColor = indigoTint,
                    accentColor = if (darkTheme) TaxIndigoDark else TaxIndigo,
                    modifier = Modifier.weight(1f)
                )
                PaceStatTile(
                    label = "Take-Home Rate",
                    value = Formatters.percent(projection.effectiveTakeHomePercent),
                    subtext = "Tax ${Formatters.percent(projection.effectiveTaxRatePercent)} · 401k ${Formatters.percent(projection.effective401kRatePercent)}",
                    containerColor = amberTint,
                    accentColor = amber,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Highlighted Projected 1-Year 401(k) Return & Employer Match Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = violetTint,
                border = BorderStroke(1.dp, violet.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                tint = violet,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "1-Year 401(k) Return & Match",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = violet,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onNavigateToInvest,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "${Formatters.percent(projection.expectedAnnualReturnPercent)}/yr",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = violet,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Est. 1-Yr Return",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = Formatters.signedCurrency(projection.projectedAnnual401kInvestmentReturn),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Employer Match",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = "+${Formatters.currency(projection.projectedAnnualEmployerMatch)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = violet,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaceStatTile(
    label: String,
    value: String,
    subtext: String,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class DonutSlice(
    val label: String,
    val amount: Double,
    val color: Color
)

@Composable
private fun AnnualPaycheckSplitDonutCard(
    projection: YearProjectionSummary,
    emerald: Color,
    rose: Color,
    violet: Color,
    amber: Color
) {
    val slices = remember(projection, emerald, rose, violet, amber) {
        listOf(
            DonutSlice("Net Take-Home", projection.projectedAnnualNet.coerceAtLeast(0.0), emerald),
            DonutSlice("Total Taxes", projection.projectedAnnualTaxes.coerceAtLeast(0.0), rose),
            DonutSlice("401(k) Savings", projection.projectedAnnual401k.coerceAtLeast(0.0), violet),
            DonutSlice("Union & Other", projection.projectedAnnualUnionAndOther.coerceAtLeast(0.0), amber)
        )
    }
    val total = remember(slices) { slices.sumOf { it.amount }.coerceAtLeast(1.0) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Annual Paycheck Split",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Where every projected ${projection.year} gross dollar goes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Donut Canvas with centered Gross readout
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 20.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        val nonZeroCount = slices.count { it.amount > 0.01 }
                        val gapDegrees = if (nonZeroCount > 1) 2.5f else 0f
                        var startAngle = -90f
                        slices.forEach { slice ->
                            if (slice.amount > 0.01) {
                                val rawSweep = ((slice.amount / total) * 360.0).toFloat()
                                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                                drawArc(
                                    color = slice.color,
                                    startAngle = startAngle + gapDegrees / 2f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += rawSweep
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Gross / Yr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = Formatters.compactCurrency(projection.projectedAnnualGross),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Itemized Legend
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    slices.forEach { slice ->
                        val pct = if (projection.projectedAnnualGross > 0.0) {
                            (slice.amount / projection.projectedAnnualGross) * 100.0
                        } else 0.0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(slice.color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.percent(pct),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                text = Formatters.wholeCurrency(slice.amount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CumulativeProjectionChartCard(
    projection: YearProjectionSummary,
    cobalt: Color,
    emerald: Color,
    rose: Color,
    violet: Color
) {
    val points = projection.cumulativePoints
    val defaultSelectedMonth = remember(points) {
        val lastActual = points.indexOfLast { it.isActual }
        if (lastActual in 0..11) lastActual else 11
    }
    var selectedMonthIdx by remember { mutableIntStateOf(defaultSelectedMonth) }
    LaunchedEffect(projection.year, defaultSelectedMonth) {
        selectedMonthIdx = defaultSelectedMonth
    }

    val selectedPoint = points.getOrNull(selectedMonthIdx) ?: points.lastOrNull()
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val darkTheme = isSystemInDarkTheme()
    val inspectTint = if (darkTheme) SkyTintDark else SkyTintLight

    val maxVal = remember(points) {
        val raw = points.maxOfOrNull { it.cumulativeGross } ?: 10_000.0
        maxOf(raw * 1.10, 1_000.0)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "12-Month Cumulative Trajectory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Solid = Actual YTD · Dashed = Projected Pace",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChartLegendDot(color = cobalt, label = "Gross")
                ChartLegendDot(color = emerald, label = "Net")
                ChartLegendDot(color = rose, label = "Taxes")
                ChartLegendDot(color = violet, label = "401(k)")
            }

            Spacer(Modifier.height(12.dp))

            // Multi-line Canvas with Y-axis labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(50.dp)
                        .height(172.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Formatters.compactCurrency(maxVal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = Formatters.compactCurrency(maxVal * 0.5),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "$0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    if (size.width > 0) {
                                        val idx = ((offset.x / size.width) * 11f).roundToInt().coerceIn(0, 11)
                                        selectedMonthIdx = idx
                                    }
                                }
                            }
                    ) {
                        if (points.size < 2) return@Canvas
                        val w = size.width
                        val h = size.height
                        val padY = 10.dp.toPx()
                        val usableH = h - padY * 2
                        val baseY = padY + usableH

                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = padY + usableH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        fun xFor(idx: Int): Float = (idx / 11f) * w
                        fun yFor(v: Double): Float = padY + usableH * (1f - (v / maxVal).toFloat().coerceIn(0f, 1f))

                        // Subtle emerald gradient fill under Net curve
                        val netArea = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val y = yFor(pt.cumulativeNet)
                            if (idx == 0) {
                                netArea.moveTo(x, baseY)
                                netArea.lineTo(x, y)
                            } else {
                                netArea.lineTo(x, y)
                            }
                        }
                        netArea.lineTo(xFor(points.lastIndex), baseY)
                        netArea.close()
                        drawPath(
                            path = netArea,
                            brush = Brush.verticalGradient(
                                colors = listOf(emerald.copy(alpha = 0.20f), emerald.copy(alpha = 0.01f)),
                                startY = padY,
                                endY = baseY
                            )
                        )

                        val lastActualIdx = points.indexOfLast { it.isActual }
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

                        fun drawSplitSeries(
                            selector: (CumulativeProjectionPoint) -> Double,
                            color: Color,
                            strokeDp: Float
                        ) {
                            val strokePx = strokeDp.dp.toPx()
                            if (lastActualIdx >= 0) {
                                val actualPath = Path()
                                for (i in 0..lastActualIdx) {
                                    val x = xFor(i)
                                    val y = yFor(selector(points[i]))
                                    if (i == 0) actualPath.moveTo(x, y) else actualPath.lineTo(x, y)
                                }
                                drawPath(
                                    path = actualPath,
                                    color = color,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            val projStart = lastActualIdx.coerceAtLeast(0)
                            if (lastActualIdx < points.lastIndex) {
                                val projPath = Path()
                                for (i in projStart..points.lastIndex) {
                                    val x = xFor(i)
                                    val y = yFor(selector(points[i]))
                                    if (i == projStart) projPath.moveTo(x, y) else projPath.lineTo(x, y)
                                }
                                drawPath(
                                    path = projPath,
                                    color = color.copy(alpha = 0.78f),
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round, pathEffect = dashEffect)
                                )
                            }
                        }

                        drawSplitSeries({ it.cumulativeGross }, cobalt, 3.0f)
                        drawSplitSeries({ it.cumulativeNet }, emerald, 3.2f)
                        drawSplitSeries({ it.cumulativeTaxes }, rose, 2.2f)
                        drawSplitSeries({ it.cumulative401k }, violet, 2.2f)

                        // Selected month vertical indicator & highlight dots
                        if (selectedMonthIdx in points.indices) {
                            val selX = xFor(selectedMonthIdx)
                            drawLine(
                                color = cobalt.copy(alpha = 0.4f),
                                start = Offset(selX, padY),
                                end = Offset(selX, baseY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                            val pt = points[selectedMonthIdx]
                            listOf(
                                pt.cumulativeGross to cobalt,
                                pt.cumulativeNet to emerald,
                                pt.cumulativeTaxes to rose,
                                pt.cumulative401k to violet
                            ).forEach { (value, color) ->
                                val y = yFor(value)
                                drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = Offset(selX, y))
                                drawCircle(color = color, radius = 3.5.dp.toPx(), center = Offset(selX, y))
                            }
                        }
                    }

                    // Interactive Month Initials Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        YearProjectionCalculator.MONTH_INITIALS.forEachIndexed { idx, initial ->
                            val isSelected = idx == selectedMonthIdx
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (isSelected) cobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { selectedMonthIdx = idx }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Selected Month Inspector Strip
            if (selectedPoint != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = inspectTint,
                    border = BorderStroke(1.dp, cobalt.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedPoint.monthLabel} ${projection.year} Cumulative",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selectedPoint.isActual) emerald.copy(alpha = 0.18f) else cobalt.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (selectedPoint.isActual) "Actual YTD" else "Projected Pace",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedPoint.isActual) emerald else cobalt,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InspectorMiniStat("Gross", Formatters.wholeCurrency(selectedPoint.cumulativeGross), cobalt, Modifier.weight(1f))
                            InspectorMiniStat("Net", Formatters.wholeCurrency(selectedPoint.cumulativeNet), emerald, Modifier.weight(1f))
                            InspectorMiniStat("Taxes", Formatters.wholeCurrency(selectedPoint.cumulativeTaxes), rose, Modifier.weight(1f))
                            InspectorMiniStat("401(k)", Formatters.wholeCurrency(selectedPoint.cumulative401k), violet, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

private data class BreakdownBarRowData(
    val label: String,
    val amount: Double,
    val subtext: String,
    val color: Color
)

@Composable
private fun ProjectedTaxesAnd401kBreakdownCard(
    projection: YearProjectionSummary,
    emerald: Color,
    cobalt: Color,
    indigo: Color,
    rose: Color,
    violet: Color,
    amber: Color
) {
    val darkTheme = isSystemInDarkTheme()
    val roseTint = if (darkTheme) DeductionRoseTintDark else DeductionRoseTintLight
    val taxRows = remember(projection, rose, indigo, cobalt, amber) {
        buildList {
            add(
                BreakdownBarRowData(
                    label = "Federal Income Tax",
                    amount = projection.projectedAnnualFederalTax,
                    subtext = "YTD ${Formatters.currency(projection.ytdFederalTax)}",
                    color = rose
                )
            )
            add(
                BreakdownBarRowData(
                    label = "NY State Tax",
                    amount = projection.projectedAnnualStateTax,
                    subtext = "YTD ${Formatters.currency(projection.ytdStateTax)}",
                    color = indigo
                )
            )
            add(
                BreakdownBarRowData(
                    label = "Local Tax (NYC / Yonkers)",
                    amount = projection.projectedAnnualLocalTax,
                    subtext = "YTD ${Formatters.currency(projection.ytdLocalTax)}",
                    color = cobalt
                )
            )
            add(
                BreakdownBarRowData(
                    label = "FICA (Social Security + Medicare)",
                    amount = projection.projectedAnnualFica,
                    subtext = "YTD ${Formatters.currency(projection.ytdFica)}",
                    color = amber
                )
            )
            add(
                BreakdownBarRowData(
                    label = "NY Statutory (PFL & SDI)",
                    amount = projection.projectedAnnualNyStatutory,
                    subtext = "YTD ${Formatters.currency(projection.ytdNyStatutory)}",
                    color = rose.copy(alpha = 0.72f)
                )
            )
            if (projection.projectedAnnualCustomTaxes > 0.01) {
                add(
                    BreakdownBarRowData(
                        label = "Additional Custom Taxes",
                        amount = projection.projectedAnnualCustomTaxes,
                        subtext = "YTD ${Formatters.currency(projection.ytdCustomTaxes)}",
                        color = indigo.copy(alpha = 0.78f)
                    )
                )
            }
        }
    }

    val retirementAndOtherRows = remember(projection, violet, emerald, cobalt, amber) {
        buildList {
            add(
                BreakdownBarRowData(
                    label = "Traditional 401(k)",
                    amount = projection.projectedAnnualTraditional401k,
                    subtext = "YTD ${Formatters.currency(projection.ytdTraditional401k)}",
                    color = violet
                )
            )
            add(
                BreakdownBarRowData(
                    label = "Roth 401(k)",
                    amount = projection.projectedAnnualRoth401k,
                    subtext = "YTD ${Formatters.currency(projection.ytdRoth401k)}",
                    color = cobalt
                )
            )
            add(
                BreakdownBarRowData(
                    label = "Employer 401(k) Match",
                    amount = projection.projectedAnnualEmployerMatch,
                    subtext = "Annual match estimate",
                    color = emerald
                )
            )
            add(
                BreakdownBarRowData(
                    label = "Est. 1-Year 401(k) Return",
                    amount = projection.projectedAnnual401kInvestmentReturn.coerceAtLeast(0.0),
                    subtext = "At ${Formatters.percent(projection.expectedAnnualReturnPercent)}/yr avg return",
                    color = emerald.copy(alpha = 0.85f)
                )
            )
            if (projection.projectedAnnualUnionAndOther > 0.01) {
                add(
                    BreakdownBarRowData(
                        label = "Union & Other Deductions",
                        amount = projection.projectedAnnualUnionAndOther,
                        subtext = "YTD ${Formatters.currency(projection.ytdUnionAndOther)}",
                        color = amber
                    )
                )
            }
        }
    }

    val maxBarAmount = remember(taxRows, retirementAndOtherRows) {
        maxOf(
            taxRows.maxOfOrNull { it.amount } ?: 1.0,
            retirementAndOtherRows.maxOfOrNull { it.amount } ?: 1.0,
            1.0
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Projected Taxes & 401(k)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = roseTint
                ) {
                    Text(
                        text = "${Formatters.percent(projection.effectiveTaxRatePercent)} eff. tax",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = rose,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "ESTIMATED ANNUAL TAXES",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                taxRows.forEach { row ->
                    HorizontalBreakdownBar(row = row, maxAmount = maxBarAmount)
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            Text(
                text = "401(K) & INVESTMENT GROWTH",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                retirementAndOtherRows.forEach { row ->
                    HorizontalBreakdownBar(row = row, maxAmount = maxBarAmount)
                }
            }
        }
    }
}

@Composable
private fun HorizontalBreakdownBar(
    row: BreakdownBarRowData,
    maxAmount: Double
) {
    val fraction = (row.amount / maxAmount).toFloat().coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = Formatters.wholeCurrency(row.amount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = row.color,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(row.color)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = row.subtext,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
