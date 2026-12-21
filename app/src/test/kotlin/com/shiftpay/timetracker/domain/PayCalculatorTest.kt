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

    @Test
    fun appliesUnlimitedCustomTaxesAcrossAllModesAndMergesAcrossPeriods() {
        val settings = PaySettings(
            regularHourlyRate = 50.0,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = false,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 10.0,
            stateTaxValue = 5.0,
            localTaxValue = 0.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 10.0,
            customDeductions = listOf(
                CustomDeduction(name = "HRA", value = 100.0, mode = DeductionMode.FIXED_AMOUNT, isPreTax = true)
            ),
            customTaxes = listOf(
                com.shiftpay.timetracker.model.CustomTax(
                    name = "NY SUI",
                    value = 0.5,
                    mode = DeductionMode.PERCENTAGE,
                    appliesToTaxableWages = false
                ),
                com.shiftpay.timetracker.model.CustomTax(
                    name = "NJ State Tax",
                    value = 4.0,
                    mode = DeductionMode.PERCENTAGE,
                    appliesToTaxableWages = true
                ),
                com.shiftpay.timetracker.model.CustomTax(
                    name = "Local Occupational Tax",
                    value = 12.50,
                    mode = DeductionMode.FIXED_AMOUNT
                )
            )
        )

        // Week 1: 40 hrs * $50 = $2,000 gross
        // Trad 401(k) = $200, Pre-tax HRA = $100 => Income Taxable Wages = $1,700
        // Fed = $170, NY = $85
        // Custom taxes:
        //   NY SUI = 0.5% of $2,000 = $10.00
        //   NJ State Tax = 4.0% of $1,700 = $68.00
        //   Local Occupational Tax = $12.50
        // Total custom taxes = $90.50; Total taxes = $170 + $85 + $90.50 = $345.50
        // Total deductions = $345.50 + $200 + $100 = $645.50; Net = $1,354.50
        val week1 = TimeEntry(dateIso = "2026-12-07", straightHours = 40.0, overtimeHours = 0.0)
        val single = PayCalculator.calculatePeriodSummary(listOf(week1), settings)

        assertEquals(2000.0, single.grossPay, 0.01)
        assertEquals(1700.0, single.federalTaxableIncome, 0.01)
        assertEquals(3, single.itemizedCustomTaxes.size)
        assertEquals(10.00, single.itemizedCustomTaxes[0].amount, 0.01)
        assertEquals(68.00, single.itemizedCustomTaxes[1].amount, 0.01)
        assertEquals(12.50, single.itemizedCustomTaxes[2].amount, 0.01)
        assertEquals(90.50, single.customTaxesAmount, 0.01)
        assertEquals(345.50, single.totalTaxes, 0.01)
        assertEquals(645.50, single.totalDeductions, 0.01)
        assertEquals(1354.50, single.netPay, 0.01)

        // Two separate payroll weeks merged
        val week2 = TimeEntry(dateIso = "2026-12-14", straightHours = 40.0, overtimeHours = 0.0)
        val merged = PayCalculator.calculatePeriodSummary(
            entries = listOf(week1, week2),
            settings = settings,
            payrollSettings = com.shiftpay.timetracker.model.PayrollPeriodSettings(),
            groupByPayrollPeriods = true
        )
        assertEquals(181.00, merged.customTaxesAmount, 0.01)
        assertEquals(3, merged.itemizedCustomTaxes.size)
        assertEquals(2709.00, merged.netPay, 0.01)
    }

    @Test
    fun legacyPaySettingsJsonWithoutCustomTaxesDecodesCleanly() {
        val legacyJson = """{"regularHourlyRate":32.5,"federalTaxValue":12.0}"""
        val decoded = TEST_JSON.decodeFromString<PaySettings>(legacyJson)
        assertEquals(32.5, decoded.regularHourlyRate, 0.01)
        assertTrue(decoded.customTaxes.isEmpty())
    }

    companion object {
        private val TEST_JSON = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    }
}
