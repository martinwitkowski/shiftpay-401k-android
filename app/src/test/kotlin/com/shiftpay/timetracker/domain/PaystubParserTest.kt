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
    fun parsesNyUnionSamplePaystubWithAllTaxesUnionDuesAndHra() {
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

        // HRA auto-detected as Pre-Tax other deduction with exact percentage
        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("HRA Deduction", parsed.otherDeductions.first().name)
        assertTrue(parsed.otherDeductions.first().isPreTax)
        assertEquals(45.00, parsed.otherDeductions.first().amount, 0.01)
        assertEquals(2.44, parsed.otherDeductions.first().percentOfGross!!, 0.05)

        // All deductions sum cleanly to Gross - Net -> no unaccounted gap
        assertNull(parsed.unaccountedDeductionAmount)
    }

    @Test
    fun parsesTwoColumnSideBySidePaystubRowsAndInfersGrossPay() {
        // Real photo OCR frequently puts Taxes on left and Union/HRA Deductions on right of same row
        val twoColumnText = """
            Regular 35.00 40.00 1,400.00   Overtime 5.00 60.00 300.00
            Federal Tax 210.00 5,400.00   Union Dues 42.50 1,100.00
            NY State 76.00 1,980.00   HRA 34.00 884.00
            Social Security 105.40 2,740.00   401(k) 102.00 2,652.00
            Net Pay 1,130.10
        """.trimIndent()

        val parsed = PaystubParser.parse(twoColumnText)

        // Gross Pay inferred from Regular (1400) + Overtime (300) = 1700.00
        assertEquals(1700.00, parsed.grossPay!!, 0.01)
        assertTrue(parsed.grossPayWasInferred)

        assertEquals(210.00, parsed.federalTaxAmount!!, 0.01)
        assertEquals(76.00, parsed.stateTaxAmount!!, 0.01)
        assertEquals(105.40, parsed.socialSecurityAmount!!, 0.01)

        // Right-column deductions were NOT skipped!
        assertEquals(42.50, parsed.unionDuesAmount!!, 0.01)
        assertEquals(2.50, parsed.unionDuesPercent!!, 0.05)
        assertEquals(102.00, parsed.traditional401kAmount!!, 0.01)
        assertEquals(6.00, parsed.traditional401kPercent!!, 0.05)
        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("HRA Deduction", parsed.otherDeductions.first().name)
        assertEquals(34.00, parsed.otherDeductions.first().amount, 0.01)
        assertEquals(2.00, parsed.otherDeductions.first().percentOfGross!!, 0.05)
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
        assertEquals(60.0, parsed.unaccountedDeductionAmount!!, 0.01)
        assertEquals(3.0, parsed.unaccountedDeductionPercent!!, 0.01)
    }

    @Test
    fun recalculatesPercentagesWhenGrossPayIsSuppliedManually() {
        val text = """
            Federal Income Tax   150.00
            Local Tax             30.00
            Union Dues            45.00
            HRA                   30.00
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
        assertEquals(2.0, updated.otherDeductions.first().percentOfGross!!, 0.01)
    }
}
