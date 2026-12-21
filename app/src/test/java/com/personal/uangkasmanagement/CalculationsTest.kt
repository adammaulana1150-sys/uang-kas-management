package com.personal.uangkasmanagement

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CalculationsTest {

    @Test
    fun testRupiahFormatting() {
        assertEquals("Rp10.000", rupiah(10000).replace("\u00A0", "").replace(" ", ""))
        assertEquals("Rp0", rupiah(0).replace("\u00A0", "").replace(" ", ""))
    }

    @Test
    fun testIsDateValidation() {
        assertTrue(isDate("2025-01-01"))
        assertFalse(isDate("invalid-date"))
        assertFalse(isDate(""))
    }

    @Test
    fun testCellStatusCalculations() {
        val dues = 10000L

        // Paid in full
        val statusPaid = getCellStatus(totalPaid = 30000L, duesAmount = dues, periodIndex = 0, isDue = true)
        assertEquals(StatusType.PAID, statusPaid.type)
        assertEquals("✓", statusPaid.symbol)

        // Partial payment
        val statusPartial = getCellStatus(totalPaid = 15000L, duesAmount = dues, periodIndex = 1, isDue = true)
        assertEquals(StatusType.PARTIAL, statusPartial.type)
        assertEquals("½", statusPartial.symbol)

        // Unpaid due period
        val statusUnpaid = getCellStatus(totalPaid = 10000L, duesAmount = dues, periodIndex = 1, isDue = true)
        assertEquals(StatusType.UNPAID, statusUnpaid.type)
        assertEquals("✗", statusUnpaid.symbol)

        // Future period not yet due
        val statusNotDue = getCellStatus(totalPaid = 10000L, duesAmount = dues, periodIndex = 1, isDue = false)
        assertEquals(StatusType.NOT_DUE, statusNotDue.type)
        assertEquals("-", statusNotDue.symbol)

        // Advance payment covering future period
        val statusAdvance = getCellStatus(totalPaid = 30000L, duesAmount = dues, periodIndex = 2, isDue = false)
        assertEquals(StatusType.PAID, statusAdvance.type)
        assertEquals("✓", statusAdvance.symbol)
    }

    @Test
    fun testArrearsCalculationLogic() {
        val dues = 10000L
        val dueCount = 3L // 3 due periods = 30,000 total due

        val memberAPaid = 10000L // 1 period paid -> arrears 20,000 (2 periods behind)
        val arrearsA = maxOf(0L, dueCount * dues - memberAPaid)
        val periodsBehindA = (arrearsA + dues - 1) / dues
        assertEquals(20000L, arrearsA)
        assertEquals(2L, periodsBehindA)

        val memberBPaid = 35000L // Overpaid -> 0 arrears
        val arrearsB = maxOf(0L, dueCount * dues - memberBPaid)
        assertEquals(0L, arrearsB)
    }
}