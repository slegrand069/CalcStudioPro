package com.example.calcstudiopro.domain.functions.analysis

import com.example.calcstudiopro.domain.functions.DerivativeEvaluation
import com.example.calcstudiopro.domain.functions.ExpressionCompilation
import com.example.calcstudiopro.domain.functions.ExpressionEvaluation
import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.graph.FunctionGraphBudget
import com.example.calcstudiopro.functions.graph.FunctionGraphInput
import com.example.calcstudiopro.functions.graph.FunctionGraphRequest
import com.example.calcstudiopro.functions.graph.FunctionGraphSampler
import com.example.calcstudiopro.functions.graph.FunctionGraphStatus
import com.example.calcstudiopro.statistics.graph.model.AxisRange
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sqrt

/** Independent closed-form references for the first F4.7 qualification campaign. */
class F47QualificationReferenceTest {
    private val compiler = MathExpressionEngine()
    private val roots = RootSearchEngine()
    private val studyEngine = FunctionNumericalStudyEngine()

    private fun compiled(source: String) = (compiler.compile(source) as ExpressionCompilation.Success).expression
    private fun value(source: String, x: Double): Double =
        ((compiled(source).evaluate(x) as ExpressionEvaluation.Success).value)
    private fun derivative(source: String, x: Double, order: Int = 1): Double {
        val jet = compiled(source).evaluateDifferentiated(x)
        return ((if (order == 1) jet.firstDerivative else jet.secondDerivative) as DerivativeEvaluation.Value).value
    }

    private fun assertMixed(expected: Double, actual: Double, absTol: Double = 1e-10, relTol: Double = 1e-9) {
        assertTrue("expected=$expected actual=$actual", abs(actual - expected) <= maxOf(absTol, relTol * abs(expected)))
    }

    private fun rootResult(source: String, a: Double, b: Double, level: RootSearchLevel = RootSearchLevel.STANDARD) =
        (roots.search(CompiledExpressionSearchFunction(compiled(source)), a, b, level) as RootSearchRequestResult.Completed).result

    private fun study(source: String, a: Double, b: Double, level: RootSearchLevel = RootSearchLevel.STANDARD, mode: FunctionAngleMode = FunctionAngleMode.RAD) =
        studyEngine.analyze(compiled(source), SearchInterval(a, b), angleMode = mode, level = level)

    @Test fun t01CubicMatchesClosedFormValuesRootsAndClassifications() {
        val source = "x^3-3*x"
        assertMixed(2.0, value(source, -1.0)); assertMixed(-2.0, value(source, 1.0))
        assertMixed(0.0, derivative(source, -1.0)); assertMixed(0.0, derivative(source, 0.0, 2))
        val expected = listOf(-sqrt(3.0), 0.0, sqrt(3.0))
        val found = rootResult(source, -3.0, 3.0).solutions
        expected.forEach { x -> assertTrue("missing root $x: $found", found.any { abs(it.x-x) <= 1e-7 && abs(it.residual) <= 1e-9 }) }
        val s = study(source, -3.0, 3.0)
        assertTrue(s.points.any { abs(it.x+1)<1e-6 && it.kind==StudyPointKind.LOCAL_MAXIMUM })
        assertTrue(s.points.any { abs(it.x-1)<1e-6 && it.kind==StudyPointKind.LOCAL_MINIMUM })
        assertTrue(s.inflections.any { abs(it.x)<1e-6 })
    }

    @Test fun t02DoubleRootChecksAbscissaResidualAndNoSignChangeSeparately() {
        val source = "(x-1)^2"
        assertTrue(value(source, 0.9) > 0 && value(source, 1.1) > 0)
        val near = rootResult(source, -2.0, 4.0).solutions.minByOrNull { abs(it.x-1.0) }
        assertNotNull("double root should be detected or this remains an explicit coverage gap", near)
        assertTrue("abscissa error: ${near!!.x}", abs(near.x-1.0) <= 1e-7)
        assertTrue("functional residual: ${near.residual}", abs(near.residual) <= 1e-12)
        assertTrue(study(source, -2.0, 4.0).points.any { abs(it.x-1)<1e-6 && it.kind==StudyPointKind.LOCAL_MINIMUM })
    }

    @Test fun t03FlatMinimumDoesNotBecomeAnInflection() {
        assertMixed(0.0, derivative("x^4", 0.0)); assertMixed(0.0, derivative("x^4", 0.0, 2))
        val s = study("x^4", -2.0, 2.0)
        assertTrue(s.points.any { abs(it.x)<1e-6 && it.kind==StudyPointKind.LOCAL_MINIMUM })
        assertFalse(s.inflections.any { abs(it.x)<1e-6 && it.confidence==StudyConfidence.SAMPLED_EVIDENCE })
        assertTrue(s.intervals.filter { it.interval.maximum <= 0 || it.interval.minimum >= 0 }.all { it.curvature==CurvatureKind.CONVEX })
    }

    @Test fun t04StationaryInflexionIsNotAnExtremum() {
        val s=study("x^3", -2.0, 2.0)
        assertMixed(0.0, derivative("x^3",0.0)); assertMixed(0.0, derivative("x^3",0.0,2))
        assertTrue(s.inflections.any { abs(it.x)<1e-6 && it.kind==InflectionKind.HORIZONTAL_TANGENT })
        assertFalse(s.points.any { abs(it.x)<1e-6 && it.kind in setOf(StudyPointKind.LOCAL_MINIMUM, StudyPointKind.LOCAL_MAXIMUM) })
        assertTrue(s.intervals.filter { it.interval.minimum >= 0 || it.interval.maximum <= 0 }.all { it.variation==VariationKind.STRICTLY_INCREASING })
    }

    @Test fun t05PoleHasNoArtificialRootAndGraphBranchesRemainDisjoint() {
        val r=rootResult("1/x",-3.0,3.0)
        assertTrue(r.solutions.isEmpty()); assertTrue(r.isPartial || r.unresolvedZones.isNotEmpty() || r.stopReason==SearchStopReason.DOMAIN_UNEXPLOITABLE)
        val graph=graph("1/x", AxisRange(-3.0,3.0), AxisRange(-5.0,5.0),1080,720)
        assertTrue(graph.segments.size>=2)
        assertTrue(graph.segments.all { seg -> !(seg.points.first().x<0 && seg.points.last().x>0) })
        assertTrue(graph.segments.flatMap { it.points }.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test fun t06LogarithmDomainRootAndDerivativesMatchAnalysis() {
        assertMixed(0.0,value("ln(x)",1.0)); assertMixed(1.0,derivative("ln(x)",1.0)); assertMixed(-1.0,derivative("ln(x)",1.0,2))
        val s=study("ln(x)",-2.0,4.0)
        assertTrue(s.domainBoundaries.any { abs(it.x)<=1e-7 && it.kind==DomainBoundaryKind.EXCLUDED })
        assertTrue(s.intervals.any { it.variation==VariationKind.STRICTLY_INCREASING })
        assertTrue(s.intervals.any { it.curvature==CurvatureKind.CONCAVE })
        assertTrue(rootResult("ln(x)",-2.0,4.0).solutions.any { abs(it.x-1)<=1e-7 && abs(it.residual)<=1e-9 })
    }

    @Test fun t07SquareRootBoundaryAndInteriorDerivativesAreDistinct() {
        val source="sqrt(x)"
        assertMixed(0.0,value(source,0.0)); assertMixed(0.5,derivative(source,1.0)); assertMixed(-0.25,derivative(source,1.0,2))
        val atZero=compiled(source).evaluateDifferentiated(0.0).firstDerivative
        assertFalse("right derivative is unbounded, not finite", atZero is DerivativeEvaluation.Value)
        val s=study(source,-2.0,4.0)
        val boundary=s.points.minByOrNull { abs(it.x) }!!
        assertEquals(StudyValueStatus.DERIVATIVE_NOT_DEFINED,boundary.firstDerivative.status)
        assertTrue(s.domainBoundaries.any { abs(it.x)<=1e-7 && it.kind==DomainBoundaryKind.INCLUDED })
    }

    @Test fun t08OscillatoryRootsIncludeBothEndpointsAndExposeCompletenessStatus() {
        val missingEndpointLevels = mutableListOf<RootSearchLevel>()
        val falselyCompleteLevels = mutableListOf<RootSearchLevel>()
        for (level in RootSearchLevel.entries) {
            val r=rootResult("sin(20*x)",-PI,PI,level)
            val expected=(-20..20).map { it*PI/20.0 }
            println("F47_T08 level=$level validated=${r.solutions.size} uncertain=${r.uncertainCandidates.size} unresolved=${r.unresolvedZones.size} partial=${r.isPartial} stop=${r.stopReason} budget=${r.statistics.workUnitsConsumed}/${r.statistics.workBudget} endpoints=${(r.solutions+r.uncertainCandidates).filter { abs(abs(it.x)-PI)<1e-7 }}")
            r.solutions.forEach { root ->
                assertTrue("unexpected validated root ${root.x} at $level", expected.any { abs(root.x-it)<=1e-7 })
                assertTrue("residual ${root.residual} at $level", abs(root.residual)<=1e-9)
            }
            val accounted = r.solutions + r.uncertainCandidates
            expected.forEach { x ->
                val matching = accounted.filter { abs(it.x-x)<=1e-7 }
                assertTrue("unaccounted analytic root $x at $level", matching.isNotEmpty() || r.isPartial)
                assertTrue("duplicate analytic root $x at $level: $matching", matching.size<=1)
            }
            val hasBothEndpoints=listOf(-PI,PI).all { x -> accounted.any { abs(it.x-x)<=1e-7 } }
            if (!hasBothEndpoints) missingEndpointLevels += level
            if (accounted.size < 41 && !r.isPartial) falselyCompleteLevels += level
            if (level != RootSearchLevel.RAPIDE) {
                assertEquals("all 41 roots must be represented as validated or uncertain",41,accounted.size)
                assertTrue("uncertain boundary candidates must make the result partial",r.isPartial)
            }
            assertEquals(level.workBudget,r.statistics.workBudget)
        }
        // Campaign requirement: roots at ±π must be individually represented, regardless of the overall completeness claim.
        assertTrue("missing boundary roots at $missingEndpointLevels; fewer roots accounted for but search claims complete at $falselyCompleteLevels",
            missingEndpointLevels.isEmpty() && falselyCompleteLevels.isEmpty())
        assertMixed(20.0,derivative("sin(20*x)",0.0)); assertMixed(0.0,derivative("sin(20*x)",0.0,2))
    }

    @Test fun t09AbsoluteValueRetainsNondifferentiabilityAtCorner() {
        assertMixed(0.0,value("abs(x)",0.0)); assertMixed(-1.0,derivative("abs(x)",-0.5)); assertMixed(1.0,derivative("abs(x)",0.5))
        assertFalse(compiled("abs(x)").evaluateDifferentiated(0.0).firstDerivative is DerivativeEvaluation.Value)
        val point=study("abs(x)",-2.0,2.0).points.minByOrNull { abs(it.x) }!!
        assertEquals(StudyValueStatus.DERIVATIVE_NOT_DEFINED,point.firstDerivative.status)
        assertEquals(StudyPointKind.LOCAL_MINIMUM,point.kind)
    }

    @Test fun t10SquareRootTwoUsesIndependentAbscissaResidualAndCurvatureChecks() {
        val source="x^2-2"
        assertMixed(-2.0,value(source,0.0)); assertMixed(0.0,derivative(source,0.0)); assertMixed(2.0,derivative(source,0.0,2))
        val expected=listOf(-sqrt(2.0),sqrt(2.0)); val found=rootResult(source,-2.0,2.0).solutions
        expected.forEach { x -> assertTrue("missing $x",found.any { abs(it.x-x)<=1e-7 && abs(it.residual)<=1e-9 }) }
        assertTrue(study(source,-2.0,2.0).points.any { abs(it.x)<1e-7 && it.kind==StudyPointKind.LOCAL_MINIMUM })
    }

    @Test fun graphUsesProductionAndQuarterBudgetsAndRecordsActualParameters() {
        val normalBudget=FunctionGraphBudget()
        val constrainedBudget=normalBudget.copy(maximumEvaluationsPerFunction=1024,maximumTotalEvaluations=6144,maximumPointsPerFunction=1025)
        for ((width,height,budget) in listOf(Triple(1080,720,normalBudget),Triple(360,240,constrainedBudget))) {
            val result=graph("sin(20*x)",AxisRange(-PI,PI),AxisRange(-1.2,1.2),width,height,budget)
            println("F47_GRAPH size=${width}x$height budget=$budget actualEvaluations=${result.diagnostics.evaluationCount} status=${result.status} segments=${result.segments.size} represented=${result.diagnostics.representedXFraction}")
            assertTrue(result.diagnostics.evaluationCount<=budget.maximumEvaluationsPerFunction)
            assertTrue(result.segments.flatMap { it.points }.all { it.x.isFinite() && it.y.isFinite() })
            assertTrue(result.status is FunctionGraphStatus.Success || result.status is FunctionGraphStatus.Partial || result.status is FunctionGraphStatus.BudgetExceeded)
        }
    }

    private fun graph(source:String,x:AxisRange,y:AxisRange,width:Int,height:Int,budget:FunctionGraphBudget=FunctionGraphBudget()) =
        FunctionGraphSampler().sample(FunctionGraphRequest(1,x,y,width,height,listOf(FunctionGraphInput(FunctionSlotId.F1,compiled(source))),budget=budget),FunctionGraphInput(FunctionSlotId.F1,compiled(source)))
}
