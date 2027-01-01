package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.DeductionMode
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TimeEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToLong

@Serializable
data class CsvSyncedSettingsPayload(
    val paySettings: PaySettings = PaySettings(),
    val payrollPeriodSettings: PayrollPeriodSettings = PayrollPeriodSettings()
)

data class CsvImportResult(
    val entries: List<TimeEntry>,
    val skippedRows: Int,
    val importedPaySettings: PaySettings? = null,
    val importedPayrollSettings: PayrollPeriodSettings? = null
)

/**
 * RFC-4180 compliant CSV serializer & importer compatible with Microsoft Excel and Google Sheets.
 *
 * Groups shifts into their real payroll periods (using [PayrollPeriodSettings]) so progressive
 * Federal/NY/NYC brackets and statutory deductions reflect actual weekly/bi-weekly paychecks,
 * then allocates each period's exact withholdings proportionally across shifts in that period
 * with cent-level reconciliation so every row and the TOTAL footer balance to the penny.
 *
 * Also appends a single `SHIFTPAY_SETTINGS,v1,<json>` metadata row so Android and Web share
 * identical hourly rates, tax rules, deductions, and payroll period settings over Google Drive CSV.
 */
object CsvBackupCodec {

    private const val UTF8_BOM = "\uFEFF"
    const val SETTINGS_ROW_MARKER = "SHIFTPAY_SETTINGS"
    const val SETTINGS_SCHEMA_VERSION = "v1"

    private val SETTINGS_JSON = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    val HEADER_COLUMNS = listOf(
        "Date",
        "Straight Hours",
        "Overtime Hours",
        "Regular Rate",
        "Overtime Rate",
        "Straight Pay",
        "Overtime Pay",
        "Gross Pay",
        "Traditional 401k",
        "Roth 401k",
        "Federal Tax",
        "NY State Tax",
        "Local Tax",
        "FICA & NY Statutory",
        "Union Dues",
        "Other Deductions",
        "Est Net Pay",
        "Custom Rate Override",
        "Shift Start",
        "Shift End",
        "Location",
        "Notes"
    )

    private data class AllocatedRowCents(
        val breakdown: EntryPayBreakdown,
        val straightPayCents: Long,
        val overtimePayCents: Long,
        val grossPayCents: Long,
        val trad401kCents: Long,
        val roth401kCents: Long,
        val federalTaxCents: Long,
        val stateTaxCents: Long,
        val localTaxCents: Long,
        val statutoryCents: Long,
        val unionDuesCents: Long,
        val otherDeductionsCents: Long,
        val estNetPayCents: Long
    )

    fun exportToCsv(
        entries: List<TimeEntry>,
        settings: PaySettings,
        payrollSettings: PayrollPeriodSettings = PayrollPeriodSettings()
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(HEADER_COLUMNS.joinToString(","))

        val sorted = entries.sortedWith(
            compareBy<TimeEntry> { it.dateIso }
                .thenBy { it.shiftStartTimeMinutes ?: it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
        )

        if (sorted.isEmpty()) {
            sb.appendLine(buildSettingsRow(settings, payrollSettings))
            return sb.toString()
        }

        // Group shifts into real payroll periods so progressive brackets & statutory taxes match paychecks
        val periodGroups = sorted.indices.groupBy { idx ->
            val entry = sorted[idx]
            val dt = PayrollPeriodCalculator.effectiveEntryDateTime(entry, payrollSettings)
                ?: LocalDateTime.now()
            val window = PayrollPeriodCalculator.resolveWindow(payrollSettings, periodOffset = 0, now = dt)
            window.endDateTime.toLocalDate().toString()
        }

        val allocatedByIndex = arrayOfNulls<AllocatedRowCents>(sorted.size)

        for (groupIndices in periodGroups.values) {
            val groupEntries = groupIndices.map { sorted[it] }
            val breakdowns = groupEntries.map { PayCalculator.calculateEntryBreakdown(it, settings) }
            val straightCentsList = breakdowns.map { toCents(it.straightPay) }
            val otCentsList = breakdowns.map { toCents(it.overtimePay) }
            val grossCentsList = groupEntries.indices.map { i -> straightCentsList[i] + otCentsList[i] }

            val periodSummary = PayCalculator.calculatePeriodSummary(groupEntries, settings)
            val weights = grossCentsList.map { it.toDouble() }

            val periodTrad401kCents = toCents(periodSummary.traditional401kAmount)
            val periodRoth401kCents = toCents(periodSummary.roth401kAmount)
            val periodFedTaxCents = toCents(periodSummary.federalTaxAmount)
            val periodStateTaxCents = toCents(periodSummary.stateTaxAmount)
            val periodLocalTaxCents = toCents(periodSummary.localTaxAmount)
            // Sum each statutory component rounded to cents (matches real paycheck line-item rounding)
            val periodStatutoryCents = toCents(periodSummary.socialSecurityAmount) +
                toCents(periodSummary.medicareAmount) +
                toCents(periodSummary.nyPflAmount) +
                toCents(periodSummary.nySdiAmount)
            val periodUnionCents = toCents(periodSummary.unionDuesAmount)
            val periodOtherCents = toCents(
                periodSummary.preTaxCustomDeductionsAmount +
                    periodSummary.postTaxCustomDeductionsAmount +
                    periodSummary.customTaxesAmount
            )

            val tradAlloc = allocateCents(periodTrad401kCents, weights)
            val rothAlloc = allocateCents(periodRoth401kCents, weights)
            val fedAlloc = allocateCents(periodFedTaxCents, weights)
            val stateAlloc = allocateCents(periodStateTaxCents, weights)
            val localAlloc = allocateCents(periodLocalTaxCents, weights)
            val statAlloc = allocateCents(periodStatutoryCents, weights)
            val unionAlloc = allocateCents(periodUnionCents, weights)
            val otherAlloc = allocateCents(periodOtherCents, weights)

            for (localIdx in groupIndices.indices) {
                val sortedIdx = groupIndices[localIdx]
                val grossCents = grossCentsList[localIdx]
                val totalRowWithholdings = tradAlloc[localIdx] +
                    rothAlloc[localIdx] +
                    fedAlloc[localIdx] +
                    stateAlloc[localIdx] +
                    localAlloc[localIdx] +
                    statAlloc[localIdx] +
                    unionAlloc[localIdx] +
                    otherAlloc[localIdx]
                val netCents = (grossCents - totalRowWithholdings).coerceAtLeast(0L)

                allocatedByIndex[sortedIdx] = AllocatedRowCents(
                    breakdown = breakdowns[localIdx],
                    straightPayCents = straightCentsList[localIdx],
                    overtimePayCents = otCentsList[localIdx],
                    grossPayCents = grossCents,
                    trad401kCents = tradAlloc[localIdx],
                    roth401kCents = rothAlloc[localIdx],
                    federalTaxCents = fedAlloc[localIdx],
                    stateTaxCents = stateAlloc[localIdx],
                    localTaxCents = localAlloc[localIdx],
                    statutoryCents = statAlloc[localIdx],
                    unionDuesCents = unionAlloc[localIdx],
                    otherDeductionsCents = otherAlloc[localIdx],
                    estNetPayCents = netCents
                )
            }
        }

        var sumStraightHrs = 0.0
        var sumOtHrs = 0.0
        var sumStraightPayCents = 0L
        var sumOtPayCents = 0L
        var sumGrossCents = 0L
        var sumTrad401kCents = 0L
        var sumRoth401kCents = 0L
        var sumFedTaxCents = 0L
        var sumStateTaxCents = 0L
        var sumLocalTaxCents = 0L
        var sumStatutoryCents = 0L
        var sumUnionCents = 0L
        var sumOtherCents = 0L
        var sumNetCents = 0L

        for (idx in sorted.indices) {
            val entry = sorted[idx]
            val alloc = allocatedByIndex[idx] ?: continue
            val hasCustomRate = entry.customRegularRate != null || entry.customOvertimeRate != null

            sumStraightHrs += entry.straightHours.coerceAtLeast(0.0)
            sumOtHrs += entry.overtimeHours.coerceAtLeast(0.0)
            sumStraightPayCents += alloc.straightPayCents
            sumOtPayCents += alloc.overtimePayCents
            sumGrossCents += alloc.grossPayCents
            sumTrad401kCents += alloc.trad401kCents
            sumRoth401kCents += alloc.roth401kCents
            sumFedTaxCents += alloc.federalTaxCents
            sumStateTaxCents += alloc.stateTaxCents
            sumLocalTaxCents += alloc.localTaxCents
            sumStatutoryCents += alloc.statutoryCents
            sumUnionCents += alloc.unionDuesCents
            sumOtherCents += alloc.otherDeductionsCents
            sumNetCents += alloc.estNetPayCents

            val row = listOf(
                escapeCsv(entry.dateIso),
                fmt2(entry.straightHours),
                fmt2(entry.overtimeHours),
                fmt2(alloc.breakdown.effectiveRegularRate),
                fmt2(alloc.breakdown.effectiveOvertimeRate),
                fmtCents(alloc.straightPayCents),
                fmtCents(alloc.overtimePayCents),
                fmtCents(alloc.grossPayCents),
                fmtCents(alloc.trad401kCents),
                fmtCents(alloc.roth401kCents),
                fmtCents(alloc.federalTaxCents),
                fmtCents(alloc.stateTaxCents),
                fmtCents(alloc.localTaxCents),
                fmtCents(alloc.statutoryCents),
                fmtCents(alloc.unionDuesCents),
                fmtCents(alloc.otherDeductionsCents),
                fmtCents(alloc.estNetPayCents),
                if (hasCustomRate) "YES" else "NO",
                formatCsvTime(entry.shiftStartTimeMinutes),
                formatCsvTime(entry.shiftEndTimeMinutes),
                escapeCsv(entry.location),
                escapeCsv(entry.notes)
            )
            sb.appendLine(row.joinToString(","))
        }

        val totalRow = listOf(
            "TOTAL",
            fmt2(sumStraightHrs),
            fmt2(sumOtHrs),
            "",
            "",
            fmtCents(sumStraightPayCents),
            fmtCents(sumOtPayCents),
            fmtCents(sumGrossCents),
            fmtCents(sumTrad401kCents),
            fmtCents(sumRoth401kCents),
            fmtCents(sumFedTaxCents),
            fmtCents(sumStateTaxCents),
            fmtCents(sumLocalTaxCents),
            fmtCents(sumStatutoryCents),
            fmtCents(sumUnionCents),
            fmtCents(sumOtherCents),
            fmtCents(sumNetCents),
            "",
            "",
            "",
            "",
            escapeCsv("${sorted.size} shifts")
        )
        sb.appendLine(totalRow.joinToString(","))
        sb.appendLine(buildSettingsRow(settings, payrollSettings))

        return sb.toString()
    }

    /**
     * Header-aware CSV importer supporting:
     * - New aligned 22-column layout (v1.11+) + `SHIFTPAY_SETTINGS,v1,<json>` metadata row (v1.12+)
     * - Legacy 22-column layout (v1.9–v1.10 where Custom Rate Override=13, Notes=14, Shift Start=19, Shift End=20, Location=21)
     * - Legacy 15/19-column layouts (without Shift Start/End/Location)
     * - Headerless CSV rows
     */
    fun importFromCsv(rawCsv: String): CsvImportResult {
        val cleaned = rawCsv.removePrefix(UTF8_BOM)
        val rows = parseCsvRecords(cleaned)
        if (rows.isEmpty()) return CsvImportResult(emptyList(), 0)

        var headerMap: Map<String, Int>? = null
        val entries = mutableListOf<TimeEntry>()
        var skipped = 0
        var importedPaySettings: PaySettings? = null
        var importedPayrollSettings: PayrollPeriodSettings? = null

        for (cols in rows) {
            if (cols.all { it.isBlank() }) continue
            val first = cols.firstOrNull()?.trim().orEmpty()

            // Detect and map header row (first non-blank row starting with "Date")
            if (headerMap == null && entries.isEmpty() && first.equals("Date", ignoreCase = true)) {
                headerMap = cols.mapIndexed { idx, name ->
                    name.trim().lowercase(Locale.US) to idx
                }.toMap()
                continue
            }
            if (first.equals("TOTAL", ignoreCase = true)) continue

            // Detect 2-way synced settings metadata row (never counted in skippedRows)
            if (first.equals(SETTINGS_ROW_MARKER, ignoreCase = true)) {
                val rawJson = cols.getOrNull(2)?.trim().orEmpty()
                if (rawJson.isNotEmpty()) {
                    runCatching {
                        SETTINGS_JSON.decodeFromString(CsvSyncedSettingsPayload.serializer(), rawJson)
                    }.onSuccess { decoded ->
                        importedPaySettings = sanitizePaySettings(decoded.paySettings)
                        importedPayrollSettings = sanitizePayrollSettings(decoded.payrollPeriodSettings)
                    }
                }
                continue
            }

            val map = headerMap
            val dateIdx = map?.get("date") ?: 0
            val straightIdx = map?.get("straight hours") ?: 1
            val otIdx = map?.get("overtime hours") ?: 2
            val regRateIdx = map?.get("regular rate") ?: 3
            val otRateIdx = map?.get("overtime rate") ?: 4

            val dateStr = cols.getOrNull(dateIdx)?.trim().orEmpty()
            val parsedDate = PayCalculator.parseDateOrNull(dateStr)
            if (parsedDate == null || cols.size < 3) {
                skipped++
                continue
            }

            val straightHours = cols.getOrNull(straightIdx)?.trim()?.toDoubleOrNull()
            val overtimeHours = cols.getOrNull(otIdx)?.trim()?.toDoubleOrNull()
            if (straightHours == null || overtimeHours == null) {
                skipped++
                continue
            }

            val customOverrideIdx: Int?
            val notesIdx: Int?
            val shiftStartIdx: Int?
            val shiftEndIdx: Int?
            val locationIdx: Int?

            if (map != null) {
                customOverrideIdx = map["custom rate override"]
                notesIdx = map["notes"]
                shiftStartIdx = map["shift start"]
                shiftEndIdx = map["shift end"]
                locationIdx = map["location"]
            } else {
                // Headerless fallback: detect new layout (col 17 = YES/NO) vs legacy layout (col 13 = YES/NO)
                val col17 = cols.getOrNull(17)?.trim()
                val isNewLayout = col17.equals("YES", ignoreCase = true) || col17.equals("NO", ignoreCase = true)
                if (isNewLayout) {
                    customOverrideIdx = 17
                    shiftStartIdx = 18
                    shiftEndIdx = 19
                    locationIdx = 20
                    notesIdx = 21
                } else {
                    customOverrideIdx = 13
                    notesIdx = 14
                    shiftStartIdx = 19
                    shiftEndIdx = 20
                    locationIdx = 21
                }
            }

            val customOverride = customOverrideIdx?.let { cols.getOrNull(it)?.trim().equals("YES", ignoreCase = true) } == true
            val customReg = if (customOverride) cols.getOrNull(regRateIdx)?.trim()?.toDoubleOrNull() else null
            val customOt = if (customOverride) cols.getOrNull(otRateIdx)?.trim()?.toDoubleOrNull() else null
            val notes = notesIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()
            val shiftStart = shiftStartIdx?.let { parseCsvTime(cols.getOrNull(it)) }
            val shiftEnd = shiftEndIdx?.let { parseCsvTime(cols.getOrNull(it)) }
            val location = locationIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty()

            entries.add(
                TimeEntry(
                    dateIso = parsedDate.toString(),
                    straightHours = straightHours.coerceAtLeast(0.0),
                    overtimeHours = overtimeHours.coerceAtLeast(0.0),
                    customRegularRate = customReg,
                    customOvertimeRate = customOt,
                    notes = notes,
                    location = location,
                    shiftStartTimeMinutes = shiftStart,
                    shiftEndTimeMinutes = shiftEnd
                )
            )
        }

        return CsvImportResult(
            entries = entries,
            skippedRows = skipped,
            importedPaySettings = importedPaySettings,
            importedPayrollSettings = importedPayrollSettings
        )
    }

    private fun buildSettingsRow(
        settings: PaySettings,
        payrollSettings: PayrollPeriodSettings
    ): String {
        val payload = CsvSyncedSettingsPayload(
            paySettings = settings,
            payrollPeriodSettings = payrollSettings
        )
        val jsonPayload = SETTINGS_JSON.encodeToString(CsvSyncedSettingsPayload.serializer(), payload)
        return listOf(SETTINGS_ROW_MARKER, SETTINGS_SCHEMA_VERSION, escapeCsv(jsonPayload)).joinToString(",")
    }

    private fun sanitizePaySettings(raw: PaySettings): PaySettings {
        return raw.copy(
            regularHourlyRate = raw.regularHourlyRate.finiteOr(64.0).coerceIn(0.0, 10_000.0),
            overtimeMultiplier = raw.overtimeMultiplier.finiteOr(1.5).coerceIn(0.0, 10.0),
            customOvertimeHourlyRate = raw.customOvertimeHourlyRate.finiteOr(96.0).coerceIn(0.0, 20_000.0),
            nyPflRatePercent = raw.nyPflRatePercent.finiteOr(0.20).coerceIn(0.0, 10.0),
            extraFederalWithholding = raw.extraFederalWithholding.finiteOr(0.0).coerceIn(0.0, 50_000.0),
            extraStateWithholding = raw.extraStateWithholding.finiteOr(0.0).coerceIn(0.0, 50_000.0),
            federalTaxValue = clampDeductionValue(raw.federalTaxValue, raw.federalTaxMode, 12.0),
            stateTaxValue = clampDeductionValue(raw.stateTaxValue, raw.stateTaxMode, 5.4),
            localTaxValue = clampDeductionValue(raw.localTaxValue, raw.localTaxMode, 2.5),
            unionDuesValue = clampDeductionValue(raw.unionDuesValue, raw.unionDuesMode, 2.25),
            unionCopePerHour = raw.unionCopePerHour.finiteOr(0.02).coerceIn(0.0, 500.0),
            fsaTransitPreTax = raw.fsaTransitPreTax.finiteOr(0.0).coerceIn(0.0, 10_000.0),
            traditional401kPercent = raw.traditional401kPercent.finiteOr(1.0).coerceIn(0.0, 100.0),
            roth401kPercent = raw.roth401kPercent.finiteOr(10.0).coerceIn(0.0, 100.0),
            payPeriodsPerYear = raw.payPeriodsPerYear.coerceIn(1, 366),
            customTaxes = raw.customTaxes
                .filter { it.name.isNotBlank() }
                .map { tax ->
                    tax.copy(
                        name = tax.name.trim(),
                        value = clampDeductionValue(tax.value, tax.mode, 0.0)
                    )
                },
            customDeductions = raw.customDeductions
                .filter { it.name.isNotBlank() }
                .map { ded ->
                    ded.copy(
                        name = ded.name.trim(),
                        value = clampDeductionValue(ded.value, ded.mode, 0.0)
                    )
                }
        )
    }

    private fun sanitizePayrollSettings(raw: PayrollPeriodSettings): PayrollPeriodSettings {
        return raw.copy(
            endDayOfWeek = raw.endDayOfWeek.coerceIn(1, 7),
            cutoffHour = raw.cutoffHour.coerceIn(0, 23),
            cutoffMinute = raw.cutoffMinute.coerceIn(0, 59),
            biWeeklyAnchorEndDateIso = raw.biWeeklyAnchorEndDateIso?.takeIf { PayCalculator.parseDateOrNull(it) != null },
            customStartDateIso = raw.customStartDateIso?.takeIf { PayCalculator.parseDateOrNull(it) != null },
            customEndDateIso = raw.customEndDateIso?.takeIf { PayCalculator.parseDateOrNull(it) != null }
        )
    }

    private fun clampDeductionValue(value: Double, mode: DeductionMode, fallback: Double): Double {
        val clean = value.finiteOr(fallback)
        return when (mode) {
            DeductionMode.PERCENTAGE -> clean.coerceIn(0.0, 100.0)
            DeductionMode.FIXED_AMOUNT -> clean.coerceIn(0.0, 100_000.0)
            DeductionMode.PER_HOUR -> clean.coerceIn(0.0, 5_000.0)
        }
    }

    private fun Double.finiteOr(default: Double): Double = if (this.isFinite()) this else default

    /**
     * Proportionally allocates [totalCents] across items weighted by [weights] so that
     * the sum of allocated cents equals [totalCents] exactly, placing any 1-cent rounding
     * remainder on the last positive-weight item.
     */
    private fun allocateCents(totalCents: Long, weights: List<Double>): LongArray {
        val result = LongArray(weights.size)
        if (weights.isEmpty() || totalCents == 0L) return result

        val totalWeight = weights.sumOf { it.coerceAtLeast(0.0) }
        val lastPositiveIdx = weights.indexOfLast { it > 0.0 }
        if (totalWeight <= 0.0 || lastPositiveIdx < 0) {
            result[weights.lastIndex] = totalCents
            return result
        }

        var allocatedSoFar = 0L
        for (i in weights.indices) {
            if (i == lastPositiveIdx) continue
            val w = weights[i].coerceAtLeast(0.0)
            if (w <= 0.0) {
                result[i] = 0L
            } else {
                val share = ((totalCents.toDouble() * w) / totalWeight).roundToLong()
                result[i] = share
                allocatedSoFar += share
            }
        }
        result[lastPositiveIdx] = totalCents - allocatedSoFar
        return result
    }

    private fun toCents(amount: Double): Long = (amount * 100.0).roundToLong()

    private fun fmtCents(cents: Long): String {
        val neg = cents < 0L
        val absCents = if (neg) -cents else cents
        val dollars = absCents / 100L
        val rem = absCents % 100L
        return if (neg) {
            "-%d.%02d".format(Locale.US, dollars, rem)
        } else {
            "%d.%02d".format(Locale.US, dollars, rem)
        }
    }

    private fun fmt2(value: Double): String = "%.2f".format(Locale.US, value)

    private fun formatCsvTime(minutes: Int?): String {
        if (minutes == null) return ""
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(Locale.US, clamped / 60, clamped % 60)
    }

    private fun parseCsvTime(raw: String?): Int? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val parts = text.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun escapeCsv(field: String): String {
        val needsQuoting = field.contains(',') || field.contains('"') || field.contains('\n') || field.contains('\r')
        if (!needsQuoting) return field
        return "\"" + field.replace("\"", "\"\"") + "\""
    }

    private fun parseCsvRecords(text: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        currentField.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        records.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        records.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> currentField.append(ch)
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            records.add(currentRow.toList())
        }

        return records
    }
}
