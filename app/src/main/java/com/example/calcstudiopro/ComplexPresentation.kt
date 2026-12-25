package com.example.calcstudiopro

import com.example.calcstudiopro.domain.*
import java.math.BigDecimal
import kotlin.math.*

internal fun exactComponent(value: Double): String =
    if (value.toRawBits() == (-0.0).toRawBits()) "-0.0"
    else BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

internal fun complexCanonical(value: ComplexNumber): String =
    "CSP.CPLX(${exactComponent(value.re)},${exactComponent(value.im)})"

internal fun complexDisplay(value: ComplexNumber, form: ComplexForm = ComplexForm.CARTESIAN,
    angle: AngleUnit = AngleUnit.DEGREES): String {
    fun component(x: Double): String {
        val formatted = formatResult(x)
        return if (x != 0.0 && (abs(x) < 1e-8 || abs(x) >= 1e12)) x.toString() else formatted
    }
    if (form != ComplexForm.CARTESIAN) {
        val r = value.magnitude()
        if (value.isZero) return "0"
        val theta = value.argument()
        return if (form == ComplexForm.POLAR)
            "${component(r)} ∠ ${component(angle.fromRadians(theta))}" + if (angle == AngleUnit.DEGREES) "°" else " rad"
        else "${component(r)} exp(${component(theta)}ⅈ)"
    }
    if (value.im == 0.0) return component(value.re)
    val imaginary = if (abs(value.im) == 1.0) "ⅈ" else "${component(abs(value.im))}ⅈ"
    if (value.re == 0.0) return (if (value.im < 0) "−" else "") + imaginary
    return component(value.re) + (if (value.im < 0) " − " else " + ") + imaginary
}

internal fun ScientificValue.toCalculatorValue(): CalculatorValue = when (this) {
    is ScientificValue.ComplexValue -> CalculatorValue.Complex(value)
    else -> CalculatorValue.Decimal(number())
}
