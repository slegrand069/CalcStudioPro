package com.example.calcstudiopro.domain

import org.apache.commons.numbers.complex.Complex
import kotlin.math.*

data class RootDiagnostic(
    val value: ComplexNumber, val absoluteResidual: Double?, val normalizedResidual: Double,
    val displacement: Double, val estimatedMultiplicity: Int = 1, val dispersion: Double = 0.0,
    val exactZeroFactor: Boolean = false
)
data class PolynomialResult(
    val degree: Int, val roots: List<RootDiagnostic>, val passes: Int, val steps: Long,
    val status: String, val warnings: List<String> = emptyList()
) {
    val complete get() = status == "Convergé"
}

internal object ComplexRoots {
    val names = setOf("NROOTS", "UNITYROOTS", "POLYROOTS")
    fun invoke(name: String, args: List<ScientificValue>, control: CalculationControl): ScientificValue {
        require(args.size == if (name == "NROOTS") 2 else 1) { "$name : nombre d’arguments incorrect" }
        fun integer(v: ScientificValue): Int {
            val n = v.number()
            require(n >= 1 && n <= 10_000 && n == floor(n)) { "n entier de 1 à 10000 requis" }
            return n.toInt()
        }
        val roots = if (name == "POLYROOTS") {
            val list = (args[0] as? ScientificValue.ListValue)?.values ?: error("POLYROOTS attend une liste")
            val result = polynomial((0 until list.size).map { list.scalar(it).complex() }, control)
            control.recordRoots(result)
            require(result.complete) { "POLYROOTS : ${result.status}" }
            result.roots.map { it.value }
        } else nth(if (name == "UNITYROOTS") ComplexNumber(1.0, 0.0) else args[0].complex(),
            integer(args.last()), control)
        var list = NumericList.EMPTY
        roots.forEach { list = list.appended(ScientificValue.ComplexValue(it), control) }
        return ScientificValue.ListValue(list)
    }
    private fun c(re: Double, im: Double = 0.0) = Complex.ofCartesian(re, im)
    fun nth(z: ComplexNumber, n: Int, control: CalculationControl): List<ComplexNumber> {
        require(n in 1..10_000) { "n doit être compris entre 1 et 10000" }
        if (n == 1) { control.iteration(); return listOf(z) }
        val m = max(abs(z.re), abs(z.im))
        val logRadius = if (m == 0.0) Double.NEGATIVE_INFINITY else ln(m) + ln(hypot(z.re / m, z.im / m))
        val radius = if (z.isZero) 0.0 else exp(logRadius / n)
        val theta = if (z.isZero) 0.0 else z.argument()
        return List(n) { k ->
            control.iteration()
            val angle = (theta + 2 * PI * k) / n
            ComplexNumber(radius * cos(angle), radius * sin(angle))
        }
    }

    /** Simultaneous Aberth corrections on a logarithmically scaled monic polynomial. */
    fun polynomial(input: List<ComplexNumber>, control: CalculationControl, maxPasses: Int = 600): PolynomialResult {
        require(input.isNotEmpty()) { "Liste de coefficients vide" }
        require(maxPasses >= 0)
        val start = control.stepsPerformed
        val first = input.indexOfFirst { !it.isZero }
        require(first >= 0) { "Polynôme nul : une infinité de solutions" }
        val coefficients = input.drop(first)
        val degree = coefficients.size - 1
        require(degree <= 20) { "Degré maximal 20" }
        if (degree == 0) return PolynomialResult(0, emptyList(), 0, 0, "Convergé")
        val zeroCount = coefficients.reversed().takeWhile { it.isZero }.size
        val active = coefficients.dropLast(zeroCount)
        val n = active.size - 1
        val zero = RootDiagnostic(ComplexNumber(0.0, 0.0), 0.0, 0.0, 0.0, zeroCount.coerceAtLeast(1), exactZeroFactor = true)
        if (n == 0) return PolynomialResult(degree, List(zeroCount) { zero }, 0, 0, "Convergé")
        fun logAbs(z: ComplexNumber): Double {
            val m = max(abs(z.re), abs(z.im))
            return if (m == 0.0) Double.NEGATIVE_INFINITY else ln(m) + ln(hypot(z.re / m, z.im / m))
        }
        val leadLog = logAbs(active[0])
        val leadArg = active[0].argument()
        val scaleLog = (1..n).filter { !active[it].isZero }.maxOf { (logAbs(active[it]) - leadLog) / it }
        require(scaleLog in -700.0..700.0) { "Échelle polynomiale hors limites" }
        val scale = exp(scaleLog)
        val a = active.mapIndexed { i, z ->
            if (i == 0) c(1.0) else if (z.isZero) c(0.0) else {
                val magnitude = exp(logAbs(z) - leadLog - i * scaleLog)
                val phase = z.argument() - leadArg
                c(magnitude * cos(phase), magnitude * sin(phase))
            }
        }
        fun evaluate(z: Complex): Triple<Complex, Complex, Double> {
            var p = a[0]
            var d = c(0.0)
            var bound = 1.0
            val r = z.abs()
            for (i in 1..n) {
                control.step()
                d = d.multiply(z).add(p)
                p = p.multiply(z).add(a[i])
                bound = bound * r + a[i].abs()
            }
            return Triple(p, d, bound)
        }
        var roots = Array(n) { k ->
            val theta = 2 * PI * (k + 0.37) / n
            c(1.15 * cos(theta), 1.15 * sin(theta))
        }
        val moves = DoubleArray(n) { Double.POSITIVE_INFINITY }
        var passes = 0
        var converged = false
        var retries = 0
        while (passes < maxPasses) {
            control.iteration()
            passes++
            val next = roots.copyOf()
            for (i in 0 until n) {
                val z = roots[i]
                val (p, derivative, _) = evaluate(z)
                if (p.abs() == 0.0) { moves[i] = 0.0; continue }
                var repulsion = c(0.0)
                for (j in 0 until n) if (j != i) {
                    control.step()
                    var delta = z.subtract(roots[j])
                    if (delta.abs() < 1e-16) delta = c(1e-16, 1e-16 * (i + 1))
                    repulsion = repulsion.add(c(1.0).divide(delta))
                }
                val denominator = derivative.subtract(p.multiply(repulsion))
                val correction = if (denominator.abs() == 0.0) c(1e-12, 1e-12) else p.divide(denominator)
                val candidate = z.subtract(correction)
                if (!candidate.real.isFinite() || !candidate.imaginary.isFinite())
                    return PolynomialResult(degree, emptyList(), passes, control.stepsPerformed - start, "Non fini",
                        listOf("Reprise nécessaire, échelle ou conditionnement défavorable"))
                next[i] = candidate
                moves[i] = correction.abs()
            }
            roots = next
            converged = roots.indices.all { i ->
                val (p, _, bound) = evaluate(roots[i])
                p.abs() <= 2e-13 * bound && moves[i] <= 2e-7 * (1 + roots[i].abs())
            }
            if (converged) break
            if (passes % 180 == 0 && retries < 2 && passes < maxPasses) {
                retries++
                roots = Array(n) { k ->
                    val theta = 2 * PI * (k + 0.37 + retries * 0.21) / n
                    c(1.15 * cos(theta), 1.15 * sin(theta))
                }
            }
        }
        fun finiteExp(log: Double): Double? = when {
            log == Double.NEGATIVE_INFINITY -> 0.0
            log > ln(Double.MAX_VALUE) || !log.isFinite() -> null
            else -> exp(log)
        }
        val diagnostics = roots.mapIndexed { i, z ->
            val value = ComplexNumber(z.real * scale, z.imaginary * scale)
            val (p, _, bound) = evaluate(z)
            val residual = p.abs()
            RootDiagnostic(value, finiteExp(ln(residual) + leadLog + n * scaleLog +
                zeroCount * ln(max(value.magnitude(), Double.MIN_VALUE))),
                if (bound == 0.0) 0.0 else residual / bound, moves[i] * scale)
        }.toMutableList()
        diagnostics.addAll(List(zeroCount) { zero })
        val clustered = diagnostics.map { d ->
            if (d.exactZeroFactor) d else {
                val neighbors = diagnostics.filter { !it.exactZeroFactor &&
                    hypot(it.value.re - d.value.re, it.value.im - d.value.im) <= 1e-4 * max(scale, d.value.magnitude()) }
                d.copy(estimatedMultiplicity = neighbors.size, dispersion = neighbors.maxOfOrNull {
                    hypot(it.value.re - d.value.re, it.value.im - d.value.im)
                } ?: 0.0)
            }
        }.sortedWith(compareBy<RootDiagnostic> { it.value.re }.thenBy { it.value.im })
        val warnings = buildList {
            if (retries > 0) add("$retries reprise(s) de l’initialisation")
            if (clustered.any { !it.exactZeroFactor && it.estimatedMultiplicity > 1 })
                add("Racines proches : multiplicité estimée, position potentiellement mal conditionnée")
            if (!converged) add("Critères de convergence non atteints")
        }
        return PolynomialResult(degree, clustered, passes, control.stepsPerformed - start,
            if (converged) "Convergé" else "Limite de passes", warnings)
    }
}
