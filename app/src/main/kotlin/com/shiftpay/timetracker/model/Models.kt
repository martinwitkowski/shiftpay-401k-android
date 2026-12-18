package com.shiftpay.timetracker.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class DeductionMode {
    PERCENTAGE,
    FIXED_AMOUNT
}

@Serializable
enum class Contribution401kType {
    TRADITIONAL,
    ROTH,
    SPLIT
}

enum class PayPeriodFilter(val label: String) {
    THIS_WEEK("This Week"),
    BI_WEEKLY("Last 14 Days"),
    THIS_MONTH("This Month"),
    ALL_TIME("All Time")
}

@Serializable
data class TimeEntry(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val straightHours: Double,
    val overtimeHours: Double,
    val customRegularRate: Double? = null,
    val customOvertimeRate: Double? = null,
    val notes: String = ""
)

@Serializable
data class PaySettings(
    val regularHourlyRate: Double = 28.0,
    val overtimeMultiplier: Double = 1.5,
    val useCustomOvertimeRate: Boolean = false,
    val customOvertimeHourlyRate: Double = 42.0,
    val federalTaxValue: Double = 12.0,
    val federalTaxMode: DeductionMode = DeductionMode.PERCENTAGE,
    val localTaxValue: Double = 2.5,
    val localTaxMode: DeductionMode = DeductionMode.PERCENTAGE,
    val contribution401kType: Contribution401kType = Contribution401kType.TRADITIONAL,
    val traditional401kPercent: Double = 6.0,
    val roth401kPercent: Double = 0.0,
    val payPeriodsPerYear: Int = 26
) {
    val effectiveOvertimeRate: Double
        get() = if (useCustomOvertimeRate) {
            customOvertimeHourlyRate.coerceAtLeast(0.0)
        } else {
            (regularHourlyRate * overtimeMultiplier).coerceAtLeast(0.0)
        }

    val activeTraditional401kPercent: Double
        get() = when (contribution401kType) {
            Contribution401kType.TRADITIONAL -> traditional401kPercent.coerceIn(0.0, 100.0)
            Contribution401kType.ROTH -> 0.0
            Contribution401kType.SPLIT -> traditional401kPercent.coerceIn(0.0, 100.0)
        }

    val activeRoth401kPercent: Double
        get() = when (contribution401kType) {
            Contribution401kType.TRADITIONAL -> 0.0
            Contribution401kType.ROTH -> roth401kPercent.coerceIn(0.0, 100.0)
            Contribution401kType.SPLIT -> roth401kPercent.coerceIn(0.0, 100.0)
        }

    val totalActive401kPercent: Double
        get() = (activeTraditional401kPercent + activeRoth401kPercent).coerceIn(0.0, 100.0)
}

@Serializable
data class Calculator401kSettings(
    val usePayRateForAnnualGross: Boolean = true,
    val customAnnualGross: Double = 60000.0,
    val expectedWeeklyRegularHours: Double = 40.0,
    val expectedWeeklyOvertimeHours: Double = 0.0,
    val currentBalance: Double = 10000.0,
    val adjustedContributionType: Contribution401kType = Contribution401kType.TRADITIONAL,
    val adjustedTraditionalPercent: Double = 4.0,
    val adjustedRothPercent: Double = 0.0,
    val employerMatchPercent: Double = 3.0,
    val expectedAnnualReturnPercent: Double = 7.0
) {
    val activeAdjustedTraditionalPercent: Double
        get() = when (adjustedContributionType) {
            Contribution401kType.TRADITIONAL -> adjustedTraditionalPercent.coerceIn(0.0, 100.0)
            Contribution401kType.ROTH -> 0.0
            Contribution401kType.SPLIT -> adjustedTraditionalPercent.coerceIn(0.0, 100.0)
        }

    val activeAdjustedRothPercent: Double
        get() = when (adjustedContributionType) {
            Contribution401kType.TRADITIONAL -> 0.0
            Contribution401kType.ROTH -> adjustedRothPercent.coerceIn(0.0, 100.0)
            Contribution401kType.SPLIT -> adjustedRothPercent.coerceIn(0.0, 100.0)
        }

    val totalAdjusted401kPercent: Double
        get() = (activeAdjustedTraditionalPercent + activeAdjustedRothPercent).coerceIn(0.0, 100.0)
}

@Serializable
data class BackupSettings(
    val autoBackupOnChange: Boolean = true,
    val dailyBackupEnabled: Boolean = true,
    val linkedUri: String? = null,
    val linkedDisplayName: String? = null,
    val persistentUriSupported: Boolean = false,
    val lastBackupTimestampMs: Long? = null,
    val lastBackupSummary: String? = null
)

@Serializable
data class AppStateData(
    val entries: List<TimeEntry> = emptyList(),
    val paySettings: PaySettings = PaySettings(),
    val calculatorSettings: Calculator401kSettings = Calculator401kSettings(),
    val backupSettings: BackupSettings = BackupSettings()
)
