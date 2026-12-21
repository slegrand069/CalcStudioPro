package com.example.calcstudiopro.domain

/** Values inside a personal expression retain their type until arithmetic requires a number. */
internal sealed interface ScientificValue {
    data class Number(val value: Double) : ScientificValue
    data class BooleanValue(val value: Boolean) : ScientificValue
    class Expression(val run: (Map<String, ScientificValue>) -> ScientificValue, val rootLoop: Boolean = false) : ScientificValue

    fun number(): Double {
        val result = when (this) {
            is Number -> value
            is BooleanValue -> if (value) 1.0 else 0.0
            is Expression -> error("Expression non évaluée")
        }
        require(result.isFinite()) { "Résultat non fini" }
        return result
    }

    fun condition(): Boolean = number() != 0.0
}
