package com.example.calcstudiopro

/** The value survives every change of representation. */
internal sealed interface CalculatorValue {
    data class Decimal(val value: Double) : CalculatorValue
    data class Integer(val value: Long) : CalculatorValue
    data class Complex(val value: com.example.calcstudiopro.domain.ComplexNumber) : CalculatorValue
}
