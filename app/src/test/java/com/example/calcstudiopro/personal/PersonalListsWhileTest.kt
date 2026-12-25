package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.domain.*
import org.junit.Assert.*
import org.junit.Test

class PersonalListsWhileTest {
    private val engine = CalculatorEngine()
    private fun function(name: String, source: String, vararg params: String) =
        PersonalFunction(name, name, params.toList(), "", source)
    private val context = PersonalFunctionEvaluationContext(FunctionLibrary(), mapOf('x' to CalculatorValue.Decimal(90.0)), AngleUnit.DEGREES)
    private fun eval(source: String, ctx: PersonalFunctionEvaluationContext = context,
        control: CalculationControl = CalculationControl(ctx.budget)) =
        engine.evaluatePersonalTyped("", ctx, function("DRAFT", source), control = control).scalar
    private fun values(source: String, ctx: PersonalFunctionEvaluationContext = context) =
        (eval(source, ctx) as ScientificValue.ListValue).values
    private fun number(source: String, expected: Double) = assertEquals(source, expected, eval(source).number(), 0.0)
    private fun failure(source: String, message: String, control: CalculationControl = CalculationControl()) {
        val error = runCatching { eval(source, control = control) }.exceptionOrNull()
        assertNotNull(source, error)
        assertTrue("$source : ${error?.message}", error?.message?.contains(message) == true)
    }

    @Test fun listOperationsAndStrictTypes() {
        assertEquals(emptyList<Double>(), values("LIST()"))
        assertEquals(listOf(3.0, 1.0, 3.0), values("LIST(3,1,3)"))
        assertEquals(listOf(1.0, 2.0), values("APPEND(LIST(1),2)"))
        number("GET(LIST(10,20),1)", 10.0)
        number("GET(LIST(10,20),2)", 20.0)
        number("SIZE(LIST())", 0.0)
        failure("LIST(TRUE)", "élément numérique")
        failure("LIST(LIST())", "élément numérique")
        failure("APPEND(LIST(),LIST())", "élément numérique")
        failure("APPEND(1,2)", "liste attendue")
        failure("GET(LIST(),1)", "indice entier hors limites")
        failure("GET(LIST(1),0)", "indice entier hors limites")
        failure("GET(LIST(1),1.5)", "indice entier hors limites")
        failure("GET(LIST(1),2)", "indice entier hors limites")
        failure("GET(LIST(1),TRUE)", "élément numérique")
        failure("LIST(1)+2", "scalaire requis")
        failure("IF(LIST(),1,2)", "scalaire requis")
        failure("SUM(i,1,2,LIST(i))", "scalaire requis")
        failure("SIZE(1)", "liste attendue")
        failure("GET(LIST(1))", "2 paramètres")
    }

    @Test fun immutableBindingsAndLexicalScopes() {
        number("LET(x,3,x+x)+x", 96.0)
        number("LET(x,3,LET(x,x+1,x)+x)", 7.0)
        number("LET(x,4,LET(y,x*2,x+y))", 12.0)
        number("LET(L,LIST(1),SIZE(APPEND(L,2))+SIZE(L))", 3.0)
        number("LET(x,4,SUM(x,1,3,x)+x)", 10.0)
        number("SUM(x,1,2,LET(x,10,x)+x)", 23.0)
        failure("LET(ACC,1,2)", "réservé")
        failure("LET(LIST,1,2)", "réservé")
        failure("LET(z,1,z)+z", "Mémoire inconnue")
        failure("LET(x,1,2,3)", "Syntaxe incorrecte")
        val ctx = context.copy(functions = FunctionLibrary(listOf(function("READ", "x"))))
        assertEquals(90.0, eval("LET(x,4,READ())", ctx).number(), 0.0)
    }

    @Test fun lazyBranchesAndListAccumulator() {
        assertEquals(listOf(2.0), values("IF(TRUE,LIST(2),LIST(1/0))"))
        assertEquals(listOf(1.0,2.0,3.0), values("ITERATE(i,1,3,LIST(),APPEND(ACC,i))"))
        number("ITERATE(i,1,2,LIST(10),IF(i=1,SIZE(ACC),ACC+1))", 2.0)
        number("IF(FALSE,WHILE(0,TRUE,ACC),42)", 42.0)
        failure("IF(FALSE,LET(x,1,1+),42)", "Syntaxe incorrecte")
        failure("IF(FALSE,WHILE(1,TRUE,1+),42)", "Syntaxe incorrecte")
    }

    @Test fun collectTraversesAndSkipsExpression() {
        assertEquals(listOf(1.0,4.0,9.0), values("COLLECT(i,1,3,i^2)"))
        assertEquals(listOf(5.0,3.0,1.0), values("COLLECT(i,5,1,i,TRUE,-2)"))
        assertEquals(emptyList<Double>(), values("COLLECT(i,1,5,1/0,FALSE)"))
        assertEquals(listOf(1.0), values("COLLECT(i,0,1,1/i,i!=0)"))
        number("LET(i,30,SIZE(COLLECT(i,1,3,i))+i)", 33.0)
        failure("COLLECT(i,1,3,LIST(i))", "élément numérique")
        failure("COLLECT(i,1,3,i,TRUE,0)", "Pas incompatible")
        failure("COLLECT(i,1,3,i,LIST())", "scalaire requis")
    }

    @Test fun referencePrimesAndRoots() {
        val primes = listOf(101,103,107,109,113,127,131,137,139,149,151,157,163,167,173,179,181,191,193,197,199).map(Int::toDouble)
        assertEquals(primes, values("COLLECT(i,100,200,i,ISPRIME(i))"))
        assertEquals(primes, values("ITERATE(i,100,200,LIST(),IF(SUM(j,2,FLOOR(sqrt(i)),IF(MOD(i,j)=0,1,0))=0,APPEND(ACC,i),ACC))"))
        val roots = function("ROOTS", "LET(d,b^2-4*a*c,IF(d<0,LIST(),IF(d=0,LIST(-b/(2*a)),LIST((-b-sqrt(d))/(2*a),(-b+sqrt(d))/(2*a)))))", "a", "b", "c")
        val ctx = context.copy(functions = FunctionLibrary(listOf(roots)))
        assertEquals(listOf(1.0,2.0), values("ROOTS(1,-3,2)", ctx))
        assertEquals(listOf(1.0), values("ROOTS(1,-2,1)", ctx))
        assertEquals(emptyList<Double>(), values("ROOTS(1,0,1)", ctx))
    }

    @Test fun composedArgumentsAndDraftTest() {
        val size = function("COUNT", "SIZE(L)", "L")
        val ctx = context.copy(functions = FunctionLibrary(listOf(size)))
        assertEquals(2.0, eval("COUNT(LIST(2,3))", ctx).number(), 0.0)
        val list = engine.evaluatePersonalTyped("LIST(2,3)", ctx).scalar
        val tested = ScientificPersonalFunctionEvaluator().evaluateTyped(size, emptyList(), ctx, typedArguments = listOf(list)).getOrThrow()
        assertEquals(2.0, tested.number(), 0.0)
        assertTrue(calculationPlan("COUNT(LIST(2,3))", ctx.functions as FunctionLibrary).explicit)
        assertTrue(calculationPlan("LIST(1)", FunctionLibrary()).explicit)
    }

    @Test fun whilePreconditionAndNestedAccumulators() {
        number("WHILE(7,FALSE,1/0)", 7.0)
        number("WHILE(1,ACC<100,ACC*2)", 128.0)
        number("LET(limit,5,WHILE(0,ACC<limit,ACC+1))", 5.0)
        assertEquals(listOf(1.0,2.0,3.0,4.0,5.0), values("WHILE(LIST(),SIZE(ACC)<5,APPEND(ACC,SIZE(ACC)+1))"))
        assertEquals(emptyList<Double>(), values("WHILE(LIST(),FALSE,APPEND(ACC,1))"))
        number("ITERATE(i,1,2,10,WHILE(ACC,ACC<12,ACC+1))", 12.0)
        number("WHILE(0,ACC<10,ACC+WHILE(0,ACC<2,ACC+1))", 10.0)
        number("WHILE(0,ACC<6,ACC+SUM(j,1,2,1))", 6.0)
        failure("WHILE(TRUE,FALSE,ACC)", "accumulateur numérique ou liste")
        failure("WHILE(0,ACC<2,TRUE)", "accumulateur numérique ou liste")
        failure("WHILE(0,LIST(),ACC)", "scalaire requis")
        failure("WHILE(0,FALSE,ACC)+ACC", "ACC hors")
    }

    @Test fun budgetsCancellationAndSize() {
        failure("WHILE(0,TRUE,ACC)", "itérations", CalculationControl(CalculationBudget(iterations = 20)))
        failure("WHILE(0,TRUE,ACC+1)", "annulé", CalculationControl(cancelled = { true }))
        val control = CalculationControl()
        assertEquals(3.0, eval("WHILE(0,ACC<3,ACC+1)", control = control).number(), 0.0)
        assertEquals(3L, control.iterationsPerformed)
        val emptyControl = CalculationControl()
        eval("WHILE(0,FALSE,1/0)", control = emptyControl)
        assertEquals(0L, emptyControl.iterationsPerformed)
        assertEquals(10_000, values("COLLECT(i,1,10000,i)").size)
        failure("COLLECT(i,1,10001,i)", "Taille maximale")
        failure("ITERATE(i,1,100,0,SIZE(COLLECT(j,1,1000,j)))", "Budget mémoire")
    }

    @Test fun dependenciesReservedNamesAndColoring() {
        val old = function("OLD", "1")
        val dependent = function("USES", "LET(x,OLD(),WHILE(0,ACC<OLD(),ACC+1))+OLD() // OLD()")
        val lib = FunctionLibrary(listOf(old, dependent))
        val deps = ParsedFunctionDependencies(lib, context.copy(functions = lib))
        assertEquals(listOf("USES"), deps.analyze(old.id).dependents.map { it.name })
        val renamed = deps.rename(old.copy(name = "NEW"), true).findByName("USES")!!.definition
        assertEquals("LET(x,NEW(),WHILE(0,ACC<NEW(),ACC+1))+NEW() // OLD()", renamed)
        for (name in listOf("LIST","APPEND","GET","SIZE","LET","COLLECT","WHILE")) {
            assertTrue(runCatching { FunctionLibrary().save(function(name,"1")) }.isFailure)
        }
        val source = "LET(x,1,x)+x // WHILE()"
        val spans = personalSyntaxSpans(source, emptyList())
        assertTrue(spans.any { it.start == 4 && it.kind == SyntaxKind.LOCAL })
        assertTrue(spans.any { it.start == 8 && it.kind == SyntaxKind.LOCAL })
        assertFalse(spans.any { it.start == 11 && it.kind == SyntaxKind.LOCAL })
        assertTrue(spans.any { it.kind == SyntaxKind.COMMENT })
    }

    @Test fun initializersAreEvaluatedOnceAndShareTheBudget() {
        val control = CalculationControl()
        assertEquals(30.0, eval("LET(v,SUM(i,1,5,i),v+v)", control = control).number(), 0.0)
        assertEquals(5L, control.iterationsPerformed)
        val whileControl = CalculationControl()
        assertEquals(6.0, eval("WHILE(SUM(i,1,3,i),FALSE,ACC)", control = whileControl).number(), 0.0)
        assertEquals(3L, whileControl.iterationsPerformed)
        val shared = CalculationControl(CalculationBudget(iterations = 10))
        val args = engine.evaluatePersonalTyped("", context, function("ARG", "COLLECT(i,1,6,i)"), control = shared).scalar
        val f = function("NEXT", "WHILE(SIZE(L),ACC<20,ACC+1)", "L")
        val result = ScientificPersonalFunctionEvaluator().evaluateTyped(f, emptyList(), context, shared, listOf(args))
        assertTrue(result.exceptionOrNull()?.message?.contains("itérations") == true)
    }

    @Test fun persistentAppendsPreserveSnapshotsAcrossEveryBranch() {
        val control = CalculationControl()
        var current = NumericList.EMPTY
        val snapshots = mutableListOf<NumericList>()
        repeat(257) { index -> snapshots.add(current); current = current.appended(index.toDouble(), control) }
        snapshots.forEachIndexed { count, snapshot ->
            assertEquals(count, snapshot.size)
            snapshot.forEachIndexed { index, value -> assertEquals(index.toDouble(), value, 0.0) }
        }
        assertEquals(256.0, current[256], 0.0)
    }

    @Test fun whileCancellationDuringExecutionAndTimeLimit() {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val entered = java.util.concurrent.CountDownLatch(1)
        val control = CalculationControl(CalculationBudget(10_000_000,100_000_000,120), cancelled = {
            entered.countDown()
            cancelled.get()
        })
        var error: Throwable? = null
        val worker = kotlin.concurrent.thread {
            error = runCatching { eval("WHILE(0,TRUE,ACC+1)", control = control) }.exceptionOrNull()
        }
        assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS))
        cancelled.set(true)
        worker.join(5_000)
        assertFalse(worker.isAlive)
        assertTrue(error?.message?.contains("annulé") == true)
        var clock = 0L
        failure("WHILE(0,TRUE,ACC+1)", "Durée maximale", CalculationControl(now = { clock.also { clock += 10_000_000_000L } }))
    }

    @Test fun nonFiniteValuesAndLazyLogicalConditions() {
        failure("LIST(exp(1000))", "Résultat non fini")
        failure("WHILE(1,ACC<3,exp(1000))", "Résultat non fini")
        number("WHILE(3,FALSE AND GET(LIST(),1)>0,1/0)", 3.0)
        number("SIZE(IF(TRUE,LIST(),WHILE(0,TRUE,ACC)))", 0.0)
        assertEquals(listOf(2.0), values("COLLECT(i,1,3,WHILE(i,ACC<2,ACC+1),i=2)"))
    }

    @Test fun previewsAndLongListMeasurements() {
        assertEquals("LIST() · 0 élément", listPreview(emptyList()))
        assertEquals("[0.5 ; 1.5] · 2 éléments", listPreview(listOf(0.5, 1.5)))
        assertEquals("[1 ; 2 ; 3 ; 4 ; …] · 5 éléments", listPreview(listOf(1.0,2.0,3.0,4.0,5.0)))
        repeat(2) { values("COLLECT(i,1,100,i)") }
        for (size in listOf(1_000,10_000)) {
            for (source in listOf("COLLECT(i,1,$size,i)", "WHILE(LIST(),SIZE(ACC)<$size,APPEND(ACC,SIZE(ACC)+1))")) {
                val start = System.nanoTime()
                val result = values(source)
                val elapsed = (System.nanoTime() - start) / 1_000_000.0
                assertEquals(size, result.size)
                assertEquals(size.toDouble(), result[size - 1], 0.0)
                result.forEachIndexed { index, value -> assertEquals((index + 1).toDouble(), value, 0.0) }
                println("FUNC-LISTES-WHILE $source : $elapsed ms (compilation + évaluation JVM)")
            }
        }
    }
}
