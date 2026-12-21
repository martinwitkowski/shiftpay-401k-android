package com.shiftpay.timetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftpay.timetracker.ui.screens.Calculator401kTab
import com.shiftpay.timetracker.ui.screens.DeductionsTab
import com.shiftpay.timetracker.ui.screens.TimeTrackerTab
import com.shiftpay.timetracker.ui.screens.YearProjectionTab
import com.shiftpay.timetracker.ui.theme.HeroCobaltEnd
import com.shiftpay.timetracker.ui.theme.HeroEmeraldStart
import com.shiftpay.timetracker.ui.theme.HeroTealMid
import com.shiftpay.timetracker.ui.theme.InvestIndigoEnd
import com.shiftpay.timetracker.ui.theme.InvestVioletStart
import com.shiftpay.timetracker.ui.theme.LocationBlue

private enum class AppTab(
    val title: String,
    val headerTitle: String,
    val subtitle: String,
    val icon: ImageVector
) {
    TIME_LOG("Shift Pay", "ShiftPay", "Shift & Income Tracker", Icons.Default.Schedule),
    YEAR_PROJECTION("Year", "Year Projection", "Annual Run-Rate & Tax Outlook", Icons.Default.BarChart),
    CALCULATOR_401K("Invest", "Invest & 401(k)", "Compound Growth Simulator", Icons.Default.Savings),
    SETTINGS("Settings", "Settings", "Rates, Taxes & Sync", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftPayApp(viewModel: ShiftPayViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeTabIndex = selectedTabIndex.coerceIn(0, AppTab.entries.lastIndex)
    val selectedTab = AppTab.entries[safeTabIndex]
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

    val badgeGradient = when (selectedTab) {
        AppTab.TIME_LOG -> listOf(HeroEmeraldStart, HeroTealMid, HeroCobaltEnd)
        AppTab.YEAR_PROJECTION -> listOf(HeroCobaltEnd, LocationBlue, HeroEmeraldStart)
        AppTab.CALCULATOR_401K -> listOf(InvestVioletStart, InvestIndigoEnd)
        AppTab.SETTINGS -> listOf(HeroCobaltEnd, LocationBlue)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Brush.linearGradient(badgeGradient)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = selectedTab.icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedTab.headerTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = selectedTab.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(Brush.horizontalGradient(badgeGradient))
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEachIndexed { index, tab ->
                        val isSelected = safeTabIndex == index
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = {
                                Text(
                                    text = tab.title,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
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
                onSelectProjectionYear = viewModel::selectProjectionYear,
                onStepPayrollPeriod = viewModel::stepPayrollPeriod,
                onResetPayrollToCurrent = viewModel::resetPayrollPeriodToCurrent,
                onFillRecurringForPayroll = viewModel::fillRecurringForActivePayroll,
                onSaveEntry = viewModel::upsertTimeEntry,
                onUpdateEntryQuickDetails = viewModel::updateEntryQuickDetails,
                onDeleteEntry = viewModel::deleteTimeEntry,
                modifier = contentModifier
            )
            AppTab.YEAR_PROJECTION -> YearProjectionTab(
                uiState = uiState,
                onSelectProjectionYear = viewModel::selectProjectionYear,
                onNavigateToShiftPay = { selectedTabIndex = AppTab.TIME_LOG.ordinal },
                onNavigateToInvest = { selectedTabIndex = AppTab.CALCULATOR_401K.ordinal },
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
                onUpsertCustomTax = viewModel::upsertCustomTax,
                onRemoveCustomTax = viewModel::removeCustomTax,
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
