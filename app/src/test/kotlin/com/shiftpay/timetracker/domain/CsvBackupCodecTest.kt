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
}
