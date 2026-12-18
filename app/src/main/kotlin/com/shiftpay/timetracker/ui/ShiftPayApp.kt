package com.shiftpay.timetracker.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftpay.timetracker.ui.components.ReminderSettingsDialog
import com.shiftpay.timetracker.ui.screens.Calculator401kTab
import com.shiftpay.timetracker.ui.screens.DeductionsTab
import com.shiftpay.timetracker.ui.screens.TimeTrackerTab

private enum class AppTab(
    val title: String,
    val headerTitle: String,
    val icon: ImageVector
) {
    TIME_LOG("Time Log", "ShiftPay Time Tracker", Icons.Default.Schedule),
    DEDUCTIONS("Pay & Tax", "Rates, Taxes & Check Scan", Icons.Default.AccountBalanceWallet),
    CALCULATOR_401K("401(k) Calc", "401(k) Projection Calculator", Icons.Default.Savings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftPayApp(viewModel: ShiftPayViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showReminderDialog by remember { mutableStateOf(false) }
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
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    val reminder = uiState.reminderSettings
                    Surface(
                        onClick = { showReminderDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        color = if (reminder.enabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (reminder.enabled) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Default.NotificationsNone
                                },
                                contentDescription = "Daily reminder settings",
                                tint = if (reminder.enabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (reminder.enabled) {
                                    Formatters.formatTimeOfDay(reminder.hour, reminder.minute)
                                } else {
                                    "Reminder"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (reminder.enabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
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
                        label = { Text(tab.title) }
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
                onUpdatePayrollSettings = viewModel::updatePayrollPeriodSettings,
                onUpdateRecurringSettings = viewModel::updateRecurringShiftSettings,
                onFillRecurringForPayroll = viewModel::fillRecurringForActivePayroll,
                onSaveEntry = viewModel::upsertTimeEntry,
                onUpdateEntryDescription = viewModel::updateEntryDescription,
                onDeleteEntry = viewModel::deleteTimeEntry,
                modifier = contentModifier
            )
            AppTab.DEDUCTIONS -> DeductionsTab(
                uiState = uiState,
                onUpdatePaySettings = viewModel::updatePaySettings,
                onUpsertCustomDeduction = viewModel::upsertCustomDeduction,
                onRemoveCustomDeduction = viewModel::removeCustomDeduction,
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
            AppTab.CALCULATOR_401K -> Calculator401kTab(
                uiState = uiState,
                onUpdateCalculatorSettings = viewModel::updateCalculatorSettings,
                onApplyAdjustedToDeductions = viewModel::applyAdjusted401kToPaySettings,
                modifier = contentModifier
            )
        }
    }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            initial = uiState.reminderSettings,
            allEntries = uiState.allEntries,
            onDismiss = { showReminderDialog = false },
            onSave = { updated ->
                viewModel.updateReminderSettings { updated }
                showReminderDialog = false
            },
            onSendTestNow = { draft ->
                viewModel.updateReminderSettings { draft }
                viewModel.sendTestReminderNotification()
            }
        )
    }
}
