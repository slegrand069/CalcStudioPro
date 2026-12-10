package com.example.calcstudiopro.finance.interest

import com.example.calcstudiopro.finance.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class InterestEngineTest {
    private val reference = InterestOptions()
    private val simple = reference.copy(simple = true)

    private fun calculate(option: InterestOptions, rate: String, time: String, initial: String = "10000"): FinanceResult =
        InterestEngine.calculate(interestInputs(option, initial, rate, time))

    private fun result(option: InterestOptions, rate: String, time: String, initial: String = "10000") =
        calculate(option, rate, time, initial) as FinanceResult.Available

    private fun assertNear(expected: String, actual: BigDecimal, tolerance: String = "0.00000001") {
        assertTrue("Expected $expected, found $actual", (expected.toBigDecimal() - actual).abs() <= tolerance.toBigDecimal())
    }

    @Test fun independentReferences() {
        data class Case(val option: InterestOptions, val rate: String, val time: String, val end: String)
        listOf(
            Case(simple, "5", "10", "15000"),
            Case(reference, "5", "10", "16288.9462677744140625"),
            Case(reference.copy(frequency = Frequency.MONTHLY), "12", "1", "11268.25030131969720661201"),
            Case(reference.copy(frequency = Frequency.CONTINUOUS), "5", "1", "10512.710963760240"),
            Case(simple, "-5", "2", "9000"),
            Case(reference, "-5", "2", "9025"),
            Case(simple, "-50", "2", "0"),
            Case(reference, "5", "2.5", "11297.263219470458"),
            Case(reference.copy(prorata = true), "5", "2.5", "11300.625")
        ).forEach { (option, rate, time, end) ->
            assertNear(end, result(option, rate, time).values.getValue(FINAL).number)
        }
    }

    @Test fun allFiveUnknownsRoundTripAcrossMechanismsAndRates() {
        val options = listOf(simple, reference, reference.copy(prorata = true),
            reference.copy(prorata = true, frequency = Frequency.MONTHLY),
            reference.copy(effective = true, frequency = Frequency.QUARTERLY),
            reference.copy(frequency = Frequency.CONTINUOUS),
            reference.copy(effective = true, frequency = Frequency.CONTINUOUS))
        for (option in options) for (rate in listOf("7.5", "-6.4")) {
            for (time in listOf("0.03125", "2", "2.125")) {
                val forward = result(option, rate, time)
                for (id in interestTool.variables.map { it.id }) {
                    val fields = forward.values.filterKeys { key ->
                        interestTool.variables.any { it.id == key } && interestTool.isEditable(key, id)
                    }
                    assertEquals(3, fields.size)
                    val computed = InterestEngine.calculate(FinanceInputs(id, fields, option.asMap()))
                    assertTrue("$option/$rate/$time/$id: $computed", computed is FinanceResult.Available)
                    assertNear(forward.values.getValue(id).number.toPlainString(),
                        (computed as FinanceResult.Available).values.getValue(id).number)
                }
            }
        }
    }

    @Test fun degeneraciesAndInvalidDomains() {
        fun inverse(id: String, start: String, end: String, other: String, option: InterestOptions): FinanceResult {
            val inputs = interestInputs(option, start, other, other)
            val fields = inputs.values - id + (FINAL to FinanceValue(end.toBigDecimal(), FinanceUnit.AMOUNT))
            val outcome = InterestEngine.calculate(inputs.copy(unknownId = id, values = fields))
            return (outcome as? FinanceResult.Explained)?.status ?: outcome
        }
        assertEquals(FinanceResult.Indeterminate, inverse(RATE, "1", "1", "0", simple))
        assertEquals(FinanceResult.NoSolution, inverse(RATE, "1", "2", "0", simple))
        assertEquals(FinanceResult.Indeterminate, inverse(TIME, "1", "1", "0", reference))
        assertEquals(FinanceResult.Indeterminate, inverse(TIME, "0", "0", "5", reference))
        assertEquals(FinanceResult.NoSolution, inverse(RATE, "1", "0", "2", reference))
        assertEquals(FinanceResult.NoSolution, inverse(TIME, "1", "2", "-5", reference))
        val factorZero = interestInputs(simple, "1", "-50", "2")
        fun initial(end: String) = InterestEngine.calculate(factorZero.copy(unknownId = INITIAL,
            values = factorZero.values - INITIAL + (FINAL to FinanceValue(end.toBigDecimal(), FinanceUnit.AMOUNT))))
        assertEquals(FinanceResult.Indeterminate, (initial("0") as FinanceResult.Explained).status)
        assertEquals(FinanceResult.NoSolution, (initial("5") as FinanceResult.Explained).status)
        assertTrue(calculate(simple, "-200", "1") is FinanceResult.Invalid)
        assertNear("5000", result(simple, "-200", "0.25").values.getValue(FINAL).number)
        assertTrue(calculate(reference, "-100", "1") is FinanceResult.Invalid)
        assertTrue(calculate(reference.copy(effective = true), "-101", "1") is FinanceResult.Invalid)
        assertEquals(null, result(reference, "7", "2", "0").values[RETURN])
        assertEquals(FinanceResult.NumericalLimit, (calculate(reference, "5", "1E+1001") as FinanceResult.Explained).status)
        assertEquals(FinanceResult.NumericalLimit,
            (calculate(reference.copy(frequency = Frequency.CONTINUOUS), "-99", "1000") as FinanceResult.Explained).status)
    }

    @Test fun tinyRatesAndConversionsRemainEconomicEquivalents() {
        val monthly = reference.copy(frequency = Frequency.MONTHLY)
        val session = FinanceSessions()
        changeInterestOptions(session, monthly)
        val before = session.state(interestTool).availableResult!!.values.getValue(FINAL).number
        changeInterestOptions(session, monthly.copy(effective = true, duration = FinanceUnit.DAYS, days = 360))
        val after = session.state(interestTool)
        assertEquals("3600", after.drafts.getValue(TIME))
        assertNear(before.toPlainString(), after.availableResult!!.values.getValue(FINAL).number)
        assertTrue(result(monthly, "1e-20", "2").values.getValue(GAIN).number.signum() > 0)
        assertTrue(result(monthly, "-1e-20", "2").values.getValue(GAIN).number.signum() < 0)
        for (days in listOf(360, 365)) {
            val daily = reference.copy(frequency = Frequency.DAILY, duration = FinanceUnit.DAYS, days = days)
            assertNear(result(daily.copy(duration = FinanceUnit.YEARS), "5", "1").values.getValue(FINAL).number.toPlainString(),
                result(daily, "5", days.toString()).values.getValue(FINAL).number)
        }
    }

    @Test fun threeFieldsAndHistoryRecallPreserveTheCurrentPreciseResult() {
        val session = FinanceSessions()
        session.selectUnknown(interestTool, INITIAL)
        assertNear("10000", session.state(interestTool).availableResult!!.values.getValue(INITIAL).number)
        session.edit(interestTool, FINAL, "-")
        assertNull(session.validatedCalculation(interestTool))
        session.selectUnknown(interestTool, TIME)
        assertNull(session.validatedCalculation(interestTool))
        session.reset(interestTool)
        session.selectUnknown(interestTool, GAIN)
        val calculation = session.validatedCalculation(interestTool)!!
        assertEquals(setOf(INITIAL, RATE, TIME), calculation.inputs.values.keys)
        val entry = FinanceHistoryEntry.create(calculation, FinanceSettings(), java.time.Instant.EPOCH)
        val decoded = FinanceHistoryCodec.decode(FinanceHistoryCodec.encode(entry))!!
        assertEquals(FinanceRecall.Open(interestTool), recallFinanceEntry(decoded, mapOf(interestTool.id to interestTool), FinanceSessions()))
    }

    @Test fun restitutionMatchesFinalValueAndRetainsLastPartialPeriod() {
        val options = reference.copy(prorata = true, showComparison = true, granularity = "SEMIANNUAL")
        val session = FinanceSessions()
        session.load(interestTool, interestInputs(options, "10000", "5", "2.25"))
        val calculation = session.validatedCalculation(interestTool)!!
        val model = InterestEvolution.from(calculation)
        val table = (buildInterestTable(model) as InterestTable.Data).table
        assertEquals(5, table.rows.size)
        assertEquals(FinanceCell.Label("5 (partielle)"), table.rows.last().first())
        val end = calculation.result.values.getValue(FINAL).number
        assertNear(end.toPlainString(), (table.rows.last().last() as FinanceCell.Number).value)
        val graph = buildInterestGraph(model, "€")
        assertNear(end.toPlainString(), graph.snapshot.series.first().points.last().y.toBigDecimal())
        assertEquals(3, graph.snapshot.series.size)
        assertEquals(InterestTable.Limit, buildInterestTable(model.copy(years = BigDecimal("1000"),
            options = options.copy(granularity = "DAILY"))))
        val zero = buildInterestTable(model.copy(years = BigDecimal.ZERO)) as InterestTable.Data
        assertEquals(FinanceCell.Label("État initial"), zero.table.rows.single().first())
        val exactlyAtLimit = InterestEvolution(
            BigDecimal("10000"), BigDecimal("0.05"), BigDecimal("10000").divide(BigDecimal("365"), interestPrecision),
            simple.copy(granularity = "DAILY")
        )
        val daily = (buildInterestTable(exactlyAtLimit) as InterestTable.Data).table
        assertEquals(10000, daily.rows.size)
        assertEquals(FinanceCell.Label("10000"), daily.rows.last().first())
    }
}
