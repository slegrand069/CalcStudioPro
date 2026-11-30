package com.example.calcstudiopro.functions.domain

import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import org.junit.Assert.*
import org.junit.Test

class FunctionStudyQualificationTest {
    private val engine = MathExpressionEngine()

    @Test fun sixSlotsEvaluateIndependentlyAndSparseF5F6StudiesRemainStable() {
        val expressions = FunctionSlotId.ordered.associateWith { id -> "x+${id.number}" }
        var all = FunctionStudy.newWorkingSession()
        expressions.forEach { (id, expression) ->
            all = (all.withDraft(id, expression).validateFunction(id, engine) as StudyValidationResult.Accepted).study
        }
        assertEquals(6, all.slots.count { it.compiledExpression != null })
        FunctionSlotId.ordered.forEach { id ->
            val result = all.evaluate(id, 10.0) as FunctionEvaluationResult.Value
            assertEquals(10.0 + id.number, result.value, 0.0)
        }

        val edited = all.withDraft(FunctionSlotId.F5, "sqrt(")
        assertTrue(edited.validateFunction(FunctionSlotId.F5, engine) is StudyValidationResult.Rejected)
        assertEquals("x+5", edited.slot(FunctionSlotId.F5).validatedExpression)
        assertEquals(15.0, (edited.evaluate(FunctionSlotId.F5, 10.0) as FunctionEvaluationResult.Value).value, 0.0)
        assertEquals(16.0, (edited.evaluate(FunctionSlotId.F6, 10.0) as FunctionEvaluationResult.Value).value, 0.0)

        var sparse = FunctionStudy.newWorkingSession()
        sparse = (sparse.withDraft(FunctionSlotId.F5, "a*x").validateFunction(FunctionSlotId.F5, engine) as StudyValidationResult.Accepted).study
        sparse = (sparse.withDraft(FunctionSlotId.F6, "a+x").validateFunction(FunctionSlotId.F6, engine) as StudyValidationResult.Accepted).study
        assertTrue(FunctionSlotId.ordered.take(4).all { sparse.slot(it).validatedExpression == null })
        assertEquals(2.0, (sparse.evaluate(FunctionSlotId.F5, 2.0) as FunctionEvaluationResult.Value).value, 0.0)
        assertEquals(3.0, (sparse.evaluate(FunctionSlotId.F6, 2.0) as FunctionEvaluationResult.Value).value, 0.0)
    }
}
