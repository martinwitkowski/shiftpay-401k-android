package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TimeEntry
import java.time.LocalDate
import java.time.LocalDateTime

data class MonthlyIncomePoint(
    val monthIndex: Int,
    val monthLabel: String,
    val year: Int,
    val shiftCount: Int,
    val straightHours: Double,
    val overtimeHours: Double,
    val straightPay: Double,
    val overtimePay: Double,
    val grossPay: Double,
    val netPay: Double,
    val totalTaxes: Double,
    val total401k: Double,
    val unionAndOther: Double,
    val hasLoggedShifts: Boolean
)

data class CumulativeProjectionPoint(
    val monthIndex: Int,
    val monthLabel: String,
    val isActual: Boolean,
    val cumulativeGross: Double,
    val cumulativeNet: Double,
    val cumulativeTaxes: Double,
    val cumulative401k: Double
)

data class YearProjectionSummary(
    val year: Int,
    val availableYears: List<Int>,
    val hasData: Boolean,
    val ytdShiftCount: Int,
    val ytdActivePeriods: Int,
    val ytdStraightHours: Double,
    val ytdOvertimeHours: Double,
    val ytdGross: Double,
    val ytdNet: Double,
    val ytdTotalTaxes: Double,
    val ytdFederalTax: Double,
    val ytdStateTax: Double,
    val ytdLocalTax: Double,
    val ytdFica: Double,
    val ytdNyStatutory: Double,
    val ytdCustomTaxes: Double = 0.0,
    val ytdTraditional401k: Double,
    val ytdRoth401k: Double,
    val ytdTotal401k: Double,
    val ytdUnionAndOther: Double,
    val projectedAnnualGross: Double,
    val projectedAnnualNet: Double,
    val projectedAnnualTaxes: Double,
    val projectedAnnualFederalTax: Double,
    val projectedAnnualStateTax: Double,
    val projectedAnnualLocalTax: Double,
    val projectedAnnualFica: Double,
    val projectedAnnualNyStatutory: Double,
    val projectedAnnualCustomTaxes: Double = 0.0,
    val projectedAnnualTraditional401k: Double,
    val projectedAnnualRoth401k: Double,
    val projectedAnnual401k: Double,
    val projectedAnnualEmployerMatch: Double,
    val projectedAnnual401kInvestmentReturn: Double,
    val projectedAnnualUnionAndOther: Double,
    val avgGrossPerShift: Double,
    val avgNetPerShift: Double,
    val avgGrossPerWeek: Double,
    val avgNetPerWeek: Double,
    val avgMonthlyGross: Double,
    val avgMonthlyNet: Double,
    val effectiveTakeHomePercent: Double,
    val effectiveTaxRatePercent: Double,
    val effective401kRatePercent: Double,
    val expectedAnnualReturnPercent: Double,
    val monthlyPoints: List<MonthlyIncomePoint>,
    val cumulativePoints: List<CumulativeProjectionPoint>
)

object YearProjectionCalculator {

    val MONTH_LABELS: List<String> = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    val MONTH_INITIALS: List<String> = listOf(
        "J", "F", "M", "A", "M", "J",
        "J", "A", "S", "O", "N", "D"
    )

    fun calculate(
        entries: List<TimeEntry>,
        paySettings: PaySettings,
        payrollSettings: PayrollPeriodSettings = PayrollPeriodSettings(),
        calcSettings: Calculator401kSettings = Calculator401kSettings(),
        selectedYear: Int? = null,
        today: LocalDate = LocalDate.now()
    ): YearProjectionSummary {
        val parsedEntries = entries.mapNotNull { entry ->
            PayCalculator.parseDateOrNull(entry.dateIso)?.let { date -> entry to date }
        }

        val entryYears = parsedEntries.map { it.second.year }.toSet()
        val availableYears = (entryYears + today.year).sorted()

        val targetYear = when {
            selectedYear != null && selectedYear in availableYears -> selectedYear
            today.year in entryYears -> today.year
            entryYears.isNotEmpty() -> entryYears.max()
            else -> today.year
        }

        val yearPairs = parsedEntries.filter { it.second.year == targetYear }
        val yearEntries = yearPairs.map { it.first }
        val hasData = yearEntries.isNotEmpty()

        // Monthly breakdown (Jan–Dec) using grouped payroll periods for accurate progressive tax brackets
        val monthlyPoints = (0..11).map { monthIndex ->
            val monthEntries = yearPairs
                .filter { it.second.monthValue == monthIndex + 1 }
                .map { it.first }
            val monthSummary = PayCalculator.calculatePeriodSummary(
                entries = monthEntries,
                settings = paySettings,
                payrollSettings = payrollSettings,
                groupByPayrollPeriods = true
            )
            val unionAndOther = monthSummary.unionDuesAmount +
                monthSummary.preTaxCustomDeductionsAmount +
                monthSummary.postTaxCustomDeductionsAmount

            MonthlyIncomePoint(
                monthIndex = monthIndex,
                monthLabel = MONTH_LABELS[monthIndex],
                year = targetYear,
                shiftCount = monthSummary.entryCount,
                straightHours = monthSummary.totalStraightHours,
                overtimeHours = monthSummary.totalOvertimeHours,
                straightPay = monthSummary.straightPay,
                overtimePay = monthSummary.overtimePay,
                grossPay = monthSummary.grossPay,
                netPay = monthSummary.netPay,
                totalTaxes = monthSummary.totalTaxes,
                total401k = monthSummary.total401kAmount,
                unionAndOther = unionAndOther,
                hasLoggedShifts = monthEntries.isNotEmpty()
            )
        }

        val ytdSummary = PayCalculator.calculatePeriodSummary(
            entries = yearEntries,
            settings = paySettings,
            payrollSettings = payrollSettings,
            groupByPayrollPeriods = true
        )

        val distinctPeriods = if (hasData) {
            yearEntries.map { entry ->
                val dt = PayrollPeriodCalculator.effectiveEntryDateTime(entry, payrollSettings)
                    ?: LocalDateTime.of(targetYear, 1, 1, 12, 0)
                val window = PayrollPeriodCalculator.resolveWindow(payrollSettings, periodOffset = 0, now = dt)
                window.endDateTime.toLocalDate().toString()
            }.toSet().size.coerceAtLeast(1)
        } else {
            0
        }

        val ytdFica = ytdSummary.socialSecurityAmount + ytdSummary.medicareAmount
        val ytdNyStatutory = ytdSummary.nyPflAmount + ytdSummary.nySdiAmount
        val ytdCustomTaxes = ytdSummary.customTaxesAmount
        val ytdUnionAndOther = ytdSummary.unionDuesAmount +
            ytdSummary.preTaxCustomDeductionsAmount +
            ytdSummary.postTaxCustomDeductionsAmount

        val payPeriodsPerYear = paySettings.payPeriodsPerYear.coerceAtLeast(1)
        val projectionScale = if (hasData) {
            if (distinctPeriods >= payPeriodsPerYear) 1.0 else payPeriodsPerYear.toDouble() / distinctPeriods.toDouble()
        } else {
            0.0
        }

        val projectedAnnualGross = ytdSummary.grossPay * projectionScale
        val projectedAnnualNet = ytdSummary.netPay * projectionScale
        val projectedAnnualTaxes = ytdSummary.totalTaxes * projectionScale
        val projectedAnnualFederalTax = ytdSummary.federalTaxAmount * projectionScale
        val projectedAnnualStateTax = ytdSummary.stateTaxAmount * projectionScale
        val projectedAnnualLocalTax = ytdSummary.localTaxAmount * projectionScale
        val projectedAnnualFica = ytdFica * projectionScale
        val projectedAnnualNyStatutory = ytdNyStatutory * projectionScale
        val projectedAnnualCustomTaxes = ytdCustomTaxes * projectionScale
        val projectedAnnualTraditional401k = ytdSummary.traditional401kAmount * projectionScale
        val projectedAnnualRoth401k = ytdSummary.roth401kAmount * projectionScale
        val projectedAnnual401k = ytdSummary.total401kAmount * projectionScale
        val projectedAnnualUnionAndOther = ytdUnionAndOther * projectionScale

        val effectiveMatchPercent = minOf(
            paySettings.totalActive401kPercent,
            calcSettings.employerMatchPercent.coerceIn(0.0, 100.0)
        )
        val projectedAnnualEmployerMatch = projectedAnnualGross * (effectiveMatchPercent / 100.0)

        val expectedReturnPct = calcSettings.expectedAnnualReturnPercent.coerceIn(-50.0, 100.0)
        val projectedAnnual401kInvestmentReturn = if (hasData) {
            val startBal = calcSettings.currentBalance.coerceAtLeast(0.0)
            (startBal + (projectedAnnual401k + projectedAnnualEmployerMatch) * 0.5) *
                (expectedReturnPct / 100.0)
        } else {
            0.0
        }

        val avgGrossPerShift = if (ytdSummary.entryCount > 0) ytdSummary.grossPay / ytdSummary.entryCount else 0.0
        val avgNetPerShift = if (ytdSummary.entryCount > 0) ytdSummary.netPay / ytdSummary.entryCount else 0.0
        val avgGrossPerWeek = projectedAnnualGross / 52.0
        val avgNetPerWeek = projectedAnnualNet / 52.0
        val avgMonthlyGross = projectedAnnualGross / 12.0
        val avgMonthlyNet = projectedAnnualNet / 12.0

        val effectiveTakeHomePercent = if (projectedAnnualGross > 0.0) {
            (projectedAnnualNet / projectedAnnualGross) * 100.0
        } else {
            0.0
        }
        val effectiveTaxRatePercent = if (projectedAnnualGross > 0.0) {
            (projectedAnnualTaxes / projectedAnnualGross) * 100.0
        } else {
            0.0
        }
        val effective401kRatePercent = if (projectedAnnualGross > 0.0) {
            (projectedAnnual401k / projectedAnnualGross) * 100.0
        } else {
            0.0
        }

        // Cumulative 12-month trajectory: actual YTD months + projected monthly pace for remaining months
        val lastActualMonthIndex = monthlyPoints.indexOfLast { it.hasLoggedShifts }
        val isPastYear = targetYear < today.year
        val paceGross = projectedAnnualGross / 12.0
        val paceNet = projectedAnnualNet / 12.0
        val paceTaxes = projectedAnnualTaxes / 12.0
        val pace401k = projectedAnnual401k / 12.0

        var runningGross = 0.0
        var runningNet = 0.0
        var runningTaxes = 0.0
        var running401k = 0.0

        val cumulativePoints = monthlyPoints.map { month ->
            if (!hasData) {
                CumulativeProjectionPoint(
                    monthIndex = month.monthIndex,
                    monthLabel = month.monthLabel,
                    isActual = false,
                    cumulativeGross = 0.0,
                    cumulativeNet = 0.0,
                    cumulativeTaxes = 0.0,
                    cumulative401k = 0.0
                )
            } else if (isPastYear || month.monthIndex <= lastActualMonthIndex) {
                runningGross += month.grossPay
                runningNet += month.netPay
                runningTaxes += month.totalTaxes
                running401k += month.total401k
                CumulativeProjectionPoint(
                    monthIndex = month.monthIndex,
                    monthLabel = month.monthLabel,
                    isActual = true,
                    cumulativeGross = runningGross,
                    cumulativeNet = runningNet,
                    cumulativeTaxes = runningTaxes,
                    cumulative401k = running401k
                )
            } else {
                runningGross += paceGross
                runningNet += paceNet
                runningTaxes += paceTaxes
                running401k += pace401k
                CumulativeProjectionPoint(
                    monthIndex = month.monthIndex,
                    monthLabel = month.monthLabel,
                    isActual = false,
                    cumulativeGross = runningGross,
                    cumulativeNet = runningNet,
                    cumulativeTaxes = runningTaxes,
                    cumulative401k = running401k
                )
            }
        }

        return YearProjectionSummary(
            year = targetYear,
            availableYears = availableYears,
            hasData = hasData,
            ytdShiftCount = ytdSummary.entryCount,
            ytdActivePeriods = distinctPeriods,
            ytdStraightHours = ytdSummary.totalStraightHours,
            ytdOvertimeHours = ytdSummary.totalOvertimeHours,
            ytdGross = ytdSummary.grossPay,
            ytdNet = ytdSummary.netPay,
            ytdTotalTaxes = ytdSummary.totalTaxes,
            ytdFederalTax = ytdSummary.federalTaxAmount,
            ytdStateTax = ytdSummary.stateTaxAmount,
            ytdLocalTax = ytdSummary.localTaxAmount,
            ytdFica = ytdFica,
            ytdNyStatutory = ytdNyStatutory,
            ytdCustomTaxes = ytdCustomTaxes,
            ytdTraditional401k = ytdSummary.traditional401kAmount,
            ytdRoth401k = ytdSummary.roth401kAmount,
            ytdTotal401k = ytdSummary.total401kAmount,
            ytdUnionAndOther = ytdUnionAndOther,
            projectedAnnualGross = projectedAnnualGross,
            projectedAnnualNet = projectedAnnualNet,
            projectedAnnualTaxes = projectedAnnualTaxes,
            projectedAnnualFederalTax = projectedAnnualFederalTax,
            projectedAnnualStateTax = projectedAnnualStateTax,
            projectedAnnualLocalTax = projectedAnnualLocalTax,
            projectedAnnualFica = projectedAnnualFica,
            projectedAnnualNyStatutory = projectedAnnualNyStatutory,
            projectedAnnualCustomTaxes = projectedAnnualCustomTaxes,
            projectedAnnualTraditional401k = projectedAnnualTraditional401k,
            projectedAnnualRoth401k = projectedAnnualRoth401k,
            projectedAnnual401k = projectedAnnual401k,
            projectedAnnualEmployerMatch = projectedAnnualEmployerMatch,
            projectedAnnual401kInvestmentReturn = projectedAnnual401kInvestmentReturn,
            projectedAnnualUnionAndOther = projectedAnnualUnionAndOther,
            avgGrossPerShift = avgGrossPerShift,
            avgNetPerShift = avgNetPerShift,
            avgGrossPerWeek = avgGrossPerWeek,
            avgNetPerWeek = avgNetPerWeek,
            avgMonthlyGross = avgMonthlyGross,
            avgMonthlyNet = avgMonthlyNet,
            effectiveTakeHomePercent = effectiveTakeHomePercent,
            effectiveTaxRatePercent = effectiveTaxRatePercent,
            effective401kRatePercent = effective401kRatePercent,
            expectedAnnualReturnPercent = expectedReturnPct,
            monthlyPoints = monthlyPoints,
            cumulativePoints = cumulativePoints
        )
    }
}
