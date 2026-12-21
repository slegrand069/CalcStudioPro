package com.example.calcstudiopro.settings

import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculationBudget

/** User preferences shared by the calculator and settings screens. */
data class AppSettings(
    val continuedFractions: ContinuedFractionSettings = ContinuedFractionSettings(),
    val angleUnit: AngleUnit = DEFAULT_ANGLE_UNIT,
    val notation: CalculatorNotation = DEFAULT_NOTATION,
    val calculationBudget: CalculationBudget = CalculationBudget()
) {
    companion object {
        val DEFAULT_ANGLE_UNIT = AngleUnit.DEGREES
        val DEFAULT_NOTATION = CalculatorNotation.STANDARD
    }
}

enum class CalculatorNotation { STANDARD, SCIENTIFIC }
