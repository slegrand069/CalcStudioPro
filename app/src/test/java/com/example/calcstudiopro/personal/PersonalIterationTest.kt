package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class PersonalIterationTest {
    private val engine = CalculatorEngine()
    private fun function(name: String, definition: String, vararg params: String) =
        PersonalFunction(name, name, params.toList(), "", definition)
    private val context = PersonalFunctionEvaluationContext(
        FunctionLibrary(listOf(function("DOUBLE", "2*N", "N"))),
        mapOf('i' to CalculatorValue.Integer(99)), AngleUnit.DEGREES
    )
    private fun eval(text: String, ctx: PersonalFunctionEvaluationContext = context,
        control: CalculationControl = CalculationControl(ctx.budget)): ScientificValue =
        engine.evaluatePersonalTyped("", ctx, function("DRAFT", text), control = control).scalar
    private fun number(text: String, expected: Double) = assertEquals(text, expected, eval(text).number(), 1e-10)
    private fun bool(text: String, expected: Boolean) = assertEquals(text, ScientificValue.BooleanValue(expected), eval(text))
    private fun failure(text: String, message: String, control: CalculationControl = CalculationControl()) {
        val error = runCatching { eval(text, control = control) }.exceptionOrNull()
        assertNotNull(text, error)
        assertTrue("$text : ${error?.message}", error?.message?.contains(message) == true)
    }

    @Test fun sumsAndProducts() {
        listOf("SUM(i,1,100,i)" to 5050.0, "SUM(i,1,10,i^2)" to 385.0,
            "SUM(i,10,1,i)" to 55.0, "SUM(i,1,10,i,2)" to 25.0,
            "SUM(i,10,1,i,-2)" to 30.0, "SUM(i,3,3,i^2)" to 9.0,
            "SUM(i,-3,3,i)" to 0.0, "SUM(i,1,10,i>5)" to 5.0,
            "PROD(i,1,5,i)" to 120.0, "PROD(i,1,4,2*i)" to 384.0,
            "PROD(i,1,10,1+1/i)" to 11.0, "PROD(i,1,5,i,2)" to 15.0
        ).forEach { (text, value) -> number(text, value) }
        failure("PROD(i,0,1,1/i)", "Division par zéro")
    }

    @Test fun traversalValidationAndLimits() {
        failure("SUM(i,1,3,i,0)", "Pas incompatible")
        failure("SUM(i,1,3,i,-1)", "Pas incompatible")
        failure("SUM(i,3,1,i,1)", "Pas incompatible")
        failure("SUM(i,1.5,3,i)", "Borne")
        failure("SUM(i,1,3,i,0.5)", "Borne")
        failure("SUM(i,0,9007199254740992,i)", "Borne")
        number("SUM(i,9007199254740990,9007199254740991,1)", 2.0)
        number("SUM(i,3,3,1,-2)", 1.0)
        failure("SUM(i,1,10,i,0,1)", "SUM : nombre de paramètres incorrect")
    }

    @Test fun scopesAndAccumulator() {
        number("SUM(i,1,3,SUM(j,1,i,j))", 10.0)
        number("SUM(i,1,3,SUM(i,1,5,i))", 45.0)
        number("SUM(i,1,3,i+SUM(i,1,2,i)+i)", 21.0)
        number("SUM(i,1,3,DOUBLE(i))+i", 111.0)
        number("ITERATE(i,1,4,10,ACC*2+i)", 186.0)
        number("ITERATE(i,1,5,0,ACC+i)", 15.0)
        number("ITERATE(i,1,4,1,ACC*2)", 16.0)
        number("ITERATE(i,1,2,10,ACC+SUM(j,1,2,ACC))", 90.0)
        number("ITERATE(i,1,2,10,ACC+ITERATE(j,1,2,0,ACC+j)+ACC)", 49.0)
        number("SUM(i,1,2,SUM(i,1,i,i))", 4.0)
        val shadow = function("SHADOW", "SUM(i,1,2,i)+i", "i")
        val shadowContext = context.copy(functions = FunctionLibrary(listOf(shadow)))
        assertEquals(13.0, eval("SHADOW(10)", shadowContext).number(), 0.0)
        failure("ACC+1", "ACC hors de ITERATE")
        val bad = context.copy(functions = FunctionLibrary(listOf(function("LEAK", "i"))))
        assertEquals(198.0, eval("SUM(i,1,2,LEAK())", bad).number(), 0.0)
        val unknown = context.copy(functions = FunctionLibrary(listOf(function("LEAK", "j"))))
        assertTrue(runCatching { eval("SUM(j,1,2,LEAK())", unknown) }.isFailure)
    }

    @Test fun typedAccumulatorAndLazyBranches() {
        bool("ITERATE(i,1,10,TRUE,ACC AND i<8)", false)
        bool("ITERATE(i,1,2,0,IF(i=1,TRUE,ACC))", true)
        number("ITERATE(i,1,2,TRUE,IF(i=1,FALSE,ACC+4))", 4.0)
        number("IF(FALSE,SUM(i,1,1000000000,i),42)", 42.0)
        bool("FALSE AND ISPRIME(9007199254740991)", false)
        failure("IF(FALSE,SUM(i,1,2,1+),42)", "Syntaxe incorrecte")
    }

    @Test fun primitivesAndDomains() {
        listOf("FLOOR(-2.3)" to -3.0, "CEIL(-2.3)" to -2.0, "TRUNC(-2.3)" to -2.0,
            "ROUND(-2.5)" to -3.0, "ROUND(2.5)" to 3.0, "MOD(-7,3)" to 2.0,
            "QUOT(-7,3)" to -3.0, "MOD(-7,-3)" to 2.0, "QUOT(-7,-3)" to 3.0,
            "GCD(48,18)" to 6.0, "GCD(0,0)" to 0.0, "LCM(12,18)" to 36.0,
            "LCM(0,5)" to 0.0, "COMB(10,3)" to 120.0, "PERM(10,3)" to 720.0,
            "COMB(100,0)" to 1.0, "PERM(0,0)" to 1.0, "ATAN2(1,0)" to 90.0
        ).forEach { (text, value) -> number(text, value) }
        bool("ISINT(1.0000000000000002)", false)
        bool("ISINT(3)", true)
        bool("ISPRIME(-3)", false)
        bool("ISPRIME(2)", true)
        bool("ISPRIME(97)", true)
        bool("ISPRIME(341550071728321)", false)
        bool("SUM(i,1,10,ISPRIME(i))=4", true)
        assertEquals( Math.PI / 2, eval("ATAN2(1,0)", context.copy(angleUnit = AngleUnit.RADIANS)).number(), 1e-12)
        failure("MOD(1,0)", "Division par zéro")
        failure("GCD(1.5,2)", "entier représentable")
        failure("COMB(2,3)", "0 ≤ K")
        failure("PERM(1000,1000)", "dépassement de capacité")
    }

    @Test fun sharedBudgetsAndCancellation() {
        failure("SUM(i,1,4,SUM(j,1,4,j))", "Limite d’itérations", CalculationControl(CalculationBudget(10, 1000, 10)))
        failure("SUM(i,1,100,i)", "Limite de calcul", CalculationControl(CalculationBudget(1000, 10, 10)))
        failure("COMB(100,50)", "Limite de calcul", CalculationControl(CalculationBudget(1000, 5, 10)))
        failure("SUM(i,1,100,i)", "Calcul annulé", CalculationControl(cancelled = { true }))
        var time = 0L
        failure("SUM(i,1,10000,i)", "Durée maximale", CalculationControl(
            CalculationBudget(seconds = 1), now = { time += 1_000_000_000L; time }))
    }

    @Test fun cancellationInterruptsLongWork() {
        val started = CountDownLatch(1)
        val cancel = AtomicBoolean(false)
        var message: String? = null
        val worker = thread {
            val control = CalculationControl(CalculationBudget(10_000_000, 100_000_000, 120),
                cancelled = { started.countDown(); cancel.get() })
            message = runCatching { eval("SUM(i,1,10000000,i^2)", control = control) }.exceptionOrNull()?.message
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        cancel.set(true)
        worker.join(5000)
        assertFalse(worker.isAlive)
        assertTrue(message?.contains("Calcul annulé") == true)
    }

    @Test fun dependenciesAndReservedNames() {
        val target = function("DOUBLE", "2*N", "N")
        val source = function("SOURCE", "SUM(i,DOUBLE(1),3, // DOUBLE(0)\n DOUBLE(i))")
        val lib = FunctionLibrary(listOf(target, source))
        val deps = ParsedFunctionDependencies(lib, context.copy(functions = lib))
        assertEquals(listOf("SOURCE"), deps.analyze(target.id).dependents.map { it.name })
        assertEquals("SUM(i,NEW(1),3, // DOUBLE(0)\n NEW(i))",
            deps.rename(target.copy(name = "NEW"), true).findByName("SOURCE")!!.definition)
        for (name in algorithmReservedNames) {
            assertTrue(runCatching { FunctionLibrary().save(function(name, "1")) }.isFailure)
            assertTrue(runCatching { FunctionLibrary().save(function("F", "1", name)) }.isFailure)
        }
        assertTrue(runCatching { engine.evaluatePersonal("SUM(i,1,3,i)", context) }.isFailure)
        assertTrue(runCatching { engine.evaluatePersonal("FLOOR(2)", context) }.isFailure)
    }

    @Test fun compiledBodiesAreReusedAcrossIterations() {
        val ctx = context.copy(functions = FunctionLibrary(listOf(function("DOUBLE", "N*2", "N"))))
        assertEquals(110.0, eval("SUM(i,1,10,DOUBLE(i))", ctx).number(), 0.0)
        assertEquals(CalculatorValue.Integer(99), ctx.memories['i'])
    }

    @Test fun boundsAndInitializationAreEvaluatedOnce() {
        val control = CalculationControl()
        val result = eval("ITERATE(i,SUM(j,1,2,j),SUM(j,1,3,j),SUM(j,1,4,j),ACC+i,SUM(j,1,1,j))",
            control = control)
        assertEquals(28.0, result.number(), 0.0)
        assertEquals(14L, control.iterationsPerformed)
    }
}
