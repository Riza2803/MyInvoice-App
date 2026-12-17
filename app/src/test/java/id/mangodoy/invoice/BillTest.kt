package id.mangodoy.invoice

import org.junit.Assert.*
import org.junit.Test

class BillTest {
    private val bill =
        Bill("Warung", "2026-12-17", "", listOf(Item("Tempe", "1,5", "kg", 1001)), discount = 2)

    @Test
    fun fractionalRupiahRoundsPerLine() {
        assertEquals(1500L, bill.total())
    }

    @Test
    fun receiptCannotPrecedeOrder() {
        assertThrows(IllegalArgumentException::class.java) {
            bill.copy(received = "2026-12-16").validate()
        }
    }

    @Test
    fun datesDisplayAsPaddedDayMonthYear() {
        assertEquals("05/03/2026", displayDate("2026-03-05"))
    }

    @Test
    fun discountCannotExceedSubtotal() {
        assertThrows(IllegalArgumentException::class.java) { bill.copy(discount = 2000).total() }
    }
}
