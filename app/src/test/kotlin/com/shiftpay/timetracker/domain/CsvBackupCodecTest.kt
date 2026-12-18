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
}
