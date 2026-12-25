package com.example.calcstudiopro.domain

/** Values inside a personal expression retain their type until arithmetic requires a number. */
internal sealed interface ScientificValue {
    data class Number(val value: Double) : ScientificValue
    data class ComplexValue(val value: ComplexNumber) : ScientificValue
    data class BooleanValue(val value: Boolean) : ScientificValue
    data class ListValue(val values: NumericList) : ScientificValue
    class Expression(val run: (Map<String, ScientificValue>) -> ScientificValue, val rootLoop: Boolean = false) : ScientificValue

    fun number(): Double {
        val result = when (this) {
            is Number -> value
            is ComplexValue -> {
                require(value.isReal) { "Valeur réelle attendue. Utilisez RE, IM ou ABS" }
                value.re
            }
            is BooleanValue -> if (value) 1.0 else 0.0
            is Expression -> error("Expression non évaluée")
            is ListValue -> throw PersonalCalculationException("Résultat scalaire requis : une liste a été obtenue")
        }
        require(result.isFinite()) { "Résultat non fini" }
        return result
    }

    fun condition(): Boolean = number() != 0.0

    fun checked(): ScientificValue = apply {
        when (this) {
            is Number, is ComplexValue -> numberOrComplexCheck()
            is Expression -> error("Expression non évaluée")
            else -> Unit
        }
    }

    private fun numberOrComplexCheck() {
        if (this is Number) number()
    }
}
