package com.example.calcstudiopro

import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.NumberBase
import com.example.calcstudiopro.domain.ProgrammerCalculatorEngine
import com.example.calcstudiopro.domain.ProgrammerExpressionConverter
import com.example.calcstudiopro.domain.NumericDomain
import java.math.BigDecimal

internal sealed interface BaseRepresentation {
    data class Exact(val text: String) : BaseRepresentation
    data class Partial(val text: String) : BaseRepresentation
    data object Capacity : BaseRepresentation
}

internal data class RetainedCalculation(
    val value: CalculatorValue,
    val sourceExpression: String,
    val sourceBase: NumberBase,
    val boolean: Boolean? = null,
    val numericDomain: NumericDomain = NumericDomain.REAL,
    val angleUnit: AngleUnit = AngleUnit.DEGREES
)

internal fun representInBase(value: CalculatorValue, base: NumberBase): BaseRepresentation {
    if (base == NumberBase.DEC) return when (value) {
        is CalculatorValue.Decimal -> BaseRepresentation.Exact(formatResult(value.value))
        is CalculatorValue.Integer -> BaseRepresentation.Exact(value.value.toString())
        is CalculatorValue.Complex -> BaseRepresentation.Exact(complexDisplay(value.value))
    }
    val number = when (value) {
        is CalculatorValue.Integer -> return BaseRepresentation.Exact(formatProgrammerResultForDisplay(value.value, base))
        is CalculatorValue.Decimal -> value.value
        is CalculatorValue.Complex -> if (value.value.isReal) value.value.re else return BaseRepresentation.Capacity
    }
    if (!number.isFinite()) return BaseRepresentation.Capacity
    val integer = try {
        BigDecimal(number).toBigInteger().longValueExact()
    } catch (_: ArithmeticException) {
        return BaseRepresentation.Capacity
    }
    val text = formatProgrammerResultForDisplay(integer, base)
    return if (number % 1.0 == 0.0) BaseRepresentation.Exact(text) else BaseRepresentation.Partial(text)
}

/** An editable expression is produced from the value, never from display text. */
internal fun continuationExpression(value: CalculatorValue, base: NumberBase): String? {
    if (base != NumberBase.DEC) {
        val integer = when (val representation = representInBase(value, base)) {
            is BaseRepresentation.Exact -> when (value) {
                is CalculatorValue.Integer -> value.value
                is CalculatorValue.Decimal -> BigDecimal(value.value).longValueExact()
                is CalculatorValue.Complex -> if (value.value.isReal) runCatching { BigDecimal(value.value.re).longValueExact() }.getOrNull() ?: return null else return null
            }
            else -> return null
        }
        return formatProgrammerResult(integer, base)
    }
    return when (value) {
        is CalculatorValue.Decimal -> BigDecimal.valueOf(value.value).stripTrailingZeros().toPlainString()
        is CalculatorValue.Integer -> {
            if (BigDecimal(value.value.toDouble()).toBigIntegerExact() != value.value.toBigInteger()) null
            else value.value.toString()
        }
        is CalculatorValue.Complex -> complexCanonical(value.value)
    }
}

/** Preserve the original expression where it still evaluates to the same value. */
internal fun RetainedCalculation.expressionIn(base: NumberBase, angle: AngleUnit): String {
    if (base == sourceBase) return sourceExpression
    val fallback = continuationExpression(value, base) ?: return ""
    val candidate = runCatching {
        ProgrammerExpressionConverter().convertExact(sourceExpression, sourceBase, base)
    }.getOrNull() ?: return fallback
    val matches = when (val source = value) {
        is CalculatorValue.Complex -> false
        is CalculatorValue.Decimal -> if (base == NumberBase.DEC) {
            runCatching { CalculatorEngine().evaluate(candidate, angle) == source.value }.getOrDefault(false)
        } else {
            val exact = continuationExpression(source, base) ?: return ""
            runCatching {
                ProgrammerCalculatorEngine().evaluate(candidate, base) ==
                    ProgrammerCalculatorEngine().evaluate(exact, base)
            }.getOrDefault(false)
        }
        is CalculatorValue.Integer -> if (base == NumberBase.DEC) {
            runCatching { CalculatorEngine().evaluate(candidate, angle) == source.value.toDouble() }.getOrDefault(false)
        } else {
            runCatching { ProgrammerCalculatorEngine().evaluate(candidate, base) == source.value }.getOrDefault(false)
        }
    }
    return if (matches) candidate else fallback
}
