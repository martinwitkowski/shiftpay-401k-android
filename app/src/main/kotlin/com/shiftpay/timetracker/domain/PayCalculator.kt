package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PayPeriodFilter
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import java.time.LocalDate
import java.time.LocalDateTime

data class EntryPayBreakdown(
    val effectiveRegularRate: Double,
    val effectiveOvertimeRate: Double,
    val straightPay: Double,
    val overtimePay: Double,
    val grossPay: Double
)

data class ItemizedCustomDeduction(
    val name: String,
    val amount: Double,
    val isPreTax: Boolean
)

data class ItemizedCustomTax(
    val name: String,
    val amount: Double,
    val appliesToTaxableWages: Boolean
)

data class PeriodPaySummary(
    val entryCount: Int,
    val totalStraightHours: Double,
    val totalOvertimeHours: Double,
    val totalHours: Double,
    val straightPay: Double,
    val overtimePay: Double,
    val grossPay: Double,
    val traditional401kAmount: Double,
    val roth401kAmount: Double,
    val total401kAmount: Double,
    val preTaxCustomDeductionsAmount: Double = 0.0,
    val postTaxCustomDeductionsAmount: Double = 0.0,
    val unionDuesAmount: Double = 0.0,
    val unionCopeAmount: Double = 0.0,
    val fsaTransitAmount: Double = 0.0,
    val itemizedCustomDeductions: List<ItemizedCustomDeduction> = emptyList(),
    val federalTaxableIncome: Double,
    val federalTaxAmount: Double,
    val stateTaxAmount: Double = 0.0,
    val localTaxAmount: Double,
    val socialSecurityAmount: Double = 0.0,
    val medicareAmount: Double = 0.0,
    val nyPflAmount: Double = 0.0,
    val nySdiAmount: Double = 0.0,
    val customTaxesAmount: Double = 0.0,
    val itemizedCustomTaxes: List<ItemizedCustomTax> = emptyList(),
    val federalMarginalBracketPercent: Double = 0.0,
    val stateMarginalBracketPercent: Double = 0.0,
    val effectiveTotalTaxRatePercent: Double = 0.0,
    val usedProgressiveBrackets: Boolean = false,
    val totalTaxes: Double,
    val totalDeductions: Double,
    val netPay: Double,
    val traditionalTaxSavingsEstimate: Double
)

object PayCalculator {

    fun calculateEntryBreakdown(entry: TimeEntry, settings: PaySettings): EntryPayBreakdown {
        val regRate = (entry.customRegularRate ?: settings.regularHourlyRate).coerceAtLeast(0.0)
        val otRate = (entry.customOvertimeRate ?: settings.effectiveOvertimeRate).coerceAtLeast(0.0)
        val straightHrs = entry.straightHours.coerceAtLeast(0.0)
        val otHrs = entry.overtimeHours.coerceAtLeast(0.0)

        val straightPay = straightHrs * regRate
        val overtimePay = otHrs * otRate
        return EntryPayBreakdown(
            effectiveRegularRate = regRate,
            effectiveOvertimeRate = otRate,
            straightPay = straightPay,
            overtimePay = overtimePay,
            grossPay = straightPay + overtimePay
        )
    }

    fun filterEntries(
        entries: List<TimeEntry>,
        filter: PayPeriodFilter,
        payrollSettings: PayrollPeriodSettings = PayrollPeriodSettings(),
        payrollOffset: Int = 0,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TimeEntry> {
        val sorted = entries.sortedWith(
            compareByDescending<TimeEntry> { it.dateIso }
                .thenBy { it.shiftStartTimeMinutes ?: it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.assignToNextPayroll }
        )
        val today = now.toLocalDate()
        return when (filter) {
            PayPeriodFilter.ALL_TIME -> sorted
            PayPeriodFilter.PAYROLL_PERIOD -> {
                val window = PayrollPeriodCalculator.resolveWindow(payrollSettings, payrollOffset, now)
                sorted.filter { entry ->
                    PayrollPeriodCalculator.isEntryInWindow(entry, window, payrollSettings)
                }
            }
            PayPeriodFilter.THIS_MONTH -> {
                val start = today.withDayOfMonth(1)
                val end = today.withDayOfMonth(today.lengthOfMonth())
                sorted.filter { entry ->
                    parseDateOrNull(entry.dateIso)?.let { d -> !d.isBefore(start) && !d.isAfter(end) } == true
                }
            }
        }
    }

    /**
     * Calculates pay summary for a set of entries.
     * For multi-period views ([PayPeriodFilter.THIS_MONTH], [PayPeriodFilter.ALL_TIME]) when using
     * progressive brackets, pass [groupByPayrollPeriods] = true so each individual paycheck is taxed
     * at its own real annualized pay scale (rather than falsely stacking 4 checks as 1 giant check!).
     */
    fun calculatePeriodSummary(
        entries: List<TimeEntry>,
        settings: PaySettings,
        payrollSettings: PayrollPeriodSettings? = null,
        groupByPayrollPeriods: Boolean = false
    ): PeriodPaySummary {
        if (entries.isEmpty()) {
            return emptySummary(0, settings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL)
        }

        if (groupByPayrollPeriods && payrollSettings != null && entries.size > 1) {
            val grouped = entries.groupBy { entry ->
                val dt = PayrollPeriodCalculator.effectiveEntryDateTime(entry, payrollSettings)
                    ?: LocalDateTime.now()
                val window = PayrollPeriodCalculator.resolveWindow(payrollSettings, periodOffset = 0, now = dt)
                window.endDateTime.toLocalDate().toString()
            }
            if (grouped.size > 1) {
                val perPeriod = grouped.values.map { group ->
                    calculateSinglePaycheckSummary(group, settings)
                }
                return mergeSummaries(perPeriod, settings)
            }
        }

        return calculateSinglePaycheckSummary(entries, settings)
    }

    private fun calculateSinglePaycheckSummary(
        entries: List<TimeEntry>,
        settings: PaySettings
    ): PeriodPaySummary {
        var totalStraightHours = 0.0
        var totalOvertimeHours = 0.0
        var straightPay = 0.0
        var overtimePay = 0.0

        for (entry in entries) {
            val breakdown = calculateEntryBreakdown(entry, settings)
            totalStraightHours += entry.straightHours.coerceAtLeast(0.0)
            totalOvertimeHours += entry.overtimeHours.coerceAtLeast(0.0)
            straightPay += breakdown.straightPay
            overtimePay += breakdown.overtimePay
        }

        val totalHours = totalStraightHours + totalOvertimeHours
        val grossPay = straightPay + overtimePay
        val isProgressive = settings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL
        if (grossPay <= 0.0) {
            return emptySummary(entries.size, isProgressive).copy(
                totalStraightHours = totalStraightHours,
                totalOvertimeHours = totalOvertimeHours,
                totalHours = totalHours
            )
        }

        // 1. Pre-tax & Post-tax 401(k)
        val traditional401kAmount = grossPay * (settings.activeTraditional401kPercent / 100.0)
        val roth401kAmount = grossPay * (settings.activeRoth401kPercent / 100.0)
        val total401kAmount = (traditional401kAmount + roth401kAmount).coerceAtMost(grossPay)

        // 2. Union dues + hourly Union COPE (typically post-tax on W-2 payroll)
        val baseUnionDues = when (settings.unionDuesMode) {
            DeductionMode.PERCENTAGE -> grossPay * (settings.unionDuesValue.coerceIn(0.0, 100.0) / 100.0)
            DeductionMode.FIXED_AMOUNT -> settings.unionDuesValue.coerceAtLeast(0.0)
            DeductionMode.PER_HOUR -> totalHours * settings.unionDuesValue.coerceAtLeast(0.0)
        }.coerceAtMost(grossPay)
        val unionCopeAmount = (settings.unionCopePerHour.coerceAtLeast(0.0) * totalHours)
            .coerceAtMost((grossPay - baseUnionDues).coerceAtLeast(0.0))
        val unionDuesAmount = (baseUnionDues + unionCopeAmount).coerceAtMost(grossPay)

        // 3. FSA Transit Pre-Tax + Custom deductions (Health/Dental/Vision/HSA pre-tax vs Annuity/Vacation/Other post-tax)
        val fsaTransitAmount = settings.fsaTransitPreTax.coerceAtLeast(0.0).coerceAtMost(grossPay)
        val itemizedCustom = settings.customDeductions.map { ded ->
            val amt = when (ded.mode) {
                DeductionMode.PERCENTAGE -> grossPay * (ded.value.coerceIn(0.0, 100.0) / 100.0)
                DeductionMode.FIXED_AMOUNT -> ded.value.coerceAtLeast(0.0)
                DeductionMode.PER_HOUR -> totalHours * ded.value.coerceAtLeast(0.0)
            }.coerceAtMost(grossPay)
            ItemizedCustomDeduction(ded.name, amt, ded.isPreTax)
        }
        val preTaxCustom = (fsaTransitAmount + itemizedCustom.filter { it.isPreTax }.sumOf { it.amount })
            .coerceAtMost(grossPay)
        val postTaxCustom = itemizedCustom.filterNot { it.isPreTax }.sumOf { it.amount }

        // Taxable wages for Federal & NY income tax (reduced by Traditional 401k and Section 125 / FSA pre-tax benefits)
        val incomeTaxableWages = (grossPay - traditional401kAmount - preTaxCustom).coerceAtLeast(0.0)
        // FICA wages are reduced by Section 125 / FSA Transit pre-tax benefits, NOT by 401(k)
        val ficaTaxableWages = (grossPay - preTaxCustom).coerceAtLeast(0.0)

        val payPeriods = settings.payPeriodsPerYear.coerceAtLeast(1)

        // 4. Income taxes: Progressive 2026 Federal + NY/NYC brackets OR Flat custom rates
        val federalTaxAmount: Double
        val stateTaxAmount: Double
        val localTaxAmount: Double
        val federalMarginalPct: Double
        val stateMarginalPct: Double
        val traditionalTaxSavingsEstimate: Double

        if (isProgressive) {
            val fedOut = TaxEngine2026.calculateFederalWithholding(
                periodTaxableWages = incomeTaxableWages,
                payPeriodsPerYear = payPeriods,
                filingStatus = settings.filingStatus
            )
            val nyOut = TaxEngine2026.calculateNyStateWithholding(
                periodTaxableWages = incomeTaxableWages,
                payPeriodsPerYear = payPeriods,
                filingStatus = settings.filingStatus
            )

            federalTaxAmount = (fedOut.taxAmount + settings.extraFederalWithholding.coerceAtLeast(0.0))
                .coerceAtMost(incomeTaxableWages)
            stateTaxAmount = (nyOut.taxAmount + settings.extraStateWithholding.coerceAtLeast(0.0))
                .coerceAtMost(incomeTaxableWages)
            federalMarginalPct = fedOut.marginalRatePercent
            stateMarginalPct = nyOut.marginalRatePercent

            localTaxAmount = when (settings.nyLocalTaxType) {
                NyLocalTaxType.NYC_RESIDENT -> TaxEngine2026.calculateNycLocalWithholding(
                    periodTaxableWages = incomeTaxableWages,
                    payPeriodsPerYear = payPeriods,
                    filingStatus = settings.filingStatus
                ).taxAmount
                NyLocalTaxType.YONKERS_RESIDENT -> nyOut.taxAmount * TaxEngine2026.YONKERS_RESIDENT_SURCHARGE
                NyLocalTaxType.CUSTOM_LOCAL -> when (settings.localTaxMode) {
                    DeductionMode.PERCENTAGE -> grossPay * (settings.localTaxValue.coerceIn(0.0, 100.0) / 100.0)
                    DeductionMode.FIXED_AMOUNT -> settings.localTaxValue.coerceAtLeast(0.0)
                    DeductionMode.PER_HOUR -> totalHours * settings.localTaxValue.coerceAtLeast(0.0)
                }
                NyLocalTaxType.NONE -> 0.0
            }.coerceAtMost(grossPay)

            // Compare tax without Traditional 401(k) to compute exact marginal tax savings
            val fedWithout401k = TaxEngine2026.calculateFederalWithholding(
                periodTaxableWages = (grossPay - preTaxCustom).coerceAtLeast(0.0),
                payPeriodsPerYear = payPeriods,
                filingStatus = settings.filingStatus
            ).taxAmount
            val nyWithout401k = TaxEngine2026.calculateNyStateWithholding(
                periodTaxableWages = (grossPay - preTaxCustom).coerceAtLeast(0.0),
                payPeriodsPerYear = payPeriods,
                filingStatus = settings.filingStatus
            ).taxAmount
            traditionalTaxSavingsEstimate = ((fedWithout401k - fedOut.taxAmount) + (nyWithout401k - nyOut.taxAmount))
                .coerceAtLeast(0.0)
        } else {
            federalTaxAmount = when (settings.federalTaxMode) {
                DeductionMode.PERCENTAGE -> incomeTaxableWages * (settings.federalTaxValue.coerceIn(0.0, 100.0) / 100.0)
                DeductionMode.FIXED_AMOUNT -> settings.federalTaxValue.coerceAtLeast(0.0)
                DeductionMode.PER_HOUR -> totalHours * settings.federalTaxValue.coerceAtLeast(0.0)
            }.coerceAtMost(incomeTaxableWages)

            stateTaxAmount = when (settings.stateTaxMode) {
                DeductionMode.PERCENTAGE -> incomeTaxableWages * (settings.stateTaxValue.coerceIn(0.0, 100.0) / 100.0)
                DeductionMode.FIXED_AMOUNT -> settings.stateTaxValue.coerceAtLeast(0.0)
                DeductionMode.PER_HOUR -> totalHours * settings.stateTaxValue.coerceAtLeast(0.0)
            }.coerceAtMost(incomeTaxableWages)

            localTaxAmount = when (settings.localTaxMode) {
                DeductionMode.PERCENTAGE -> grossPay * (settings.localTaxValue.coerceIn(0.0, 100.0) / 100.0)
                DeductionMode.FIXED_AMOUNT -> settings.localTaxValue.coerceAtLeast(0.0)
                DeductionMode.PER_HOUR -> totalHours * settings.localTaxValue.coerceAtLeast(0.0)
            }.coerceAtMost(grossPay)

            federalMarginalPct = if (settings.federalTaxMode == DeductionMode.PERCENTAGE) settings.federalTaxValue else 0.0
            stateMarginalPct = if (settings.stateTaxMode == DeductionMode.PERCENTAGE) settings.stateTaxValue else 0.0

            val fedSav = if (settings.federalTaxMode == DeductionMode.PERCENTAGE) {
                traditional401kAmount * (settings.federalTaxValue.coerceIn(0.0, 100.0) / 100.0)
            } else 0.0
            val stateSav = if (settings.stateTaxMode == DeductionMode.PERCENTAGE) {
                traditional401kAmount * (settings.stateTaxValue.coerceIn(0.0, 100.0) / 100.0)
            } else 0.0
            traditionalTaxSavingsEstimate = fedSav + stateSav
        }

        // 5. Statutory payroll taxes (FICA + NY PFL / optional SDI)
        val socialSecurityAmount = if (settings.includeFicaTaxes) {
            TaxEngine2026.calculateSocialSecurity(ficaTaxableWages, payPeriods)
        } else 0.0

        val medicareAmount = if (settings.includeFicaTaxes) {
            TaxEngine2026.calculateMedicare(ficaTaxableWages, payPeriods)
        } else 0.0

        val nyPflAmount = if (settings.includeNyStatutoryTaxes) {
            TaxEngine2026.calculateNyPfl(grossPay, payPeriods, settings.nyPflRatePercent)
        } else 0.0

        val nySdiAmount = if (settings.includeNyStatutoryTaxes && settings.includeNySdi) {
            TaxEngine2026.calculateNySdi(grossPay, payPeriods)
        } else 0.0

        // 6. Unlimited custom taxes (% of Gross, % of Taxable Wages, Fixed $ / Check, or $ / hr)
        val itemizedCustomTaxes = settings.customTaxes.map { tax ->
            val taxBase = if (tax.appliesToTaxableWages) incomeTaxableWages else grossPay
            val amt = when (tax.mode) {
                DeductionMode.PERCENTAGE -> taxBase * (tax.value.coerceIn(0.0, 100.0) / 100.0)
                DeductionMode.FIXED_AMOUNT -> tax.value.coerceAtLeast(0.0)
                DeductionMode.PER_HOUR -> totalHours * tax.value.coerceAtLeast(0.0)
            }.coerceAtMost(grossPay)
            ItemizedCustomTax(tax.name, amt, tax.appliesToTaxableWages)
        }
        val customTaxesAmount = itemizedCustomTaxes.sumOf { it.amount }

        val totalTaxes = federalTaxAmount + stateTaxAmount + localTaxAmount +
            socialSecurityAmount + medicareAmount + nyPflAmount + nySdiAmount + customTaxesAmount
        val totalDeductions = totalTaxes + total401kAmount + unionDuesAmount + preTaxCustom + postTaxCustom
        val netPay = (grossPay - totalDeductions).coerceAtLeast(0.0)
        val effectiveTaxPct = if (grossPay > 0.0) (totalTaxes / grossPay) * 100.0 else 0.0

        return PeriodPaySummary(
            entryCount = entries.size,
            totalStraightHours = totalStraightHours,
            totalOvertimeHours = totalOvertimeHours,
            totalHours = totalHours,
            straightPay = straightPay,
            overtimePay = overtimePay,
            grossPay = grossPay,
            traditional401kAmount = traditional401kAmount,
            roth401kAmount = roth401kAmount,
            total401kAmount = total401kAmount,
            preTaxCustomDeductionsAmount = preTaxCustom,
            postTaxCustomDeductionsAmount = postTaxCustom,
            unionDuesAmount = unionDuesAmount,
            unionCopeAmount = unionCopeAmount,
            fsaTransitAmount = fsaTransitAmount,
            itemizedCustomDeductions = itemizedCustom,
            federalTaxableIncome = incomeTaxableWages,
            federalTaxAmount = federalTaxAmount,
            stateTaxAmount = stateTaxAmount,
            localTaxAmount = localTaxAmount,
            socialSecurityAmount = socialSecurityAmount,
            medicareAmount = medicareAmount,
            nyPflAmount = nyPflAmount,
            nySdiAmount = nySdiAmount,
            customTaxesAmount = customTaxesAmount,
            itemizedCustomTaxes = itemizedCustomTaxes,
            federalMarginalBracketPercent = federalMarginalPct,
            stateMarginalBracketPercent = stateMarginalPct,
            effectiveTotalTaxRatePercent = effectiveTaxPct,
            usedProgressiveBrackets = isProgressive,
            totalTaxes = totalTaxes,
            totalDeductions = totalDeductions,
            netPay = netPay,
            traditionalTaxSavingsEstimate = traditionalTaxSavingsEstimate
        )
    }

    private fun mergeSummaries(
        parts: List<PeriodPaySummary>,
        settings: PaySettings
    ): PeriodPaySummary {
        val gross = parts.sumOf { it.grossPay }
        val totalTaxes = parts.sumOf { it.totalTaxes }
        val mergedCustom = parts
            .flatMap { it.itemizedCustomDeductions }
            .groupBy { it.name to it.isPreTax }
            .map { (key, list) ->
                ItemizedCustomDeduction(
                    name = key.first,
                    amount = list.sumOf { it.amount },
                    isPreTax = key.second
                )
            }
        val mergedCustomTaxes = parts
            .flatMap { it.itemizedCustomTaxes }
            .groupBy { it.name to it.appliesToTaxableWages }
            .map { (key, list) ->
                ItemizedCustomTax(
                    name = key.first,
                    amount = list.sumOf { it.amount },
                    appliesToTaxableWages = key.second
                )
            }
        return PeriodPaySummary(
            entryCount = parts.sumOf { it.entryCount },
            totalStraightHours = parts.sumOf { it.totalStraightHours },
            totalOvertimeHours = parts.sumOf { it.totalOvertimeHours },
            totalHours = parts.sumOf { it.totalHours },
            straightPay = parts.sumOf { it.straightPay },
            overtimePay = parts.sumOf { it.overtimePay },
            grossPay = gross,
            traditional401kAmount = parts.sumOf { it.traditional401kAmount },
            roth401kAmount = parts.sumOf { it.roth401kAmount },
            total401kAmount = parts.sumOf { it.total401kAmount },
            preTaxCustomDeductionsAmount = parts.sumOf { it.preTaxCustomDeductionsAmount },
            postTaxCustomDeductionsAmount = parts.sumOf { it.postTaxCustomDeductionsAmount },
            unionDuesAmount = parts.sumOf { it.unionDuesAmount },
            unionCopeAmount = parts.sumOf { it.unionCopeAmount },
            fsaTransitAmount = parts.sumOf { it.fsaTransitAmount },
            itemizedCustomDeductions = mergedCustom,
            federalTaxableIncome = parts.sumOf { it.federalTaxableIncome },
            federalTaxAmount = parts.sumOf { it.federalTaxAmount },
            stateTaxAmount = parts.sumOf { it.stateTaxAmount },
            localTaxAmount = parts.sumOf { it.localTaxAmount },
            socialSecurityAmount = parts.sumOf { it.socialSecurityAmount },
            medicareAmount = parts.sumOf { it.medicareAmount },
            nyPflAmount = parts.sumOf { it.nyPflAmount },
            nySdiAmount = parts.sumOf { it.nySdiAmount },
            customTaxesAmount = parts.sumOf { it.customTaxesAmount },
            itemizedCustomTaxes = mergedCustomTaxes,
            federalMarginalBracketPercent = parts.maxOfOrNull { it.federalMarginalBracketPercent } ?: 0.0,
            stateMarginalBracketPercent = parts.maxOfOrNull { it.stateMarginalBracketPercent } ?: 0.0,
            effectiveTotalTaxRatePercent = if (gross > 0.0) (totalTaxes / gross) * 100.0 else 0.0,
            usedProgressiveBrackets = settings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
            totalTaxes = totalTaxes,
            totalDeductions = parts.sumOf { it.totalDeductions },
            netPay = parts.sumOf { it.netPay },
            traditionalTaxSavingsEstimate = parts.sumOf { it.traditionalTaxSavingsEstimate }
        )
    }

    private fun emptySummary(entryCount: Int, progressive: Boolean) = PeriodPaySummary(
        entryCount = entryCount,
        totalStraightHours = 0.0,
        totalOvertimeHours = 0.0,
        totalHours = 0.0,
        straightPay = 0.0,
        overtimePay = 0.0,
        grossPay = 0.0,
        traditional401kAmount = 0.0,
        roth401kAmount = 0.0,
        total401kAmount = 0.0,
        federalTaxableIncome = 0.0,
        federalTaxAmount = 0.0,
        localTaxAmount = 0.0,
        usedProgressiveBrackets = progressive,
        totalTaxes = 0.0,
        totalDeductions = 0.0,
        netPay = 0.0,
        traditionalTaxSavingsEstimate = 0.0
    )

    fun parseDateOrNull(dateIso: String): LocalDate? = runCatching { LocalDate.parse(dateIso) }.getOrNull()
}
