package com.example.calcstudiopro.finance.loan

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.expm1
import kotlin.math.ln
import kotlin.math.ln1p

internal val loanPrecision = MathContext(50, RoundingMode.HALF_EVEN)
internal val loanZero: BigDecimal = BigDecimal.ZERO
internal val loanOne: BigDecimal = BigDecimal.ONE
private val relativeTolerance = BigDecimal("1e-33")
private val solverTolerance = BigDecimal("1e-41")
private val halfNegative = BigDecimal("-0.5")
private val logTen = ln(10.0)

internal class LoanRejected(val failure: LoanResult.Failure) : RuntimeException()

internal fun rejectLoan(error: LoanError, field: LoanField? = null, paymentNumber: Int? = null): Nothing =
    throw LoanRejected(LoanResult.Failure(error, field, paymentNumber))

internal fun BigDecimal.checkLoanRange(): BigDecimal = also {
    val decimalMagnitude = it.precision().toLong() - it.scale().toLong()
    if (it.precision() > 5_000 || it.scale() !in -5_000..5_000 ||
        it.signum() != 0 && decimalMagnitude !in -1_000L..1_000L
    ) {
        rejectLoan(LoanError.NUMERICAL_LIMIT)
    }
}

internal fun closeLoan(a: BigDecimal, b: BigDecimal, scale: BigDecimal = maxOf(a.abs(), b.abs())): Boolean =
    a.subtract(b, loanPrecision).abs() <= scale.abs().multiply(relativeTolerance)

internal fun signedRootRate(annualEffective: BigDecimal, periodsPerYear: Int): BigDecimal {
    val m = periodsPerYear.toBigDecimal()
    if (periodsPerYear == 1 || annualEffective.signum() == 0) return annualEffective
    // Work in the rate rather than the factor near zero, since adding 1 can erase a tiny rate.
    if (annualEffective.abs() <= BigDecimal("0.5")) {
        var periodic = expm1(ln1p(annualEffective.toDouble()) / periodsPerYear).toBigDecimal()
        if (periodic.signum() == 0) periodic = annualEffective.divide(m, loanPrecision)
        repeat(12) {
            val error = annualizeLoanRate(periodic, periodsPerYear).subtract(annualEffective, loanPrecision)
            if (error.abs() <= annualEffective.abs() * solverTolerance) return periodic
            val derivative = (loanOne + periodic).pow(periodsPerYear - 1, loanPrecision) * m
            periodic = periodic.subtract(error.divide(derivative, loanPrecision), loanPrecision)
        }
        rejectLoan(LoanError.NO_CONVERGENCE, LoanField.ANNUAL_RATE)
    }

    val factor = loanOne + annualEffective
    val exponent = factor.precision() - factor.scale() - 1
    val rootExponent = Math.floorDiv(exponent, periodsPerYear)
    val scaled = factor.scaleByPowerOfTen(-rootExponent * periodsPerYear)
    var root = kotlin.math.exp(ln(scaled.toDouble()) / periodsPerYear).toBigDecimal()
        .scaleByPowerOfTen(rootExponent)
    repeat(12) {
        val error = root.pow(periodsPerYear, loanPrecision).subtract(factor, loanPrecision)
        if (error.abs() <= factor * solverTolerance) return root - loanOne
        val derivative = root.pow(periodsPerYear - 1, loanPrecision) * m
        root = root.subtract(error.divide(derivative, loanPrecision), loanPrecision)
    }
    rejectLoan(LoanError.NO_CONVERGENCE, LoanField.ANNUAL_RATE)
}

internal fun annualizeLoanRate(periodic: BigDecimal, periodsPerYear: Int): BigDecimal {
    if (periodic.signum() == 0) return loanZero
    if (periodsPerYear == 1) return periodic
    if (periodic < halfNegative) {
        // Keep 1 + e distinguishable from zero close to the lower bound.
        return (loanOne + periodic).pow(periodsPerYear, loanPrecision).checkLoanRange() - loanOne
    }
    var accumulated = loanZero
    repeat(periodsPerYear) {
        accumulated = accumulated.add(periodic, loanPrecision)
            .add(accumulated.multiply(periodic, loanPrecision), loanPrecision)
    }
    return accumulated.checkLoanRange()
}

internal fun loanRates(annual: BigDecimal, terms: LoanTerms): LoanRates {
    annual.checkLoanRange()
    if (annual.signum() == 0) return LoanRates(loanZero, loanZero, loanZero)
    val m = terms.periodicity.loanPeriodsPerYear
    val periods = m.toBigDecimal()
    val periodic = when (terms.convention) {
        LoanRateConvention.NOMINAL -> {
            if (annual <= -periods) rejectLoan(LoanError.RATE_OUTSIDE_DOMAIN, LoanField.ANNUAL_RATE)
            if (annual * BigDecimal("2") < -periods) {
                (periods + annual).divide(periods, loanPrecision) - loanOne
            } else {
                annual.divide(periods, loanPrecision)
            }
        }
        LoanRateConvention.EFFECTIVE -> {
            if (annual <= -loanOne) rejectLoan(LoanError.RATE_OUTSIDE_DOMAIN, LoanField.ANNUAL_RATE)
            signedRootRate(annual, m)
        }
    }
    val converted = loanRatesFromPeriod(periodic, m)
    return when (terms.convention) {
        LoanRateConvention.NOMINAL -> converted.copy(nominalAnnual = annual)
        LoanRateConvention.EFFECTIVE -> converted.copy(effectiveAnnual = annual)
    }
}

internal fun loanRatesFromPeriod(periodic: BigDecimal, periodsPerYear: Int): LoanRates {
    if (periodic <= -loanOne) rejectLoan(LoanError.RATE_OUTSIDE_DOMAIN, LoanField.ANNUAL_RATE)
    if (periodic.signum() == 0) return LoanRates(loanZero, loanZero, loanZero)
    return LoanRates(periodic.checkLoanRange(), (periodic * periodsPerYear.toBigDecimal()).checkLoanRange(),
        annualizeLoanRate(periodic, periodsPerYear))
}

/** Sum of discount powers by doubling geometric blocks: q^-1 + ... + q^-n, q = 1 + i. */
internal fun loanAnnuityFactor(rate: BigDecimal, payments: Int): BigDecimal {
    if (payments == 0 || rate.signum() == 0) return payments.toBigDecimal()
    val discount = loanOne.divide(loanOne + rate, loanPrecision)
    var blockSum = discount
    var blockPower = discount
    var sum = loanZero
    var power = loanOne
    var remaining = payments
    while (remaining > 0) {
        if (remaining and 1 != 0) {
            sum = sum.add(power.multiply(blockSum, loanPrecision), loanPrecision)
            power = power.multiply(blockPower, loanPrecision)
        }
        remaining = remaining shr 1
        if (remaining > 0) {
            blockSum = blockSum.multiply(loanOne.add(blockPower, loanPrecision), loanPrecision)
            blockPower = blockPower.multiply(blockPower, loanPrecision)
        }
    }
    return sum
}

internal fun solveLoanPaymentRate(capital: BigDecimal, payment: BigDecimal, count: Int): BigDecimal {
    if (payment.signum() <= 0) rejectLoan(LoanError.NO_SOLUTION, LoanField.REFERENCE_PAYMENT)
    val target = payment.divide(capital, loanPrecision)
    val zeroPayment = loanOne.divide(count.toBigDecimal(), loanPrecision)
    if (payment * count.toBigDecimal() == capital || target.compareTo(zeroPayment) == 0) return loanZero
    if (count == 1) return target - loanOne

    val positive = target > zeroPayment
    // Bisect i on the positive side and q on the negative side. This preserves the open endpoint q = 0.
    var lower = loanZero
    var upper = if (positive) target else loanOne
    repeat(4_000) {
        val mid = lower.add(upper, loanPrecision).divide(BigDecimal("2"), loanPrecision)
        if (mid.compareTo(lower) == 0 || mid.compareTo(upper) == 0) {
            rejectLoan(LoanError.NO_CONVERGENCE, LoanField.ANNUAL_RATE)
        }
        val rate = if (positive) mid else mid - loanOne
        val actual = loanOne.divide(loanAnnuityFactor(rate, count), loanPrecision)
        if (actual.subtract(target, loanPrecision).abs() <= target * solverTolerance) return rate
        if (actual < target) lower = mid else upper = mid
    }
    rejectLoan(LoanError.NO_CONVERGENCE, LoanField.ANNUAL_RATE)
}

private fun logPositive(number: BigDecimal): Double {
    val exponent = number.precision() - number.scale() - 1
    val mantissa = number.scaleByPowerOfTen(-exponent)
    return ln(mantissa.toDouble()) + exponent * logTen
}

/** Continuous period count for an annuity factor. Uses the ratio limit when both logs are tiny. */
internal fun realLoanPeriods(rate: BigDecimal, factor: BigDecimal, complement: BigDecimal? = null): BigDecimal {
    if (rate.signum() == 0 || factor.signum() == 0) return factor
    val product = rate * factor
    if (complement == null && product >= loanOne) rejectLoan(LoanError.NUMERICAL_LIMIT, LoanField.DURATION)
    if (maxOf(rate.abs(), product.abs()) < BigDecimal("1e-16")) {
        // log1p expansion through the linear correction to the ratio.
        return factor.multiply(loanOne.add((rate + product).divide(BigDecimal("2")), loanPrecision), loanPrecision)
    }
    val numerator = if (product > BigDecimal("0.5") || product.abs() > BigDecimal("1e100")) {
        -logPositive(complement ?: (loanOne - product))
    } else {
        -ln1p(-product.toDouble())
    }
    val denominator = if (rate < halfNegative || rate > BigDecimal("1e100")) {
        logPositive(loanOne + rate)
    } else {
        ln1p(rate.toDouble())
    }
    val periods = numerator / denominator
    if (!periods.isFinite() || periods == 0.0) rejectLoan(LoanError.NUMERICAL_LIMIT, LoanField.DURATION)
    return periods.toBigDecimal()
}

internal fun annuityBalanceAfter(capital: BigDecimal, payment: BigDecimal, rate: BigDecimal, count: Int): BigDecimal {
    if (count == 0) return capital
    val accumulation = (loanOne + rate).pow(count, loanPrecision)
    return if (rate.abs() >= BigDecimal("1e-12")) {
        val gap = payment - capital * rate
        payment.subtract(gap.multiply(accumulation, loanPrecision), loanPrecision).divide(rate, loanPrecision)
    } else {
        val presentValue = payment.multiply(loanAnnuityFactor(rate, count), loanPrecision)
        capital.subtract(presentValue, loanPrecision).multiply(accumulation, loanPrecision)
    }
}
