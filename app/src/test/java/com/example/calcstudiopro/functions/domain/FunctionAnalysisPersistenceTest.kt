package com.example.calcstudiopro.functions.domain

import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class FunctionAnalysisPersistenceTest {
    private fun entry(index: Int, x: Double = index.toDouble()) = FunctionAnalysisHistoryEntry(
        id = "history-$index", timestampEpochMillis = index.toLong(), type = FunctionAnalysisHistoryType.DERIVATIVES,
        studyId = FunctionStudyId("study"), functionSlots = listOf(FunctionSlotId.F1),
        expressions = mapOf(FunctionSlotId.F1 to "x^2"), parameters = emptyMap(), angleMode = FunctionAngleMode.RAD,
        pointX = x
    )

    @Test fun historyValidityAndEquivalenceUseTheCompleteContext() {
        val original = entry(1, x = 2.0)
        assertNull(original.validationError())
        assertEquals(true, original.equivalentTo(entry(2, x = 2.0)))
        assertEquals(false, original.equivalentTo(entry(3, x = 2.5)))
        val invalid = FunctionAnalysisHistoryEntry(
            id = "bad", timestampEpochMillis = 1, type = FunctionAnalysisHistoryType.INTERSECTIONS,
            studyId = FunctionStudyId("study"), functionSlots = listOf(FunctionSlotId.F1),
            expressions = mapOf(FunctionSlotId.F1 to "x"), parameters = emptyMap(), angleMode = FunctionAngleMode.RAD,
            minimumX = 2.0, maximumX = 1.0, level = RootSearchLevel.STANDARD
        )
        assertNotNull(invalid.validationError())
    }

    @Test fun historyCapsAtThirtyAndDeduplicatesOnlyAdjacentRequests() {
        val capped = normalizeAnalysisHistory((1..35).reversed().map(::entry))
        assertEquals(30, capped.size)
        assertEquals("history-35", capped.first().id)
        assertEquals("history-6", capped.last().id)

        val adjacent = normalizeAnalysisHistory(listOf(entry(3, 1.0), entry(2, 1.0), entry(1, 1.0)))
        assertEquals(1, adjacent.size)
        assertEquals("history-3", adjacent.single().id)
        val nonAdjacent = normalizeAnalysisHistory(listOf(entry(3, 1.0), entry(2, 2.0), entry(1, 1.0)))
        assertEquals(3, nonAdjacent.size)
        assertNotEquals(nonAdjacent.first().id, nonAdjacent.last().id)
    }

    @Test fun rememberedSettingsRejectInvalidIntervalsAndNonFinitePoints() {
        assertNull(FunctionAnalysisSettings().validationError())
        assertNotNull(FunctionAnalysisSettings(roots = FunctionAnalysisFormSettings(minimumX = 2.0, maximumX = 2.0)).validationError())
        assertNotNull(FunctionAnalysisSettings(derivatives = FunctionAnalysisFormSettings(pointX = Double.NaN)).validationError())
    }
}
