package com.example.calcstudiopro.domain

import com.example.calcstudiopro.personal.*
import com.example.calcstudiopro.history.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class ComplexRootsTest {
    @Test fun personalNamesKeepPriorityAndQualifiedNativeRemainsAvailable() {
        val roots = PersonalFunction("r", "ROOTS", listOf("a", "b", "c"), "", "a+b+c")
        val legacy = PersonalFunction("n", "NROOTS", listOf("x", "y"), "", "x+y")
        val ctx = PersonalFunctionEvaluationContext(FunctionLibrary(listOf(roots, legacy)), emptyMap(),
            AngleUnit.DEGREES, domain = NumericDomain.CPLX)
        val engine = CalculatorEngine()
        fun eval(s: String) = engine.evaluatePersonalTyped(s, ctx).scalar
        assertEquals(6.0, eval("ROOTS(1,2,3)").number(), 0.0)
        assertEquals(5.0, eval("NROOTS(2,3)").number(), 0.0)
        val native = eval("CSP.NROOTS(1,4)") as ScientificValue.ListValue
        assertEquals(4, native.values.size)
    }
    private fun z(r: Double, i: Double = 0.0) = ComplexNumber(r, i)
    private fun solve(vararg a: ComplexNumber) = ComplexRoots.polynomial(a.toList(), CalculationControl())
    private fun near(a: ComplexNumber, b: ComplexNumber, eps: Double = 1e-7) {
        assertTrue("$a / $b", hypot(a.re-b.re, a.im-b.im) <= eps)
    }
    @Test fun analyticComplexAndReal() {
        val imaginary = solve(z(1.0), z(0.0), z(1.0))
        assertTrue(imaginary.status, imaginary.complete)
        near(z(0.0,-1.0), imaginary.roots[0].value)
        near(z(0.0,1.0), imaginary.roots[1].value)
        val complex = solve(z(1.0), z(-3.0), z(3.0,1.0))
        assertTrue(complex.status, complex.complete)
        near(z(1.0,1.0), complex.roots[0].value)
        near(z(2.0,-1.0), complex.roots[1].value)
        assertTrue(complex.roots.all { it.normalizedResidual < 1e-12 && it.absoluteResidual != null })
    }
    @Test fun zerosConstantsAndDegree() {
        val r = solve(z(0.0), z(1.0), z(-2.0), z(0.0), z(0.0))
        assertTrue(r.complete); assertEquals(3, r.degree)
        assertEquals(2, r.roots.count { it.exactZeroFactor && it.estimatedMultiplicity == 2 })
        near(z(2.0), r.roots.last().value)
        assertTrue(solve(z(4.0)).roots.isEmpty())
        assertTrue(runCatching { solve(z(0.0)) }.isFailure)
        assertTrue(runCatching { ComplexRoots.polynomial(emptyList(), CalculationControl()) }.isFailure)
        assertTrue(runCatching { ComplexRoots.polynomial(List(22) { z(1.0) }, CalculationControl()) }.isFailure)
        val unit = ComplexRoots.polynomial(listOf(z(1.0)) + List(19) { z(0.0) } + z(-1.0), CalculationControl())
        assertTrue(unit.status, unit.complete); assertEquals(20, unit.roots.size)
        unit.roots.forEach { assertEquals(1.0, it.value.magnitude(), 1e-8) }
    }
    @Test fun repeatedAndScaled() {
        val repeated = solve(z(1.0),z(-3.0),z(3.0),z(-1.0))
        assertEquals(3, repeated.roots.size)
        assertTrue(repeated.roots.all { hypot(it.value.re-1, it.value.im) < 1e-4 })
        assertTrue(repeated.warnings.isNotEmpty())
        val scaled = solve(z(1e-100), z(0.0), z(-1e100))
        assertTrue(scaled.status, scaled.complete)
        scaled.roots.forEach { assertEquals(1e100, it.value.magnitude(), 1e90) }
        val unequal = solve(z(1.0),z(-1e8),z(1.0))
        assertTrue(unequal.status, unequal.complete)
        assertEquals(1e-8, unequal.roots.first().value.re, 1e-14)
        assertEquals(1e8, unequal.roots.last().value.re, 1e-4)
        val stopped = ComplexRoots.polynomial(listOf(z(1.0),z(0.0),z(1.0)), CalculationControl(), 0)
        assertFalse(stopped.complete)
        assertTrue(runCatching { ComplexRoots.polynomial(listOf(z(1.0),z(0.0),z(1.0)),
            CalculationControl(CalculationBudget(steps = 1))) }.isFailure)
        assertTrue(runCatching { ComplexRoots.nth(z(1.0), 3, CalculationControl(cancelled = { true })) }.isFailure)
    }
    @Test fun rootsOfUnityAndFunctionIntegration() {
        val roots = ComplexRoots.nth(z(1.0), 4, CalculationControl())
        listOf(z(1.0),z(0.0,1.0),z(-1.0),z(0.0,-1.0)).zip(roots).forEach { (a,b) -> near(a,b) }
        assertTrue(ComplexRoots.nth(z(0.0), 5, CalculationControl()).all { it.isZero })
        assertTrue(runCatching { ComplexRoots.nth(z(1.0), 0, CalculationControl()) }.isFailure)
        val ctx = PersonalFunctionEvaluationContext(FunctionLibrary(), emptyMap(), AngleUnit.DEGREES, domain = NumericDomain.CPLX)
        fun eval(text: String) = CalculatorEngine().evaluatePersonalTyped("", ctx,
            PersonalFunction("draft","DRAFT",emptyList(),"",text))
        val evaluation = eval("CSP.POLYROOTS(LIST(1,0,1))")
        val list = (evaluation.scalar as ScientificValue.ListValue).values
        assertEquals(2, list.size); assertEquals(1, evaluation.diagnostics.size)
        assertTrue(evaluation.diagnostics.single().complete)
        assertTrue(runCatching { eval("NROOTS(1,0)") }.isFailure)
        assertEquals(4, ((eval("UNITYROOTS(4)").scalar as ScientificValue.ListValue).values.size))
        val data = HistoryStructuredData("Résolution", rootResults = evaluation.diagnostics)
        assertEquals(data, HistoryStructuredDataCodec.decode(HistoryStructuredDataCodec.encode(data)))
    }
}
