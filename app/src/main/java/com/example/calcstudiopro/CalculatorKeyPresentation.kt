package com.example.calcstudiopro

import com.example.calcstudiopro.domain.NumberBase

internal data class CalculatorLabelSizes(val primary: Int, val secondary: Int)

internal fun calculatorLabelSizes(primaryLabel: String, secondarySelected: Boolean): CalculatorLabelSizes {
    val large = if (primaryLabel.length > 1) 16 else 22
    return if (secondarySelected) CalculatorLabelSizes(13, large) else CalculatorLabelSizes(large, 13)
}

/** Availability follows the action selected by Shift and the current base. */
internal fun calculatorKeyEnabled(
    key: String,
    base: NumberBase,
    shift: Boolean,
    canInsertPowSeparator: Boolean
): Boolean {
    if (key == "." && shift) return canInsertPowSeparator
    if (base == NumberBase.DEC) return true
    return when {
        key in setOf("1/x", "%", "ln", ".") -> false
        key == "x²" && shift -> false
        key.length == 1 && key[0].isDigit() -> base.accepts(key[0])
        else -> true
    }
}
