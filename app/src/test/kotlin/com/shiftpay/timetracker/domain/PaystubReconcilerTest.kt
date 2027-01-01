package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.CustomDeduction
import com.shiftpay.timetracker.model.CustomTax
import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.FilingStatus
import com.shiftpay.timetracker.model.NyLocalTaxType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TaxCalculationMode
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PaystubReconcilerTest {

    private val defaultWeeklyPayroll = PayrollPeriodSettings(
        cycleType = PayrollCycleType.WEEKLY,
        endDayOfWeek = 3, // Wednesday
        cutoffHour = 14,  // 2:00 PM
        cutoffMinute = 0
    )

    @Test
    fun resolvesParsedRangeRespectingPayrollCutoffRules() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT) // 2026-12-10 (Thu) .. 2026-12-16 (Wed)

        val entries = listOf(
            // Prev Wed 12/09 7am-2pm -> belongs to PREVIOUS period (excluded)
            TimeEntry(id = "e_prev", dateIso = "2026-12-09", straightHours = 7.0, overtimeHours = 0.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 840),
            // Prev Wed 12/09 3pm-7pm (past 2pm cutoff) -> belongs to THIS period 12/10-12/16 (included!)
            TimeEntry(id = "e_carry_in", dateIso = "2026-12-09", straightHours = 4.0, overtimeHours = 0.0, shiftStartTimeMinutes = 900, shiftEndTimeMinutes = 1140),
            // Thu 12/10 -> included
            TimeEntry(id = "e_thu", dateIso = "2026-12-10", straightHours = 7.0, overtimeHours = 2.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 960),
            // Wed 12/16 7am-2pm (at cutoff) -> included
            TimeEntry(id = "e_wed_before", dateIso = "2026-12-16", straightHours = 7.0, overtimeHours = 0.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 840),
            // Wed 12/16 3pm-7pm (past cutoff) -> belongs to NEXT period (excluded!)
            TimeEntry(id = "e_wed_after", dateIso = "2026-12-16", straightHours = 4.0, overtimeHours = 1.0, shiftStartTimeMinutes = 900, shiftEndTimeMinutes = 1200)
        )

        val res = PaystubReconciler.resolvePaystubPeriodAndMatches(parsed, entries, defaultWeeklyPayroll)

        assertEquals("2026-12-10", res.startDateIso)
        assertEquals("2026-12-16", res.endDateIso)
        assertEquals(PeriodMatchSource.PARSED_RANGE, res.source)
        assertEquals(setOf("e_carry_in", "e_thu", "e_wed_before"), res.matchedEntries.map { it.id }.toSet())
        assertEquals(18.0, res.loggedStraightHours, 0.01)
        assertEquals(2.0, res.loggedOvertimeHours, 0.01)
    }

    @Test
    fun resolvesInferredFromEndPayDateFallbackAndUserOverride() {
        val entries = listOf(
            TimeEntry(id = "e1", dateIso = "2026-12-11", straightHours = 7.0, overtimeHours = 1.0),
            TimeEntry(id = "e2", dateIso = "2026-12-16", straightHours = 7.0, overtimeHours = 0.0, assignToNextPayroll = false),
            TimeEntry(id = "e3", dateIso = "2026-12-16", straightHours = 3.0, overtimeHours = 0.0, assignToNextPayroll = true)
        )

        // 1. Inferred from end date only
        val endOnly = ParsedPaystubResult(rawText = "W/E 12/16/2026", payPeriodEndDateIso = "2026-12-16")
        val resEnd = PaystubReconciler.resolvePaystubPeriodAndMatches(endOnly, entries, defaultWeeklyPayroll)
        assertEquals(PeriodMatchSource.INFERRED_FROM_END, resEnd.source)
        assertEquals("2026-12-10", resEnd.startDateIso)
        assertEquals("2026-12-16", resEnd.endDateIso)
        assertEquals(setOf("e1", "e2"), resEnd.matchedEntries.map { it.id }.toSet())

        // 2. Inferred from Pay Date (Fri 12/18 -> Wed 12/16 end -> Thu 12/10 start)
        val payDateOnly = ParsedPaystubResult(rawText = "Pay Date: 12/18/2026", payDateIso = "2026-12-18")
        val resPay = PaystubReconciler.resolvePaystubPeriodAndMatches(payDateOnly, entries, defaultWeeklyPayroll)
        assertEquals(PeriodMatchSource.INFERRED_FROM_PAY_DATE, resPay.source)
        assertEquals("2026-12-10", resPay.startDateIso)
        assertEquals("2026-12-16", resPay.endDateIso)

        // 3. Fallback current period when no dates present
        val noDates = ParsedPaystubResult(rawText = "Gross Pay 1000.00")
        val fixedNow = LocalDateTime.of(2026, 12, 15, 10, 0) // Tue Dec 15 -> Thu Dec 10 .. Wed Dec 16
        val resFallback = PaystubReconciler.resolvePaystubPeriodAndMatches(noDates, entries, defaultWeeklyPayroll, now = fixedNow)
        assertEquals(PeriodMatchSource.FALLBACK_CURRENT_PERIOD, resFallback.source)
        assertEquals("2026-12-10", resFallback.startDateIso)
        assertEquals("2026-12-16", resFallback.endDateIso)

        // 4. User override (non-aligned custom range excludes assignToNextPayroll on end date)
        val resOverride = PaystubReconciler.resolvePaystubPeriodAndMatches(
            parsed = noDates,
            entries = entries,
            payrollSettings = defaultWeeklyPayroll,
            overrideStartDateIso = "2026-12-11",
            overrideEndDateIso = "2026-12-16"
        )
        assertEquals(PeriodMatchSource.USER_OVERRIDE, resOverride.source)
        assertEquals(setOf("e1", "e2"), resOverride.matchedEntries.map { it.id }.toSet())
    }

    @Test
    fun buildsFullDiscrepancyReportCatchingMissingExtraAndMismatchedLines() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT)
        // Logged shifts differ: 30h straight (stub 35h), 4h OT (stub 6h)
        val entries = listOf(
            TimeEntry(id = "s1", dateIso = "2026-12-10", straightHours = 15.0, overtimeHours = 2.0),
            TimeEntry(id = "s2", dateIso = "2026-12-14", straightHours = 15.0, overtimeHours = 2.0)
        )
        val period = PaystubReconciler.resolvePaystubPeriodAndMatches(parsed, entries, defaultWeeklyPayroll)

        val currentSettings = PaySettings(
            regularHourlyRate = 40.0, // stub is 42.0
            overtimeMultiplier = 1.5, // 60.0 vs stub 63.0
            includeFicaTaxes = false, // missing FICA!
            includeNyStatutoryTaxes = true,
            nyLocalTaxType = NyLocalTaxType.NYC_RESIDENT,
            unionDuesValue = 0.0, // missing union dues!
            unionCopePerHour = 0.0,
            contribution401kType = Contribution401kType.TRADITIONAL,
            traditional401kPercent = 6.0,
            roth401kPercent = 0.0, // missing Roth 401k!
            customTaxes = listOf(
                CustomTax(id = "extra_tax_1", name = "Old City Levy", value = 15.0, mode = DeductionMode.FIXED_AMOUNT)
            ),
            customDeductions = listOf(
                CustomDeduction(id = "extra_ded_1", name = "Old Parking Pass", value = 25.0, mode = DeductionMode.FIXED_AMOUNT)
            )
        )

        val report = PaystubReconciler.buildReport(parsed, period, currentSettings)
        assertTrue(report.hasDiscrepancies)

        val byKey = report.items.associateBy { it.key }
        assertEquals(ReconciliationStatus.MISMATCH, byKey["straight_hours"]!!.status)
        assertEquals(-5.0, byKey["straight_hours"]!!.delta, 0.01)
        assertEquals(ReconciliationStatus.MISMATCH, byKey["overtime_hours"]!!.status)
        assertEquals(-2.0, byKey["overtime_hours"]!!.delta, 0.01)
        assertEquals(ReconciliationStatus.MISMATCH, byKey["regular_rate"]!!.status)
        assertEquals(ReconciliationStatus.MISMATCH, byKey["overtime_rate"]!!.status)
        assertEquals(ReconciliationStatus.MISMATCH, byKey["gross_pay"]!!.status)
        assertEquals(ReconciliationStatus.MISSING_IN_APP, byKey["fica"]!!.status)
        assertEquals(ReconciliationStatus.MISSING_IN_APP, byKey["union_dues"]!!.status)
        assertEquals(ReconciliationStatus.MISSING_IN_APP, byKey["roth_401k"]!!.status)

        // HRA Deduction on stub is MISSING_IN_APP
        val hraItem = report.items.first { it.label == "HRA Deduction" }
        assertEquals(ReconciliationStatus.MISSING_IN_APP, hraItem.status)

        // Old City Levy & Old Parking Pass are EXTRA_IN_APP and tracked in unmatched sets
        assertTrue("extra_tax_1" in report.unmatchedAppCustomTaxIds)
        assertTrue("extra_ded_1" in report.unmatchedAppCustomDeductionIds)
        assertEquals(ReconciliationStatus.EXTRA_IN_APP, report.items.first { it.label == "Old City Levy" }.status)
        assertEquals(ReconciliationStatus.EXTRA_IN_APP, report.items.first { it.label == "Old Parking Pass" }.status)
    }

    @Test
    fun buildsAutoMatchHoursPlansForPositiveNegativeMixedAndEmptyShifts() {
        val baseEntries = listOf(
            TimeEntry(id = "a", dateIso = "2026-12-10", straightHours = 7.0, overtimeHours = 1.0),
            TimeEntry(id = "b", dateIso = "2026-12-14", straightHours = 7.0, overtimeHours = 2.0)
        )
        val period = MatchedPeriodResolution(
            startDateIso = "2026-12-10",
            endDateIso = "2026-12-16",
            source = PeriodMatchSource.PARSED_RANGE,
            matchedEntries = baseEntries,
            loggedStraightHours = 14.0,
            loggedOvertimeHours = 3.0
        )

        // 1. Positive-only delta: adds [Paystub Match] entry on endDateIso with assignToNextPayroll = false
        val posPlan = PaystubReconciler.buildAutoMatchHoursPlan(period, targetStraightHours = 20.0, targetOvertimeHours = 5.0)
        assertEquals(6.0, posPlan.straightDelta, 0.01)
        assertEquals(2.0, posPlan.overtimeDelta, 0.01)
        assertTrue(posPlan.updatedEntries.isEmpty())
        val posAdded = posPlan.addedEntry
        assertNotNull(posAdded)
        assertEquals("2026-12-16", posAdded!!.dateIso)
        assertFalse(posAdded.assignToNextPayroll)
        assertTrue(posAdded.notes.contains("[Paystub Match]"))
        val afterPos = PaystubReconciler.applyHoursPlan(baseEntries, posPlan)
        assertEquals(20.0, afterPos.sumOf { it.straightHours }, 0.01)
        assertEquals(5.0, afterPos.sumOf { it.overtimeHours }, 0.01)

        // 2. Negative-only delta: reduces from latest shift backwards without going below 0
        val negPlan = PaystubReconciler.buildAutoMatchHoursPlan(period, targetStraightHours = 5.0, targetOvertimeHours = 0.5)
        assertNull(negPlan.addedEntry)
        assertEquals(2, negPlan.updatedEntries.size)
        val afterNeg = PaystubReconciler.applyHoursPlan(baseEntries, negPlan)
        assertEquals(5.0, afterNeg.sumOf { it.straightHours }, 0.01)
        assertEquals(0.5, afterNeg.sumOf { it.overtimeHours }, 0.01)
        assertTrue(afterNeg.all { it.straightHours >= 0.0 && it.overtimeHours >= 0.0 })

        // 3. Mixed delta (+3h straight, -1.5h OT)
        val mixedPlan = PaystubReconciler.buildAutoMatchHoursPlan(period, targetStraightHours = 17.0, targetOvertimeHours = 1.5)
        assertEquals(1, mixedPlan.updatedEntries.size)
        assertNotNull(mixedPlan.addedEntry)
        val afterMixed = PaystubReconciler.applyHoursPlan(baseEntries, mixedPlan)
        assertEquals(17.0, afterMixed.sumOf { it.straightHours }, 0.01)
        assertEquals(1.5, afterMixed.sumOf { it.overtimeHours }, 0.01)
        assertTrue(afterMixed.all { it.straightHours >= 0.0 && it.overtimeHours >= 0.0 })

        // 4. Empty matched entries -> creates one [Paystub Match] entry matching target hours
        val emptyPeriod = period.copy(matchedEntries = emptyList(), loggedStraightHours = 0.0, loggedOvertimeHours = 0.0)
        val emptyPlan = PaystubReconciler.buildAutoMatchHoursPlan(emptyPeriod, targetStraightHours = 35.0, targetOvertimeHours = 6.0)
        val emptyAdded = emptyPlan.addedEntry
        assertNotNull(emptyAdded)
        assertEquals(35.0, emptyAdded!!.straightHours, 0.01)
        assertEquals(6.0, emptyAdded.overtimeHours, 0.01)
        assertEquals("2026-12-16", emptyAdded.dateIso)
    }

    @Test
    fun calibratesExtraWithholdingProducesLowerNoteAndRemovesUnmatchedLinesOnAfterFixSimulation() {
        val parsed = PaystubParser.parse(PaystubParser.SAMPLE_PAYSTUB_TEXT)
        val entries = listOf(
            TimeEntry(id = "m1", dateIso = "2026-12-10", straightHours = 35.0, overtimeHours = 6.0)
        )
        val period = PaystubReconciler.resolvePaystubPeriodAndMatches(parsed, entries, defaultWeeklyPayroll)

        // Test 1: Progressive mode with higher stub withholding -> calibrates extraFederalWithholding & extraStateWithholding
        val highTaxStub = parsed.copy(federalTaxAmount = 320.00, stateTaxAmount = 130.00)
        val baseSettings = PaySettings(
            regularHourlyRate = 42.0,
            filingStatus = FilingStatus.SINGLE,
            nyLocalTaxType = NyLocalTaxType.NYC_RESIDENT,
            customTaxes = listOf(CustomTax(id = "old_t", name = "Old Tax", value = 10.0, mode = DeductionMode.FIXED_AMOUNT)),
            customDeductions = listOf(CustomDeduction(id = "old_d", name = "Old Ded", value = 20.0, mode = DeductionMode.FIXED_AMOUNT))
        )

        val calibratedResult = PaystubReconciler.buildReconciledPaySettings(
            parsed = highTaxStub,
            currentPaySettings = baseSettings,
            options = ReconciliationFixOptions(
                taxEngineMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
                calibrateExtraWithholding = true,
                removeUnmatchedAppTaxes = true,
                removeUnmatchedAppDeductions = true
            )
        )
        assertTrue(calibratedResult.paySettings.extraFederalWithholding > 0.0)
        assertTrue(calibratedResult.paySettings.extraStateWithholding > 0.0)
        assertNull(calibratedResult.withholdingNote)
        assertTrue(calibratedResult.paySettings.customTaxes.none { it.id == "old_t" })
        assertTrue(calibratedResult.paySettings.customDeductions.none { it.id == "old_d" })
        assertEquals(1, calibratedResult.paySettings.customDeductions.size)
        assertEquals("HRA Deduction", calibratedResult.paySettings.customDeductions.first().name)

        // Test 2: Stub withholding LOWER than base 2026 progressive brackets -> emits helpful withholdingNote
        val lowTaxStub = parsed.copy(federalTaxAmount = 80.00, stateTaxAmount = 30.00)
        val lowerResult = PaystubReconciler.buildReconciledPaySettings(
            parsed = lowTaxStub,
            currentPaySettings = baseSettings,
            options = ReconciliationFixOptions(
                taxEngineMode = TaxCalculationMode.PROGRESSIVE_NY_FEDERAL,
                calibrateExtraWithholding = true
            )
        )
        assertEquals(0.0, lowerResult.paySettings.extraFederalWithholding, 0.01)
        assertEquals(0.0, lowerResult.paySettings.extraStateWithholding, 0.01)
        assertNotNull(lowerResult.withholdingNote)
        assertTrue(lowerResult.withholdingNote!!.contains("Flat %", ignoreCase = true))

        // Test 3: End-to-end simulateAfterFix in Flat % mode with matched hours & unmatched removal -> 0 discrepancies!
        val flatPreview = PaystubReconciler.simulateAfterFix(
            parsed = parsed,
            period = period,
            currentPaySettings = baseSettings,
            options = ReconciliationFixOptions(
                applyRates = true,
                taxEngineMode = TaxCalculationMode.FLAT_CUSTOM,
                saveAsPercent = true,
                removeUnmatchedAppTaxes = true,
                removeUnmatchedAppDeductions = true
            ),
            adjustedPeriodEntries = entries
        )
        assertTrue(
            "Expected 0 remaining discrepancies, got: ${flatPreview.remainingDiscrepancies}",
            flatPreview.remainingDiscrepancies.isEmpty()
        )
        assertEquals(0.0, flatPreview.grossDeltaVsPaystub!!, 0.01)
        assertEquals(0.0, flatPreview.netDeltaVsPaystub!!, 0.50)
    }
}
