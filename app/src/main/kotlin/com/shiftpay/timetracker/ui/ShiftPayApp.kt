package com.shiftpay.timetracker.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftpay.timetracker.ui.screens.Calculator401kTab
import com.shiftpay.timetracker.ui.screens.DeductionsTab
import com.shiftpay.timetracker.ui.screens.TimeTrackerTab

private enum class AppTab(
    val title: String,
    val headerTitle: String,
    val icon: ImageVector
) {
    TIME_LOG("Time Log", "ShiftPay 401k", Icons.Default.Schedule),
    CALCULATOR_401K("401(k)", "401(k) Calculator", Icons.Default.Savings),
    SETTINGS("Settings", "Settings", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftPayApp(viewModel: ShiftPayViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = AppTab.entries[selectedTabIndex]
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Reload when returning to the app (e.g., after tapping +2h OT on a notification)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reloadFromStorage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedTab.headerTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AppTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (selectedTab) {
            AppTab.TIME_LOG -> TimeTrackerTab(
                uiState = uiState,
                onSelectFilter = viewModel::selectFilter,
                onStepPayrollPeriod = viewModel::stepPayrollPeriod,
                onResetPayrollToCurrent = viewModel::resetPayrollPeriodToCurrent,
                onFillRecurringForPayroll = viewModel::fillRecurringForActivePayroll,
                onSaveEntry = viewModel::upsertTimeEntry,
                onUpdateEntryQuickDetails = viewModel::updateEntryQuickDetails,
                onDeleteEntry = viewModel::deleteTimeEntry,
                modifier = contentModifier
            )
            AppTab.CALCULATOR_401K -> Calculator401kTab(
                uiState = uiState,
                onUpdateCalculatorSettings = viewModel::updateCalculatorSettings,
                onApplyAdjustedToDeductions = viewModel::applyAdjusted401kToPaySettings,
                modifier = contentModifier
            )
            AppTab.SETTINGS -> DeductionsTab(
                uiState = uiState,
                onUpdatePaySettings = viewModel::updatePaySettings,
                onUpsertCustomDeduction = viewModel::upsertCustomDeduction,
                onRemoveCustomDeduction = viewModel::removeCustomDeduction,
                onUpdatePayrollSettings = viewModel::updatePayrollPeriodSettings,
                onUpdateRecurringSettings = viewModel::updateRecurringShiftSettings,
                onFillRecurringForPayroll = viewModel::fillRecurringForActivePayroll,
                onUpdateReminderSettings = viewModel::updateReminderSettings,
                onSendTestReminder = viewModel::sendTestReminderNotification,
                onScanStarted = { viewModel.setScanningInProgress(true) },
                onScannedTextReady = viewModel::processScannedText,
                onScanFailed = viewModel::onScanFailed,
                onUpdateScannedGross = viewModel::updateScannedGrossPay,
                onDismissScanResult = viewModel::dismissScannedPaystub,
                onApplyScanResult = viewModel::applyScannedPaystub,
                onToggleAutoBackupOnChange = viewModel::setAutoBackupOnChange,
                onToggleDailyBackup = viewModel::setDailyBackupEnabled,
                onLinkBackupFile = viewModel::linkBackupFile,
                onBackupNow = viewModel::backupNow,
                onPrepareShareCsv = viewModel::prepareShareableCsv,
                onImportCsvBackup = viewModel::importCsvBackup,
                modifier = contentModifier
            )
        }
    }
}
