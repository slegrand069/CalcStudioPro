package com.example.calcstudiopro.finance.loan

import com.example.calcstudiopro.finance.FinancePeriodicity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import org.junit.Assert.*
import org.junit.Test

class LoanEngineTest {
    private val constant = LoanTerms(LoanAmortization.CONSTANT_PAYMENT, FinancePeriodicity.MONTHLY)
    private val principal = constant.copy(amortization = LoanAmortization.CONSTANT_PRINCIPAL)
    private val bullet = constant.copy(amortization = LoanAmortization.BULLET)
    private val banking = constant.copy(rounding = LoanRounding.BANKING)

    @Test fun ref01ZeroRateLevelPayments() {
        val result = direct(constant, "12000", "0", months("12"))
        equal("1000", result.summary.referencePayment)
        equal("0", result.summary.totalInterest)
        equal("12000", result.summary.totalPayments)
        result.schedule.forEach { equal("1000", it.payment) }
    }

    @Test fun ref02NominalMonthlyAnnuity() {
        val result = direct(constant, "100000", "0.06", years("10"))
        assertEquals(120, result.summary.duration.payments)
        equal("0.005", result.summary.rates.periodic)
        near("1110.205019", result.summary.referencePayment, "0.000001")
        near("33224.6023", result.summary.totalInterest, "0.0001")
        equal("0", result.schedule.last().closingBalance)
    }

    @Test fun ref03ConstantPrincipal() {
        val result = direct(principal, "12000", "0.12", months("12"))
        val summary = result.summary
        result.schedule.forEach { equal("1000", it.principal) }
        equal("1120", summary.referencePayment)
        equal("1120", summary.firstPayment)
        equal("1010", summary.finalPayment)
        equal("1065", summary.averagePayment)
        equal("780", summary.totalInterest)
        equal("12780", summary.totalPayments)
        equal("0.065", summary.relativeInterestCost)
    }

    @Test fun ref04BulletLoan() {
        val result = direct(bullet, "12000", "0.12", months("12"))
        equal("120", result.summary.referencePayment)
        equal("12120", result.summary.finalPayment)
        equal("1440", result.summary.totalInterest)
        equal("13440", result.summary.totalPayments)
        result.schedule.dropLast(1).forEach {
            equal("120", it.payment)
            equal("0", it.principal)
            equal("12000", it.closingBalance)
        }
    }

    @Test fun ref05AnnualEffectiveConversion() {
        val result = direct(bullet, "12000", "0.12", count(12))
        equal("0.01", result.summary.rates.periodic)
        near("0.12682503", result.summary.rates.effectiveAnnual, "0.000000005")
        equal("0.126825030131969720661201", result.summary.rates.effectiveAnnual)
        val effective = direct(bullet.copy(convention = LoanRateConvention.EFFECTIVE), "12000",
            "0.126825030131969720661201", count(12))
        near("0.01", effective.summary.rates.periodic, "1e-39")
        near("0.12", effective.summary.rates.nominalAnnual, "1e-38")
    }

    @Test fun ref06FractionalInverseDuration() {
        val result = available(constant, LoanRequest.FindDuration(bd("1000"), bd("0"), bd("300")))
        near("3.333333333333333333333333", result.summary.theoreticalPayments!!, "1e-24")
        assertEquals(4, result.summary.duration.payments)
        equal("4", result.summary.duration.months)
        equal("300", result.summary.referencePayment)
        sequence(result, "300", "300", "300", "100")
    }

    @Test fun ref07NegativeRateConstantPrincipal() {
        val result = direct(principal, "12000", "-0.12", months("12"))
        equal("880", result.summary.firstPayment)
        equal("990", result.summary.finalPayment)
        equal("880", result.summary.minimumPayment)
        equal("990", result.summary.maximumPayment)
        equal("-780", result.summary.totalInterest)
        equal("11220", result.summary.totalPayments)
    }

    @Test fun ref08NegativeBulletInterestIsAnInflow() {
        val result = direct(bullet, "12000", "-0.12", months("12"))
        equal("-120", result.summary.referencePayment)
        equal("11880", result.summary.finalPayment)
        equal("-1440", result.summary.totalInterest)
        equal("10560", result.summary.totalPayments)
        assertTrue(result.summary.hasIntermediateInterestPayments)
        result.schedule.dropLast(1).forEach { assertTrue(it.borrowerReceivesFlow) }
        assertFalse(result.schedule.last().borrowerReceivesFlow)
    }

    @Test fun ref09RoundedPaymentsCloseExactly() {
        val result = direct(banking, "1000", "0", count(3))
        sequence(result, "333.33", "333.33", "333.34")
        assertEquals(bd("0.00"), result.schedule.last().closingBalance)
    }

    @Test fun exactDurationConversionForAllPeriodicities() {
        for ((periodicity, n) in listOf(
            FinancePeriodicity.MONTHLY to 12, FinancePeriodicity.QUARTERLY to 4,
            FinancePeriodicity.SEMIANNUAL to 2, FinancePeriodicity.ANNUAL to 1
        )) {
            val terms = constant.copy(periodicity = periodicity)
            for (duration in listOf(years("1"), months("12"), count(n))) {
                val summary = direct(terms, "12000", "0.12", duration).summary
                assertEquals(n, summary.duration.payments)
                equal("12", summary.duration.months)
                equal("1", summary.duration.years)
            }
        }
        val quarterly = constant.copy(periodicity = FinancePeriodicity.QUARTERLY)
        assertEquals(2, direct(quarterly, "12000", "0.12", years("0.5")).summary.duration.payments)
        error(LoanError.INCOMPATIBLE_PERIODICITY, quarterly, payment("12000", "0.06", months("5")))
        error(LoanError.INCOMPATIBLE_PERIODICITY, constant, payment("12000", "0", years("0.1")))
        error(LoanError.INCOMPATIBLE_PERIODICITY, constant,
            payment("12000", "0", LoanDuration(bd("2.000000000000000000001"), LoanDurationUnit.PAYMENTS)))
    }

    @Test fun inverseDurationPreservesReferenceForBothAmortizingMethods() {
        val level = available(constant, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("300")))
        assertEquals(4, level.summary.duration.payments)
        level.schedule.dropLast(1).forEach { equal("300", it.payment) }
        near("122.48371", level.summary.finalPayment, "1e-35")
        val fixedPrincipal = available(principal, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("310")))
        sequence(fixedPrincipal, "310", "307", "304", "101")
        fixedPrincipal.schedule.dropLast(1).forEach { equal("300", it.principal) }
        equal("100", fixedPrincipal.schedule.last().principal)
        val negative = available(principal, LoanRequest.FindDuration(bd("1000"), bd("-0.12"), bd("290")))
        sequence(negative, "290", "293", "296", "99")
    }

    @Test fun exactIntegerAndGenuineFractionAreDistinguished() {
        val independent = MathContext(70)
        val discount = BigDecimal.ONE.divide(bd("1.01").pow(5), independent)
        val payment = bd("10").divide(BigDecimal.ONE - discount, independent)
        fun solve(reference: BigDecimal) =
            available(constant, LoanRequest.FindDuration(bd("1000"), bd("0.12"), reference)).summary
        equal("5", solve(payment).theoreticalPayments!!)
        val above = solve(payment * bd("0.999999999999999"))
        assertEquals(6, above.duration.payments)
        assertTrue(above.theoreticalPayments!! > bd("5"))
        val below = solve(payment * bd("1.000000000000001"))
        assertEquals(5, below.duration.payments)
        assertTrue(below.theoreticalPayments!! < bd("5"))
        val exactPrincipal = available(principal, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("210")))
        equal("5", exactPrincipal.summary.theoreticalPayments!!)
    }

    @Test fun bankNormalizesSignedHalfCentsAndDetectsBrokenAmortization() {
        val normalized = direct(banking, "1000.005", "0", count(3))
        equal("1000.005", normalized.summary.theoreticalCapital)
        equal("1000.01", normalized.summary.initialCapital)
        sequence(normalized, "333.34", "333.34", "333.33")
        val roundedPrincipal = direct(principal.copy(rounding = LoanRounding.BANKING), "1000", "0.12", count(3))
        sequence(roundedPrincipal, "343.33", "340.00", "336.67")
        val signed = direct(bullet.copy(rounding = LoanRounding.BANKING), "1", "-0.06", count(2))
        sequence(signed, "-0.01", "0.99")
        assertTrue(signed.schedule.first().borrowerReceivesFlow)
        val exactNominalTie = direct(bullet.copy(rounding = LoanRounding.BANKING), "60", "0.001", count(2))
        sequence(exactNominalTie, "0.01", "60.01")
        error(LoanError.INCONSISTENT_ROUNDING, banking, payment("0.004", "0", count(1)))
        error(LoanError.INCONSISTENT_ROUNDING, banking, payment("0.02", "0", count(3)))
        error(LoanError.INCONSISTENT_ROUNDING, banking, payment("1", "12", count(20)))
        val inverse = available(banking, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("300")))
        equal("300", inverse.summary.firstPayment)
        equal("122.48", inverse.summary.finalPayment)
        val bankPrincipal = principal.copy(rounding = LoanRounding.BANKING)
        error(LoanError.INCONSISTENT_ROUNDING, bankPrincipal, LoanRequest.FindDuration(bd("1"), bd("0.06"), bd("0.31")))
    }

    @Test fun effectiveFixedRatesApplyHalfUpAtExactTies() {
        val terms = bullet.copy(rounding = LoanRounding.BANKING, convention = LoanRateConvention.EFFECTIVE)
        val positiveEffective = bd("1.005").pow(12) - BigDecimal.ONE
        val negativeEffective = bd("0.995").pow(12) - BigDecimal.ONE
        sequence(direct(terms, "1", positiveEffective.toString(), count(2)), "0.01", "1.01")
        sequence(direct(terms, "1", negativeEffective.toString(), count(2)), "-0.01", "0.99")
        sequence(direct(terms, "1", (negativeEffective + bd("1e-49")).toString(), count(2)), "0.00", "1.00")
    }

    @Test fun invalidInputsAndImpossibleOrIndeterminateInverses() {
        for (invalid in listOf("0", "-1")) {
            error(LoanError.NON_POSITIVE_CAPITAL, constant, payment(invalid, "0", count(1)))
            error(LoanError.NON_POSITIVE_DURATION, constant, payment("1", "0", months(invalid)))
        }
        error(LoanError.TOO_MANY_PAYMENTS, constant, payment("1", "0", count(LoanEngine.MAX_PAYMENTS + 1)))
        error(LoanError.NUMERICAL_LIMIT, constant, payment("1e1001", "0", count(1)))
        error(LoanError.NUMERICAL_LIMIT, constant, payment("1", "0E-99999", count(1)))
        error(LoanError.RATE_OUTSIDE_DOMAIN, constant, payment("1000", "-12", count(12)))
        error(LoanError.RATE_OUTSIDE_DOMAIN, constant.copy(convention = LoanRateConvention.EFFECTIVE),
            payment("1000", "-1.0001", count(12)))
        for (amount in listOf("0", "1", "10")) {
            error(LoanError.INSUFFICIENT_PAYMENT, constant, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd(amount)))
        }
        error(LoanError.INSUFFICIENT_PAYMENT, principal, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("10")))
        error(LoanError.NO_SOLUTION, constant, LoanRequest.FindRate(bd("1000"), bd("0"), count(2)))
        error(LoanError.NO_SOLUTION, principal, LoanRequest.FindRate(bd("1000"), bd("-1000"), count(2)))
        error(LoanError.NO_SOLUTION, bullet, LoanRequest.FindRate(bd("1000"), bd("-1000"), count(2)))
        error(LoanError.NO_SOLUTION, bullet, LoanRequest.FindCapital(bd("10"), bd("0"), count(2)))
        error(LoanError.INDETERMINATE, bullet, LoanRequest.FindCapital(bd("0"), bd("0"), count(2)))
        error(LoanError.INDETERMINATE, principal, LoanRequest.FindCapital(bd("0"), bd("-6"), count(2)))
        error(LoanError.NO_SOLUTION, principal, LoanRequest.FindCapital(bd("1"), bd("-6"), count(2)))
        error(LoanError.NO_SOLUTION, principal, LoanRequest.FindCapital(bd("1"), bd("-9"), count(2)))
        error(LoanError.INDETERMINATE, bullet, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("10")))
        error(LoanError.NO_SOLUTION, bullet, LoanRequest.FindDuration(bd("1000"), bd("0.12"), bd("11")))
    }

    @Test fun annualRatesNearZeroAndPeriodicRatesNearLowerBound() {
        for (rate in listOf("1e-40", "-1e-40", "1e-320", "-1e-320")) {
            val small = direct(bullet.copy(convention = LoanRateConvention.EFFECTIVE), "10000", rate, count(2))
            assertEquals(bd(rate).signum(), small.summary.rates.periodic.signum())
            near(rate, small.summary.rates.nominalAnnual, bd(rate).abs().scaleByPowerOfTen(-32).toString())
        }
        val annual = constant.copy(periodicity = FinancePeriodicity.ANNUAL)
        val edge = direct(annual, "1000", "-0.99999999999999999999", count(3))
        assertTrue(edge.summary.referencePayment.signum() > 0)
        assertTrue(edge.summary.referencePayment < bd("1e-56"))
        equal("-0.99999999999999999999", edge.summary.rates.periodic)
        val inverse = available(annual, LoanRequest.FindRate(bd("1000"), edge.summary.referencePayment, count(3)))
        near("-0.99999999999999999999", inverse.summary.rates.periodic, "1e-58")
        val effective = direct(constant.copy(convention = LoanRateConvention.EFFECTIVE), "1000",
            "-0.999999999999999999999999", count(2))
        near("-0.99", effective.summary.rates.periodic, "1e-40")
    }

    @Test fun onePeriodLargeRateSmallCapitalAndLongSchedules() {
        for (terms in listOf(constant, principal, bullet, banking)) {
            val result = direct(terms, "1000", "12000", count(1))
            equal("1001000", result.summary.finalPayment)
            assertFalse(result.summary.hasIntermediateInterestPayments)
        }
        equal("0", direct(bullet, "1000", "0", count(2)).schedule.first().payment)
        val bankAnnual = banking.copy(periodicity = FinancePeriodicity.ANNUAL)
        val zeroFinal = direct(bankAnnual, "1", "-0.999", count(1))
        sequence(zeroFinal, "0.00")
        equal("-1.00", zeroFinal.summary.totalInterest)
        equal("1e30", direct(constant, "1e30", "0", count(600)).summary.totalPayments)
        equal("1e-15", direct(constant, "1e-15", "0", count(4)).summary.totalPayments)
        val max = direct(constant, "120000", "0.00012", count(LoanEngine.MAX_PAYMENTS))
        assertEquals(LoanEngine.MAX_PAYMENTS, max.schedule.size)
        val tooLong = LoanRequest.FindDuration(bd("12001"), bd("0"), bd("1"))
        error(LoanError.TOO_MANY_PAYMENTS, constant, tooLong)
    }

    @Test fun signedReferencePaymentIsUsableForConstantPrincipalAndBullet() {
        val terms = principal.copy(periodicity = FinancePeriodicity.ANNUAL)
        val direct = direct(terms, "1200", "-0.75", count(3))
        sequence(direct, "-500", "-200", "100")
        assertTrue(direct.schedule.first().borrowerReceivesFlow)
        val request = LoanRequest.FindCapital(bd("-500"), bd("-0.75"), count(3))
        near("1200", available(terms, request).summary.initialCapital, "1e-43")
        val inverse = available(terms, LoanRequest.FindDuration(bd("1200"), bd("-0.75"), bd("-500")))
        equal("3", inverse.summary.theoreticalPayments!!)
        val balloon = available(bullet, LoanRequest.FindCapital(bd("-120"), bd("-0.12"), count(12)))
        near("12000", balloon.summary.initialCapital, "1e-40")
    }

    @Test fun reversibleAcrossArchetypesFrequenciesAndConventions() {
        for (type in LoanAmortization.entries) for (frequency in FinancePeriodicity.entries) {
            for (convention in LoanRateConvention.entries) for (rate in listOf("0.075", "-0.035", "0")) {
                val terms = LoanTerms(type, frequency, convention)
                val n = count(17)
                val capital = bd("5231.87")
                val annual = bd(rate)
                val initial = available(terms, LoanRequest.FindPayment(capital, annual, n)).summary
                val reference = initial.referencePayment
                val solvedRate = available(terms, LoanRequest.FindRate(capital, reference, n)).summary
                val annualResult = if (convention == LoanRateConvention.NOMINAL)
                    solvedRate.rates.nominalAnnual else solvedRate.rates.effectiveAnnual
                near(rate, annualResult, "1e-31")
                val replay = available(terms, LoanRequest.FindPayment(capital, annualResult, n)).summary
                near(initial.totalPayments.toString(), replay.totalPayments, "1e-25")
                if (type != LoanAmortization.BULLET || annual.signum() != 0) {
                    val solvedCapital = available(terms, LoanRequest.FindCapital(reference, annual, n)).summary
                    near(capital.toString(), solvedCapital.theoreticalCapital, "1e-25")
                }
                if (type != LoanAmortization.BULLET) {
                    val duration = available(terms, LoanRequest.FindDuration(capital, annual, reference)).summary
                    equal("17", duration.theoreticalPayments!!)
                    near(initial.finalPayment.toString(), duration.finalPayment, "1e-25")
                }
            }
        }
    }

    private fun available(terms: LoanTerms, request: LoanRequest): LoanResult.Available {
        val result = LoanEngine.calculate(terms, request)
        check(result is LoanResult.Available) { "$terms / $request -> $result" }
        return result.also { independentInvariants(it) }
    }

    private fun independentInvariants(result: LoanResult.Available) {
        val s = result.summary
        val bank = s.terms.rounding == LoanRounding.BANKING
        assertEquals(s.duration.payments, result.schedule.size)
        var balance = s.initialCapital
        var principal = BigDecimal.ZERO
        var interest = BigDecimal.ZERO
        var cash = BigDecimal.ZERO
        for ((index, row) in result.schedule.withIndex()) {
            assertEquals(index + 1, row.number)
            equal(balance.toString(), row.openingBalance)
            equal((row.principal + row.interest).toString(), row.payment)
            var expectedInterest = balance * s.rates.periodic
            if (bank) {
                val periodsPerYear = when (s.terms.periodicity) {
                    FinancePeriodicity.MONTHLY -> 12
                    FinancePeriodicity.QUARTERLY -> 4
                    FinancePeriodicity.SEMIANNUAL -> 2
                    FinancePeriodicity.ANNUAL -> 1
                }
                expectedInterest = if (s.terms.convention == LoanRateConvention.NOMINAL) {
                    (balance * s.rates.nominalAnnual).divide(periodsPerYear.toBigDecimal(), 2, RoundingMode.HALF_UP)
                } else {
                    expectedInterest.setScale(2, RoundingMode.HALF_UP)
                }
            }
            if (bank) {
                listOf(row.openingBalance, row.payment, row.principal, row.interest, row.closingBalance,
                    row.cumulativePrincipal, row.cumulativeInterest, row.cumulativePayments)
                    .forEach { assertEquals(2, it.scale()) }
                if (s.terms.convention == LoanRateConvention.NOMINAL) {
                    equal(expectedInterest.toString(), row.interest)
                } else {
                    val quantum = BigDecimal("0.005") + BigDecimal("1e-32")
                    assertTrue(((balance * s.rates.periodic) - row.interest).abs() <= quantum)
                }
            } else {
                val scale = maxOf(expectedInterest.abs(), row.principal.abs(), row.payment.abs())
                near(expectedInterest.toString(), row.interest, scale.scaleByPowerOfTen(-32).toString())
            }
            balance -= row.principal
            principal += row.principal
            interest += row.interest
            cash += row.payment
            equal(balance.toString(), row.closingBalance)
            equal(principal.toString(), row.cumulativePrincipal)
            equal(interest.toString(), row.cumulativeInterest)
            equal(cash.toString(), row.cumulativePayments)
        }
        equal("0", balance)
        equal(s.initialCapital.toString(), principal)
        equal(principal.toString(), s.totalPrincipal)
        equal(interest.toString(), s.totalInterest)
        equal((s.initialCapital + interest).toString(), cash)
        equal(cash.toString(), s.totalPayments)
        equal(result.schedule.minOf { it.payment }.toString(), s.minimumPayment)
        equal(result.schedule.maxOf { it.payment }.toString(), s.maximumPayment)
    }

    private fun direct(terms: LoanTerms, c: String, rate: String, duration: LoanDuration) =
        available(terms, payment(c, rate, duration))

    private fun error(expected: LoanError, terms: LoanTerms, request: LoanRequest) {
        val actual = LoanEngine.calculate(terms, request)
        assertTrue("$request -> $actual", actual is LoanResult.Failure)
        assertEquals(expected, (actual as LoanResult.Failure).error)
    }

    private fun sequence(result: LoanResult.Available, vararg payments: String) {
        assertEquals(payments.size, result.schedule.size)
        payments.zip(result.schedule).forEach { (expected, row) -> equal(expected, row.payment) }
    }

    private fun near(expected: String, value: BigDecimal, tolerance: String) =
        assertTrue("Expected $expected ± $tolerance, got $value", (bd(expected) - value).abs() <= bd(tolerance))

    private fun equal(expected: String, value: BigDecimal) = near(expected, value, "0")
    private fun bd(text: String) = text.toBigDecimal()
    private fun payment(c: String, annualRate: String, duration: LoanDuration) =
        LoanRequest.FindPayment(bd(c), bd(annualRate), duration)
    private fun count(n: Int) = LoanDuration(n.toBigDecimal(), LoanDurationUnit.PAYMENTS)
    private fun months(n: String) = LoanDuration(bd(n), LoanDurationUnit.MONTHS)
    private fun years(n: String) = LoanDuration(bd(n), LoanDurationUnit.YEARS)
}
