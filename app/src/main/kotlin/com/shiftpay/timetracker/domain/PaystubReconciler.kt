package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.CustomTax
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.round

enum class ReconciliationStatus {
    MATCHED,
    MISMATCH,
    MISSING_IN_APP,
    EXTRA_IN_APP
}

enum class ReconciliationCategory {
    HOURS,
    RATES,
    EARNINGS,
    TAXES,
    DEDUCTIONS,
    SUMMARY
}

enum class ReconciliationUnit {
    HOURS,
    CURRENCY,
    RATE
}

enum class PeriodMatchSource {
    PARSED_RANGE,
    INFERRED_FROM_END,
    INFERRED_FROM_PAY_DATE,
    FALLBACK_CURRENT_PERIOD,
    USER_OVERRIDE
}

data class ReconciliationItem(
    val key: String,
    val category: ReconciliationCategory,
    val label: String,
    val unit: ReconciliationUnit,
    val appValue: Double?,
    val paystubValue: Double?,
    /** Signed difference: appValue - paystubValue (positive = app higher than stub, negative = app lower). */
    val delta: Double,
    val status: ReconciliationStatus,
    val fixHint: String? = null
)

data class MatchedPeriodResolution(
    val startDateIso: String,
    val endDateIso: String,
    val source: PeriodMatchSource,
    val matchedEntries: List<TimeEntry>,
    val loggedStraightHours: Double,
    val loggedOvertimeHours: Double
)

data class PaystubReconciliationReport(
    val period: MatchedPeriodResolution,
    val appSummary: PeriodPaySummary,
    val items: List<ReconciliationItem>,
    val discrepancies: List<ReconciliationItem>,
    val unmatchedAppCustomTaxIds: Set<String>,
    val unmatchedAppCustomDeductionIds: Set<String>,
    val hasDiscrepancies: Boolean
)

data class HoursAdjustmentPlan(
    /** Adjustment needed to match paystub: targetStraight - loggedStraight. */
    val straightDelta: Double,
    /** Adjustment needed to match paystub: targetOvertime - loggedOvertime. */
    val overtimeDelta: Double,
    val updatedEntries: List<TimeEntry>,
    val addedEntry: TimeEntry?,
    val description: String
)

data class ReconciliationFixOptions(
    val applyRates: Boolean = true,
    val taxEngineMode: TaxCalculationMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
    val calibrateExtraWithholding: Boolean = true,
    val saveAsPercent: Boolean = true,
    val removeUnmatchedAppTaxes: Boolean = false,
    val removeUnmatchedAppDeductions: Boolean = false,
    val includeGapDeduction: Boolean = false,
    val gapLabel: String = "Other Paycheck Deductions",
    val gapPreTax: Boolean = false,
    val editedCustomTaxes: List<DetectedCustomTax>? = null,
    val editedOtherDeductions: List<DetectedOtherDeduction>? = null
)

data class ReconciledPaySettingsResult(
    val paySettings: PaySettings,
    val withholdingNote: String?
)

data class AfterFixPreview(
    val nextPaySettings: PaySettings,
    val nextPeriodEntries: List<TimeEntry>,
    val predictedSummary: PeriodPaySummary,
    /** Predicted Net Pay minus Paystub Net Pay. */
    val netDeltaVsPaystub: Double?,
    /** Predicted Gross Pay minus Paystub Gross Pay. */
    val grossDeltaVsPaystub: Double?,
    val remainingDiscrepancies: List<ReconciliationItem>,
    val withholdingNote: String?
)

object PaystubReconciler {

    const val HOURS_TOLERANCE = 0.05
    const val RATE_TOLERANCE = 0.02
    const val MONEY_TOLERANCE = 0.50

    /**
     * Resolves the paystub's pay period dates (from parsed dates, smart inference, user override,
     * or current payroll fallback) and matches all logged [TimeEntry] shifts belonging to that period.
     */
    fun resolvePaystubPeriodAndMatches(
        parsed: ParsedPaystubResult,
        entries: List<TimeEntry>,
        payrollSettings: PayrollPeriodSettings,
        overrideStartDateIso: String? = null,
        overrideEndDateIso: String? = null,
        now: LocalDateTime = LocalDateTime.now()
    ): MatchedPeriodResolution {
        val spanDays = resolveCycleSpanDays(payrollSettings)
        val parsedStart = parsed.payPeriodStartDateIso?.let { PayCalculator.parseDateOrNull(it) }
        val parsedEnd = parsed.payPeriodEndDateIso?.let { PayCalculator.parseDateOrNull(it) }
        val parsedPayDate = parsed.payDateIso?.let { PayCalculator.parseDateOrNull(it) }
        val overrideStart = overrideStartDateIso?.let { PayCalculator.parseDateOrNull(it) }
        val overrideEnd = overrideEndDateIso?.let { PayCalculator.parseDateOrNull(it) }

        val (rawStart, rawEnd, source) = when {
            overrideStart != null && overrideEnd != null ->
                Triple(overrideStart, overrideEnd, PeriodMatchSource.USER_OVERRIDE)

            overrideStart != null ->
                Triple(overrideStart, parsedEnd ?: overrideStart.plusDays(spanDays), PeriodMatchSource.USER_OVERRIDE)

            overrideEnd != null ->
                Triple(parsedStart ?: overrideEnd.minusDays(spanDays), overrideEnd, PeriodMatchSource.USER_OVERRIDE)

            parsedStart != null && parsedEnd != null ->
                Triple(parsedStart, parsedEnd, PeriodMatchSource.PARSED_RANGE)

            parsedEnd != null ->
                Triple(parsedEnd.minusDays(spanDays), parsedEnd, PeriodMatchSource.INFERRED_FROM_END)

            parsedStart != null ->
                Triple(parsedStart, parsedStart.plusDays(spanDays), PeriodMatchSource.INFERRED_FROM_END)

            parsedPayDate != null -> {
                val inferredEnd = inferPeriodEndFromPayDate(parsedPayDate, payrollSettings)
                Triple(inferredEnd.minusDays(spanDays), inferredEnd, PeriodMatchSource.INFERRED_FROM_PAY_DATE)
            }

            else -> {
                val currentWindow = PayrollPeriodCalculator.resolveWindow(payrollSettings, periodOffset = 0, now = now)
                val endDate = currentWindow.endDateTime.toLocalDate()
                val startDate = if (currentWindow.isCustomRange) {
                    currentWindow.startDateTime.toLocalDate()
                } else {
                    currentWindow.startDateTime.toLocalDate().plusDays(1)
                }
                Triple(startDate, endDate, PeriodMatchSource.FALLBACK_CURRENT_PERIOD)
            }
        }

        val startDate = if (rawStart.isAfter(rawEnd)) rawEnd else rawStart
        val endDate = if (rawEnd.isBefore(rawStart)) rawStart else rawEnd

        val matched = matchEntriesForPeriod(entries, startDate, endDate, payrollSettings)
            .sortedWith(
                compareBy<TimeEntry> { it.dateIso }
                    .thenBy { it.shiftStartTimeMinutes ?: it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
            )

        return MatchedPeriodResolution(
            startDateIso = startDate.toString(),
            endDateIso = endDate.toString(),
            source = source,
            matchedEntries = matched,
            loggedStraightHours = round2(matched.sumOf { it.straightHours.coerceAtLeast(0.0) }),
            loggedOvertimeHours = round2(matched.sumOf { it.overtimeHours.coerceAtLeast(0.0) })
        )
    }

    /**
     * Runs [PayCalculator.calculatePeriodSummary] on the matched shifts with [paySettings] and
     * builds a full side-by-side reconciliation report across hours, rates, earnings, every tax,
     * every deduction, and net pay.
     */
    fun buildReport(
        parsed: ParsedPaystubResult,
        period: MatchedPeriodResolution,
        paySettings: PaySettings,
        reviewedCustomTaxes: List<DetectedCustomTax> = parsed.customTaxes,
        reviewedOtherDeductions: List<DetectedOtherDeduction> = parsed.otherDeductions
    ): PaystubReconciliationReport {
        val appSummary = PayCalculator.calculatePeriodSummary(period.matchedEntries, paySettings)
        val items = mutableListOf<ReconciliationItem>()

        // 1. Hours
        if (parsed.straightHours != null) {
            items.add(
                compareField(
                    key = "straight_hours",
                    category = ReconciliationCategory.HOURS,
                    label = "Straight Hours",
                    unit = ReconciliationUnit.HOURS,
                    appValue = period.loggedStraightHours,
                    paystubValue = parsed.straightHours,
                    tolerance = HOURS_TOLERANCE,
                    fixHint = buildHoursHint("straight", parsed.straightHours - period.loggedStraightHours)
                )
            )
        }
        val effectiveStubOtHours = parsed.overtimeHours
            ?: if (parsed.straightHours != null && period.loggedOvertimeHours > HOURS_TOLERANCE) 0.0 else null
        if (effectiveStubOtHours != null) {
            items.add(
                compareField(
                    key = "overtime_hours",
                    category = ReconciliationCategory.HOURS,
                    label = "Overtime Hours",
                    unit = ReconciliationUnit.HOURS,
                    appValue = period.loggedOvertimeHours,
                    paystubValue = effectiveStubOtHours,
                    tolerance = HOURS_TOLERANCE,
                    fixHint = buildHoursHint("overtime", effectiveStubOtHours - period.loggedOvertimeHours)
                )
            )
        }

        // 2. Hourly Rates
        if (parsed.regularHourlyRate != null) {
            items.add(
                compareField(
                    key = "regular_rate",
                    category = ReconciliationCategory.RATES,
                    label = "Regular Rate",
                    unit = ReconciliationUnit.RATE,
                    appValue = paySettings.regularHourlyRate,
                    paystubValue = parsed.regularHourlyRate,
                    tolerance = RATE_TOLERANCE,
                    fixHint = "Update regular rate to $${"%.2f".format(parsed.regularHourlyRate)}/hr"
                )
            )
        }
        if (parsed.overtimeHourlyRate != null) {
            items.add(
                compareField(
                    key = "overtime_rate",
                    category = ReconciliationCategory.RATES,
                    label = "Overtime Rate",
                    unit = ReconciliationUnit.RATE,
                    appValue = paySettings.effectiveOvertimeRate,
                    paystubValue = parsed.overtimeHourlyRate,
                    tolerance = RATE_TOLERANCE,
                    fixHint = "Update overtime rate to $${"%.2f".format(parsed.overtimeHourlyRate)}/hr"
                )
            )
        }

        // 3. Gross Pay
        if (parsed.grossPay != null) {
            items.add(
                compareField(
                    key = "gross_pay",
                    category = ReconciliationCategory.EARNINGS,
                    label = "Gross Pay",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appSummary.grossPay,
                    paystubValue = parsed.grossPay,
                    tolerance = MONEY_TOLERANCE,
                    fixHint = "Match logged hours & hourly rates to align gross pay"
                )
            )
        }

        // 4. Standard Taxes
        if (parsed.federalTaxAmount != null) {
            items.add(
                compareField(
                    key = "federal_tax",
                    category = ReconciliationCategory.TAXES,
                    label = "Federal Income Tax",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appSummary.federalTaxAmount,
                    paystubValue = parsed.federalTaxAmount,
                    tolerance = MONEY_TOLERANCE,
                    fixHint = "Calibrate extra Federal withholding or switch to Flat % mode"
                )
            )
        }
        if (parsed.stateTaxAmount != null) {
            items.add(
                compareField(
                    key = "state_tax",
                    category = ReconciliationCategory.TAXES,
                    label = "NY State Tax",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appSummary.stateTaxAmount,
                    paystubValue = parsed.stateTaxAmount,
                    tolerance = MONEY_TOLERANCE,
                    fixHint = "Calibrate extra NY State withholding or switch to Flat % mode"
                )
            )
        }
        if (parsed.localTaxAmount != null) {
            val localLabel = parsed.detectedNyLocalType?.label ?: "Local / NYC Tax"
            val missingLocal = paySettings.nyLocalTaxType == NyLocalTaxType.NONE &&
                paySettings.taxCalculationMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL &&
                parsed.localTaxAmount > 0.01
            items.add(
                compareField(
                    key = "local_tax",
                    category = ReconciliationCategory.TAXES,
                    label = localLabel,
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appSummary.localTaxAmount,
                    paystubValue = parsed.localTaxAmount,
                    tolerance = MONEY_TOLERANCE,
                    treatZeroAppAsMissing = missingLocal,
                    fixHint = "Enable $localLabel in tax settings"
                )
            )
        } else if (appSummary.localTaxAmount > MONEY_TOLERANCE && parsed.grossPay != null && parsed.stateTaxAmount != null) {
            items.add(
                ReconciliationItem(
                    key = "local_tax",
                    category = ReconciliationCategory.TAXES,
                    label = "Local / NYC Tax",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = round2(appSummary.localTaxAmount),
                    paystubValue = 0.0,
                    delta = round2(appSummary.localTaxAmount),
                    status = ReconciliationStatus.EXTRA_IN_APP,
                    fixHint = "Set NY Local Tax to None (not deducted on this check)"
                )
            )
        }

        if (parsed.socialSecurityAmount != null || parsed.medicareAmount != null) {
            val stubFica = round2((parsed.socialSecurityAmount ?: 0.0) + (parsed.medicareAmount ?: 0.0))
            val appFica = round2(appSummary.socialSecurityAmount + appSummary.medicareAmount)
            items.add(
                compareField(
                    key = "fica",
                    category = ReconciliationCategory.TAXES,
                    label = "FICA (SS + Medicare)",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appFica,
                    paystubValue = stubFica,
                    tolerance = MONEY_TOLERANCE,
                    treatZeroAppAsMissing = !paySettings.includeFicaTaxes && stubFica > 0.01,
                    fixHint = if (!paySettings.includeFicaTaxes) "Enable FICA (SS + Medicare) in tax settings" else "Align gross pay & pre-tax deductions"
                )
            )
        }

        if (parsed.nyPflAmount != null || parsed.nySdiAmount != null) {
            val stubStat = round2((parsed.nyPflAmount ?: 0.0) + (parsed.nySdiAmount ?: 0.0))
            val appStat = round2(appSummary.nyPflAmount + appSummary.nySdiAmount)
            items.add(
                compareField(
                    key = "ny_statutory",
                    category = ReconciliationCategory.TAXES,
                    label = "NY PFL + SDI",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appStat,
                    paystubValue = stubStat,
                    tolerance = MONEY_TOLERANCE,
                    treatZeroAppAsMissing = !paySettings.includeNyStatutoryTaxes && stubStat > 0.01,
                    fixHint = if (!paySettings.includeNyStatutoryTaxes) "Enable NY PFL + SDI in tax settings" else "Align gross pay"
                )
            )
        }

        // 5. Custom Taxes (matched, MISSING_IN_APP, EXTRA_IN_APP)
        val matchedAppTaxIndices = mutableSetOf<Int>()
        for ((stubIdx, stubTax) in reviewedCustomTaxes.withIndex()) {
            val matchIdx = findBestMatchingIndex(
                targetName = stubTax.name,
                candidates = paySettings.customTaxes.map { it.name },
                alreadyMatched = matchedAppTaxIndices
            )
            if (matchIdx != null) {
                matchedAppTaxIndices.add(matchIdx)
                val appAmt = appSummary.itemizedCustomTaxes.getOrNull(matchIdx)?.amount ?: 0.0
                items.add(
                    compareField(
                        key = "custom_tax_${normalizeNameKey(stubTax.name)}_$stubIdx",
                        category = ReconciliationCategory.TAXES,
                        label = stubTax.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = appAmt,
                        paystubValue = stubTax.amount,
                        tolerance = MONEY_TOLERANCE,
                        fixHint = "Sync '${stubTax.name}' rate to paystub"
                    )
                )
            } else {
                items.add(
                    ReconciliationItem(
                        key = "custom_tax_missing_${normalizeNameKey(stubTax.name)}_$stubIdx",
                        category = ReconciliationCategory.TAXES,
                        label = stubTax.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = 0.0,
                        paystubValue = round2(stubTax.amount),
                        delta = round2(-stubTax.amount),
                        status = ReconciliationStatus.MISSING_IN_APP,
                        fixHint = "Add '${stubTax.name}' to Custom Taxes"
                    )
                )
            }
        }
        val unmatchedAppCustomTaxIds = mutableSetOf<String>()
        paySettings.customTaxes.forEachIndexed { idx, appTax ->
            if (idx !in matchedAppTaxIndices) {
                unmatchedAppCustomTaxIds.add(appTax.id)
                val appAmt = appSummary.itemizedCustomTaxes.getOrNull(idx)?.amount ?: 0.0
                items.add(
                    ReconciliationItem(
                        key = "custom_tax_extra_${appTax.id}",
                        category = ReconciliationCategory.TAXES,
                        label = appTax.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = round2(appAmt),
                        paystubValue = 0.0,
                        delta = round2(appAmt),
                        status = ReconciliationStatus.EXTRA_IN_APP,
                        fixHint = "Not on paystub — remove '${appTax.name}' if no longer withheld"
                    )
                )
            }
        }

        // 6. Standard Deductions: Trad 401(k), Roth 401(k), Union Dues
        if (parsed.traditional401kAmount != null || appSummary.traditional401kAmount > MONEY_TOLERANCE) {
            val stubAmt = parsed.traditional401kAmount ?: 0.0
            val appAmt = appSummary.traditional401kAmount
            val statusOverride = when {
                parsed.traditional401kAmount != null && appAmt < 0.01 && stubAmt > 0.01 -> ReconciliationStatus.MISSING_IN_APP
                parsed.traditional401kAmount == null && appAmt > MONEY_TOLERANCE -> ReconciliationStatus.EXTRA_IN_APP
                else -> null
            }
            items.add(
                compareField(
                    key = "trad_401k",
                    category = ReconciliationCategory.DEDUCTIONS,
                    label = "Traditional 401(k)",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appAmt,
                    paystubValue = stubAmt,
                    tolerance = MONEY_TOLERANCE,
                    statusOverride = statusOverride,
                    fixHint = "Update Traditional 401(k) % from paystub"
                )
            )
        }
        if (parsed.roth401kAmount != null || appSummary.roth401kAmount > MONEY_TOLERANCE) {
            val stubAmt = parsed.roth401kAmount ?: 0.0
            val appAmt = appSummary.roth401kAmount
            val statusOverride = when {
                parsed.roth401kAmount != null && appAmt < 0.01 && stubAmt > 0.01 -> ReconciliationStatus.MISSING_IN_APP
                parsed.roth401kAmount == null && appAmt > MONEY_TOLERANCE -> ReconciliationStatus.EXTRA_IN_APP
                else -> null
            }
            items.add(
                compareField(
                    key = "roth_401k",
                    category = ReconciliationCategory.DEDUCTIONS,
                    label = "Roth 401(k)",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appAmt,
                    paystubValue = stubAmt,
                    tolerance = MONEY_TOLERANCE,
                    statusOverride = statusOverride,
                    fixHint = "Update Roth 401(k) % from paystub"
                )
            )
        }
        if (parsed.unionDuesAmount != null || appSummary.unionDuesAmount > MONEY_TOLERANCE) {
            val stubAmt = parsed.unionDuesAmount ?: 0.0
            val appAmt = appSummary.unionDuesAmount
            val statusOverride = when {
                parsed.unionDuesAmount != null && appAmt < 0.01 && stubAmt > 0.01 -> ReconciliationStatus.MISSING_IN_APP
                parsed.unionDuesAmount == null && appAmt > MONEY_TOLERANCE -> ReconciliationStatus.EXTRA_IN_APP
                else -> null
            }
            items.add(
                compareField(
                    key = "union_dues",
                    category = ReconciliationCategory.DEDUCTIONS,
                    label = "Union Dues",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appAmt,
                    paystubValue = stubAmt,
                    tolerance = MONEY_TOLERANCE,
                    statusOverride = statusOverride,
                    fixHint = "Sync Union Dues rate from paystub"
                )
            )
        }

        // 7. Custom Deductions (matched, MISSING_IN_APP, EXTRA_IN_APP)
        val matchedAppDedIndices = mutableSetOf<Int>()
        for ((stubIdx, stubDed) in reviewedOtherDeductions.withIndex()) {
            val matchIdx = findBestMatchingIndex(
                targetName = stubDed.name,
                candidates = paySettings.customDeductions.map { it.name },
                alreadyMatched = matchedAppDedIndices
            )
            if (matchIdx != null) {
                matchedAppDedIndices.add(matchIdx)
                val appAmt = appSummary.itemizedCustomDeductions.getOrNull(matchIdx)?.amount ?: 0.0
                items.add(
                    compareField(
                        key = "custom_ded_${normalizeNameKey(stubDed.name)}_$stubIdx",
                        category = ReconciliationCategory.DEDUCTIONS,
                        label = stubDed.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = appAmt,
                        paystubValue = stubDed.amount,
                        tolerance = MONEY_TOLERANCE,
                        fixHint = "Sync '${stubDed.name}' amount/rate to paystub"
                    )
                )
            } else {
                items.add(
                    ReconciliationItem(
                        key = "custom_ded_missing_${normalizeNameKey(stubDed.name)}_$stubIdx",
                        category = ReconciliationCategory.DEDUCTIONS,
                        label = stubDed.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = 0.0,
                        paystubValue = round2(stubDed.amount),
                        delta = round2(-stubDed.amount),
                        status = ReconciliationStatus.MISSING_IN_APP,
                        fixHint = "Add '${stubDed.name}' to Custom Deductions"
                    )
                )
            }
        }
        val unmatchedAppCustomDeductionIds = mutableSetOf<String>()
        paySettings.customDeductions.forEachIndexed { idx, appDed ->
            if (idx !in matchedAppDedIndices) {
                unmatchedAppCustomDeductionIds.add(appDed.id)
                val appAmt = appSummary.itemizedCustomDeductions.getOrNull(idx)?.amount ?: 0.0
                items.add(
                    ReconciliationItem(
                        key = "custom_ded_extra_${appDed.id}",
                        category = ReconciliationCategory.DEDUCTIONS,
                        label = appDed.name,
                        unit = ReconciliationUnit.CURRENCY,
                        appValue = round2(appAmt),
                        paystubValue = 0.0,
                        delta = round2(appAmt),
                        status = ReconciliationStatus.EXTRA_IN_APP,
                        fixHint = "Not on paystub — remove '${appDed.name}' if no longer deducted"
                    )
                )
            }
        }

        // 8. Summary: Net Pay
        if (parsed.netPay != null) {
            items.add(
                compareField(
                    key = "net_pay",
                    category = ReconciliationCategory.SUMMARY,
                    label = "Net Take-Home Pay",
                    unit = ReconciliationUnit.CURRENCY,
                    appValue = appSummary.netPay,
                    paystubValue = parsed.netPay,
                    tolerance = MONEY_TOLERANCE,
                    fixHint = "Apply hours, rate, tax & deduction fixes to align Net Pay"
                )
            )
        }

        val discrepancies = items.filter { it.status != ReconciliationStatus.MATCHED }
        return PaystubReconciliationReport(
            period = period,
            appSummary = appSummary,
            items = items,
            discrepancies = discrepancies,
            unmatchedAppCustomTaxIds = unmatchedAppCustomTaxIds,
            unmatchedAppCustomDeductionIds = unmatchedAppCustomDeductionIds,
            hasDiscrepancies = discrepancies.isNotEmpty()
        )
    }

    /**
     * Builds a concrete adjustment plan so logged Straight and Overtime hours in [period] match
     * the paystub exactly:
     * - Positive deltas create a clean `[Paystub Match]` entry on `endDateIso` (`assignToNextPayroll = false`).
     * - Negative deltas trim hours cleanly from the latest matched shifts backwards without going below 0.
     * - Mixed deltas combine both so resulting totals match to the hundredth of an hour.
     */
    fun buildAutoMatchHoursPlan(
        period: MatchedPeriodResolution,
        targetStraightHours: Double?,
        targetOvertimeHours: Double?,
        @Suppress("UNUSED_PARAMETER") paySettings: PaySettings = PaySettings()
    ): HoursAdjustmentPlan {
        val straightDelta = targetStraightHours?.let { round2(it - period.loggedStraightHours) } ?: 0.0
        val overtimeDelta = targetOvertimeHours?.let { round2(it - period.loggedOvertimeHours) } ?: 0.0

        if (abs(straightDelta) < 0.01 && abs(overtimeDelta) < 0.01) {
            return HoursAdjustmentPlan(
                straightDelta = 0.0,
                overtimeDelta = 0.0,
                updatedEntries = emptyList(),
                addedEntry = null,
                description = "Logged hours already match paystub"
            )
        }

        // Case 1: No shifts logged yet in this period -> add one [Paystub Match] entry on endDateIso
        if (period.matchedEntries.isEmpty()) {
            val addStraight = (targetStraightHours ?: 0.0).coerceAtLeast(0.0)
            val addOt = (targetOvertimeHours ?: 0.0).coerceAtLeast(0.0)
            val entry = TimeEntry(
                dateIso = period.endDateIso,
                straightHours = round2(addStraight),
                overtimeHours = round2(addOt),
                notes = "[Paystub Match] Synced ${formatHoursCompact(addStraight)} reg, ${formatHoursCompact(addOt)} OT",
                assignToNextPayroll = false
            )
            return HoursAdjustmentPlan(
                straightDelta = straightDelta,
                overtimeDelta = overtimeDelta,
                updatedEntries = emptyList(),
                addedEntry = entry,
                description = "Add [Paystub Match] shift on ${period.endDateIso} (${formatHoursCompact(addStraight)} reg, ${formatHoursCompact(addOt)} OT)"
            )
        }

        val working = period.matchedEntries.toMutableList()
        val modifiedIds = mutableSetOf<String>()

        // Reduce negative straight hours from latest shift backwards
        if (straightDelta < -0.005) {
            var toReduce = abs(straightDelta)
            for (idx in working.indices.reversed()) {
                if (toReduce <= 0.001) break
                val entry = working[idx]
                val available = entry.straightHours.coerceAtLeast(0.0)
                if (available <= 0.0) continue
                val take = minOf(available, toReduce)
                working[idx] = entry.copy(straightHours = round2((available - take).coerceAtLeast(0.0)))
                modifiedIds.add(entry.id)
                toReduce = round2((toReduce - take).coerceAtLeast(0.0))
            }
        }

        // Reduce negative overtime hours from latest shift backwards
        if (overtimeDelta < -0.005) {
            var toReduce = abs(overtimeDelta)
            for (idx in working.indices.reversed()) {
                if (toReduce <= 0.001) break
                val entry = working[idx]
                val available = entry.overtimeHours.coerceAtLeast(0.0)
                if (available <= 0.0) continue
                val take = minOf(available, toReduce)
                working[idx] = entry.copy(overtimeHours = round2((available - take).coerceAtLeast(0.0)))
                modifiedIds.add(entry.id)
                toReduce = round2((toReduce - take).coerceAtLeast(0.0))
            }
        }

        val updatedEntries = working.filter { it.id in modifiedIds }

        // Add any positive deltas via a dedicated [Paystub Match] entry on endDateIso (assignToNextPayroll = false)
        val positiveStraight = if (straightDelta > 0.005) round2(straightDelta) else 0.0
        val positiveOt = if (overtimeDelta > 0.005) round2(overtimeDelta) else 0.0
        val addedEntry = if (positiveStraight > 0.0 || positiveOt > 0.0) {
            val parts = buildList {
                if (positiveStraight > 0.0) add("+${formatHoursCompact(positiveStraight)} reg")
                if (positiveOt > 0.0) add("+${formatHoursCompact(positiveOt)} OT")
            }.joinToString(", ")
            TimeEntry(
                dateIso = period.endDateIso,
                straightHours = positiveStraight,
                overtimeHours = positiveOt,
                notes = "[Paystub Match] Adjustment ($parts)",
                assignToNextPayroll = false
            )
        } else {
            null
        }

        val descParts = buildList {
            if (updatedEntries.isNotEmpty()) {
                add("adjust ${updatedEntries.size} shift${if (updatedEntries.size == 1) "" else "s"}")
            }
            if (addedEntry != null) {
                val addParts = buildList {
                    if (positiveStraight > 0.0) add("+${formatHoursCompact(positiveStraight)} reg")
                    if (positiveOt > 0.0) add("+${formatHoursCompact(positiveOt)} OT")
                }.joinToString(", ")
                add("add [Paystub Match] ($addParts) on ${period.endDateIso}")
            }
        }.joinToString(" & ").replaceFirstChar { it.uppercase() }

        return HoursAdjustmentPlan(
            straightDelta = straightDelta,
            overtimeDelta = overtimeDelta,
            updatedEntries = updatedEntries,
            addedEntry = addedEntry,
            description = descParts.ifBlank { "Match paystub hours" }
        )
    }

    /** Applies an [HoursAdjustmentPlan] onto a list of period entries (non-destructive copy). */
    fun applyHoursPlan(periodEntries: List<TimeEntry>, plan: HoursAdjustmentPlan): List<TimeEntry> {
        val updatesById = plan.updatedEntries.associateBy { it.id }
        val mapped = periodEntries.map { updatesById[it.id] ?: it }
        return if (plan.addedEntry != null) mapped + plan.addedEntry else mapped
    }

    /**
     * Produces the reconciled [PaySettings] from [parsed] and [options], including optional
     * progressive extra-withholding calibration and optional removal of unmatched custom lines.
     */
    fun buildReconciledPaySettings(
        parsed: ParsedPaystubResult,
        currentPaySettings: PaySettings,
        options: ReconciliationFixOptions = ReconciliationFixOptions()
    ): ReconciledPaySettingsResult {
        var updated = currentPaySettings
        val gross = parsed.grossPay?.takeIf { it > 0.0 }
        val reviewedCustomTaxes = (options.editedCustomTaxes ?: parsed.customTaxes)
            .filter { it.name.isNotBlank() && it.amount >= 0.0 }
        val reviewedOtherDeductions = (options.editedOtherDeductions ?: parsed.otherDeductions)
            .filter { it.name.isNotBlank() && it.amount >= 0.0 }

        // 1. Hourly Rates
        if (options.applyRates) {
            parsed.regularHourlyRate?.let { reg ->
                updated = updated.copy(regularHourlyRate = reg)
            }
            parsed.overtimeHourlyRate?.let { ot ->
                val expected15 = updated.regularHourlyRate * 1.5
                if (abs(ot - expected15) <= 0.05) {
                    updated = updated.copy(
                        overtimeMultiplier = 1.5,
                        useCustomOvertimeRate = false,
                        customOvertimeHourlyRate = ot
                    )
                } else {
                    updated = updated.copy(
                        useCustomOvertimeRate = true,
                        customOvertimeHourlyRate = ot
                    )
                }
            }
        }

        // 2. Tax engine mode
        updated = updated.copy(taxCalculationMode = options.taxEngineMode)

        // 3. NY local jurisdiction
        parsed.detectedNyLocalType?.let { localType ->
            updated = updated.copy(nyLocalTaxType = localType)
        } ?: run {
            if (gross != null && parsed.stateTaxAmount != null && parsed.localTaxAmount == null) {
                updated = updated.copy(nyLocalTaxType = NyLocalTaxType.NONE)
            }
        }

        // 4. Statutory toggles & NY PFL rate / optional SDI sync
        if (parsed.detectedFica) {
            updated = updated.copy(includeFicaTaxes = true)
        }
        if (parsed.detectedNyStatutory) {
            updated = updated.copy(includeNyStatutoryTaxes = true)
        }
        if (parsed.nyPflAmount != null && gross != null && gross > 0.0) {
            val pflPct = round3((parsed.nyPflAmount / gross) * 100.0).coerceIn(0.0, 10.0)
            updated = updated.copy(includeNyStatutoryTaxes = true, nyPflRatePercent = pflPct)
        }
        if (parsed.nySdiAmount != null && parsed.nySdiAmount > 0.0) {
            updated = updated.copy(includeNyStatutoryTaxes = true, includeNySdi = true)
        } else if (parsed.nyPflAmount != null && parsed.nySdiAmount == null) {
            updated = updated.copy(includeNySdi = false)
        }

        // 5. 401(k) percentages
        val tradPct = parsed.traditional401kAmount?.let { amt ->
            gross?.let { round2((amt / it) * 100.0) }
        } ?: parsed.traditional401kPercent
        val rothPct = parsed.roth401kAmount?.let { amt ->
            gross?.let { round2((amt / it) * 100.0) }
        } ?: parsed.roth401kPercent

        when {
            tradPct != null && rothPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.SPLIT,
                    traditional401kPercent = tradPct,
                    roth401kPercent = rothPct
                )
            }
            rothPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.ROTH,
                    traditional401kPercent = 0.0,
                    roth401kPercent = rothPct
                )
            }
            tradPct != null -> {
                updated = updated.copy(
                    contribution401kType = Contribution401kType.TRADITIONAL,
                    traditional401kPercent = tradPct,
                    roth401kPercent = 0.0
                )
            }
        }

        // 6. Union Dues & hourly COPE
        val totalStubHours = (parsed.straightHours ?: 0.0) + (parsed.overtimeHours ?: 0.0)
        parsed.unionDuesAmount?.let { totalUnionAmt ->
            val copeAmt = parsed.unionCopeAmount
            val baseUnionAmt = if (copeAmt != null) (totalUnionAmt - copeAmt).coerceAtLeast(0.0) else totalUnionAmt
            if (copeAmt != null && totalStubHours > 0.0) {
                updated = updated.copy(unionCopePerHour = round2(copeAmt / totalStubHours))
            } else if (copeAmt == null) {
                updated = updated.copy(unionCopePerHour = 0.0)
            }
            val pct = gross?.let { round2((baseUnionAmt / it) * 100.0) }
            if (options.saveAsPercent && pct != null) {
                updated = updated.copy(unionDuesMode = DeductionMode.PERCENTAGE, unionDuesValue = pct)
            } else {
                updated = updated.copy(unionDuesMode = DeductionMode.FIXED_AMOUNT, unionDuesValue = round2(baseUnionAmt))
            }
        }

        // 7. Custom Deductions (smart merge + optional unmatched removal + optional gap line)
        val matchedExistingDedIndices = mutableSetOf<Int>()
        val mergedDeductions = mutableListOf<CustomDeduction>()

        // Avoid double-counting FSA Transit if it is tracked in reviewedOtherDeductions
        if (reviewedOtherDeductions.any { ded ->
                val norm = normalizeNameKey(ded.name)
                norm.contains("fsa") && (norm.contains("transit") || norm.contains("commut"))
            }
        ) {
            updated = updated.copy(fsaTransitPreTax = 0.0)
        }

        for (stubDed in reviewedOtherDeductions) {
            val existingIdx = findBestMatchingIndex(
                targetName = stubDed.name,
                candidates = currentPaySettings.customDeductions.map { it.name },
                alreadyMatched = matchedExistingDedIndices
            )
            val existing = existingIdx?.let {
                matchedExistingDedIndices.add(it)
                currentPaySettings.customDeductions[it]
            }
            val pct = gross?.let { round2((stubDed.amount / it) * 100.0) }
            val usePct = options.saveAsPercent && pct != null
            mergedDeductions.add(
                CustomDeduction(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    name = stubDed.name.trim(),
                    value = if (usePct) pct else round2(stubDed.amount),
                    mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                    isPreTax = stubDed.isPreTax
                )
            )
        }

        if (!options.removeUnmatchedAppDeductions) {
            currentPaySettings.customDeductions.forEachIndexed { idx, existing ->
                if (idx !in matchedExistingDedIndices) {
                    mergedDeductions.add(existing)
                }
            }
        }

        val liveGap = computeLiveNetGap(parsed, gross, reviewedCustomTaxes, reviewedOtherDeductions)
        if (options.includeGapDeduction && liveGap != null && liveGap > 1.50) {
            val gapPct = gross?.let { round2((liveGap / it) * 100.0) }
            val usePct = options.saveAsPercent && gapPct != null
            val gapName = options.gapLabel.trim().ifEmpty { "Other Paycheck Deductions" }
            val existingGapIdx = mergedDeductions.indexOfFirst { normalizeNameKey(it.name) == normalizeNameKey(gapName) }
            val gapItem = CustomDeduction(
                id = if (existingGapIdx >= 0) mergedDeductions[existingGapIdx].id else java.util.UUID.randomUUID().toString(),
                name = gapName,
                value = if (usePct) gapPct else liveGap,
                mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                isPreTax = options.gapPreTax
            )
            if (existingGapIdx >= 0) {
                mergedDeductions[existingGapIdx] = gapItem
            } else {
                mergedDeductions.add(gapItem)
            }
        }
        updated = updated.copy(customDeductions = mergedDeductions)

        // Compute effective income-taxable wages at this gross pay using the exact PayCalculator rules
        val effectiveTrad401kAtGross = gross?.let { it * (updated.activeTraditional401kPercent / 100.0) }
            ?: (parsed.traditional401kAmount ?: 0.0)
        val effectivePreTaxCustomAtGross = if (gross != null) {
            (updated.fsaTransitPreTax.coerceAtLeast(0.0) + updated.customDeductions.filter { it.isPreTax }.sumOf { ded ->
                when (ded.mode) {
                    DeductionMode.PERCENTAGE -> gross * (ded.value.coerceIn(0.0, 100.0) / 100.0)
                    DeductionMode.FIXED_AMOUNT -> ded.value.coerceAtLeast(0.0)
                    DeductionMode.PER_HOUR -> totalStubHours * ded.value.coerceAtLeast(0.0)
                }.coerceAtMost(gross)
            }).coerceAtMost(gross)
        } else {
            reviewedOtherDeductions.filter { it.isPreTax }.sumOf { it.amount }
        }
        val incomeTaxable = gross?.let { (it - effectiveTrad401kAtGross - effectivePreTaxCustomAtGross).coerceAtLeast(1.0) }

        // 8. Custom Taxes (smart merge + optional unmatched removal)
        val matchedExistingTaxIndices = mutableSetOf<Int>()
        val mergedTaxes = mutableListOf<CustomTax>()

        for (stubTax in reviewedCustomTaxes) {
            val existingIdx = findBestMatchingIndex(
                targetName = stubTax.name,
                candidates = currentPaySettings.customTaxes.map { it.name },
                alreadyMatched = matchedExistingTaxIndices
            )
            val existing = existingIdx?.let {
                matchedExistingTaxIndices.add(it)
                currentPaySettings.customTaxes[it]
            }
            val base = if (stubTax.appliesToTaxableWages) incomeTaxable else gross
            val pct = base?.let { round2((stubTax.amount / it) * 100.0) }
            val usePct = options.saveAsPercent && pct != null
            mergedTaxes.add(
                CustomTax(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    name = stubTax.name.trim(),
                    value = if (usePct) pct else round2(stubTax.amount),
                    mode = if (usePct) DeductionMode.PERCENTAGE else DeductionMode.FIXED_AMOUNT,
                    appliesToTaxableWages = stubTax.appliesToTaxableWages
                )
            )
        }

        if (!options.removeUnmatchedAppTaxes) {
            currentPaySettings.customTaxes.forEachIndexed { idx, existing ->
                if (idx !in matchedExistingTaxIndices) {
                    mergedTaxes.add(existing)
                }
            }
        }
        updated = updated.copy(customTaxes = mergedTaxes)

        // 9. Flat tax values (always synced so Flat mode works immediately if selected or switched to)
        parsed.federalTaxAmount?.let { amt ->
            val pct = incomeTaxable?.let { round2((amt / it) * 100.0) }
            if (options.saveAsPercent && pct != null) {
                updated = updated.copy(federalTaxMode = DeductionMode.PERCENTAGE, federalTaxValue = pct)
            } else {
                updated = updated.copy(federalTaxMode = DeductionMode.FIXED_AMOUNT, federalTaxValue = round2(amt))
            }
        }
        parsed.stateTaxAmount?.let { amt ->
            val pct = incomeTaxable?.let { round2((amt / it) * 100.0) }
            if (options.saveAsPercent && pct != null) {
                updated = updated.copy(stateTaxMode = DeductionMode.PERCENTAGE, stateTaxValue = pct)
            } else {
                updated = updated.copy(stateTaxMode = DeductionMode.FIXED_AMOUNT, stateTaxValue = round2(amt))
            }
        }
        parsed.localTaxAmount?.let { amt ->
            val pct = gross?.let { round2((amt / it) * 100.0) }
            if (options.saveAsPercent && pct != null) {
                updated = updated.copy(localTaxMode = DeductionMode.PERCENTAGE, localTaxValue = pct)
            } else {
                updated = updated.copy(localTaxMode = DeductionMode.FIXED_AMOUNT, localTaxValue = round2(amt))
            }
        }

        // 10. Progressive Extra Federal / NY State Withholding Calibration
        var withholdingNote: String? = null
        if (options.taxEngineMode == TaxCalculationMode.PROGRESSIVE_NY_FEDERAL &&
            options.calibrateExtraWithholding &&
            incomeTaxable != null
        ) {
            val payPeriods = updated.payPeriodsPerYear.coerceAtLeast(1)
            val baseFed = TaxEngine2026.calculateFederalWithholding(
                periodTaxableWages = incomeTaxable,
                payPeriodsPerYear = payPeriods,
                filingStatus = updated.filingStatus
            ).taxAmount
            val baseState = TaxEngine2026.calculateNyStateWithholding(
                periodTaxableWages = incomeTaxable,
                payPeriodsPerYear = payPeriods,
                filingStatus = updated.filingStatus
            ).taxAmount

            val noteParts = mutableListOf<String>()

            parsed.federalTaxAmount?.let { stubFed ->
                val diff = round2(stubFed - baseFed)
                when {
                    diff > MONEY_TOLERANCE -> updated = updated.copy(extraFederalWithholding = diff)
                    diff < -MONEY_TOLERANCE -> {
                        updated = updated.copy(extraFederalWithholding = 0.0)
                        noteParts.add(
                            "Federal tax on stub ($${"%.2f".format(stubFed)}) is lower than standard 2026 brackets ($${"%.2f".format(baseFed)})"
                        )
                    }
                    else -> updated = updated.copy(extraFederalWithholding = 0.0)
                }
            }

            parsed.stateTaxAmount?.let { stubState ->
                val diff = round2(stubState - baseState)
                when {
                    diff > MONEY_TOLERANCE -> updated = updated.copy(extraStateWithholding = diff)
                    diff < -MONEY_TOLERANCE -> {
                        updated = updated.copy(extraStateWithholding = 0.0)
                        noteParts.add(
                            "NY State tax on stub ($${"%.2f".format(stubState)}) is lower than standard 2026 brackets ($${"%.2f".format(baseState)})"
                        )
                    }
                    else -> updated = updated.copy(extraStateWithholding = 0.0)
                }
            }

            if (noteParts.isNotEmpty()) {
                withholdingNote = noteParts.joinToString("; ") +
                    " — likely due to W-4 dependents/credits or filing status. Switch to Flat % mode to match this paystub to the penny."
            }
        }

        return ReconciledPaySettingsResult(
            paySettings = updated,
            withholdingNote = withholdingNote
        )
    }

    /**
     * Simulates applying both [options] (to [PaySettings]) and [adjustedPeriodEntries] (to the
     * period's shifts), predicting the resulting Net/Gross/Taxes/Deductions and remaining discrepancies.
     */
    fun simulateAfterFix(
        parsed: ParsedPaystubResult,
        period: MatchedPeriodResolution,
        currentPaySettings: PaySettings,
        options: ReconciliationFixOptions,
        adjustedPeriodEntries: List<TimeEntry>
    ): AfterFixPreview {
        val settingsResult = buildReconciledPaySettings(parsed, currentPaySettings, options)
        val nextPaySettings = settingsResult.paySettings
        val nextPeriod = period.copy(
            matchedEntries = adjustedPeriodEntries,
            loggedStraightHours = round2(adjustedPeriodEntries.sumOf { it.straightHours.coerceAtLeast(0.0) }),
            loggedOvertimeHours = round2(adjustedPeriodEntries.sumOf { it.overtimeHours.coerceAtLeast(0.0) })
        )

        val reviewedTaxes = options.editedCustomTaxes ?: parsed.customTaxes
        val baseReviewedDeds = options.editedOtherDeductions ?: parsed.otherDeductions
        val gross = parsed.grossPay?.takeIf { it > 0.0 }
        val liveGap = computeLiveNetGap(parsed, gross, reviewedTaxes, baseReviewedDeds)
        val effectiveReviewedDeds = if (options.includeGapDeduction && liveGap != null && liveGap > 1.50) {
            val gapName = options.gapLabel.trim().ifEmpty { "Other Paycheck Deductions" }
            if (baseReviewedDeds.none { normalizeNameKey(it.name) == normalizeNameKey(gapName) }) {
                baseReviewedDeds + DetectedOtherDeduction(
                    name = gapName,
                    amount = liveGap,
                    percentOfGross = gross?.let { round2((liveGap / it) * 100.0) },
                    isPreTax = options.gapPreTax
                )
            } else {
                baseReviewedDeds
            }
        } else {
            baseReviewedDeds
        }

        val afterReport = buildReport(
            parsed = parsed,
            period = nextPeriod,
            paySettings = nextPaySettings,
            reviewedCustomTaxes = reviewedTaxes,
            reviewedOtherDeductions = effectiveReviewedDeds
        )

        val predicted = afterReport.appSummary
        return AfterFixPreview(
            nextPaySettings = nextPaySettings,
            nextPeriodEntries = adjustedPeriodEntries,
            predictedSummary = predicted,
            netDeltaVsPaystub = parsed.netPay?.let { round2(predicted.netPay - it) },
            grossDeltaVsPaystub = parsed.grossPay?.let { round2(predicted.grossPay - it) },
            remainingDiscrepancies = afterReport.discrepancies,
            withholdingNote = settingsResult.withholdingNote
        )
    }

    fun computeLiveNetGap(
        parsed: ParsedPaystubResult,
        gross: Double?,
        reviewedCustomTaxes: List<DetectedCustomTax>,
        reviewedOtherDeductions: List<DetectedOtherDeduction>
    ): Double? {
        if (gross == null || parsed.netPay == null || parsed.netPay <= 0.0 || gross <= parsed.netPay) {
            return null
        }
        val standardTotal = listOfNotNull(
            parsed.federalTaxAmount,
            parsed.stateTaxAmount,
            parsed.localTaxAmount,
            parsed.socialSecurityAmount,
            parsed.medicareAmount,
            parsed.nyPflAmount,
            parsed.nySdiAmount,
            parsed.unionDuesAmount,
            parsed.traditional401kAmount,
            parsed.roth401kAmount
        ).sum()
        val totalDetected = standardTotal +
            reviewedCustomTaxes.sumOf { it.amount } +
            reviewedOtherDeductions.sumOf { it.amount }
        val diff = (gross - parsed.netPay) - totalDetected
        return if (diff > 1.50) round2(diff) else null
    }

    private fun resolveCycleSpanDays(settings: PayrollPeriodSettings): Long {
        return when (settings.cycleType) {
            PayrollCycleType.WEEKLY -> 6L
            PayrollCycleType.BI_WEEKLY -> 13L
            PayrollCycleType.CUSTOM_RANGE -> {
                val s = settings.customStartDateIso?.let { PayCalculator.parseDateOrNull(it) }
                val e = settings.customEndDateIso?.let { PayCalculator.parseDateOrNull(it) }
                if (s != null && e != null) {
                    abs(ChronoUnit.DAYS.between(s, e)).coerceIn(1L, 31L)
                } else {
                    6L
                }
            }
        }
    }

    private fun inferPeriodEndFromPayDate(payDate: LocalDate, settings: PayrollPeriodSettings): LocalDate {
        return when (settings.cycleType) {
            PayrollCycleType.WEEKLY -> {
                val endDow = PayrollPeriodCalculator.endDayOfWeek(settings)
                payDate.with(TemporalAdjusters.previousOrSame(endDow))
            }
            PayrollCycleType.BI_WEEKLY -> {
                val cutTime = PayrollPeriodCalculator.cutoffTime(settings)
                val window = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 0, now = payDate.atTime(cutTime))
                val winEnd = window.endDateTime.toLocalDate()
                if (winEnd.isAfter(payDate)) {
                    PayrollPeriodCalculator.resolveWindow(settings, periodOffset = -1, now = payDate.atTime(cutTime))
                        .endDateTime.toLocalDate()
                } else {
                    winEnd
                }
            }
            PayrollCycleType.CUSTOM_RANGE -> payDate
        }
    }

    private fun matchEntriesForPeriod(
        entries: List<TimeEntry>,
        startDate: LocalDate,
        endDate: LocalDate,
        payrollSettings: PayrollPeriodSettings
    ): List<TimeEntry> {
        val spanDays = ChronoUnit.DAYS.between(startDate, endDate)
        val endDow = PayrollPeriodCalculator.endDayOfWeek(payrollSettings)
        val isAlignedWeekly = payrollSettings.cycleType == PayrollCycleType.WEEKLY &&
            spanDays == 6L &&
            endDate.dayOfWeek == endDow
        val isAlignedBiWeekly = payrollSettings.cycleType == PayrollCycleType.BI_WEEKLY &&
            spanDays == 13L &&
            endDate.dayOfWeek == endDow

        if (isAlignedWeekly || isAlignedBiWeekly) {
            val cutTime = PayrollPeriodCalculator.cutoffTime(payrollSettings)
            val window = PayrollWindow(
                startDateTime = startDate.minusDays(1).atTime(cutTime),
                endDateTime = endDate.atTime(cutTime),
                offsetFromCurrent = 0,
                isCustomRange = false
            )
            return entries.filter { entry ->
                PayrollPeriodCalculator.isEntryInWindow(entry, window, payrollSettings)
            }
        }

        // Non-aligned or custom range: inclusive [startDate, endDate], excluding assignToNextPayroll on endDate
        return entries.filter { entry ->
            val date = PayCalculator.parseDateOrNull(entry.dateIso) ?: return@filter false
            if (date.isBefore(startDate) || date.isAfter(endDate)) return@filter false
            if (date == endDate && entry.assignToNextPayroll) return@filter false
            true
        }
    }

    private fun compareField(
        key: String,
        category: ReconciliationCategory,
        label: String,
        unit: ReconciliationUnit,
        appValue: Double,
        paystubValue: Double,
        tolerance: Double,
        treatZeroAppAsMissing: Boolean = false,
        statusOverride: ReconciliationStatus? = null,
        fixHint: String? = null
    ): ReconciliationItem {
        val roundedApp = round2(appValue)
        val roundedStub = round2(paystubValue)
        val delta = round2(roundedApp - roundedStub)
        val status = statusOverride ?: when {
            treatZeroAppAsMissing -> ReconciliationStatus.MISSING_IN_APP
            abs(delta) <= tolerance -> ReconciliationStatus.MATCHED
            else -> ReconciliationStatus.MISMATCH
        }
        return ReconciliationItem(
            key = key,
            category = category,
            label = label,
            unit = unit,
            appValue = roundedApp,
            paystubValue = roundedStub,
            delta = delta,
            status = status,
            fixHint = if (status == ReconciliationStatus.MATCHED) null else fixHint
        )
    }

    private fun findBestMatchingIndex(
        targetName: String,
        candidates: List<String>,
        alreadyMatched: Set<Int>
    ): Int? {
        val normTarget = normalizeNameKey(targetName)
        if (normTarget.isEmpty()) return null

        // 1. Exact normalized match
        candidates.forEachIndexed { idx, cand ->
            if (idx !in alreadyMatched && normalizeNameKey(cand) == normTarget) {
                return idx
            }
        }
        // 2. Containment match (e.g., "HRA" <-> "HRA Deduction")
        candidates.forEachIndexed { idx, cand ->
            if (idx !in alreadyMatched) {
                val normCand = normalizeNameKey(cand)
                if (normCand.length >= 3 && normTarget.length >= 3 &&
                    (normCand.contains(normTarget) || normTarget.contains(normCand))
                ) {
                    return idx
                }
            }
        }
        return null
    }

    private fun buildHoursHint(kind: String, neededAdjustment: Double): String {
        val rounded = round2(neededAdjustment)
        val sign = if (rounded >= 0.0) "+" else "-"
        return "Adjust logged $kind hours by $sign${formatHoursCompact(abs(rounded))}"
    }

    private fun formatHoursCompact(value: Double): String {
        val rounded = round2(value)
        return if (rounded % 1.0 == 0.0) {
            "${rounded.toInt()}h"
        } else {
            "${"%.2f".format(rounded).trimEnd('0').trimEnd('.')}h"
        }
    }

    private fun normalizeNameKey(name: String): String =
        name.lowercase().replace(Regex("""[^a-z0-9]+"""), " ").trim()

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    private fun round3(value: Double): Double = round(value * 1000.0) / 1000.0
}
