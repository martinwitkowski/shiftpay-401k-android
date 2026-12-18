package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TimeEntry
import java.time.LocalDate
import java.time.LocalDateTime

data class EntryPayBreakdown(
    val effectiveRegularRate: Double,
    val effectiveOvertimeRate: Double,
    val straightPay: Double,
    val overtimePay: Double,
    val grossPay: Double
)

data class PeriodPaySummary(
    val entryCount: Int,
    val totalStraightHours: Double,
    val totalOvertimeHours: Double,
    val totalHours: Double,
    val straightPay: Double,
    val overtimePay: Double,
    val grossPay: Double,
    val traditional401kAmount: Double,
    val roth401kAmount: Double,
    val total401kAmount: Double,
    val federalTaxableIncome: Double,
    val federalTaxAmount: Double,
    val localTaxAmount: Double,
    val totalTaxes: Double,
    val totalDeductions: Double,
    val netPay: Double,
    val traditionalTaxSavingsEstimate: Double
)

object PayCalculator {

    fun calculateEntryBreakdown(entry: TimeEntry, settings: PaySettings): EntryPayBreakdown {
        val regRate = (entry.customRegularRate ?: settings.regularHourlyRate).coerceAtLeast(0.0)
        val otRate = (entry.customOvertimeRate ?: settings.effectiveOvertimeRate).coerceAtLeast(0.0)
        val straightHrs = entry.straightHours.coerceAtLeast(0.0)
        val otHrs = entry.overtimeHours.coerceAtLeast(0.0)

        val straightPay = straightHrs * regRate
        val overtimePay = otHrs * otRate
        return EntryPayBreakdown(
            effectiveRegularRate = regRate,
            effectiveOvertimeRate = otRate,
            straightPay = straightPay,
            overtimePay = overtimePay,
            grossPay = straightPay + overtimePay
        )
    }

    fun filterEntries(
        entries: List<TimeEntry>,
        filter: PayPeriodFilter,
        payrollSettings: PayrollPeriodSettings = PayrollPeriodSettings(),
        payrollOffset: Int = 0,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TimeEntry> {
        val sorted = entries.sortedWith(
            compareByDescending<TimeEntry> { it.dateIso }
                .thenByDescending { it.assignToNextPayroll }
                .thenByDescending { it.shiftEndTimeMinutes ?: 0 }
        )
        val today = now.toLocalDate()
        return when (filter) {
            PayPeriodFilter.ALL_TIME -> sorted
            PayPeriodFilter.PAYROLL_PERIOD -> {
                val window = PayrollPeriodCalculator.resolveWindow(payrollSettings, payrollOffset, now)
                sorted.filter { entry ->
                    PayrollPeriodCalculator.isEntryInWindow(entry, window, payrollSettings)
                }
            }
            PayPeriodFilter.THIS_MONTH -> {
                val start = today.withDayOfMonth(1)
                val end = today.withDayOfMonth(today.lengthOfMonth())
                sorted.filter { entry ->
                    parseDateOrNull(entry.dateIso)?.let { d -> !d.isBefore(start) && !d.isAfter(end) } == true
                }
            }
        }
    }

    fun calculatePeriodSummary(entries: List<TimeEntry>, settings: PaySettings): PeriodPaySummary {
        var totalStraightHours = 0.0
        var totalOvertimeHours = 0.0
        var straightPay = 0.0
        var overtimePay = 0.0

        for (entry in entries) {
            val breakdown = calculateEntryBreakdown(entry, settings)
            totalStraightHours += entry.straightHours.coerceAtLeast(0.0)
            totalOvertimeHours += entry.overtimeHours.coerceAtLeast(0.0)
            straightPay += breakdown.straightPay
            overtimePay += breakdown.overtimePay
        }

        val grossPay = straightPay + overtimePay
        if (grossPay <= 0.0) {
            return PeriodPaySummary(
                entryCount = entries.size,
                totalStraightHours = totalStraightHours,
                totalOvertimeHours = totalOvertimeHours,
                totalHours = totalStraightHours + totalOvertimeHours,
                straightPay = 0.0,
                overtimePay = 0.0,
                grossPay = 0.0,
                traditional401kAmount = 0.0,
                roth401kAmount = 0.0,
                total401kAmount = 0.0,
                federalTaxableIncome = 0.0,
                federalTaxAmount = 0.0,
                localTaxAmount = 0.0,
                totalTaxes = 0.0,
                totalDeductions = 0.0,
                netPay = 0.0,
                traditionalTaxSavingsEstimate = 0.0
            )
        }

        // Traditional 401(k) is pre-tax; Roth 401(k) is post-tax.
        val traditional401kAmount = grossPay * (settings.activeTraditional401kPercent / 100.0)
        val roth401kAmount = grossPay * (settings.activeRoth401kPercent / 100.0)
        val total401kAmount = (traditional401kAmount + roth401kAmount).coerceAtMost(grossPay)

        val federalTaxableIncome = (grossPay - traditional401kAmount).coerceAtLeast(0.0)

        val federalTaxAmount = when (settings.federalTaxMode) {
            DeductionMode.PERCENTAGE -> federalTaxableIncome * (settings.federalTaxValue.coerceIn(0.0, 100.0) / 100.0)
            DeductionMode.FIXED_AMOUNT -> settings.federalTaxValue.coerceAtLeast(0.0)
        }.coerceAtMost(federalTaxableIncome)

        // Local wage taxes generally apply to gross wages before 401(k) deferrals.
        val localTaxAmount = when (settings.localTaxMode) {
            DeductionMode.PERCENTAGE -> grossPay * (settings.localTaxValue.coerceIn(0.0, 100.0) / 100.0)
            DeductionMode.FIXED_AMOUNT -> settings.localTaxValue.coerceAtLeast(0.0)
        }.coerceAtMost(grossPay)

        val traditionalTaxSavingsEstimate = if (settings.federalTaxMode == DeductionMode.PERCENTAGE) {
            traditional401kAmount * (settings.federalTaxValue.coerceIn(0.0, 100.0) / 100.0)
        } else {
            0.0
        }

        val totalTaxes = federalTaxAmount + localTaxAmount
        val totalDeductions = totalTaxes + total401kAmount
        val netPay = (grossPay - totalDeductions).coerceAtLeast(0.0)

        return PeriodPaySummary(
            entryCount = entries.size,
            totalStraightHours = totalStraightHours,
            totalOvertimeHours = totalOvertimeHours,
            totalHours = totalStraightHours + totalOvertimeHours,
            straightPay = straightPay,
            overtimePay = overtimePay,
            grossPay = grossPay,
            traditional401kAmount = traditional401kAmount,
            roth401kAmount = roth401kAmount,
            total401kAmount = total401kAmount,
            federalTaxableIncome = federalTaxableIncome,
            federalTaxAmount = federalTaxAmount,
            localTaxAmount = localTaxAmount,
            totalTaxes = totalTaxes,
            totalDeductions = totalDeductions,
            netPay = netPay,
            traditionalTaxSavingsEstimate = traditionalTaxSavingsEstimate
        )
    }

    fun parseDateOrNull(dateIso: String): LocalDate? = runCatching { LocalDate.parse(dateIso) }.getOrNull()
}
