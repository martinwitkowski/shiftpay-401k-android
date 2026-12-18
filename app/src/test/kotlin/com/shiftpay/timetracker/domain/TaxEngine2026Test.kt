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
    }

    @Test
    fun nySdiAndPflCapsEnforcedAccurately() {
        // Weekly NY SDI capped at $0.60/week
        assertEquals(0.60, TaxEngine2026.calculateNySdi(1500.0, 52), 0.001)
        // Bi-weekly NY SDI capped at $1.20/period
        assertEquals(1.20, TaxEngine2026.calculateNySdi(3000.0, 26), 0.001)
        // 2026 NY PFL is 0.432% up to annual cap $411.91 / 52 = $7.92/wk
        assertEquals(1000.0 * 0.00432, TaxEngine2026.calculateNyPfl(1000.0, 52), 0.01)
        assertEquals(411.91 / 52.0, TaxEngine2026.calculateNyPfl(5000.0, 52), 0.01)
    }
}
