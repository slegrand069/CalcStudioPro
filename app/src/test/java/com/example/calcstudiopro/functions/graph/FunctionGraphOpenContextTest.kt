package com.example.calcstudiopro.functions.graph

import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudyId
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FunctionGraphOpenContextTest {
    @Test fun directOpeningAlwaysResetsToGeneralAndHasNoOverlaysEnabled() {
        val navigation = FunctionGraphNavigationViewModel()
        navigation.openAnalysis(context())
        navigation.openGeneral()

        assertEquals(FunctionGraphMode.GENERAL, navigation.context.value.mode)
        assertEquals(FunctionGraphOverlayCategory.entries.toSet(), FunctionGraphOverlayState().availability.keys)
        assertTrue(FunctionGraphOverlayState().enabled.isEmpty())
        assertTrue(FunctionGraphOverlayState().availability.values.all {
            it == FunctionGraphOverlayAvailability.NO_USABLE_RESULT
        })
    }

    @Test fun analysisContextSupportsSingleFunctionAndExactlyTwoIntersectionFunctions() {
        val roots = context(functionIds = listOf(FunctionSlotId.F1))
        val intersections = context(
            functionIds = listOf(FunctionSlotId.F1, FunctionSlotId.F2),
            type = FunctionGraphAnalysisType.INTERSECTIONS
        )

        assertEquals(FunctionGraphMode.ANALYSIS, roots.mode)
        assertEquals(listOf(FunctionSlotId.F1), roots.functionIds)
        assertEquals(listOf(FunctionSlotId.F1, FunctionSlotId.F2), intersections.functionIds)
        assertEquals(FunctionGraphAnalysisType.INTERSECTIONS, intersections.analysis?.type)
    }

    @Test fun overlaysMayBeMarkedAvailableButNeverActivateAutomatically() {
        val reference = FunctionGraphAnalysisReference(1, "math-key", FunctionGraphAnalysisType.ROOTS, partial = false)
        val state = FunctionGraphOverlayState(
            analysisReference = reference,
            availability = FunctionGraphOverlayCategory.entries.associateWith {
                if (it == FunctionGraphOverlayCategory.ROOTS) FunctionGraphOverlayAvailability.AVAILABLE
                else FunctionGraphOverlayAvailability.NO_USABLE_RESULT
            }
        )

        assertTrue(state.enabled.isEmpty())
        assertFalse(state.availability.getValue(FunctionGraphOverlayCategory.ROOTS) == FunctionGraphOverlayAvailability.NO_USABLE_RESULT)
        assertEquals(FunctionGraphOverlayAvailability.INCOMPATIBLE_CONTEXT,
            FunctionGraphOverlayState.incompatible(reference).availability.getValue(FunctionGraphOverlayCategory.TANGENT))
    }

    private fun context(
        functionIds: List<FunctionSlotId> = listOf(FunctionSlotId.F1),
        type: FunctionGraphAnalysisType = FunctionGraphAnalysisType.ROOTS
    ) = FunctionGraphOpenContext.analysis(
        studyId = FunctionStudyId("study"),
        functionIds = functionIds,
        reference = FunctionGraphAnalysisReference(1, "math-key", type, partial = false),
        mathIdentityToken = "context-key",
        interval = if (type in setOf(FunctionGraphAnalysisType.ROOTS, FunctionGraphAnalysisType.FUNCTION_STUDY, FunctionGraphAnalysisType.INTERSECTIONS)) SearchInterval(-1.0, 1.0) else null,
        pointX = if (type in setOf(FunctionGraphAnalysisType.DERIVATIVES, FunctionGraphAnalysisType.TANGENT_NORMAL)) 0.0 else null
    )
}
