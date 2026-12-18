package com.shiftpay.timetracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PeriodPaySummary
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TimeEntry
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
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
    onSaveEntry: (TimeEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimeEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<TimeEntry?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PayPeriodFilter.entries) { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            item {
                PaySummaryHeroCard(
                    summary = uiState.periodSummary,
                    settings = uiState.paySettings,
                    periodLabel = uiState.selectedFilter.label
                )
            }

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
                        text = "${uiState.filteredEntries.size} ${if (uiState.filteredEntries.size == 1) "day" else "days"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.filteredEntries.isEmpty()) {
                item {
                    EmptyLogCard(
                        onLogFirstDay = {
                            editingEntry = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(uiState.filteredEntries, key = { it.id }) { entry ->
                    TimeEntryCard(
                        entry = entry,
                        settings = uiState.paySettings,
                        onEdit = {
                            editingEntry = entry
                            showEditor = true
                        },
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
                Text("Log Day", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showEditor) {
        TimeEntryEditorDialog(
            initialEntry = editingEntry,
            settings = uiState.paySettings,
            onDismiss = { showEditor = false },
            onConfirm = { saved ->
                onSaveEntry(saved)
                showEditor = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Time Entry?") },
            text = {
                Text(
                    "Remove ${Formatters.formatDateDisplay(target.dateIso)} " +
                        "(${Formatters.hours(target.straightHours)} straight, ${Formatters.hours(target.overtimeHours)} OT)?"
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Estimated Take-Home ($periodLabel)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.currency(summary.netPay),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Gross Pay",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = Formatters.currency(summary.grossPay),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Straight vs Overtime pills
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
                        if (!settings.useCustomOvertimeRate) " (${Formatters.decimalInput(settings.overtimeMultiplier)}x)" else " (Custom)",
                    accentColor = OvertimeAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Deductions Breakdown",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { showDeductionBreakdown = !showDeductionBreakdown }) {
                    Text(
                        text = "-${Formatters.currency(summary.totalDeductions)}",
                        color = negativeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (showDeductionBreakdown) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showDeductionBreakdown) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (summary.traditional401kAmount > 0.0 || settings.activeTraditional401kPercent > 0.0) {
                        BreakdownRow(
                            label = "Traditional 401(k) (${Formatters.percent(settings.activeTraditional401kPercent)} pre-tax)",
                            amount = "-${Formatters.currency(summary.traditional401kAmount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    BreakdownRow(
                        label = "Federal Tax",
                        amount = "-${Formatters.currency(summary.federalTaxAmount)}",
                        amountColor = negativeColor
                    )
                    BreakdownRow(
                        label = "Local Tax",
                        amount = "-${Formatters.currency(summary.localTaxAmount)}",
                        amountColor = negativeColor
                    )
                    if (summary.roth401kAmount > 0.0 || settings.activeRoth401kPercent > 0.0) {
                        BreakdownRow(
                            label = "Roth 401(k) (${Formatters.percent(settings.activeRoth401kPercent)} post-tax)",
                            amount = "-${Formatters.currency(summary.roth401kAmount)}",
                            amountColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (summary.traditionalTaxSavingsEstimate > 0.01) {
                        Text(
                            text = "Pre-tax Traditional 401(k) saves ~${Formatters.currency(summary.traditionalTaxSavingsEstimate)} in federal tax this period.",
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
    accentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    amount: String,
    amountColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = amountColor
        )
    }
}

@Composable
private fun TimeEntryCard(
    entry: TimeEntry,
    settings: PaySettings,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val breakdown = remember(entry, settings) {
        PayCalculator.calculateEntryBreakdown(entry, settings)
    }
    val hasCustomRate = entry.customRegularRate != null || entry.customOvertimeRate != null

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatDateDisplay(entry.dateIso),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (hasCustomRate) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Custom Rate",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "Straight ${Formatters.hours(entry.straightHours)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (entry.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.currency(breakdown.grossPay),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "gross",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }
}

@Composable
private fun EmptyLogCard(onLogFirstDay: () -> Unit) {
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
            TextButton(onClick = onLogFirstDay) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Log Your First Day")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeEntryEditorDialog(
    initialEntry: TimeEntry?,
    settings: PaySettings,
    onDismiss: () -> Unit,
    onConfirm: (TimeEntry) -> Unit
) {
    var selectedDate by remember {
        mutableStateOf(
            initialEntry?.dateIso?.let { PayCalculator.parseDateOrNull(it) } ?: LocalDate.now()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var straightText by remember {
        mutableStateOf(
            if (initialEntry != null) Formatters.decimalInput(initialEntry.straightHours) else "8"
        )
    }
    var overtimeText by remember {
        mutableStateOf(
            if (initialEntry != null) Formatters.decimalInput(initialEntry.overtimeHours) else "0"
        )
    }
    var overrideRates by remember {
        mutableStateOf(initialEntry?.customRegularRate != null || initialEntry?.customOvertimeRate != null)
    }
    var customRegRateText by remember {
        mutableStateOf(
            Formatters.decimalInput(initialEntry?.customRegularRate ?: settings.regularHourlyRate)
        )
    }
    var customOtRateText by remember {
        mutableStateOf(
            Formatters.decimalInput(initialEntry?.customOvertimeRate ?: settings.effectiveOvertimeRate)
        )
    }
    var notes by remember { mutableStateOf(initialEntry?.notes ?: "") }

    val straightVal = straightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otVal = overtimeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveReg = if (overrideRates) customRegRateText.toDoubleOrNull() ?: settings.regularHourlyRate else settings.regularHourlyRate
    val effectiveOt = if (overrideRates) customOtRateText.toDoubleOrNull() ?: settings.effectiveOvertimeRate else settings.effectiveOvertimeRate
    val previewGross = straightVal * effectiveReg + otVal * effectiveOt

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialEntry == null) "Log Daily Hours" else "Edit Daily Hours")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Date switcher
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
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = Formatters.formatDateDisplay(selectedDate.toString()),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                        }
                    }
                }

                // Straight hours + quick chips
                OutlinedTextField(
                    value = straightText,
                    onValueChange = { straightText = it },
                    label = { Text("Straight Time Hours") },
                    suffix = { Text("hrs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("8", "10", "12").forEach { preset ->
                        AssistChip(
                            onClick = { straightText = preset },
                            label = { Text("${preset}h") }
                        )
                    }
                }

                // Overtime hours + quick chips
                OutlinedTextField(
                    value = overtimeText,
                    onValueChange = { overtimeText = it },
                    label = { Text("Overtime Hours") },
                    suffix = { Text("hrs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0", "1.5", "2", "4").forEach { preset ->
                        AssistChip(
                            onClick = { overtimeText = preset },
                            label = { Text("${preset}h OT") }
                        )
                    }
                }

                // Optional per-day rate override
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom rates for this day",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Default: ${Formatters.currency(settings.regularHourlyRate)} reg / ${Formatters.currency(settings.effectiveOvertimeRate)} OT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = overrideRates,
                        onCheckedChange = { overrideRates = it }
                    )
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
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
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
                            color = MaterialTheme.colorScheme.onPrimaryContainer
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
                        notes = notes.trim()
                    )
                    onConfirm(saved)
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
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
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
