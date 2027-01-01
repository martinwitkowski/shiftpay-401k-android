package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.PaySettings
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvBackupCodecTest {

    @Test
    fun exportsExcelReadyCsvAndRoundTripsEntriesIncludingCommasAndOverrides() {
        val settings = PaySettings(
            regularHourlyRate = 30.0,
            overtimeMultiplier = 1.5,
            federalTaxValue = 12.0,
            localTaxValue = 2.0,
            contribution401kType = Contribution401kType.SPLIT,
            traditional401kPercent = 5.0,
            roth401kPercent = 3.0
        )

        val entries = listOf(
            TimeEntry(
                dateIso = "2026-12-18",
                straightHours = 8.0,
                overtimeHours = 2.5,
                notes = "Site B, \"Night\" shift"
            ),
            TimeEntry(
                dateIso = "2026-12-17",
                straightHours = 8.0,
                overtimeHours = 4.0,
                customRegularRate = 32.0,
                customOvertimeRate = 64.0,
                notes = "Holiday double-time"
            )
        )

        val csv = CsvBackupCodec.exportToCsv(entries, settings)

        // Starts with UTF-8 BOM for Microsoft Excel compatibility and includes TOTAL row
        assertTrue(csv.startsWith("\uFEFFDate,Straight Hours,Overtime Hours"))
        assertTrue(csv.contains("\nTOTAL,16.00,6.50"))

        val imported = CsvBackupCodec.importFromCsv(csv)
        assertEquals(0, imported.skippedRows)
        assertEquals(2, imported.entries.size)

        // Exported chronologically: Dec 17 first, Dec 18 second
        val first = imported.entries[0]
        assertEquals("2026-12-17", first.dateIso)
        assertEquals(8.0, first.straightHours, 0.01)
        assertEquals(4.0, first.overtimeHours, 0.01)
        assertEquals(32.0, first.customRegularRate!!, 0.01)
        assertEquals(64.0, first.customOvertimeRate!!, 0.01)
        assertEquals("Holiday double-time", first.notes)

        val second = imported.entries[1]
        assertEquals("2026-12-18", second.dateIso)
        assertEquals(8.0, second.straightHours, 0.01)
        assertEquals(2.5, second.overtimeHours, 0.01)
        assertNull(second.customRegularRate)
        assertNull(second.customOvertimeRate)
        assertEquals("Site B, \"Night\" shift", second.notes)
    }

    @Test
    fun roundTripsMultipleShiftsInOneDayWithTimesAndLocations() {
        val settings = PaySettings(regularHourlyRate = 40.0)
        val entries = listOf(
            TimeEntry(
                dateIso = "2026-12-18",
                straightHours = 0.0,
                overtimeHours = 6.0,
                location = "Hudson Yards, Tower B",
                shiftStartTimeMinutes = 17 * 60,
                shiftEndTimeMinutes = 23 * 60,
                notes = "Evening shutdown work"
            ),
            TimeEntry(
                dateIso = "2026-12-18",
                straightHours = 7.0,
                overtimeHours = 0.0,
                location = "Main Shop",
                shiftStartTimeMinutes = 7 * 60,
                shiftEndTimeMinutes = 14 * 60,
                notes = "Morning shift"
            )
        )

        val csv = CsvBackupCodec.exportToCsv(entries, settings)
        assertTrue(csv.contains(",Shift Start,Shift End,Location"))

        val imported = CsvBackupCodec.importFromCsv(csv)
        assertEquals(0, imported.skippedRows)
        assertEquals(2, imported.entries.size)

        // Sorted chronologically within the day: 7:00 AM shift first, 5:00 PM shift second
        val morning = imported.entries[0]
        assertEquals("2026-12-18", morning.dateIso)
        assertEquals(7 * 60, morning.shiftStartTimeMinutes)
        assertEquals(14 * 60, morning.shiftEndTimeMinutes)
        assertEquals("Main Shop", morning.location)
        assertEquals(7.0, morning.straightHours, 0.01)

        val evening = imported.entries[1]
        assertEquals("2026-12-18", evening.dateIso)
        assertEquals(17 * 60, evening.shiftStartTimeMinutes)
        assertEquals(23 * 60, evening.shiftEndTimeMinutes)
        assertEquals("Hudson Yards, Tower B", evening.location)
        assertEquals(6.0, evening.overtimeHours, 0.01)
    }

    @Test
    fun exportsWeeklyBracketedFredGellerMultiShiftWeekWithAlignedColumnsAndExactPennyTotals() {
        val preset = PaySettings.fredGellerLocal3Preset()
        val payrollSettings = com.shiftpay.timetracker.model.PayrollPeriodSettings(
            cycleType = com.shiftpay.timetracker.model.PayrollCycleType.WEEKLY,
            endDayOfWeek = 3, // Wednesday 2:00 PM cutoff -> Thu 12/17 .. Wed 12/23
            cutoffHour = 14,
            cutoffMinute = 0
        )
        val shifts = listOf(
            TimeEntry(dateIso = "2026-12-17", straightHours = 7.0, overtimeHours = 5.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 1140, location = "Hudson Yards", notes = "Thu"),
            TimeEntry(dateIso = "2026-12-18", straightHours = 7.0, overtimeHours = 5.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 1140, location = "Hudson Yards", notes = "Fri"),
            TimeEntry(dateIso = "2026-12-19", straightHours = 0.0, overtimeHours = 8.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 900, location = "Hudson Yards", notes = "Sat OT"),
            TimeEntry(dateIso = "2026-12-21", straightHours = 7.0, overtimeHours = 4.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 1080, location = "Hudson Yards", notes = "Mon"),
            TimeEntry(dateIso = "2026-12-22", straightHours = 7.0, overtimeHours = 4.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 1080, location = "Hudson Yards", notes = "Tue"),
            TimeEntry(dateIso = "2026-12-23", straightHours = 7.0, overtimeHours = 0.0, shiftStartTimeMinutes = 420, shiftEndTimeMinutes = 840, location = "Hudson Yards", notes = "Wed")
        )

        val csv = CsvBackupCodec.exportToCsv(shifts, preset, payrollSettings)
        val lines = csv.removePrefix("\uFEFF").trim().lines()
        assertEquals(9, lines.size) // 1 header + 6 shifts + 1 TOTAL + 1 SHIFTPAY_SETTINGS

        val expectedHeader = listOf(
            "Date", "Straight Hours", "Overtime Hours", "Regular Rate", "Overtime Rate",
            "Straight Pay", "Overtime Pay", "Gross Pay", "Traditional 401k", "Roth 401k",
            "Federal Tax", "NY State Tax", "Local Tax", "FICA & NY Statutory", "Union Dues",
            "Other Deductions", "Est Net Pay", "Custom Rate Override",
            "Shift Start", "Shift End", "Location", "Notes"
        ).joinToString(",")
        assertEquals(expectedHeader, lines[0])

        // Every shift row balances to the penny: Gross - all withholdings == Est Net Pay
        var sumGross = 0.0
        var sumTrad = 0.0
        var sumRoth = 0.0
        var sumFed = 0.0
        var sumNy = 0.0
        var sumLocal = 0.0
        var sumStat = 0.0
        var sumUnion = 0.0
        var sumOther = 0.0
        var sumNet = 0.0

        for (i in 1..6) {
            val cols = lines[i].split(",")
            assertEquals(22, cols.size)
            val gross = cols[7].toDouble()
            val trad = cols[8].toDouble()
            val roth = cols[9].toDouble()
            val fed = cols[10].toDouble()
            val ny = cols[11].toDouble()
            val local = cols[12].toDouble()
            val stat = cols[13].toDouble()
            val union = cols[14].toDouble()
            val other = cols[15].toDouble()
            val net = cols[16].toDouble()

            assertEquals(
                "Row $i should balance to the penny",
                gross - trad - roth - fed - ny - local - stat - union - other,
                net,
                0.001
            )
            sumGross += gross
            sumTrad += trad
            sumRoth += roth
            sumFed += fed
            sumNy += ny
            sumLocal += local
            sumStat += stat
            sumUnion += union
            sumOther += other
            sumNet += net
        }

        val totalCols = lines[7].split(",")
        assertEquals(22, totalCols.size)
        assertEquals("TOTAL", totalCols[0])
        assertEquals("35.00", totalCols[1])
        assertEquals("26.00", totalCols[2])
        assertEquals("2240.00", totalCols[5])
        assertEquals("2496.00", totalCols[6])
        assertEquals("4736.00", totalCols[7])
        assertEquals("47.36", totalCols[8])
        assertEquals("473.60", totalCols[9])
        assertEquals("948.52", totalCols[10])
        assertEquals("303.32", totalCols[11])
        assertEquals("189.14", totalCols[12])
        assertEquals("371.77", totalCols[13])
        assertEquals("107.78", totalCols[14])
        assertEquals("0.00", totalCols[15])
        assertEquals("2294.51", totalCols[16])
        assertEquals("6 shifts", totalCols[21])

        // Row 8 is the SHIFTPAY_SETTINGS,v1,<json> sync row
        assertTrue(lines[8].startsWith("SHIFTPAY_SETTINGS,v1,"))

        // Sum of shift rows matches TOTAL row to the exact penny
        assertEquals(4736.00, sumGross, 0.001)
        assertEquals(47.36, sumTrad, 0.001)
        assertEquals(473.60, sumRoth, 0.001)
        assertEquals(948.52, sumFed, 0.001)
        assertEquals(303.32, sumNy, 0.001)
        assertEquals(189.14, sumLocal, 0.001)
        assertEquals(371.77, sumStat, 0.001)
        assertEquals(107.78, sumUnion, 0.001)
        assertEquals(0.00, sumOther, 0.001)
        assertEquals(2294.51, sumNet, 0.001)
    }

    @Test
    fun roundTripsShiftPaySettingsMetadataRowAlongsideShiftsAndWhenEmpty() {
        val customPaySettings = PaySettings.fredGellerLocal3Preset().copy(
            regularHourlyRate = 68.50,
            useCustomOvertimeRate = true,
            customOvertimeHourlyRate = 105.0,
            extraFederalWithholding = 25.0,
            fsaTransitPreTax = 65.0,
            customTaxes = listOf(
                com.shiftpay.timetracker.model.CustomTax(
                    id = "tax-nj",
                    name = "NJ State Tax",
                    value = 2.15,
                    mode = com.shiftpay.timetracker.model.DeductionMode.PERCENTAGE,
                    appliesToTaxableWages = true
                )
            ),
            customDeductions = listOf(
                com.shiftpay.timetracker.model.CustomDeduction(
                    id = "ded-hra",
                    name = "HRA Deduction",
                    value = 45.0,
                    mode = com.shiftpay.timetracker.model.DeductionMode.FIXED_AMOUNT,
                    isPreTax = true
                )
            )
        )
        val customPayrollSettings = com.shiftpay.timetracker.model.PayrollPeriodSettings(
            cycleType = com.shiftpay.timetracker.model.PayrollCycleType.BI_WEEKLY,
            endDayOfWeek = 5,
            cutoffHour = 17,
            cutoffMinute = 30,
            biWeeklyAnchorEndDateIso = "2026-12-25"
        )
        val shifts = listOf(
            TimeEntry(dateIso = "2026-12-17", straightHours = 7.0, overtimeHours = 3.0, location = "Hudson Yards", notes = "Panel tie-in")
        )

        val csv = CsvBackupCodec.exportToCsv(shifts, customPaySettings, customPayrollSettings)
        assertTrue(csv.contains("\nSHIFTPAY_SETTINGS,v1,"))
        assertTrue(csv.contains("\"\"paySettings\"\""))
        assertTrue(csv.contains("\"\"payrollPeriodSettings\"\""))

        val imported = CsvBackupCodec.importFromCsv(csv)
        assertEquals(0, imported.skippedRows)
        assertEquals(1, imported.entries.size)
        assertEquals(customPaySettings, imported.importedPaySettings)
        assertEquals(customPayrollSettings, imported.importedPayrollSettings)

        // Empty shifts CSV still exports & imports SHIFTPAY_SETTINGS right after header
        val emptyCsv = CsvBackupCodec.exportToCsv(emptyList(), customPaySettings, customPayrollSettings)
        val emptyLines = emptyCsv.removePrefix("\uFEFF").trim().lines()
        assertEquals(2, emptyLines.size)
        assertTrue(emptyLines[1].startsWith("SHIFTPAY_SETTINGS,v1,"))
        val importedEmpty = CsvBackupCodec.importFromCsv(emptyCsv)
        assertEquals(0, importedEmpty.skippedRows)
        assertTrue(importedEmpty.entries.isEmpty())
        assertEquals(customPaySettings, importedEmpty.importedPaySettings)
        assertEquals(customPayrollSettings, importedEmpty.importedPayrollSettings)
    }

    @Test
    fun handlesMalformedAndOutOfRangeShiftPaySettingsRowSafelyWithoutSkippingRows() {
        val malformedCsv = """
            Date,Straight Hours,Overtime Hours,Regular Rate,Overtime Rate
            2026-12-17,7.00,2.00,64.00,96.00
            TOTAL,7.00,2.00,,
            SHIFTPAY_SETTINGS,v1,"{not valid json"
        """.trimIndent()
        val importedMalformed = CsvBackupCodec.importFromCsv(malformedCsv)
        assertEquals(0, importedMalformed.skippedRows)
        assertEquals(1, importedMalformed.entries.size)
        assertNull(importedMalformed.importedPaySettings)
        assertNull(importedMalformed.importedPayrollSettings)

        val outOfRangeJson = """{"paySettings":{"regularHourlyRate":-50,"traditional401kPercent":150,"roth401kPercent":-10,"payPeriodsPerYear":0,"unknownWebField":true},"payrollPeriodSettings":{"endDayOfWeek":99,"cutoffHour":42,"cutoffMinute":-5}}"""
        val escapedJson = "\"" + outOfRangeJson.replace("\"", "\"\"") + "\""
        val clampedCsv = """
            Date,Straight Hours,Overtime Hours
            2026-12-17,7.00,0.00
            SHIFTPAY_SETTINGS,v1,$escapedJson
        """.trimIndent()
        val importedClamped = CsvBackupCodec.importFromCsv(clampedCsv)
        assertEquals(0, importedClamped.skippedRows)
        val clampedPay = importedClamped.importedPaySettings!!
        val clampedPayroll = importedClamped.importedPayrollSettings!!
        assertEquals(0.0, clampedPay.regularHourlyRate, 0.001)
        assertEquals(100.0, clampedPay.traditional401kPercent, 0.001)
        assertEquals(0.0, clampedPay.roth401kPercent, 0.001)
        assertEquals(1, clampedPay.payPeriodsPerYear)
        assertEquals(7, clampedPayroll.endDayOfWeek)
        assertEquals(23, clampedPayroll.cutoffHour)
        assertEquals(0, clampedPayroll.cutoffMinute)
    }

    @Test
    fun importsLegacy22ColumnAndLegacy19ColumnCsvBackupsCleanly() {
        val legacy22Csv = """
            Date,Straight Hours,Overtime Hours,Regular Rate,Overtime Rate,Straight Pay,Overtime Pay,Gross Pay,Traditional 401k,Roth 401k,Federal Tax,Local Tax,Est Net Pay,Custom Rate Override,Notes,NY State Tax,FICA & NY Statutory,Union Dues,Other Deductions,Shift Start,Shift End,Location
            2026-12-17,7.00,5.00,64.00,96.00,448.00,480.00,928.00,9.28,92.80,120.00,30.00,550.00,YES,"Legacy note, with comma",45.00,70.00,20.88,0.00,07:00,19:00,"Midtown Tower"
            TOTAL,7.00,5.00,,,448.00,480.00,928.00,9.28,92.80,120.00,30.00,550.00,,1 shifts,45.00,70.00,20.88,0.00,,,
        """.trimIndent()

        val imported22 = CsvBackupCodec.importFromCsv(legacy22Csv)
        assertEquals(0, imported22.skippedRows)
        assertEquals(1, imported22.entries.size)
        assertNull(imported22.importedPaySettings)
        assertNull(imported22.importedPayrollSettings)
        val e22 = imported22.entries.first()
        assertEquals("2026-12-17", e22.dateIso)
        assertEquals(7.0, e22.straightHours, 0.01)
        assertEquals(5.0, e22.overtimeHours, 0.01)
        assertEquals(64.0, e22.customRegularRate!!, 0.01)
        assertEquals(96.0, e22.customOvertimeRate!!, 0.01)
        assertEquals("Legacy note, with comma", e22.notes)
        assertEquals(7 * 60, e22.shiftStartTimeMinutes)
        assertEquals(19 * 60, e22.shiftEndTimeMinutes)
        assertEquals("Midtown Tower", e22.location)

        val legacy19Csv = """
            Date,Straight Hours,Overtime Hours,Regular Rate,Overtime Rate,Straight Pay,Overtime Pay,Gross Pay,Traditional 401k,Roth 401k,Federal Tax,Local Tax,Est Net Pay,Custom Rate Override,Notes,NY State Tax,FICA & NY Statutory,Union Dues,Other Deductions
            2026-12-18,7.00,2.00,64.00,96.00,448.00,192.00,640.00,6.40,64.00,90.00,22.00,400.00,NO,Older 19-col row,30.00,50.00,14.40,0.00
        """.trimIndent()

        val imported19 = CsvBackupCodec.importFromCsv(legacy19Csv)
        assertEquals(0, imported19.skippedRows)
        assertEquals(1, imported19.entries.size)
        assertNull(imported19.importedPaySettings)
        assertNull(imported19.importedPayrollSettings)
        val e19 = imported19.entries.first()
        assertEquals("2026-12-18", e19.dateIso)
        assertEquals(7.0, e19.straightHours, 0.01)
        assertEquals(2.0, e19.overtimeHours, 0.01)
        assertNull(e19.customRegularRate)
        assertNull(e19.customOvertimeRate)
        assertEquals("Older 19-col row", e19.notes)
        assertNull(e19.shiftStartTimeMinutes)
        assertNull(e19.shiftEndTimeMinutes)
        assertEquals("", e19.location)
    }
}
