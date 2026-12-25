package com.example.calcstudiopro.domain

import org.apache.commons.numbers.complex.Complex
import kotlin.math.*

enum class NumericDomain { REAL, CPLX }
enum class ComplexForm { CARTESIAN, POLAR, EXPONENTIAL }

/** Finite Cartesian components, including the sign of zero. */
data class ComplexNumber(val re: Double, val im: Double) {
    init { require(re.isFinite() && im.isFinite()) { "Résultat non fini" } }
    internal fun backend(): Complex = Complex.ofCartesian(re, im)
    internal val isReal get() = im == 0.0
    internal val isZero get() = re == 0.0 && im == 0.0
    internal fun magnitude(): Double = backend().abs().also { require(it.isFinite()) { "Résultat non fini" } }
    internal fun argument(): Double {
        require(!isZero) { "Argument de zéro indéfini" }
        return backend().arg()
    }
    internal fun operation(other: ComplexNumber, op: String): ComplexNumber {
        val a = backend()
        val b = other.backend()
        val result = when (op) {
            "+" -> a.add(b)
            "-" -> a.subtract(b)
            "*" -> a.multiply(b)
            "/" -> { require(!other.isZero) { "Division par zéro" }; a.divide(b) }
            "^" -> {
                if (isZero) {
                    require(other.isReal && other.re >= 0.0) { "Puissance de zéro invalide" }
                    return ComplexNumber(if (other.re == 0.0) 1.0 else 0.0, 0.0)
                }
                if (other.isReal && other.re == floor(other.re) && abs(other.re) <= 2147483647.0)
                {
                    var exponent = other.re.toInt()
                    var factor = a
                    var product = Complex.ofCartesian(1.0, 0.0)
                    if (exponent < 0) { factor = product.divide(factor); exponent = -exponent }
                    while (exponent > 0) {
                        if (exponent and 1 != 0) product = product.multiply(factor)
                        exponent = exponent ushr 1
                        if (exponent > 0) factor = factor.multiply(factor)
                    }
                    product
                }
                else a.pow(b)
            }
            else -> error("Opération inconnue")
        }
        return from(result)
    }
    internal companion object {
        fun from(value: Complex) = ComplexNumber(value.real, value.imaginary)
    }
}

internal fun ScientificValue.complex(): ComplexNumber = when (this) {
    is ScientificValue.ComplexValue -> value
    else -> ComplexNumber(number(), 0.0)
}

internal fun numericOperation(a: ScientificValue, b: ScientificValue, op: String): ScientificValue {
    if (a is ScientificValue.ComplexValue || b is ScientificValue.ComplexValue)
        return ScientificValue.ComplexValue(a.complex().operation(b.complex(), op))
    val x = a.number()
    val y = b.number()
    val value = when (op) {
        "+" -> x + y
        "-" -> x - y
        "*" -> x * y
        "/" -> { require(y != 0.0) { "Division par zéro" }; x / y }
        "^" -> x.pow(y)
        else -> error("Opération inconnue")
    }
    return ScientificValue.Number(value).checked()
}

internal fun numericEqual(a: ScientificValue, b: ScientificValue): Boolean {
    val x = a.complex()
    val y = b.complex()
    return x.re == y.re && x.im == y.im
}

internal object ComplexFunctions {
    val names = setOf("CPLX", "POLAR", "RE", "IM", "ARG", "CONJ", "ABS")
    fun invoke(name: String, args: List<ScientificValue>, angle: AngleUnit): ScientificValue {
        fun real(i: Int) = args[i].number()
        fun cv(z: ComplexNumber): ScientificValue = ScientificValue.ComplexValue(z)
        fun n(x: Double): ScientificValue = ScientificValue.Number(x).checked()
        val expected = when (name) {
            "CPLX" -> "CPLX attend deux arguments : partie réelle et partie imaginaire"
            "POLAR" -> "POLAR attend deux arguments : module et angle"
            else -> "$name attend un argument complexe ou réel"
        }
        require(args.size == if (name == "CPLX" || name == "POLAR") 2 else 1) { expected }
        if (name == "CPLX") return cv(ComplexNumber(real(0), real(1)))
        if (name == "POLAR") {
            val r = real(0)
            require(r >= 0.0) { "Module négatif" }
            return cv(ComplexNumber.from(Complex.ofPolar(r, angle.toRadians(real(1)))))
        }
        val z = args[0].complex()
        return when (name) {
            "RE" -> n(z.re)
            "IM" -> n(z.im)
            "ARG" -> n(angle.fromRadians(z.argument()))
            "ABS" -> n(z.magnitude())
            "CONJ" -> cv(ComplexNumber(z.re, -z.im))
            else -> error("Fonction inconnue")
        }
    }

    fun scientific(name: String, z: ComplexNumber, angle: AngleUnit): ScientificValue {
        val trig = name in setOf("sin", "cos", "tan")
        val a = if (trig && angle == AngleUnit.DEGREES)
            ComplexNumber(z.re * PI / 180.0, z.im * PI / 180.0).backend() else z.backend()
        if (name == "ln" || name == "log") require(!z.isZero) { "Logarithme invalide" }
        val result = when (name) {
            "sqrt" -> a.sqrt()
            "ln" -> a.log()
            "log" -> a.log().divide(ln(10.0))
            "exp" -> a.exp()
            "sin" -> a.sin()
            "cos" -> a.cos()
            "tan" -> a.tan()
            "asin" -> a.asin()
            "acos" -> a.acos()
            "atan" -> a.atan()
            else -> error("Fonction inconnue")
        }
        val c = ComplexNumber.from(result)
        return ScientificValue.ComplexValue(if (name in setOf("asin", "acos", "atan") && angle == AngleUnit.DEGREES)
            ComplexNumber(c.re * 180.0 / PI, c.im * 180.0 / PI) else c)
    }
}
