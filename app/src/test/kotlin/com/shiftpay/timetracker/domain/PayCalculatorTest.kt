package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.FilingStatus
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PayCalculatorTest {

    @Test
    fun calculatesStraightAndDefault15xOvertimeInFlatMode() {
        val settings = PaySettings(
            regularHourlyRate = 30.0,
            overtimeMultiplier = 1.5,
            useCustomOvertimeRate = false,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 10.0,
            stateTaxValue = 0.0,
            localTaxValue = 2.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 5.0
        )
        val entry = TimeEntry(
            dateIso = "2026-12-18",
            straightHours = 8.0,
            overtimeHours = 2.0
        )

        val summary = PayCalculator.calculatePeriodSummary(listOf(entry), settings)

        assertEquals(240.0, summary.straightPay, 0.01)
        assertEquals(90.0, summary.overtimePay, 0.01)
        assertEquals(330.0, summary.grossPay, 0.01)
        assertEquals(16.50, summary.traditional401kAmount, 0.01)
        assertEquals(313.50, summary.federalTaxableIncome, 0.01)
        assertEquals(31.35, summary.federalTaxAmount, 0.01)
        assertEquals(6.60, summary.localTaxAmount, 0.01)
        assertEquals(275.55, summary.netPay, 0.01)
        assertEquals(1.65, summary.traditionalTaxSavingsEstimate, 0.01)
    }

    @Test
    fun roth401kIsPostTaxAndDoesNotReduceFederalTaxableIncome() {
        val settings = PaySettings(
            regularHourlyRate = 25.0,
            overtimeMultiplier = 1.5,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 12.0,
            stateTaxValue = 0.0,
            localTaxValue = 3.0,
            contribution401kType = Contribution401kType.ROTH,
            roth401kPercent = 10.0
        )
        val entry = TimeEntry(
            dateIso = "2026-12-18",
            straightHours = 40.0,
            overtimeHours = 0.0
        )

        val summary = PayCalculator.calculatePeriodSummary(listOf(entry), settings)

        assertEquals(1000.0, summary.grossPay, 0.01)
        assertEquals(0.0, summary.traditional401kAmount, 0.01)
        assertEquals(100.0, summary.roth401kAmount, 0.01)
        assertEquals(1000.0, summary.federalTaxableIncome, 0.01)
        assertEquals(120.0, summary.federalTaxAmount, 0.01)
        assertEquals(30.0, summary.localTaxAmount, 0.01)
        assertEquals(750.0, summary.netPay, 0.01)
    }

    @Test
    fun supportsCustomOvertimeRateAndPerDayOverrideAndSplit401k() {
        val settings = PaySettings(
            regularHourlyRate = 20.0,
            useCustomOvertimeRate = true,
            customOvertimeHourlyRate = 35.0,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxMode = DeductionMode.FIXED_AMOUNT,
            federalTaxValue = 50.0,
            stateTaxValue = 0.0,
            localTaxMode = DeductionMode.FIXED_AMOUNT,
            localTaxValue = 15.0,
            contribution401kType = Contribution401kType.SPLIT,
            traditional401kPercent = 4.0,
            roth401kPercent = 2.0
        )
        val normalDay = TimeEntry(dateIso = "2026-12-17", straightHours = 8.0, overtimeHours = 2.0)
        val holidayOverride = TimeEntry(
            dateIso = "2026-12-18",
            straightHours = 8.0,
            overtimeHours = 2.0,
            customRegularRate = 25.0,
            customOvertimeRate = 50.0
        )

        val summary = PayCalculator.calculatePeriodSummary(listOf(normalDay, holidayOverride), settings)

        assertEquals(530.0, summary.grossPay, 0.01)
        assertEquals(21.20, summary.traditional401kAmount, 0.01)
        assertEquals(10.60, summary.roth401kAmount, 0.01)
        assertEquals(50.0, summary.federalTaxAmount, 0.01)
        assertEquals(15.0, summary.localTaxAmount, 0.01)
        assertEquals(433.20, summary.netPay, 0.01)
    }

    @Test
    fun overtimePushesProgressiveFederalAndNyTaxesIntoHigherBracketWithUnionDues() {
        val settings = PaySettings(
            regularHourlyRate = 35.0,
            overtimeMultiplier = 1.5,
            taxCalculationMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
            filingStatus = FilingStatus.SINGLE,
            nyLocalTaxType = NyLocalTaxType.NYC_RESIDENT,
            includeFicaTaxes = true,
            includeNyStatutoryTaxes = true,
            payPeriodsPerYear = 52,
            unionDuesMode = DeductionMode.PERCENTAGE,
            unionDuesValue = 2.5,
            customDeductions = listOf(
                CustomDeduction(name = "Health / Medical", value = 40.0, mode = DeductionMode.FIXED_AMOUNT, isPreTax = true)
            ),
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 6.0
        )

        // Regular week: 35 hrs * $35 = $1,225/wk (~$63.7k/yr -> 12% Fed marginal bracket)
        val regularWeek = PayCalculator.calculatePeriodSummary(
            listOf(TimeEntry(dateIso = "2026-12-18", straightHours = 35.0, overtimeHours = 0.0)),
            settings
        )

        // Heavy OT week: 35 hrs + 20 hrs OT = $1,225 + $1,050 = $2,275/wk (~$118.3k/yr -> 22% Fed / 5.9% NY marginal bracket!)
        val overtimeWeek = PayCalculator.calculatePeriodSummary(
            listOf(TimeEntry(dateIso = "2026-12-18", straightHours = 35.0, overtimeHours = 20.0)),
            settings
        )

        assertEquals(12.0, regularWeek.federalMarginalBracketPercent, 0.01)
        assertEquals(22.0, overtimeWeek.federalMarginalBracketPercent, 0.01)
        assertEquals(5.4, regularWeek.stateMarginalBracketPercent, 0.01)
        assertEquals(5.9, overtimeWeek.stateMarginalBracketPercent, 0.01)

        // Effective total tax rate is strictly higher on the overtime paycheck
        assertTrue(overtimeWeek.effectiveTotalTaxRatePercent > regularWeek.effectiveTotalTaxRatePercent)

        // Union dues (2.5% of gross), FICA, and NY PFL/SDI are all applied
        assertEquals(1225.0 * 0.025, regularWeek.unionDuesAmount, 0.01)
        assertEquals(2275.0 * 0.025, overtimeWeek.unionDuesAmount, 0.01)
        assertTrue(overtimeWeek.socialSecurityAmount > 0.0)
        assertTrue(overtimeWeek.medicareAmount > 0.0)
        assertTrue(overtimeWeek.nyPflAmount > 0.0)
        assertEquals(0.60, overtimeWeek.nySdiAmount, 0.01)
        assertTrue(overtimeWeek.netPay > regularWeek.netPay)
    }
}
