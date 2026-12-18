package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TaxCalculationMode

data class ScenarioAnnualSummary(
    val traditionalPercent: Double,
    val rothPercent: Double,
    val totalContributionPercent: Double,
    val annualTraditionalContribution: Double,
    val annualRothContribution: Double,
    val annualEmployeeContribution: Double,
    val annualEmployerMatch: Double,
    val annualTotalInto401k: Double,
    val estimatedAnnualTaxSavings: Double,
    val perPaycheckEmployeeContribution: Double,
    val perPaycheckNetCost: Double
)

data class MilestoneProjection(
    val years: Int,
    val currentProjectedBalance: Double,
    val adjustedProjectedBalance: Double,
    val balanceDifference: Double,
    val adjustedEmployeeContributions: Double,
    val adjustedEmployerMatchTotal: Double,
    val adjustedInvestmentGrowth: Double
)

data class YearlyChartPoint(
    val year: Int,
    val currentBalance: Double,
    val adjustedBalance: Double
)

data class RetirementComparisonResult(
    val annualGrossIncome: Double,
    val currentScenario: ScenarioAnnualSummary,
    val adjustedScenario: ScenarioAnnualSummary,
    val annualContributionDelta: Double,
    val annualTotal401kDelta: Double,
    val perPaycheckTakeHomeDelta: Double,
    val milestones: List<MilestoneProjection>,
    val yearlyPoints: List<YearlyChartPoint>
)

object RetirementCalculator {

    val MILESTONE_YEARS = listOf(10, 15, 20, 30, 35)
    const val MAX_PROJECTION_YEARS = 35

    fun estimateAnnualGross(paySettings: PaySettings, calcSettings: Calculator401kSettings): Double {
        return if (calcSettings.usePayRateForAnnualGross) {
            val weeklyRegular = calcSettings.expectedWeeklyRegularHours.coerceAtLeast(0.0) * paySettings.regularHourlyRate.coerceAtLeast(0.0)
            val weeklyOvertime = calcSettings.expectedWeeklyOvertimeHours.coerceAtLeast(0.0) * paySettings.effectiveOvertimeRate.coerceAtLeast(0.0)
            (weeklyRegular + weeklyOvertime) * 52.0
        } else {
            calcSettings.customAnnualGross.coerceAtLeast(0.0)
        }
    }

    fun compareScenarios(
        paySettings: PaySettings,
        calcSettings: Calculator401kSettings
    ): RetirementComparisonResult {
        val annualGross = estimateAnnualGross(paySettings, calcSettings)
        val payPeriods = paySettings.payPeriodsPerYear.coerceAtLeast(1)
        val federalMarginalRate = if (paySettings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL) {
            val perPeriodGross = annualGross / payPeriods
            val fedMarginal = TaxEngine2026.calculateFederalWithholding(perPeriodGross, payPeriods, paySettings.filingStatus).marginalRatePercent / 100.0
            val nyMarginal = TaxEngine2026.calculateNyStateWithholding(perPeriodGross, payPeriods, paySettings.filingStatus).marginalRatePercent / 100.0
            (fedMarginal + nyMarginal).coerceIn(0.0, 0.55)
        } else if (paySettings.federalTaxMode == DeductionMode.PERCENTAGE) {
            val fed = paySettings.federalTaxValue.coerceIn(0.0, 100.0) / 100.0
            val state = if (paySettings.stateTaxMode == DeductionMode.PERCENTAGE) paySettings.stateTaxValue.coerceIn(0.0, 100.0) / 100.0 else 0.0
            (fed + state).coerceIn(0.0, 0.55)
        } else {
            val annualFed = paySettings.federalTaxValue.coerceAtLeast(0.0) * payPeriods
            if (annualGross > 0.0) (annualFed / annualGross).coerceIn(0.0, 0.5) else 0.12
        }

        val matchCapPercent = calcSettings.employerMatchPercent.coerceIn(0.0, 100.0)

        val currentScenario = buildAnnualSummary(
            annualGross = annualGross,
            traditionalPercent = paySettings.activeTraditional401kPercent,
            rothPercent = paySettings.activeRoth401kPercent,
            employerMatchCapPercent = matchCapPercent,
            federalMarginalRate = federalMarginalRate,
            payPeriodsPerYear = payPeriods
        )

        val adjustedScenario = buildAnnualSummary(
            annualGross = annualGross,
            traditionalPercent = calcSettings.activeAdjustedTraditionalPercent,
            rothPercent = calcSettings.activeAdjustedRothPercent,
            employerMatchCapPercent = matchCapPercent,
            federalMarginalRate = federalMarginalRate,
            payPeriodsPerYear = payPeriods
        )

        val startingBalance = calcSettings.currentBalance.coerceAtLeast(0.0)
        val annualReturn = calcSettings.expectedAnnualReturnPercent.coerceIn(-20.0, 30.0) / 100.0

        val currentPath = simulateYearlyBalances(
            startingBalance = startingBalance,
            annualEmployeeContribution = currentScenario.annualEmployeeContribution,
            annualEmployerMatch = currentScenario.annualEmployerMatch,
            annualReturnRate = annualReturn,
            maxYears = MAX_PROJECTION_YEARS
        )

        val adjustedPath = simulateYearlyBalances(
            startingBalance = startingBalance,
            annualEmployeeContribution = adjustedScenario.annualEmployeeContribution,
            annualEmployerMatch = adjustedScenario.annualEmployerMatch,
            annualReturnRate = annualReturn,
            maxYears = MAX_PROJECTION_YEARS
        )

        val yearlyPoints = (0..MAX_PROJECTION_YEARS).map { year ->
            YearlyChartPoint(
                year = year,
                currentBalance = currentPath[year],
                adjustedBalance = adjustedPath[year]
            )
        }

        val milestones = MILESTONE_YEARS.map { years ->
            val currentBal = currentPath[years]
            val adjustedBal = adjustedPath[years]
            val employeeTotal = adjustedScenario.annualEmployeeContribution * years
            val employerTotal = adjustedScenario.annualEmployerMatch * years
            val growth = (adjustedBal - startingBalance - employeeTotal - employerTotal).coerceAtLeast(0.0)
            MilestoneProjection(
                years = years,
                currentProjectedBalance = currentBal,
                adjustedProjectedBalance = adjustedBal,
                balanceDifference = adjustedBal - currentBal,
                adjustedEmployeeContributions = employeeTotal,
                adjustedEmployerMatchTotal = employerTotal,
                adjustedInvestmentGrowth = growth
            )
        }

        // Positive takeHomeDelta means the user keeps MORE cash in their paycheck (e.g., when lowering 401k).
        val perPaycheckTakeHomeDelta = currentScenario.perPaycheckNetCost - adjustedScenario.perPaycheckNetCost

        return RetirementComparisonResult(
            annualGrossIncome = annualGross,
            currentScenario = currentScenario,
            adjustedScenario = adjustedScenario,
            annualContributionDelta = adjustedScenario.annualEmployeeContribution - currentScenario.annualEmployeeContribution,
            annualTotal401kDelta = adjustedScenario.annualTotalInto401k - currentScenario.annualTotalInto401k,
            perPaycheckTakeHomeDelta = perPaycheckTakeHomeDelta,
            milestones = milestones,
            yearlyPoints = yearlyPoints
        )
    }

    private fun buildAnnualSummary(
        annualGross: Double,
        traditionalPercent: Double,
        rothPercent: Double,
        employerMatchCapPercent: Double,
        federalMarginalRate: Double,
        payPeriodsPerYear: Int
    ): ScenarioAnnualSummary {
        val tradPct = traditionalPercent.coerceIn(0.0, 100.0)
        val rothPct = rothPercent.coerceIn(0.0, 100.0)
        val totalPct = (tradPct + rothPct).coerceIn(0.0, 100.0)

        val annualTrad = annualGross * (tradPct / 100.0)
        val annualRoth = annualGross * (rothPct / 100.0)
        val annualEmployee = annualTrad + annualRoth

        // Employer matches dollar-for-dollar up to employerMatchCapPercent of gross pay.
        val effectiveMatchPct = minOf(totalPct, employerMatchCapPercent)
        val annualMatch = annualGross * (effectiveMatchPct / 100.0)
        val annualTaxSavings = annualTrad * federalMarginalRate

        val perPaycheckEmployee = annualEmployee / payPeriodsPerYear
        val perPaycheckTaxSavings = annualTaxSavings / payPeriodsPerYear
        val perPaycheckNetCost = (perPaycheckEmployee - perPaycheckTaxSavings).coerceAtLeast(0.0)

        return ScenarioAnnualSummary(
            traditionalPercent = tradPct,
            rothPercent = rothPct,
            totalContributionPercent = totalPct,
            annualTraditionalContribution = annualTrad,
            annualRothContribution = annualRoth,
            annualEmployeeContribution = annualEmployee,
            annualEmployerMatch = annualMatch,
            annualTotalInto401k = annualEmployee + annualMatch,
            estimatedAnnualTaxSavings = annualTaxSavings,
            perPaycheckEmployeeContribution = perPaycheckEmployee,
            perPaycheckNetCost = perPaycheckNetCost
        )
    }

    /**
     * Simulates monthly compounding over [maxYears] years and returns a list of length [maxYears + 1]
     * where index `y` is the projected balance at the end of year `y`.
     */
    fun simulateYearlyBalances(
        startingBalance: Double,
        annualEmployeeContribution: Double,
        annualEmployerMatch: Double,
        annualReturnRate: Double,
        maxYears: Int
    ): List<Double> {
        val monthlyRate = annualReturnRate / 12.0
        val monthlyContribution = (annualEmployeeContribution + annualEmployerMatch) / 12.0
        val results = ArrayList<Double>(maxYears + 1)
        var balance = startingBalance.coerceAtLeast(0.0)
        results.add(balance)

        for (year in 1..maxYears) {
            for (month in 1..12) {
                balance = balance * (1.0 + monthlyRate) + monthlyContribution
            }
            results.add(balance.coerceAtLeast(0.0))
        }
        return results
    }
}
