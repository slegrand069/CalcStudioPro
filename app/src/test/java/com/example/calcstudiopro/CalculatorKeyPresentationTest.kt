package com.example.calcstudiopro

import com.example.calcstudiopro.domain.NumberBase
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorKeyPresentationTest {
    @Test
    fun digitsFollowTheSelectedBaseWithAndWithoutShift() {
        for (base in NumberBase.entries) {
            for (shift in listOf(false, true)) {
                for (digit in '0'..'9') {
                    assertEquals("$base $digit shift=$shift", digit.code < '0'.code + base.radix,
                        calculatorKeyEnabled(digit.toString(), base, shift, false))
                }
            }
        }
    }

    @Test
    fun restrictedKeysFollowTheSelectedAction() {
        for (base in NumberBase.entries) {
            val decimal = base == NumberBase.DEC
            for (shift in listOf(false, true)) {
                for (key in listOf("ln", "1/x", "%")) {
                    assertEquals("$base $key shift=$shift", decimal,
                        calculatorKeyEnabled(key, base, shift, false))
                }
                assertEquals(decimal || !shift, calculatorKeyEnabled("x²", base, shift, false))
                assertEquals(decimal && !shift,
                    calculatorKeyEnabled(".", base, shift, false))
                assertEquals(true, calculatorKeyEnabled(".", base, true, true))
                for (key in listOf("Log", "xʸ", "=", "STO/RCL", "AC")) {
                    assertEquals(true, calculatorKeyEnabled(key, base, shift, false))
                }
            }
        }
    }
}
