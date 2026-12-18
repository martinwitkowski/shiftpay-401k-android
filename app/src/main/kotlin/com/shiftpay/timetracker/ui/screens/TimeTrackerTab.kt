package com.shiftpay.timetracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PayrollPeriodCalculator
import com.shiftpay.timetracker.domain.PayrollWindow
import com.shiftpay.timetracker.domain.PeriodPaySummary
import com.shiftpay.timetracker.model.MAX_SHIFT_DESCRIPTION_LENGTH
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.TimeEntry
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import com.shiftpay.timetracker.ui.components.TimePickerDialogWrapper
import com.shiftpay.timetracker.ui.theme.NegativeRed
import com.shiftpay.timetracker.ui.theme.NegativeRedDark
import com.shiftpay.timetracker.ui.theme.OvertimeAmber
import com.shiftpay.timetracker.ui.theme.PositiveGreen
import com.shiftpay.timetracker.ui.theme.PositiveGreenDark
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun TimeTrackerTab(
    uiState: ShiftPayUiState,
    onSelectFilter: (PayPeriodFilter) -> Unit,
    onStepPayrollPeriod: (Int) -> Unit,
    onResetPayrollToCurrent: () -> Unit,
    onFillRecurringForPayroll: () -> Unit,
    onSaveEntry: (TimeEntry) -> Unit,
    onUpdateEntryDescription: (String, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimeEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<TimeEntry?>(null) }
    var quickNoteEntry by remember { mutableStateOf<TimeEntry?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Period Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PayPeriodFilter.entries) { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }

            // 2. Payroll Period Navigator (when viewing Payroll Period)
            if (uiState.selectedFilter == PayPeriodFilter.PAYROLL_PERIOD) {
                item {
                    PayrollPeriodBar(
                        window = uiState.activePayrollWindow,
                        payrollOffset = uiState.payrollOffset,
                        onPrevious = { onStepPayrollPeriod(-1) },
                        onNext = { onStepPayrollPeriod(1) },
                        onResetCurrent = onResetPayrollToCurrent
                    )
                }
            }

            // 3. Paycheck Summary Hero Card (Gross Pay & Net Take-Home formatted with zero wrapping!)
            item {
                val periodHeader = if (uiState.selectedFilter == PayPeriodFilter.PAYROLL_PERIOD) {
                    when {
                        uiState.payrollOffset == 0 -> "Current Payroll"
                        uiState.payrollOffset == -1 -> "Previous Payroll"
                        uiState.payrollOffset == 1 -> "Next Payroll"
                        uiState.payrollOffset < 0 -> "${-uiState.payrollOffset} Payrolls Ago"
                        else -> "+${uiState.payrollOffset} Payrolls Ahead"
                    }
                } else {
                    uiState.selectedFilter.label
                }

                PaySummaryHeroCard(
                    summary = uiState.periodSummary,
                    settings = uiState.paySettings,
                    periodLabel = periodHeader
                )
            }

            // 4. Daily Work Log Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Work Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${uiState.filteredEntries.size} ${if (uiState.filteredEntries.size == 1) "shift" else "shifts"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 5. Daily Entries List
            if (uiState.filteredEntries.isEmpty()) {
                item {
                    EmptyLogCard(
                        recurringEnabled = uiState.recurringShiftSettings.enabled,
                        onLogFirstDay = {
                            editingEntry = null
                            showEditor = true
                        },
                        onFillRecurring = onFillRecurringForPayroll
                    )
                }
            } else {
                items(uiState.filteredEntries, key = { it.id }) { entry ->
                    TimeEntryCard(
                        entry = entry,
                        settings = uiState.paySettings,
                        payrollSettings = uiState.payrollPeriodSettings,
                        onEdit = {
                            editingEntry = entry
                            showEditor = true
                        },
                        onQuickEditDescription = { quickNoteEntry = entry },
                        onDelete = { pendingDelete = entry }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingEntry = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = "Log day")
                Spacer(Modifier.width(6.dp))
                Text("Log Day", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }

    if (showEditor) {
        TimeEntryEditorDialog(
            initialEntry = editingEntry,
            settings = uiState.paySettings,
            payrollSettings = uiState.payrollPeriodSettings,
            recurringSettings = uiState.recurringShiftSettings,
            onDismiss = { showEditor = false },
            onConfirm = { saved ->
                onSaveEntry(saved)
                showEditor = false
            }
        )
    }

    quickNoteEntry?.let { entry ->
        QuickDescriptionDialog(
            entry = entry,
            onDismiss = { quickNoteEntry = null },
            onSave = { desc ->
                onUpdateEntryDescription(entry.id, desc)
                quickNoteEntry = null
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Time Entry?") },
            text = {
                val extra = if (uiState.recurringShiftSettings.enabled) {
                    "\n\nThis date will be marked as a day off so recurring shifts won't re-add it."
                } else ""
                Text(
                    "Remove ${Formatters.formatDateDisplay(target.dateIso)} " +
                        "(${Formatters.hours(target.straightHours)} straight, ${Formatters.hours(target.overtimeHours)} OT)?$extra"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteEntry(target.id)
                    pendingDelete = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PayrollPeriodBar(
    window: PayrollWindow,
    payrollOffset: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onResetCurrent: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous payroll")
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onResetCurrent),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = Formatters.formatPayrollRange(window),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (payrollOffset == 0) {
                        "Current Payroll (change dates in Settings)"
                    } else {
                        "Tap here to jump back to current payroll"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onNext) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next payroll")
            }
        }
    }
}

@Composable
private fun PaySummaryHeroCard(
    summary: PeriodPaySummary,
    settings: PaySettings,
    periodLabel: String
) {
    var showDeductionBreakdown by remember { mutableStateOf(true) }
    val darkTheme = isSystemInDarkTheme()
    val positiveColor = if (darkTheme) PositiveGreenDark else PositiveGreen
    val negativeColor = if (darkTheme) NegativeRedDark else NegativeRed

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Full-width Take-Home hero row so large dollar figures never wrap
            Text(
                text = "Estimated Take-Home ($periodLabel)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = Formatters.currency(summary.netPay),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))

            // Spacious 2-column Gross Pay & Total Deductions tiles (never collides with Net Pay!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = "Gross Pay",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = Formatters.currency(summary.grossPay),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = "Total Deductions",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "-${Formatters.currency(summary.totalDeductions)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = negativeColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Straight vs Overtime tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = "Straight (${Formatters.hours(summary.totalStraightHours)})",
                    value = Formatters.currency(summary.straightPay),
                    subtitle = "${Formatters.currency(settings.regularHourlyRate)}/hr",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Overtime (${Formatters.hours(summary.totalOvertimeHours)})",
                    value = Formatters.currency(summary.overtimePay),
                    subtitle = "${Formatters.currency(settings.effectiveOvertimeRate)}/hr" +
                        if (!settings.useCustomOvertimeRate) " (${Formatters.decimalInput(settings.overtimeMultiplier)}x)" else "",
                    accentColor = OvertimeAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDeductionBreakdown = !showDeductionBreakdown }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Deductions Breakdown",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showDeductionBreakdown) "Hide" else "Show",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = if (showDeductionBreakdown) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showDeductionBreakdown) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (summary.usedProgressiveBrackets && summary.grossPay > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "2026 Brackets (${settings.filingStatus.label}): " +
                                    "Fed ${Formatters.percent(summary.federalMarginalBracketPercent)} · " +
                                    "NY ${Formatters.percent(summary.stateMarginalBracketPercent)} " +
                                    "(Total tax: ${Formatters.percent(summary.effectiveTotalTaxRatePercent)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (summary.traditional401kAmount > 0.0 || settings.activeTraditional401kPercent > 0.0) {
                        BreakdownRow(
                            label = "Traditional 401(k) (${Formatters.percent(settings.activeTraditional401kPercent)} pre-tax)",
                            amount = "-${Formatters.currency(summary.traditional401kAmount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    summary.itemizedCustomDeductions.filter { it.isPreTax }.forEach { ded ->
                        BreakdownRow(
                            label = "${ded.name} (pre-tax)",
                            amount = "-${Formatters.currency(ded.amount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    BreakdownRow(
                        label = "Federal Income Tax",
                        amount = "-${Formatters.currency(summary.federalTaxAmount)}",
                        amountColor = negativeColor
                    )
                    if (summary.stateTaxAmount > 0.0 || summary.usedProgressiveBrackets) {
                        BreakdownRow(
                            label = "NY State Income Tax",
                            amount = "-${Formatters.currency(summary.stateTaxAmount)}",
                            amountColor = negativeColor
                        )
                    }
                    if (summary.localTaxAmount > 0.0) {
                        BreakdownRow(
                            label = if (summary.usedProgressiveBrackets) {
                                "Local (${settings.nyLocalTaxType.label})"
                            } else {
                                "Local Tax"
                            },
                            amount = "-${Formatters.currency(summary.localTaxAmount)}",
                            amountColor = negativeColor
                        )
                    }
                    val ficaTotal = summary.socialSecurityAmount + summary.medicareAmount
                    if (ficaTotal > 0.0) {
                        BreakdownRow(
                            label = "Social Security & Medicare",
                            amount = "-${Formatters.currency(ficaTotal)}",
                            amountColor = negativeColor
                        )
                    }
                    val nyStatTotal = summary.nyPflAmount + summary.nySdiAmount
                    if (nyStatTotal > 0.0) {
                        BreakdownRow(
                            label = "NY PFL & SDI",
                            amount = "-${Formatters.currency(nyStatTotal)}",
                            amountColor = negativeColor
                        )
                    }
                    if (summary.unionDuesAmount > 0.0) {
                        BreakdownRow(
                            label = "Union Dues",
                            amount = "-${Formatters.currency(summary.unionDuesAmount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    summary.itemizedCustomDeductions.filterNot { it.isPreTax }.forEach { ded ->
                        BreakdownRow(
                            label = ded.name,
                            amount = "-${Formatters.currency(ded.amount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (summary.roth401kAmount > 0.0 || settings.activeRoth401kPercent > 0.0) {
                        BreakdownRow(
                            label = "Roth 401(k) (${Formatters.percent(settings.activeRoth401kPercent)} post-tax)",
                            amount = "-${Formatters.currency(summary.roth401kAmount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (summary.traditionalTaxSavingsEstimate > 0.01) {
                        Text(
                            text = "Pre-tax Traditional 401(k) saves ~${Formatters.currency(summary.traditionalTaxSavingsEstimate)} in Federal & NY tax this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = positiveColor,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    amount: String,
    amountColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = amountColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeEntryCard(
    entry: TimeEntry,
    settings: PaySettings,
    payrollSettings: PayrollPeriodSettings,
    onEdit: () -> Unit,
    onQuickEditDescription: () -> Unit,
    onDelete: () -> Unit
) {
    val breakdown = remember(entry, settings) {
        PayCalculator.calculateEntryBreakdown(entry, settings)
    }
    val hasCustomRate = entry.customRegularRate != null || entry.customOvertimeRate != null
    val isPastCutoff = remember(entry, payrollSettings) {
        PayrollPeriodCalculator.isEntryPastCutoff(entry, payrollSettings)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = Formatters.formatDateDisplay(entry.dateIso),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.isAutoGenerated) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Straight ${Formatters.hours(entry.straightHours)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (entry.overtimeHours > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "OT ${Formatters.hours(entry.overtimeHours)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (entry.shiftEndTimeMinutes != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Ended ${Formatters.formatMinutesOfDay(entry.shiftEndTimeMinutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (isPastCutoff) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "After cutoff → Next payroll",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (hasCustomRate) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "Custom Rate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.currency(breakdown.grossPay),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "gross",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit entry",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete entry",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Dedicated Work Description footer at the bottom of every shift card (max 250 chars)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .clickable(onClick = onQuickEditDescription)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Notes,
                    contentDescription = "Shift description",
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp),
                    tint = if (entry.notes.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.width(8.dp))
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = "Add shift description / what you did today...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLogCard(
    recurringEnabled: Boolean,
    onLogFirstDay: () -> Unit,
    onFillRecurring: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.Schedule,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "No shifts logged in this period",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap Log Day to record your straight time and overtime hours.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onLogFirstDay) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Log Day")
                }
                if (recurringEnabled) {
                    OutlinedButton(onClick = onFillRecurring) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fill Week")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDescriptionDialog(
    entry: TimeEntry,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var description by remember(entry.id) {
        mutableStateOf(entry.notes.take(MAX_SHIFT_DESCRIPTION_LENGTH))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Shift Description")
                Text(
                    text = Formatters.formatDateDisplay(entry.dateIso),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            OutlinedTextField(
                value = description,
                onValueChange = { input -> description = input.take(MAX_SHIFT_DESCRIPTION_LENGTH) },
                label = { Text("What did you work on?") },
                placeholder = { Text("Write a quick summary of what you did this shift...") },
                minLines = 3,
                maxLines = 6,
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text("${description.length} / $MAX_SHIFT_DESCRIPTION_LENGTH")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(description) }) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TimeEntryEditorDialog(
    initialEntry: TimeEntry?,
    settings: PaySettings,
    payrollSettings: PayrollPeriodSettings,
    recurringSettings: RecurringShiftSettings,
    onDismiss: () -> Unit,
    onConfirm: (TimeEntry) -> Unit
) {
    var selectedDate by remember {
        mutableStateOf(
            initialEntry?.dateIso?.let { PayCalculator.parseDateOrNull(it) } ?: LocalDate.now()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val defaultStraight = if (recurringSettings.enabled && recurringSettings.straightHours > 0) {
        Formatters.decimalInput(recurringSettings.straightHours)
    } else {
        "7"
    }

    var straightText by remember {
        mutableStateOf(
            if (initialEntry != null) Formatters.decimalInput(initialEntry.straightHours) else defaultStraight
        )
    }
    var overtimeText by remember {
        mutableStateOf(
            if (initialEntry != null) Formatters.decimalInput(initialEntry.overtimeHours) else "0"
        )
    }
    var endTimeMinutes by remember {
        mutableStateOf(initialEntry?.shiftEndTimeMinutes ?: payrollSettings.cutoffMinutesOfDay)
    }
    var assignNextPayroll by remember {
        mutableStateOf(initialEntry?.assignToNextPayroll ?: false)
    }
    var overrideRates by remember {
        mutableStateOf(initialEntry?.customRegularRate != null || initialEntry?.customOvertimeRate != null)
    }
    var customRegRateText by remember {
        mutableStateOf(Formatters.decimalInput(initialEntry?.customRegularRate ?: settings.regularHourlyRate))
    }
    var customOtRateText by remember {
        mutableStateOf(Formatters.decimalInput(initialEntry?.customOvertimeRate ?: settings.effectiveOvertimeRate))
    }
    var notes by remember {
        mutableStateOf((initialEntry?.notes ?: "").take(MAX_SHIFT_DESCRIPTION_LENGTH))
    }

    val isCutoffDay = PayrollPeriodCalculator.isCutoffDay(selectedDate.toString(), payrollSettings)
    val endTimePastCutoff = endTimeMinutes > payrollSettings.cutoffMinutesOfDay
    val effectiveNextPayroll = assignNextPayroll || (isCutoffDay && endTimePastCutoff)

    val straightVal = straightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otVal = overtimeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveReg = if (overrideRates) customRegRateText.toDoubleOrNull() ?: settings.regularHourlyRate else settings.regularHourlyRate
    val effectiveOt = if (overrideRates) customOtRateText.toDoubleOrNull() ?: settings.effectiveOvertimeRate else settings.effectiveOvertimeRate
    val previewGross = straightVal * effectiveReg + otVal * effectiveOt

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialEntry == null) "Log Daily Shift" else "Edit Daily Shift") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        TextButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = Formatters.formatDateDisplay(selectedDate.toString()),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                        }
                    }
                }

                AnimatedVisibility(visible = isCutoffDay) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Payroll Cutoff Day (${Formatters.formatTimeOfDay(payrollSettings.cutoffHour, payrollSettings.cutoffMinute)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ended at: ${Formatters.formatMinutesOfDay(endTimeMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                TextButton(onClick = { showEndTimePicker = true }) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Change")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Past cutoff → Next payroll",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Switch(
                                    checked = effectiveNextPayroll,
                                    onCheckedChange = { checked ->
                                        assignNextPayroll = checked
                                        if (!checked && endTimeMinutes > payrollSettings.cutoffMinutesOfDay) {
                                            endTimeMinutes = payrollSettings.cutoffMinutesOfDay
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = straightText,
                    onValueChange = { straightText = it },
                    label = { Text("Straight Time Hours") },
                    suffix = { Text("hrs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("7", "8", "10", "12").forEach { preset ->
                        AssistChip(onClick = { straightText = preset }, label = { Text("${preset}h") })
                    }
                }

                OutlinedTextField(
                    value = overtimeText,
                    onValueChange = { overtimeText = it },
                    label = { Text("Overtime Hours") },
                    suffix = { Text("hrs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0", "1.5", "2", "4").forEach { preset ->
                        AssistChip(onClick = { overtimeText = preset }, label = { Text("${preset}h OT") })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom rates for this day", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Default: ${Formatters.currency(settings.regularHourlyRate)} / ${Formatters.currency(settings.effectiveOvertimeRate)} OT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = overrideRates, onCheckedChange = { overrideRates = it })
                }

                AnimatedVisibility(visible = overrideRates) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customRegRateText,
                            onValueChange = { customRegRateText = it },
                            label = { Text("Reg $/hr") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customOtRateText,
                            onValueChange = { customOtRateText = it },
                            label = { Text("OT $/hr") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { input -> notes = input.take(MAX_SHIFT_DESCRIPTION_LENGTH) },
                    label = { Text("Shift Description / Notes") },
                    placeholder = { Text("What did you work on today?") },
                    minLines = 2,
                    maxLines = 5,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text("${notes.length} / $MAX_SHIFT_DESCRIPTION_LENGTH")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Day Gross Pay",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = Formatters.currency(previewGross),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val saved = (initialEntry ?: TimeEntry(
                        dateIso = selectedDate.toString(),
                        straightHours = straightVal,
                        overtimeHours = otVal
                    )).copy(
                        dateIso = selectedDate.toString(),
                        straightHours = straightVal,
                        overtimeHours = otVal,
                        customRegularRate = if (overrideRates) customRegRateText.toDoubleOrNull() else null,
                        customOvertimeRate = if (overrideRates) customOtRateText.toDoubleOrNull() else null,
                        notes = notes.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH),
                        shiftEndTimeMinutes = if (isCutoffDay) endTimeMinutes else initialEntry?.shiftEndTimeMinutes,
                        assignToNextPayroll = if (isCutoffDay) assignNextPayroll else false,
                        isAutoGenerated = false
                    )
                    onConfirm(saved)
                }
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showEndTimePicker) {
        TimePickerDialogWrapper(
            initialHour = endTimeMinutes / 60,
            initialMinute = endTimeMinutes % 60,
            title = "Shift End Time",
            onDismiss = { showEndTimePicker = false },
            onConfirm = { h, m ->
                endTimeMinutes = h * 60 + m
                assignNextPayroll = endTimeMinutes > payrollSettings.cutoffMinutesOfDay
                showEndTimePicker = false
            }
        )
    }
}
