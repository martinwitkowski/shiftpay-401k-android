package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PaystubParserTest {

    @Test
    fun parsesSamplePaystubWithSplit401kRatesAndTaxes() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT)

        assertEquals(2707.50, parsed.grossPay!!, 0.01)
        assertEquals(2117.80, parsed.netPay!!, 0.01)
        assertEquals(28.50, parsed.regularHourlyRate!!, 0.01)
        assertEquals(42.75, parsed.overtimeHourlyRate!!, 0.01)
        assertEquals(305.41, parsed.federalTaxAmount!!, 0.01)
        assertEquals(67.69, parsed.localTaxAmount!!, 0.01)
        assertEquals(162.45, parsed.traditional401kAmount!!, 0.01)
        assertEquals(54.15, parsed.roth401kAmount!!, 0.01)
        assertEquals(Contribution401kType.SPLIT, parsed.detected401kType)

        // Traditional 401k % = 162.45 / 2707.50 = 6.0%
        assertEquals(6.0, parsed.traditional401kPercent!!, 0.05)
        // Roth 401k % = 54.15 / 2707.50 = 2.0%
        assertEquals(2.0, parsed.roth401kPercent!!, 0.05)
        // Local tax % = 67.69 / 2707.50 = 2.5%
        assertEquals(2.5, parsed.localTaxPercent!!, 0.05)
        // Federal tax % = 305.41 / (2707.50 - 162.45) = 12.0%
        assertEquals(12.0, parsed.federalTaxPercent!!, 0.05)
    }

    @Test
    fun ignoresEmployerMatchAndHandlesRothOnlyStub() {
        val text = """
            Gross Earnings      $2,000.00   $24,000.00
            Fed Withholding       $240.00    $2,880.00
            City Tax               $40.00      $480.00
            Roth 401(k)           $160.00    $1,920.00
            401(k) Employer Match  $60.00      $720.00
        """.trimIndent()

        val parsed = PaystubParser.parse(text)

        assertEquals(2000.0, parsed.grossPay!!, 0.01)
        assertEquals(240.0, parsed.federalTaxAmount!!, 0.01)
        assertEquals(40.0, parsed.localTaxAmount!!, 0.01)
        assertNull(parsed.traditional401kAmount)
        assertEquals(160.0, parsed.roth401kAmount!!, 0.01)
        assertEquals(Contribution401kType.ROTH, parsed.detected401kType)
        assertEquals(8.0, parsed.roth401kPercent!!, 0.01)
        assertEquals(12.0, parsed.federalTaxPercent!!, 0.01)
        assertEquals(2.0, parsed.localTaxPercent!!, 0.01)
    }

    @Test
    fun recalculatesPercentagesWhenGrossPayIsSuppliedManually() {
        val text = """
            Federal Income Tax   150.00
            Local Tax             30.00
            401k                  90.00
        """.trimIndent()

        val initial = PaystubParser.parse(text)
        assertNull(initial.grossPay)
        assertNull(initial.federalTaxPercent)

        val updated = initial.withGrossPay(1500.0)
        assertNotNull(updated.traditional401kPercent)
        assertEquals(6.0, updated.traditional401kPercent!!, 0.01)
        assertEquals(2.0, updated.localTaxPercent!!, 0.01)
        // 150 / (1500 - 90) = 10.64%
        assertEquals(10.64, updated.federalTaxPercent!!, 0.05)
    }
}
