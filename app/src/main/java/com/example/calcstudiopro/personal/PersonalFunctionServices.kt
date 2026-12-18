package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.domain.AngleUnit

/** Contracts for FUNC02. No parser or evaluation is installed in FUNC01. */
internal interface PersonalFunctionDependencies {
    fun dependentsOf(functionId: String): List<PersonalFunction>
}

internal data class PersonalFunctionEvaluationContext(
    val functions: PersonalFunctionLookup,
    val memories: Map<Char, CalculatorValue>,
    val angleUnit: AngleUnit
)

internal interface PersonalFunctionEvaluator {
    /** Also accepts an unsaved draft. Implementations must leave ANS and memories unchanged. */
    suspend fun evaluate(
        function: PersonalFunction,
        arguments: List<Double>,
        context: PersonalFunctionEvaluationContext
    ): Result<Double>
}
