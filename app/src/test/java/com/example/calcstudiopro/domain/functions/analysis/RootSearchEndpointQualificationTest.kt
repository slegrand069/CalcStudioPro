package com.example.calcstudiopro.domain.functions.analysis

import com.example.calcstudiopro.domain.functions.ExpressionCompilation
import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class RootSearchEndpointQualificationTest {
    private val compiler = MathExpressionEngine()
    private val engine = RootSearchEngine()

    private fun expression(source: String, mode: FunctionAngleMode = FunctionAngleMode.RAD) =
        CompiledExpressionSearchFunction((compiler.compile(source) as ExpressionCompilation.Success).expression, angleMode = mode)

    private fun search(source: String, a: Double, b: Double, level: RootSearchLevel) =
        (engine.search(expression(source), a, b, level) as RootSearchRequestResult.Completed).result

    @Test fun exactBoundaryRootsRemainValidatedAndUniqueAtEveryBudget() {
        val cases = listOf(
            Triple("x", 0.0..2.0, listOf(0.0)),
            Triple("x", -2.0..0.0, listOf(0.0)),
            Triple("x^2", 0.0..2.0, listOf(0.0)),
            Triple("(x-1)*(x-2)", 1.0..2.0, listOf(1.0, 2.0))
        )
        for (level in RootSearchLevel.entries) for ((source, bounds, expected) in cases) {
            val result = search(source, bounds.start, bounds.endInclusive, level)
            expected.forEach { x ->
                val roots = result.solutions.filter { abs(it.x-x)<=1e-12 }
                assertEquals("$source $level x=$x",1,roots.size)
                assertEquals(CandidateValidation.VALIDATED_NUMERICALLY,roots.single().validation)
                assertEquals(RootDiscoveryMethod.ENDPOINT,roots.single().method)
                assertEquals(0.0,roots.single().residual,0.0)
            }
            assertEquals(result.solutions.size,result.solutions.map { it.x }.distinct().size)
        }
        val tangentAtBoundary=expression("x^2").evaluate(0.0).derivative as SearchValue.Finite
        assertEquals("the x^2 boundary root is tangent",0.0,tangentAtBoundary.value,0.0)
    }

    @Test fun trigonometricBoundaryResidualsAreUncertainNotPromotedToRoots() {
        for (level in RootSearchLevel.entries) {
            val simple = search("sin(x)",0.0,PI,level)
            assertTrue(simple.solutions.any { it.x==0.0 && it.method==RootDiscoveryMethod.ENDPOINT })
            assertFalse(simple.solutions.any { abs(it.x-PI)<1e-10 })
            assertTrue(simple.uncertainCandidates.any { abs(it.x-PI)<1e-10 && it.method==RootDiscoveryMethod.ENDPOINT && it.validation==CandidateValidation.UNCERTAIN })
            assertTrue(simple.isPartial)

            val fast = search("sin(20*x)",-PI,PI,level)
            for (x in listOf(-PI,PI)) {
                assertFalse("validated root at $x / $level",fast.solutions.any { abs(it.x-x)<1e-10 })
                assertTrue("uncertain root at $x / $level",fast.uncertainCandidates.any { abs(it.x-x)<1e-10 && it.method==RootDiscoveryMethod.ENDPOINT })
            }
            assertTrue(fast.isPartial)
            assertEquals(fast.solutions.size,fast.solutions.map { it.x }.distinct().size)
        }
    }

    @Test fun tinyPositiveFunctionsDoNotBecomeValidatedOrUncertainRoots() {
        val sources = listOf(
            "0.000000000000001*(x^2+1)",
            "0.000000000000001*(exp(x)+2)"
        )
        for (level in RootSearchLevel.entries) for (source in sources) {
            val result=search(source,-1.0,1.0,level)
            assertTrue("$source $level roots=${result.solutions}",result.solutions.isEmpty())
            assertTrue("$source $level uncertain=${result.uncertainCandidates}",result.uncertainCandidates.isEmpty())
        }
    }

    @Test fun nearZeroBoundaryWhoseRootIsOutsideIsOnlyUncertain() {
        for (level in RootSearchLevel.entries) {
            val result=search("x+0.00000000000001",0.0,1.0,level)
            assertFalse(result.solutions.any { abs(it.x)<1e-12 })
            assertTrue(result.uncertainCandidates.any { it.x==0.0 && it.validation==CandidateValidation.UNCERTAIN })
            assertTrue(result.isPartial)
        }
    }

    @Test fun exactAndReducedIntervalsAndUndefinedEndpointsKeepTheirStatuses() {
        for (level in RootSearchLevel.entries) {
            val pointRoot=search("x",0.0,0.0,level)
            assertEquals(1,pointRoot.solutions.size)
            assertEquals(RootDiscoveryMethod.ENDPOINT,pointRoot.solutions.single().method)
            val pointNonRoot=search("x+1",0.0,0.0,level)
            assertTrue(pointNonRoot.solutions.isEmpty())
            assertTrue(pointNonRoot.uncertainCandidates.isEmpty())

            val undefined=search("ln(x)",0.0,2.0,level)
            assertFalse(undefined.solutions.any { it.x==0.0 })
            assertFalse(undefined.uncertainCandidates.any { it.x==0.0 })
            assertTrue(undefined.unresolvedZones.isNotEmpty())
        }
    }
}
