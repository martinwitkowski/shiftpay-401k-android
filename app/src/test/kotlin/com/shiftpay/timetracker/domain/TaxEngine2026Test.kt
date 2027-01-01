package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.FilingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaxEngine2026Test {

    @Test
    fun marriedJointWithholdsLessThanSingleAtSameWeeklyIncome() {
        val singleFed = TaxEngine2026.calculateFederalWithholding(2000.0, 52, FilingStatus.SINGLE)
        val marriedFed = TaxEngine2026.calculateFederalWithholding(2000.0, 52, FilingStatus.MARRIED_JOINT)
        assertTrue(marriedFed.taxAmount < singleFed.taxAmount)

        val singleNy = TaxEngine2026.calculateNyStateWithholding(2000.0, 52, FilingStatus.SINGLE)
        val marriedNy = TaxEngine2026.calculateNyStateWithholding(2000.0, 52, FilingStatus.MARRIED_JOINT)
        assertTrue(marriedNy.taxAmount < singleNy.taxAmount)

        val singleNyc = TaxEngine2026.calculateNycLocalWithholding(2000.0, 52, FilingStatus.SINGLE)
        val marriedNyc = TaxEngine2026.calculateNycLocalWithholding(2000.0, 52, FilingStatus.MARRIED_JOINT)
        assertTrue(marriedNyc.taxAmount < singleNyc.taxAmount)
    }

    @Test
    fun matchesOfficial2026FredGellerElectricalPaystubToThePenny() {
        // Gross = $4,736.00 (35h reg @ $64 + 26h OT @ $96)
        // Trad 401(k) 1% = $47.36 -> Income taxable wages = $4,688.64, FICA wages = $4,736.00
        val weeklyTaxable = 4_688.64
        val weeklyGross = 4_736.00

        val fed = TaxEngine2026.calculateFederalWithholding(weeklyTaxable, 52, FilingStatus.SINGLE)
        val ny = TaxEngine2026.calculateNyStateWithholding(weeklyTaxable, 52, FilingStatus.SINGLE)
        val nyc = TaxEngine2026.calculateNycLocalWithholding(weeklyTaxable, 52, FilingStatus.SINGLE)
        val ss = TaxEngine2026.calculateSocialSecurity(weeklyGross, 52)
        val med = TaxEngine2026.calculateMedicare(weeklyGross, 52)
        val pfl = TaxEngine2026.calculateNyPfl(weeklyGross, 52, pflRatePercent = 0.20)

        assertEquals(948.52, fed.taxAmount, 0.01)
        assertEquals(303.32, ny.taxAmount, 0.01)
        assertEquals(189.14, nyc.taxAmount, 0.01)
        assertEquals(293.63, ss, 0.01)
        // Medicare must be flat 1.45% ($68.67) with NO erroneous annualized 0.9% surcharge
        assertEquals(68.67, med, 0.01)
        assertEquals(9.47, pfl, 0.01)
        assertEquals(371.77, (Math.round(ss * 100) + Math.round(med * 100) + Math.round(pfl * 100)) / 100.0, 0.001)
    }

    @Test
    fun nySdiAndPflRatesAndCapsEnforcedAccurately() {
        // Weekly NY SDI capped at $0.60/week
        assertEquals(0.60, TaxEngine2026.calculateNySdi(1500.0, 52), 0.001)
        // Bi-weekly NY SDI capped at $1.20/period
        assertEquals(1.20, TaxEngine2026.calculateNySdi(3000.0, 26), 0.001)
        // Default NY PFL rate is 0.20% of gross
        assertEquals(2.00, TaxEngine2026.calculateNyPfl(1000.0, 52), 0.001)
        assertEquals(9.472, TaxEngine2026.calculateNyPfl(4736.0, 52, 0.20), 0.001)
        // Custom statutory 0.432% rate
        assertEquals(4.32, TaxEngine2026.calculateNyPfl(1000.0, 52, 0.432), 0.001)
        // Annual cap of $411.91 enforced on a single massive lump check
        assertEquals(411.91, TaxEngine2026.calculateNyPfl(500_000.0, 52, 0.432), 0.001)
    }
}
