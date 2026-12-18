package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TimeEntry
import java.util.Locale

data class CsvImportResult(
    val entries: List<TimeEntry>,
    val skippedRows: Int
)

/**
 * RFC-4180 compliant CSV serializer & importer compatible with Microsoft Excel and Google Sheets.
 */
object CsvBackupCodec {

    private const val UTF8_BOM = "\uFEFF"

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
        "Local Tax",
        "Est Net Pay",
        "Custom Rate Override",
        "Notes",
        "NY State Tax",
        "FICA & NY Statutory",
        "Union Dues",
        "Other Deductions",
        "Shift Start",
        "Shift End",
        "Location"
    )

    fun exportToCsv(entries: List<TimeEntry>, settings: PaySettings): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(HEADER_COLUMNS.joinToString(","))

        val sorted = entries.sortedWith(
            compareBy<TimeEntry> { it.dateIso }
                .thenBy { it.shiftStartTimeMinutes ?: it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.shiftEndTimeMinutes ?: Int.MAX_VALUE }
        )

        var sumStraightHrs = 0.0
        var sumOtHrs = 0.0
        var sumStraightPay = 0.0
        var sumOtPay = 0.0
        var sumGross = 0.0
        var sumTrad401k = 0.0
        var sumRoth401k = 0.0
        var sumFedTax = 0.0
        var sumStateTax = 0.0
        var sumLocalTax = 0.0
        var sumStatutory = 0.0
        var sumUnion = 0.0
        var sumOther = 0.0
        var sumNet = 0.0

        for (entry in sorted) {
            val dayBreakdown = PayCalculator.calculateEntryBreakdown(entry, settings)
            val daySummary = PayCalculator.calculatePeriodSummary(listOf(entry), settings)
            val hasCustomRate = entry.customRegularRate != null || entry.customOvertimeRate != null
            val statutory = daySummary.socialSecurityAmount + daySummary.medicareAmount +
                daySummary.nyPflAmount + daySummary.nySdiAmount
            val other = daySummary.preTaxCustomDeductionsAmount + daySummary.postTaxCustomDeductionsAmount

            sumStraightHrs += entry.straightHours.coerceAtLeast(0.0)
            sumOtHrs += entry.overtimeHours.coerceAtLeast(0.0)
            sumStraightPay += dayBreakdown.straightPay
            sumOtPay += dayBreakdown.overtimePay
            sumGross += daySummary.grossPay
            sumTrad401k += daySummary.traditional401kAmount
            sumRoth401k += daySummary.roth401kAmount
            sumFedTax += daySummary.federalTaxAmount
            sumStateTax += daySummary.stateTaxAmount
            sumLocalTax += daySummary.localTaxAmount
            sumStatutory += statutory
            sumUnion += daySummary.unionDuesAmount
            sumOther += other
            sumNet += daySummary.netPay

            val row = listOf(
                escapeCsv(entry.dateIso),
                fmt2(entry.straightHours),
                fmt2(entry.overtimeHours),
                fmt2(dayBreakdown.effectiveRegularRate),
                fmt2(dayBreakdown.effectiveOvertimeRate),
                fmt2(dayBreakdown.straightPay),
                fmt2(dayBreakdown.overtimePay),
                fmt2(daySummary.grossPay),
                fmt2(daySummary.traditional401kAmount),
                fmt2(daySummary.roth401kAmount),
                fmt2(daySummary.federalTaxAmount),
                fmt2(daySummary.localTaxAmount),
                fmt2(daySummary.netPay),
                if (hasCustomRate) "YES" else "NO",
                escapeCsv(entry.notes),
                fmt2(daySummary.stateTaxAmount),
                fmt2(statutory),
                fmt2(daySummary.unionDuesAmount),
                fmt2(other),
                formatCsvTime(entry.shiftStartTimeMinutes),
                formatCsvTime(entry.shiftEndTimeMinutes),
                escapeCsv(entry.location)
            )
            sb.appendLine(row.joinToString(","))
        }

        if (sorted.isNotEmpty()) {
            val totalRow = listOf(
                "TOTAL",
                fmt2(sumStraightHrs),
                fmt2(sumOtHrs),
                "",
                "",
                fmt2(sumStraightPay),
                fmt2(sumOtPay),
                fmt2(sumGross),
                fmt2(sumTrad401k),
                fmt2(sumRoth401k),
                fmt2(sumFedTax),
                fmt2(sumLocalTax),
                fmt2(sumNet),
                "",
                escapeCsv("${sorted.size} shifts"),
                fmt2(sumStateTax),
                fmt2(sumStatutory),
                fmt2(sumUnion),
                fmt2(sumOther),
                "",
                "",
                ""
            )
            sb.appendLine(totalRow.joinToString(","))
        }

        return sb.toString()
    }

    fun importFromCsv(rawCsv: String): CsvImportResult {
        val cleaned = rawCsv.removePrefix(UTF8_BOM)
        val rows = parseCsvRecords(cleaned)
        if (rows.isEmpty()) return CsvImportResult(emptyList(), 0)

        val entries = mutableListOf<TimeEntry>()
        var skipped = 0

        for ((index, cols) in rows.withIndex()) {
            if (cols.all { it.isBlank() }) continue
            val first = cols.firstOrNull()?.trim().orEmpty()
            // Skip header or TOTAL footer rows
            if (index == 0 && first.equals("Date", ignoreCase = true)) continue
            if (first.equals("TOTAL", ignoreCase = true)) continue

            val parsedDate = PayCalculator.parseDateOrNull(first)
            if (parsedDate == null || cols.size < 3) {
                skipped++
                continue
            }

            val straightHours = cols.getOrNull(1)?.trim()?.toDoubleOrNull()
            val overtimeHours = cols.getOrNull(2)?.trim()?.toDoubleOrNull()
            if (straightHours == null || overtimeHours == null) {
                skipped++
                continue
            }

            val customOverride = cols.getOrNull(13)?.trim().equals("YES", ignoreCase = true)
            val customReg = if (customOverride) cols.getOrNull(3)?.trim()?.toDoubleOrNull() else null
            val customOt = if (customOverride) cols.getOrNull(4)?.trim()?.toDoubleOrNull() else null
            val notes = cols.getOrNull(14)?.trim().orEmpty()
            val shiftStart = parseCsvTime(cols.getOrNull(19))
            val shiftEnd = parseCsvTime(cols.getOrNull(20))
            val location = cols.getOrNull(21)?.trim().orEmpty()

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

        return CsvImportResult(entries = entries, skippedRows = skipped)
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
