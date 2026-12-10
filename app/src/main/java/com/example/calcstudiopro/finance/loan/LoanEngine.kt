package com.example.calcstudiopro.finance.loan

import java.math.BigDecimal
import java.math.RoundingMode

/** End-of-period loans on a regular calendar, independent of presentation and currency. */
object LoanEngine {
    const val MAX_PAYMENTS = 12_000
    private val maximum = MAX_PAYMENTS.toBigDecimal()
    private val periodTolerance = BigDecimal("1e-30")

    fun calculate(terms: LoanTerms, request: LoanRequest): LoanResult = try {
        buildLoanSchedule(terms, solve(terms, request))
    } catch (rejected: LoanRejected) {
        rejected.failure
    } catch (_: ArithmeticException) {
        LoanResult.Failure(LoanError.NUMERICAL_LIMIT)
    }

    private fun solve(terms: LoanTerms, request: LoanRequest): LoanPlan = when (request) {
        is LoanRequest.FindPayment -> {
            val n = paymentCount(request.duration, terms)
            plan(terms, capital(request.capital), loanRates(request.annualRate, terms), n)
        }
        is LoanRequest.FindCapital -> {
            val n = paymentCount(request.duration, terms)
            val rates = loanRates(request.annualRate, terms)
            val reference = request.referencePayment.checkLoanRange()
            val initial = when (terms.amortization) {
                LoanAmortization.CONSTANT_PAYMENT -> reference.multiply(loanAnnuityFactor(rates.periodic, n), loanPrecision)
                LoanAmortization.CONSTANT_PRINCIPAL ->
                    divideForCapital(reference, loanOne.divide(n.toBigDecimal(), loanPrecision) + rates.periodic)
                LoanAmortization.BULLET -> divideForCapital(reference, rates.periodic)
            }
            if (initial.signum() <= 0) rejectLoan(LoanError.NO_SOLUTION, LoanField.REFERENCE_PAYMENT)
            plan(terms, initial.checkLoanRange(), rates, n).withReference(terms.amortization, reference)
        }
        is LoanRequest.FindRate -> {
            val n = paymentCount(request.duration, terms)
            val initial = capital(request.capital)
            val reference = request.referencePayment.checkLoanRange()
            val rate = when (terms.amortization) {
                LoanAmortization.CONSTANT_PAYMENT -> solveLoanPaymentRate(initial, reference, n)
                LoanAmortization.CONSTANT_PRINCIPAL ->
                    reference.divide(initial, loanPrecision).subtract(loanOne.divide(n.toBigDecimal(), loanPrecision), loanPrecision)
                LoanAmortization.BULLET -> reference.divide(initial, loanPrecision)
            }
            if (rate <= -loanOne) rejectLoan(LoanError.NO_SOLUTION, LoanField.REFERENCE_PAYMENT)
            val rates = loanRatesFromPeriod(rate, terms.periodicity.loanPeriodsPerYear)
            plan(terms, initial, rates, n).withReference(terms.amortization, reference)
        }
        is LoanRequest.FindDuration -> solveDuration(terms, request)
    }

    private fun divideForCapital(payment: BigDecimal, factor: BigDecimal): BigDecimal {
        if (factor.signum() == 0) {
            val error = if (payment.signum() == 0) LoanError.INDETERMINATE else LoanError.NO_SOLUTION
            rejectLoan(error, LoanField.REFERENCE_PAYMENT)
        }
        return payment.divide(factor, loanPrecision)
    }

    private fun LoanPlan.withReference(amortization: LoanAmortization, expected: BigDecimal): LoanPlan {
        val scale = if (amortization == LoanAmortization.CONSTANT_PRINCIPAL) {
            maxOf(expected.abs(), (capital * rates.periodic).abs(), requireNotNull(regularPrincipal).abs())
        } else expected.abs()
        if (!closeLoan(reference, expected, scale)) rejectLoan(LoanError.NO_CONVERGENCE, LoanField.REFERENCE_PAYMENT)
        return copy(reference = expected)
    }

    private fun plan(terms: LoanTerms, capital: BigDecimal, rates: LoanRates, n: Int): LoanPlan {
        val principal = if (terms.amortization == LoanAmortization.CONSTANT_PRINCIPAL) {
            capital.divide(n.toBigDecimal(), loanPrecision)
        } else null
        val reference = when (terms.amortization) {
            LoanAmortization.CONSTANT_PAYMENT -> capital.divide(loanAnnuityFactor(rates.periodic, n), loanPrecision)
            LoanAmortization.CONSTANT_PRINCIPAL -> requireNotNull(principal) + capital * rates.periodic
            LoanAmortization.BULLET -> capital * rates.periodic
        }
        return LoanPlan(capital, rates, n, reference.checkLoanRange(), principal)
    }

    private fun solveDuration(terms: LoanTerms, input: LoanRequest.FindDuration): LoanPlan {
        val initial = capital(input.capital)
        val rates = loanRates(input.annualRate, terms)
        val payment = input.referencePayment.checkLoanRange()
        val rate = rates.periodic
        return when (terms.amortization) {
            LoanAmortization.BULLET -> {
                val error = if (closeLoan(initial * rate, payment)) LoanError.INDETERMINATE else LoanError.NO_SOLUTION
                rejectLoan(error, LoanField.DURATION)
            }
            LoanAmortization.CONSTANT_PRINCIPAL -> {
                val principal = payment - initial * rate
                if (principal.signum() <= 0) rejectLoan(LoanError.INSUFFICIENT_PAYMENT, LoanField.REFERENCE_PAYMENT)
                val duration = snapPeriods(initial.divide(principal, loanPrecision))
                LoanPlan(initial, rates, roundedPaymentCount(duration), payment, principal, duration)
            }
            LoanAmortization.CONSTANT_PAYMENT -> {
                if (payment.signum() <= 0 || payment <= initial * rate) {
                    rejectLoan(LoanError.INSUFFICIENT_PAYMENT, LoanField.REFERENCE_PAYMENT)
                }
                val factor = initial.divide(payment, loanPrecision)
                val complement = (payment - initial * rate).divide(payment, loanPrecision)
                val estimate = realLoanPeriods(rate, factor, complement)
                if (estimate > maximum + loanOne) rejectLoan(LoanError.TOO_MANY_PAYMENTS, LoanField.DURATION)
                val nearest = estimate.setScale(0, RoundingMode.HALF_UP)
                // In the vicinity of an integer, recover the fractional difference in period units.
                // A relative epsilon on the total annuity factor would erase genuine fractions near saturation.
                val duration = if (rate.signum() != 0 && nearest.signum() > 0) {
                    val integer = nearest.intValueExact()
                    val localFactor = annuityBalanceAfter(initial, payment, rate, integer).divide(payment, loanPrecision)
                    if (localFactor.abs() <= periodTolerance) nearest
                    else nearest.add(realLoanPeriods(rate, localFactor), loanPrecision)
                } else snapPeriods(estimate)
                LoanPlan(initial, rates, roundedPaymentCount(duration), payment, null, duration)
            }
        }
    }

    private fun capital(value: BigDecimal): BigDecimal {
        if (value.signum() <= 0) rejectLoan(LoanError.NON_POSITIVE_CAPITAL, LoanField.CAPITAL)
        return value.checkLoanRange()
    }

    private fun paymentCount(duration: LoanDuration, terms: LoanTerms): Int {
        val value = duration.value.checkLoanRange()
        if (value.signum() <= 0) rejectLoan(LoanError.NON_POSITIVE_DURATION, LoanField.DURATION)
        val periods = terms.periodicity.loanPeriodsPerYear
        val count = when (duration.unit) {
            LoanDurationUnit.PAYMENTS -> value
            LoanDurationUnit.YEARS -> value * periods.toBigDecimal()
            LoanDurationUnit.MONTHS -> {
                val (whole, remainder) = value.divideAndRemainder((12 / periods).toBigDecimal())
                if (remainder.signum() != 0) rejectLoan(LoanError.INCOMPATIBLE_PERIODICITY, LoanField.DURATION)
                whole
            }
        }
        if (count.stripTrailingZeros().scale() > 0) rejectLoan(LoanError.INCOMPATIBLE_PERIODICITY, LoanField.DURATION)
        return roundedPaymentCount(count)
    }

    private fun snapPeriods(periods: BigDecimal): BigDecimal {
        val nearest = periods.setScale(0, RoundingMode.HALF_UP)
        return if (nearest.signum() > 0 && (periods - nearest).abs() <= periodTolerance) nearest else periods
    }

    private fun roundedPaymentCount(periods: BigDecimal): Int {
        if (periods.signum() <= 0) rejectLoan(LoanError.NON_POSITIVE_DURATION, LoanField.DURATION)
        if (periods > maximum) rejectLoan(LoanError.TOO_MANY_PAYMENTS, LoanField.DURATION)
        return periods.setScale(0, RoundingMode.CEILING).intValueExact()
    }
}

internal data class LoanPlan(
    val capital: BigDecimal,
    val rates: LoanRates,
    val count: Int,
    val reference: BigDecimal,
    val regularPrincipal: BigDecimal?,
    val theoreticalPeriods: BigDecimal? = null
) {
    val fractionalDuration: Boolean get() = theoreticalPeriods?.stripTrailingZeros()?.scale()?.let { it > 0 } == true
}
