package com.example.calcstudiopro.finance.loan

import java.math.BigDecimal
import java.math.RoundingMode

private fun BigDecimal.cents(): BigDecimal = setScale(2, RoundingMode.HALF_UP)

private fun effectiveLoanInterest(balance: BigDecimal, rates: LoanRates, periods: Int): BigDecimal {
    val raw = balance * rates.periodic
    val towardZero = raw.setScale(2, RoundingMode.DOWN)
    val halfCent = BigDecimal("0.005") * raw.signum().toBigDecimal()
    val midpoint = towardZero + halfCent
    if (raw.signum() == 0 || !closeLoan(raw, midpoint)) return raw.cents()

    // At a half-cent, compare the effective factors exactly, without rounding the periodic root.
    val boundaryFactorNumerator = balance + midpoint
    if (boundaryFactorNumerator.signum() <= 0) return towardZero
    val actual = (loanOne + rates.effectiveAnnual) * balance.pow(periods)
    val boundary = boundaryFactorNumerator.pow(periods)
    val comparison = actual.compareTo(boundary)
    return if (comparison == 0 || comparison == raw.signum()) towardZero + BigDecimal("0.01") * raw.signum().toBigDecimal()
    else towardZero
}

internal fun buildLoanSchedule(terms: LoanTerms, plan: LoanPlan): LoanResult.Available {
    val banking = terms.rounding == LoanRounding.BANKING
    val initial = if (banking) plan.capital.cents() else plan.capital
    if (initial.signum() <= 0) rejectLoan(LoanError.INCONSISTENT_ROUNDING, LoanField.CAPITAL)
    val rate = plan.rates.periodic
    val periodsPerYear = terms.periodicity.loanPeriodsPerYear
    val zero = if (banking) loanZero.cents() else loanZero
    val payment = if (banking) plan.reference.cents() else plan.reference
    val regularPrincipal = plan.regularPrincipal?.let { if (banking) it.cents() else it }
    val annuityBalances = if (!banking && rate.signum() != 0 && terms.amortization == LoanAmortization.CONSTANT_PAYMENT) {
        mathAnnuityBalances(plan, initial)
    } else null
    val schedule = ArrayList<LoanPayment>(plan.count)
    var before = initial
    var cumulativePrincipal = zero
    var cumulativeInterest = zero
    var cumulativePayments = zero

    for (number in 1..plan.count) {
        val final = number == plan.count
        val rawInterest = when {
            !banking -> before * rate
            terms.convention == LoanRateConvention.NOMINAL ->
                (before * plan.rates.nominalAnnual).divide(periodsPerYear.toBigDecimal(), 2, RoundingMode.HALF_UP)
            else -> effectiveLoanInterest(before, plan.rates, periodsPerYear)
        }
        val principal = when {
            final -> before
            annuityBalances != null -> before - annuityBalances[number]
            terms.amortization == LoanAmortization.CONSTANT_PAYMENT -> payment - rawInterest
            terms.amortization == LoanAmortization.CONSTANT_PRINCIPAL -> requireNotNull(regularPrincipal)
            else -> zero
        }
        val interest = if (!final && annuityBalances != null) {
            val balancedInterest = payment - principal
            if (!closeLoan(balancedInterest, rawInterest, maxOf(rawInterest.abs(), payment.abs(), principal.abs()))) {
                rejectLoan(LoanError.NUMERICAL_LIMIT, paymentNumber = number)
            }
            // A rounded analytical balance can leave too few significant digits for a tiny interest.
            if (closeLoan(balancedInterest, rawInterest)) balancedInterest else rawInterest
        } else rawInterest
        val total = principal + interest
        val after = before - principal
        if (terms.amortization != LoanAmortization.BULLET &&
            (principal.signum() <= 0 || !final && after.signum() <= 0)
        ) {
            rejectLoan(
                if (banking) LoanError.INCONSISTENT_ROUNDING else LoanError.NUMERICAL_LIMIT,
                paymentNumber = number
            )
        }
        if (banking && !final && terms.amortization == LoanAmortization.CONSTANT_PAYMENT && payment.signum() <= 0) {
            rejectLoan(LoanError.INCONSISTENT_ROUNDING, LoanField.REFERENCE_PAYMENT, number)
        }
        if (banking && terms.amortization == LoanAmortization.CONSTANT_PRINCIPAL && plan.theoreticalPeriods != null &&
            number == 1 && !final && total.compareTo(payment) != 0
        ) {
            rejectLoan(LoanError.INCONSISTENT_ROUNDING, LoanField.REFERENCE_PAYMENT, number)
        }
        if (final && !banking) {
            verifyFinalPayment(terms.amortization, plan, principal, total)
        }
        cumulativePrincipal += principal
        cumulativeInterest += interest
        cumulativePayments += total
        listOf(after, principal, interest, total, cumulativeInterest, cumulativePayments).forEach {
            it.checkLoanRange()
        }
        schedule += LoanPayment(number, before, total, principal, interest, after,
            cumulativePrincipal, cumulativeInterest, cumulativePayments)
        before = after
    }

    verifyLoanSchedule(schedule, plan.count, initial, banking)
    val n = plan.count.toBigDecimal()
    val duration = LoanEffectiveDuration(plan.count, n * (12 / periodsPerYear).toBigDecimal(),
        n.divide(periodsPerYear.toBigDecimal(), loanPrecision))
    val summary = LoanSummary(terms, plan.capital, initial, plan.rates, plan.theoreticalPeriods, duration,
        plan.reference, schedule.first().payment, schedule.last().payment,
        schedule.minOf { it.payment }, schedule.maxOf { it.payment },
        cumulativePayments.divide(n, loanPrecision), cumulativeInterest, cumulativePrincipal, cumulativePayments,
        cumulativeInterest.divide(initial, loanPrecision).checkLoanRange())
    return LoanResult.Available(summary, schedule)
}

/**
 * Backward reconstruction of an annuity avoids forward cancellation and growth of round-off.
 * For a fractional inverse duration, solve B(n-1) from the retained reference payment first.
 */
private fun mathAnnuityBalances(plan: LoanPlan, initial: BigDecimal): Array<BigDecimal> {
    val factor = loanOne + plan.rates.periodic
    val balances = Array(plan.count) { loanZero }
    val ordinaryCount = plan.count - 1
    balances[ordinaryCount] = if (plan.fractionalDuration) {
        annuityBalanceAfter(initial, plan.reference, plan.rates.periodic, ordinaryCount)
    } else plan.reference.divide(factor, loanPrecision)
    if (balances[ordinaryCount].signum() <= 0) rejectLoan(LoanError.NUMERICAL_LIMIT, LoanField.DURATION)
    for (k in ordinaryCount downTo 1) {
        balances[k - 1] = balances[k].add(plan.reference, loanPrecision).divide(factor, loanPrecision)
    }
    if (!closeLoan(initial, balances[0])) rejectLoan(LoanError.NUMERICAL_LIMIT, LoanField.CAPITAL)
    return balances
}

private fun verifyFinalPayment(amortization: LoanAmortization, plan: LoanPlan, principal: BigDecimal, total: BigDecimal) {
    val expected = when (amortization) {
        LoanAmortization.CONSTANT_PAYMENT -> plan.reference
        LoanAmortization.CONSTANT_PRINCIPAL -> requireNotNull(plan.regularPrincipal)
        LoanAmortization.BULLET -> return
    }
    val actual = if (amortization == LoanAmortization.CONSTANT_PAYMENT) total else principal
    val valid = if (plan.fractionalDuration) actual <= expected || closeLoan(actual, expected)
    else closeLoan(actual, expected)
    if (!valid) rejectLoan(LoanError.NUMERICAL_LIMIT, paymentNumber = plan.count)
}

private fun verifyLoanSchedule(lines: List<LoanPayment>, count: Int, capital: BigDecimal, banking: Boolean) {
    var prior = capital
    var principal = loanZero
    var interest = loanZero
    var paid = loanZero
    fun requireIdentity(actual: BigDecimal, expected: BigDecimal, number: Int) {
        if (actual.compareTo(expected) != 0 || banking && actual.scale() != 2) {
            rejectLoan(if (banking) LoanError.INCONSISTENT_ROUNDING else LoanError.NUMERICAL_LIMIT,
                paymentNumber = number)
        }
    }
    if (lines.size != count) rejectLoan(LoanError.NUMERICAL_LIMIT, LoanField.DURATION)
    lines.forEachIndexed { index, row ->
        val number = index + 1
        if (row.number != number) rejectLoan(LoanError.NUMERICAL_LIMIT, paymentNumber = number)
        principal += row.principal
        interest += row.interest
        paid += row.payment
        requireIdentity(row.openingBalance, prior, number)
        requireIdentity(row.payment, row.principal + row.interest, number)
        requireIdentity(row.closingBalance, row.openingBalance - row.principal, number)
        requireIdentity(row.cumulativePrincipal, principal, number)
        requireIdentity(row.cumulativeInterest, interest, number)
        requireIdentity(row.cumulativePayments, paid, number)
        prior = row.closingBalance
    }
    requireIdentity(prior, loanZero, count)
    requireIdentity(principal, capital, count)
    requireIdentity(paid, capital + interest, count)
}
