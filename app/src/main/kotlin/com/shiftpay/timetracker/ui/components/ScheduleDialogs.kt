package com.shiftpay.timetracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PayrollPeriodCalculator
import com.shiftpay.timetracker.model.MAX_SHIFT_DESCRIPTION_LENGTH
import com.shiftpay.timetracker.model.MAX_SHIFT_LOCATION_LENGTH
import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.ui.Formatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PayrollSettingsDialog(
    initial: PayrollPeriodSettings,
    onDismiss: () -> Unit,
    onSave: (PayrollPeriodSettings) -> Unit
) {
    var cycleType by remember { mutableStateOf(initial.cycleType) }
    var endDayOfWeek by remember { mutableIntStateOf(initial.endDayOfWeek) }
    var cutoffHour by remember { mutableIntStateOf(initial.cutoffHour) }
    var cutoffMinute by remember { mutableIntStateOf(initial.cutoffMinute) }
    var customStartDate by remember {
        mutableStateOf(
            initial.customStartDateIso?.let { PayCalculator.parseDateOrNull(it) } ?: LocalDate.now().minusDays(6)
        )
    }
    var customEndDate by remember {
        mutableStateOf(
            initial.customEndDateIso?.let { PayCalculator.parseDateOrNull(it) } ?: LocalDate.now()
        )
    }
    var biWeeklyAnchor by remember {
        mutableStateOf(
            initial.biWeeklyAnchorEndDateIso?.let { PayCalculator.parseDateOrNull(it) }
                ?: PayrollPeriodCalculator.resolveWindow(initial.copy(cycleType = PayrollCycleType.WEEKLY)).endDateTime.toLocalDate()
        )
    }

    var showCutoffTimePicker by remember { mutableStateOf(false) }
    var pickingDateTarget by remember { mutableStateOf<String?>(null) }

    val draft = PayrollPeriodSettings(
        cycleType = cycleType,
        endDayOfWeek = endDayOfWeek,
        cutoffHour = cutoffHour,
        cutoffMinute = cutoffMinute,
        biWeeklyAnchorEndDateIso = if (cycleType == PayrollCycleType.BI_WEEKLY) biWeeklyAnchor.toString() else null,
        customStartDateIso = if (cycleType == PayrollCycleType.CUSTOM_RANGE) customStartDate.toString() else null,
        customEndDateIso = if (cycleType == PayrollCycleType.CUSTOM_RANGE) customEndDate.toString() else null
    )
    val previewWindow = remember(draft) { PayrollPeriodCalculator.resolveWindow(draft) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payroll Start & End Schedule") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val cycles = listOf(
                    PayrollCycleType.WEEKLY to "Weekly",
                    PayrollCycleType.BI_WEEKLY to "Bi-Wk",
                    PayrollCycleType.CUSTOM_RANGE to "Custom"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    cycles.forEachIndexed { idx, (type, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, cycles.size),
                            selected = cycleType == type,
                            onClick = { cycleType = type },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                if (cycleType != PayrollCycleType.CUSTOM_RANGE) {
                    Text(
                        text = "Payroll Ends On (Cutoff Day)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { dayVal ->
                            FilterChip(
                                selected = endDayOfWeek == dayVal,
                                onClick = { endDayOfWeek = dayVal },
                                label = { Text(Formatters.dayOfWeekShort(dayVal)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cutoff Time",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Hours after this time roll into next payroll",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { showCutoffTimePicker = true }) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(Formatters.formatTimeOfDay(cutoffHour, cutoffMinute), maxLines = 1, softWrap = false)
                        }
                    }

                    if (cycleType == PayrollCycleType.BI_WEEKLY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Pay Period End Date", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { pickingDateTarget = "biweekly" }) {
                                Text(Formatters.formatDateDisplay(biWeeklyAnchor.toString(), short = true))
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Payroll Starts", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { pickingDateTarget = "start" }) {
                            Text(Formatters.formatDateDisplay(customStartDate.toString(), short = true))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Payroll Ends", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { pickingDateTarget = "end" }) {
                            Text(Formatters.formatDateDisplay(customEndDate.toString(), short = true))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("End Day Cutoff Time", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { showCutoffTimePicker = true }) {
                            Text(Formatters.formatTimeOfDay(cutoffHour, cutoffMinute), maxLines = 1, softWrap = false)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Active Payroll Window",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = Formatters.formatPayrollRange(previewWindow),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (cycleType != PayrollCycleType.CUSTOM_RANGE) {
                            Text(
                                text = "Ends every ${Formatters.dayOfWeekFull(endDayOfWeek)} at ${Formatters.formatTimeOfDay(cutoffHour, cutoffMinute)}. Anything after goes to the next payroll.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(draft) }) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showCutoffTimePicker) {
        TimePickerDialogWrapper(
            initialHour = cutoffHour,
            initialMinute = cutoffMinute,
            title = "Payroll Cutoff Time",
            onDismiss = { showCutoffTimePicker = false },
            onConfirm = { h, m ->
                cutoffHour = h
                cutoffMinute = m
                showCutoffTimePicker = false
            }
        )
    }

    pickingDateTarget?.let { target ->
        val initialDate = when (target) {
            "start" -> customStartDate
            "end" -> customEndDate
            else -> biWeeklyAnchor
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingDateTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        when (target) {
                            "start" -> customStartDate = picked
                            "end" -> customEndDate = picked
                            "biweekly" -> {
                                biWeeklyAnchor = picked
                                endDayOfWeek = picked.dayOfWeek.value
                            }
                        }
                    }
                    pickingDateTarget = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateTarget = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringShiftSettingsDialog(
    initial: RecurringShiftSettings,
    onDismiss: () -> Unit,
    onSave: (RecurringShiftSettings) -> Unit
) {
    var enabled by remember { mutableStateOf(initial.enabled) }
    var selectedDays by remember { mutableStateOf(initial.daysOfWeek) }
    var straightText by remember { mutableStateOf(Formatters.decimalInput(initial.straightHours)) }
    var overtimeText by remember { mutableStateOf(Formatters.decimalInput(initial.overtimeHours)) }
    var defaultStartMins by remember { mutableIntStateOf(initial.defaultStartTimeMinutes) }
    var defaultEndMins by remember { mutableIntStateOf(initial.defaultEndTimeMinutes) }
    var defaultLocation by remember { mutableStateOf(initial.defaultLocation.take(MAX_SHIFT_LOCATION_LENGTH)) }
    var defaultDesc by remember { mutableStateOf(initial.defaultDescription.take(MAX_SHIFT_DESCRIPTION_LENGTH)) }
    var pickingTimeTarget by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recurring Weekly Shifts") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-log my regular shifts",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Automatically adds your shift each scheduled workday",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                Text(
                    text = "Work Days",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..7).forEach { dayVal ->
                        val isSelected = dayVal in selectedDays
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedDays = if (isSelected) selectedDays - dayVal else selectedDays + dayVal
                            },
                            label = { Text(Formatters.dayOfWeekShort(dayVal)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = straightText,
                        onValueChange = { straightText = it },
                        label = { Text("Straight hrs") },
                        suffix = { Text("h") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = overtimeText,
                        onValueChange = { overtimeText = it },
                        label = { Text("Default OT") },
                        suffix = { Text("h") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("7", "8", "10").forEach { preset ->
                        AssistChip(
                            onClick = { straightText = preset },
                            label = { Text("${preset}h/day") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Default Shift Hours (Start – End)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingTimeTarget = "start" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Start ${Formatters.formatMinutesOfDay(defaultStartMins)}",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = { pickingTimeTarget = "end" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "End ${Formatters.formatMinutesOfDay(defaultEndMins)}",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = defaultLocation,
                    onValueChange = { defaultLocation = it.take(MAX_SHIFT_LOCATION_LENGTH) },
                    label = { Text("Default Work Location (optional)") },
                    placeholder = { Text("e.g., Main Shop, Tower B...") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = defaultDesc,
                    onValueChange = { defaultDesc = it.take(MAX_SHIFT_DESCRIPTION_LENGTH) },
                    label = { Text("Default Description (optional)") },
                    placeholder = { Text("Leave blank to fill in each day") },
                    minLines = 2,
                    maxLines = 4,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text("${defaultDesc.length} / $MAX_SHIFT_DESCRIPTION_LENGTH")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Tip: You can add extra shifts on any day (tap + Shift), edit overtime/location, or delete a day off — deleted days won't be re-added.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = initial.copy(
                        enabled = enabled,
                        daysOfWeek = selectedDays.ifEmpty { setOf(1, 2, 3, 4, 5) },
                        straightHours = straightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 7.0,
                        overtimeHours = overtimeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        defaultStartTimeMinutes = defaultStartMins,
                        defaultEndTimeMinutes = defaultEndMins,
                        defaultLocation = defaultLocation.trim().take(MAX_SHIFT_LOCATION_LENGTH),
                        defaultDescription = defaultDesc.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH),
                        startDateIso = initial.startDateIso ?: LocalDate.now().toString()
                    )
                    onSave(updated)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    pickingTimeTarget?.let { target ->
        val mins = if (target == "start") defaultStartMins else defaultEndMins
        TimePickerDialogWrapper(
            initialHour = mins / 60,
            initialMinute = mins % 60,
            title = if (target == "start") "Default Shift Start Time" else "Default Shift End Time",
            onDismiss = { pickingTimeTarget = null },
            onConfirm = { h, m ->
                if (target == "start") {
                    defaultStartMins = h * 60 + m
                } else {
                    defaultEndMins = h * 60 + m
                }
                pickingTimeTarget = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogWrapper(
    initialHour: Int,
    initialMinute: Int,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun formatDaysSummary(days: Set<Int>): String {
    val sorted = days.sorted()
    if (sorted == listOf(1, 2, 3, 4, 5)) return "Mon–Fri"
    if (sorted == listOf(1, 2, 3, 4, 5, 6)) return "Mon–Sat"
    if (sorted == listOf(1, 2, 3, 4, 5, 6, 7)) return "Daily"
    return sorted.joinToString(", ") { Formatters.dayOfWeekShort(it) }
}
