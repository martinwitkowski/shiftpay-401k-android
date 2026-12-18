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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.shiftpay.timetracker.data.AndroidBackupManager
import com.shiftpay.timetracker.domain.ParsedPaystubResult
import com.shiftpay.timetracker.domain.PaystubParser
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.scanner.CheckTextRecognizer
import com.shiftpay.timetracker.ui.Formatters
import com.shiftpay.timetracker.ui.ShiftPayUiState
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeductionsTab(
    uiState: ShiftPayUiState,
    onUpdatePaySettings: ((PaySettings) -> PaySettings) -> Unit,
    onScanStarted: () -> Unit,
    onScannedTextReady: (String) -> Unit,
    onScanFailed: (String) -> Unit,
    onUpdateScannedGross: (Double?) -> Unit,
    onDismissScanResult: () -> Unit,
    onApplyScanResult: (ParsedPaystubResult, Boolean, Boolean) -> Unit,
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
    val backup = uiState.backupSettings

    var showPasteDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val createBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onLinkBackupFile(uri)
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCsvBackup(uri)
        }
    }

    fun scanImageUri(uri: Uri) {
        onScanStarted()
        scope.launch {
            runCatching { CheckTextRecognizer.recognizeTextFromUri(context, uri) }
                .onSuccess { text -> onScannedTextReady(text) }
                .onFailure { err ->
                    onScanFailed(err.localizedMessage ?: "Failed to read check image.")
                }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scanImageUri(uri)
        }
    }

    fun launchCamera() {
        val uri = createTempScanUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            onScanFailed("Camera permission is needed to take a photo of your check. You can still pick from Gallery or paste text.")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scanImageUri(uri)
        }
    }

    // Local text states synced with persisted settings so typing decimals like "28." stays smooth
    var regRateText by remember { mutableStateOf(Formatters.decimalInput(settings.regularHourlyRate)) }
    var otMultText by remember { mutableStateOf(Formatters.decimalInput(settings.overtimeMultiplier)) }
    var customOtText by remember { mutableStateOf(Formatters.decimalInput(settings.customOvertimeHourlyRate)) }
    var fedTaxText by remember { mutableStateOf(Formatters.decimalInput(settings.federalTaxValue)) }
    var localTaxText by remember { mutableStateOf(Formatters.decimalInput(settings.localTaxValue)) }
    var trad401kText by remember { mutableStateOf(Formatters.decimalInput(settings.traditional401kPercent)) }
    var roth401kText by remember { mutableStateOf(Formatters.decimalInput(settings.roth401kPercent)) }

    // Sync inputs if settings are updated externally (e.g., from Scan Check or 401k Calculator)
    LaunchedEffect(
        settings.regularHourlyRate,
        settings.overtimeMultiplier,
        settings.customOvertimeHourlyRate,
        settings.federalTaxValue,
        settings.localTaxValue,
        settings.traditional401kPercent,
        settings.roth401kPercent
    ) {
        if (regRateText.toDoubleOrNull() != settings.regularHourlyRate) {
            regRateText = Formatters.decimalInput(settings.regularHourlyRate)
        }
        if (otMultText.toDoubleOrNull() != settings.overtimeMultiplier) {
            otMultText = Formatters.decimalInput(settings.overtimeMultiplier)
        }
        if (customOtText.toDoubleOrNull() != settings.customOvertimeHourlyRate) {
            customOtText = Formatters.decimalInput(settings.customOvertimeHourlyRate)
        }
        if (fedTaxText.toDoubleOrNull() != settings.federalTaxValue) {
            fedTaxText = Formatters.decimalInput(settings.federalTaxValue)
        }
        if (localTaxText.toDoubleOrNull() != settings.localTaxValue) {
            localTaxText = Formatters.decimalInput(settings.localTaxValue)
        }
        if (trad401kText.toDoubleOrNull() != settings.traditional401kPercent) {
            trad401kText = Formatters.decimalInput(settings.traditional401kPercent)
        }
        if (roth401kText.toDoubleOrNull() != settings.roth401kPercent) {
            roth401kText = Formatters.decimalInput(settings.roth401kPercent)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Check / Paystub Scanner Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Scan Paycheck / Paystub",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Auto-calculate Federal tax, Local tax & 401(k) rates on-device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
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
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Reading check with on-device OCR...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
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
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        TextButton(
                            onClick = { showPasteDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Paste Digital Stub or Try Sample Check")
                        }
                    }

                    uiState.scanError?.let { errorMsg ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // 2. Hourly Pay Rates Card
        item {
            SectionCard(title = "Hourly Pay Rates") {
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
                                        } else {
                                            current.customOvertimeHourlyRate
                                        }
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
                        Text(
                            text = "Enter custom overtime rate directly",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (settings.useCustomOvertimeRate) {
                                "Using manual OT hourly rate"
                            } else {
                                "Auto-calculated at ${Formatters.decimalInput(settings.overtimeMultiplier)}x regular rate"
                            },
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
                                    customOvertimeHourlyRate = if (useCustom) {
                                        current.effectiveOvertimeRate
                                    } else {
                                        current.customOvertimeHourlyRate
                                    }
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
                                if (parsed >= 0.0) {
                                    onUpdatePaySettings { it.copy(customOvertimeHourlyRate = parsed) }
                                }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Active Overtime Rate",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${Formatters.currency(settings.effectiveOvertimeRate)}/hr",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 3. Federal & Local Tax Deductions Card
        item {
            SectionCard(title = "Tax Deductions") {
                TaxInputRow(
                    label = "Federal Taxes",
                    valueText = fedTaxText,
                    mode = settings.federalTaxMode,
                    onValueChange = { input ->
                        fedTaxText = input
                        input.toDoubleOrNull()?.let { parsed ->
                            if (parsed >= 0.0) {
                                onUpdatePaySettings { it.copy(federalTaxValue = parsed) }
                            }
                        }
                    },
                    onModeChange = { newMode ->
                        onUpdatePaySettings { it.copy(federalTaxMode = newMode) }
                    }
                )

                Spacer(Modifier.height(14.dp))

                TaxInputRow(
                    label = "Local Taxes",
                    valueText = localTaxText,
                    mode = settings.localTaxMode,
                    onValueChange = { input ->
                        localTaxText = input
                        input.toDoubleOrNull()?.let { parsed ->
                            if (parsed >= 0.0) {
                                onUpdatePaySettings { it.copy(localTaxValue = parsed) }
                            }
                        }
                    },
                    onModeChange = { newMode ->
                        onUpdatePaySettings { it.copy(localTaxMode = newMode) }
                    }
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Paycheck Frequency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        52 to "Weekly",
                        26 to "Bi-Weekly",
                        24 to "2x/Mo",
                        12 to "Monthly"
                    ).forEach { (periods, label) ->
                        FilterChip(
                            selected = settings.payPeriodsPerYear == periods,
                            onClick = { onUpdatePaySettings { it.copy(payPeriodsPerYear = periods) } },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // 4. 401(k) Deduction Card (Traditional / Roth / Split)
        item {
            SectionCard(title = "401(k) Deduction") {
                val options = listOf(
                    Contribution401kType.TRADITIONAL to "Traditional",
                    Contribution401kType.ROTH to "Roth",
                    Contribution401kType.SPLIT to "Both (Split)"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, (type, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                            selected = settings.contribution401kType == type,
                            onClick = {
                                onUpdatePaySettings { current ->
                                    val updated = current.copy(contribution401kType = type)
                                    // If switching from Traditional to Roth and Roth was 0, carry over percent smoothly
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
                            label = { Text(label) }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (settings.contribution401kType) {
                            Contribution401kType.TRADITIONAL ->
                                "Traditional 401(k) is deducted before federal taxes, lowering your taxable income today."
                            Contribution401kType.ROTH ->
                                "Roth 401(k) is deducted after taxes so qualified withdrawals in retirement are tax-free."
                            Contribution401kType.SPLIT ->
                                "Total 401(k): ${Formatters.percent(settings.totalActive401kPercent)} " +
                                    "(${Formatters.percent(settings.activeTraditional401kPercent)} pre-tax + " +
                                    "${Formatters.percent(settings.activeRoth401kPercent)} Roth post-tax)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 5. Backup & Spreadsheet Sync (CSV — Excel & Google Sheets)
        item {
            SectionCard(title = "Backup & Spreadsheet Sync (CSV)") {
                Text(
                    text = "Saves an Excel & Google Sheets-ready CSV with all daily hours, pay rates, taxes, 401(k) deductions, and net pay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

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
                        Text(
                            text = linkedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val lastTimeText = backup.lastBackupTimestampMs?.let {
                            "Last backed up: ${Formatters.formatTimestamp(it)} (${uiState.allEntries.size} shifts)"
                        } ?: "Not backed up yet (${uiState.allEntries.size} shifts logged)"
                        Text(
                            text = lastTimeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        backup.lastBackupSummary?.let { summary ->
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-backup on every change",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Updates CSV automatically when you log or edit shifts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = backup.autoBackupOnChange,
                        onCheckedChange = onToggleAutoBackupOnChange
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily background backup (24h)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Refreshes your CSV backup once per day automatically",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = backup.dailyBackupEnabled,
                        onCheckedChange = onToggleDailyBackup
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (uiState.isBackingUp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Updating CSV backup...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            createBackupDocLauncher.launch(AndroidBackupManager.DEFAULT_BACKUP_FILENAME)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save / Link File in Google Drive or Files")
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
                            Spacer(Modifier.width(6.dp))
                            Text("Back Up Now")
                        }
                        OutlinedButton(
                            onClick = {
                                onPrepareShareCsv { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "ShiftPay 401k Backup CSV")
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
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                    }

                    Spacer(Modifier.height(6.dp))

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
        ScanReviewDialog(
            result = parsed,
            onGrossChanged = onUpdateScannedGross,
            onDismiss = onDismissScanResult,
            onApply = { applyRates, usePercentages ->
                onApplyScanResult(parsed, applyRates, usePercentages)
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = valueText,
            onValueChange = onValueChange,
            label = { Text(label) },
            prefix = if (mode == DeductionMode.FIXED_AMOUNT) ({ Text("$") }) else null,
            suffix = if (mode == DeductionMode.PERCENTAGE) ({ Text("%") }) else ({ Text("/period") }),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.width(104.dp)) {
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                selected = mode == DeductionMode.PERCENTAGE,
                onClick = { onModeChange(DeductionMode.PERCENTAGE) },
                label = { Text("%") }
            )
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                selected = mode == DeductionMode.FIXED_AMOUNT,
                onClick = { onModeChange(DeductionMode.FIXED_AMOUNT) },
                label = { Text("$") }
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
                    text = "Paste text copied from a digital paycheck/PDF, or load a sample paystub to see automatic deduction detection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Gross Pay 2,707.50\nFederal Income Tax -305.41\nLocal Tax -67.69\nTraditional 401(k) -162.45") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                AssistChip(
                    onClick = { text = PaystubParser.SAMPLE_PAYSTUB_TEXT },
                    label = { Text("Load Sample Paystub") }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { onParse(text) }
            ) {
                Text("Calculate Deductions", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ScanReviewDialog(
    result: ParsedPaystubResult,
    onGrossChanged: (Double?) -> Unit,
    onDismiss: () -> Unit,
    onApply: (applyHourlyRates: Boolean, usePercentages: Boolean) -> Unit
) {
    var grossText by remember(result.rawText) {
        mutableStateOf(result.grossPay?.let { Formatters.decimalInput(it) } ?: "")
    }
    var applyRates by remember {
        mutableStateOf(result.regularHourlyRate != null || result.overtimeHourlyRate != null)
    }
    var usePercentages by remember { mutableStateOf(result.grossPay != null) }
    var showRawText by remember { mutableStateOf(false) }

    LaunchedEffect(result.grossPay) {
        if (result.grossPay != null && !usePercentages) {
            usePercentages = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scanned Check Results") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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

                if (!result.hasAnyDeductions && result.regularHourlyRate == null) {
                    Text(
                        text = "No deduction lines were recognized automatically. Try a sharper photo of the Taxes & Deductions section or view the scanned text below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    HorizontalDivider()
                    DetectedLineItem(
                        label = "Federal Tax",
                        amount = result.federalTaxAmount,
                        percent = result.federalTaxPercent
                    )
                    DetectedLineItem(
                        label = "Local Tax",
                        amount = result.localTaxAmount,
                        percent = result.localTaxPercent
                    )
                    DetectedLineItem(
                        label = "Traditional 401(k)",
                        amount = result.traditional401kAmount,
                        percent = result.traditional401kPercent
                    )
                    DetectedLineItem(
                        label = "Roth 401(k)",
                        amount = result.roth401kAmount,
                        percent = result.roth401kPercent
                    )
                    if (result.regularHourlyRate != null || result.overtimeHourlyRate != null) {
                        HorizontalDivider()
                        result.regularHourlyRate?.let {
                            Text(
                                text = "Detected Regular Rate: ${Formatters.currency(it)}/hr",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        result.overtimeHourlyRate?.let {
                            Text(
                                text = "Detected Overtime Rate: ${Formatters.currency(it)}/hr",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = applyRates, onCheckedChange = { applyRates = it })
                            Text("Also update hourly rates", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = usePercentages,
                            enabled = result.grossPay != null && result.grossPay > 0.0,
                            onCheckedChange = { usePercentages = it }
                        )
                        Text(
                            text = "Save Federal & Local taxes as % of pay (recommended)",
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
                enabled = result.hasAnyDeductions || (applyRates && (result.regularHourlyRate != null || result.overtimeHourlyRate != null)),
                onClick = { onApply(applyRates, usePercentages) }
            ) {
                Text("Auto-Fill Deductions")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (amount != null) {
            val pctText = percent?.let { " → ${Formatters.percent(it)}" } ?: ""
            Text(
                text = "${Formatters.currency(amount)}$pctText",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Text(
                text = "Not found",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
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
