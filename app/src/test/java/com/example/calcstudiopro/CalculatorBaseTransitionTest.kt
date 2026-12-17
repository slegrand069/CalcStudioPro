package com.example.calcstudiopro

import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.NumberBase
import org.junit.Assert.*
import org.junit.Test

class CalculatorBaseTransitionTest {
    private val bases = listOf(NumberBase.DEC, NumberBase.BIN, NumberBase.OCT, NumberBase.HEX)
    private fun decimal(expression: String) = CalculatorValue.Decimal(CalculatorEngine().evaluate(expression))

    @Test
    fun factorialsSurviveRepeatedCycles() {
        val small = decimal("11!")
        val large = decimal("30!")
        repeat(5) {
            assertEquals(BaseRepresentation.Exact("39916800"), representInBase(small, NumberBase.DEC))
            for (base in bases.drop(1)) {
                assertEquals(BaseRepresentation.Exact(formatProgrammerResultForDisplay(39916800L, base)), representInBase(small, base))
                assertEquals(BaseRepresentation.Capacity, representInBase(large, base))
                assertNull(continuationExpression(large, base))
            }
            assertEquals(BaseRepresentation.Exact(formatResult(large.value)), representInBase(large, NumberBase.DEC))
            assertEquals(2.6525285981219103E32, large.value, 1E18)
        }
    }

    @Test
    fun fractionsAreOnlyPartiallyRepresented() {
        for ((expression, integer) in listOf("16÷7" to 2L, "−16÷7" to -2L, "1÷3" to 0L)) {
            val value = decimal(expression)
            val original = value.value
            repeat(4) {
                for (base in bases.drop(1)) {
                    assertEquals(BaseRepresentation.Partial(formatProgrammerResultForDisplay(integer, base)), representInBase(value, base))
                    assertNull(continuationExpression(value, base))
                }
                assertEquals(original.toString().toDouble(), value.value, 0.0)
                assertEquals(BaseRepresentation.Exact(formatResult(original)), representInBase(value, NumberBase.DEC))
                assertEquals(original, CalculatorEngine().evaluate(continuationExpression(value, NumberBase.DEC)!!), 0.0)
            }
        }
    }

    @Test
    fun limitsAndSignedValues() {
        for (number in listOf(0L, 1L, -1L, 2L, -2L, Long.MIN_VALUE, Long.MAX_VALUE)) {
            val value = CalculatorValue.Integer(number)
            assertEquals(BaseRepresentation.Exact(number.toString()), representInBase(value, NumberBase.DEC))
            for (base in bases.drop(1)) {
                assertEquals(BaseRepresentation.Exact(formatProgrammerResultForDisplay(number, base)), representInBase(value, base))
            }
        }
        assertEquals(BaseRepresentation.Capacity, representInBase(CalculatorValue.Decimal(Long.MAX_VALUE.toDouble()), NumberBase.HEX))
        assertNull(continuationExpression(CalculatorValue.Integer(Long.MAX_VALUE), NumberBase.DEC))
    }

    @Test
    fun expressionAndValueRemainSeparate() {
        val calculation = RetainedCalculation(decimal("16÷7"), "16÷7", NumberBase.DEC)
        assertEquals("", calculation.expressionIn(NumberBase.BIN, AngleUnit.DEGREES))
        assertEquals("16÷7", calculation.expressionIn(NumberBase.DEC, AngleUnit.DEGREES))
        val large = RetainedCalculation(decimal("30!"), "30!", NumberBase.DEC)
        assertEquals("", large.expressionIn(NumberBase.HEX, AngleUnit.DEGREES))
        assertEquals("30!", large.expressionIn(NumberBase.DEC, AngleUnit.DEGREES))
    }

    @Test
    fun genuineCalculationErrorsRemainErrors() {
        assertThrows(IllegalArgumentException::class.java) { CalculatorEngine().evaluate("1÷0") }
        assertThrows(IllegalArgumentException::class.java) { CalculatorEngine().evaluate("1÷") }
    }

    @Test
    fun shiftPermutesExistingLabelSizes() {
        for (label in listOf("STO", "ln", "Log", "π", "Sin", "Cos", "Tan", "x²", "xʸ", "=")) {
            val normal = calculatorLabelSizes(label, false)
            val shifted = calculatorLabelSizes(label, true)
            assertEquals(normal.primary, shifted.secondary)
            assertEquals(normal.secondary, shifted.primary)
            assertTrue(normal.primary > normal.secondary)
        }
    }
}
