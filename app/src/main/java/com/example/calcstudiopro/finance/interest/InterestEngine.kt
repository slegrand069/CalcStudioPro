package com.example.calcstudiopro.finance.interest

import com.example.calcstudiopro.finance.*
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.*

private val zero = BigDecimal.ZERO
private val one = BigDecimal.ONE
private val mc = interestPrecision

internal fun snapInterestPeriod(count: BigDecimal): BigDecimal {
    val nearest = count.setScale(0, RoundingMode.HALF_UP)
    val tolerance = maxOf(BigDecimal("1e-30"), count.abs().multiply(BigDecimal("1e-32")))
    return if (nearest.signum() > 0 && (count - nearest).abs() <= tolerance) nearest else count
}

private fun Double.decimal(): BigDecimal =
    if (isFinite()) BigDecimal.valueOf(this) else throw ArithmeticException("non-finite")

private fun BigDecimal.checkedDouble(): Double =
    toDouble().also { if (!it.isFinite() || it == 0.0 && signum() != 0) throw ArithmeticException("double range") }

private fun admissibleLog(rate: BigDecimal): Double {
    val base = one + rate
    require(base.signum() > 0)
    return if (rate < BigDecimal("-0.5")) ln(base.checkedDouble()) else ln1p(rate.checkedDouble())
}

private fun rateFromLog(log: Double): BigDecimal =
    if (log < -20) {
        val base = exp(log)
        if (base == 0.0) throw ArithmeticException("exponential range")
        base.decimal() - one
    } else expm1(log).decimal()

internal class CompoundRate private constructor(
    private val periods: Int,
    private val logBase: Double,
    private val periodicRate: BigDecimal,
    private val periodicBase: BigDecimal = one + periodicRate
) {
    private val annualLog get() = logBase * maxOf(periods, 1)
    private val annualPeriods get() = maxOf(periods, 1)

    fun rate(effective: Boolean): BigDecimal = when {
        effective -> rateFromLog(annualLog)
        periods == 0 -> periodicRate
        else -> periodicRate.multiply(periods.toBigDecimal(), mc)
    }

    private fun split(time: BigDecimal): Pair<BigDecimal, BigDecimal> {
        val count = time.multiply(annualPeriods.toBigDecimal(), mc)
        val adjusted = snapInterestPeriod(count)
        val whole = adjusted.setScale(0, RoundingMode.FLOOR)
        return whole to (adjusted - whole)
    }

    fun delta(time: BigDecimal, prorata: Boolean): Pair<BigDecimal, BigDecimal> {
        if (time.signum() == 0 || logBase == 0.0) return one to zero
        val (whole, fraction) = split(time)
        if (periods != 0 && fraction.signum() == 0 && whole <= BigDecimal("10000")) {
            val factor = periodicBase.pow(whole.intValueExact(), mc)
            val difference = factor - one
            val delta = if (difference.abs() < BigDecimal("1e-8")) rateFromLog(logBase * whole.checkedDouble()) else difference
            return factor to delta
        }
        val logFactor = if (!prorata || periods == 0) annualLog * time.checkedDouble()
        else {
            val fractionalLog = if (periodicRate < BigDecimal("-0.5"))
                ln(((one - fraction) + fraction.multiply(periodicBase, mc)).checkedDouble())
            else admissibleLog(fraction.multiply(periodicRate, mc))
            logBase * whole.checkedDouble() + fractionalLog
        }
        if (logFactor == 0.0) throw ArithmeticException("underflow")
        val factor = exp(logFactor)
        if (factor == 0.0 || !factor.isFinite()) throw ArithmeticException("exponential range")
        return factor.decimal() to rateFromLog(logFactor)
    }

    fun solveTime(logRatio: Double, prorata: Boolean): BigDecimal {
        val index = logRatio / logBase
        if (!index.isFinite()) throw ArithmeticException("duration range")
        if (!prorata || periods == 0 || index < 0) return (index / annualPeriods).decimal()
        val nearest = round(index)
        val adjusted = if (abs(index - nearest) <= 8 * Math.ulp(index) && nearest > 0) nearest else index
        val whole = floor(adjusted)
        val fraction = if (adjusted == whole) 0.0 else expm1(logRatio - whole * logBase) / periodicRate.checkedDouble()
        if (fraction !in -1e-8..1.00000001) throw ArithmeticException("period boundary")
        return (whole.decimal() + fraction.coerceIn(0.0, 1.0).decimal()).divide(annualPeriods.toBigDecimal(), mc)
    }

    companion object {
        fun from(rate: BigDecimal, options: InterestOptions): CompoundRate {
            val periods = options.frequency.periods(options.days)
            if (periods == 0) {
                val force = if (options.effective) admissibleLog(rate).decimal() else rate
                return CompoundRate(0, force.checkedDouble(), force)
            }
            if (options.effective) {
                val log = admissibleLog(rate) / periods
                return CompoundRate(periods, log, rateFromLog(log))
            }
            val count = periods.toBigDecimal()
            val q = rate.divide(count, mc)
            val base = (count + rate).divide(count, mc)
            require(base.signum() > 0)
            val log = if (q < BigDecimal("-0.5")) ln(base.checkedDouble()) else ln1p(q.checkedDouble())
            return CompoundRate(periods, log, q, base)
        }

        fun solve(logRatio: Double, time: BigDecimal, options: InterestOptions): CompoundRate {
            val m = options.frequency.periods(options.days)
            if (m == 0) {
                val force = (logRatio / time.checkedDouble()).decimal()
                return CompoundRate(0, force.checkedDouble(), force)
            }
            val count = time.multiply(m.toBigDecimal(), mc).checkedDouble()
            val nearest = round(count)
            val adjusted = if (nearest > 0 && abs(count - nearest) <= 8 * Math.ulp(count)) nearest else count
            val n = floor(adjusted)
            val f = adjusted - n
            val x = when {
                !options.prorata || f == 0.0 -> logRatio / adjusted
                n == 0.0 -> admissibleLog((expm1(logRatio) / f).decimal())
                else -> solveProrata(logRatio, n, f)
            }
            return CompoundRate(m, x, rateFromLog(x))
        }

        private fun solveProrata(target: Double, n: Double, f: Double): Double {
            fun residual(x: Double): Double {
                val adjustment = if (x > 40.0) x + ln(f + (1 - f) * exp(-x)) else ln1p(f * expm1(x))
                return n * x + adjustment - target
            }
            var lower = minOf(target / n, 0.0)
            var upper = maxOf(target / n, 0.0)
            repeat(180) {
                val mid = lower / 2 + upper / 2
                val error = residual(mid)
                if (error == 0.0 || mid == lower || mid == upper) return mid
                if (error < 0) lower = mid else upper = mid
            }
            return lower / 2 + upper / 2
        }
    }
}

internal data class InterestEvolution(
    val initial: BigDecimal,
    val annualRate: BigDecimal,
    val years: BigDecimal,
    val options: InterestOptions,
    val endpoint: InterestEndpoint? = null
) {
    private val compound = if (options.simple) null else CompoundRate.from(annualRate, options)

    fun evolutionAt(year: BigDecimal): Pair<BigDecimal, BigDecimal> {
        endpoint?.takeIf { it.years.compareTo(year) == 0 }?.let { return it.capital to it.gain }
        val (factor, delta) = compound?.delta(year, options.prorata)
            ?: annualRate.multiply(year, mc).let { (one + it) to it }
        require(factor.signum() >= 0)
        return capitalAndGain(initial, factor, delta, compound != null)
    }

    companion object {
        fun from(calculation: FinanceCalculation): InterestEvolution {
            val options = InterestOptions.read(calculation.inputs.options)
            fun value(id: String) = (calculation.inputs.values[id] ?: calculation.result.values.getValue(id)).number
            val years = value(TIME).divide(options.durationMultiplier, mc)
            return InterestEvolution(value(INITIAL), value(RATE).movePointLeft(2), years, options,
                InterestEndpoint(years, value(FINAL), value(GAIN)))
        }
    }
}

internal data class InterestEndpoint(val years: BigDecimal, val capital: BigDecimal, val gain: BigDecimal)

private fun capitalAndGain(
    initial: BigDecimal, factor: BigDecimal, delta: BigDecimal, compounded: Boolean
): Pair<BigDecimal, BigDecimal> {
    val capital = if (compounded && delta < BigDecimal("-0.5")) initial.multiply(factor, mc)
    else initial + initial.multiply(delta, mc)
    return capital to (capital - initial)
}

internal object InterestEngine : FinanceEngine {
    override fun calculate(inputs: FinanceInputs): FinanceResult = try {
        solve(inputs)
    } catch (_: ArithmeticException) {
        explained(FinanceResult.NumericalLimit, "La valeur dépasse la précision disponible pour ce calcul.")
    }

    private fun solve(inputs: FinanceInputs): FinanceResult {
        val options = InterestOptions.read(inputs.options)
        val unknown = inputs.unknownId ?: return FinanceResult.Incomplete
        val required = when (unknown) {
            INITIAL -> listOf(FINAL, RATE, TIME)
            FINAL, GAIN -> listOf(INITIAL, RATE, TIME)
            RATE -> listOf(INITIAL, FINAL, TIME)
            TIME -> listOf(INITIAL, FINAL, RATE)
            else -> return FinanceResult.Incomplete
        }
        val values = required.associateWith { id -> inputs.values[id]?.number ?: return FinanceResult.Incomplete }
        if (values.values.any { it.precision() > 1000 || abs(it.precision().toLong() - it.scale()) > 1000 }) {
            throw ArithmeticException("decimal range")
        }
        for (id in listOf(INITIAL, FINAL, TIME)) {
            if (values[id]?.signum() == -1) return invalid(id, "Saisissez une valeur positive ou nulle.")
        }
        var initial = values[INITIAL]
        var final = values[FINAL]
        var rate = values[RATE]?.movePointLeft(2)
        var time = values[TIME]?.divide(options.durationMultiplier, mc)
        var compound = if (!options.simple && rate != null) {
            try { CompoundRate.from(rate, options) }
            catch (_: IllegalArgumentException) { return invalid(RATE, "Le facteur de capitalisation doit être strictement positif.") }
        } else null

        if (unknown == RATE || unknown == TIME) {
            val start = requireNotNull(initial)
            val end = requireNotNull(final)
            val equal = start.compareTo(end) == 0
            if (start.signum() == 0 || time?.signum() == 0 || rate?.signum() == 0) {
                val reason = when {
                    start.signum() == 0 -> "le capital initial est nul"
                    time?.signum() == 0 -> "la durée est nulle"
                    else -> "le taux est nul"
                }
                return if (equal) explained(FinanceResult.Indeterminate, "Une infinité de valeurs conviennent car $reason et le capital est inchangé.")
                else noSolution("Le capital devrait rester inchangé car $reason.")
            }
            if (!options.simple && end.signum() == 0) return noSolution("Le capital composé reste strictement positif sur une durée finie.")
            val relative = (end - start).divide(start, mc)
            if (options.simple) {
                if (unknown == RATE) rate = relative.divide(requireNotNull(time), mc)
                else time = relative.divide(requireNotNull(rate), mc)
            } else {
                val logRatio = if (relative < BigDecimal("-0.5"))
                    ln(end.divide(start, mc).checkedDouble()) else ln1p(relative.checkedDouble())
                if (unknown == RATE) {
                    compound = try { CompoundRate.solve(logRatio, requireNotNull(time), options) }
                    catch (_: IllegalArgumentException) {
                        return noSolution("Aucun taux admissible ne produit ce capital pendant cette période.")
                    }
                    rate = compound.rate(options.effective)
                } else time = requireNotNull(compound).solveTime(logRatio, options.prorata)
            }
            if (time?.signum() == -1) return noSolution("La durée obtenue serait négative.")
        }

        val annualRate = requireNotNull(rate)
        val years = requireNotNull(time)
        val (factor, delta) = compound?.delta(years, options.prorata)
            ?: annualRate.multiply(years, mc).let { (one + it) to it }
        if (factor.signum() < 0) return if (unknown == RATE || unknown == TIME)
            noSolution("Aucun facteur positif ou nul ne correspond aux données.")
        else invalid(RATE, "Le facteur 1 + taux × durée doit être positif ou nul.")
        if (initial == null) {
            val end = requireNotNull(final)
            if (factor.signum() == 0) return if (end.signum() == 0) {
                explained(FinanceResult.Indeterminate, "Tout capital initial donne un capital final nul avec ce facteur.")
            } else noSolution("Le facteur nul impose un capital final nul.")
            initial = end.divide(factor, mc)
        }
        final = final ?: capitalAndGain(initial, factor, delta, compound != null).first
        val gain = final - initial
        if (unknown == RATE || unknown == TIME || unknown == INITIAL) {
            val residual = (initial.multiply(factor, mc) - final).abs()
            val tolerance = maxOf(initial.multiply(factor, mc).abs(), final.abs()).multiply(BigDecimal("2e-10"))
            if (residual > tolerance) throw ArithmeticException("inverse residual")
        }
        val result = mutableMapOf(
            INITIAL to FinanceValue(initial, FinanceUnit.AMOUNT),
            FINAL to FinanceValue(final, FinanceUnit.AMOUNT),
            GAIN to FinanceValue(gain, FinanceUnit.AMOUNT),
            RATE to FinanceValue(annualRate.movePointRight(2), options.rateUnit),
            TIME to FinanceValue(years.multiply(options.durationMultiplier, mc), options.duration)
        )
        if (initial.signum() > 0) result[RETURN] = FinanceValue(gain.divide(initial, mc).movePointRight(2), FinanceUnit.PERCENT)
        if (compound != null) {
            result[NOMINAL] = FinanceValue(compound.rate(false).movePointRight(2), FinanceUnit.NOMINAL_RATE)
            result[EFFECTIVE] = FinanceValue(compound.rate(true).movePointRight(2), FinanceUnit.EFFECTIVE_RATE)
        }
        return FinanceResult.Available(result, approximate = compound != null && annualRate.signum() != 0)
    }

    private fun invalid(field: String, message: String) = FinanceResult.Invalid(mapOf(field to message), message)
    private fun explained(status: FinanceResult, message: String) = FinanceResult.Explained(status, message)
    private fun noSolution(message: String) = explained(FinanceResult.NoSolution, message)
}
