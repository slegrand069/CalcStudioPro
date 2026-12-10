package com.example.calcstudiopro.finance.interest

import com.example.calcstudiopro.finance.FinanceCell
import com.example.calcstudiopro.finance.FinanceSessions
import com.example.calcstudiopro.finance.FinanceUnit
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class InterestGraphReadingTest {
    private fun graph(options: InterestOptions, rate: String, duration: String): Pair<InterestGraph, InterestEvolution> {
        val sessions = FinanceSessions()
        sessions.load(interestTool, interestInputs(options, "10000", rate, duration))
        val calculation = requireNotNull(sessions.validatedCalculation(interestTool))
        val model = InterestEvolution.from(calculation)
        val graph = buildInterestGraph(model, "€")
        assertEquals(calculation.result.values.getValue(FINAL).number, graph.finalReading.primary.capital)
        val table = (buildInterestTable(model) as InterestTable.Data).table
        assertEquals(graph.finalReading.primary.capital, (table.rows.last().last() as FinanceCell.Number).value)
        return graph to model
    }

    @Test fun comparesPositiveAndNegativeRatesAtTermWithFixedDifferenceDirection() {
        val options = InterestOptions(showComparison = true, nominalComparison = true)
        val positive = graph(options, "5", "10").first.finalReading
        assertNear("15000", positive.alternate!!.capital)
        assertNear("16288.9462677744140625", positive.primary.capital)
        assertNear("1288.9462677744140625", positive.compoundMinusSimple!!)
        val negative = graph(options, "-5", "10").first.finalReading
        assertNear("5000", negative.alternate!!.capital)
        assertNear("5987.3693923837890625", negative.primary.capital)
        assertNear("-4012.6306076162109375", negative.primary.interest)
        assertNear("-40.126306076162109375", negative.primary.globalReturn!!)
        assertNear("987.3693923837890625", negative.compoundMinusSimple!!)
        val reversed = graph(options.copy(simple = true), "-5", "10").first.finalReading
        assertNear("987.3693923837890625", reversed.compoundMinusSimple!!)
    }

    @Test fun consultsActualEvolutionInMonthsAtZeroIntermediateAndFractionalTerm() {
        for (prorata in listOf(false, true)) {
            val options = InterestOptions(prorata = prorata, duration = FinanceUnit.MONTHS, showComparison = true)
            val (graph, model) = graph(options, "5", "30")
            val term = graph.finalReading
            assertNear("10000", graph.readingAt(BigDecimal.ZERO).primary.capital)
            val selected = graph.readingAt("15.25".toBigDecimal())
            val years = "15.25".toBigDecimal().divide("12".toBigDecimal(), interestPrecision)
            assertEquals(model.evolutionAt(years).first, selected.primary.capital)
            assertEquals(FinanceUnit.MONTHS, selected.duration.unit)
            assertEquals(term, graph.readingAt("31".toBigDecimal()))
            assertEquals(term, graph.finalReading)
        }
    }

    @Test fun continuousAndNominalEffectiveComparisonUseTheirRespectiveMechanisms() {
        val continuous = graph(InterestOptions(frequency = Frequency.CONTINUOUS), "5", "1").first
        assertNear("10253.1512052443", continuous.readingAt("0.5".toBigDecimal()).primary.capital)
        val basic = InterestOptions(frequency = Frequency.MONTHLY, showComparison = true)
        val nominal = graph(basic.copy(nominalComparison = true), "12", "1").first
        val effective = graph(basic, "12", "1").first
        assertNear("11200", nominal.finalReading.alternate!!.capital)
        assertNear("11268.250301319697", effective.finalReading.alternate!!.capital)
        val zero = graph(basic, "0", "0").first
        val clamped = zero.readingAt(BigDecimal.ONE)
        assertEquals(0, clamped.duration.number.signum())
        assertNear("10000", clamped.primary.capital)
        assertNear("10000", clamped.alternate!!.capital)
        assertEquals(0, clamped.compoundMinusSimple!!.signum())
    }

    @Test fun partiallyInvalidAlternativeHasNoFictitiousValuePastCapitalZero() {
        val options = InterestOptions(nominalComparison = true, showComparison = true)
        val chart = graph(options, "-50", "3").first
        assertNear("5000", chart.readingAt("1".toBigDecimal()).alternate!!.capital)
        assertNear("0", chart.readingAt("2".toBigDecimal()).alternate!!.capital)
        assertNull(chart.readingAt("2.01".toBigDecimal()).alternate)
        assertNull(chart.finalReading.compoundMinusSimple)
        assertNear("1250", chart.finalReading.primary.capital)
    }

    private fun assertNear(expected: String, actual: BigDecimal) {
        assertTrue("Expected $expected, found $actual",
            (expected.toBigDecimal() - actual).abs() <= "0.00000001".toBigDecimal())
    }
}
