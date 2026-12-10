package com.example.calcstudiopro.finance.interest

import com.example.calcstudiopro.finance.*
import com.example.calcstudiopro.statistics.graph.model.GraphPoint
import com.example.calcstudiopro.statistics.graph.model.GraphSeries
import com.example.calcstudiopro.statistics.graph.model.GraphSeriesKind
import com.example.calcstudiopro.statistics.graph.model.GraphSnapshot
import java.math.BigDecimal
import java.math.RoundingMode

internal sealed interface InterestTable {
    data class Data(val table: FinanceTable) : InterestTable
    data object Limit : InterestTable
    data object Range : InterestTable
}

private val columns = listOf(FinanceColumn("Période")) +
    listOf("Capital début", "Intérêts de la période", "Intérêts cumulés", "Capital fin")
        .map { FinanceColumn(it, FinanceUnit.AMOUNT) }

internal fun buildInterestTable(model: InterestEvolution): InterestTable = try {
    val option = model.options
    val periods = if (option.granularity == "CAPITALIZATION" && (option.simple || option.frequency == Frequency.CONTINUOUS)) 1
    else if (option.granularity == "CAPITALIZATION") option.frequency.periods(option.days)
    else Frequency.valueOf(option.granularity).periods(option.days)
    val multiplier = maxOf(1, periods).toBigDecimal()
    val duration = model.years
    val count = snapInterestPeriod(duration.multiply(multiplier, interestPrecision))
    val rows = count.setScale(0, RoundingMode.CEILING)
    if (rows > BigDecimal("10000")) InterestTable.Limit
    else {
        val zero = BigDecimal.ZERO
        val initial = model.initial
        var start = initial
        val rowCount = rows.intValueExact()
        val data = if (duration.signum() == 0) listOf(interestRow("État initial", initial, zero, zero, initial))
        else List(rowCount) { index ->
            val last = index + 1 == rowCount
            val end = if (last) duration else
                (index + 1).toBigDecimal().divide(multiplier, interestPrecision)
            val (capital, gain) = model.evolutionAt(end)
            val label = (index + 1).toString() + if (last && count < rows) " (partielle)" else ""
            interestRow(label, start, capital - start, gain, capital).also {
                start = capital
            }
        }
        InterestTable.Data(FinanceTable(columns, data))
    }
} catch (_: ArithmeticException) {
    InterestTable.Range
}

private fun interestRow(label: String, start: BigDecimal, gain: BigDecimal, total: BigDecimal, end: BigDecimal) =
    listOf(FinanceCell.Label(label), FinanceCell.Number(start), FinanceCell.Number(gain), FinanceCell.Number(total), FinanceCell.Number(end))

internal data class InterestOutcome(
    val simple: Boolean,
    val initial: BigDecimal,
    val capital: BigDecimal,
    val interest: BigDecimal
) {
    val globalReturn: BigDecimal? get() =
        if (initial.signum() == 0) null else interest.divide(initial, interestPrecision).movePointRight(2)
    val seriesId get() = if (simple) "simple" else "compound"
    val label get() = if (simple) "Intérêts simples" else "Intérêts composés"
}

internal data class InterestReading(
    val duration: FinanceValue,
    val primary: InterestOutcome,
    val alternate: InterestOutcome?
) {
    val compoundMinusSimple: BigDecimal? get() = alternate?.let {
        if (primary.simple) it.capital - primary.capital else primary.capital - it.capital
    }
}

internal data class InterestGraph(
    val snapshot: GraphSnapshot,
    val note: String?,
    private val main: InterestEvolution,
    private val alternate: InterestEvolution?,
    private val alternateEnd: BigDecimal?
) {
    private val multiplier get() = main.options.durationMultiplier
    val duration: FinanceValue get() = FinanceValue(main.years.multiply(multiplier, interestPrecision), main.options.duration)
    val comparisonRequested get() = main.options.showComparison
    val finalReading: InterestReading get() = readingAt(duration.number)

    fun readingAt(displayTime: BigDecimal): InterestReading {
        val selected = displayTime.coerceIn(BigDecimal.ZERO, duration.number)
        val years = if (selected.compareTo(duration.number) == 0) main.years
        else selected.divide(multiplier, interestPrecision)
        val primary = main.outcomeAt(years)
        val other = if (alternate != null && alternateEnd != null && years <= alternateEnd) {
            if (alternateEnd < main.years && years.compareTo(alternateEnd) == 0)
                InterestOutcome(alternate.options.simple, alternate.initial, BigDecimal.ZERO, alternate.initial.negate())
            else try {
                alternate.outcomeAt(years)
            } catch (_: ArithmeticException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        } else null
        return InterestReading(FinanceValue(selected, duration.unit), primary, other)
    }
}

private fun InterestEvolution.outcomeAt(years: BigDecimal): InterestOutcome {
    val (capital, gain) = evolutionAt(years)
    return InterestOutcome(options.simple, initial, capital, gain)
}

internal fun InterestOptions.graphConvention(): String = when {
    simple -> "Intérêts simples · $days j/an"
    frequency == Frequency.CONTINUOUS -> "Capitalisation continue · $days j/an"
    else -> "Capitalisation ${frequency.label.lowercase()} · ${if (prorata) "Prorata simple" else "Exponentielle"} · $days j/an"
}

internal fun buildInterestGraph(model: InterestEvolution, symbol: String): InterestGraph {
    val option = model.options
    val series = mutableListOf(interestCurve(model))
    val baseline = model.initial.toDouble()
    val end = model.years.multiply(option.durationMultiplier, interestPrecision).toDouble()
    if (!baseline.isFinite() || !end.isFinite()) throw ArithmeticException("graph range")
    series += GraphSeries(
        "baseline", "Capital initial", listOf(GraphPoint("start", 0.0, baseline), GraphPoint("end", end, baseline)),
        GraphSeriesKind.LINE, colorIndex = 2, dashed = true
    )
    val notes = mutableListOf<String>()
    var plottedAlternative: InterestEvolution? = null
    var plottedEnd: BigDecimal? = null
    fun noteSampling(evolution: InterestEvolution) {
        val opts = evolution.options
        val m = opts.frequency.periods(opts.days)
        if (!opts.simple && opts.prorata && m > 0 && evolution.years.multiply(m.toBigDecimal()) > BigDecimal("256")) {
            notes += "La courbe au prorata relie un échantillon de frontières de capitalisation."
        }
    }
    noteSampling(model)
    if (option.showComparison) {
        try {
            val alternative = if (option.simple) {
                val compoundOptions = option.copy(simple = false, effective = !option.nominalComparison)
                val compound = CompoundRate.from(model.annualRate, compoundOptions)
                val annual = compound.rate(compoundOptions.effective)
                model.copy(annualRate = annual, options = compoundOptions, endpoint = null)
            } else {
                val rate = CompoundRate.from(model.annualRate, option).rate(!option.nominalComparison)
                model.copy(annualRate = rate, options = option.copy(simple = true), endpoint = null)
            }
            val validEnd = if (alternative.options.simple && alternative.annualRate.signum() < 0)
                minOf(model.years, BigDecimal.ONE.negate().divide(alternative.annualRate, interestPrecision))
            else model.years
            val compound = if (option.simple) alternative.options else option
            val truncated = if (validEnd < model.years)
                "La courbe simple s’arrête au capital nul, à la limite du domaine." else null
            noteSampling(alternative)
            series += interestCurve(alternative, validEnd)
            if (option.simple) notes += compound.graphConvention()
            truncated?.let(notes::add)
            plottedAlternative = alternative
            plottedEnd = validEnd
        } catch (_: IllegalArgumentException) {
            notes += "Le taux commun est hors du domaine du mécanisme comparé."
        } catch (_: ArithmeticException) {
            notes += "Le mécanisme comparé dépasse les limites de représentation."
        }
    }
    return InterestGraph(GraphSnapshot(
        "Évolution du capital", "Durée (${option.duration.label})", "Capital ($symbol)", series
    ), notes.distinct().joinToString("\n").ifEmpty { null }, model, plottedAlternative, plottedEnd)
}

private fun interestCurve(model: InterestEvolution, end: BigDecimal = model.years): GraphSeries {
    val option = model.options
    val ratePeriods = option.frequency.periods(option.days)
    val times = when {
        end.signum() == 0 -> listOf(BigDecimal.ZERO)
        option.simple -> listOf(BigDecimal.ZERO, end)
        option.prorata && ratePeriods > 0 -> {
            val m = ratePeriods.toBigDecimal()
            val periods = end.multiply(m, interestPrecision).setScale(0, RoundingMode.FLOOR)
            val stride = maxOf(BigDecimal.ONE, periods.divide(BigDecimal("256"), 0, RoundingMode.CEILING))
            buildList {
                var index = BigDecimal.ZERO
                while (index < periods) {
                    add(index.divide(m, interestPrecision))
                    index += stride
                }
                val lastBoundary = periods.divide(m, interestPrecision)
                if (lastBoundary < end) add(lastBoundary)
                add(end)
            }
        }
        else -> (0..160).map { end.multiply(it.toBigDecimal(), interestPrecision).divide(BigDecimal("160"), interestPrecision) }
    }
    val points = times.distinctBy { it.stripTrailingZeros() }.mapIndexed { index, time ->
        val capital = if (option.simple && model.annualRate.signum() < 0 &&
            BigDecimal.ONE.add(model.annualRate.multiply(time, interestPrecision)).signum() < 0) BigDecimal.ZERO
        else model.evolutionAt(time).first
        val x = time.multiply(option.durationMultiplier, interestPrecision).toDouble()
        val y = capital.toDouble()
        if (!x.isFinite() || !y.isFinite() || y == 0.0 && capital.signum() != 0) {
            throw ArithmeticException("graph range")
        }
        GraphPoint(index.toString(), x, y)
    }
    val simple = option.simple
    return GraphSeries(
        if (simple) "simple" else "compound",
        if (simple) "Intérêts simples" else "Intérêts composés",
        points, if (points.size == 1) GraphSeriesKind.POINTS else GraphSeriesKind.LINE, if (simple) 0 else 1
    )
}
