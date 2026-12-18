package com.shiftpay.timetracker.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftpay.timetracker.data.BackupService
import com.shiftpay.timetracker.data.ShiftPayStorage
import com.shiftpay.timetracker.domain.CsvBackupCodec
import com.shiftpay.timetracker.domain.ParsedPaystubResult
import com.shiftpay.timetracker.domain.PayCalculator
import com.shiftpay.timetracker.domain.PaystubParser
import com.shiftpay.timetracker.domain.PeriodPaySummary
import com.shiftpay.timetracker.domain.RetirementCalculator
import com.shiftpay.timetracker.domain.RetirementComparisonResult
import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.BackupSettings
import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TimeEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShiftPayUiState(
    val isLoading: Boolean = true,
    val selectedFilter: PayPeriodFilter = PayPeriodFilter.BI_WEEKLY,
    val allEntries: List<TimeEntry> = emptyList(),
    val filteredEntries: List<TimeEntry> = emptyList(),
    val paySettings: PaySettings = PaySettings(),
    val periodSummary: PeriodPaySummary = PayCalculator.calculatePeriodSummary(emptyList(), PaySettings()),
    val calculatorSettings: Calculator401kSettings = Calculator401kSettings(),
    val backupSettings: BackupSettings = BackupSettings(),
    val retirementComparison: RetirementComparisonResult = RetirementCalculator.compareScenarios(
        PaySettings(),
        Calculator401kSettings()
    ),
    val isScanningCheck: Boolean = false,
    val isBackingUp: Boolean = false,
    val scannedPaystub: ParsedPaystubResult? = null,
    val scanError: String? = null,
    val statusMessage: String? = null
)

class ShiftPayViewModel(
    private val storage: ShiftPayStorage,
    private val backupService: BackupService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShiftPayUiState())
    val uiState: StateFlow<ShiftPayUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = storage.load()
            applyDataState(loaded, isLoading = false)
            backupService.syncDailySchedule(loaded.backupSettings.dailyBackupEnabled)
        }
    }

    private fun currentAppData(): AppStateData {
        val state = _uiState.value
        return AppStateData(
            entries = state.allEntries,
            paySettings = state.paySettings,
            calculatorSettings = state.calculatorSettings,
            backupSettings = state.backupSettings
        )
    }

    private fun applyDataState(
        data: AppStateData,
        filter: PayPeriodFilter = _uiState.value.selectedFilter,
        isLoading: Boolean = false,
        statusMessage: String? = _uiState.value.statusMessage
    ) {
        val filtered = PayCalculator.filterEntries(data.entries, filter)
        val summary = PayCalculator.calculatePeriodSummary(filtered, data.paySettings)
        val comparison = RetirementCalculator.compareScenarios(data.paySettings, data.calculatorSettings)

        _uiState.update { current ->
            current.copy(
                isLoading = isLoading,
                selectedFilter = filter,
                allEntries = data.entries.sortedByDescending { it.dateIso },
                filteredEntries = filtered,
                paySettings = data.paySettings,
                periodSummary = summary,
                calculatorSettings = data.calculatorSettings,
                backupSettings = data.backupSettings,
                retirementComparison = comparison,
                statusMessage = statusMessage
            )
        }
    }

    private fun persist(
        entries: List<TimeEntry> = _uiState.value.allEntries,
        paySettings: PaySettings = _uiState.value.paySettings,
        calcSettings: Calculator401kSettings = _uiState.value.calculatorSettings,
        backupSettings: BackupSettings = _uiState.value.backupSettings,
        triggerAutoBackup: Boolean = false,
        statusMessage: String? = null
    ) {
        val data = AppStateData(
            entries = entries,
            paySettings = paySettings,
            calculatorSettings = calcSettings,
            backupSettings = backupSettings
        )
        applyDataState(data, statusMessage = statusMessage)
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

    fun upsertTimeEntry(entry: TimeEntry) {
        val existing = _uiState.value.allEntries
        val updated = if (existing.any { it.id == entry.id }) {
            existing.map { if (it.id == entry.id) entry else it }
        } else {
            existing + entry
        }
        persist(
            entries = updated,
            triggerAutoBackup = true,
            statusMessage = "Saved time entry for ${Formatters.formatDateDisplay(entry.dateIso, short = true)}"
        )
    }

    fun deleteTimeEntry(id: String) {
        val updated = _uiState.value.allEntries.filterNot { it.id == id }
        persist(
            entries = updated,
            triggerAutoBackup = true,
            statusMessage = "Deleted time entry"
        )
    }

    fun updatePaySettings(transform: (PaySettings) -> PaySettings) {
        val updated = transform(_uiState.value.paySettings)
        persist(paySettings = updated, triggerAutoBackup = true)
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
        backupService.syncDailySchedule(enabled)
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
                if (imported.entries.isEmpty()) {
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
                    "${it.dateIso}|${it.straightHours}|${it.overtimeHours}|${it.notes}"
                }.toSet()

                val newEntries = imported.entries.filter {
                    "${it.dateIso}|${it.straightHours}|${it.overtimeHours}|${it.notes}" !in existingKeys
                }

                val merged = existing + newEntries
                _uiState.update { it.copy(isBackingUp = false) }
                persist(
                    entries = merged,
                    triggerAutoBackup = newEntries.isNotEmpty(),
                    statusMessage = if (newEntries.isNotEmpty()) {
                        "Imported ${newEntries.size} shift${if (newEntries.size == 1) "" else "s"} from CSV!"
                    } else {
                        "All ${imported.entries.size} shifts in that CSV are already in your log."
                    }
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

    fun applyScannedPaystub(
        result: ParsedPaystubResult,
        applyHourlyRates: Boolean,
        usePercentages: Boolean
    ) {
        var updated = _uiState.value.paySettings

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

        if (usePercentages) {
            result.federalTaxPercent?.let { pct ->
                updated = updated.copy(
                    federalTaxMode = DeductionMode.PERCENTAGE,
                    federalTaxValue = pct
                )
            }
            result.localTaxPercent?.let { pct ->
                updated = updated.copy(
                    localTaxMode = DeductionMode.PERCENTAGE,
                    localTaxValue = pct
                )
            }
        } else {
            result.federalTaxAmount?.let { amt ->
                updated = updated.copy(
                    federalTaxMode = DeductionMode.FIXED_AMOUNT,
                    federalTaxValue = amt
                )
            }
            result.localTaxAmount?.let { amt ->
                updated = updated.copy(
                    localTaxMode = DeductionMode.FIXED_AMOUNT,
                    localTaxValue = amt
                )
            }
        }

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

        _uiState.update { it.copy(scannedPaystub = null, scanError = null) }
        persist(
            paySettings = updated,
            triggerAutoBackup = true,
            statusMessage = "Applied deductions from scanned check!"
        )
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    companion object {
        fun factory(storage: ShiftPayStorage, backupService: BackupService): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ShiftPayViewModel(storage, backupService) as T
                }
            }
    }
}
