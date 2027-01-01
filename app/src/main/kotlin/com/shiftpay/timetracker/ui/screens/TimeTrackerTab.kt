package com.shiftpay.timetracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PayrollPeriodCalculator
import com.shiftpay.timetracker.domain.PayrollWindow
import com.shiftpay.timetracker.domain.PeriodPaySummary
import com.shiftpay.timetracker.domain.YearProjectionCalculator
import com.shiftpay.timetracker.domain.YearProjectionSummary
import com.shiftpay.timetracker.model.MAX_SHIFT_DESCRIPTION_LENGTH
import com.shiftpay.timetracker.model.MAX_SHIFT_LOCATION_LENGTH
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.TimeEntry
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import com.shiftpay.timetracker.ui.components.TimePickerDialogWrapper
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintDark
import com.shiftpay.timetracker.ui.theme.DeductionRoseTintLight
import com.shiftpay.timetracker.ui.theme.HeroCobaltEnd
import com.shiftpay.timetracker.ui.theme.HeroEmeraldStart
import com.shiftpay.timetracker.ui.theme.HeroTealMid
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
import com.shiftpay.timetracker.ui.theme.StraightBlueTintDark
import com.shiftpay.timetracker.ui.theme.StraightBlueTintLight
import com.shiftpay.timetracker.ui.theme.VioletTintDark
import com.shiftpay.timetracker.ui.theme.VioletTintLight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun TimeTrackerTab(
    uiState: ShiftPayUiState,
    onSelectFilter: (PayPeriodFilter) -> Unit,
    onSelectProjectionYear: (Int) -> Unit,
    onStepPayrollPeriod: (Int) -> Unit,
    onResetPayrollToCurrent: () -> Unit,
    onFillRecurringForPayroll: () -> Unit,
    onSaveEntry: (TimeEntry) -> Unit,
    onUpdateEntryQuickDetails: (String, String, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onOpenScanCheck: () -> Unit,
    onApplyFredGellerPreset: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimeEntry?>(null) }
    var presetDateForNewShift by remember { mutableStateOf<LocalDate?>(null) }
    var pendingDelete by remember { mutableStateOf<TimeEntry?>(null) }
    var quickDetailsEntry by remember { mutableStateOf<TimeEntry?>(null) }
    var selectedLocationFilter by remember { mutableStateOf<String?>(null) }

    val periodLocations = remember(uiState.filteredEntries) {
        val seen = mutableSetOf<String>()
        buildList {
            for (entry in uiState.filteredEntries) {
                val loc = entry.location.trim()
                if (loc.isNotEmpty() && seen.add(loc.lowercase())) {
                    add(loc)
                }
            }
        }
    }
    val activeLocationFilter = remember(selectedLocationFilter, periodLocations) {
        selectedLocationFilter?.takeIf { sel ->
            periodLocations.any { it.equals(sel, ignoreCase = true) }
        }
    }
    val displayedEntries = remember(uiState.filteredEntries, activeLocationFilter) {
        if (activeLocationFilter == null) {
            uiState.filteredEntries
        } else {
            uiState.filteredEntries.filter {
                it.location.trim().equals(activeLocationFilter, ignoreCase = true)
            }
        }
    }
    val groupedByDay = remember(displayedEntries) {
        displayedEntries.groupBy { it.dateIso }.entries.toList()
    }

    fun openAddShiftForDate(dateIso: String?) {
        editingEntry = null
        presetDateForNewShift = dateIso?.let { PayCalculator.parseDateOrNull(it) }
        showEditor = true
    }

    val darkTheme = isSystemInDarkTheme()
    val locationTint = if (darkTheme) SkyTintDark else SkyTintLight
    val locationAccent = if (darkTheme) LocationBlueDark else LocationBlue

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Period Filter Chips + Quick "Scan Check" Action
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(PayPeriodFilter.entries) { filter ->
                                val isSelected = uiState.selectedFilter == filter
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectFilter(filter) },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        selectedBorderColor = Color.Transparent
                                    )
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenScanCheck,
                            enabled = !uiState.isScanningCheck,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (uiState.isScanningCheck) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.DocumentScanner,
                                    contentDescription = "Scan Check",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Scan Check",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    uiState.scanError?.let { errMsg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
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
                    periodLabel = periodHeader,
                    onApplyFredGellerPreset = onApplyFredGellerPreset,
                    onOpenSettings = onOpenSettings
                )
            }

            // 3b. Interactive Monthly Income Bar Chart (updates live as shifts change!)
            item {
                MonthlyIncomeChartCard(
                    projection = uiState.yearProjection,
                    onSelectYear = onSelectProjectionYear
                )
            }

            // 4. Daily Work Log Header + Optional Location Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            fontWeight = FontWeight.Bold
                        )
                        val dayCount = groupedByDay.size
                        val shiftCount = displayedEntries.size
                        val countLabel = if (shiftCount > dayCount && dayCount > 0) {
                            "$shiftCount shifts · $dayCount ${if (dayCount == 1) "day" else "days"}"
                        } else {
                            "$shiftCount ${if (shiftCount == 1) "shift" else "shifts"}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (periodLocations.size >= 2) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                val allSelected = activeLocationFilter == null
                                FilterChip(
                                    selected = allSelected,
                                    onClick = { selectedLocationFilter = null },
                                    label = {
                                        Text(
                                            "All Locations",
                                            fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = locationTint,
                                        selectedLabelColor = locationAccent,
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                )
                            }
                            items(periodLocations) { loc ->
                                val isLocSelected = activeLocationFilter.equals(loc, ignoreCase = true)
                                FilterChip(
                                    selected = isLocSelected,
                                    onClick = {
                                        selectedLocationFilter = if (isLocSelected) null else loc
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = locationAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            loc,
                                            fontWeight = if (isLocSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = locationTint,
                                        selectedLabelColor = locationAccent,
                                        selectedLeadingIconColor = locationAccent,
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                )
                            }
                        }
                    }

                    if (activeLocationFilter != null) {
                        val locHours = displayedEntries.sumOf { it.straightHours + it.overtimeHours }
                        val locGross = displayedEntries.sumOf {
                            PayCalculator.calculateEntryBreakdown(it, uiState.paySettings).grossPay
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = locationTint,
                            border = BorderStroke(1.dp, locationAccent.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = locationAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "$activeLocationFilter · ${Formatters.hours(locHours)} · ${Formatters.currency(locGross)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = locationAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = { selectedLocationFilter = null },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("All", color = locationAccent, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Daily Entries List (grouped cleanly when a day has multiple shifts)
            if (displayedEntries.isEmpty()) {
                item {
                    EmptyLogCard(
                        recurringEnabled = uiState.recurringShiftSettings.enabled,
                        onLogFirstDay = { openAddShiftForDate(null) },
                        onFillRecurring = onFillRecurringForPayroll
                    )
                }
            } else {
                groupedByDay.forEach { (dateIso, dayShifts) ->
                    val isMultiShiftDay = dayShifts.size > 1
                    if (isMultiShiftDay) {
                        item(key = "day_header_$dateIso") {
                            MultiShiftDayHeader(
                                dateIso = dateIso,
                                shifts = dayShifts,
                                settings = uiState.paySettings,
                                onAddAnotherShift = { openAddShiftForDate(dateIso) }
                            )
                        }
                    }
                    items(
                        items = dayShifts.mapIndexed { index, entry -> index to entry },
                        key = { (_, entry) -> entry.id }
                    ) { (index, entry) ->
                        TimeEntryCard(
                            entry = entry,
                            settings = uiState.paySettings,
                            payrollSettings = uiState.payrollPeriodSettings,
                            shiftNumberInDay = if (isMultiShiftDay) index + 1 else null,
                            onAddAnotherShiftOnDay = if (!isMultiShiftDay) {
                                { openAddShiftForDate(entry.dateIso) }
                            } else {
                                null
                            },
                            onEdit = {
                                editingEntry = entry
                                presetDateForNewShift = null
                                showEditor = true
                            },
                            onQuickEditDetails = { quickDetailsEntry = entry },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { openAddShiftForDate(null) },
            shape = RoundedCornerShape(18.dp),
            containerColor = HeroEmeraldStart,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(HeroEmeraldStart, HeroTealMid, HeroCobaltEnd)
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add shift", tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Add Shift",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    if (showEditor) {
        TimeEntryEditorDialog(
            initialEntry = editingEntry,
            presetDate = presetDateForNewShift,
            allEntries = uiState.allEntries,
            recentLocations = uiState.recentLocations,
            settings = uiState.paySettings,
            payrollSettings = uiState.payrollPeriodSettings,
            recurringSettings = uiState.recurringShiftSettings,
            onDismiss = {
                showEditor = false
                presetDateForNewShift = null
            },
            onConfirm = { saved ->
                onSaveEntry(saved)
                showEditor = false
                presetDateForNewShift = null
            }
        )
    }

    quickDetailsEntry?.let { entry ->
        QuickShiftDetailsDialog(
            entry = entry,
            recentLocations = uiState.recentLocations,
            onDismiss = { quickDetailsEntry = null },
            onSave = { loc, desc ->
                onUpdateEntryQuickDetails(entry.id, loc, desc)
                quickDetailsEntry = null
            }
        )
    }

    pendingDelete?.let { target ->
        val isLastShiftOnDate = uiState.allEntries.count { it.dateIso == target.dateIso } <= 1
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Shift?") },
            text = {
                val timeStr = Formatters.formatShiftTimeRange(target.shiftStartTimeMinutes, target.shiftEndTimeMinutes)
                    ?.let { " ($it)" }.orEmpty()
                val locStr = if (target.location.isNotBlank()) " at ${target.location}" else ""
                val extra = if (uiState.recurringShiftSettings.enabled && isLastShiftOnDate) {
                    "\n\nThis date will be marked as a day off so recurring shifts won't re-add it."
                } else ""
                Text(
                    "Remove ${Formatters.formatDateDisplay(target.dateIso)}$timeStr$locStr " +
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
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
                Icon(
                    Icons.Default.ChevronLeft,
                    contentDescription = "Previous payroll",
                    tint = MaterialTheme.colorScheme.secondary
                )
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
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onNext) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "Next payroll",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun PaySummaryHeroCard(
    summary: PeriodPaySummary,
    settings: PaySettings,
    periodLabel: String,
    onApplyFredGellerPreset: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showDeductionBreakdown by remember { mutableStateOf(true) }
    val darkTheme = isSystemInDarkTheme()
    val positiveColor = if (darkTheme) PositiveGreenDark else PositiveGreen
    val negativeColor = if (darkTheme) NegativeRedDark else NegativeRed
    val overtimeAccent = if (darkTheme) OvertimeAmberDark else OvertimeAmber
    val overtimeTint = if (darkTheme) OvertimeTintDark else OvertimeTintLight
    val deductionTint = if (darkTheme) DeductionRoseTintDark else DeductionRoseTintLight
    val straightTint = if (darkTheme) StraightBlueTintDark else StraightBlueTintLight
    val rothColor = if (darkTheme) RothPurpleDark else RothPurple

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Vibrant full-width emerald-to-cobalt gradient hero band for Estimated Take-Home Pay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(HeroEmeraldStart, HeroTealMid, HeroCobaltEnd)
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
                        Text(
                            text = "Estimated Take-Home",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = Formatters.currency(summary.netPay),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                // Spacious 2-column Gross Pay (emerald) & Total Deductions (rose) tiles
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
                                fontWeight = FontWeight.SemiBold,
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
                        color = deductionTint,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "Total Deductions",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = negativeColor.copy(alpha = 0.88f),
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

                // Diagnostic warning banner when Total Deductions >= Gross Pay (Take-Home clamped to $0.00)
                if (summary.grossPay > 0.0 && summary.totalDeductions >= summary.grossPay) {
                    val topExcessItems = remember(summary) {
                        buildList {
                            if (summary.federalTaxAmount > 0.01) add("Federal Tax" to summary.federalTaxAmount)
                            if (summary.stateTaxAmount > 0.01) add("NY State Tax" to summary.stateTaxAmount)
                            if (summary.localTaxAmount > 0.01) add("Local Tax" to summary.localTaxAmount)
                            val fica = summary.socialSecurityAmount + summary.medicareAmount
                            if (fica > 0.01) add("Social Security & Medicare" to fica)
                            val nyStat = summary.nyPflAmount + summary.nySdiAmount
                            if (nyStat > 0.01) {
                                add((if (summary.nySdiAmount > 0.01) "NY PFL & SDI" else "NY PFL") to nyStat)
                            }
                            summary.itemizedCustomTaxes.forEach { tax ->
                                if (tax.amount > 0.01) add(tax.name to tax.amount)
                            }
                            if (summary.traditional401kAmount > 0.01) add("Traditional 401(k)" to summary.traditional401kAmount)
                            if (summary.roth401kAmount > 0.01) add("Roth 401(k)" to summary.roth401kAmount)
                            val baseUnion = (summary.unionDuesAmount - summary.unionCopeAmount).coerceAtLeast(0.0)
                            if (baseUnion > 0.01) add("Union Dues" to baseUnion)
                            if (summary.unionCopeAmount > 0.01) add("Union COPE" to summary.unionCopeAmount)
                            if (summary.fsaTransitAmount > 0.01) add("FSA Transit" to summary.fsaTransitAmount)
                            summary.itemizedCustomDeductions.forEach { ded ->
                                if (ded.amount > 0.01) add(ded.name to ded.amount)
                            }
                        }.sortedByDescending { it.second }.take(3)
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, negativeColor.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = negativeColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(top = 1.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Deductions (${Formatters.currency(summary.totalDeductions)}) exceed Gross Pay (${Formatters.currency(summary.grossPay)}), so Estimated Take-Home is \$0.00.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    if (topExcessItems.isNotEmpty()) {
                                        val topSummary = topExcessItems.joinToString(", ") { (label, amount) ->
                                            "$label (${Formatters.currency(amount)})"
                                        }
                                        Text(
                                            text = "Largest items: $topSummary",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onApplyFredGellerPreset,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Apply Local 3 Preset",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Open Settings",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Straight (crisp blue/emerald) vs Overtime (warm sunset amber/orange) tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = "Straight (${Formatters.hours(summary.totalStraightHours)})",
                        value = Formatters.currency(summary.straightPay),
                        subtitle = "${Formatters.currency(settings.regularHourlyRate)}/hr",
                        containerColor = straightTint,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Overtime (${Formatters.hours(summary.totalOvertimeHours)})",
                        value = Formatters.currency(summary.overtimePay),
                        subtitle = "${Formatters.currency(settings.effectiveOvertimeRate)}/hr" +
                            if (!settings.useCustomOvertimeRate) " (${Formatters.decimalInput(settings.overtimeMultiplier)}x)" else "",
                        containerColor = overtimeTint,
                        accentColor = overtimeAccent,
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
                            fontWeight = FontWeight.SemiBold,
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
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "2026 Brackets (${settings.filingStatus.label}): " +
                                        "Fed ${Formatters.percent(summary.federalMarginalBracketPercent)} · " +
                                        "NY ${Formatters.percent(summary.stateMarginalBracketPercent)} " +
                                        "(Total tax: ${Formatters.percent(summary.effectiveTotalTaxRatePercent)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (summary.traditional401kAmount > 0.0 || settings.activeTraditional401kPercent > 0.0) {
                            BreakdownRow(
                                label = "Traditional 401(k) (${Formatters.percent(settings.activeTraditional401kPercent)} pre-tax)",
                                amount = "-${Formatters.currency(summary.traditional401kAmount)}",
                                amountColor = positiveColor
                            )
                        }
                        if (summary.fsaTransitAmount > 0.0) {
                            BreakdownRow(
                                label = "FSA Transit (pre-tax)",
                                amount = "-${Formatters.currency(summary.fsaTransitAmount)}",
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
                            val nyStatLabel = if (summary.nySdiAmount > 0.0) "NY PFL & SDI" else "NY PFL"
                            BreakdownRow(
                                label = nyStatLabel,
                                amount = "-${Formatters.currency(nyStatTotal)}",
                                amountColor = negativeColor
                            )
                        }
                        summary.itemizedCustomTaxes.forEach { customTax ->
                            BreakdownRow(
                                label = customTax.name,
                                amount = "-${Formatters.currency(customTax.amount)}",
                                amountColor = negativeColor
                            )
                        }
                        val baseUnionDues = (summary.unionDuesAmount - summary.unionCopeAmount).coerceAtLeast(0.0)
                        if (baseUnionDues > 0.0) {
                            BreakdownRow(
                                label = "Union Dues",
                                amount = "-${Formatters.currency(baseUnionDues)}",
                                amountColor = overtimeAccent
                            )
                        }
                        if (summary.unionCopeAmount > 0.0) {
                            BreakdownRow(
                                label = "Union COPE (${Formatters.currency(settings.unionCopePerHour)}/hr)",
                                amount = "-${Formatters.currency(summary.unionCopeAmount)}",
                                amountColor = overtimeAccent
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
                                amountColor = rothColor
                            )
                        }
                        if (summary.traditionalTaxSavingsEstimate > 0.01) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            ) {
                                Text(
                                    text = "Pre-tax Traditional 401(k) saves ~${Formatters.currency(summary.traditionalTaxSavingsEstimate)} in Federal & NY tax this period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class MonthlyChartMode(val label: String) {
    GROSS_VS_NET("Gross vs Net"),
    STRAIGHT_VS_OT("Straight vs OT")
}

@Composable
private fun MonthlyIncomeChartCard(
    projection: YearProjectionSummary,
    onSelectYear: (Int) -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val emeraldColor = if (darkTheme) PositiveGreenDark else PositiveGreen
    val cobaltColor = if (darkTheme) LocationBlueDark else HeroCobaltEnd
    val amberColor = if (darkTheme) OvertimeAmberDark else OvertimeAmber
    val inspectTint = if (darkTheme) StraightBlueTintDark else StraightBlueTintLight
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val emptyTickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    var chartMode by remember { mutableStateOf(MonthlyChartMode.GROSS_VS_NET) }
    val defaultMonthIdx = remember(projection.monthlyPoints, projection.year) {
        val lastLogged = projection.monthlyPoints.indexOfLast { it.hasLoggedShifts }
        if (lastLogged in 0..11) lastLogged else (LocalDate.now().monthValue - 1).coerceIn(0, 11)
    }
    var selectedMonthIdx by remember { mutableIntStateOf(defaultMonthIdx) }
    LaunchedEffect(projection.year, defaultMonthIdx) {
        selectedMonthIdx = defaultMonthIdx
    }

    val months = projection.monthlyPoints
    val selectedMonth = months.getOrNull(selectedMonthIdx)
    val maxBarValue = remember(months, chartMode) {
        val rawMax = when (chartMode) {
            MonthlyChartMode.GROSS_VS_NET -> months.maxOfOrNull { maxOf(it.grossPay, it.netPay) } ?: 0.0
            MonthlyChartMode.STRAIGHT_VS_OT -> months.maxOfOrNull { maxOf(it.straightPay, it.overtimePay) } ?: 0.0
        }
        maxOf(rawMax * 1.12, 100.0)
    }

    val primaryBarColor = if (chartMode == MonthlyChartMode.GROSS_VS_NET) emeraldColor else cobaltColor
    val secondaryBarColor = if (chartMode == MonthlyChartMode.GROSS_VS_NET) cobaltColor else amberColor
    val primaryLegendLabel = if (chartMode == MonthlyChartMode.GROSS_VS_NET) "Gross" else "Straight"
    val secondaryLegendLabel = if (chartMode == MonthlyChartMode.GROSS_VS_NET) "Net" else "Overtime"

    val availableYears = projection.availableYears
    val currentYearIdx = availableYears.indexOf(projection.year)
    val canGoPrevYear = currentYearIdx > 0
    val canGoNextYear = currentYearIdx >= 0 && currentYearIdx < availableYears.lastIndex

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Card Header: Title + YTD badge + Year Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monthly Income",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (projection.hasData) {
                            "YTD Gross ${Formatters.wholeCurrency(projection.ytdGross)} · Net ${Formatters.wholeCurrency(projection.ytdNet)}"
                        } else {
                            "Log shifts to see monthly bars update live"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = if (availableYears.size > 1) 2.dp else 10.dp, vertical = 2.dp)
                    ) {
                        if (availableYears.size > 1) {
                            IconButton(
                                onClick = { if (canGoPrevYear) onSelectYear(availableYears[currentYearIdx - 1]) },
                                enabled = canGoPrevYear,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Previous year",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (canGoPrevYear) 1f else 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = projection.year.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        if (availableYears.size > 1) {
                            IconButton(
                                onClick = { if (canGoNextYear) onSelectYear(availableYears[currentYearIdx + 1]) },
                                enabled = canGoNextYear,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Next year",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (canGoNextYear) 1f else 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Mode Toggle Chips + Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonthlyChartMode.entries.forEach { mode ->
                        val isSelected = chartMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { chartMode = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (mode == MonthlyChartMode.GROSS_VS_NET) emeraldColor else cobaltColor,
                                selectedLabelColor = Color.White,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color.Transparent,
                                selectedBorderColor = Color.Transparent
                            )
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(primaryBarColor)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = primaryLegendLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(secondaryBarColor)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = secondaryLegendLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 12-Month Canvas Bar Chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(44.dp)
                        .height(136.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Formatters.compactCurrency(maxBarValue),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = Formatters.compactCurrency(maxBarValue * 0.5),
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
                            .height(136.dp)
                            .pointerInput(months) {
                                detectTapGestures { offset ->
                                    if (size.width > 0) {
                                        val tappedIdx = ((offset.x / size.width) * 12f).toInt().coerceIn(0, 11)
                                        selectedMonthIdx = tappedIdx
                                    }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 6.dp.toPx()
                        val bottomPad = 4.dp.toPx()
                        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
                        val baseY = topPad + usableH

                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = topPad + usableH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val slotW = w / 12f
                        val innerGap = 1.5.dp.toPx()
                        val barW = ((slotW * 0.72f) - innerGap) / 2f
                        val cornerR = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                        months.forEachIndexed { idx, month ->
                            val slotLeft = idx * slotW
                            val isSelected = idx == selectedMonthIdx

                            if (isSelected) {
                                drawRoundRect(
                                    color = primaryBarColor.copy(alpha = 0.12f),
                                    topLeft = Offset(slotLeft + 1.dp.toPx(), topPad),
                                    size = Size((slotW - 2.dp.toPx()).coerceAtLeast(1f), usableH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }

                            val v1 = if (chartMode == MonthlyChartMode.GROSS_VS_NET) month.grossPay else month.straightPay
                            val v2 = if (chartMode == MonthlyChartMode.GROSS_VS_NET) month.netPay else month.overtimePay
                            val alpha = if (isSelected) 1f else 0.76f
                            val pairStartX = slotLeft + (slotW - (barW * 2f + innerGap)) / 2f

                            if (v1 > 0.01) {
                                val h1 = ((v1 / maxBarValue).toFloat().coerceIn(0f, 1f) * usableH).coerceAtLeast(3.dp.toPx())
                                drawRoundRect(
                                    color = primaryBarColor.copy(alpha = alpha),
                                    topLeft = Offset(pairStartX, baseY - h1),
                                    size = Size(barW.coerceAtLeast(2f), h1),
                                    cornerRadius = cornerR
                                )
                            }
                            if (v2 > 0.01) {
                                val h2 = ((v2 / maxBarValue).toFloat().coerceIn(0f, 1f) * usableH).coerceAtLeast(3.dp.toPx())
                                drawRoundRect(
                                    color = secondaryBarColor.copy(alpha = alpha),
                                    topLeft = Offset(pairStartX + barW + innerGap, baseY - h2),
                                    size = Size(barW.coerceAtLeast(2f), h2),
                                    cornerRadius = cornerR
                                )
                            }
                            if (v1 <= 0.01 && v2 <= 0.01) {
                                drawCircle(
                                    color = if (isSelected) primaryBarColor else emptyTickColor,
                                    radius = 2.dp.toPx(),
                                    center = Offset(slotLeft + slotW / 2f, baseY - 2.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Interactive J F M A M J J A S O N D Month Selector Row
                    Row(modifier = Modifier.fillMaxWidth()) {
                        YearProjectionCalculator.MONTH_INITIALS.forEachIndexed { idx, initial ->
                            val isSelected = idx == selectedMonthIdx
                            val hasShifts = months.getOrNull(idx)?.hasLoggedShifts == true
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) primaryBarColor.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { selectedMonthIdx = idx }
                                    .padding(vertical = 3.dp)
                            ) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = when {
                                        isSelected -> FontWeight.ExtraBold
                                        hasShifts -> FontWeight.Bold
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isSelected -> primaryBarColor
                                        hasShifts -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Selected Month Inspector Strip
            if (selectedMonth != null) {
                Spacer(Modifier.height(10.dp))
                val totalMonthHours = selectedMonth.straightHours + selectedMonth.overtimeHours
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = inspectTint,
                    border = BorderStroke(1.dp, primaryBarColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedMonth.monthLabel} ${selectedMonth.year}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = if (selectedMonth.hasLoggedShifts) {
                                    val shiftWord = if (selectedMonth.shiftCount == 1) "shift" else "shifts"
                                    "${selectedMonth.shiftCount} $shiftWord · ${Formatters.hours(totalMonthHours)}"
                                } else {
                                    "No shifts logged"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gross",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = Formatters.currency(selectedMonth.grossPay),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emeraldColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Est. Net",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = Formatters.currency(selectedMonth.netPay),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = cobaltColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "OT Pay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = Formatters.currency(selectedMonth.overtimePay),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = amberColor,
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
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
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

@Composable
private fun MultiShiftDayHeader(
    dateIso: String,
    shifts: List<TimeEntry>,
    settings: PaySettings,
    onAddAnotherShift: () -> Unit
) {
    val totalStraight = shifts.sumOf { it.straightHours.coerceAtLeast(0.0) }
    val totalOt = shifts.sumOf { it.overtimeHours.coerceAtLeast(0.0) }
    val totalHours = totalStraight + totalOt
    val totalGross = shifts.sumOf { PayCalculator.calculateEntryBreakdown(it, settings).grossPay }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.secondary)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Formatters.formatDateDisplay(dateIso),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${shifts.size} shifts · ${Formatters.hours(totalHours)} total · ${Formatters.currency(totalGross)} gross",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.clickable(onClick = onAddAnotherShift)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "Shift",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeEntryCard(
    entry: TimeEntry,
    settings: PaySettings,
    payrollSettings: PayrollPeriodSettings,
    shiftNumberInDay: Int? = null,
    onAddAnotherShiftOnDay: (() -> Unit)? = null,
    onEdit: () -> Unit,
    onQuickEditDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val locationAccent = if (darkTheme) LocationBlueDark else LocationBlue
    val locationTint = if (darkTheme) SkyTintDark else SkyTintLight
    val autoTint = if (darkTheme) VioletTintDark else VioletTintLight
    val autoAccent = if (darkTheme) RothPurpleDark else RothPurple

    val breakdown = remember(entry, settings) {
        PayCalculator.calculateEntryBreakdown(entry, settings)
    }
    val hasCustomRate = entry.customRegularRate != null || entry.customOvertimeRate != null
    val isPastCutoff = remember(entry, payrollSettings) {
        PayrollPeriodCalculator.isEntryPastCutoff(entry, payrollSettings)
    }
    val timeRangeLabel = remember(entry.shiftStartTimeMinutes, entry.shiftEndTimeMinutes) {
        Formatters.formatShiftTimeRange(entry.shiftStartTimeMinutes, entry.shiftEndTimeMinutes)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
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
                        if (shiftNumberInDay != null) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = "Shift #$shiftNumberInDay",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (timeRangeLabel != null) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = timeRangeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = Formatters.formatDateDisplay(entry.dateIso),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (entry.isAutoGenerated) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = autoTint
                            ) {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = autoAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (entry.location.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = locationTint,
                            modifier = Modifier.clickable(onClick = onQuickEditDetails)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = "Work location",
                                    modifier = Modifier.size(14.dp),
                                    tint = locationAccent
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = entry.location,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = locationAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(7.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (entry.straightHours > 0.0 || entry.overtimeHours == 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Straight ${Formatters.hours(entry.straightHours)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (entry.overtimeHours > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "OT ${Formatters.hours(entry.overtimeHours)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (shiftNumberInDay == null && timeRangeLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = timeRangeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                    fontWeight = FontWeight.Medium,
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
                                color = autoTint
                            ) {
                                Text(
                                    text = "Custom Rate",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = autoAccent,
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
                        fontWeight = FontWeight.ExtraBold,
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
                                contentDescription = "Edit shift",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete shift",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Dedicated Work Description + quick "+ Shift" footer at the bottom of every shift card
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f))
                    .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onQuickEditDetails)
                        .padding(vertical = 4.dp),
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
                            text = if (entry.location.isBlank()) {
                                "Tap to add location or shift notes..."
                            } else {
                                "Add shift description / what you did..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (onAddAnotherShiftOnDay != null) {
                    TextButton(
                        onClick = onAddAnotherShiftOnDay,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "Shift",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
                text = "Tap Add Shift to record straight time, overtime, location, and shift hours.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onLogFirstDay) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Shift")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickShiftDetailsDialog(
    entry: TimeEntry,
    recentLocations: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var location by remember(entry.id) {
        mutableStateOf(entry.location.take(MAX_SHIFT_LOCATION_LENGTH))
    }
    var description by remember(entry.id) {
        mutableStateOf(entry.notes.take(MAX_SHIFT_DESCRIPTION_LENGTH))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Location & Shift Notes")
                val timePart = Formatters.formatShiftTimeRange(entry.shiftStartTimeMinutes, entry.shiftEndTimeMinutes)
                    ?.let { " · $it" }.orEmpty()
                Text(
                    text = "${Formatters.formatDateDisplay(entry.dateIso)}$timePart",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { input -> location = input.take(MAX_SHIFT_LOCATION_LENGTH) },
                    label = { Text("Work Location") },
                    placeholder = { Text("Job site, building, or address...") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (location.isNotEmpty()) {
                            IconButton(onClick = { location = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear location", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (recentLocations.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        recentLocations.take(6).forEach { recent ->
                            AssistChip(
                                onClick = { location = recent },
                                label = { Text(recent, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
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
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(location, description) }) {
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
    presetDate: LocalDate?,
    allEntries: List<TimeEntry>,
    recentLocations: List<String>,
    settings: PaySettings,
    payrollSettings: PayrollPeriodSettings,
    recurringSettings: RecurringShiftSettings,
    onDismiss: () -> Unit,
    onConfirm: (TimeEntry) -> Unit
) {
    val startDate = remember(initialEntry, presetDate) {
        initialEntry?.dateIso?.let { PayCalculator.parseDateOrNull(it) }
            ?: presetDate
            ?: LocalDate.now()
    }
    val existingOnInitialDate = remember(startDate, allEntries, initialEntry) {
        allEntries.filter { it.dateIso == startDate.toString() && it.id != initialEntry?.id }
    }
    val startingAsExtraShift = initialEntry == null && existingOnInitialDate.isNotEmpty()

    var selectedDate by remember { mutableStateOf(startDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pickingTimeTarget by remember { mutableStateOf<String?>(null) }

    val defaultStraight = if (startingAsExtraShift) {
        "0"
    } else if (recurringSettings.enabled && recurringSettings.straightHours > 0) {
        Formatters.decimalInput(recurringSettings.straightHours)
    } else {
        "7"
    }

    val suggestedStartMins: Int? = remember(initialEntry, startingAsExtraShift, existingOnInitialDate, recurringSettings) {
        when {
            initialEntry != null -> initialEntry.shiftStartTimeMinutes
            startingAsExtraShift -> {
                val lastEnd = existingOnInitialDate.mapNotNull { it.shiftEndTimeMinutes }.maxOrNull()
                when {
                    lastEnd == null || lastEnd <= 15 * 60 -> 17 * 60 // 5:00 PM evening shift default
                    else -> (lastEnd + 60) % (24 * 60)
                }
            }
            else -> recurringSettings.defaultStartTimeMinutes
        }
    }
    val suggestedEndMins: Int? = remember(initialEntry, startingAsExtraShift, recurringSettings) {
        when {
            initialEntry != null -> initialEntry.shiftEndTimeMinutes
            startingAsExtraShift -> null // User taps End Time to compute exact hours
            else -> recurringSettings.defaultEndTimeMinutes
        }
    }

    var startTimeMinutes by remember { mutableStateOf(suggestedStartMins) }
    var endTimeMinutes by remember { mutableStateOf(suggestedEndMins) }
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
    var location by remember {
        mutableStateOf(
            (initialEntry?.location ?: if (startingAsExtraShift) "" else recurringSettings.defaultLocation)
                .take(MAX_SHIFT_LOCATION_LENGTH)
        )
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

    val existingCountOnSelectedDate = remember(selectedDate, allEntries, initialEntry) {
        allEntries.count { it.dateIso == selectedDate.toString() && it.id != initialEntry?.id }
    }
    val isCutoffDay = PayrollPeriodCalculator.isCutoffDay(selectedDate.toString(), payrollSettings)
    val crossesMidnight = PayrollPeriodCalculator.crossesMidnight(startTimeMinutes, endTimeMinutes)
    val endTimePastCutoff = (endTimeMinutes != null && endTimeMinutes!! > payrollSettings.cutoffMinutesOfDay) || crossesMidnight
    val effectiveNextPayroll = assignNextPayroll || (isCutoffDay && endTimePastCutoff)

    val computedDurationHours = remember(startTimeMinutes, endTimeMinutes) {
        val s = startTimeMinutes
        val e = endTimeMinutes
        if (s != null && e != null) PayrollPeriodCalculator.shiftDurationHours(s, e) else null
    }

    val straightVal = straightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otVal = overtimeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveReg = if (overrideRates) customRegRateText.toDoubleOrNull() ?: settings.regularHourlyRate else settings.regularHourlyRate
    val effectiveOt = if (overrideRates) customOtRateText.toDoubleOrNull() ?: settings.effectiveOvertimeRate else settings.effectiveOvertimeRate
    val previewGross = straightVal * effectiveReg + otVal * effectiveOt

    val dialogTitle = when {
        initialEntry != null -> "Edit Shift"
        existingCountOnSelectedDate > 0 -> "Add Shift #${existingCountOnSelectedDate + 1}"
        else -> "Add Shift"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Date selector bar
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

                if (initialEntry == null && existingCountOnSelectedDate > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$existingCountOnSelectedDate shift${if (existingCountOnSelectedDate == 1) "" else "s"} already logged on this day — adding Shift #${existingCountOnSelectedDate + 1}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Shift Start & End Time card (always accessible — supports multi-shift & overnight!)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Shift Time (Optional)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (startTimeMinutes != null || endTimeMinutes != null) {
                                TextButton(
                                    onClick = {
                                        startTimeMinutes = null
                                        endTimeMinutes = null
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pickingTimeTarget = "start" },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = startTimeMinutes?.let { "In ${Formatters.formatMinutesOfDay(it)}" } ?: "Set Start",
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            OutlinedButton(
                                onClick = { pickingTimeTarget = "end" },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = endTimeMinutes?.let { "Out ${Formatters.formatMinutesOfDay(it)}" } ?: "Set End",
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        if (computedDurationHours != null && computedDurationHours > 0.0) {
                            val durLabel = Formatters.hours(computedDurationHours) +
                                if (crossesMidnight) " (overnight)" else ""
                            Text(
                                text = "Calculated duration: $durLabel — tap to fill hours:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AssistChip(
                                    onClick = {
                                        straightText = Formatters.decimalInput(computedDurationHours)
                                        overtimeText = "0"
                                    },
                                    label = { Text("Fill ${Formatters.hours(computedDurationHours)} Straight", maxLines = 1, softWrap = false) }
                                )
                                AssistChip(
                                    onClick = {
                                        straightText = "0"
                                        overtimeText = Formatters.decimalInput(computedDurationHours)
                                    },
                                    label = { Text("Fill ${Formatters.hours(computedDurationHours)} OT", maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }

                // Payroll cutoff day notice
                AnimatedVisibility(visible = isCutoffDay) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    text = if (crossesMidnight) {
                                        "Overnight past cutoff → Next payroll"
                                    } else {
                                        "Past cutoff → Next payroll"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = effectiveNextPayroll,
                                    onCheckedChange = { checked ->
                                        assignNextPayroll = checked
                                        if (!checked && endTimePastCutoff) {
                                            endTimeMinutes = payrollSettings.cutoffMinutesOfDay
                                            if (startTimeMinutes != null && startTimeMinutes!! > payrollSettings.cutoffMinutesOfDay) {
                                                startTimeMinutes = null
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Work Location field + recent location quick-picks
                OutlinedTextField(
                    value = location,
                    onValueChange = { input -> location = input.take(MAX_SHIFT_LOCATION_LENGTH) },
                    label = { Text("Work Location (optional)") },
                    placeholder = { Text("Job site, address, or building...") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (location.isNotEmpty()) {
                            IconButton(onClick = { location = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear location", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (recentLocations.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        recentLocations.take(6).forEach { recent ->
                            AssistChip(
                                onClick = { location = recent },
                                label = { Text(recent, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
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
                    listOf("0", "7", "8", "10").forEach { preset ->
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
                    listOf("0", "2", "4", "6", "8").forEach { preset ->
                        AssistChip(onClick = { overtimeText = preset }, label = { Text("${preset}h OT") })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom rates for this shift", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
                    placeholder = { Text("What did you work on this shift?") },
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
                            text = "Shift Gross Pay",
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
                        location = location.trim().take(MAX_SHIFT_LOCATION_LENGTH),
                        shiftStartTimeMinutes = startTimeMinutes,
                        shiftEndTimeMinutes = endTimeMinutes,
                        assignToNextPayroll = if (isCutoffDay) effectiveNextPayroll else false,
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

    pickingTimeTarget?.let { target ->
        val defaultMins = if (target == "start") {
            startTimeMinutes ?: (if (existingCountOnSelectedDate > 0) 17 * 60 else 7 * 60)
        } else {
            endTimeMinutes ?: (startTimeMinutes?.let { (it + 7 * 60) % (24 * 60) } ?: 14 * 60)
        }
        TimePickerDialogWrapper(
            initialHour = defaultMins / 60,
            initialMinute = defaultMins % 60,
            title = if (target == "start") "Shift Start Time" else "Shift End Time",
            onDismiss = { pickingTimeTarget = null },
            onConfirm = { h, m ->
                val picked = h * 60 + m
                if (target == "start") {
                    startTimeMinutes = picked
                } else {
                    endTimeMinutes = picked
                    if (isCutoffDay) {
                        val overnight = PayrollPeriodCalculator.crossesMidnight(startTimeMinutes, picked)
                        assignNextPayroll = overnight || picked > payrollSettings.cutoffMinutesOfDay
                    }
                }
                pickingTimeTarget = null
            }
        )
    }
}
