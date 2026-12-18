package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.ExpressionCursor
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PersonalFunctionEngineTest {
    private fun f(name: String, parameters: String = "", definition: String) =
        PersonalFunction(name, name, if (parameters.isEmpty()) emptyList() else parameters.split(","), "", definition)

    private val golden = f("GOLDEN", definition = "(1+sqrt(5))/2")
    private val ttc = f("TTC", "HT,TVA", "HT*(1+TVA/100)")
    private val total = f("TOTAL", "HT,TVA,Q", "Q*TTC(HT,TVA)")
    private val functions = listOf(golden, ttc, total,
        f("DISTANCE", "X1,Y1,X2,Y2", "sqrt((X2-X1)^2+(Y2-Y1)^2)"),
        f("DOUBLE", "x", "2*x"), f("AJOUT", "N", "N+x"),
        f("TRIGO", "A", "sin(A)"), f("INVERSE", "N", "1/N"))
    private val library = FunctionLibrary(functions)
    private val context = PersonalFunctionEvaluationContext(library, mapOf('x' to CalculatorValue.Integer(10)), AngleUnit.DEGREES)
    private val engine = CalculatorEngine()
    private fun value(expression: String, ctx: PersonalFunctionEvaluationContext = context) =
        engine.evaluatePersonal(expression, ctx).scalar
    private fun error(expression: String, expected: String, ctx: PersonalFunctionEvaluationContext = context) {
        val failure = runCatching { value(expression, ctx) }.exceptionOrNull()
        assertNotNull(expression, failure)
        assertTrue("$expression: ${failure?.message}", failure?.message?.contains(expected) == true)
    }

    @Test fun referenceValuesAndPrecedence() {
        listOf("GOLDEN()" to 1.618033988749895, "TTC(100,20.6)" to 120.6,
            "2*TTC(100,20.6)" to 241.2, "TTC(50+50,20.6)" to 120.6,
            "TOTAL(100,20.6,2)" to 241.2, "TTC(TTC(100,10),20)" to 132.0,
            "DISTANCE(0,0,3,4)" to 5.0, "sqrt(TTC(100,0))" to 10.0,
            "TTC(100,20)+TTC(200,20)" to 360.0).forEach { (expression, expected) ->
            assertEquals(expression, expected, value(expression), 1e-10)
        }
    }

    @Test fun isolatedParametersMemoriesAndAngles() {
        assertEquals(6.0, value("DOUBLE(3)"), 0.0)
        assertEquals(13.0, value("AJOUT(3)"), 0.0)
        assertEquals(10.0, value("x"), 0.0)
        assertEquals(0.5, value("TRIGO(30)"), 1e-12)
        assertEquals(1.0, value("TRIGO(π/2)", context.copy(angleUnit = AngleUnit.RADIANS)), 1e-12)
        val nested = f("WRAP", "x", "DOUBLE(x)+AJOUT(x)")
        val ctx = context.copy(functions = library.save(nested))
        assertEquals(19.0, value("WRAP(3)", ctx), 0.0)
    }

    @Test fun commentsAndWhitespaceAreParsedWithoutChangingSource() {
        val source = "HT * (1 + // TVA\n TVA / 100)  "
        val ctx = context.copy(functions = library.save(ttc.copy(definition = source)))
        assertEquals(120.0, value("TTC(100,20)", ctx), 1e-10)
        assertEquals(source, ctx.functions.findByName("TTC")!!.definition)
        val invalid = ctx.copy(functions = library.save(ttc.copy(definition = "HT\nTVA")))
        error("TTC(1,2)", "Syntaxe incorrecte dans TTC", invalid)
    }

    @Test fun errorsAndCycles() {
        error("TTC(1)", "pas assez")
        error("TTC(1,2,3)", "trop de")
        error("INVERSE(0)", "Division par zéro dans INVERSE")
        error("TTC(1,)", "Nombre attendu")
        error("MISSING()", "Fonction inconnue")
        error("a", "Mémoire inconnue")
        error("UNKNOWN", "Variable inconnue")
        error("ANS", "Opération interdite")
        val forbidden = context.copy(functions = library.save(f("BAD", definition = "ANS()")))
        error("BAD()", "Opération interdite", forbidden)
        val missing = context.copy(functions = library.save(f("BAD", definition = "MISSING()")))
        error("BAD()", "Fonction inconnue : MISSING dans BAD", missing)
        val a = f("A", "N", "B(N)")
        val b = f("B", "N", "A(N)")
        error("A(1)", "Appel circulaire", context.copy(functions = FunctionLibrary(listOf(a, b))))
        error("A(1)", "Appel circulaire", context.copy(functions = FunctionLibrary(listOf(a.copy(definition = "A(N)")))))
        val deep = "(".repeat(150) + "1" + ")".repeat(150)
        error(deep, "Limite de calcul dépassée")
    }

    @Test fun dependencyAnalysisAndSafeRename() {
        val other = f("OTHER", "N", "TTC(N,20) + // TTC(N,1)\n TTC(N,10)")
        val similar = f("SIMILAR", "TTC2", "TTC2+1")
        val broken = f("BROKEN", definition = "TTC(")
        val lib = FunctionLibrary(listOf(ttc, other, similar, broken))
        val dependencies = ParsedFunctionDependencies(lib, context.copy(functions = lib))
        val analysis = dependencies.analyze(ttc.id)
        assertEquals(listOf("OTHER"), analysis.dependents.map { it.name })
        assertEquals(listOf("BROKEN"), analysis.uncertain.map { it.name })
        val renamed = dependencies.rename(ttc.copy(name = "NEW"), true)
        assertEquals("NEW(N,20) + // TTC(N,1)\n NEW(N,10)", renamed.findByName("OTHER")!!.definition)
        assertEquals("TTC(", renamed.findByName("BROKEN")!!.definition)
        assertEquals(ttc.id, renamed.findByName("NEW")!!.id)
        assertEquals(other.definition, dependencies.rename(ttc.copy(name = "NEW"), false).findByName("OTHER")!!.definition)
        assertEquals(3, lib.delete(ttc.id).functions.size)
    }

    @Test fun draftTestDoesNotModifyLibraryOrMemories() = runBlocking {
        val draft = ttc.copy(definition = "HT+TVA+x")
        val result = ScientificPersonalFunctionEvaluator().evaluate(draft, listOf(1.0, 2.0), context)
        assertEquals(13.0, result.getOrThrow(), 0.0)
        assertEquals(ttc, library.findByName("TTC"))
        assertEquals(CalculatorValue.Integer(10), context.memories['x'])
        assertTrue(ScientificPersonalFunctionEvaluator().evaluate(draft.copy(definition = "("), listOf(1.0, 2.0), context).isFailure)
    }

    @Test fun insertionAndContextualSignatures() {
        assertEquals("GOLDEN()" to 8, personalCallInsertion(golden))
        assertEquals("TTC(,)" to 4, personalCallInsertion(ttc))
        assertEquals("DISTANCE(,,,)" to 9, personalCallInsertion(functions[3]))
        assertEquals("TTC(HT, TVA)", contextualSignature("TTC(1,TTC(2,3))", 12, library))
        assertNull(contextualSignature("TTC(1,2)", 8, library))
        val cursor = ExpressionCursor("2+DISTANCE(,,,)", 11)
        assertEquals(2, cursor.left().offset)
        assertEquals("2+", cursor.backspace().text)
    }
}
