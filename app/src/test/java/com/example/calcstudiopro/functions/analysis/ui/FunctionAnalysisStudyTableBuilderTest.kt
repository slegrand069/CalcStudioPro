package com.example.calcstudiopro.functions.analysis.ui

import com.example.calcstudiopro.domain.functions.ExpressionCompilation
import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.domain.functions.analysis.DifferentiatedOrder
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyEngine
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyResult
import com.example.calcstudiopro.domain.functions.analysis.InflectionKind
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.domain.functions.analysis.SearchCancellation
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.domain.functions.analysis.StudyConfidence
import com.example.calcstudiopro.domain.functions.analysis.StudyPointKind
import com.example.calcstudiopro.domain.functions.analysis.StudyStopReason
import com.example.calcstudiopro.domain.functions.analysis.UnresolvedSearchZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class FunctionAnalysisStudyTableBuilderTest {
    private val compiler = MathExpressionEngine()
    private val engine = FunctionNumericalStudyEngine()

    private fun study(source: String, minimum: Double = -2.0, maximum: Double = 2.0): FunctionNumericalStudyResult =
        engine.analyze(
            (compiler.compile(source) as ExpressionCompilation.Success).expression,
            SearchInterval(minimum, maximum),
            angleMode = FunctionAngleMode.RAD,
            level = RootSearchLevel.STANDARD
        )

    private fun pointColumns(columns: List<FunctionAnalysisMathColumn>) =
        columns.filter { it.kind == FunctionAnalysisMathColumnKind.POINT }

    private fun intervalColumns(columns: List<FunctionAnalysisMathColumn>) =
        columns.filter { it.kind == FunctionAnalysisMathColumnKind.INTERVAL }

    @Test fun cubicBuildsIndependentVariationAndCurvatureAxesWithInflexionValue() {
        val raw = study("x^3-3x", -4.0, 4.0)
        val tables = FunctionAnalysisStudyTableBuilder.build(raw)

        assertEquals(listOf("-4.0", "-1.0", "1.0", "4.0"), pointColumns(tables.variation).map { it.xLabel })
        assertEquals(listOf("-4.0", "0.0", "4.0"), pointColumns(tables.curvature).map { it.xLabel })
        assertEquals(listOf("+", "−", "+"), intervalColumns(tables.variation).map { it.derivative })
        assertEquals(listOf("−", "+"), intervalColumns(tables.curvature).map { it.secondDerivative })
        val inflection = pointColumns(tables.curvature).single { it.xLabel == "0.0" }
        assertEquals("0", inflection.secondDerivative)
        assertEquals("−", inflection.derivative)
        assertEquals("0.0", inflection.functionValue)
        assertEquals("Inflexion*", inflection.curvature)
        assertEquals(FunctionAnalysisPointClassification.INFLECTION, inflection.pointClassification)
        assertTrue(inflection.accessibleStatus.orEmpty().contains(StudyConfidence.SAMPLED_EVIDENCE.name))
        assertEquals(StudyPointKind.LOCAL_MAXIMUM, raw.points.single { it.x == -1.0 }.kind)
        assertEquals(StudyPointKind.LOCAL_MINIMUM, raw.points.single { it.x == 1.0 }.kind)
        assertEquals(-52.0, raw.globalMinimum.value!!, 0.0)
        assertEquals(52.0, raw.globalMaximum.value!!, 0.0)
    }

    @Test fun curvatureDoesNotInventInflexionsForSquareOrFourthPower() {
        val square = FunctionAnalysisStudyTableBuilder.build(study("x^2"))
        assertTrue(pointColumns(square.variation).any { it.xLabel == "0.0" })
        assertFalse(pointColumns(square.curvature).any { it.pointClassification == FunctionAnalysisPointClassification.INFLECTION })
        assertFalse(pointColumns(square.curvature).any { it.xLabel == "0.0" })

        val fourth = FunctionAnalysisStudyTableBuilder.build(study("x^4"))
        assertFalse(pointColumns(fourth.curvature).any { it.pointClassification == FunctionAnalysisPointClassification.INFLECTION })
    }

    @Test fun stationaryInflectionAppearsInBothRelevantTables() {
        val tables = FunctionAnalysisStudyTableBuilder.build(study("x^3"))
        assertTrue(pointColumns(tables.variation).any { it.xLabel == "0.0" })
        assertEquals(1, pointColumns(tables.curvature).count { it.pointClassification == FunctionAnalysisPointClassification.INFLECTION })
    }

    @Test fun reciprocalKeepsDomainBreakAndDoesNotCreateArrowAcrossZero() {
        val tables = FunctionAnalysisStudyTableBuilder.build(study("1/x"))
        assertTrue(tables.variation.any { it.kind == FunctionAnalysisMathColumnKind.DOMAIN_BREAK })
        assertTrue(tables.curvature.any { it.kind == FunctionAnalysisMathColumnKind.DOMAIN_BREAK })
        val variationBreak = tables.variation.indexOfFirst { it.kind == FunctionAnalysisMathColumnKind.DOMAIN_BREAK }
        assertTrue(variationBreak > 0 && variationBreak < tables.variation.lastIndex)
        assertTrue(pointColumns(tables.variation).none { it.xLabel == "0.0" && it.functionValue.isNotEmpty() && it.functionValue != "∅" })
    }

    @Test fun squareRootKeepsIncludedDomainBoundaryAndDoesNotInventExcludedValues() {
        val raw = study("sqrt(x)", -1.0, 4.0)
        val tables = FunctionAnalysisStudyTableBuilder.build(raw)
        val zero = pointColumns(tables.variation).single { it.xLabel == "0.0" }
        assertEquals("0.0", zero.functionValue)
        assertEquals(FunctionAnalysisPointClassification.DOMAIN_BOUNDARY, zero.pointClassification)
        assertTrue(pointColumns(tables.variation).none { it.xLabel == "-1.0" && it.functionValue.isNotEmpty() && it.functionValue != "∅" })
    }

    @Test fun absoluteValuePreservesNondifferentiablePointWithoutCreatingInflexions() {
        val tables = FunctionAnalysisStudyTableBuilder.build(study("abs(x)"))
        assertTrue(pointColumns(tables.variation).any {
            kotlin.math.abs(it.xLabel.toDouble() - 0.0) < 1e-5 &&
                it.pointClassification == FunctionAnalysisPointClassification.INDETERMINATE && it.derivative in setOf("n.d.", "?")
        })
        assertFalse(pointColumns(tables.curvature).any { it.pointClassification == FunctionAnalysisPointClassification.INFLECTION })
    }

    @Test fun constantStudyConsolidatesObservedPlateaux() {
        val tables = FunctionAnalysisStudyTableBuilder.build(study("5"))
        assertEquals(listOf("-2.0", "2.0"), pointColumns(tables.variation).map { it.xLabel })
        assertEquals(1, intervalColumns(tables.variation).size)
        assertEquals("→", intervalColumns(tables.variation).single().variation)
        assertEquals(1, intervalColumns(tables.curvature).size)
        assertEquals("Affine", intervalColumns(tables.curvature).single().curvature)
    }

    @Test fun unresolvedZonesRemainExplicitAndInflectionDoesNotInventMissingSecondDerivative() {
        val raw = study("x^3-3x", -4.0, 4.0)
        val inflectionOnly = raw.copy(secondDerivativeSearch = null)
        val partial = inflectionOnly.copy(
            unresolvedAnalysisZones = listOf(UnresolvedSearchZone(SearchInterval(-0.5, 0.5), "uncertain test zone")),
            stopReason = StudyStopReason.PARTIAL
        )
        val tables = FunctionAnalysisStudyTableBuilder.build(partial)
        val inflection = pointColumns(tables.curvature).single { it.xLabel == "0.0" }
        assertEquals("", inflection.secondDerivative)
        assertEquals("Inflexion*", inflection.curvature)
        assertTrue(intervalColumns(tables.variation).any { it.intervalClassification == FunctionAnalysisIntervalClassification.UNCERTAIN })
        assertTrue(pointColumns(tables.variation).any { it.xLabel == "-0.5" })
        assertTrue(pointColumns(tables.variation).any { it.xLabel == "0.5" })
    }

    @Test fun studyEngineCancelsAfterWorkHasStartedAndReturnsCancelledPartialContract() {
        val checks = AtomicInteger()
        val compiled = (compiler.compile("sin(17*x)+x^4") as ExpressionCompilation.Success).expression
        val result = engine.analyze(
            compiled, SearchInterval(-20.0, 20.0), level = RootSearchLevel.APPROFONDI,
            cancellation = SearchCancellation { checks.incrementAndGet() >= 40 }
        )
        assertTrue("expected work before cancellation; checks=${checks.get()}", result.statistics.directEvaluations > 0)
        assertTrue(result.statistics.totalWorkUnits > 0)
        assertTrue(result.statistics.totalWorkUnits < result.statistics.budget)
        assertEquals(StudyStopReason.CANCELLED, result.stopReason)
        assertTrue("cancelled study must be partial", result.stopReason != StudyStopReason.COMPLETED_NUMERICALLY)
    }

    @Test fun detectedInflexionKeepsItsConfidenceAndUnavailableValueIsNotSynthesized() {
        val raw = study("x^3", -2.0, 2.0)
        val candidate = raw.inflections.single { it.x == 0.0 }
        assertEquals(InflectionKind.HORIZONTAL_TANGENT, candidate.kind)
        assertEquals(StudyConfidence.SAMPLED_EVIDENCE, candidate.confidence)
        val altered = raw.copy(
            points = raw.points.map { point -> if (point.x == candidate.x) point.copy(secondDerivative = com.example.calcstudiopro.domain.functions.analysis.StudyValue(null, com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.UNAVAILABLE)) else point },
            secondDerivativeSearch = null
        )
        val column = pointColumns(FunctionAnalysisStudyTableBuilder.build(altered).curvature).single { it.xLabel == "0.0" }
        assertNotNull(column.accessibleStatus)
        assertEquals("?", column.secondDerivative)
    }
}
