package com.example.calcstudiopro.personal

import com.example.calcstudiopro.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.system.measureNanoTime

/** Reproducible JVM measurements, emitted to the JUnit XML system-out. */
class IterationPerformanceTest {
    private val engine = CalculatorEngine()
    private val context = PersonalFunctionEvaluationContext(FunctionLibrary(), emptyMap(), AngleUnit.DEGREES)
    private fun evaluate(source: String, control: CalculationControl): Double =
        engine.evaluatePersonalTyped("", context, PersonalFunction("bench", "BENCH", emptyList(), "", source),
            control = control).scalar.number()

    @Test fun measurements() {
        println("FUNC04_ENV|${System.getProperty("os.name")}| ${System.getProperty("os.arch")}|Java ${System.getProperty("java.version")}|processors=${Runtime.getRuntime().availableProcessors()}")
        val budget = CalculationBudget(10_000_000, 100_000_000, 120)
        val templates = listOf("SUM(i,1,N,i)", "SUM(i,1,N,i^2)", "ITERATE(i,1,N,0,ACC+i)")
        for (template in templates) {
            repeat(2) { evaluate(template.replace("N", "1000"), CalculationControl(budget)) }
            for (n in listOf(1_000, 10_000, 100_000)) {
                var result = 0.0
                val control = CalculationControl(budget)
                val nanos = measureNanoTime { result = evaluate(template.replace("N", n.toString()), control) }
                assertTrue(result.isFinite())
                println("FUNC04_BENCH|$template|N=$n|iterations=${control.iterationsPerformed}|steps=${control.stepsPerformed}|ns=$nanos|result=$result|budget=OK")
            }
        }
        val nested = measureNanoTime {
            assertEquals(1_010_000.0, evaluate("SUM(i,1,100,SUM(j,1,100,i+j))", CalculationControl(budget)), 0.0)
        }
        println("FUNC04_BENCH|nested 100x100|iterations=10100|ns=$nested|budget=OK")
    }

    @Test fun cancellationLatency() {
        val started = CountDownLatch(1)
        val cancelled = AtomicBoolean(false)
        var error: String? = null
        val worker = thread {
            lateinit var control: CalculationControl
            control = CalculationControl(CalculationBudget(10_000_000, 100_000_000, 120),
                cancelled = {
                    if (control.iterationsPerformed >= 1000) started.countDown()
                    cancelled.get()
                })
            error = runCatching { evaluate("SUM(i,1,10000000,i^2)", control) }.exceptionOrNull()?.message
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val nanos = measureNanoTime { cancelled.set(true); worker.join(5000) }
        assertFalse(worker.isAlive)
        assertTrue(error?.contains("Calcul annulé") == true)
        println("FUNC04_BENCH|cancellation|ns=$nanos|status=cancelled")
    }
}
