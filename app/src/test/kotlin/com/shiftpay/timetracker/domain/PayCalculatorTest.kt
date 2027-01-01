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
            unionDuesValue = 0.0,
            unionCopePerHour = 0.0,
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
            unionDuesValue = 0.0,
            unionCopePerHour = 0.0,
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
            unionDuesValue = 0.0,
            unionCopePerHour = 0.0,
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
            includeNySdi = true,
            payPeriodsPerYear = 52,
            unionDuesMode = DeductionMode.PERCENTAGE,
            unionDuesValue = 2.5,
            unionCopePerHour = 0.0,
            customDeductions = listOf(
                CustomDeduction(name = "Health / Medical", value = 40.0, mode = DeductionMode.FIXED_AMOUNT, isPreTax = true)
            ),
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 6.0
        )

        // Regular week: 35 hrs * $35 = $1,225/wk (~$63.7k/yr -> 12% Fed / 5.4% NY marginal bracket)
        val regularWeek = PayCalculator.calculatePeriodSummary(
            listOf(TimeEntry(dateIso = "2026-12-18", straightHours = 35.0, overtimeHours = 0.0)),
            settings
        )

        // Heavy OT week: 35 hrs + 20 hrs OT = $1,225 + $1,050 = $2,275/wk (~$118.3k/yr -> 22% Fed / 7.03% NY Method II bracket)
        val overtimeWeek = PayCalculator.calculatePeriodSummary(
            listOf(TimeEntry(dateIso = "2026-12-18", straightHours = 35.0, overtimeHours = 20.0)),
            settings
        )

        assertEquals(12.0, regularWeek.federalMarginalBracketPercent, 0.01)
        assertEquals(22.0, overtimeWeek.federalMarginalBracketPercent, 0.01)
        assertEquals(5.4, regularWeek.stateMarginalBracketPercent, 0.01)
        assertTrue(overtimeWeek.stateMarginalBracketPercent > regularWeek.stateMarginalBracketPercent)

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
    fun matchesFredGellerElectricalLocal3PaystubExactly() {
        // Real paystub: Fred Geller Electrical, 12/17/2026 - 12/23/2026
        // 35h regular @ $64 = $2,240.00; 26h OT @ $96 = $2,496.00; Total = 61h, Gross = $4,736.00
        val preset = PaySettings.fredGellerLocal3Preset()
        val shifts = listOf(
            TimeEntry(dateIso = "2026-12-17", straightHours = 7.0, overtimeHours = 5.0),
            TimeEntry(dateIso = "2026-12-18", straightHours = 7.0, overtimeHours = 5.0),
            TimeEntry(dateIso = "2026-12-19", straightHours = 0.0, overtimeHours = 8.0),
            TimeEntry(dateIso = "2026-12-21", straightHours = 7.0, overtimeHours = 4.0),
            TimeEntry(dateIso = "2026-12-22", straightHours = 7.0, overtimeHours = 4.0),
            TimeEntry(dateIso = "2026-12-23", straightHours = 7.0, overtimeHours = 0.0)
        )

        val summary = PayCalculator.calculatePeriodSummary(shifts, preset)

        assertEquals(35.0, summary.totalStraightHours, 0.001)
        assertEquals(26.0, summary.totalOvertimeHours, 0.001)
        assertEquals(61.0, summary.totalHours, 0.001)
        assertEquals(2_240.00, summary.straightPay, 0.01)
        assertEquals(2_496.00, summary.overtimePay, 0.01)
        assertEquals(4_736.00, summary.grossPay, 0.01)
        assertEquals(47.36, summary.traditional401kAmount, 0.01)
        assertEquals(473.60, summary.roth401kAmount, 0.01)
        assertEquals(4_688.64, summary.federalTaxableIncome, 0.01)
        assertEquals(948.52, summary.federalTaxAmount, 0.01)
        assertEquals(303.32, summary.stateTaxAmount, 0.01)
        assertEquals(189.14, summary.localTaxAmount, 0.01)
        assertEquals(293.63, summary.socialSecurityAmount, 0.01)
        assertEquals(68.67, summary.medicareAmount, 0.01)
        assertEquals(9.47, summary.nyPflAmount, 0.01)
        assertEquals(0.00, summary.nySdiAmount, 0.01)
        assertEquals(1.22, summary.unionCopeAmount, 0.01)
        assertEquals(107.78, summary.unionDuesAmount, 0.01)
        assertEquals(0.00, summary.fsaTransitAmount, 0.01)
        assertEquals(2_294.51, summary.netPay, 0.01)
    }

    @Test
    fun supportsPerHourDeductionsAndFsaTransitPreTaxReducingIncomeAndFicaWages() {
        val settings = PaySettings(
            regularHourlyRate = 50.0,
            taxCalculationMode = TaxCalculationMode.FLAT_CUSTOM,
            includeFicaTaxes = true,
            includeNyStatutoryTaxes = false,
            federalTaxValue = 10.0,
            stateTaxValue = 5.0,
            localTaxValue = 0.0,
            unionDuesMode = DeductionMode.PER_HOUR,
            unionDuesValue = 1.50,
            unionCopePerHour = 0.10,
            fsaTransitPreTax = 100.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 5.0,
            customDeductions = listOf(
                CustomDeduction(name = "Tool Assessment", value = 0.50, mode = DeductionMode.PER_HOUR, isPreTax = false)
            ),
            customTaxes = listOf(
                com.shiftpay.timetracker.model.CustomTax(name = "Hourly Levy", value = 0.25, mode = DeductionMode.PER_HOUR)
            )
        )

        // 40h straight @ $50 = $2,000 gross
        // Trad 401k = $100, FSA Transit Pre-Tax = $100
        // Income taxable = $2,000 - $100 - $100 = $1,800 -> Fed $180, State $90
        // FICA taxable = $2,000 - $100 = $1,900 -> SS 6.2% = $117.80, Med 1.45% = $27.55
        // Union = 40 * $1.50 + 40 * $0.10 = $60 + $4 = $64
        // Tool Assessment = 40 * $0.50 = $20; Hourly Levy = 40 * $0.25 = $10
        val summary = PayCalculator.calculatePeriodSummary(
            listOf(TimeEntry(dateIso = "2026-12-18", straightHours = 40.0, overtimeHours = 0.0)),
            settings
        )

        assertEquals(2000.0, summary.grossPay, 0.01)
        assertEquals(100.0, summary.fsaTransitAmount, 0.01)
        assertEquals(100.0, summary.preTaxCustomDeductionsAmount, 0.01)
        assertEquals(1800.0, summary.federalTaxableIncome, 0.01)
        assertEquals(180.0, summary.federalTaxAmount, 0.01)
        assertEquals(90.0, summary.stateTaxAmount, 0.01)
        assertEquals(117.80, summary.socialSecurityAmount, 0.01)
        assertEquals(27.55, summary.medicareAmount, 0.01)
        assertEquals(4.0, summary.unionCopeAmount, 0.01)
        assertEquals(64.0, summary.unionDuesAmount, 0.01)
        assertEquals(20.0, summary.postTaxCustomDeductionsAmount, 0.01)
        assertEquals(10.0, summary.customTaxesAmount, 0.01)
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
            unionDuesValue = 0.0,
            unionCopePerHour = 0.0,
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
    fun legacyPaySettingsJsonWithoutNewFieldsDecodesCleanly() {
        val legacyJson = """{"regularHourlyRate":32.5,"federalTaxValue":12.0}"""
        val decoded = TEST_JSON.decodeFromString<PaySettings>(legacyJson)
        assertEquals(32.5, decoded.regularHourlyRate, 0.01)
        assertEquals(0.02, decoded.unionCopePerHour, 0.001)
        assertEquals(0.0, decoded.fsaTransitPreTax, 0.001)
        assertEquals(0.20, decoded.nyPflRatePercent, 0.001)
        assertEquals(false, decoded.includeNySdi)
        assertTrue(decoded.customTaxes.isEmpty())
    }

    @Test
    fun autoCleansCorruptedLegacyGapDeductionAndRestoresFredGellerTakeHome() {
        val shifts = listOf(
            TimeEntry(dateIso = "2026-12-17", straightHours = 7.0, overtimeHours = 5.0),
            TimeEntry(dateIso = "2026-12-18", straightHours = 7.0, overtimeHours = 5.0),
            TimeEntry(dateIso = "2026-12-19", straightHours = 0.0, overtimeHours = 8.0),
            TimeEntry(dateIso = "2026-12-21", straightHours = 7.0, overtimeHours = 4.0),
            TimeEntry(dateIso = "2026-12-22", straightHours = 7.0, overtimeHours = 4.0),
            TimeEntry(dateIso = "2026-12-23", straightHours = 7.0, overtimeHours = 0.0)
        )
        val corruptedSettings = PaySettings.fredGellerLocal3Preset().copy(
            customDeductions = listOf(
                CustomDeduction(
                    name = "Other Paycheck Deductions",
                    value = 62.01,
                    mode = DeductionMode.PERCENTAGE,
                    isPreTax = false
                )
            )
        )

        val brokenSummary = PayCalculator.calculatePeriodSummary(shifts, corruptedSettings)
        assertTrue(brokenSummary.totalDeductions > brokenSummary.grossPay)
        assertEquals(0.0, brokenSummary.netPay, 0.01)

        val corruptedState = com.shiftpay.timetracker.model.AppStateData(
            entries = shifts,
            paySettings = corruptedSettings
        )
        val (cleanedState, toast) = com.shiftpay.timetracker.ui.ShiftPayViewModel.cleanCorruptedLegacyGapDeduction(corruptedState)
        assertTrue(toast != null && toast.contains("Other Paycheck Deductions"))
        assertTrue(cleanedState.paySettings.customDeductions.isEmpty())

        val restoredSummary = PayCalculator.calculatePeriodSummary(shifts, cleanedState.paySettings)
        assertEquals(4_736.00, restoredSummary.grossPay, 0.01)
        assertEquals(2_294.51, restoredSummary.netPay, 0.01)
    }

    companion object {
        private val TEST_JSON = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    }
}
