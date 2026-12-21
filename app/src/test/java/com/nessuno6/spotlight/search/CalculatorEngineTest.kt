package com.nessuno6.spotlight.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun evaluatesArithmeticAndPrecedence() {
        val result = CalculatorEngine.evaluate("(12 + 8) * 3 - 10 / 2")
        assertNotNull(result)
        assertEquals("55", result?.rawCopyValue)
    }

    @Test
    fun evaluatesFunctionsAndPower() {
        val result = CalculatorEngine.evaluate("sqrt(81) + 2^3")
        assertNotNull(result)
        assertEquals("17", result?.rawCopyValue)
    }

    @Test
    fun convertsUnits() {
        val km = CalculatorEngine.evaluate("100 km to mi")
        assertNotNull(km)
        assertEquals(62.1371, km!!.rawCopyValue.toDouble(), 0.001)

        val temp = CalculatorEngine.evaluate("32 f to c")
        assertNotNull(temp)
        assertEquals("0", temp?.rawCopyValue)
    }

    @Test
    fun ignoresPlainWords() {
        assertNull(CalculatorEngine.evaluate("brightness"))
        assertNull(CalculatorEngine.evaluate("settings"))
    }
}
