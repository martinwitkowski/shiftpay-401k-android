package com.shiftpay.timetracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.MilestoneProjection
import com.shiftpay.timetracker.domain.RetirementCalculator
import com.shiftpay.timetracker.domain.RetirementComparisonResult
import com.shiftpay.timetracker.domain.YearlyChartPoint
import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintDark
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintLight
import com.shiftpay.timetracker.ui.theme.InvestIndigoEnd
import com.shiftpay.timetracker.ui.theme.InvestVioletStart
import com.shiftpay.timetracker.ui.theme.NegativeRed
import com.shiftpay.timetracker.ui.theme.NegativeRedDark
import com.shiftpay.timetracker.ui.theme.PositiveGreen
import com.shiftpay.timetracker.ui.theme.PositiveGreenDark
import com.shiftpay.timetracker.ui.theme.RothPurple
import com.shiftpay.timetracker.ui.theme.RothPurpleDark
import com.shiftpay.timetracker.ui.theme.VioletTintDark
import com.shiftpay.timetracker.ui.theme.VioletTintLight
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Calculator401kTab(
    uiState: ShiftPayUiState,
    onUpdateCalculatorSettings: ((Calculator401kSettings) -> Calculator401kSettings) -> Unit,
    onApplyAdjustedToDeductions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val calc = uiState.calculatorSettings
    val pay = uiState.paySettings
    val result = uiState.retirementComparison

    val darkTheme = isSystemInDarkTheme()
    val positiveColor = if (darkTheme) PositiveGreenDark else PositiveGreen
    val negativeColor = if (darkTheme) NegativeRedDark else NegativeRed
    val violetAccent = if (darkTheme) RothPurpleDark else RothPurple
    val violetTint = if (darkTheme) VioletTintDark else VioletTintLight
    val milestone35 = result.milestones.lastOrNull()

    var customGrossText by remember { mutableStateOf(Formatters.decimalInput(calc.customAnnualGross)) }
    var weeklyRegText by remember { mutableStateOf(Formatters.decimalInput(calc.expectedWeeklyRegularHours)) }
    var weeklyOtText by remember { mutableStateOf(Formatters.decimalInput(calc.expectedWeeklyOvertimeHours)) }
    var balanceText by remember { mutableStateOf(Formatters.decimalInput(calc.currentBalance)) }
    var matchText by remember { mutableStateOf(Formatters.decimalInput(calc.employerMatchPercent)) }
    var returnText by remember { mutableStateOf(Formatters.decimalInput(calc.expectedAnnualReturnPercent)) }

    LaunchedEffect(
        calc.customAnnualGross,
        calc.expectedWeeklyRegularHours,
        calc.expectedWeeklyOvertimeHours,
        calc.currentBalance,
        calc.employerMatchPercent,
        calc.expectedAnnualReturnPercent
    ) {
        if (customGrossText.toDoubleOrNull() != calc.customAnnualGross) customGrossText = Formatters.decimalInput(calc.customAnnualGross)
        if (weeklyRegText.toDoubleOrNull() != calc.expectedWeeklyRegularHours) weeklyRegText = Formatters.decimalInput(calc.expectedWeeklyRegularHours)
        if (weeklyOtText.toDoubleOrNull() != calc.expectedWeeklyOvertimeHours) weeklyOtText = Formatters.decimalInput(calc.expectedWeeklyOvertimeHours)
        if (balanceText.toDoubleOrNull() != calc.currentBalance) balanceText = Formatters.decimalInput(calc.currentBalance)
        if (matchText.toDoubleOrNull() != calc.employerMatchPercent) matchText = Formatters.decimalInput(calc.employerMatchPercent)
        if (returnText.toDoubleOrNull() != calc.expectedAnnualReturnPercent) returnText = Formatters.decimalInput(calc.expectedAnnualReturnPercent)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Vibrant Violet-to-Indigo Hero Banner + Contribution Boost Controls
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Violet-to-Indigo Gradient Hero Banner emphasizing savings & compound growth boost
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(InvestVioletStart, InvestIndigoEnd)
                                )
                            )
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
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
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "35-Year Growth Boost",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${Formatters.percent(pay.totalActive401kPercent)} → ${Formatters.percent(calc.totalAdjusted401kPercent)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (milestone35 != null) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = Formatters.wholeCurrency(milestone35.adjustedProjectedBalance),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                val diff35 = milestone35.balanceDifference
                                val gainBadgeColor = when {
                                    diff35 > 1.0 -> Color(0xFF10B981)
                                    diff35 < -1.0 -> Color(0xFFF43F5E)
                                    else -> Color.White.copy(alpha = 0.22f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = gainBadgeColor
                                ) {
                                    Text(
                                        text = when {
                                            diff35 > 1.0 -> "${Formatters.signedCurrency(diff35, whole = true)} more in 35 yrs"
                                            diff35 < -1.0 -> "${Formatters.signedCurrency(diff35, whole = true)} less in 35 yrs"
                                            else -> "Bump +1% to +5% below to see extra growth"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Extra Saved / Yr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = Formatters.signedCurrency(result.annualTotal401kDelta, whole = true),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Take-Home / Check",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = Formatters.signedCurrency(result.perPaycheckTakeHomeDelta),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp)) {
                        val typeOptions = listOf(
                            Contribution401kType.TRADITIONAL to "Trad",
                            Contribution401kType.ROTH to "Roth",
                            Contribution401kType.SPLIT to "Split"
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            typeOptions.forEachIndexed { index, (type, label) ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = typeOptions.size),
                                    selected = calc.adjustedContributionType == type,
                                    onClick = {
                                        onUpdateCalculatorSettings { current ->
                                            val updated = current.copy(adjustedContributionType = type)
                                            when (type) {
                                                Contribution401kType.ROTH -> if (updated.adjustedRothPercent == 0.0 && updated.adjustedTraditionalPercent > 0.0) {
                                                    updated.copy(adjustedRothPercent = updated.adjustedTraditionalPercent)
                                                } else updated
                                                Contribution401kType.TRADITIONAL -> if (updated.adjustedTraditionalPercent == 0.0 && updated.adjustedRothPercent > 0.0) {
                                                    updated.copy(adjustedTraditionalPercent = updated.adjustedRothPercent)
                                                } else updated
                                                Contribution401kType.SPLIT -> updated
                                            }
                                        }
                                    },
                                    label = { Text(label, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (calc.adjustedContributionType == Contribution401kType.TRADITIONAL ||
                            calc.adjustedContributionType == Contribution401kType.SPLIT
                        ) {
                            ContributionSliderControl(
                                label = "New Traditional 401(k)",
                                percent = calc.adjustedTraditionalPercent,
                                accentColor = positiveColor,
                                onChange = { newVal ->
                                    onUpdateCalculatorSettings { it.copy(adjustedTraditionalPercent = newVal) }
                                }
                            )
                        }

                        if (calc.adjustedContributionType == Contribution401kType.ROTH ||
                            calc.adjustedContributionType == Contribution401kType.SPLIT
                        ) {
                            if (calc.adjustedContributionType == Contribution401kType.SPLIT) {
                                Spacer(Modifier.height(8.dp))
                            }
                            ContributionSliderControl(
                                label = "New Roth 401(k)",
                                percent = calc.adjustedRothPercent,
                                accentColor = violetAccent,
                                onChange = { newVal ->
                                    onUpdateCalculatorSettings { it.copy(adjustedRothPercent = newVal) }
                                }
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Quick Boost",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(-1.0, 1.0, 2.0, 3.0, 5.0).forEach { delta ->
                                val isBoost = delta > 0
                                val sign = if (isBoost) "+" else ""
                                AssistChip(
                                    onClick = {
                                        onUpdateCalculatorSettings { current ->
                                            when (current.adjustedContributionType) {
                                                Contribution401kType.ROTH -> current.copy(
                                                    adjustedRothPercent = (current.adjustedRothPercent + delta).coerceIn(0.0, 35.0)
                                                )
                                                else -> current.copy(
                                                    adjustedTraditionalPercent = (current.adjustedTraditionalPercent + delta).coerceIn(0.0, 35.0)
                                                )
                                            }
                                        }
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (isBoost) violetTint else MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = if (isBoost) violetAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isBoost) violetAccent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    ),
                                    label = {
                                        Text(
                                            text = "$sign${delta.toInt()}%",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = onApplyAdjustedToDeductions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Apply ${Formatters.percent(calc.totalAdjusted401kPercent)} to My Deductions",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. One-Year Savings & Paycheck Impact Card
        item {
            OneYearImpactCard(
                result = result,
                payPeriodsPerYear = pay.payPeriodsPerYear,
                positiveColor = positiveColor,
                negativeColor = negativeColor
            )
        }

        // 3. 35-Year Growth Comparison Chart
        item {
            GrowthChartCard(
                points = result.yearlyPoints,
                currentPercent = result.currentScenario.totalContributionPercent,
                adjustedPercent = result.adjustedScenario.totalContributionPercent
            )
        }

        // 4. Exact Milestone Table: 10, 15, 20, 30, and 35 Years
        item {
            MilestonesCard(
                milestones = result.milestones,
                currentPercent = result.currentScenario.totalContributionPercent,
                adjustedPercent = result.adjustedScenario.totalContributionPercent,
                positiveColor = positiveColor,
                negativeColor = negativeColor
            )
        }

        // 5. Calculator Assumptions Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Projection Assumptions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Use my hourly pay rate",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Est. annual gross: ${Formatters.wholeCurrency(result.annualGrossIncome)}/yr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = calc.usePayRateForAnnualGross,
                            onCheckedChange = { useRate ->
                                onUpdateCalculatorSettings { it.copy(usePayRateForAnnualGross = useRate) }
                            }
                        )
                    }

                    AnimatedVisibility(visible = calc.usePayRateForAnnualGross) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = weeklyRegText,
                                onValueChange = { input ->
                                    weeklyRegText = input
                                    input.toDoubleOrNull()?.let { v ->
                                        onUpdateCalculatorSettings { it.copy(expectedWeeklyRegularHours = v.coerceAtLeast(0.0)) }
                                    }
                                },
                                label = { Text("Reg hrs/wk") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = weeklyOtText,
                                onValueChange = { input ->
                                    weeklyOtText = input
                                    input.toDoubleOrNull()?.let { v ->
                                        onUpdateCalculatorSettings { it.copy(expectedWeeklyOvertimeHours = v.coerceAtLeast(0.0)) }
                                    }
                                },
                                label = { Text("Avg OT hrs/wk") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    AnimatedVisibility(visible = !calc.usePayRateForAnnualGross) {
                        OutlinedTextField(
                            value = customGrossText,
                            onValueChange = { input ->
                                customGrossText = input
                                input.toDoubleOrNull()?.let { v ->
                                    onUpdateCalculatorSettings { it.copy(customAnnualGross = v.coerceAtLeast(0.0)) }
                                }
                            },
                            label = { Text("Annual Gross Income") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { input ->
                            balanceText = input
                            input.toDoubleOrNull()?.let { v ->
                                onUpdateCalculatorSettings { it.copy(currentBalance = v.coerceAtLeast(0.0)) }
                            }
                        },
                        label = { Text("Current 401(k) Balance") },
                        prefix = { Text("$") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = matchText,
                            onValueChange = { input ->
                                matchText = input
                                input.toDoubleOrNull()?.let { v ->
                                    onUpdateCalculatorSettings { it.copy(employerMatchPercent = v.coerceIn(0.0, 25.0)) }
                                }
                            },
                            label = { Text("Match %") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = returnText,
                            onValueChange = { input ->
                                returnText = input
                                input.toDoubleOrNull()?.let { v ->
                                    onUpdateCalculatorSettings { it.copy(expectedAnnualReturnPercent = v.coerceIn(0.0, 20.0)) }
                                }
                            },
                            label = { Text("Return %") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5.0, 7.0, 8.0, 10.0).forEach { rate ->
                            AssistChip(
                                onClick = {
                                    returnText = Formatters.decimalInput(rate)
                                    onUpdateCalculatorSettings { it.copy(expectedAnnualReturnPercent = rate) }
                                },
                                label = { Text("${rate.toInt()}% return", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContributionSliderControl(
    label: String,
    percent: Double,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onChange: (Double) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = Formatters.percent(percent),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = percent.toFloat().coerceIn(0f, 30f),
            onValueChange = { raw ->
                val snapped = (raw * 2f).roundToInt() / 2.0
                onChange(snapped)
            },
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = accentColor.copy(alpha = 0.22f)
            ),
            valueRange = 0f..30f
        )
    }
}

@Composable
private fun OneYearImpactCard(
    result: RetirementComparisonResult,
    payPeriodsPerYear: Int,
    positiveColor: Color,
    negativeColor: Color
) {
    val darkTheme = isSystemInDarkTheme()
    val violetAccent = if (darkTheme) RothPurpleDark else RothPurple
    val violetTint = if (darkTheme) VioletTintDark else VioletTintLight
    val current = result.currentScenario
    val adjusted = result.adjustedScenario
    val totalDeltaColor = if (result.annualTotal401kDelta >= 0) positiveColor else negativeColor
    val takeHomeDelta = result.perPaycheckTakeHomeDelta

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "1-Year 401(k) Savings Impact",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "You Save / Yr",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                        Text(
                            text = Formatters.wholeCurrency(adjusted.annualEmployeeContribution),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.signedCurrency(result.annualContributionDelta, whole = true)} vs now",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (result.annualContributionDelta >= 0) positiveColor else negativeColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = violetTint,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total w/ Match",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = violetAccent,
                            maxLines = 1
                        )
                        Text(
                            text = Formatters.wholeCurrency(adjusted.annualTotalInto401k),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = violetAccent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.signedCurrency(result.annualTotal401kDelta, whole = true)}/yr",
                            style = MaterialTheme.typography.labelSmall,
                            color = totalDeltaColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val paycheckSummary = when {
                        abs(takeHomeDelta) < 0.01 ->
                            "No change to your take-home paycheck ($payPeriodsPerYear paychecks/yr)."
                        takeHomeDelta > 0 ->
                            "Lowering your contribution adds ~${Formatters.currency(takeHomeDelta)} to each take-home paycheck ($payPeriodsPerYear/yr)."
                        else ->
                            "Raising your contribution reduces each take-home paycheck by ~${Formatters.currency(abs(takeHomeDelta))} ($payPeriodsPerYear/yr)."
                    }
                    Text(
                        text = paycheckSummary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (adjusted.estimatedAnnualTaxSavings > 1.0) {
                        Text(
                            text = "Est. annual tax savings from Traditional 401(k): ${Formatters.wholeCurrency(adjusted.estimatedAnnualTaxSavings)}/yr",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = positiveColor
                        )
                    }
                    if (adjusted.annualEmployerMatch < current.annualEmployerMatch - 1.0) {
                        Text(
                            text = "Heads up: Lowering below your employer match cap forfeits ${Formatters.wholeCurrency(current.annualEmployerMatch - adjusted.annualEmployerMatch)}/yr in free match!",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = negativeColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrowthChartCard(
    points: List<YearlyChartPoint>,
    currentPercent: Double,
    adjustedPercent: Double
) {
    val darkTheme = isSystemInDarkTheme()
    val emeraldLineColor = if (darkTheme) PositiveGreenDark else PositiveGreen
    val violetLineColor = if (darkTheme) RothPurpleDark else RothPurple
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val maxVal = remember(points) {
        val rawMax = points.maxOfOrNull { maxOf(it.currentBalance, it.adjustedBalance) } ?: 100_000.0
        maxOf(rawMax * 1.08, 10_000.0)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "35-Year Growth Trajectory",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(color = emeraldLineColor, label = "New (${Formatters.percent(adjustedPercent)})")
                LegendItem(color = violetLineColor, label = "Current (${Formatters.percent(currentPercent)})")
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(194.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(56.dp)
                        .height(170.dp),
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
                            .height(170.dp)
                    ) {
                        if (points.size < 2) return@Canvas
                        val w = size.width
                        val h = size.height
                        val padY = 8.dp.toPx()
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

                        fun xForYear(year: Int): Float = (year.toFloat() / RetirementCalculator.MAX_PROJECTION_YEARS) * w
                        fun yForVal(v: Double): Float = padY + usableH * (1f - (v / maxVal).toFloat().coerceIn(0f, 1f))

                        // Subtle emerald gradient fill underneath the adjusted trajectory
                        val areaPath = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xForYear(pt.year)
                            val y = yForVal(pt.adjustedBalance)
                            if (idx == 0) {
                                areaPath.moveTo(x, baseY)
                                areaPath.lineTo(x, y)
                            } else {
                                areaPath.lineTo(x, y)
                            }
                        }
                        areaPath.lineTo(xForYear(points.last().year), baseY)
                        areaPath.close()
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    emeraldLineColor.copy(alpha = 0.24f),
                                    emeraldLineColor.copy(alpha = 0.02f)
                                ),
                                startY = padY,
                                endY = baseY
                            )
                        )

                        // Current baseline trajectory in vibrant violet dashed stroke
                        val currentPath = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xForYear(pt.year)
                            val y = yForVal(pt.currentBalance)
                            if (idx == 0) currentPath.moveTo(x, y) else currentPath.lineTo(x, y)
                        }
                        drawPath(
                            path = currentPath,
                            color = violetLineColor,
                            style = Stroke(
                                width = 2.75.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )

                        // Adjusted growth trajectory in bold vibrant emerald
                        val adjustedPath = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = xForYear(pt.year)
                            val y = yForVal(pt.adjustedBalance)
                            if (idx == 0) adjustedPath.moveTo(x, y) else adjustedPath.lineTo(x, y)
                        }
                        drawPath(
                            path = adjustedPath,
                            color = emeraldLineColor,
                            style = Stroke(width = 3.75.dp.toPx(), cap = StrokeCap.Round)
                        )

                        RetirementCalculator.MILESTONE_YEARS.forEach { yr ->
                            val pt = points.getOrNull(yr) ?: return@forEach
                            val x = xForYear(yr)
                            val y = yForVal(pt.adjustedBalance)
                            drawCircle(color = emeraldLineColor.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = Offset(x, y))
                            drawCircle(color = surfaceColor, radius = 5.2.dp.toPx(), center = Offset(x, y))
                            drawCircle(color = emeraldLineColor, radius = 3.6.dp.toPx(), center = Offset(x, y))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("0y", "10y", "15y", "20y", "30y", "35y").forEach { lbl ->
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun MilestonesCard(
    milestones: List<MilestoneProjection>,
    currentPercent: Double,
    adjustedPercent: Double,
    positiveColor: Color,
    negativeColor: Color
) {
    val darkTheme = isSystemInDarkTheme()
    val violetAccent = if (darkTheme) RothPurpleDark else RothPurple
    val violetTint = if (darkTheme) VioletTintDark else VioletTintLight
    val negativeTint = if (darkTheme) DeductionRoseTintDark else DeductionRoseTintLight

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Projected Balance Milestones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "New (${Formatters.percent(adjustedPercent)}) vs Current (${Formatters.percent(currentPercent)})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            milestones.forEachIndexed { idx, milestone ->
                val isGain = milestone.balanceDifference > 1.0
                val isLoss = milestone.balanceDifference < -1.0
                val diffColor = when {
                    isGain -> positiveColor
                    isLoss -> negativeColor
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val diffBadgeBg = when {
                    isGain -> MaterialTheme.colorScheme.primaryContainer
                    isLoss -> negativeTint
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = violetTint
                        ) {
                            Text(
                                text = "${milestone.years}y",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = violetAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = Formatters.wholeCurrency(milestone.adjustedProjectedBalance),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Now: ${Formatters.wholeCurrency(milestone.currentProjectedBalance)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = diffBadgeBg
                            ) {
                                Text(
                                    text = Formatters.signedCurrency(milestone.balanceDifference, whole = true),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = diffColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "growth ${Formatters.compactCurrency(milestone.adjustedInvestmentGrowth)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (idx < milestones.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}
