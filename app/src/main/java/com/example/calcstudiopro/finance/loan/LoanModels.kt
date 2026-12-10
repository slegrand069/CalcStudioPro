package com.example.calcstudiopro.finance.loan

import com.example.calcstudiopro.finance.FinancePeriodicity
import java.math.BigDecimal

enum class LoanAmortization { CONSTANT_PAYMENT, CONSTANT_PRINCIPAL, BULLET }
enum class LoanRateConvention { NOMINAL, EFFECTIVE }
enum class LoanRounding { MATHEMATICAL, BANKING }
enum class LoanDurationUnit { YEARS, MONTHS, PAYMENTS }

data class LoanTerms(
    val amortization: LoanAmortization,
    val periodicity: FinancePeriodicity,
    val convention: LoanRateConvention = LoanRateConvention.NOMINAL,
    val rounding: LoanRounding = LoanRounding.MATHEMATICAL
)

data class LoanDuration(val value: BigDecimal, val unit: LoanDurationUnit)

/** Annual rates are decimal ratios. Reference payments are signed cash outflows. */
sealed interface LoanRequest {
    data class FindPayment(val capital: BigDecimal, val annualRate: BigDecimal, val duration: LoanDuration) : LoanRequest
    data class FindCapital(val referencePayment: BigDecimal, val annualRate: BigDecimal, val duration: LoanDuration) : LoanRequest
    data class FindRate(val capital: BigDecimal, val referencePayment: BigDecimal, val duration: LoanDuration) : LoanRequest
    data class FindDuration(val capital: BigDecimal, val annualRate: BigDecimal, val referencePayment: BigDecimal) : LoanRequest
}

enum class LoanField { CAPITAL, ANNUAL_RATE, DURATION, REFERENCE_PAYMENT }
enum class LoanError {
    NON_POSITIVE_CAPITAL, NON_POSITIVE_DURATION, INCOMPATIBLE_PERIODICITY, TOO_MANY_PAYMENTS,
    RATE_OUTSIDE_DOMAIN, INSUFFICIENT_PAYMENT, NO_SOLUTION, INDETERMINATE,
    NO_CONVERGENCE, NUMERICAL_LIMIT, INCONSISTENT_ROUNDING
}

sealed interface LoanResult {
    data class Available(val summary: LoanSummary, val schedule: List<LoanPayment>) : LoanResult
    data class Failure(val error: LoanError, val field: LoanField? = null, val paymentNumber: Int? = null) : LoanResult
}

data class LoanRates(val periodic: BigDecimal, val nominalAnnual: BigDecimal, val effectiveAnnual: BigDecimal)
data class LoanEffectiveDuration(val payments: Int, val months: BigDecimal, val years: BigDecimal)

data class LoanPayment(
    val number: Int,
    val openingBalance: BigDecimal,
    val payment: BigDecimal,
    val principal: BigDecimal,
    val interest: BigDecimal,
    val closingBalance: BigDecimal,
    val cumulativePrincipal: BigDecimal,
    val cumulativeInterest: BigDecimal,
    val cumulativePayments: BigDecimal
) {
    val borrowerReceivesFlow: Boolean get() = payment.signum() < 0
}

data class LoanSummary(
    val terms: LoanTerms,
    val theoreticalCapital: BigDecimal,
    val initialCapital: BigDecimal,
    val rates: LoanRates,
    val theoreticalPayments: BigDecimal?,
    val duration: LoanEffectiveDuration,
    /** Level payment, first payment at constant principal, or periodic interest for a bullet loan. */
    val referencePayment: BigDecimal,
    val firstPayment: BigDecimal,
    val finalPayment: BigDecimal,
    val minimumPayment: BigDecimal,
    val maximumPayment: BigDecimal,
    val averagePayment: BigDecimal,
    val totalInterest: BigDecimal,
    val totalPrincipal: BigDecimal,
    val totalPayments: BigDecimal,
    val relativeInterestCost: BigDecimal
) {
    val hasIntermediateInterestPayments: Boolean
        get() = terms.amortization == LoanAmortization.BULLET && duration.payments > 1
}

internal val FinancePeriodicity.loanPeriodsPerYear: Int
    get() = when (this) {
        FinancePeriodicity.MONTHLY -> 12
        FinancePeriodicity.QUARTERLY -> 4
        FinancePeriodicity.SEMIANNUAL -> 2
        FinancePeriodicity.ANNUAL -> 1
    }
