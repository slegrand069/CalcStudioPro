package com.example.calcstudiopro

import com.example.calcstudiopro.domain.ApproximationResult
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.ContinuedFractionApproximator
import com.example.calcstudiopro.settings.ContinuedFractionSettings
import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class FractionFormatterTest {
    @Test
    fun formatsLiveCalculatorValuesUsingTheExistingFractionRules() {
        val engine = CalculatorEngine()
        val approximator = ContinuedFractionApproximator()
        val settings = ContinuedFractionSettings()
        val expressions = mapOf(
            "1÷2" to "1/2",
            "1÷3" to "1/3",
            "1÷3+1÷4" to "7/12",
            "-1÷2" to "-1/2",
            "2" to "2/1",
            "0" to "0/1"
        )
        for ((expression, expected) in expressions) {
            val value = engine.evaluate(expression, AngleUnit.DEGREES)
            val fraction = approximator.approximate(value, settings) as ApproximationResult.Success
            assertEquals(expression, expected, formatFraction(fraction))
        }
    }

    @Test
    fun formatsFractionsWithoutScientificNotation() {
        assertEquals(
            "1393/985",
            formatFraction(ApproximationResult.Success(BigInteger.valueOf(1393), BigInteger.valueOf(985), 3))
        )
        assertEquals(
            "-7/5",
            formatFraction(ApproximationResult.Success(BigInteger.valueOf(-7), BigInteger.valueOf(5), 2))
        )
    }
}
