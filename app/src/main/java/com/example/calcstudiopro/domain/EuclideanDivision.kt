package com.example.calcstudiopro.domain

import java.math.BigDecimal
import java.math.BigInteger

enum class EuclideanComponent { QUOTIENT, REMAINDER }

data class EuclideanResult(val quotient: Long, val remainder: Long) {
    fun resolve(component: EuclideanComponent = EuclideanComponent.QUOTIENT): Long = when (component) {
        EuclideanComponent.QUOTIENT -> quotient
        EuclideanComponent.REMAINDER -> remainder
    }

    /** A scalar context always uses the quotient unless the UI selects a component. */
    val scalar: Long get() = resolve()
}

data class CalculationEvaluation<T>(val scalar: T, val pair: EuclideanResult? = null,
    val diagnostics: List<PolynomialResult> = emptyList())

/** Source range of the last Euclidean operation, used only to identify a final pair. */
internal data class EuclideanSpan(val start: Int, val end: Int, val result: EuclideanResult) {
    fun isWholeExpression(input: String): Boolean {
        val before = input.substring(0, start).filterNot(Char::isWhitespace)
        val after = input.substring(end).filterNot(Char::isWhitespace)
        return before.all { it == '(' } && after.all { it == ')' } && before.length == after.length
    }
}

object EuclideanDivision {
    const val OPERATOR = '⊘'
    private const val MAX_EXACT_DOUBLE_INTEGER = 9007199254740991.0
    private val literalPattern = Regex("[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

    fun divide(dividend: Long, divisor: Long): EuclideanResult {
        require(divisor != 0L) { "Division par zéro" }
        val a = BigInteger.valueOf(dividend)
        val b = BigInteger.valueOf(divisor)
        val remainder = a.mod(b.abs())
        val quotient = a.subtract(remainder).divide(b)
        try {
            return EuclideanResult(quotient.longValueExact(), remainder.longValueExact())
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("Dépassement de capacité")
        }
    }

    fun divideDecimal(a: Double, b: Double, left: String, right: String): EuclideanResult {
        fun integer(value: Double, source: String): Long {
            val literal = source.trim().replace('−', '-')
            if (literalPattern.matches(literal)) {
                val exact = BigDecimal(literal.replace(',', '.'))
                require(exact.stripTrailingZeros().scale() <= 0 &&
                    exact.abs() <= BigDecimal.valueOf(MAX_EXACT_DOUBLE_INTEGER)) {
                    "Un entier représentable est nécessaire"
                }
            }
            require(value % 1.0 == 0.0 && kotlin.math.abs(value) <= MAX_EXACT_DOUBLE_INTEGER) {
                "Un entier représentable est nécessaire"
            }
            return value.toLong()
        }
        return divide(integer(a, left), integer(b, right))
    }

    fun evaluate(expression: String, base: NumberBase, angle: AngleUnit): EuclideanResult? {
        if (OPERATOR !in expression) return null
        return if (base == NumberBase.DEC) CalculatorEngine().evaluateResult(expression, angle).pair
        else ProgrammerCalculatorEngine().evaluateResult(expression, base).pair
    }
}
