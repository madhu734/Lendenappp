package com.example

import com.example.data.Entry
import com.example.data.Ledger
import com.example.data.serverTimestamp
import org.junit.Assert.assertEquals
import org.junit.Test

class EntryTimestampTest {
    @Test fun dhakaMidnightStartsANewArchiveMonth() {
        val before = Entry("a", 10.5, "food", "", serverTimestamp("2026-03-31 17:59:59.999Z"))
        val after = Entry("b", 7.25, "transport", "", serverTimestamp("2026-03-31 18:00:00.000Z"))
        val edited = after.copy(amount = 8.5)
        val ledger = Ledger(100.0, emptyList(), listOf(before, edited))
        assertEquals("2026-03-31", before.day)
        assertEquals("Apr 1, 2026 · 12:00 AM", edited.timeLabel)
        assertEquals(1050L, ledger.spending("2026-03"))
        assertEquals(850L, ledger.spending("2026-04-01"))
        assertEquals(8100L, ledger.cash)
    }
}
