package com.example.calcstudiopro.functions.analysis.ui

import org.junit.Assert.*
import org.junit.Test
import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.StudyValidationResult
import com.example.calcstudiopro.functions.domain.FunctionColor

class FunctionAnalysisFormValidationTest {
    @Test fun acceptsFrenchDecimalsAndScientificNotation() {
        val parsed = FunctionAnalysisFormValidation.interval("−2".replace('−', '-'), "5,25")
        assertTrue(parsed.errors.toString(), parsed.value != null)
        assertEquals(-2.0, parsed.value!!.minimum, 0.0)
        assertEquals(5.25, parsed.value!!.maximum, 0.0)
        assertEquals(1e-12, FunctionAnalysisFormValidation.point("1e-12")!!, 0.0)
    }

    @Test fun rejectsIncompleteNonFiniteAndInvalidIntervals() {
        assertEquals("X max doit être supérieur à X min.", FunctionAnalysisFormValidation.interval("2", "2").errors["x-max"])
        assertNotNull(FunctionAnalysisFormValidation.interval("2", "1").errors["x-max"])
        assertNotNull(FunctionAnalysisFormValidation.interval("", "3").errors["x-min"])
        assertNull(FunctionAnalysisFormValidation.point("NaN"))
        assertNull(FunctionAnalysisFormValidation.point("Infinity"))
        assertNull(FunctionAnalysisFormValidation.point("1,2.3"))
        assertNull(FunctionAnalysisFormValidation.point("-"))
    }

    @Test fun intersectionValidationRequiresTwoDistinctValidatedFunctionsAndValidInterval() {
        val oneFunction = FunctionAnalysisFormValidation.search("-5", "5", setOf("f1"), "f1", null, intersections = true)
        assertFalse(oneFunction.isValid)
        assertEquals("Deux fonctions validées et compilables sont nécessaires.", oneFunction.selectionError)

        val sameFunction = FunctionAnalysisFormValidation.search("-5", "5", setOf("f1", "f2"), "f1", "f1", intersections = true)
        assertFalse(sameFunction.isValid)
        assertEquals("Choisissez deux fonctions différentes.", sameFunction.selectionError)

        val invalidInterval = FunctionAnalysisFormValidation.search("5", "5", setOf("f1", "f2"), "f1", "f2", intersections = true)
        assertFalse(invalidInterval.isValid)
        assertNotNull(invalidInterval.intervalErrors["x-max"])

        val valid = FunctionAnalysisFormValidation.search("-5", "5", setOf("f1", "f2"), "f1", "f2", intersections = true)
        assertTrue(valid.isValid)
    }

    @Test fun formatsOnlyRecognizedIntegerPowersWithoutChangingSource() {
        assertEquals("2x³ − 2x² + 1", formatAnalysisExpression("2x^3-2x^2+1"))
        assertEquals("x^(n + 1)", formatAnalysisExpression("x^(n+1)"))
        assertEquals("1e-3 × x²", formatAnalysisExpression("1e-3*x^2"))
        assertEquals("f₁(x)", FunctionSlotId.F1.analysisLabel())
    }

    @Test fun contextSnapshotUsesValidatedSelectionAndOnlyRelevantParameters() {
        var study = FunctionStudy.newWorkingSession()
        study = study.withDraft(FunctionSlotId.F1, "a*x")
        study = (study.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        study = study.withDraft(FunctionSlotId.F1, "b*x") // unvalidated draft must not replace the accepted expression
        study = study.withDraft(FunctionSlotId.F2, "sin(k*x)")
        study = (study.validateFunction(FunctionSlotId.F2, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        study = (study.withParameter('a', 3.0) as com.example.calcstudiopro.functions.domain.StudyParameterUpdate.Updated).study
        study = (study.withParameter('k', 0.25) as com.example.calcstudiopro.functions.domain.StudyParameterUpdate.Updated).study
        study = study.withAngleMode(FunctionAngleMode.DEG)

        val snapshot = study.analysisContextSnapshot(setOf(FunctionSlotId.F1, FunctionSlotId.F2))
        assertEquals(listOf("a*x", "sin(k*x)"), snapshot.functions.map { it.validatedExpression })
        assertEquals(mapOf('a' to 3.0, 'k' to 0.25), snapshot.parameters)
        assertEquals(FunctionAngleMode.DEG, snapshot.angleMode)
        assertFalse(snapshot.identityToken.contains("b*x"))
        assertTrue(snapshot.matchesCurrent(study, setOf(FunctionSlotId.F1, FunctionSlotId.F2)))
        val draftOnly = study.withDraft(FunctionSlotId.F1, "a*x+7")
        assertTrue(snapshot.matchesCurrent(draftOnly, setOf(FunctionSlotId.F1, FunctionSlotId.F2)))
        val recolored = study.withColor(FunctionSlotId.F1, FunctionColor.RED)
        assertTrue(snapshot.matchesCurrent(recolored, setOf(FunctionSlotId.F1, FunctionSlotId.F2)))
        val changedParameter = (study.withParameter('a', 4.0) as com.example.calcstudiopro.functions.domain.StudyParameterUpdate.Updated).study
        assertFalse(snapshot.matchesCurrent(changedParameter, setOf(FunctionSlotId.F1, FunctionSlotId.F2)))
    }

    @Test fun requestIdsIncreaseMonotonically() {
        val ids = FunctionAnalysisRequestIdGenerator(40)
        assertEquals(41L, ids.next().value)
        assertEquals(42L, ids.next().value)
    }
}
