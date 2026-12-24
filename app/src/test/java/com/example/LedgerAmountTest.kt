package com.example
import com.example.data.parseAmount
import org.junit.Assert.*
import org.junit.Test

class LedgerAmountTest {
    @Test fun amounts() {
        assertEquals(120.05, parseAmount("১২০.০৫")!!, 0.0)
        assertEquals(0.25, parseAmount(".25")!!, 0.0)
        assertEquals(0.0, parseAmount("0", true)!!, 0.0)
        listOf("0", "1.123", "1e6", "NaN", "-5", "", "9000000000000", "Infinity").forEach {
            assertNull(parseAmount(it))
        }
    }
}
