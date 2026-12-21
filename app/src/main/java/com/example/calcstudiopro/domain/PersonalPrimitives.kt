package com.example.calcstudiopro.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import kotlin.math.*

internal object PersonalPrimitives {
    val names = setOf("MOD", "QUOT", "FLOOR", "CEIL", "TRUNC", "ROUND", "GCD", "LCM",
        "ISINT", "ISPRIME", "COMB", "PERM", "ATAN2")

    fun evaluate(name: String, args: List<ScientificValue>, angle: AngleUnit, control: CalculationControl): ScientificValue {
        val arity = if (name in setOf("MOD", "QUOT", "GCD", "LCM", "COMB", "PERM", "ATAN2")) 2 else 1
        require(args.size == arity) { "$name : $arity paramètres attendus" }
        fun n(i: Int = 0) = args[i].number()
        fun integer(i: Int = 0): Long {
            val v = n(i)
            require(v % 1.0 == 0.0 && abs(v) <= 9007199254740991.0) { "$name : entier représentable requis" }
            return v.toLong()
        }
        fun number(v: Double): ScientificValue.Number {
            require(v.isFinite()) { "$name : dépassement de capacité" }
            return ScientificValue.Number(v)
        }
        fun big(v: Long) = BigInteger.valueOf(v)
        fun from(v: BigInteger) = number(v.toDouble())
        return when (name) {
            "FLOOR" -> number(floor(n()))
            "CEIL" -> number(ceil(n()))
            "TRUNC" -> number(if (n() < 0) ceil(n()) else floor(n()))
            "ROUND" -> number(BigDecimal.valueOf(n()).setScale(0, RoundingMode.HALF_UP).toDouble())
            "ISINT" -> ScientificValue.BooleanValue(n() % 1.0 == 0.0)
            "ATAN2" -> number(angle.fromRadians(atan2(n(), n(1))))
            "MOD", "QUOT" -> {
                val pair = EuclideanDivision.divide(integer(), integer(1))
                number(if (name == "MOD") pair.remainder.toDouble() else pair.quotient.toDouble())
            }
            "GCD", "LCM" -> {
                val a = big(integer()).abs()
                val b = big(integer(1)).abs()
                var x = a
                var y = b
                while (y.signum() != 0) {
                    control.step()
                    val r = x.mod(y); x = y; y = r
                }
                from(if (name == "GCD") x else if (x.signum() == 0) BigInteger.ZERO else a.divide(x).multiply(b))
            }
            "ISPRIME" -> {
                val value = integer()
                if (value < 2) return ScientificValue.BooleanValue(false)
                val m = big(value)
                if (m == BigInteger.valueOf(2)) return ScientificValue.BooleanValue(true)
                if (!m.testBit(0)) return ScientificValue.BooleanValue(false)
                val minus = m.subtract(BigInteger.ONE)
                val shifts = minus.lowestSetBit
                val exponent = minus.shiftRight(shifts)
                for (base in longArrayOf(2, 325, 9375, 28178, 450775, 9780504, 1795265022)) {
                    control.step()
                    val a = big(base).mod(m)
                    if (a.signum() == 0) continue
                    var power = exponent
                    var factor = a
                    var result = BigInteger.ONE
                    while (power.signum() != 0) {
                        control.step()
                        if (power.testBit(0)) result = result.multiply(factor).mod(m)
                        factor = factor.multiply(factor).mod(m)
                        power = power.shiftRight(1)
                    }
                    if (result == BigInteger.ONE || result == minus) continue
                    var passed = false
                    for (i in 1 until shifts) {
                        control.step()
                        result = result.multiply(result).mod(m)
                        if (result == minus) { passed = true; break }
                    }
                    if (!passed) return ScientificValue.BooleanValue(false)
                }
                ScientificValue.BooleanValue(true)
            }
            "COMB", "PERM" -> {
                val total = integer()
                val k = integer(1)
                require(k in 0..total) { "$name : 0 ≤ K ≤ N requis" }
                val count = if (name == "COMB") min(k, total - k) else k
                var result = BigInteger.ONE
                var i = 1L
                while (i <= count) {
                    control.step()
                    result = if (name == "COMB") result.multiply(big(total - count + i)).divide(big(i))
                        else result.multiply(big(total - i + 1))
                    require(result.bitLength() <= 1024) { "$name : dépassement de capacité" }
                    i++
                }
                from(result)
            }
            else -> error("Primitive inconnue")
        }
    }
}
