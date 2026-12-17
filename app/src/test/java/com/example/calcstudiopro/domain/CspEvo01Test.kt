package com.example.calcstudiopro.domain

import com.example.calcstudiopro.continuationExpression
import com.example.calcstudiopro.CalculatorValue
import org.junit.Assert.*
import org.junit.Test

class CspEvo01Test {
    private val engine = CalculatorEngine()

    @Test fun referenceDivisionsAndInvariant() {
        val cases = listOf(
            listOf(17L, 5L, 3L, 2L), listOf(-17L, 5L, -4L, 3L),
            listOf(17L, -5L, -3L, 2L), listOf(-17L, -5L, 4L, 3L),
            listOf(15L, 5L, 3L, 0L), listOf(3L, 5L, 0L, 3L),
            listOf(0L, 5L, 0L, 0L)
        )
        for ((a, b, q, r) in cases) {
            val result = EuclideanDivision.divide(a, b)
            assertEquals(EuclideanResult(q, r), result)
            assertEquals(a.toBigInteger(), b.toBigInteger() * q.toBigInteger() + r.toBigInteger())
            assertTrue(r >= 0 && r.toBigInteger() < b.toBigInteger().abs())
        }
    }

    @Test fun boundariesAndInvalidOperands() {
        assertEquals(EuclideanResult(1, 0), EuclideanDivision.divide(Long.MIN_VALUE, Long.MIN_VALUE))
        assertEquals(EuclideanResult(1, Long.MAX_VALUE), EuclideanDivision.divide(-1, Long.MIN_VALUE))
        assertThrows(IllegalArgumentException::class.java) { EuclideanDivision.divide(1, 0) }
        assertThrows(IllegalArgumentException::class.java) { EuclideanDivision.divide(Long.MIN_VALUE, -1) }
        for (text in listOf("1.5⊘2", "2⊘0", "2⊘1.5", "9007199254740992⊘2")) {
            assertThrows(text, IllegalArgumentException::class.java) {
                EuclideanDivision.evaluate(text, NumberBase.DEC, AngleUnit.DEGREES)
            }
        }
    }

    @Test fun expressionAndBaseRepresentation() {
        assertEquals(EuclideanResult(3, 2), EuclideanDivision.evaluate("(10+7)⊘(2+3)", NumberBase.DEC, AngleUnit.DEGREES))
        val pair = EuclideanDivision.evaluate("11⊘5", NumberBase.HEX, AngleUnit.DEGREES)!!
        assertEquals(EuclideanResult(3, 2), pair)
        for (value in listOf(pair.quotient, pair.remainder)) {
            val input = continuationExpression(CalculatorValue.Integer(value), NumberBase.HEX)!!
            assertEquals(value, ProgrammerCalculatorEngine().evaluate("$input+1", NumberBase.HEX) - 1)
        }
        assertEquals(4.0, engine.evaluate("(17⊘5)+1"), 0.0)
    }

    @Test fun revisedArbitrationA2() {
        val final = engine.evaluateResult("6⊘4")
        assertEquals(EuclideanResult(1, 2), final.pair)
        assertEquals(1.0, final.scalar, 0.0)
        val cases = mapOf(
            "(17⊘5)+10" to 13.0,
            "(17⊘5)×(11⊘3)" to 9.0,
            "1÷(6⊘4)" to 1.0,
            "1/(6⊘4)" to 1.0,
            "17⊘5+10" to 13.0,
            "17⊘5×2" to 6.0
        )
        for ((expression, expected) in cases) {
            val result = engine.evaluateResult(expression)
            assertNull(expression, result.pair)
            assertEquals(expression, expected, result.scalar, 0.0)
        }
        assertEquals(EuclideanResult(-4, 3), engine.evaluateResult("−17⊘5").pair)
        assertEquals(EuclideanResult(3, 2), engine.evaluateResult("((17⊘5))").pair)
        assertEquals(EuclideanResult(1, 1), engine.evaluateResult("17⊘5⊘2").pair)
        val error = assertThrows(IllegalArgumentException::class.java) { engine.evaluate("1÷(3⊘5)") }
        assertEquals("Division par zéro", error.message)
    }

    @Test fun continuationMemoryAndExplicitSelection() {
        val pair = engine.evaluateResult("6⊘4").pair!!
        val defaultMemory = pair.resolve()
        val remainderMemory = pair.resolve(EuclideanComponent.REMAINDER)
        assertEquals(1L, defaultMemory)
        assertEquals(2L, remainderMemory)
        assertEquals(1.0, engine.evaluate("1/($defaultMemory)"), 0.0)
        assertEquals(0.5, engine.evaluate("1/($remainderMemory)"), 0.0)
        assertEquals(1.0, engine.evaluate("1/(6⊘4)"), 0.0)
        assertEquals(1.0, engine.evaluate("1/(($defaultMemory))"), 0.0)
    }

    @Test fun programmerBasesUseTheSameResolution() {
        val programmer = ProgrammerCalculatorEngine()
        for (base in listOf(NumberBase.BIN, NumberBase.OCT, NumberBase.HEX)) {
            val a = formatInBase(17, base)
            val b = formatInBase(5, base)
            val result = programmer.evaluateResult("($a⊘$b)+1", base)
            assertEquals(4L, result.scalar)
            assertNull(result.pair)
            assertEquals(EuclideanResult(3, 2), programmer.evaluateResult("$a⊘$b", base).pair)
        }
    }

    private fun formatInBase(value: Long, base: NumberBase) = value.toString(base.radix).uppercase()

    @Test fun factorialAndPerMille() {
        val cases = mapOf(
            "5!" to 120.0, "0!" to 1.0, "25‰" to 0.025, "1000‰" to 1.0,
            "200*15‰" to 3.0, "200/25‰" to 8000.0, "200+15‰" to 203.0,
            "200-15‰" to 197.0, "-200+15‰" to -203.0, "(20+5)‰" to 0.025,
            "200+15%" to 230.0, "200-15%" to 170.0, "200*15%" to 30.0
        )
        for ((expression, expected) in cases) assertEquals(expression, expected, engine.evaluate(expression), 1e-9)
        for (expression in listOf("(-1)!", "1.5!", "171!")) {
            assertThrows(IllegalArgumentException::class.java) { engine.evaluate(expression) }
        }
    }
}
