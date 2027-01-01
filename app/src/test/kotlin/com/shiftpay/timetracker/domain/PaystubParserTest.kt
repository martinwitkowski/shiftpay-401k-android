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
    fun dynamicallyCapturesUnknownNamedDeductionLineWithNegativeAmount() {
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
        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("Mystery XYZ Fee", parsed.otherDeductions.first().name)
        assertEquals(60.0, parsed.otherDeductions.first().amount, 0.01)
        assertEquals(3.0, parsed.otherDeductions.first().percentOfGross!!, 0.01)
        assertNull(parsed.unaccountedDeductionAmount)
    }

    @Test
    fun detectsUnaccountedNetPayGapWhenDeductionLineIsMissingFromOcr() {
        val text = """
            Gross Pay          2,000.00
            Federal Tax         -240.00
            NY State Tax        -100.00
            Union Dues           -50.00
            Net Pay            1,550.00
        """.trimIndent()

        val parsed = PaystubParser.parse(text)

        assertEquals(2000.0, parsed.grossPay!!, 0.01)
        assertEquals(50.0, parsed.unionDuesAmount!!, 0.01)
        assertEquals(60.0, parsed.unaccountedDeductionAmount!!, 0.01)
        assertEquals(3.0, parsed.unaccountedDeductionPercent!!, 0.01)
    }

    @Test
    fun capturesComplexUnionPaystubWithUnlimitedCustomTaxesAndDeductionsAndSkipsEmployerMemo() {
        val complexStub = """
            LOCAL 3 ELECTRICAL CONTRACTORS - WEEKLY PAYSTUB
            Pay Period: 12/10/2026 - 12/16/2026

            EARNINGS              HOURS     RATE      CURRENT       YTD
            Regular               35.00    50.00     1,750.00   84,000.00
            Overtime               5.00    75.00       375.00   15,000.00
            Gross Pay                                2,125.00   99,000.00

            TAXES                                     CURRENT       YTD
            Federal Income Tax                        -290.00   13,500.00
            NY State Tax                              -110.00    5,100.00
            NYC Local Tax                              -70.00    3,200.00
            Social Security (OASDI)                   -131.75    6,138.00
            Medicare                                   -30.81    1,435.50
            NY PFL                                      -9.18      427.68
            NY SDI                                      -0.60       28.80
            NJ State Tax                               -42.50    1,950.00
            NY SUI                                      -6.38      290.00
            NYC Transit Tax                            -12.75      580.00

            PRE-TAX DEDUCTIONS                        CURRENT       YTD
            HRA Deduction                              -45.00    2,160.00
            Union Optical Plan                         -12.00      576.00

            POST-TAX DEDUCTIONS                       CURRENT       YTD
            Traditional 401(k)                        -127.50    5,940.00
            Union Dues                                 -53.13    2,475.00
            JIB Welfare                                -35.00    1,680.00
            Apprentice Fund                            -18.00      864.00
            401k Loan                                  -50.00    2,400.00
            Aflac                                      (14.25)     684.00
            PAC                                        -10.00      480.00

            EMPLOYER CONTRIBUTIONS                    CURRENT       YTD
            Employer 401(k) Match                       63.75    2,970.00
            Employer Medical                           245.00   11,760.00
            ER Social Security                         131.75    6,138.00

            DIRECT DEPOSIT                            CURRENT
            Checking ****1234                          900.00
            Savings ****5678                           156.15

            Net Pay                                  1,056.15   49,100.00
        """.trimIndent()

        val parsed = PaystubParser.parse(complexStub)

        assertEquals(2125.00, parsed.grossPay!!, 0.01)
        assertEquals(1056.15, parsed.netPay!!, 0.01)
        assertEquals(50.00, parsed.regularHourlyRate!!, 0.01)
        assertEquals(75.00, parsed.overtimeHourlyRate!!, 0.01)

        // Standard taxes
        assertEquals(290.00, parsed.federalTaxAmount!!, 0.01)
        assertEquals(110.00, parsed.stateTaxAmount!!, 0.01)
        assertEquals(70.00, parsed.localTaxAmount!!, 0.01)
        assertEquals(131.75, parsed.socialSecurityAmount!!, 0.01)
        assertEquals(30.81, parsed.medicareAmount!!, 0.01)
        assertEquals(9.18, parsed.nyPflAmount!!, 0.01)
        assertEquals(0.60, parsed.nySdiAmount!!, 0.01)

        // Custom taxes dynamically captured
        val customTaxByName = parsed.customTaxes.associateBy { it.name }
        assertEquals(3, parsed.customTaxes.size)
        assertEquals(42.50, customTaxByName["NJ State Tax"]!!.amount, 0.01)
        assertEquals(2.00, customTaxByName["NJ State Tax"]!!.percentOfGross!!, 0.05)
        assertEquals(6.38, customTaxByName["NY SUI"]!!.amount, 0.01)
        assertEquals(12.75, customTaxByName["NYC Transit Tax"]!!.amount, 0.01)
        assertEquals(0.60, customTaxByName["NYC Transit Tax"]!!.percentOfGross!!, 0.05)

        // Standard 401k & union dues (401k Loan must NOT overwrite Traditional 401k!)
        assertEquals(127.50, parsed.traditional401kAmount!!, 0.01)
        assertEquals(53.13, parsed.unionDuesAmount!!, 0.01)

        // All custom deductions dynamically captured (pre-tax & post-tax)
        val dedByName = parsed.otherDeductions.associateBy { it.name }
        assertEquals(7, parsed.otherDeductions.size)
        assertEquals(45.00, dedByName["HRA Deduction"]!!.amount, 0.01)
        assertTrue(dedByName["HRA Deduction"]!!.isPreTax)
        assertEquals(12.00, dedByName["Union Optical Plan"]!!.amount, 0.01)
        assertTrue(dedByName["Union Optical Plan"]!!.isPreTax)
        assertEquals(35.00, dedByName["JIB Welfare"]!!.amount, 0.01)
        assertEquals(18.00, dedByName["Apprentice Fund"]!!.amount, 0.01)
        assertEquals(50.00, dedByName["401k Loan"]!!.amount, 0.01)
        assertEquals(14.25, dedByName["Aflac"]!!.amount, 0.01)
        assertEquals(10.00, dedByName["PAC"]!!.amount, 0.01)

        // Employer contributions & direct deposit splits were NOT captured
        assertTrue(parsed.otherDeductions.none { it.name.contains("Employer", ignoreCase = true) })
        assertTrue(parsed.otherDeductions.none { it.name.contains("Checking", ignoreCase = true) })
        assertTrue(parsed.customTaxes.none { it.name.contains("ER ", ignoreCase = true) })

        // Every penny reconciles with Gross - Net -> no unaccounted gap!
        assertNull(parsed.unaccountedDeductionAmount)
    }

    @Test
    fun recalculatesPercentagesWhenGrossPayIsSuppliedManually() {
        val text = """
            TAXES
            Federal Income Tax   150.00
            Local Tax             30.00
            NY SUI                 7.50
            DEDUCTIONS
            Union Dues            45.00
            HRA                   30.00
            401k                  90.00
        """.trimIndent()

        val initial = PaystubParser.parse(text)
        assertNull(initial.grossPay)
        assertNull(initial.unionDuesPercent)
        assertEquals(1, initial.customTaxes.size)
        assertEquals("NY SUI", initial.customTaxes.first().name)
        assertNull(initial.customTaxes.first().percentOfGross)

        val updated = initial.withGrossPay(1500.0)
        assertNotNull(updated.traditional401kPercent)
        assertEquals(6.0, updated.traditional401kPercent!!, 0.01)
        assertEquals(2.0, updated.localTaxPercent!!, 0.01)
        assertEquals(0.5, updated.customTaxes.first().percentOfGross!!, 0.01)
        assertEquals(3.0, updated.unionDuesPercent!!, 0.01)
        assertEquals(2.0, updated.otherDeductions.first().percentOfGross!!, 0.01)
    }

    @Test
    fun parsesSampleStubDatesAndHoursAndPreservesAcrossWithGrossPay() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT)

        assertEquals("2026-12-10", parsed.payPeriodStartDateIso)
        assertEquals("2026-12-16", parsed.payPeriodEndDateIso)
        assertEquals("2026-12-18", parsed.payDateIso)
        assertEquals(35.0, parsed.straightHours!!, 0.01)
        assertEquals(6.0, parsed.overtimeHours!!, 0.01)

        val adjusted = parsed.withGrossPay(2000.0)
        assertEquals("2026-12-10", adjusted.payPeriodStartDateIso)
        assertEquals("2026-12-16", adjusted.payPeriodEndDateIso)
        assertEquals("2026-12-18", adjusted.payDateIso)
        assertEquals(35.0, adjusted.straightHours!!, 0.01)
        assertEquals(6.0, adjusted.overtimeHours!!, 0.01)

        val cleared = parsed.withGrossPay(null)
        assertEquals("2026-12-10", cleared.payPeriodStartDateIso)
        assertEquals("2026-12-16", cleared.payPeriodEndDateIso)
        assertEquals("2026-12-18", cleared.payDateIso)
        assertEquals(35.0, cleared.straightHours!!, 0.01)
        assertEquals(6.0, cleared.overtimeHours!!, 0.01)
    }

    @Test
    fun parsesDiversePayPeriodDateFormatsAndSwapsReversedRanges() {
        val cases = listOf(
            "Period: 12/10/26 to 12/16/26\nCheck Date: 12/18/26" to Triple("2026-12-10", "2026-12-16", "2026-12-18"),
            "From 12-10-2026 thru 12-16-2026\nAdvice Date: 12-18-2026" to Triple("2026-12-10", "2026-12-16", "2026-12-18"),
            "Pay Period: 2026-12-10 - 2026-12-16\nIssue Date: 2026-12-18" to Triple("2026-12-10", "2026-12-16", "2026-12-18"),
            "Pay Period: Dec 10, 2026 - Dec 16, 2026\nPay Date: December 18, 2026" to Triple("2026-12-10", "2026-12-16", "2026-12-18"),
            "Period: 10 Dec 2026 to 16 Dec 2026\nCheck Date: 18 Dec 2026" to Triple("2026-12-10", "2026-12-16", "2026-12-18"),
            "Pay Period: 1/5/2026 - 1/11/2026" to Triple("2026-01-05", "2026-01-11", null),
            // Reversed range should swap safely
            "Pay Period: 12/16/2026 - 12/10/2026" to Triple("2026-12-10", "2026-12-16", null)
        )

        for ((text, expected) in cases) {
            val parsed = PaystubParser.parse(text)
            assertEquals("Start mismatch for: $text", expected.first, parsed.payPeriodStartDateIso)
            assertEquals("End mismatch for: $text", expected.second, parsed.payPeriodEndDateIso)
            assertEquals("PayDate mismatch for: $text", expected.third, parsed.payDateIso)
        }
    }

    @Test
    fun parsesSeparateStartEndWeekEndingNextLineDatesAndRejectsInvalidDates() {
        val separateLines = """
            Period Beginning
            12/10/2026
            Period Ending
            12/16/2026
            Pay Date
            12/18/2026
        """.trimIndent()
        val parsedSeparate = PaystubParser.parse(separateLines)
        assertEquals("2026-12-10", parsedSeparate.payPeriodStartDateIso)
        assertEquals("2026-12-16", parsedSeparate.payPeriodEndDateIso)
        assertEquals("2026-12-18", parsedSeparate.payDateIso)

        val weekEndingOnly = """
            W/E: 12/16/26
            Check Date: 12/18/26
        """.trimIndent()
        val parsedWe = PaystubParser.parse(weekEndingOnly)
        assertNull(parsedWe.payPeriodStartDateIso)
        assertEquals("2026-12-16", parsedWe.payPeriodEndDateIso)
        assertEquals("2026-12-18", parsedWe.payDateIso)

        val payDateOnly = """
            Advice Date: 12/18/2026
            Gross Pay 1,400.00
        """.trimIndent()
        val parsedPayOnly = PaystubParser.parse(payDateOnly)
        assertNull(parsedPayOnly.payPeriodStartDateIso)
        assertNull(parsedPayOnly.payPeriodEndDateIso)
        assertEquals("2026-12-18", parsedPayOnly.payDateIso)

        // Invalid calendar date (Feb 30) is safely ignored
        val invalidDateStub = "Pay Period: 02/30/2026 - 03/06/2026"
        val parsedInvalid = PaystubParser.parse(invalidDateStub)
        assertNull(parsedInvalid.payPeriodStartDateIso)
        assertNull(parsedInvalid.payPeriodEndDateIso)
    }

    @Test
    fun parsesInlineHoursSumsMultipleRowsIgnoresYtdHoursAndInfersHoursFromRate() {
        // 1. Inline hours tokens + multiple rows summed
        val inlineStub = """
            EARNINGS
            Regular Day 21.0 hrs @ $40.00/hr 840.00
            Regular Night 14.00 hr @ $40.00/hr 560.00
            Overtime 1.5x 4h @ $60.00/hr 240.00
            OT Weekend 2.5 hrs @ $60.00/hr 150.00
            Gross Pay 1,790.00
        """.trimIndent()
        val parsedInline = PaystubParser.parse(inlineStub)
        assertEquals(35.0, parsedInline.straightHours!!, 0.01)
        assertEquals(6.5, parsedInline.overtimeHours!!, 0.01)
        assertEquals(40.0, parsedInline.regularHourlyRate!!, 0.01)
        assertEquals(60.0, parsedInline.overtimeHourlyRate!!, 0.01)

        // 2. Tabular row with YTD Hours column must NEVER misread YTD hours as current hours
        val ytdHoursStub = """
            EARNINGS     CURR HRS   YTD HRS    RATE     CURRENT      YTD
            Regular       35.00    1,820.00   45.00    1,575.00   81,900.00
            Overtime       8.00      240.00   67.50      540.00   16,200.00
            Gross Pay                                  2,115.00   98,100.00
        """.trimIndent()
        val parsedYtd = PaystubParser.parse(ytdHoursStub)
        assertEquals(35.0, parsedYtd.straightHours!!, 0.01)
        assertEquals(8.0, parsedYtd.overtimeHours!!, 0.01)
        assertEquals(45.0, parsedYtd.regularHourlyRate!!, 0.01)
        assertEquals(67.5, parsedYtd.overtimeHourlyRate!!, 0.01)

        // 3. Infer hours from payAmount / rate when explicit hours column is omitted
        val inferStub = """
            EARNINGS
            Regular Rate: $50.00  1,750.00  84,000.00
            Overtime Rate: $75.00  300.00   9,000.00
            Gross Pay 2,050.00
        """.trimIndent()
        val parsedInfer = PaystubParser.parse(inferStub)
        assertEquals(35.0, parsedInfer.straightHours!!, 0.01)
        assertEquals(4.0, parsedInfer.overtimeHours!!, 0.01)
    }

    @Test
    fun parsesFredGellerLocal3PaystubWithLocal3401kL3DuesL3CopeAndFsaTransitPre() {
        val fredGellerStub = """
            FRED GELLER ELECTRICAL INC. - WEEKLY PAYSTUB
            Pay Period: 12/17/2026 - 12/23/2026   Pay Date: 12/24/2026

            EARNINGS              HOURS     RATE      CURRENT       YTD
            Regular               35.00    64.00     2,240.00  110,000.00
            Overtime              26.00    96.00     2,496.00   40,000.00
            Gross Pay                                4,736.00  150,000.00

            TAXES                                     CURRENT       YTD
            Federal Income Tax                        -948.52   28,000.00
            NY State Tax                              -303.32    9,000.00
            NYC Local Tax                             -189.14    5,500.00
            Social Security                           -293.63    9,000.00
            Medicare                                   -68.67    2,100.00
            NY PFL                                      -9.47      300.00

            DEDUCTIONS                                CURRENT       YTD
            Local 3 401K                               -47.36    1,500.00
            Local 3 Roth 401K                         -473.60   15,000.00
            L3 Dues                                   -106.56    3,300.00
            L3 Cope                                     -1.22       40.00
            FSA Transit Pre                            -65.00    1,300.00

            Net Pay                                  2,229.51   74,960.00
        """.trimIndent()

        val parsed = PaystubParser.parse(fredGellerStub)

        assertEquals("2026-12-17", parsed.payPeriodStartDateIso)
        assertEquals("2026-12-23", parsed.payPeriodEndDateIso)
        assertEquals(35.0, parsed.straightHours!!, 0.01)
        assertEquals(26.0, parsed.overtimeHours!!, 0.01)
        assertEquals(64.0, parsed.regularHourlyRate!!, 0.01)
        assertEquals(96.0, parsed.overtimeHourlyRate!!, 0.01)
        assertEquals(4736.00, parsed.grossPay!!, 0.01)
        assertEquals(948.52, parsed.federalTaxAmount!!, 0.01)
        assertEquals(303.32, parsed.stateTaxAmount!!, 0.01)
        assertEquals(189.14, parsed.localTaxAmount!!, 0.01)
        assertEquals(293.63, parsed.socialSecurityAmount!!, 0.01)
        assertEquals(68.67, parsed.medicareAmount!!, 0.01)
        assertEquals(9.47, parsed.nyPflAmount!!, 0.01)
        assertNull(parsed.nySdiAmount)

        assertEquals(47.36, parsed.traditional401kAmount!!, 0.01)
        assertEquals(473.60, parsed.roth401kAmount!!, 0.01)
        assertEquals(Contribution401kType.SPLIT, parsed.detected401kType)
        assertEquals(107.78, parsed.unionDuesAmount!!, 0.01)
        assertEquals(1.22, parsed.unionCopeAmount!!, 0.01)

        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("FSA Transit Pre-Tax", parsed.otherDeductions.first().name)
        assertTrue(parsed.otherDeductions.first().isPreTax)
        assertEquals(65.00, parsed.otherDeductions.first().amount, 0.01)
        assertNull(parsed.unaccountedDeductionAmount)
    }

    @Test
    fun rejectsBogusDynamicLinesAtOrAbove50PercentOfGrossAndOcrTypoSummaryRows() {
        val noisyOcrStub = """
            Gross Pay                         2,000.00

            TAXES                             CURRENT
            Federal Income Tax                 -280.00
            NY State Tax                       -110.00
            Bogus Misread Tax                -1,100.00
            Tota1 Taxes                        -390.00
            YTD Taxes                          -500.00

            DEDUCTIONS                        CURRENT
            Union Dues                          -45.00
            Bogus Giant Line                 -1,240.00
            Totai Deductions                   -435.00
            Pay Summary                        -600.00
            Bank Deposit                       -750.00
            Checking Transfer                  -300.00
            Savings Split                      -200.00
            HRA                                 -40.00
        """.trimIndent()

        val parsed = PaystubParser.parse(noisyOcrStub)

        assertEquals(2000.0, parsed.grossPay!!, 0.01)
        assertTrue(
            "Expected 0 bogus custom taxes, got: ${parsed.customTaxes}",
            parsed.customTaxes.isEmpty()
        )
        assertEquals(1, parsed.otherDeductions.size)
        assertEquals("HRA Deduction", parsed.otherDeductions.first().name)
        assertEquals(40.0, parsed.otherDeductions.first().amount, 0.01)
    }
}
