package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.PaySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetirementCalculatorTest {

    @Test
    fun producesExactMilestoneYears10_15_20_30_35() {
        val pay = PaySettings(
            regularHourlyRate = 30.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 6.0,
            federalTaxValue = 12.0,
            payPeriodsPerYear = 26
        )
        val calc = Calculator401kSettings(
            usePayRateForAnnualGross = false,
            customAnnualGross = 60_000.0,
            currentBalance = 10_000.0,
            adjustedContributionType = Contribution401kType.TRADITIONAL,
            adjustedTraditionalPercent = 4.0,
            employerMatchPercent = 3.0,
            expectedAnnualReturnPercent = 7.0
        )

        val result = RetirementCalculator.compareScenarios(pay, calc)

        assertEquals(listOf(10, 15, 20, 30, 35), result.milestones.map { it.years })
        assertEquals(36, result.yearlyPoints.size) // 0..35 inclusive

        // Current: 6% of 60k = 3,600 employee + 3% match (1,800) = 5,400/yr
        assertEquals(3600.0, result.currentScenario.annualEmployeeContribution, 0.01)
        assertEquals(1800.0, result.currentScenario.annualEmployerMatch, 0.01)
        assertEquals(5400.0, result.currentScenario.annualTotalInto401k, 0.01)

        // Adjusted: 4% of 60k = 2,400 employee + 3% match (1,800) = 4,200/yr
        assertEquals(2400.0, result.adjustedScenario.annualEmployeeContribution, 0.01)
        assertEquals(1800.0, result.adjustedScenario.annualEmployerMatch, 0.01)
        assertEquals(-1200.0, result.annualContributionDelta, 0.01)

        // Lowering contribution puts positive cash back into take-home paycheck
        assertTrue(result.perPaycheckTakeHomeDelta > 0.0)

        // Every milestone balance should be strictly lower than current and grow monotonically
        var prev = 0.0
        for (m in result.milestones) {
            assertTrue(m.adjustedProjectedBalance < m.currentProjectedBalance)
            assertTrue(m.balanceDifference < 0.0)
            assertTrue(m.adjustedProjectedBalance > prev)
            prev = m.adjustedProjectedBalance
        }
    }

    @Test
    fun loweringBelowMatchCapReducesEmployerMatch() {
        val pay = PaySettings(
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 5.0
        )
        val calc = Calculator401kSettings(
            usePayRateForAnnualGross = false,
            customAnnualGross = 100_000.0,
            adjustedContributionType = Contribution401kType.TRADITIONAL,
            adjustedTraditionalPercent = 2.0,
            employerMatchPercent = 4.0
        )

        val result = RetirementCalculator.compareScenarios(pay, calc)

        assertEquals(4000.0, result.currentScenario.annualEmployerMatch, 0.01)
        assertEquals(2000.0, result.adjustedScenario.annualEmployerMatch, 0.01)
        // Total delta = -3000 employee - 2000 lost match = -5000/yr
        assertEquals(-5000.0, result.annualTotal401kDelta, 0.01)
    }

    @Test
    fun zeroReturnRateEqualsExactLinearSumOfContributions() {
        val balances = RetirementCalculator.simulateYearlyBalances(
            startingBalance = 5_000.0,
            annualEmployeeContribution = 6_000.0,
            annualEmployerMatch = 1_200.0,
            annualReturnRate = 0.0,
            maxYears = 10
        )

        assertEquals(5_000.0, balances[0], 0.01)
        assertEquals(5_000.0 + 7_200.0 * 10, balances[10], 0.01)
    }
}
