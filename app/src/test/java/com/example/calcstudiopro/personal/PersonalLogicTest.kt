package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.ScientificValue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PersonalLogicTest {
    private val engine = CalculatorEngine()
    private fun f(name: String, parameters: List<String> = emptyList(), definition: String) =
        PersonalFunction(name, name, parameters, "", definition)
    private val positive = f("POSITIF", listOf("N"), "N>0")
    private val sign = f("SIGNE", listOf("N"), "IF(N<0,-1,IF(N=0,0,1))")
    private val context = PersonalFunctionEvaluationContext(
        FunctionLibrary(listOf(positive, sign)), mapOf('x' to CalculatorValue.Integer(10)), AngleUnit.DEGREES
    )
    private fun eval(text: String, ctx: PersonalFunctionEvaluationContext = context): ScientificValue =
        engine.evaluatePersonalTyped("", ctx, f("DRAFT", definition = text)).scalar
    private fun boolean(text: String, expected: Boolean) =
        assertEquals(text, ScientificValue.BooleanValue(expected), eval(text))
    private fun number(text: String, expected: Double) =
        assertEquals(text, expected, eval(text).number(), 1e-12)
    private fun failure(text: String, message: String) {
        val error = runCatching { eval(text) }.exceptionOrNull()
        assertNotNull(text, error)
        assertTrue("$text : ${error?.message}", error?.message?.contains(message) == true)
    }

    @Test fun comparisonVariantsAndStrictEquality() {
        listOf("5=5", "5==5", "5≠3", "5!=3", "2<3", "3>2", "2<=2", "2≤2", "3>=3", "3≥3",
            "2+3=5", "TRUE=1", "FALSE=0").forEach { boolean(it, true) }
        listOf("5=3", "0.1+0.2=0.3", "2>3", "3<2").forEach { boolean(it, false) }
    }

    @Test fun chainedComparisonsEvaluateLeftToRight() {
        listOf("1<2<3", "1<=2<=3", "3>2>1", "1<2=2", "0<=5<10", "1<2!=3").forEach { boolean(it, true) }
        listOf("1<3<2", "0<=10<10", "3<2<1/0").forEach { boolean(it, false) }
        failure("1<2<1/0", "Division par zéro")
    }

    @Test fun booleanConversionsAndPreservedTypes() {
        boolean("TRUE", true)
        boolean("FALSE", false)
        number("2+TRUE", 3.0)
        number("10*FALSE", 0.0)
        number("TRUE+TRUE", 2.0)
        boolean("POSITIF(5)", true)
        boolean("POSITIF(-5)", false)
        boolean("IF(FALSE,10,2>1)", true)
        number("2*POSITIF(5)", 2.0)
        number("SIGNE(-3)", -1.0)
        number("SIGNE(0)", 0.0)
        number("SIGNE(3)", 1.0)
    }

    @Test fun logicTruthTablesAndNotations() {
        for (a in listOf(false, true)) for (b in listOf(false, true)) {
            val x = if (a) "TRUE" else "FALSE"
            val y = if (b) "TRUE" else "FALSE"
            listOf("AND", "&&", "∧").forEach { boolean("$x $it $y", a && b) }
            listOf("OR", "||", "∨").forEach { boolean("$x $it $y", a || b) }
            listOf("NOT ", "!", "¬").forEach { boolean("$it$x", !a) }
        }
        boolean("NOT 2>3", true)
        boolean("TRUE OR FALSE AND FALSE", true)
        boolean("(TRUE OR FALSE) AND FALSE", false)
        boolean("2+3>4 AND 8>2", true)
        boolean("NOT(5!=3)", false)
        number("5!", 120.0)
        boolean("5!>100", true)
        val band = f("BAND", listOf("BAND"), "BAND+1")
        val ctx = context.copy(functions = FunctionLibrary(listOf(band)))
        assertEquals(ScientificValue.Number(3.0), eval("BAND(2)", ctx))
    }

    @Test fun logicalAndConditionalShortCircuitStillParseAllBranches() {
        boolean("FALSE AND (1/0>2)", false)
        boolean("TRUE OR (1/0>2)", true)
        boolean("0 && UNKNOWN()", false)
        boolean("-2 || UNKNOWN", true)
        failure("TRUE AND (1/0>2)", "Division par zéro")
        failure("FALSE OR (1/0>2)", "Division par zéro")
        number("IF(TRUE,42,1/0)", 42.0)
        number("IF(FALSE,1/0,42)", 42.0)
        number("IF(0,100,200)", 200.0)
        number("IF(-2,100,200)", 100.0)
        failure("IF(TRUE,1/0,42)", "Division par zéro")
        failure("IF(TRUE,42,1+)", "Syntaxe incorrecte")
        failure("FALSE AND (1+)", "Syntaxe incorrecte")
        failure("IF(TRUE,1)", "IF : 3 paramètres")
        failure("IF(TRUE,1,2,3)", "IF : 3 paramètres")
    }

    @Test fun approximateComparisonAndTolerance() {
        boolean("APPROX(0.1+0.2,0.3,0.000000001)", true)
        boolean("APPROX(10,10.01,0.1)", true)
        boolean("APPROX(10,10.2,0.1)", false)
        boolean("APPROX(5,5,0)", true)
        boolean("APPROX(1,2,1)", true)
        boolean("APPROX(1,2,0)", false)
        failure("APPROX(1,1,-1)", "Tolérance APPROX invalide")
        failure("APPROX(1,1,exp(1000))", "Tolérance APPROX invalide")
        failure("APPROX(1,1,TRUE)", "Tolérance APPROX invalide")
        failure("APPROX(1,2)", "APPROX : 3 paramètres")
    }

    @Test fun contextsAndDraftAreReadOnly() = runBlocking {
        val draft = f("DRAFT", listOf("x"), "// x=10\nIF(x>0,x,POSITIF(x))")
        val result = ScientificPersonalFunctionEvaluator().evaluateTyped(draft, listOf(3.0), context).getOrThrow()
        assertEquals(ScientificValue.Number(3.0), result)
        assertNull(context.functions.findByName("DRAFT"))
        assertEquals(CalculatorValue.Integer(10), context.memories['x'])
        number("IF(TRUE,x,0)", 10.0)
    }

    @Test fun dependenciesIncludeAllBranchesAndOnlyCallsAreRenamed() {
        val target = f("TARGET", listOf("N"), "N")
        val source = f("SOURCE", listOf("TARGET2"), "IF(TARGET(1)>0, TARGET(2), // TARGET(3)\n APPROX(TARGET2,0,1))")
        val broken = f("BROKEN", definition = "IF(TRUE,TARGET(1),")
        val lib = FunctionLibrary(listOf(target, source, broken))
        val deps = ParsedFunctionDependencies(lib, context.copy(functions = lib))
        assertEquals(listOf("SOURCE"), deps.analyze(target.id).dependents.map { it.name })
        assertEquals(listOf("BROKEN"), deps.analyze(target.id).uncertain.map { it.name })
        assertEquals("IF(NEW(1)>0, NEW(2), // TARGET(3)\n APPROX(TARGET2,0,1))",
            deps.rename(target.copy(name = "NEW"), true).findByName("SOURCE")!!.definition)
        assertEquals(source.definition, deps.rename(target.copy(name = "NEW"), false).findByName("SOURCE")!!.definition)
    }

    @Test fun reservedNamesAndLegacyStorage() {
        for (name in logicReservedNames) {
            assertTrue(runCatching { FunctionLibrary().save(f(name, definition = "1")) }.isFailure)
            assertTrue(runCatching { FunctionLibrary().save(f("F", listOf(name), "1")) }.isFailure)
        }
        val legacy = FunctionLibrary(listOf(f("APPROX", listOf("TRUE"), "TRUE+1")))
        val restored = PersonalFunctionJson.decodeStored(PersonalFunctionJson.encode(legacy))
        assertEquals(legacy.functions, restored.functions)
        assertTrue(runCatching { restored.save(restored.functions.first()) }.isFailure)
        assertEquals("SAFE", restored.save(restored.functions.first().copy(name = "SAFE", parameters = listOf("N"))).functions.first().name)
        val conflict = restored.functions.first().copy(name = "OLD")
        val error = runCatching { engine.evaluatePersonalTyped("", context, conflict, listOf(1.0)) }.exceptionOrNull()
        assertTrue(error?.message?.contains("Paramètre réservé dans OLD") == true)
    }

    @Test fun ordinaryScientificInputRejectsNewSyntax() {
        listOf("TRUE", "1>0", "IF(1,2,3)", "APPROX(1,2,1)", "1 AND 2", "NOT 0").forEach {
            assertTrue(it, runCatching { engine.evaluatePersonal(it, context) }.isFailure)
        }
        assertEquals(1.0, engine.evaluatePersonal("POSITIF(2)", context).scalar, 0.0)
    }

    @Test fun cyclesOnlyFailWhenExecuted() {
        val a = f("A", listOf("N"), "IF(N=0,0,A(N-1))")
        val ctx = context.copy(functions = FunctionLibrary(listOf(a)))
        assertEquals(0.0, eval("A(0)", ctx).number(), 0.0)
        assertTrue(runCatching { eval("A(1)", ctx) }.exceptionOrNull()?.message?.contains("Appel circulaire") == true)
        failure("(".repeat(150) + "1" + ")".repeat(150), "Limite de calcul dépassée")
    }
}
