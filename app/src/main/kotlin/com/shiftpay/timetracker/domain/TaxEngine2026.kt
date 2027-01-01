package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.FilingStatus

private data class TaxBracket(
    val upperBound: Double,
    val rate: Double
)

private data class ExactMethodBracket(
    val over: Double,
    val upper: Double,
    val base: Double,
    val rate: Double
)

data class ProgressiveTaxOutput(
    val taxAmount: Double,
    val marginalRatePercent: Double,
    val effectiveRatePercent: Double,
    val annualizedTaxableIncome: Double
)

/**
 * 2026 Progressive Payroll Withholding Engine for Federal (IRS Pub 15-T),
 * New York State (NYS-50-T-NYS (1/26) Method II Exact Calculation Method),
 * New York City (NYS-50-T-NYC (1/26) Method II Exact Calculation Method),
 * Yonkers, FICA (Social Security + Medicare), and NY Statutory (PFL + SDI).
 *
 * Uses standard payroll annualization: paycheck taxable wages are annualized
 * (`taxableWages * payPeriodsPerYear`) so overtime paychecks automatically scale
 * into higher marginal tax brackets just like real payroll software.
 */
object TaxEngine2026 {

    // 2026 Federal Standard Deductions (IRS Pub 15-T)
    private const val FED_STD_SINGLE = 16_100.0
    private const val FED_STD_MARRIED_JOINT = 32_200.0
    private const val FED_STD_HOH = 24_150.0

    // 2026 NYS-50-T-NYS (1/26) Method II Annual Exemption (0 allowances)
    private const val NY_METHOD2_EXEMPTION_SINGLE = 7_400.0
    private const val NY_METHOD2_EXEMPTION_MARRIED = 7_950.0

    // 2026 NYS-50-T-NYC (1/26) Method II Annual Exemption (0 allowances)
    private const val NYC_METHOD2_EXEMPTION_SINGLE = 5_000.0
    private const val NYC_METHOD2_EXEMPTION_MARRIED = 5_500.0

    // 2026 FICA & NY Statutory Constants
    const val SOCIAL_SECURITY_RATE = 0.062
    const val SOCIAL_SECURITY_ANNUAL_WAGE_BASE = 184_500.0
    const val MEDICARE_RATE = 0.0145
    const val ADDITIONAL_MEDICARE_RATE = 0.009
    const val ADDITIONAL_MEDICARE_THRESHOLD = 200_000.0
    const val NY_PFL_RATE_2026 = 0.00432 // Statutory max rate (0.432%)
    const val NY_PFL_DEFAULT_RATE_PERCENT = 0.20 // Default NY PFL rate % (0.20%)
    const val NY_PFL_ANNUAL_CAP_2026 = 411.91
    const val NY_SDI_RATE = 0.005
    const val NY_SDI_WEEKLY_CAP = 0.60
    const val YONKERS_RESIDENT_SURCHARGE = 0.1675 // 16.75% of NYS tax

    private val FED_BRACKETS_SINGLE = listOf(
        TaxBracket(12_400.0, 0.10),
        TaxBracket(50_400.0, 0.12),
        TaxBracket(105_700.0, 0.22),
        TaxBracket(201_775.0, 0.24),
        TaxBracket(256_225.0, 0.32),
        TaxBracket(640_600.0, 0.35),
        TaxBracket(Double.POSITIVE_INFINITY, 0.37)
    )

    private val FED_BRACKETS_MARRIED = listOf(
        TaxBracket(24_800.0, 0.10),
        TaxBracket(100_800.0, 0.12),
        TaxBracket(211_400.0, 0.22),
        TaxBracket(403_550.0, 0.24),
        TaxBracket(512_450.0, 0.32),
        TaxBracket(768_700.0, 0.35),
        TaxBracket(Double.POSITIVE_INFINITY, 0.37)
    )

    private val FED_BRACKETS_HOH = listOf(
        TaxBracket(17_700.0, 0.10),
        TaxBracket(67_450.0, 0.12),
        TaxBracket(105_700.0, 0.22),
        TaxBracket(201_750.0, 0.24),
        TaxBracket(256_200.0, 0.32),
        TaxBracket(640_600.0, 0.35),
        TaxBracket(Double.POSITIVE_INFINITY, 0.37)
    )

    // 2026 NYS-50-T-NYS (1/26) Method II Exact Calculation Method Annual Schedule (Single / HOH)
    private val NY_METHOD2_SINGLE = listOf(
        ExactMethodBracket(0.0, 8_500.0, 0.0, 0.0390),
        ExactMethodBracket(8_500.0, 11_700.0, 332.0, 0.0440),
        ExactMethodBracket(11_700.0, 13_900.0, 472.0, 0.0515),
        ExactMethodBracket(13_900.0, 80_650.0, 586.0, 0.0540),
        ExactMethodBracket(80_650.0, 96_800.0, 4_190.0, 0.0590),
        ExactMethodBracket(96_800.0, 107_650.0, 5_143.0, 0.0703),
        ExactMethodBracket(107_650.0, 157_650.0, 5_906.0, 0.0753),
        ExactMethodBracket(157_650.0, 215_400.0, 9_673.0, 0.0640),
        ExactMethodBracket(215_400.0, 265_400.0, 13_369.0, 0.1144),
        ExactMethodBracket(265_400.0, 1_077_550.0, 19_091.0, 0.0735),
        ExactMethodBracket(1_077_550.0, 5_000_000.0, 78_785.0, 0.1045),
        ExactMethodBracket(5_000_000.0, 25_000_000.0, 488_681.0, 0.1110),
        ExactMethodBracket(25_000_000.0, Double.POSITIVE_INFINITY, 2_708_681.0, 0.1170)
    )

    // 2026 NYS-50-T-NYS (1/26) Method II Exact Calculation Method Annual Schedule (Married)
    private val NY_METHOD2_MARRIED = listOf(
        ExactMethodBracket(0.0, 8_500.0, 0.0, 0.0390),
        ExactMethodBracket(8_500.0, 11_700.0, 332.0, 0.0440),
        ExactMethodBracket(11_700.0, 13_900.0, 472.0, 0.0515),
        ExactMethodBracket(13_900.0, 80_650.0, 586.0, 0.0540),
        ExactMethodBracket(80_650.0, 96_800.0, 4_190.0, 0.0590),
        ExactMethodBracket(96_800.0, 107_650.0, 5_143.0, 0.0657),
        ExactMethodBracket(107_650.0, 157_650.0, 5_855.0, 0.0707),
        ExactMethodBracket(157_650.0, 211_550.0, 9_388.0, 0.0801),
        ExactMethodBracket(211_550.0, 323_200.0, 13_708.0, 0.0640),
        ExactMethodBracket(323_200.0, 373_200.0, 20_854.0, 0.1349),
        ExactMethodBracket(373_200.0, 1_077_550.0, 27_600.0, 0.0735),
        ExactMethodBracket(1_077_550.0, 2_155_350.0, 79_369.0, 0.0765),
        ExactMethodBracket(2_155_350.0, 5_000_000.0, 161_821.0, 0.1045),
        ExactMethodBracket(5_000_000.0, 25_000_000.0, 459_087.0, 0.1110),
        ExactMethodBracket(25_000_000.0, Double.POSITIVE_INFINITY, 2_679_087.0, 0.1170)
    )

    // 2026 NYS-50-T-NYC (1/26) Method II Exact Calculation Method Annual Schedule
    private val NYC_METHOD2_BRACKETS = listOf(
        ExactMethodBracket(0.0, 8_000.0, 0.0, 0.0205),
        ExactMethodBracket(8_000.0, 8_700.0, 164.0, 0.0280),
        ExactMethodBracket(8_700.0, 15_000.0, 184.0, 0.0325),
        ExactMethodBracket(15_000.0, 25_000.0, 388.0, 0.0395),
        ExactMethodBracket(25_000.0, 60_000.0, 783.0, 0.0415),
        ExactMethodBracket(60_000.0, Double.POSITIVE_INFINITY, 2_236.0, 0.0425)
    )

    fun calculateFederalWithholding(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        filingStatus: FilingStatus
    ): ProgressiveTaxOutput {
        val stdDeduction = when (filingStatus) {
            FilingStatus.SINGLE -> FED_STD_SINGLE
            FilingStatus.MARRIED_JOINT -> FED_STD_MARRIED_JOINT
            FilingStatus.HEAD_OF_HOUSEHOLD -> FED_STD_HOH
        }
        val brackets = when (filingStatus) {
            FilingStatus.SINGLE -> FED_BRACKETS_SINGLE
            FilingStatus.MARRIED_JOINT -> FED_BRACKETS_MARRIED
            FilingStatus.HEAD_OF_HOUSEHOLD -> FED_BRACKETS_HOH
        }
        return calculateAnnualized(periodTaxableWages, payPeriodsPerYear, stdDeduction, brackets)
    }

    fun calculateNyStateWithholding(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        filingStatus: FilingStatus
    ): ProgressiveTaxOutput {
        val exemption = when (filingStatus) {
            FilingStatus.SINGLE, FilingStatus.HEAD_OF_HOUSEHOLD -> NY_METHOD2_EXEMPTION_SINGLE
            FilingStatus.MARRIED_JOINT -> NY_METHOD2_EXEMPTION_MARRIED
        }
        val brackets = when (filingStatus) {
            FilingStatus.SINGLE, FilingStatus.HEAD_OF_HOUSEHOLD -> NY_METHOD2_SINGLE
            FilingStatus.MARRIED_JOINT -> NY_METHOD2_MARRIED
        }
        return calculateMethod2Annualized(periodTaxableWages, payPeriodsPerYear, exemption, brackets)
    }

    fun calculateNycLocalWithholding(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        filingStatus: FilingStatus
    ): ProgressiveTaxOutput {
        val exemption = when (filingStatus) {
            FilingStatus.SINGLE, FilingStatus.HEAD_OF_HOUSEHOLD -> NYC_METHOD2_EXEMPTION_SINGLE
            FilingStatus.MARRIED_JOINT -> NYC_METHOD2_EXEMPTION_MARRIED
        }
        return calculateMethod2Annualized(periodTaxableWages, payPeriodsPerYear, exemption, NYC_METHOD2_BRACKETS)
    }

    fun calculateSocialSecurity(
        periodFicaWages: Double,
        @Suppress("UNUSED_PARAMETER") payPeriodsPerYear: Int = 52
    ): Double {
        if (periodFicaWages <= 0.0) return 0.0
        return periodFicaWages.coerceAtMost(SOCIAL_SECURITY_ANNUAL_WAGE_BASE) * SOCIAL_SECURITY_RATE
    }

    fun calculateMedicare(
        periodFicaWages: Double,
        @Suppress("UNUSED_PARAMETER") payPeriodsPerYear: Int = 52
    ): Double {
        if (periodFicaWages <= 0.0) return 0.0
        return periodFicaWages * MEDICARE_RATE
    }

    fun calculateNyPfl(
        periodGrossWages: Double,
        @Suppress("UNUSED_PARAMETER") payPeriodsPerYear: Int = 52,
        pflRatePercent: Double = NY_PFL_DEFAULT_RATE_PERCENT
    ): Double {
        if (periodGrossWages <= 0.0) return 0.0
        val rate = pflRatePercent.coerceIn(0.0, 10.0) / 100.0
        return (periodGrossWages * rate).coerceAtMost(NY_PFL_ANNUAL_CAP_2026)
    }

    fun calculateNySdi(periodGrossWages: Double, payPeriodsPerYear: Int): Double {
        if (periodGrossWages <= 0.0) return 0.0
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val weeksInPeriod = 52.0 / periods
        val raw = periodGrossWages * NY_SDI_RATE
        return raw.coerceAtMost(NY_SDI_WEEKLY_CAP * weeksInPeriod)
    }

    private fun calculateAnnualized(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        standardDeduction: Double,
        brackets: List<TaxBracket>
    ): ProgressiveTaxOutput {
        if (periodTaxableWages <= 0.0) {
            return ProgressiveTaxOutput(0.0, 0.0, 0.0, 0.0)
        }
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val annualizedGross = periodTaxableWages * periods
        val taxableAnnual = (annualizedGross - standardDeduction).coerceAtLeast(0.0)

        var annualTax = 0.0
        var prevUpper = 0.0
        var marginalRate = 0.0

        for (bracket in brackets) {
            if (taxableAnnual <= prevUpper) break
            val slice = (minOf(taxableAnnual, bracket.upperBound) - prevUpper).coerceAtLeast(0.0)
            annualTax += slice * bracket.rate
            marginalRate = bracket.rate
            prevUpper = bracket.upperBound
        }

        val periodTax = (annualTax / periods).coerceAtLeast(0.0)
        val effectivePct = if (periodTaxableWages > 0.0) (periodTax / periodTaxableWages) * 100.0 else 0.0

        return ProgressiveTaxOutput(
            taxAmount = periodTax,
            marginalRatePercent = marginalRate * 100.0,
            effectiveRatePercent = effectivePct,
            annualizedTaxableIncome = taxableAnnual
        )
    }

    private fun calculateMethod2Annualized(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        exemption: Double,
        brackets: List<ExactMethodBracket>
    ): ProgressiveTaxOutput {
        if (periodTaxableWages <= 0.0) {
            return ProgressiveTaxOutput(0.0, 0.0, 0.0, 0.0)
        }
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val annualizedGross = periodTaxableWages * periods
        val taxableAnnual = (annualizedGross - exemption).coerceAtLeast(0.0)
        if (taxableAnnual <= 0.0) {
            return ProgressiveTaxOutput(0.0, 0.0, 0.0, 0.0)
        }

        val bracket = brackets.firstOrNull { taxableAnnual <= it.upper } ?: brackets.last()
        val annualTax = (bracket.base + (taxableAnnual - bracket.over) * bracket.rate).coerceAtLeast(0.0)
        val periodTax = (annualTax / periods).coerceAtLeast(0.0)
        val effectivePct = if (periodTaxableWages > 0.0) (periodTax / periodTaxableWages) * 100.0 else 0.0

        return ProgressiveTaxOutput(
            taxAmount = periodTax,
            marginalRatePercent = bracket.rate * 100.0,
            effectiveRatePercent = effectivePct,
            annualizedTaxableIncome = taxableAnnual
        )
    }
}
