package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.NyLocalTaxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaystubParserTest {

    @Test
    fun parsesNyUnionSamplePaystubWithAllTaxesUnionDuesAndBenefits() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT)

        assertEquals(1848.00, parsed.grossPay!!, 0.01)
        assertEquals(1094.35, parsed.netPay!!, 0.01)
        assertEquals(42.00, parsed.regularHourlyRate!!, 0.01)
        assertEquals(63.00, parsed.overtimeHourlyRate!!, 0.01)
        assertEquals(225.80, parsed.federalTaxAmount!!, 0.01)
        assertEquals(84.10, parsed.stateTaxAmount!!, 0.01)
        assertEquals(58.20, parsed.localTaxAmount!!, 0.01)
        assertEquals(NyLocalTaxType.NYC_RESIDENT, parsed.detectedNyLocalType)
        assertEquals(111.79, parsed.socialSecurityAmount!!, 0.01)
        assertEquals(26.14, parsed.medicareAmount!!, 0.01)
        assertEquals(7.98, parsed.nyPflAmount!!, 0.01)
        assertEquals(0.60, parsed.nySdiAmount!!, 0.01)
        assertTrue(parsed.detectedFica)
        assertTrue(parsed.detectedNyStatutory)

        assertEquals(110.88, parsed.traditional401kAmount!!, 0.01)
        assertEquals(36.96, parsed.roth401kAmount!!, 0.01)
        assertEquals(Contribution401kType.SPLIT, parsed.detected401kType)
        assertEquals(6.0, parsed.traditional401kPercent!!, 0.05)
        assertEquals(2.0, parsed.roth401kPercent!!, 0.05)

        // Union Dues: $46.20 / $1,848.00 = 2.50%
        assertEquals(46.20, parsed.unionDuesAmount!!, 0.01)
        assertEquals(2.5, parsed.unionDuesPercent!!, 0.05)

        // Medical Insurance auto-detected as Pre-Tax other deduction
        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("Health / Medical", parsed.otherDeductions.first().name)
        assertTrue(parsed.otherDeductions.first().isPreTax)
        assertEquals(45.00, parsed.otherDeductions.first().amount, 0.01)

        // All deductions sum cleanly to Gross - Net -> no unaccounted gap
        assertNull(parsed.unaccountedDeductionAmount)
    }

    @Test
    fun detectsUnaccountedNetPayGapForUnknownDeductionLines() {
        val text = """
            Gross Pay          2,000.00
            Federal Tax         -240.00
            NY State Tax        -100.00
            Union Dues           -50.00
            Mystery XYZ Fee      -60.00
            Net Pay            1,550.00
        """.trimIndent()

        val parsed = PaystubParser.parse(text)

        assertEquals(2000.0, parsed.grossPay!!, 0.01)
        assertEquals(50.0, parsed.unionDuesAmount!!, 0.01)
        assertEquals(2.5, parsed.unionDuesPercent!!, 0.01)
        // Expected total deductions = 450, detected = 390 -> unaccounted gap = 60.00 (3.0%)
        assertEquals(60.0, parsed.unaccountedDeductionAmount!!, 0.01)
        assertEquals(3.0, parsed.unaccountedDeductionPercent!!, 0.01)
    }

    @Test
    fun recalculatesPercentagesWhenGrossPayIsSuppliedManually() {
        val text = """
            Federal Income Tax   150.00
            Local Tax             30.00
            Union Dues            45.00
            401k                  90.00
        """.trimIndent()

        val initial = PaystubParser.parse(text)
        assertNull(initial.grossPay)
        assertNull(initial.unionDuesPercent)

        val updated = initial.withGrossPay(1500.0)
        assertNotNull(updated.traditional401kPercent)
        assertEquals(6.0, updated.traditional401kPercent!!, 0.01)
        assertEquals(2.0, updated.localTaxPercent!!, 0.01)
        assertEquals(3.0, updated.unionDuesPercent!!, 0.01)
        // 150 / (1500 - 90) = 10.64%
        assertEquals(10.64, updated.federalTaxPercent!!, 0.05)
    }
}
