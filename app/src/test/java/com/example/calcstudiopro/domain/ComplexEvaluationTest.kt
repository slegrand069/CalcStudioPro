package com.example.calcstudiopro.domain

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.CalculatorMemories
import com.example.calcstudiopro.CalculatorMemoryCodec
import com.example.calcstudiopro.personal.*
import com.example.calcstudiopro.history.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI

class ComplexEvaluationTest {
    private val engine = CalculatorEngine()
    private val real = PersonalFunctionEvaluationContext(FunctionLibrary(), emptyMap(), AngleUnit.DEGREES)
    private val ctx = real.copy(domain = NumericDomain.CPLX)
    private fun eval(text: String, context: PersonalFunctionEvaluationContext = ctx): ScientificValue =
        engine.evaluatePersonalTyped("", context, PersonalFunction("draft", "DRAFT", emptyList(), "", text)).scalar
    private fun z(text: String, re: Double, im: Double, context: PersonalFunctionEvaluationContext = ctx) {
        val result = eval(text, context).complex()
        assertEquals(text, re, result.re, 1e-12)
        assertEquals(text, im, result.im, 1e-12)
    }
    private fun fails(text: String, context: PersonalFunctionEvaluationContext = ctx) {
        assertTrue(text, runCatching { eval(text, context) }.isFailure)
    }
    @Test fun arithmeticAndBranches() {
        fails("sqrt(-1)", real)
        fails("ⅈ", real)
        z("sqrt(-1)", 0.0, 1.0)
        z("ⅈ^2", -1.0, 0.0)
        z("(2+3*ⅈ)*CONJ(2+3*ⅈ)", 13.0, 0.0)
        z("(2+3*ⅈ)/(2+3*ⅈ)", 1.0, 0.0)
        z("exp(pi*ⅈ)", -1.0, 0.0)
        z("ln(-1)", 0.0, PI)
        z("0^0", 1.0, 0.0)
        fails("ⅈ/0")
        fails("ln(0)")
        fails("ARG(0)")
        fails("0^ⅈ")
        z("sqrt(CPLX(-1,-0.0))", 0.0, -1.0)
        assertEquals((-0.0).toRawBits(), eval("CPLX(1,-0.0)").complex().im.toRawBits())
    }
    @Test fun anglesAndExtremes() {
        z("POLAR(2,90)", 0.0, 2.0)
        z("ARG(ⅈ)", 90.0, 0.0)
        z("ARG(ⅈ)", PI / 2, 0.0, ctx.copy(angleUnit = AngleUnit.RADIANS))
        z("sin(CPLX(90,0))", 1.0, 0.0)
        z("ln(-1)", 0.0, PI, ctx.copy(angleUnit = AngleUnit.RADIANS))
        assertTrue(eval("ABS(CPLX(1e300,1e300))").number().isFinite())
        fails("exp(1000*ⅈ+1000)")
    }
    @Test fun imaginaryCoefficientPrecedence() {
        z("3ⅈ", 0.0, 3.0)
        z("-3ⅈ", 0.0, -3.0)
        z("(2+3ⅈ)", 2.0, 3.0)
        z("3ⅈ^2", -3.0, 0.0)
        z("(3ⅈ)^2", -9.0, 0.0)
        z("3*ⅈ^2", -3.0, 0.0)
        z("CSP.POLAR(2,90)", 0.0, 2.0)
        z("CPLX(RE(CSP.CPLX(2,3)),IM(CPLX(2,3)))", 2.0, 3.0)
        fails("POLAR(2)")
        fails("CPLX(2,3)", real)
        val error = runCatching { eval("POLAR(2)") }.exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("module et angle"))
        val ctxWithNames = ctx.copy(memories = mapOf('i' to CalculatorValue.Integer(4)),
            functions = FunctionLibrary(listOf(PersonalFunction("f", "F", listOf("I"), "", "I+i"))))
        z("F(2)+3ⅈ", 6.0, 3.0, ctxWithNames)
    }
    @Test fun functionsListsAndScope() {
        val fn = PersonalFunction("f", "F", listOf("I"), "", "WHILE(I,FALSE,ACC)")
        val context = ctx.copy(functions = FunctionLibrary(listOf(fn)), memories = mapOf('i' to CalculatorValue.Integer(7)))
        z("F(ⅈ)", 0.0, 1.0, context)
        z("SUM(i,1,3,i*ⅈ)+i", 7.0, 6.0, context)
        z("ITERATE(i,1,3,ⅈ,ACC+ⅈ)", 0.0, 4.0, context)
        z("IF(TRUE,ⅈ,1/0)", 0.0, 1.0)
        z("WHILE(ⅈ,FALSE,1/0)", 0.0, 1.0)
        val list = (eval("LET(a,LIST(1,ⅈ),APPEND(a,GET(a,2)))") as ScientificValue.ListValue).values
        assertEquals(3, list.size)
        assertTrue(list.scalar(1) is ScientificValue.ComplexValue)
        z("APPROX(ⅈ,CPLX(0,1.01),0.02)", 1.0, 0.0)
        fails("ⅈ<1")
        fails("FLOOR(ⅈ)")
        fails("IF(ⅈ,1,0)")
        fails("LIST(TRUE)")
        fails("LIST(LIST())")
        val control = CalculationControl(CalculationBudget(iterations = 2))
        assertTrue(runCatching { engine.evaluatePersonalTyped("SUM(i,1,5,ⅈ)", ctx, control = control) }.isFailure)
    }
    @Test fun storageRoundTripsAndOldData() {
        val value = ComplexNumber(1.0, -0.0)
        val state = CalculatorMemories().store('i', CalculatorValue.Complex(value)).withAns(CalculatorValue.Integer(42))
        val restored = CalculatorMemoryCodec.decode(CalculatorMemoryCodec.encode(state))
        assertEquals((-0.0).toRawBits(), (restored.values['i'] as CalculatorValue.Complex).value.im.toRawBits())
        assertEquals(CalculatorValue.Integer(4), CalculatorMemoryCodec.decode("1\nx=i:4").values['x'])
        val data = HistoryStructuredData("test", complexResult = value, complexList = listOf(value), numericDomain = "CPLX", angleUnit = "DEGREES")
        val decoded = HistoryStructuredDataCodec.decode(HistoryStructuredDataCodec.encode(data))!!
        assertEquals((-0.0).toRawBits(), decoded.complexResult!!.im.toRawBits())
        assertEquals(data, decoded)
    }
    @Test fun qualifiedNamesPreserveExistingFunctionsAndCanonicalBits() {
        val old = PersonalFunction("old", "CPLX", listOf("x", "y"), "", "x+y")
        val library = FunctionLibrary(listOf(old))
        val context = ctx.copy(functions = library)
        z("CPLX(2,3)", 5.0, 0.0, context)
        z("CSP.CPLX(2,3)", 2.0, 3.0, context)
        val source = com.example.calcstudiopro.complexCanonical(ComplexNumber(1e-200, -0.0))
        val value = engine.evaluatePersonalTyped(source, context).scalar.complex()
        assertEquals(1e-200.toRawBits(), value.re.toRawBits())
        assertEquals((-0.0).toRawBits(), value.im.toRawBits())
        assertEquals(old, PersonalFunctionJson.decodeStored(PersonalFunctionJson.encode(library)).findByName("CPLX"))
    }
}
