package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.FilingStatus

private data class TaxBracket(
    val upperBound: Double,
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
 * New York State (NYS-50-T-NYS 2026 rates), New York City (NYS-50-T-NYC),
 * Yonkers, FICA (Social Security + Medicare), and NY Statutory (PFL + SDI).
 *
 * Uses standard payroll annualization: paycheck taxable wages are annualized
 * (`taxableWages * payPeriodsPerYear`) so overtime paychecks automatically scale
 * into higher marginal tax brackets just like real payroll software.
 */
object TaxEngine2026 {

    // 2026 Federal Standard Deductions (IRS)
    private const val FED_STD_SINGLE = 16_100.0
    private const val FED_STD_MARRIED_JOINT = 32_200.0
    private const val FED_STD_HOH = 24_150.0

    // 2026 NY State Standard Deductions (NY Tax Dept)
    private const val NY_STD_SINGLE = 8_000.0
    private const val NY_STD_MARRIED_JOINT = 16_050.0
    private const val NY_STD_HOH = 11_200.0

    // 2026 FICA & NY Statutory Constants
    const val SOCIAL_SECURITY_RATE = 0.062
    const val SOCIAL_SECURITY_ANNUAL_WAGE_BASE = 184_500.0
    const val MEDICARE_RATE = 0.0145
    const val ADDITIONAL_MEDICARE_RATE = 0.009
    const val ADDITIONAL_MEDICARE_THRESHOLD = 200_000.0
    const val NY_PFL_RATE_2026 = 0.00432 // 0.432%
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

    // 2026 NY State brackets (reflects Chapter 59 0.1% rate cut on lowest 5 tiers)
    private val NY_BRACKETS_SINGLE = listOf(
        TaxBracket(8_500.0, 0.039),
        TaxBracket(11_700.0, 0.044),
        TaxBracket(13_900.0, 0.0515),
        TaxBracket(80_650.0, 0.054),
        TaxBracket(215_400.0, 0.059),
        TaxBracket(1_077_550.0, 0.0685),
        TaxBracket(Double.POSITIVE_INFINITY, 0.0965)
    )

    private val NY_BRACKETS_MARRIED = listOf(
        TaxBracket(17_150.0, 0.039),
        TaxBracket(23_600.0, 0.044),
        TaxBracket(27_900.0, 0.0515),
        TaxBracket(161_550.0, 0.054),
        TaxBracket(323_200.0, 0.059),
        TaxBracket(2_155_350.0, 0.0685),
        TaxBracket(Double.POSITIVE_INFINITY, 0.0965)
    )

    private val NY_BRACKETS_HOH = listOf(
        TaxBracket(12_800.0, 0.039),
        TaxBracket(17_650.0, 0.044),
        TaxBracket(20_900.0, 0.0515),
        TaxBracket(107_650.0, 0.054),
        TaxBracket(269_300.0, 0.059),
        TaxBracket(1_616_450.0, 0.0685),
        TaxBracket(Double.POSITIVE_INFINITY, 0.0965)
    )

    // 2026 NYC Resident brackets (unchanged from NYS-50-T-NYC)
    private val NYC_BRACKETS_SINGLE = listOf(
        TaxBracket(12_000.0, 0.03078),
        TaxBracket(25_000.0, 0.03762),
        TaxBracket(50_000.0, 0.03819),
        TaxBracket(Double.POSITIVE_INFINITY, 0.03876)
    )

    private val NYC_BRACKETS_MARRIED = listOf(
        TaxBracket(21_600.0, 0.03078),
        TaxBracket(45_000.0, 0.03762),
        TaxBracket(90_000.0, 0.03819),
        TaxBracket(Double.POSITIVE_INFINITY, 0.03876)
    )

    private val NYC_BRACKETS_HOH = listOf(
        TaxBracket(14_400.0, 0.03078),
        TaxBracket(30_000.0, 0.03762),
        TaxBracket(60_000.0, 0.03819),
        TaxBracket(Double.POSITIVE_INFINITY, 0.03876)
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
        val stdDeduction = when (filingStatus) {
            FilingStatus.SINGLE -> NY_STD_SINGLE
            FilingStatus.MARRIED_JOINT -> NY_STD_MARRIED_JOINT
            FilingStatus.HEAD_OF_HOUSEHOLD -> NY_STD_HOH
        }
        val brackets = when (filingStatus) {
            FilingStatus.SINGLE -> NY_BRACKETS_SINGLE
            FilingStatus.MARRIED_JOINT -> NY_BRACKETS_MARRIED
            FilingStatus.HEAD_OF_HOUSEHOLD -> NY_BRACKETS_HOH
        }
        return calculateAnnualized(periodTaxableWages, payPeriodsPerYear, stdDeduction, brackets)
    }

    fun calculateNycLocalWithholding(
        periodTaxableWages: Double,
        payPeriodsPerYear: Int,
        filingStatus: FilingStatus
    ): ProgressiveTaxOutput {
        val stdDeduction = when (filingStatus) {
            FilingStatus.SINGLE -> NY_STD_SINGLE
            FilingStatus.MARRIED_JOINT -> NY_STD_MARRIED_JOINT
            FilingStatus.HEAD_OF_HOUSEHOLD -> NY_STD_HOH
        }
        val brackets = when (filingStatus) {
            FilingStatus.SINGLE -> NYC_BRACKETS_SINGLE
            FilingStatus.MARRIED_JOINT -> NYC_BRACKETS_MARRIED
            FilingStatus.HEAD_OF_HOUSEHOLD -> NYC_BRACKETS_HOH
        }
        return calculateAnnualized(periodTaxableWages, payPeriodsPerYear, stdDeduction, brackets)
    }

    fun calculateSocialSecurity(periodFicaWages: Double, payPeriodsPerYear: Int): Double {
        if (periodFicaWages <= 0.0) return 0.0
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val perPeriodCapWages = SOCIAL_SECURITY_ANNUAL_WAGE_BASE / periods
        // Cap per-period only if annualized exceeds wage base? Actually payroll taxes 6.2% on full paycheck
        // until YTD reaches $184,500; for a single paycheck estimate, cap at annual wage base itself.
        return periodFicaWages.coerceAtMost(SOCIAL_SECURITY_ANNUAL_WAGE_BASE) * SOCIAL_SECURITY_RATE
            .also { _ -> perPeriodCapWages }
    }

    fun calculateMedicare(periodFicaWages: Double, payPeriodsPerYear: Int): Double {
        if (periodFicaWages <= 0.0) return 0.0
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val annualized = periodFicaWages * periods
        val baseMedicare = periodFicaWages * MEDICARE_RATE
        val extraAnnual = (annualized - ADDITIONAL_MEDICARE_THRESHOLD).coerceAtLeast(0.0) * ADDITIONAL_MEDICARE_RATE
        return baseMedicare + (extraAnnual / periods)
    }

    fun calculateNyPfl(periodGrossWages: Double, payPeriodsPerYear: Int): Double {
        if (periodGrossWages <= 0.0) return 0.0
        val periods = payPeriodsPerYear.coerceAtLeast(1)
        val raw = periodGrossWages * NY_PFL_RATE_2026
        val perPeriodCap = NY_PFL_ANNUAL_CAP_2026 / periods
        return raw.coerceAtMost(perPeriodCap)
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
}
