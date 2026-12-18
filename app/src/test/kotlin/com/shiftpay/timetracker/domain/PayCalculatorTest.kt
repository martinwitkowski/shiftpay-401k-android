package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class PayCalculatorTest {

    @Test
    fun calculatesStraightAndDefault15xOvertime() {
        val settings = PaySettings(
            regularHourlyRate = 30.0,
            overtimeMultiplier = 1.5,
            useCustomOvertimeRate = false,
            federalTaxValue = 10.0,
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

        // Straight: 8 * 30 = 240; OT: 2 * 45 = 90; Gross = 330
        assertEquals(240.0, summary.straightPay, 0.01)
        assertEquals(90.0, summary.overtimePay, 0.01)
        assertEquals(330.0, summary.grossPay, 0.01)

        // Traditional 401k = 5% of 330 = 16.50 -> Federal taxable = 313.50
        assertEquals(16.50, summary.traditional401kAmount, 0.01)
        assertEquals(0.0, summary.roth401kAmount, 0.01)
        assertEquals(313.50, summary.federalTaxableIncome, 0.01)

        // Federal tax = 10% of 313.50 = 31.35; Local tax = 2% of 330 = 6.60
        assertEquals(31.35, summary.federalTaxAmount, 0.01)
        assertEquals(6.60, summary.localTaxAmount, 0.01)

        // Net = 330 - (16.50 + 31.35 + 6.60) = 275.55
        assertEquals(275.55, summary.netPay, 0.01)
        assertEquals(1.65, summary.traditionalTaxSavingsEstimate, 0.01)
    }

    @Test
    fun roth401kIsPostTaxAndDoesNotReduceFederalTaxableIncome() {
        val settings = PaySettings(
            regularHourlyRate = 25.0,
            overtimeMultiplier = 1.5,
            federalTaxValue = 12.0,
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
            federalTaxMode = DeductionMode.FIXED_AMOUNT,
            federalTaxValue = 50.0,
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

        // Day 1: 160 + 70 = 230; Day 2: 200 + 100 = 300 -> Total Gross = 530
        assertEquals(530.0, summary.grossPay, 0.01)
        assertEquals(21.20, summary.traditional401kAmount, 0.01)
        assertEquals(10.60, summary.roth401kAmount, 0.01)
        assertEquals(50.0, summary.federalTaxAmount, 0.01)
        assertEquals(15.0, summary.localTaxAmount, 0.01)
        assertEquals(433.20, summary.netPay, 0.01)
    }
}
