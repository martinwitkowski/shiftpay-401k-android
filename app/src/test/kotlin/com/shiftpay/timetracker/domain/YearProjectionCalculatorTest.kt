package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Calculator401kSettings
import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.FilingStatus
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class YearProjectionCalculatorTest {

    private val defaultPayroll = PayrollPeriodSettings(
        cycleType = PayrollCycleType.WEEKLY,
        endDayOfWeek = 3,
        cutoffHour = 14,
        cutoffMinute = 0
    )

    @Test
    fun emptyEntriesProduceCleanEmptyProjectionWithTwelveZeroMonths() {
        val result = YearProjectionCalculator.calculate(
            entries = emptyList(),
            paySettings = PaySettings(),
            payrollSettings = defaultPayroll,
            calcSettings = Calculator401kSettings(),
            today = LocalDate.of(2026, 6, 15)
        )

        assertFalse(result.hasData)
        assertEquals(2026, result.year)
        assertEquals(listOf(2026), result.availableYears)
        assertEquals(0, result.ytdShiftCount)
        assertEquals(0, result.ytdActivePeriods)
        assertEquals(0.0, result.projectedAnnualGross, 0.01)
        assertEquals(0.0, result.projectedAnnualNet, 0.01)
        assertEquals(0.0, result.projectedAnnual401kInvestmentReturn, 0.01)
        assertEquals(12, result.monthlyPoints.size)
        assertEquals(12, result.cumulativePoints.size)
        assertTrue(result.monthlyPoints.all { !it.hasLoggedShifts && it.grossPay == 0.0 })
        assertTrue(result.cumulativePoints.all { !it.isActual && it.cumulativeGross == 0.0 })
    }

    @Test
    fun aggregatesMonthlyIncomeAndSeparatesStraightAndOvertime() {
        val paySettings = PaySettings(
            regularHourlyRate = 30.0,
            overtimeMultiplier = 1.5,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 10.0,
            stateTaxValue = 5.0,
            localTaxValue = 0.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 5.0,
            payPeriodsPerYear = 52
        )

        val entries = listOf(
            // January (Week 1)
            TimeEntry(dateIso = "2026-01-05", straightHours = 8.0, overtimeHours = 2.0), // 240 + 90 = 330
            TimeEntry(dateIso = "2026-01-06", straightHours = 8.0, overtimeHours = 0.0), // 240
            // February (Week 2)
            TimeEntry(dateIso = "2026-02-09", straightHours = 10.0, overtimeHours = 4.0) // 300 + 180 = 480
        )

        val result = YearProjectionCalculator.calculate(
            entries = entries,
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            calcSettings = Calculator401kSettings(currentBalance = 0.0, employerMatchPercent = 3.0, expectedAnnualReturnPercent = 7.0),
            today = LocalDate.of(2026, 3, 1)
        )

        assertTrue(result.hasData)
        assertEquals(3, result.ytdShiftCount)
        assertEquals(2, result.ytdActivePeriods)
        assertEquals(1050.0, result.ytdGross, 0.01)

        // Jan check
        val jan = result.monthlyPoints[0]
        assertEquals("Jan", jan.monthLabel)
        assertTrue(jan.hasLoggedShifts)
        assertEquals(2, jan.shiftCount)
        assertEquals(16.0, jan.straightHours, 0.01)
        assertEquals(2.0, jan.overtimeHours, 0.01)
        assertEquals(480.0, jan.straightPay, 0.01)
        assertEquals(90.0, jan.overtimePay, 0.01)
        assertEquals(570.0, jan.grossPay, 0.01)

        // Feb check
        val feb = result.monthlyPoints[1]
        assertEquals("Feb", feb.monthLabel)
        assertTrue(feb.hasLoggedShifts)
        assertEquals(1, feb.shiftCount)
        assertEquals(480.0, feb.grossPay, 0.01)

        // Mar should have no logged shifts
        val mar = result.monthlyPoints[2]
        assertFalse(mar.hasLoggedShifts)
        assertEquals(0.0, mar.grossPay, 0.01)

        // Annual projection: 2 active periods out of 52 => 26x scale
        assertEquals(1050.0 * 26.0, result.projectedAnnualGross, 0.01)
        assertEquals(result.projectedAnnualGross / 52.0, result.avgGrossPerWeek, 0.01)
        assertEquals(result.projectedAnnualGross / 12.0, result.avgMonthlyGross, 0.01)
        assertEquals(1050.0 / 3.0, result.avgGrossPerShift, 0.01)

        // Cumulative trajectory: Jan & Feb actual, Mar–Dec projected
        assertTrue(result.cumulativePoints[0].isActual)
        assertTrue(result.cumulativePoints[1].isActual)
        assertFalse(result.cumulativePoints[2].isActual)
        assertFalse(result.cumulativePoints[11].isActual)
        assertEquals(570.0, result.cumulativePoints[0].cumulativeGross, 0.01)
        assertEquals(1050.0, result.cumulativePoints[1].cumulativeGross, 0.01)
        assertTrue(result.cumulativePoints[11].cumulativeGross > result.cumulativePoints[1].cumulativeGross)
    }

    @Test
    fun projectsProgressiveTaxes401kEmployerMatchAndInvestmentReturn() {
        val paySettings = PaySettings(
            regularHourlyRate = 35.0,
            overtimeMultiplier = 1.5,
            taxCalculationMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
            filingStatus = FilingStatus.SINGLE,
            nyLocalTaxType = NyLocalTaxType.NYC_RESIDENT,
            includeFicaTaxes = true,
            includeNyStatutoryTaxes = true,
            payPeriodsPerYear = 52,
            unionDuesMode = DeductionMode.PERCENTAGE,
            unionDuesValue = 2.0,
            customDeductions = listOf(
                CustomDeduction(name = "Health", value = 30.0, mode = DeductionMode.FIXED_AMOUNT, isPreTax = true)
            ),
            contribution401kType = Contribution401kType.SPLIT,
            traditional401kPercent = 5.0,
            roth401kPercent = 3.0
        )
        val calcSettings = Calculator401kSettings(
            currentBalance = 15_000.0,
            employerMatchPercent = 4.0,
            expectedAnnualReturnPercent = 8.0
        )

        // 1 full weekly paycheck: 40h straight + 5h OT = $1,400 + $262.50 = $1,662.50
        val week1 = listOf(
            TimeEntry(dateIso = "2026-01-05", straightHours = 40.0, overtimeHours = 5.0)
        )

        val result = YearProjectionCalculator.calculate(
            entries = week1,
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            calcSettings = calcSettings,
            today = LocalDate.of(2026, 1, 10)
        )

        assertEquals(1, result.ytdActivePeriods)
        val expectedAnnualGross = 1662.50 * 52.0
        assertEquals(expectedAnnualGross, result.projectedAnnualGross, 0.01)
        assertTrue(result.projectedAnnualFederalTax > 0.0)
        assertTrue(result.projectedAnnualStateTax > 0.0)
        assertTrue(result.projectedAnnualLocalTax > 0.0)
        assertTrue(result.projectedAnnualFica > 0.0)
        assertTrue(result.projectedAnnualNyStatutory > 0.0)
        assertTrue(result.projectedAnnualUnionAndOther > 0.0)

        // Traditional 5% + Roth 3% = 8% employee 401(k)
        assertEquals(expectedAnnualGross * 0.05, result.projectedAnnualTraditional401k, 0.01)
        assertEquals(expectedAnnualGross * 0.03, result.projectedAnnualRoth401k, 0.01)
        assertEquals(expectedAnnualGross * 0.08, result.projectedAnnual401k, 0.01)

        // Employer matches dollar-for-dollar up to 4% cap
        assertEquals(expectedAnnualGross * 0.04, result.projectedAnnualEmployerMatch, 0.01)

        // 1-year investment return on $15k + half of annual employee + match contributions at 8%
        val expectedReturn = (15_000.0 + (result.projectedAnnual401k + result.projectedAnnualEmployerMatch) * 0.5) * 0.08
        assertEquals(expectedReturn, result.projectedAnnual401kInvestmentReturn, 0.01)

        // Effective rates sum cleanly
        assertTrue(result.effectiveTakeHomePercent in 40.0..85.0)
        assertTrue(result.effectiveTaxRatePercent in 10.0..45.0)
        assertEquals(8.0, result.effective401kRatePercent, 0.01)
        assertEquals(8.0, result.expectedAnnualReturnPercent, 0.01)
    }

    @Test
    fun updatesProjectionLiveWhenNewShiftsAreAddedAndSupportsMultiYearSelection() {
        val paySettings = PaySettings(
            regularHourlyRate = 30.0,
            overtimeMultiplier = 1.5,
            taxCalculationMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
            payPeriodsPerYear = 52
        )

        val initialEntries = listOf(
            TimeEntry(dateIso = "2025-11-10", straightHours = 35.0, overtimeHours = 0.0),
            TimeEntry(dateIso = "2026-01-05", straightHours = 35.0, overtimeHours = 0.0) // $1,050/wk
        )

        val beforeOt = YearProjectionCalculator.calculate(
            entries = initialEntries,
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            today = LocalDate.of(2026, 2, 1)
        )

        assertEquals(listOf(2025, 2026), beforeOt.availableYears)
        assertEquals(2026, beforeOt.year)
        assertEquals(1050.0 * 52.0, beforeOt.projectedAnnualGross, 0.01)

        // Add a second week in 2026 with heavy OT ($1,050 + $450 = $1,500)
        val afterNewShift = YearProjectionCalculator.calculate(
            entries = initialEntries + TimeEntry(dateIso = "2026-01-12", straightHours = 35.0, overtimeHours = 10.0),
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            today = LocalDate.of(2026, 2, 1)
        )

        assertEquals(2, afterNewShift.ytdActivePeriods)
        assertEquals(2550.0, afterNewShift.ytdGross, 0.01)
        assertEquals(1275.0 * 52.0, afterNewShift.projectedAnnualGross, 0.01)
        assertTrue(afterNewShift.projectedAnnualGross > beforeOt.projectedAnnualGross)
        assertTrue(afterNewShift.projectedAnnualNet > beforeOt.projectedAnnualNet)
        assertTrue(afterNewShift.projectedAnnualTaxes > beforeOt.projectedAnnualTaxes)

        // Selecting 2025 isolates 2025 data and marks past year months as actual
        val year2025 = YearProjectionCalculator.calculate(
            entries = initialEntries,
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            selectedYear = 2025,
            today = LocalDate.of(2026, 2, 1)
        )
        assertEquals(2025, year2025.year)
        assertEquals(1, year2025.ytdShiftCount)
        assertTrue(year2025.monthlyPoints[10].hasLoggedShifts) // Nov
        assertTrue(year2025.cumulativePoints.all { it.isActual })
    }

    @Test
    fun includesCustomTaxesInYtdAndProjectedAnnualTaxes() {
        val paySettings = PaySettings(
            regularHourlyRate = 40.0,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 10.0,
            stateTaxValue = 5.0,
            localTaxValue = 0.0,
            traditional401kPercent = 0.0,
            payPeriodsPerYear = 52,
            customTaxes = listOf(
                com.shiftpay.timetracker.model.CustomTax(
                    name = "NY SUI",
                    value = 1.0,
                    mode = DeductionMode.PERCENTAGE,
                    appliesToTaxableWages = false
                ),
                com.shiftpay.timetracker.model.CustomTax(
                    name = "Transit Tax",
                    value = 10.0,
                    mode = DeductionMode.FIXED_AMOUNT
                )
            )
        )
        // 1 week: 25 hrs * $40 = $1,000 gross
        // Custom taxes = 1% ($10) + $10 fixed = $20/wk -> $1,040/yr projected
        val result = YearProjectionCalculator.calculate(
            entries = listOf(TimeEntry(dateIso = "2026-01-05", straightHours = 25.0, overtimeHours = 0.0)),
            paySettings = paySettings,
            payrollSettings = defaultPayroll,
            today = LocalDate.of(2026, 1, 10)
        )

        assertEquals(20.0, result.ytdCustomTaxes, 0.01)
        assertEquals(20.0 * 52.0, result.projectedAnnualCustomTaxes, 0.01)
        assertEquals(170.0, result.ytdTotalTaxes, 0.01) // $100 fed + $50 state + $20 custom
        assertEquals(170.0 * 52.0, result.projectedAnnualTaxes, 0.01)
    }
}
