package com.shiftpay.timetracker.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftpay.timetracker.data.BackupService
import com.shiftpay.timetracker.data.ShiftPayStorage
import com.shiftpay.timetracker.domain.CsvBackupCodec
import com.shiftpay.timetracker.domain.DetectedCustomTax
import com.shiftpay.timetracker.domain.DetectedOtherDeduction
import com.shiftpay.timetracker.domain.ParsedPaystubResult
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PayrollPeriodCalculator
import com.shiftpay.timetracker.domain.PayrollWindow
import com.shiftpay.timetracker.domain.PaystubParser
import com.shiftpay.timetracker.domain.PeriodPaySummary
import com.shiftpay.timetracker.domain.RecurringShiftGenerator
import com.shiftpay.timetracker.domain.RetirementCalculator
import com.shiftpay.timetracker.domain.RetirementComparisonResult
import com.shiftpay.timetracker.domain.YearProjectionCalculator
import com.shiftpay.timetracker.domain.YearProjectionSummary
import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.BackupSettings
import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.CustomTax
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.MAX_SHIFT_DESCRIPTION_LENGTH
import com.shiftpay.timetracker.model.MAX_SHIFT_LOCATION_LENGTH
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.ReminderSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import com.shiftpay.timetracker.notifications.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class ShiftPayUiState(
    val isLoading: Boolean = true,
    val selectedFilter: PayPeriodFilter = PayPeriodFilter.PAYROLL_PERIOD,
    val payrollOffset: Int = 0,
    val activePayrollWindow: PayrollWindow = PayrollPeriodCalculator.resolveWindow(PayrollPeriodSettings()),
    val allEntries: List<TimeEntry> = emptyList(),
    val filteredEntries: List<TimeEntry> = emptyList(),
    val recentLocations: List<String> = emptyList(),
    val paySettings: PaySettings = PaySettings(),
    val payrollPeriodSettings: PayrollPeriodSettings = PayrollPeriodSettings(),
    val recurringShiftSettings: RecurringShiftSettings = RecurringShiftSettings(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val periodSummary: PeriodPaySummary = PayCalculator.calculatePeriodSummary(emptyList(), PaySettings()),
    val calculatorSettings: Calculator401kSettings = Calculator401kSettings(),
    val backupSettings: BackupSettings = BackupSettings(),
    val retirementComparison: RetirementComparisonResult = RetirementCalculator.compareScenarios(
        PaySettings(),
        Calculator401kSettings()
    ),
    val selectedProjectionYear: Int = LocalDate.now().year,
    val yearProjection: YearProjectionSummary = YearProjectionCalculator.calculate(
        entries = emptyList(),
        paySettings = PaySettings(),
        payrollSettings = PayrollPeriodSettings(),
        calcSettings = Calculator401kSettings()
    ),
    val isScanningCheck: Boolean = false,
    val isBackingUp: Boolean = false,
    val scannedPaystub: ParsedPaystubResult? = null,
    val scanError: String? = null,
    val statusMessage: String? = null
)

class ShiftPayViewModel(
    private val storage: ShiftPayStorage,
    private val backupService: BackupService,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private var hasExplicitProjectionYear: Boolean = false
    private val _uiState = MutableStateFlow(ShiftPayUiState())
    val uiState: StateFlow<ShiftPayUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            var loaded = storage.load()
            var needsSave = false
            val statusMessages = mutableListOf<String>()

            // Auto-clean stale pre-v1.9 corrupted "Other Paycheck Deductions" >= 45% gap entries
            val (cleanedState, cleanupToast) = cleanCorruptedLegacyGapDeduction(loaded)
            if (cleanupToast != null) {
                loaded = cleanedState
                needsSave = true
                statusMessages.add(cleanupToast)
            }

            // Automatically fill any due recurring shifts up through today
            val autoGenerated = RecurringShiftGenerator.generateMissingEntries(
                existingEntries = loaded.entries,
                settings = loaded.recurringShiftSettings
            )
            if (autoGenerated.isNotEmpty()) {
                loaded = loaded.copy(entries = loaded.entries + autoGenerated)
                needsSave = true
                statusMessages.add("Auto-logged ${autoGenerated.size} recurring shift${if (autoGenerated.size == 1) "" else "s"}")
            }

            if (needsSave) {
                storage.save(loaded)
                applyDataState(
                    data = loaded,
                    isLoading = false,
                    statusMessage = statusMessages.joinToString(" · ").ifBlank { null }
                )
                if (loaded.backupSettings.autoBackupOnChange) {
                    val backupResult = backupService.performBackup(loaded)
                    if (backupResult.updatedSettings != loaded.backupSettings) {
                        val refreshed = currentAppData().copy(backupSettings = backupResult.updatedSettings)
                        applyDataState(refreshed)
                        storage.save(refreshed)
                    }
                }
            } else {
                applyDataState(loaded, isLoading = false)
            }

            backupService.syncDailySchedule(
                loaded.backupSettings.dailyBackupEnabled || loaded.recurringShiftSettings.enabled
            )
            reminderScheduler.syncSchedule(loaded.reminderSettings)
        }
    }

    /** Reloads from disk when returning to the app (e.g. after tapping +2h OT on a notification). */
    fun reloadFromStorage() {
        viewModelScope.launch {
            val loaded = storage.load()
            if (loaded != currentAppData()) {
                applyDataState(loaded, isLoading = false)
            }
        }
    }

    private fun currentAppData(): AppStateData {
        val state = _uiState.value
        return AppStateData(
            entries = state.allEntries,
            paySettings = state.paySettings,
            calculatorSettings = state.calculatorSettings,
            backupSettings = state.backupSettings,
            payrollPeriodSettings = state.payrollPeriodSettings,
            recurringShiftSettings = state.recurringShiftSettings,
            reminderSettings = state.reminderSettings
        )
    }

    private fun applyDataState(
        data: AppStateData,
        filter: PayPeriodFilter = _uiState.value.selectedFilter,
        payrollOffset: Int = _uiState.value.payrollOffset,
        projectionYear: Int? = if (hasExplicitProjectionYear) _uiState.value.selectedProjectionYear else null,
        isLoading: Boolean = false,
        statusMessage: String? = _uiState.value.statusMessage
    ) {
        val window = PayrollPeriodCalculator.resolveWindow(data.payrollPeriodSettings, payrollOffset)
        val filtered = PayCalculator.filterEntries(
            entries = data.entries,
            filter = filter,
            payrollSettings = data.payrollPeriodSettings,
            payrollOffset = payrollOffset
        )
        val summary = PayCalculator.calculatePeriodSummary(
            entries = filtered,
            settings = data.paySettings,
            payrollSettings = data.payrollPeriodSettings,
            groupByPayrollPeriods = filter != PayPeriodFilter.PAYROLL_PERIOD
        )
        val comparison = RetirementCalculator.compareScenarios(data.paySettings, data.calculatorSettings)
        val projection = YearProjectionCalculator.calculate(
            entries = data.entries,
            paySettings = data.paySettings,
            payrollSettings = data.payrollPeriodSettings,
            calcSettings = data.calculatorSettings,
            selectedYear = projectionYear
        )

        val sortedAll = data.entries.sortedWith(
            compareByDescending<TimeEntry> { it.dateIso }
                .thenBy { it.shiftStartTimeMinutes ?: it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.assignToNextPayroll }
        )
        val seenLocKeys = mutableSetOf<String>()
        val recentLocs = buildList {
            for (entry in sortedAll) {
                val loc = entry.location.trim()
                if (loc.isNotEmpty() && seenLocKeys.add(loc.lowercase())) {
                    add(loc)
                    if (size >= 8) break
                }
            }
            val defaultLoc = data.recurringShiftSettings.defaultLocation.trim()
            if (defaultLoc.isNotEmpty() && seenLocKeys.add(defaultLoc.lowercase()) && size < 8) {
                add(defaultLoc)
            }
        }

        _uiState.update { current ->
            current.copy(
                isLoading = isLoading,
                selectedFilter = filter,
                payrollOffset = payrollOffset,
                activePayrollWindow = window,
                allEntries = sortedAll,
                filteredEntries = filtered,
                recentLocations = recentLocs,
                paySettings = data.paySettings,
                payrollPeriodSettings = data.payrollPeriodSettings,
                recurringShiftSettings = data.recurringShiftSettings,
                reminderSettings = data.reminderSettings,
                periodSummary = summary,
                calculatorSettings = data.calculatorSettings,
                backupSettings = data.backupSettings,
                retirementComparison = comparison,
                selectedProjectionYear = projection.year,
                yearProjection = projection,
                statusMessage = statusMessage
            )
        }
    }

    private fun persist(
        entries: List<TimeEntry> = _uiState.value.allEntries,
        paySettings: PaySettings = _uiState.value.paySettings,
        calcSettings: Calculator401kSettings = _uiState.value.calculatorSettings,
        backupSettings: BackupSettings = _uiState.value.backupSettings,
        payrollSettings: PayrollPeriodSettings = _uiState.value.payrollPeriodSettings,
        recurringSettings: RecurringShiftSettings = _uiState.value.recurringShiftSettings,
        reminderSettings: ReminderSettings = _uiState.value.reminderSettings,
        payrollOffset: Int = _uiState.value.payrollOffset,
        triggerAutoBackup: Boolean = false,
        statusMessage: String? = null
    ) {
        val data = AppStateData(
            entries = entries,
            paySettings = paySettings,
            calculatorSettings = calcSettings,
            backupSettings = backupSettings,
            payrollPeriodSettings = payrollSettings,
            recurringShiftSettings = recurringSettings,
            reminderSettings = reminderSettings
        )
        applyDataState(data, payrollOffset = payrollOffset, statusMessage = statusMessage)
        viewModelScope.launch {
            storage.save(data)
            if (triggerAutoBackup && data.backupSettings.autoBackupOnChange) {
                val backupResult = backupService.performBackup(data)
                if (backupResult.updatedSettings != data.backupSettings) {
                    val refreshed = currentAppData().copy(backupSettings = backupResult.updatedSettings)
                    applyDataState(refreshed)
                    storage.save(refreshed)
                }
            }
        }
    }

    fun selectFilter(filter: PayPeriodFilter) {
        applyDataState(currentAppData(), filter = filter)
    }

    fun selectProjectionYear(year: Int) {
        hasExplicitProjectionYear = true
        applyDataState(currentAppData(), projectionYear = year)
    }

    fun stepPayrollPeriod(delta: Int) {
        applyDataState(
            currentAppData(),
            filter = PayPeriodFilter.PAYROLL_PERIOD,
            payrollOffset = _uiState.value.payrollOffset + delta
        )
    }

    fun resetPayrollPeriodToCurrent() {
        applyDataState(
            currentAppData(),
            filter = PayPeriodFilter.PAYROLL_PERIOD,
            payrollOffset = 0
        )
    }

    fun updatePayrollPeriodSettings(transform: (PayrollPeriodSettings) -> PayrollPeriodSettings) {
        val updated = transform(_uiState.value.payrollPeriodSettings)
        persist(
            payrollSettings = updated,
            payrollOffset = 0,
            triggerAutoBackup = true,
            statusMessage = null
        )
    }

    fun updateRecurringShiftSettings(
        runGenerationImmediately: Boolean = false,
        transform: (RecurringShiftSettings) -> RecurringShiftSettings
    ) {
        val previous = _uiState.value.recurringShiftSettings
        var updated = transform(previous)
        if (updated.enabled && updated.startDateIso == null) {
            updated = updated.copy(startDateIso = LocalDate.now().toString())
        }

        val generated = if (updated.enabled && (runGenerationImmediately || !previous.enabled)) {
            RecurringShiftGenerator.generateMissingEntries(
                existingEntries = _uiState.value.allEntries,
                settings = updated
            )
        } else {
            emptyList()
        }

        backupService.syncDailySchedule(_uiState.value.backupSettings.dailyBackupEnabled || updated.enabled)

        val mergedEntries = if (generated.isNotEmpty()) _uiState.value.allEntries + generated else _uiState.value.allEntries
        val msg = when {
            generated.isNotEmpty() -> "Recurring schedule active — logged ${generated.size} shift${if (generated.size == 1) "" else "s"}"
            !previous.enabled && updated.enabled -> "Recurring weekly shift schedule enabled"
            previous.enabled && !updated.enabled -> "Recurring weekly shift schedule paused"
            else -> null
        }

        persist(
            entries = mergedEntries,
            recurringSettings = updated,
            triggerAutoBackup = generated.isNotEmpty(),
            statusMessage = msg
        )
    }

    fun fillRecurringForActivePayroll() {
        val recurring = _uiState.value.recurringShiftSettings
        if (!recurring.enabled) {
            _uiState.update { it.copy(statusMessage = "Turn on Recurring Shifts first.") }
            return
        }
        val window = _uiState.value.activePayrollWindow
        val startDate = window.startDateTime.toLocalDate()
        val endDate = window.endDateTime.toLocalDate()
        val scopedRecurring = recurring.copy(
            startDateIso = startDate.toString(),
            suppressedDates = recurring.suppressedDates
        )
        // Generate shifts for dates strictly inside or on cutoff day of the active payroll window
        val candidates = RecurringShiftGenerator.generateMissingEntries(
            existingEntries = _uiState.value.allEntries,
            settings = scopedRecurring,
            throughDate = endDate
        ).filter { entry ->
            PayrollPeriodCalculator.isEntryInWindow(entry, window, _uiState.value.payrollPeriodSettings)
        }

        if (candidates.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "All recurring weekdays in this payroll are already logged.") }
            return
        }

        persist(
            entries = _uiState.value.allEntries + candidates,
            triggerAutoBackup = true,
            statusMessage = "Added ${candidates.size} recurring shift${if (candidates.size == 1) "" else "s"} for this payroll"
        )
    }

    fun upsertTimeEntry(entry: TimeEntry) {
        val sanitized = entry.copy(
            notes = entry.notes.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH),
            location = entry.location.trim().take(MAX_SHIFT_LOCATION_LENGTH)
        )
        val existing = _uiState.value.allEntries
        val updated = if (existing.any { it.id == sanitized.id }) {
            existing.map { if (it.id == sanitized.id) sanitized else it }
        } else {
            existing + sanitized
        }

        // If user manually logs a shift on a previously suppressed date, clear suppression for that date
        val updatedRecurring = if (sanitized.dateIso in _uiState.value.recurringShiftSettings.suppressedDates) {
            _uiState.value.recurringShiftSettings.copy(
                suppressedDates = _uiState.value.recurringShiftSettings.suppressedDates - sanitized.dateIso
            )
        } else {
            _uiState.value.recurringShiftSettings
        }

        val movedToNext = PayrollPeriodCalculator.isEntryPastCutoff(sanitized, _uiState.value.payrollPeriodSettings)
        val sameDayCount = updated.count { it.dateIso == sanitized.dateIso }
        val msg = when {
            movedToNext -> "Saved ${Formatters.formatDateDisplay(sanitized.dateIso, short = true)} (past cutoff → next payroll)"
            sameDayCount > 1 -> "Saved Shift #$sameDayCount for ${Formatters.formatDateDisplay(sanitized.dateIso, short = true)}"
            else -> "Saved shift for ${Formatters.formatDateDisplay(sanitized.dateIso, short = true)}"
        }

        persist(
            entries = updated,
            recurringSettings = updatedRecurring,
            triggerAutoBackup = true,
            statusMessage = msg
        )
    }

    fun updateEntryQuickDetails(entryId: String, newLocation: String, newDescription: String) {
        val trimmedLoc = newLocation.trim().take(MAX_SHIFT_LOCATION_LENGTH)
        val trimmedDesc = newDescription.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH)
        val updated = _uiState.value.allEntries.map { entry ->
            if (entry.id == entryId) entry.copy(location = trimmedLoc, notes = trimmedDesc) else entry
        }
        persist(
            entries = updated,
            triggerAutoBackup = true,
            statusMessage = "Saved shift details"
        )
    }

    fun updateEntryDescription(entryId: String, newDescription: String) {
        val trimmed = newDescription.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH)
        val updated = _uiState.value.allEntries.map { entry ->
            if (entry.id == entryId) entry.copy(notes = trimmed) else entry
        }
        persist(
            entries = updated,
            triggerAutoBackup = true,
            statusMessage = "Saved shift description"
        )
    }

    fun deleteTimeEntry(id: String) {
        val target = _uiState.value.allEntries.firstOrNull { it.id == id }
        val updated = _uiState.value.allEntries.filterNot { it.id == id }

        // If deleting an entry when recurring shifts are on (and no other entry remains on that date),
        // suppress that date so recurring auto-fill doesn't immediately re-add a day off.
        val updatedRecurring = if (target != null &&
            _uiState.value.recurringShiftSettings.enabled &&
            updated.none { it.dateIso == target.dateIso }
        ) {
            _uiState.value.recurringShiftSettings.copy(
                suppressedDates = _uiState.value.recurringShiftSettings.suppressedDates + target.dateIso
            )
        } else {
            _uiState.value.recurringShiftSettings
        }

        persist(
            entries = updated,
            recurringSettings = updatedRecurring,
            triggerAutoBackup = true,
            statusMessage = "Deleted time entry"
        )
    }

    fun updatePaySettings(transform: (PaySettings) -> PaySettings) {
        val updated = transform(_uiState.value.paySettings)
        persist(paySettings = updated, triggerAutoBackup = true)
    }

    fun applyFredGellerLocal3Preset() {
        val preset = PaySettings.fredGellerLocal3Preset()
        persist(
            paySettings = preset,
            triggerAutoBackup = true,
            statusMessage = "Applied Local 3 / Fred Geller preset (\$64/hr, 2026 NY/NYC, 1%/10% 401k, 2.25% + \$0.02/hr Union)"
        )
    }

    fun updateCalculatorSettings(transform: (Calculator401kSettings) -> Calculator401kSettings) {
        val updated = transform(_uiState.value.calculatorSettings)
        persist(calcSettings = updated)
    }

    fun applyAdjusted401kToPaySettings() {
        val calc = _uiState.value.calculatorSettings
        val updatedPay = _uiState.value.paySettings.copy(
            contribution401kType = calc.adjustedContributionType,
            traditional401kPercent = calc.adjustedTraditionalPercent,
            roth401kPercent = calc.adjustedRothPercent
        )
        persist(
            paySettings = updatedPay,
            triggerAutoBackup = true,
            statusMessage = "Updated your 401(k) deduction to ${Formatters.percent(updatedPay.totalActive401kPercent)}"
        )
    }

    // --- Backup & CSV Sync ---

    fun setAutoBackupOnChange(enabled: Boolean) {
        val updated = _uiState.value.backupSettings.copy(autoBackupOnChange = enabled)
        persist(backupSettings = updated)
    }

    fun setDailyBackupEnabled(enabled: Boolean) {
        val updated = _uiState.value.backupSettings.copy(dailyBackupEnabled = enabled)
        backupService.syncDailySchedule(enabled || _uiState.value.recurringShiftSettings.enabled)
        persist(
            backupSettings = updated,
            statusMessage = if (enabled) "Daily background CSV backup enabled" else "Daily background backup paused"
        )
    }

    fun linkBackupFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true) }
            val result = backupService.linkBackupFile(uri, currentAppData())
            _uiState.update { it.copy(isBackingUp = false) }
            persist(
                backupSettings = result.updatedSettings,
                statusMessage = result.message
            )
        }
    }

    fun backupNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true) }
            val result = backupService.performBackup(currentAppData())
            _uiState.update { it.copy(isBackingUp = false) }
            persist(
                backupSettings = result.updatedSettings,
                statusMessage = result.message
            )
        }
    }

    fun prepareShareableCsv(onReady: (Uri) -> Unit) {
        viewModelScope.launch {
            runCatching { backupService.createShareableCsvUri(currentAppData()) }
                .onSuccess { uri -> onReady(uri) }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Failed to prepare CSV export") }
                }
        }
    }

    fun importCsvBackup(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true) }
            runCatching {
                val raw = backupService.readCsvFromUri(uri)
                CsvBackupCodec.importFromCsv(raw)
            }.onSuccess { imported ->
                val hasSettingsSync = imported.importedPaySettings != null || imported.importedPayrollSettings != null
                if (imported.entries.isEmpty() && !hasSettingsSync) {
                    _uiState.update {
                        it.copy(
                            isBackingUp = false,
                            statusMessage = "No valid shifts found in that CSV file."
                        )
                    }
                    return@onSuccess
                }

                val existing = _uiState.value.allEntries
                val existingKeys = existing.map {
                    "${it.dateIso}|${it.straightHours}|${it.overtimeHours}|${it.shiftStartTimeMinutes}|${it.shiftEndTimeMinutes}|${it.location}|${it.notes}"
                }.toSet()

                val newEntries = imported.entries.filter {
                    "${it.dateIso}|${it.straightHours}|${it.overtimeHours}|${it.shiftStartTimeMinutes}|${it.shiftEndTimeMinutes}|${it.location}|${it.notes}" !in existingKeys
                }

                val merged = existing + newEntries
                val nextPaySettings = imported.importedPaySettings ?: _uiState.value.paySettings
                val nextPayrollSettings = imported.importedPayrollSettings ?: _uiState.value.payrollPeriodSettings
                val paySettingsChanged = imported.importedPaySettings != null &&
                    imported.importedPaySettings != _uiState.value.paySettings
                val payrollSettingsChanged = imported.importedPayrollSettings != null &&
                    imported.importedPayrollSettings != _uiState.value.payrollPeriodSettings
                val settingsChanged = paySettingsChanged || payrollSettingsChanged

                val msg = when {
                    newEntries.isNotEmpty() && hasSettingsSync ->
                        "Imported ${newEntries.size} shift${if (newEntries.size == 1) "" else "s"} & synced pay settings from CSV!"
                    newEntries.isNotEmpty() ->
                        "Imported ${newEntries.size} shift${if (newEntries.size == 1) "" else "s"} from CSV!"
                    hasSettingsSync && imported.entries.isEmpty() ->
                        "Synced pay settings from CSV!"
                    settingsChanged ->
                        "Synced pay settings from CSV (all ${imported.entries.size} shifts already in log)."
                    hasSettingsSync ->
                        "All ${imported.entries.size} shifts & pay settings are already up to date."
                    else ->
                        "All ${imported.entries.size} shifts in that CSV are already in your log."
                }

                _uiState.update { it.copy(isBackingUp = false) }
                persist(
                    entries = merged,
                    paySettings = nextPaySettings,
                    payrollSettings = nextPayrollSettings,
                    payrollOffset = if (payrollSettingsChanged) 0 else _uiState.value.payrollOffset,
                    triggerAutoBackup = newEntries.isNotEmpty() || settingsChanged,
                    statusMessage = msg
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBackingUp = false,
                        statusMessage = err.localizedMessage ?: "Failed to read CSV backup."
                    )
                }
            }
        }
    }

    // --- Check / Paystub Scanner ---

    fun setScanningInProgress(inProgress: Boolean) {
        _uiState.update { it.copy(isScanningCheck = inProgress, scanError = null) }
    }

    fun processScannedText(rawText: String) {
        if (rawText.isBlank()) {
            _uiState.update {
                it.copy(
                    isScanningCheck = false,
                    scanError = "No readable text found. Try a clearer, well-lit photo or paste your paystub text."
                )
            }
            return
        }
        val parsed = PaystubParser.parse(rawText)
        _uiState.update {
            it.copy(
                isScanningCheck = false,
                scannedPaystub = parsed,
                scanError = null
            )
        }
    }

    fun onScanFailed(message: String) {
        _uiState.update {
            it.copy(
                isScanningCheck = false,
                scanError = message
            )
        }
    }

    fun updateScannedGrossPay(newGrossPay: Double?) {
        _uiState.update { state ->
            state.copy(scannedPaystub = state.scannedPaystub?.withGrossPay(newGrossPay))
        }
    }

    fun dismissScannedPaystub() {
        _uiState.update { it.copy(scannedPaystub = null, scanError = null) }
    }

    fun upsertCustomTax(tax: CustomTax) {
        val current = _uiState.value.paySettings.customTaxes
        val exists = current.any { it.id == tax.id }
        val updatedList = if (exists) {
            current.map { if (it.id == tax.id) tax else it }
        } else {
            current + tax
        }
        val updated = _uiState.value.paySettings.copy(customTaxes = updatedList)
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = if (exists) "Updated tax: ${tax.name}" else "Added tax: ${tax.name}"
        )
    }

    fun removeCustomTax(id: String) {
        val updated = _uiState.value.paySettings.copy(
            customTaxes = _uiState.value.paySettings.customTaxes.filterNot { it.id == id }
        )
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = "Removed custom tax"
        )
    }

    fun upsertCustomDeduction(deduction: CustomDeduction) {
        val current = _uiState.value.paySettings.customDeductions
        val exists = current.any { it.id == deduction.id }
        val updatedList = if (exists) {
            current.map { if (it.id == deduction.id) deduction else it }
        } else {
            current + deduction
        }
        val updated = _uiState.value.paySettings.copy(customDeductions = updatedList)
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = if (exists) "Updated deduction: ${deduction.name}" else "Added deduction: ${deduction.name}"
        )
    }

    fun removeCustomDeduction(id: String) {
        val updated = _uiState.value.paySettings.copy(
            customDeductions = _uiState.value.paySettings.customDeductions.filterNot { it.id == id }
        )
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = "Removed deduction"
        )
    }

    fun applyScannedPaystub(
        result: ParsedPaystubResult,
        applyHourlyRates: Boolean,
        useProgressiveBrackets: Boolean,
        usePercentages: Boolean,
        includeUnaccountedGap: Boolean,
        reviewedCustomTaxes: List<DetectedCustomTax> = result.customTaxes,
        reviewedCustomDeductions: List<DetectedOtherDeduction> = result.otherDeductions
    ) {
        var updated = _uiState.value.paySettings
        val gross = result.grossPay?.takeIf { it > 0.0 }
        val preTaxReviewed = reviewedCustomDeductions.filter { it.isPreTax }.sumOf { it.amount }
        val incomeTaxable = gross?.let { (it - (result.traditional401kAmount ?: 0.0) - preTaxReviewed).coerceAtLeast(1.0) }

        fun round2(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0

        if (applyHourlyRates) {
            result.regularHourlyRate?.let { reg ->
                updated = updated.copy(regularHourlyRate = reg)
            }
            result.overtimeHourlyRate?.let { ot ->
                val expected15 = updated.regularHourlyRate * 1.5
                if (kotlin.math.abs(ot - expected15) <= 0.05) {
                    updated = updated.copy(
                        overtimeMultiplier = 1.5,
                        useCustomOvertimeRate = false,
                        customOvertimeHourlyRate = ot
                    )
                } else {
                    updated = updated.copy(
                        useCustomOvertimeRate = true,
                        customOvertimeHourlyRate = ot
                    )
                }
            }
        }

        // Set tax engine mode (progressive NY + Federal brackets auto-scale with OT!)
        updated = updated.copy(
            taxCalculationMode = if (useProgressiveBrackets) {
                TaxCalculationMode.PROGRESSIVE_NY_FEDERAL
            } else {
                TaxCalculationMode.FLAT_CUSTOM
            }
        )

        // Update NY local jurisdiction if NYC/Yonkers/Custom local was spotted on the stub
        result.detectedNyLocalType?.let { localType ->
            updated = updated.copy(nyLocalTaxType = localType)
        } ?: run {
            if (result.grossPay != null && result.stateTaxAmount != null && result.localTaxAmount == null) {
                updated = updated.copy(nyLocalTaxType = NyLocalTaxType.NONE)
            }
        }

        // Enable FICA and NY PFL/SDI automatically if detected on the check
        if (result.detectedFica) {
            updated = updated.copy(includeFicaTaxes = true)
        }
        if (result.detectedNyStatutory) {
            updated = updated.copy(includeNyStatutoryTaxes = true)
        }
        if (result.nyPflAmount != null && gross != null && gross > 0.0) {
            val pflPct = (kotlin.math.round((result.nyPflAmount / gross) * 100_000.0) / 1000.0).coerceIn(0.0, 10.0)
            updated = updated.copy(includeNyStatutoryTaxes = true, nyPflRatePercent = pflPct)
        }
        if (result.nySdiAmount != null && result.nySdiAmount > 0.0) {
            updated = updated.copy(includeNyStatutoryTaxes = true, includeNySdi = true)
        } else if (result.nyPflAmount != null && result.nySdiAmount == null) {
            updated = updated.copy(includeNySdi = false)
        }

        val totalStubHours = (result.straightHours ?: 0.0) + (result.overtimeHours ?: 0.0)

        // Store flat rates as well (used immediately in Flat mode, or available if user switches modes)
        if (usePercentages) {
            result.federalTaxPercent?.let { pct ->
                updated = updated.copy(federalTaxMode = DeductionMode.PERCENTAGE, federalTaxValue = pct)
            }
            result.stateTaxPercent?.let { pct ->
                updated = updated.copy(stateTaxMode = DeductionMode.PERCENTAGE, stateTaxValue = pct)
            }
            result.localTaxPercent?.let { pct ->
                updated = updated.copy(localTaxMode = DeductionMode.PERCENTAGE, localTaxValue = pct)
            }
            result.unionDuesAmount?.let { totalUnionAmt ->
                val copeAmt = result.unionCopeAmount
                val baseUnionAmt = if (copeAmt != null) (totalUnionAmt - copeAmt).coerceAtLeast(0.0) else totalUnionAmt
                if (copeAmt != null && totalStubHours > 0.0) {
                    updated = updated.copy(unionCopePerHour = round2(copeAmt / totalStubHours))
                } else if (copeAmt == null) {
                    updated = updated.copy(unionCopePerHour = 0.0)
                }
                val pct = gross?.let { round2((baseUnionAmt / it) * 100.0) } ?: result.unionDuesPercent
                if (pct != null) {
                    updated = updated.copy(unionDuesMode = DeductionMode.PERCENTAGE, unionDuesValue = pct)
                }
            }
        } else {
            result.federalTaxAmount?.let { amt ->
                updated = updated.copy(federalTaxMode = DeductionMode.FIXED_AMOUNT, federalTaxValue = amt)
            }
            result.stateTaxAmount?.let { amt ->
                updated = updated.copy(stateTaxMode = DeductionMode.FIXED_AMOUNT, stateTaxValue = amt)
            }
            result.localTaxAmount?.let { amt ->
                updated = updated.copy(localTaxMode = DeductionMode.FIXED_AMOUNT, localTaxValue = amt)
            }
            result.unionDuesAmount?.let { totalUnionAmt ->
                val copeAmt = result.unionCopeAmount
                val baseUnionAmt = if (copeAmt != null) (totalUnionAmt - copeAmt).coerceAtLeast(0.0) else totalUnionAmt
                if (copeAmt != null && totalStubHours > 0.0) {
                    updated = updated.copy(unionCopePerHour = round2(copeAmt / totalStubHours))
                } else if (copeAmt == null) {
                    updated = updated.copy(unionCopePerHour = 0.0)
                }
                updated = updated.copy(unionDuesMode = DeductionMode.FIXED_AMOUNT, unionDuesValue = round2(baseUnionAmt))
            }
        }

        // 401(k) Traditional / Roth / Split
        val tradPct = result.traditional401kPercent
        val rothPct = result.roth401kPercent
        when {
            tradPct != null && rothPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.SPLIT,
                    traditional401kPercent = tradPct,
                    roth401kPercent = rothPct
                )
            }
            rothPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.ROTH,
                    roth401kPercent = rothPct
                )
            }
            tradPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.TRADITIONAL,
                    traditional401kPercent = tradPct
                )
            }
        }

        // Auto-populate reviewed Custom Taxes (NJ State Tax, NY SUI, NYC Transit Tax, etc.)
        val scannedCustomTaxes = reviewedCustomTaxes
            .filter { it.name.isNotBlank() && it.amount >= 0.0 }
            .map { tax ->
                val base = if (tax.appliesToTaxableWages) incomeTaxable else gross
                val computedPct = base?.let { round2((tax.amount / it) * 100.0) }
                val usePct = usePercentages && computedPct != null
                CustomTax(
                    name = tax.name.trim(),
                    value = if (usePct) computedPct else tax.amount,
                    mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                    appliesToTaxableWages = tax.appliesToTaxableWages
                )
            }
        if (scannedCustomTaxes.isNotEmpty() || result.customTaxes.isNotEmpty()) {
            updated = updated.copy(customTaxes = scannedCustomTaxes)
        }

        // Auto-populate reviewed Custom Deductions (HRA, JIB Welfare, Apprentice Fund, 401k Loan, Aflac, PAC, etc.)
        val scannedCustoms = mutableListOf<CustomDeduction>()
        for (other in reviewedCustomDeductions.filter { it.name.isNotBlank() && it.amount >= 0.0 }) {
            val computedPct = gross?.let { round2((other.amount / it) * 100.0) }
            val usePct = usePercentages && computedPct != null
            scannedCustoms.add(
                CustomDeduction(
                    name = other.name.trim(),
                    value = if (usePct) computedPct else other.amount,
                    mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                    isPreTax = other.isPreTax
                )
            )
        }

        // Recompute live net-pay gap after user's review edits
        val liveTotalDetected = listOfNotNull(
            result.federalTaxAmount,
            result.stateTaxAmount,
            result.localTaxAmount,
            result.socialSecurityAmount,
            result.medicareAmount,
            result.nyPflAmount,
            result.nySdiAmount,
            result.unionDuesAmount,
            result.traditional401kAmount,
            result.roth401kAmount
        ).sum() + reviewedCustomTaxes.sumOf { it.amount } + reviewedCustomDeductions.sumOf { it.amount }

        val liveGapAmount = if (gross != null && result.netPay != null && result.netPay > 0.0 && gross > result.netPay) {
            val diff = (gross - result.netPay) - liveTotalDetected
            if (diff > 1.50) round2(diff) else null
        } else null

        if (includeUnaccountedGap && liveGapAmount != null && liveGapAmount > 1.50) {
            val gapPct = gross?.let { round2((liveGapAmount / it) * 100.0) }
            val usePct = usePercentages && gapPct != null
            scannedCustoms.add(
                CustomDeduction(
                    name = "Other Paycheck Deductions",
                    value = if (usePct) gapPct else liveGapAmount,
                    mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                    isPreTax = false
                )
            )
        }
        if (scannedCustoms.isNotEmpty() || result.otherDeductions.isNotEmpty()) {
            updated = updated.copy(customDeductions = scannedCustoms)
        }

        _uiState.update { it.copy(scannedPaystub = null, scanError = null) }
        val customSummary = buildList {
            if (scannedCustomTaxes.isNotEmpty()) add("${scannedCustomTaxes.size} custom tax${if (scannedCustomTaxes.size == 1) "" else "es"}")
            if (scannedCustoms.isNotEmpty()) add("${scannedCustoms.size} deduction${if (scannedCustoms.size == 1) "" else "s"}")
        }.joinToString(" & ")
        val statusMsg = if (customSummary.isNotEmpty()) {
            "Applied paystub settings ($customSummary)!"
        } else {
            "Auto-filled all taxes, union dues & deductions from scanned check!"
        }
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = statusMsg
        )
    }

    fun applyReconciledPaystub(
        nextPaySettings: PaySettings,
        updatedEntries: List<TimeEntry>,
        addedEntry: TimeEntry?,
        summaryMessage: String
    ) {
        val updatesById = updatedEntries.associate { entry ->
            entry.id to entry.copy(
                notes = entry.notes.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH),
                location = entry.location.trim().take(MAX_SHIFT_LOCATION_LENGTH)
            )
        }
        val sanitizedAdded = addedEntry?.copy(
            notes = addedEntry.notes.trim().take(MAX_SHIFT_DESCRIPTION_LENGTH),
            location = addedEntry.location.trim().take(MAX_SHIFT_LOCATION_LENGTH)
        )

        val currentEntries = _uiState.value.allEntries
        val mapped = currentEntries.map { existing -> updatesById[existing.id] ?: existing }
        val finalEntries = if (sanitizedAdded != null) mapped + sanitizedAdded else mapped

        val currentRecurring = _uiState.value.recurringShiftSettings
        val updatedRecurring = if (sanitizedAdded != null && sanitizedAdded.dateIso in currentRecurring.suppressedDates) {
            currentRecurring.copy(suppressedDates = currentRecurring.suppressedDates - sanitizedAdded.dateIso)
        } else {
            currentRecurring
        }

        _uiState.update { it.copy(scannedPaystub = null, scanError = null) }
        persist(
            entries = finalEntries,
            paySettings = nextPaySettings,
            recurringSettings = updatedRecurring,
            triggerAutoBackup = true,
            statusMessage = summaryMessage.ifBlank { "Applied paystub fixes & synced settings!" }
        )
    }

    fun updateReminderSettings(transform: (ReminderSettings) -> ReminderSettings) {
        val updated = transform(_uiState.value.reminderSettings)
        reminderScheduler.syncSchedule(updated)
        val msg = if (updated.enabled) {
            "Daily reminder set for ${Formatters.formatTimeOfDay(updated.hour, updated.minute)}"
        } else {
            "Daily reminder turned off"
        }
        persist(
            reminderSettings = updated,
            statusMessage = msg
        )
    }

    fun sendTestReminderNotification() {
        val sent = reminderScheduler.sendTestNotification(currentAppData())
        _uiState.update {
            it.copy(
                statusMessage = if (sent) {
                    "Test reminder sent — pull down your notification bar!"
                } else {
                    "Enable notification permission to receive check-in reminders."
                }
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    companion object {
        internal fun isCorruptedLegacyGapDeduction(deduction: CustomDeduction): Boolean {
            val normalized = deduction.name.trim().lowercase(Locale.US)
            val isLegacyGapName = normalized == "other paycheck deductions" || normalized == "other paycheck deduction"
            return isLegacyGapName && deduction.mode == DeductionMode.PERCENTAGE && deduction.value >= 45.0
        }

        internal fun cleanCorruptedLegacyGapDeduction(data: AppStateData): Pair<AppStateData, String?> {
            val legacyCorrupted = data.paySettings.customDeductions.filter(::isCorruptedLegacyGapDeduction)
            if (legacyCorrupted.isEmpty()) return data to null

            val cleanedPaySettings = data.paySettings.copy(
                customDeductions = data.paySettings.customDeductions.filterNot(::isCorruptedLegacyGapDeduction)
            )

            val currentPeriodEntries = PayCalculator.filterEntries(
                entries = data.entries,
                filter = PayPeriodFilter.PAYROLL_PERIOD,
                payrollSettings = data.payrollPeriodSettings,
                payrollOffset = 0
            )
            val sampleEntries: List<TimeEntry>
            val groupByPeriods: Boolean
            when {
                currentPeriodEntries.isNotEmpty() -> {
                    sampleEntries = currentPeriodEntries
                    groupByPeriods = false
                }
                data.entries.isNotEmpty() -> {
                    sampleEntries = data.entries
                    groupByPeriods = true
                }
                else -> {
                    sampleEntries = listOf(
                        TimeEntry(dateIso = LocalDate.now().toString(), straightHours = 35.0, overtimeHours = 0.0)
                    )
                    groupByPeriods = false
                }
            }

            val beforeSummary = PayCalculator.calculatePeriodSummary(
                entries = sampleEntries,
                settings = data.paySettings,
                payrollSettings = data.payrollPeriodSettings,
                groupByPayrollPeriods = groupByPeriods
            )
            val afterSummary = PayCalculator.calculatePeriodSummary(
                entries = sampleEntries,
                settings = cleanedPaySettings,
                payrollSettings = data.payrollPeriodSettings,
                groupByPayrollPeriods = groupByPeriods
            )

            if (beforeSummary.grossPay > 0.0 &&
                beforeSummary.totalDeductions >= beforeSummary.grossPay &&
                afterSummary.totalDeductions < afterSummary.grossPay
            ) {
                val removed = legacyCorrupted.first()
                val toast = "Removed corrupted legacy '${removed.name}' (${Formatters.percent(removed.value)}) deduction that caused \$0 take-home."
                return data.copy(paySettings = cleanedPaySettings) to toast
            }

            return data to null
        }

        fun factory(
            storage: ShiftPayStorage,
            backupService: BackupService,
            reminderScheduler: ReminderScheduler
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ShiftPayViewModel(storage, backupService, reminderScheduler) as T
                }
            }
    }
}
