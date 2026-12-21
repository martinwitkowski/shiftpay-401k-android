package com.shiftpay.timetracker.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.shiftpay.timetracker.data.AndroidBackupManager
import com.shiftpay.timetracker.domain.DetectedCustomTax
import com.shiftpay.timetracker.domain.DetectedOtherDeduction
import com.shiftpay.timetracker.domain.ParsedPaystubResult
import com.shiftpay.timetracker.domain.PaystubParser
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.CustomTax
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.FilingStatus
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.ReminderSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.scanner.CheckTextRecognizer
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import com.shiftpay.timetracker.ui.components.PayrollSettingsDialog
import com.shiftpay.timetracker.ui.components.RecurringShiftSettingsDialog
import com.shiftpay.timetracker.ui.components.ReminderSettingsDialog
import com.shiftpay.timetracker.ui.components.formatDaysSummary
import com.shiftpay.timetracker.ui.theme.HeroCobaltEnd
import com.shiftpay.timetracker.ui.theme.HeroEmeraldStart
import com.shiftpay.timetracker.ui.theme.HeroTealMid
import com.shiftpay.timetracker.ui.theme.IndigoTintDark
import com.shiftpay.timetracker.ui.theme.IndigoTintLight
import com.shiftpay.timetracker.ui.theme.LocationBlue
import com.shiftpay.timetracker.ui.theme.LocationBlueDark
import com.shiftpay.timetracker.ui.theme.OvertimeAmber
import com.shiftpay.timetracker.ui.theme.OvertimeAmberDark
import com.shiftpay.timetracker.ui.theme.OvertimeTintDark
import com.shiftpay.timetracker.ui.theme.OvertimeTintLight
import com.shiftpay.timetracker.ui.theme.RothPurple
import com.shiftpay.timetracker.ui.theme.RothPurpleDark
import com.shiftpay.timetracker.ui.theme.SkyTintDark
import com.shiftpay.timetracker.ui.theme.SkyTintLight
import com.shiftpay.timetracker.ui.theme.TaxIndigo
import com.shiftpay.timetracker.ui.theme.TaxIndigoDark
import com.shiftpay.timetracker.ui.theme.VioletTintDark
import com.shiftpay.timetracker.ui.theme.VioletTintLight
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeductionsTab(
    uiState: ShiftPayUiState,
    onUpdatePaySettings: ((PaySettings) -> PaySettings) -> Unit,
    onUpsertCustomTax: (CustomTax) -> Unit,
    onRemoveCustomTax: (String) -> Unit,
    onUpsertCustomDeduction: (CustomDeduction) -> Unit,
    onRemoveCustomDeduction: (String) -> Unit,
    onUpdatePayrollSettings: ((PayrollPeriodSettings) -> PayrollPeriodSettings) -> Unit,
    onUpdateRecurringSettings: (Boolean, (RecurringShiftSettings) -> RecurringShiftSettings) -> Unit,
    onFillRecurringForPayroll: () -> Unit,
    onUpdateReminderSettings: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onSendTestReminder: () -> Unit,
    onScanStarted: () -> Unit,
    onScannedTextReady: (String) -> Unit,
    onScanFailed: (String) -> Unit,
    onUpdateScannedGross: (Double?) -> Unit,
    onDismissScanResult: () -> Unit,
    onApplyScanResult: (
        ParsedPaystubResult,
        Boolean,
        Boolean,
        Boolean,
        Boolean,
        List<DetectedCustomTax>,
        List<DetectedOtherDeduction>
    ) -> Unit,
    onToggleAutoBackupOnChange: (Boolean) -> Unit,
    onToggleDailyBackup: (Boolean) -> Unit,
    onLinkBackupFile: (Uri) -> Unit,
    onBackupNow: () -> Unit,
    onPrepareShareCsv: ((Uri) -> Unit) -> Unit,
    onImportCsvBackup: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.paySettings
    val payroll = uiState.payrollPeriodSettings
    val recurring = uiState.recurringShiftSettings
    val reminder = uiState.reminderSettings
    val backup = uiState.backupSettings

    var showPasteDialog by remember { mutableStateOf(false) }
    var showCustomTaxDialog by remember { mutableStateOf(false) }
    var editingCustomTax by remember { mutableStateOf<CustomTax?>(null) }
    var showDeductionDialog by remember { mutableStateOf(false) }
    var editingDeduction by remember { mutableStateOf<CustomDeduction?>(null) }
    var showPayrollDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Collapsible sections so Settings stays clean & easy to navigate
    var expandRates by remember { mutableStateOf(false) }
    var expandTaxes by remember { mutableStateOf(false) }
    var expandUnionAndOther by remember { mutableStateOf(false) }
    var expand401k by remember { mutableStateOf(false) }
    var expandSchedule by remember { mutableStateOf(true) }
    var expandBackup by remember { mutableStateOf(false) }

    val createBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onLinkBackupFile(uri) }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportCsvBackup(uri) }

    fun scanImageUri(uri: Uri) {
        onScanStarted()
        scope.launch {
            runCatching { CheckTextRecognizer.recognizeTextFromUri(context, uri) }
                .onSuccess { text -> onScannedTextReady(text) }
                .onFailure { err -> onScanFailed(err.localizedMessage ?: "Failed to read check image.") }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) scanImageUri(uri)
    }

    fun launchCamera() {
        val uri = createTempScanUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else onScanFailed("Camera permission is needed to take a photo of your check. You can still pick from Gallery or paste text.")
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) scanImageUri(uri) }

    var regRateText by remember { mutableStateOf(Formatters.decimalInput(settings.regularHourlyRate)) }
    var otMultText by remember { mutableStateOf(Formatters.decimalInput(settings.overtimeMultiplier)) }
    var customOtText by remember { mutableStateOf(Formatters.decimalInput(settings.customOvertimeHourlyRate)) }
    var fedTaxText by remember { mutableStateOf(Formatters.decimalInput(settings.federalTaxValue)) }
    var stateTaxText by remember { mutableStateOf(Formatters.decimalInput(settings.stateTaxValue)) }
    var localTaxText by remember { mutableStateOf(Formatters.decimalInput(settings.localTaxValue)) }
    var extraFedText by remember { mutableStateOf(Formatters.decimalInput(settings.extraFederalWithholding)) }
    var extraStateText by remember { mutableStateOf(Formatters.decimalInput(settings.extraStateWithholding)) }
    var unionDuesText by remember { mutableStateOf(Formatters.decimalInput(settings.unionDuesValue)) }
    var trad401kText by remember { mutableStateOf(Formatters.decimalInput(settings.traditional401kPercent)) }
    var roth401kText by remember { mutableStateOf(Formatters.decimalInput(settings.roth401kPercent)) }

    LaunchedEffect(
        settings.regularHourlyRate,
        settings.overtimeMultiplier,
        settings.customOvertimeHourlyRate,
        settings.federalTaxValue,
        settings.stateTaxValue,
        settings.localTaxValue,
        settings.extraFederalWithholding,
        settings.extraStateWithholding,
        settings.unionDuesValue,
        settings.traditional401kPercent,
        settings.roth401kPercent
    ) {
        if (regRateText.toDoubleOrNull() != settings.regularHourlyRate) regRateText = Formatters.decimalInput(settings.regularHourlyRate)
        if (otMultText.toDoubleOrNull() != settings.overtimeMultiplier) otMultText = Formatters.decimalInput(settings.overtimeMultiplier)
        if (customOtText.toDoubleOrNull() != settings.customOvertimeHourlyRate) customOtText = Formatters.decimalInput(settings.customOvertimeHourlyRate)
        if (fedTaxText.toDoubleOrNull() != settings.federalTaxValue) fedTaxText = Formatters.decimalInput(settings.federalTaxValue)
        if (stateTaxText.toDoubleOrNull() != settings.stateTaxValue) stateTaxText = Formatters.decimalInput(settings.stateTaxValue)
        if (localTaxText.toDoubleOrNull() != settings.localTaxValue) localTaxText = Formatters.decimalInput(settings.localTaxValue)
        if (extraFedText.toDoubleOrNull() != settings.extraFederalWithholding) extraFedText = Formatters.decimalInput(settings.extraFederalWithholding)
        if (extraStateText.toDoubleOrNull() != settings.extraStateWithholding) extraStateText = Formatters.decimalInput(settings.extraStateWithholding)
        if (unionDuesText.toDoubleOrNull() != settings.unionDuesValue) unionDuesText = Formatters.decimalInput(settings.unionDuesValue)
        if (trad401kText.toDoubleOrNull() != settings.traditional401kPercent) trad401kText = Formatters.decimalInput(settings.traditional401kPercent)
        if (roth401kText.toDoubleOrNull() != settings.roth401kPercent) roth401kText = Formatters.decimalInput(settings.roth401kPercent)
    }

    val darkTheme = isSystemInDarkTheme()
    val taxIndigoTint = if (darkTheme) IndigoTintDark else IndigoTintLight
    val taxIndigoIcon = if (darkTheme) TaxIndigoDark else TaxIndigo
    val unionAmberTint = if (darkTheme) OvertimeTintDark else OvertimeTintLight
    val unionAmberIcon = if (darkTheme) OvertimeAmberDark else OvertimeAmber
    val k401VioletTint = if (darkTheme) VioletTintDark else VioletTintLight
    val k401VioletIcon = if (darkTheme) RothPurpleDark else RothPurple
    val backupSkyTint = if (darkTheme) SkyTintDark else SkyTintLight
    val backupSkyIcon = if (darkTheme) LocationBlueDark else LocationBlue

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Scan Paycheck / Paystub Hero Card with Vibrant Gradient
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = HeroEmeraldStart),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(HeroEmeraldStart, HeroTealMid, HeroCobaltEnd)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Scan Paycheck / Paystub",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Auto-fills rates, ALL taxes, Union Dues, 401(k) & custom deductions",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (uiState.isScanningCheck) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Reading check with on-device OCR...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = HeroEmeraldStart
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        TextButton(
                            onClick = { showPasteDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Paste Digital Stub or Try NY Union Sample",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    uiState.scanError?.let { errorMsg ->
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Work Schedule, Payroll Cutoff & Daily Reminder Card (Cobalt badge)
        item {
            val payrollSummary = when (payroll.cycleType) {
                PayrollCycleType.CUSTOM_RANGE -> "Custom Dates"
                PayrollCycleType.BI_WEEKLY -> "Bi-Weekly · ${Formatters.dayOfWeekShort(payroll.endDayOfWeek)} ${Formatters.formatTimeOfDay(payroll.cutoffHour, payroll.cutoffMinute)}"
                PayrollCycleType.WEEKLY -> "Weekly · ${Formatters.dayOfWeekShort(payroll.endDayOfWeek)} ${Formatters.formatTimeOfDay(payroll.cutoffHour, payroll.cutoffMinute)}"
            }
            val recurringSummary = if (recurring.enabled) {
                "${formatDaysSummary(recurring.daysOfWeek)} · ${Formatters.hours(recurring.straightHours)}/day"
            } else {
                "Off"
            }
            val reminderSummary = if (reminder.enabled) {
                "Daily at ${Formatters.formatTimeOfDay(reminder.hour, reminder.minute)}"
            } else {
                "Off"
            }

            CollapsibleSectionCard(
                title = "Schedule & Reminders",
                subtitle = "$payrollSummary · Reminder: $reminderSummary",
                icon = Icons.Default.CalendarMonth,
                badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                badgeIconColor = MaterialTheme.colorScheme.secondary,
                expanded = expandSchedule,
                onToggle = { expandSchedule = !expandSchedule }
            ) {
                SettingsActionRow(
                    icon = Icons.Default.CalendarMonth,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = "Payroll Period Start & End",
                    subtitle = payrollSummary,
                    onClick = { showPayrollDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsActionRow(
                    icon = Icons.Default.Repeat,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Recurring Weekly Shifts",
                    subtitle = recurringSummary,
                    trailingActionLabel = if (recurring.enabled) "Fill Week" else null,
                    onTrailingAction = onFillRecurringForPayroll,
                    onClick = { showRecurringDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                SettingsActionRow(
                    icon = Icons.Default.NotificationsActive,
                    iconTint = unionAmberIcon,
                    title = "Daily Overtime Reminder",
                    subtitle = reminderSummary,
                    onClick = { showReminderDialog = true }
                )
            }
        }

        // 3. Hourly Pay Rates Card (Emerald badge)
        item {
            CollapsibleSectionCard(
                title = "Hourly Pay Rates",
                subtitle = "${Formatters.currency(settings.regularHourlyRate)}/hr · OT ${Formatters.currency(settings.effectiveOvertimeRate)}/hr",
                icon = Icons.Default.AttachMoney,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeIconColor = MaterialTheme.colorScheme.primary,
                expanded = expandRates,
                onToggle = { expandRates = !expandRates }
            ) {
                OutlinedTextField(
                    value = regRateText,
                    onValueChange = { input ->
                        regRateText = input
                        input.toDoubleOrNull()?.let { parsed ->
                            if (parsed >= 0.0) {
                                onUpdatePaySettings { current ->
                                    current.copy(
                                        regularHourlyRate = parsed,
                                        customOvertimeHourlyRate = if (!current.useCustomOvertimeRate) {
                                            parsed * current.overtimeMultiplier
                                        } else current.customOvertimeHourlyRate
                                    )
                                }
                            }
                        }
                    },
                    label = { Text("Regular Hourly Rate (Straight Time)") },
                    prefix = { Text("$") },
                    suffix = { Text("/hr") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enter custom overtime rate directly", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (settings.useCustomOvertimeRate) "Using manual OT hourly rate"
                            else "Auto-calculated at ${Formatters.decimalInput(settings.overtimeMultiplier)}x regular rate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.useCustomOvertimeRate,
                        onCheckedChange = { useCustom ->
                            onUpdatePaySettings { current ->
                                current.copy(
                                    useCustomOvertimeRate = useCustom,
                                    customOvertimeHourlyRate = if (useCustom) current.effectiveOvertimeRate else current.customOvertimeHourlyRate
                                )
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (settings.useCustomOvertimeRate) {
                    OutlinedTextField(
                        value = customOtText,
                        onValueChange = { input ->
                            customOtText = input
                            input.toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) onUpdatePaySettings { it.copy(customOvertimeHourlyRate = parsed) }
                            }
                        },
                        label = { Text("Overtime Hourly Rate") },
                        prefix = { Text("$") },
                        suffix = { Text("/hr") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = otMultText,
                        onValueChange = { input ->
                            otMultText = input
                            input.toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) {
                                    onUpdatePaySettings {
                                        it.copy(
                                            overtimeMultiplier = parsed,
                                            customOvertimeHourlyRate = it.regularHourlyRate * parsed
                                        )
                                    }
                                }
                            }
                        },
                        label = { Text("Overtime Multiplier (default 1.5x)") },
                        suffix = { Text("x") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1.5, 2.0).forEach { mult ->
                            AssistChip(
                                onClick = {
                                    otMultText = Formatters.decimalInput(mult)
                                    onUpdatePaySettings {
                                        it.copy(
                                            overtimeMultiplier = mult,
                                            customOvertimeHourlyRate = it.regularHourlyRate * mult
                                        )
                                    }
                                },
                                label = { Text("${Formatters.decimalInput(mult)}x") }
                            )
                        }
                    }
                }
            }
        }

        // 4. Federal & New York Taxes Card
        item {
            val customTaxSuffix = if (settings.customTaxes.isNotEmpty()) {
                " · +${settings.customTaxes.size} custom"
            } else ""
            val taxSummary = if (settings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL) {
                "NY + Fed Brackets · ${settings.filingStatus.label} · ${settings.nyLocalTaxType.label}$customTaxSuffix"
            } else {
                "Flat · Fed ${Formatters.percent(settings.federalTaxValue)} · NY ${Formatters.percent(settings.stateTaxValue)}$customTaxSuffix"
            }

            CollapsibleSectionCard(
                title = "Federal & New York Taxes",
                subtitle = taxSummary,
                icon = Icons.Default.AccountBalance,
                badgeContainerColor = taxIndigoTint,
                badgeIconColor = taxIndigoIcon,
                expanded = expandTaxes,
                onToggle = { expandTaxes = !expandTaxes }
            ) {
                val modeOptions = listOf(
                    TaxCalculationMode.PROGRESSIVE_NY_FEDERAL to "NY + Fed Brackets",
                    TaxCalculationMode.FLAT_CUSTOM to "Flat Rates"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modeOptions.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, modeOptions.size),
                            selected = settings.taxCalculationMode == mode,
                            onClick = { onUpdatePaySettings { it.copy(taxCalculationMode = mode) } },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (settings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Uses 2026 IRS Federal + NY State progressive payroll withholding tables. Working overtime automatically scales your tax bracket on that check.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Tax Filing Status", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    val filingShortLabels = listOf(
                        FilingStatus.SINGLE to "Single",
                        FilingStatus.MARRIED_JOINT to "Married",
                        FilingStatus.HEAD_OF_HOUSEHOLD to "Head"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        filingShortLabels.forEachIndexed { idx, (status, label) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(idx, filingShortLabels.size),
                                selected = settings.filingStatus == status,
                                onClick = { onUpdatePaySettings { it.copy(filingStatus = status) } },
                                label = { Text(label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("New York Local Tax", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NyLocalTaxType.entries.forEach { localType ->
                            FilterChip(
                                selected = settings.nyLocalTaxType == localType,
                                onClick = { onUpdatePaySettings { it.copy(nyLocalTaxType = localType) } },
                                label = { Text(localType.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (settings.nyLocalTaxType == NyLocalTaxType.CUSTOM_LOCAL) {
                        Spacer(Modifier.height(8.dp))
                        TaxInputRow(
                            label = "Custom Local Tax",
                            valueText = localTaxText,
                            mode = settings.localTaxMode,
                            onValueChange = { input ->
                                localTaxText = input
                                input.toDoubleOrNull()?.let { v ->
                                    if (v >= 0.0) onUpdatePaySettings { it.copy(localTaxValue = v) }
                                }
                            },
                            onModeChange = { m -> onUpdatePaySettings { it.copy(localTaxMode = m) } }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = extraFedText,
                            onValueChange = { input ->
                                extraFedText = input
                                input.toDoubleOrNull()?.let { v ->
                                    if (v >= 0.0) onUpdatePaySettings { it.copy(extraFederalWithholding = v) }
                                }
                            },
                            label = { Text("Extra Fed $") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = extraStateText,
                            onValueChange = { input ->
                                extraStateText = input
                                input.toDoubleOrNull()?.let { v ->
                                    if (v >= 0.0) onUpdatePaySettings { it.copy(extraStateWithholding = v) }
                                }
                            },
                            label = { Text("Extra NY $") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    TaxInputRow(
                        label = "Federal Income Tax",
                        valueText = fedTaxText,
                        mode = settings.federalTaxMode,
                        onValueChange = { input ->
                            fedTaxText = input
                            input.toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) onUpdatePaySettings { it.copy(federalTaxValue = parsed) }
                            }
                        },
                        onModeChange = { newMode -> onUpdatePaySettings { it.copy(federalTaxMode = newMode) } }
                    )

                    Spacer(Modifier.height(10.dp))

                    TaxInputRow(
                        label = "NY State Income Tax",
                        valueText = stateTaxText,
                        mode = settings.stateTaxMode,
                        onValueChange = { input ->
                            stateTaxText = input
                            input.toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) onUpdatePaySettings { it.copy(stateTaxValue = parsed) }
                            }
                        },
                        onModeChange = { newMode -> onUpdatePaySettings { it.copy(stateTaxMode = newMode) } }
                    )

                    Spacer(Modifier.height(10.dp))

                    TaxInputRow(
                        label = "Local / NYC Tax",
                        valueText = localTaxText,
                        mode = settings.localTaxMode,
                        onValueChange = { input ->
                            localTaxText = input
                            input.toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) onUpdatePaySettings { it.copy(localTaxValue = parsed) }
                            }
                        },
                        onModeChange = { newMode -> onUpdatePaySettings { it.copy(localTaxMode = newMode) } }
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("FICA (Social Security 6.2% + Medicare 1.45%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("2026 OASDI wage base: $184,500", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.includeFicaTaxes, onCheckedChange = { c -> onUpdatePaySettings { it.copy(includeFicaTaxes = c) } })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NY Statutory (PFL 0.432% + SDI/DBL)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("2026 NY Paid Family Leave & Disability", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.includeNyStatutoryTaxes, onCheckedChange = { c -> onUpdatePaySettings { it.copy(includeNyStatutoryTaxes = c) } })
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Additional Custom Tax Lines",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        editingCustomTax = null
                        showCustomTaxDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Tax", maxLines = 1, softWrap = false)
                    }
                }

                if (settings.customTaxes.isEmpty()) {
                    Text(
                        text = "No extra tax lines yet. Scan a paystub or tap + Add Tax for NY SUI, NJ State Tax, City/Local Tax, Additional Medicare, Transit/MCTMT, etc.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        settings.customTaxes.forEach { tax ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingCustomTax = tax
                                        showCustomTaxDialog = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tax.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val amountStr = when {
                                            tax.mode == DeductionMode.FIXED_AMOUNT ->
                                                "${Formatters.currency(tax.value)} / check"
                                            tax.appliesToTaxableWages ->
                                                "${Formatters.percent(tax.value)} of taxable"
                                            else ->
                                                "${Formatters.percent(tax.value)} of gross"
                                        }
                                        Text(
                                            text = "$amountStr · Tap to edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingCustomTax = tax
                                                showCustomTaxDialog = true
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit ${tax.name}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveCustomTax(tax.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Remove ${tax.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Spacer(Modifier.height(10.dp))
                Text("Paycheck Frequency", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(52 to "Weekly", 26 to "Bi-Weekly", 24 to "2x/Month", 12 to "Monthly").forEach { (periods, label) ->
                        FilterChip(
                            selected = settings.payPeriodsPerYear == periods,
                            onClick = { onUpdatePaySettings { it.copy(payPeriodsPerYear = periods) } },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }

        // 5. Union Dues & Other Deductions (HRA, Medical, etc.) Card
        item {
            val unionSummary = if (settings.unionDuesValue > 0.0) {
                val uStr = if (settings.unionDuesMode == DeductionMode.PERCENTAGE) Formatters.percent(settings.unionDuesValue) else Formatters.currency(settings.unionDuesValue)
                "Union: $uStr"
            } else {
                "Union: None"
            }
            val customCount = settings.customDeductions.size
            val customSummary = if (customCount > 0) "$customCount custom" else "No custom"

            CollapsibleSectionCard(
                title = "Union Dues & Other Deductions",
                subtitle = "$unionSummary · $customSummary (HRA, etc.)",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                badgeContainerColor = unionAmberTint,
                badgeIconColor = unionAmberIcon,
                expanded = expandUnionAndOther,
                onToggle = { expandUnionAndOther = !expandUnionAndOther }
            ) {
                TaxInputRow(
                    label = "Union Dues",
                    valueText = unionDuesText,
                    mode = settings.unionDuesMode,
                    onValueChange = { input ->
                        unionDuesText = input
                        input.toDoubleOrNull()?.let { parsed ->
                            if (parsed >= 0.0) onUpdatePaySettings { it.copy(unionDuesValue = parsed) }
                        }
                    },
                    onModeChange = { m -> onUpdatePaySettings { it.copy(unionDuesMode = m) } }
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Additional Deductions (HRA, etc.)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        editingDeduction = null
                        showDeductionDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                if (settings.customDeductions.isEmpty()) {
                    Text(
                        text = "No extra deductions yet. Scan a check or tap + Add for HRA, Medical, Dental, Annuity, Vacation Fund, etc.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        settings.customDeductions.forEach { ded ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingDeduction = ded
                                        showDeductionDialog = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ded.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val amountStr = if (ded.mode == DeductionMode.PERCENTAGE) {
                                            "${Formatters.percent(ded.value)} of gross"
                                        } else {
                                            "${Formatters.currency(ded.value)} / check"
                                        }
                                        val taxLabel = if (ded.isPreTax) "Pre-tax" else "Post-tax"
                                        Text(
                                            text = "$amountStr · $taxLabel · Tap to edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingDeduction = ded
                                                showDeductionDialog = true
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit ${ded.name}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onRemoveCustomDeduction(ded.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${ded.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. 401(k) Deduction Card (Traditional / Roth / Split)
        item {
            val k401Summary = when (settings.contribution401kType) {
                Contribution401kType.TRADITIONAL -> "Traditional ${Formatters.percent(settings.activeTraditional401kPercent)} (pre-tax)"
                Contribution401kType.ROTH -> "Roth ${Formatters.percent(settings.activeRoth401kPercent)} (post-tax)"
                Contribution401kType.SPLIT -> "Split ${Formatters.percent(settings.totalActive401kPercent)} (${Formatters.percent(settings.activeTraditional401kPercent)} Trad / ${Formatters.percent(settings.activeRoth401kPercent)} Roth)"
            }

            CollapsibleSectionCard(
                title = "401(k) Deduction",
                subtitle = k401Summary,
                icon = Icons.Default.Savings,
                badgeContainerColor = k401VioletTint,
                badgeIconColor = k401VioletIcon,
                expanded = expand401k,
                onToggle = { expand401k = !expand401k }
            ) {
                val options = listOf(
                    Contribution401kType.TRADITIONAL to "Trad",
                    Contribution401kType.ROTH to "Roth",
                    Contribution401kType.SPLIT to "Split"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, (type, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                            selected = settings.contribution401kType == type,
                            onClick = {
                                onUpdatePaySettings { current ->
                                    val updated = current.copy(contribution401kType = type)
                                    when (type) {
                                        Contribution401kType.ROTH -> if (updated.roth401kPercent == 0.0 && updated.traditional401kPercent > 0.0) {
                                            updated.copy(roth401kPercent = updated.traditional401kPercent)
                                        } else updated
                                        Contribution401kType.TRADITIONAL -> if (updated.traditional401kPercent == 0.0 && updated.roth401kPercent > 0.0) {
                                            updated.copy(traditional401kPercent = updated.roth401kPercent)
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

                AnimatedVisibility(
                    visible = settings.contribution401kType == Contribution401kType.TRADITIONAL ||
                        settings.contribution401kType == Contribution401kType.SPLIT
                ) {
                    Column {
                        OutlinedTextField(
                            value = trad401kText,
                            onValueChange = { input ->
                                trad401kText = input
                                input.toDoubleOrNull()?.let { parsed ->
                                    onUpdatePaySettings { it.copy(traditional401kPercent = parsed.coerceIn(0.0, 100.0)) }
                                }
                            },
                            label = { Text("Traditional 401(k) (Pre-Tax)") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3.0, 6.0, 10.0, 15.0).forEach { pct ->
                                AssistChip(
                                    onClick = {
                                        trad401kText = Formatters.decimalInput(pct)
                                        onUpdatePaySettings { it.copy(traditional401kPercent = pct) }
                                    },
                                    label = { Text("${pct.toInt()}%") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                AnimatedVisibility(
                    visible = settings.contribution401kType == Contribution401kType.ROTH ||
                        settings.contribution401kType == Contribution401kType.SPLIT
                ) {
                    Column {
                        OutlinedTextField(
                            value = roth401kText,
                            onValueChange = { input ->
                                roth401kText = input
                                input.toDoubleOrNull()?.let { parsed ->
                                    onUpdatePaySettings { it.copy(roth401kPercent = parsed.coerceIn(0.0, 100.0)) }
                                }
                            },
                            label = { Text("Roth 401(k) (Post-Tax)") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3.0, 6.0, 10.0, 15.0).forEach { pct ->
                                AssistChip(
                                    onClick = {
                                        roth401kText = Formatters.decimalInput(pct)
                                        onUpdatePaySettings { it.copy(roth401kPercent = pct) }
                                    },
                                    label = { Text("${pct.toInt()}%") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Backup & Spreadsheet Sync (CSV — Excel & Google Sheets)
        item {
            val backupSubtitle = backup.lastBackupTimestampMs?.let {
                "Last synced ${Formatters.formatTimestamp(it)}"
            } ?: "Auto-backup ${if (backup.autoBackupOnChange) "ON" else "OFF"} · Excel/Sheets CSV"

            CollapsibleSectionCard(
                title = "Backup & Spreadsheet Sync (CSV)",
                subtitle = backupSubtitle,
                icon = Icons.Default.CloudUpload,
                badgeContainerColor = backupSkyTint,
                badgeIconColor = backupSkyIcon,
                expanded = expandBackup,
                onToggle = { expandBackup = !expandBackup }
            ) {
                Text(
                    text = "Saves an Excel & Google Sheets-ready CSV with all daily hours, pay rates, Federal/NY taxes, union dues, HRA, 401(k) deductions, and net pay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val linkedLabel = when {
                            backup.persistentUriSupported && backup.linkedDisplayName != null ->
                                "Auto-sync file: ${backup.linkedDisplayName} (+ Documents/ShiftPay)"
                            backup.linkedDisplayName != null ->
                                "Last Drive save: ${backup.linkedDisplayName} (Documents/ShiftPay auto-updates)"
                            else ->
                                "Local auto-copy: Documents/ShiftPay/ShiftPay_Backup.csv"
                        }
                        Text(linkedLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        val lastTimeText = backup.lastBackupTimestampMs?.let {
                            "Last backed up: ${Formatters.formatTimestamp(it)} (${uiState.allEntries.size} shifts)"
                        } ?: "Not backed up yet (${uiState.allEntries.size} shifts logged)"
                        Text(lastTimeText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        backup.lastBackupSummary?.let { summary ->
                            Text(summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-backup on every change", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Updates CSV automatically when you log or edit shifts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = backup.autoBackupOnChange, onCheckedChange = onToggleAutoBackupOnChange)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily background backup (24h)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Refreshes your CSV backup once per day automatically", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = backup.dailyBackupEnabled, onCheckedChange = onToggleDailyBackup)
                }

                Spacer(Modifier.height(12.dp))

                if (uiState.isBackingUp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Updating CSV backup...", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Button(
                        onClick = { createBackupDocLauncher.launch(AndroidBackupManager.DEFAULT_BACKUP_FILENAME) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save / Link in Google Drive or Files", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBackupNow,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Back Up", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                onPrepareShareCsv { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "ShiftPay Backup CSV")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Send CSV to Google Drive, Sheets, or Excel")
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share CSV", maxLines = 1, softWrap = false)
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    TextButton(
                        onClick = {
                            importCsvLauncher.launch(
                                arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain", "*/*")
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import / Restore Shifts from CSV")
                    }
                }
            }
        }
    }

    if (showPayrollDialog) {
        PayrollSettingsDialog(
            initial = payroll,
            onDismiss = { showPayrollDialog = false },
            onSave = { updated ->
                onUpdatePayrollSettings { updated }
                showPayrollDialog = false
            }
        )
    }

    if (showRecurringDialog) {
        RecurringShiftSettingsDialog(
            initial = recurring,
            onDismiss = { showRecurringDialog = false },
            onSave = { updated ->
                onUpdateRecurringSettings(true) { updated }
                showRecurringDialog = false
            }
        )
    }

    if (showReminderDialog) {
        ReminderSettingsDialog(
            initial = reminder,
            allEntries = uiState.allEntries,
            onDismiss = { showReminderDialog = false },
            onSave = { updated ->
                onUpdateReminderSettings { updated }
                showReminderDialog = false
            },
            onSendTestNow = { draft ->
                onUpdateReminderSettings { draft }
                onSendTestReminder()
            }
        )
    }

    if (showCustomTaxDialog) {
        CustomTaxEditorDialog(
            initial = editingCustomTax,
            onDismiss = { showCustomTaxDialog = false },
            onSave = { tax ->
                onUpsertCustomTax(tax)
                showCustomTaxDialog = false
            }
        )
    }

    if (showDeductionDialog) {
        CustomDeductionEditorDialog(
            initial = editingDeduction,
            onDismiss = { showDeductionDialog = false },
            onSave = { ded ->
                onUpsertCustomDeduction(ded)
                showDeductionDialog = false
            }
        )
    }

    if (showPasteDialog) {
        PastePaystubDialog(
            onDismiss = { showPasteDialog = false },
            onParse = { text ->
                showPasteDialog = false
                onScannedTextReady(text)
            }
        )
    }

    uiState.scannedPaystub?.let { parsed ->
        PaystubReviewDialog(
            result = parsed,
            onGrossChanged = onUpdateScannedGross,
            onDismiss = onDismissScanResult,
            onApply = { applyRates, useProgressive, usePercentages, includeGap, reviewedTaxes, reviewedDeds ->
                onApplyScanResult(
                    parsed,
                    applyRates,
                    useProgressive,
                    usePercentages,
                    includeGap,
                    reviewedTaxes,
                    reviewedDeds
                )
            }
        )
    }
}

@Composable
private fun CollapsibleSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeContainerColor: Color,
    badgeIconColor: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) badgeIconColor.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 2.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeIconColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = if (expanded) badgeIconColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingActionLabel != null && onTrailingAction != null) {
            TextButton(
                onClick = onTrailingAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(trailingActionLabel, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        } else {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private enum class CustomTaxModeOption(val label: String) {
    PERCENT_GROSS("% of Gross"),
    PERCENT_TAXABLE("% of Taxable"),
    FIXED_DOLLAR("\$ Fixed")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CustomTaxEditorDialog(
    initial: CustomTax?,
    onDismiss: () -> Unit,
    onSave: (CustomTax) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var valueText by remember(initial?.id) {
        mutableStateOf(initial?.let { Formatters.decimalInput(it.value) } ?: "")
    }
    var selectedOption by remember(initial?.id) {
        mutableStateOf(
            when {
                initial == null -> CustomTaxModeOption.PERCENT_GROSS
                initial.mode == DeductionMode.FIXED_AMOUNT -> CustomTaxModeOption.FIXED_DOLLAR
                initial.appliesToTaxableWages -> CustomTaxModeOption.PERCENT_TAXABLE
                else -> CustomTaxModeOption.PERCENT_GROSS
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Custom Tax Line" else "Edit Custom Tax") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "NY SUI" to CustomTaxModeOption.PERCENT_GROSS,
                            "NJ State Tax" to CustomTaxModeOption.PERCENT_TAXABLE,
                            "City / Local Tax" to CustomTaxModeOption.PERCENT_TAXABLE,
                            "Additional Medicare" to CustomTaxModeOption.PERCENT_GROSS,
                            "Transit / MCTMT" to CustomTaxModeOption.PERCENT_GROSS
                        ).forEach { (presetName, presetMode) ->
                            AssistChip(
                                onClick = {
                                    name = presetName
                                    selectedOption = presetMode
                                },
                                label = { Text(presetName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tax Name") },
                    placeholder = { Text("e.g. NY SUI, NJ State Tax, Transit Tax") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val isFixed = selectedOption == CustomTaxModeOption.FIXED_DOLLAR
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = {
                        Text(
                            when (selectedOption) {
                                CustomTaxModeOption.PERCENT_GROSS -> "Percentage of Gross Pay"
                                CustomTaxModeOption.PERCENT_TAXABLE -> "Percentage of Taxable Wages"
                                CustomTaxModeOption.FIXED_DOLLAR -> "Fixed Dollar Amount"
                            }
                        )
                    },
                    prefix = if (isFixed) ({ Text("$") }) else null,
                    suffix = if (!isFixed) ({ Text("%") }) else ({ Text("/check") }),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    CustomTaxModeOption.entries.forEachIndexed { idx, option ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, CustomTaxModeOption.entries.size),
                            selected = selectedOption == option,
                            onClick = { selectedOption = option },
                            label = {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                Text(
                    text = when (selectedOption) {
                        CustomTaxModeOption.PERCENT_GROSS ->
                            "Calculated as a percentage of total gross paycheck."
                        CustomTaxModeOption.PERCENT_TAXABLE ->
                            "Calculated on income-taxable wages (gross minus Traditional 401(k) & pre-tax deductions)."
                        CustomTaxModeOption.FIXED_DOLLAR ->
                            "Flat dollar amount deducted per paycheck."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            val numeric = valueText.toDoubleOrNull()
            Button(
                enabled = name.isNotBlank() && numeric != null && numeric >= 0.0,
                onClick = {
                    val resolvedMode = if (selectedOption == CustomTaxModeOption.FIXED_DOLLAR) {
                        DeductionMode.FIXED_AMOUNT
                    } else {
                        DeductionMode.PERCENTAGE
                    }
                    val appliesToTaxable = selectedOption == CustomTaxModeOption.PERCENT_TAXABLE
                    val saved = (initial ?: CustomTax(name = name.trim(), value = numeric!!)).copy(
                        name = name.trim(),
                        value = numeric!!,
                        mode = resolvedMode,
                        appliesToTaxableWages = appliesToTaxable
                    )
                    onSave(saved)
                }
            ) {
                Text(if (initial == null) "Add Tax" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CustomDeductionEditorDialog(
    initial: CustomDeduction?,
    onDismiss: () -> Unit,
    onSave: (CustomDeduction) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var valueText by remember(initial?.id) {
        mutableStateOf(initial?.let { Formatters.decimalInput(it.value) } ?: "")
    }
    var mode by remember(initial?.id) { mutableStateOf(initial?.mode ?: DeductionMode.PERCENTAGE) }
    var isPreTax by remember(initial?.id) { mutableStateOf(initial?.isPreTax ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Paycheck Deduction" else "Edit Deduction") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "HRA Deduction" to true,
                            "Health / Medical" to true,
                            "Dental" to true,
                            "Vision" to true,
                            "Annuity Fund" to false,
                            "Vacation Fund" to false,
                            "401(k) Loan" to false,
                            "Apprentice / Ed Fund" to false
                        ).forEach { (presetName, presetPreTax) ->
                            AssistChip(
                                onClick = {
                                    name = presetName
                                    isPreTax = presetPreTax
                                },
                                label = { Text(presetName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Deduction Name") },
                    placeholder = { Text("e.g. HRA, Health Insurance, Annuity, 401k Loan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                TaxInputRow(
                    label = if (mode == DeductionMode.PERCENTAGE) "Percentage of Gross" else "Fixed Dollar Amount",
                    valueText = valueText,
                    mode = mode,
                    onValueChange = { valueText = it },
                    onModeChange = { mode = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pre-tax deduction", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "ON for HRA, Medical, Dental, Vision, HSA/FSA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isPreTax, onCheckedChange = { isPreTax = it })
                }
            }
        },
        confirmButton = {
            val numeric = valueText.toDoubleOrNull()
            Button(
                enabled = name.isNotBlank() && numeric != null && numeric >= 0.0,
                onClick = {
                    val saved = (initial ?: CustomDeduction(name = name.trim(), value = numeric!!)).copy(
                        name = name.trim(),
                        value = numeric!!,
                        mode = mode,
                        isPreTax = isPreTax
                    )
                    onSave(saved)
                }
            ) {
                Text(if (initial == null) "Add Deduction" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaxInputRow(
    label: String,
    valueText: String,
    mode: DeductionMode,
    onValueChange: (String) -> Unit,
    onModeChange: (DeductionMode) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = valueText,
            onValueChange = onValueChange,
            label = { Text(label) },
            prefix = if (mode == DeductionMode.FIXED_AMOUNT) ({ Text("$") }) else null,
            suffix = if (mode == DeductionMode.PERCENTAGE) ({ Text("% of gross") }) else ({ Text("/check") }),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                selected = mode == DeductionMode.PERCENTAGE,
                onClick = { onModeChange(DeductionMode.PERCENTAGE) },
                label = { Text("% of Gross", maxLines = 1, softWrap = false) }
            )
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                selected = mode == DeductionMode.FIXED_AMOUNT,
                onClick = { onModeChange(DeductionMode.FIXED_AMOUNT) },
                label = { Text("$ Fixed / Check", maxLines = 1, softWrap = false) }
            )
        }
    }
}

@Composable
private fun PastePaystubDialog(
    onDismiss: () -> Unit,
    onParse: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste Paystub Text") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste text copied from a digital paycheck/PDF, or load a NY union sample paystub to test full automatic detection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Gross Pay 1,848.00\nFederal Income Tax -225.80\nNY State Tax -84.10\nUnion Dues -46.20") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                AssistChip(
                    onClick = { text = PaystubParser.SAMPLE_PAYSTUB_TEXT },
                    label = { Text("Load NY Union Sample Stub") }
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onParse(text) }) {
                Text("Calculate Deductions", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PaystubReviewDialog(
    result: ParsedPaystubResult,
    onGrossChanged: (Double?) -> Unit,
    onDismiss: () -> Unit,
    onApply: (
        applyHourlyRates: Boolean,
        useProgressiveBrackets: Boolean,
        usePercentages: Boolean,
        includeGap: Boolean,
        reviewedCustomTaxes: List<DetectedCustomTax>,
        reviewedCustomDeductions: List<DetectedOtherDeduction>
    ) -> Unit
) {
    var grossText by remember(result.rawText) {
        mutableStateOf(result.grossPay?.let { Formatters.decimalInput(it) } ?: "")
    }
    var reviewedCustomTaxes by remember(result.rawText) { mutableStateOf(result.customTaxes) }
    var reviewedCustomDeductions by remember(result.rawText) { mutableStateOf(result.otherDeductions) }
    var applyRates by remember(result.rawText) {
        mutableStateOf(result.regularHourlyRate != null || result.overtimeHourlyRate != null)
    }
    var useProgressiveBrackets by remember(result.rawText) { mutableStateOf(true) }
    var usePercentages by remember(result.rawText) { mutableStateOf(result.grossPay != null) }
    var includeGap by remember(result.rawText) { mutableStateOf(result.unaccountedDeductionAmount != null) }
    var showRawText by remember(result.rawText) { mutableStateOf(false) }

    // Inline editors for adding/editing custom taxes & custom deductions directly in review
    var showAddTaxInReview by remember { mutableStateOf(false) }
    var editingReviewTaxIndex by remember { mutableStateOf<Int?>(null) }
    var showAddDedInReview by remember { mutableStateOf(false) }
    var editingReviewDedIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(result.grossPay) {
        if (result.grossPay != null && !usePercentages) usePercentages = true
    }

    val gross = result.grossPay?.takeIf { it > 0.0 }
    val preTaxSum = reviewedCustomDeductions.filter { it.isPreTax }.sumOf { it.amount }
    val incomeTaxable = gross?.let { (it - (result.traditional401kAmount ?: 0.0) - preTaxSum).coerceAtLeast(1.0) }

    val standardTotal = listOfNotNull(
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
    ).sum()
    val allTaxesAndDeductions = standardTotal +
        reviewedCustomTaxes.sumOf { it.amount } +
        reviewedCustomDeductions.sumOf { it.amount }
    val estNet = gross?.let { (it - allTaxesAndDeductions).coerceAtLeast(0.0) }
    val liveGap = if (gross != null && result.netPay != null && result.netPay > 0.0 && gross > result.netPay) {
        val diff = (gross - result.netPay) - allTaxesAndDeductions
        if (diff > 1.50) round(diff * 100.0) / 100.0 else null
    } else null
    val liveGapPercent = if (gross != null && liveGap != null) {
        round((liveGap / gross) * 10000.0) / 100.0
    } else null

    val hasAnyItems = result.hasAnyDeductions ||
        reviewedCustomTaxes.isNotEmpty() ||
        reviewedCustomDeductions.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review Scanned Paystub") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(
                    value = grossText,
                    onValueChange = { input ->
                        grossText = input
                        onGrossChanged(input.toDoubleOrNull())
                    },
                    label = { Text("Paycheck Gross Pay (used for %)") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (gross == null) {
                    Text(
                        text = "Tip: Type your paycheck Gross Pay above to convert taxes, Union Dues & deductions to % automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                } else if (result.grossPayWasInferred) {
                    Text(
                        text = "Gross Pay estimated from stub — adjust above if needed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Live Reconciliation Bar: Gross - All Taxes & Deductions = Est. Net (vs Scanned Net)
                if (gross != null && estNet != null) {
                    val scannedNet = result.netPay
                    val netMatches = scannedNet != null && abs(estNet - scannedNet) <= 1.50
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (netMatches) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Gross ${Formatters.currency(gross)} − ${Formatters.currency(allTaxesAndDeductions)} = Est. Net ${Formatters.currency(estNet)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (netMatches) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                            if (scannedNet != null) {
                                val diff = estNet - scannedNet
                                val statusText = if (netMatches) {
                                    "Matches scanned Net Pay (${Formatters.currency(scannedNet)})!"
                                } else {
                                    "Scanned Net: ${Formatters.currency(scannedNet)} (${Formatters.signedCurrency(diff)} diff)"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (netMatches) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }
                    }
                } else if (result.netPay != null) {
                    Text(
                        text = "Detected Net Pay on Stub: ${Formatters.currency(result.netPay)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()

                // --- TAXES SECTION ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Taxes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            editingReviewTaxIndex = null
                            showAddTaxInReview = true
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Add Tax", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }

                DetectedLineItem("Federal Tax", result.federalTaxAmount, result.federalTaxPercent)
                DetectedLineItem("NY State Tax", result.stateTaxAmount, result.stateTaxPercent)
                DetectedLineItem(
                    label = result.detectedNyLocalType?.label ?: "Local / NYC Tax",
                    amount = result.localTaxAmount,
                    percent = result.localTaxPercent
                )
                if (result.socialSecurityAmount != null || result.medicareAmount != null) {
                    val ficaSum = (result.socialSecurityAmount ?: 0.0) + (result.medicareAmount ?: 0.0)
                    DetectedLineItem("FICA (SS + Medicare)", ficaSum, null)
                }
                if (result.nyPflAmount != null || result.nySdiAmount != null) {
                    val nyStat = (result.nyPflAmount ?: 0.0) + (result.nySdiAmount ?: 0.0)
                    DetectedLineItem("NY PFL / SDI", nyStat, null)
                }

                reviewedCustomTaxes.forEachIndexed { idx, tax ->
                    val denom = if (tax.appliesToTaxableWages) incomeTaxable else gross
                    val pct = denom?.let { round((tax.amount / it) * 10000.0) / 100.0 }
                    val subLabel = if (tax.appliesToTaxableWages) "${tax.name} (taxable)" else tax.name
                    EditableReviewLineItem(
                        label = subLabel,
                        amount = tax.amount,
                        percent = pct,
                        onEdit = {
                            editingReviewTaxIndex = idx
                            showAddTaxInReview = true
                        },
                        onRemove = {
                            reviewedCustomTaxes = reviewedCustomTaxes.toMutableList().apply { removeAt(idx) }
                        }
                    )
                }

                HorizontalDivider()

                // --- DEDUCTIONS & 401(K) SECTION ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Deductions & 401(k)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            editingReviewDedIndex = null
                            showAddDedInReview = true
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Add Deduction", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }

                DetectedLineItem("Union Dues", result.unionDuesAmount, result.unionDuesPercent)
                DetectedLineItem("Traditional 401(k)", result.traditional401kAmount, result.traditional401kPercent)
                DetectedLineItem("Roth 401(k)", result.roth401kAmount, result.roth401kPercent)

                reviewedCustomDeductions.forEachIndexed { idx, ded ->
                    val pct = gross?.let { round((ded.amount / it) * 10000.0) / 100.0 }
                    val label = if (ded.isPreTax) "${ded.name} (pre-tax)" else ded.name
                    EditableReviewLineItem(
                        label = label,
                        amount = ded.amount,
                        percent = pct,
                        onEdit = {
                            editingReviewDedIndex = idx
                            showAddDedInReview = true
                        },
                        onRemove = {
                            reviewedCustomDeductions = reviewedCustomDeductions.toMutableList().apply { removeAt(idx) }
                        }
                    )
                }

                if (!hasAnyItems && result.regularHourlyRate == null) {
                    Text(
                        text = "No deduction lines were recognized automatically. Tap + Add Tax / + Add Deduction above, or try a sharper photo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (liveGap != null && liveGap > 1.50) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = includeGap, onCheckedChange = { includeGap = it })
                            Text(
                                text = "Capture remaining ${Formatters.currency(liveGap)} " +
                                    "(${liveGapPercent?.let { Formatters.percent(it) } ?: ""}) " +
                                    "as Other Deductions so Net Pay matches your stub",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = useProgressiveBrackets, onCheckedChange = { useProgressiveBrackets = it })
                    Text(
                        text = "Use 2026 Progressive Federal + NY brackets (auto-scales taxes on overtime)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = usePercentages,
                        enabled = gross != null,
                        onCheckedChange = { usePercentages = it }
                    )
                    Text(
                        text = "Save custom taxes, Union Dues & deductions as % of gross (off = \$ Fixed / Check)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (result.regularHourlyRate != null || result.overtimeHourlyRate != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = applyRates, onCheckedChange = { applyRates = it })
                        Text(
                            text = "Update hourly rates (" +
                                listOfNotNull(
                                    result.regularHourlyRate?.let { "Reg ${Formatters.currency(it)}/hr" },
                                    result.overtimeHourlyRate?.let { "OT ${Formatters.currency(it)}/hr" }
                                ).joinToString(", ") + ")",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                TextButton(onClick = { showRawText = !showRawText }) {
                    Text(if (showRawText) "Hide Scanned Text" else "View Scanned OCR Text")
                }
                AnimatedVisibility(visible = showRawText) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = result.rawText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = hasAnyItems || (applyRates && (result.regularHourlyRate != null || result.overtimeHourlyRate != null)),
                onClick = {
                    onApply(
                        applyRates,
                        useProgressiveBrackets,
                        usePercentages,
                        includeGap,
                        reviewedCustomTaxes,
                        reviewedCustomDeductions
                    )
                }
            ) { Text("Apply All") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showAddTaxInReview) {
        val editing = editingReviewTaxIndex?.let { reviewedCustomTaxes.getOrNull(it) }
        ReviewCustomTaxItemDialog(
            initial = editing,
            onDismiss = { showAddTaxInReview = false },
            onSave = { saved ->
                val idx = editingReviewTaxIndex
                reviewedCustomTaxes = if (idx != null && idx in reviewedCustomTaxes.indices) {
                    reviewedCustomTaxes.toMutableList().apply { this[idx] = saved }
                } else {
                    reviewedCustomTaxes + saved
                }
                showAddTaxInReview = false
            }
        )
    }

    if (showAddDedInReview) {
        val editing = editingReviewDedIndex?.let { reviewedCustomDeductions.getOrNull(it) }
        ReviewCustomDeductionItemDialog(
            initial = editing,
            onDismiss = { showAddDedInReview = false },
            onSave = { saved ->
                val idx = editingReviewDedIndex
                reviewedCustomDeductions = if (idx != null && idx in reviewedCustomDeductions.indices) {
                    reviewedCustomDeductions.toMutableList().apply { this[idx] = saved }
                } else {
                    reviewedCustomDeductions + saved
                }
                showAddDedInReview = false
            }
        )
    }
}

@Composable
private fun EditableReviewLineItem(
    label: String,
    amount: Double,
    percent: Double?,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val pctText = percent?.let { " → ${Formatters.percent(it)}" } ?: ""
                Text(
                    text = "${Formatters.currency(amount)}$pctText",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Remove $label",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ReviewCustomTaxItemDialog(
    initial: DetectedCustomTax?,
    onDismiss: () -> Unit,
    onSave: (DetectedCustomTax) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var amountText by remember(initial) {
        mutableStateOf(initial?.let { Formatters.decimalInput(it.amount) } ?: "")
    }
    var appliesToTaxable by remember(initial) { mutableStateOf(initial?.appliesToTaxableWages ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Scanned Tax Line" else "Edit Scanned Tax") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tax Name") },
                    placeholder = { Text("e.g. NJ State Tax, NY SUI, Transit Tax") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount on Paystub") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Apply % to taxable wages", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(
                            "OFF = % of gross pay; ON = % of taxable wages",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = appliesToTaxable, onCheckedChange = { appliesToTaxable = it })
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull()
            Button(
                enabled = name.isNotBlank() && amt != null && amt >= 0.0,
                onClick = {
                    onSave(
                        DetectedCustomTax(
                            name = name.trim(),
                            amount = amt!!,
                            appliesToTaxableWages = appliesToTaxable
                        )
                    )
                }
            ) { Text(if (initial == null) "Add" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReviewCustomDeductionItemDialog(
    initial: DetectedOtherDeduction?,
    onDismiss: () -> Unit,
    onSave: (DetectedOtherDeduction) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var amountText by remember(initial) {
        mutableStateOf(initial?.let { Formatters.decimalInput(it.amount) } ?: "")
    }
    var isPreTax by remember(initial) { mutableStateOf(initial?.isPreTax ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Scanned Deduction" else "Edit Scanned Deduction") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Deduction Name") },
                    placeholder = { Text("e.g. JIB Welfare, 401k Loan, Aflac, PAC") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount on Paystub") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pre-tax deduction", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(
                            "ON for HRA, Medical, Dental, Vision, HSA/FSA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isPreTax, onCheckedChange = { isPreTax = it })
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull()
            Button(
                enabled = name.isNotBlank() && amt != null && amt >= 0.0,
                onClick = {
                    onSave(
                        DetectedOtherDeduction(
                            name = name.trim(),
                            amount = amt!!,
                            isPreTax = isPreTax
                        )
                    )
                }
            ) { Text(if (initial == null) "Add" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DetectedLineItem(
    label: String,
    amount: Double?,
    percent: Double?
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
        if (amount != null) {
            val pctText = percent?.let { " → ${Formatters.percent(it)}" } ?: ""
            Text(
                text = "${Formatters.currency(amount)}$pctText",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Text(
                text = "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}

private fun createTempScanUri(context: Context): Uri {
    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
    val imageFile = File(scanDir, "check_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        imageFile
    )
}
