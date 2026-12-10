package com.example.calcstudiopro.finance.interest

import com.example.calcstudiopro.finance.*
import java.math.BigDecimal
import java.math.MathContext

internal val interestPrecision = MathContext.DECIMAL128
internal const val INITIAL = "initial"
internal const val FINAL = "final"
internal const val RATE = "rate"
internal const val TIME = "time"
internal const val GAIN = "gain"
internal const val NOMINAL = "nominal-annual"
internal const val EFFECTIVE = "effective-annual"
internal const val RETURN = "total-return"

internal enum class Frequency(val label: String, val periods: Int) {
    ANNUAL("Annuelle", 1), SEMIANNUAL("Semestrielle", 2), QUARTERLY("Trimestrielle", 4),
    MONTHLY("Mensuelle", 12), DAILY("Quotidienne", 365), CONTINUOUS("Continue", 0);

    fun periods(days: Int) = if (this == DAILY) days else periods
}

internal data class InterestOptions(
    val simple: Boolean = false,
    val frequency: Frequency = Frequency.ANNUAL,
    val effective: Boolean = false,
    val duration: FinanceUnit = FinanceUnit.YEARS,
    val days: Int = 365,
    val prorata: Boolean = false,
    val nominalComparison: Boolean = false,
    val showComparison: Boolean = false,
    val granularity: String = "ANNUAL"
) {
    val rateUnit get() = when {
        simple -> FinanceUnit.PERCENT
        effective -> FinanceUnit.EFFECTIVE_RATE
        else -> FinanceUnit.NOMINAL_RATE
    }

    val csvNature get() = if (simple) "InteretsSimples" else "InteretsComposes"

    val durationMultiplier: BigDecimal get() = when (duration) {
        FinanceUnit.MONTHS -> BigDecimal("12")
        FinanceUnit.DAYS -> days.toBigDecimal()
        else -> BigDecimal.ONE
    }

    fun asMap(): Map<String, String> = mapOf(
        "mechanism" to if (simple) "simple" else "compound",
        "frequency" to frequency.name,
        "rateKind" to if (effective) "effective" else "nominal",
        "duration" to duration.id,
        "days" to days.toString(),
        "fraction" to if (prorata) "prorata" else "exponential",
        "comparison" to if (nominalComparison) "nominal" else "effective",
        "showComparison" to showComparison.toString(),
        "granularity" to granularity
    )

    companion object {
        fun read(options: Map<String, String>) = InterestOptions(
            simple = options["mechanism"] == "simple",
            frequency = Frequency.entries.firstOrNull { it.name == options["frequency"] } ?: Frequency.ANNUAL,
            effective = options["rateKind"] == "effective",
            duration = durationUnits.firstOrNull { it.id == options["duration"] } ?: FinanceUnit.YEARS,
            days = if (options["days"] == "360") 360 else 365,
            prorata = options["fraction"] == "prorata",
            nominalComparison = options["comparison"] == "nominal",
            showComparison = options["showComparison"] == "true",
            granularity = options["granularity"] ?: "ANNUAL"
        )
    }
}

internal val durationUnits = listOf(FinanceUnit.YEARS, FinanceUnit.MONTHS, FinanceUnit.DAYS)
internal val interestGranularities = Frequency.entries.filterNot { it == Frequency.CONTINUOUS }.map { it.name } + "CAPITALIZATION"

internal fun interestInputs(options: InterestOptions, capital: String, rate: String, duration: String) = FinanceInputs(
    FINAL,
    mapOf(
        INITIAL to FinanceValue(capital.toBigDecimal(), FinanceUnit.AMOUNT),
        RATE to FinanceValue(rate.toBigDecimal(), options.rateUnit),
        TIME to FinanceValue(duration.toBigDecimal(), options.duration)
    ),
    options.asMap()
)

internal val interestTool = FinanceTool(
    "interest-calculator",
    FinanceFamily.INTEREST,
    "Intérêts",
    listOf(
        FinanceVariable(INITIAL, "Capital initial", FinanceUnit.AMOUNT),
        FinanceVariable(FINAL, "Capital final", FinanceUnit.AMOUNT),
        FinanceVariable(RATE, "Taux annuel", FinanceUnit.PERCENT, allowNegative = true),
        FinanceVariable(TIME, "Durée", FinanceUnit.YEARS),
        FinanceVariable(GAIN, "Intérêts acquis", FinanceUnit.AMOUNT, allowNegative = true)
    ),
    initialInputs = interestInputs(InterestOptions(), "10000", "5", "10"),
    engine = InterestEngine,
    optionValues = mapOf(
        "mechanism" to setOf("simple", "compound"),
        "frequency" to Frequency.entries.map { it.name }.toSet(),
        "rateKind" to setOf("nominal", "effective"),
        "duration" to durationUnits.map { it.id }.toSet(),
        "days" to setOf("360", "365"),
        "fraction" to setOf("prorata", "exponential"),
        "comparison" to setOf("nominal", "effective"),
        "showComparison" to setOf("true", "false"),
        "granularity" to interestGranularities.toSet()
    ),
    complementaryFields = mapOf(INITIAL to GAIN, FINAL to GAIN, RATE to GAIN, TIME to GAIN, GAIN to FINAL),
    displayUnit = { field, options ->
        val active = InterestOptions.read(options)
        when (field.id) {
            TIME -> active.duration
            RATE -> active.rateUnit
            else -> field.unit
        }
    }
)

internal fun changeInterestOptions(sessions: FinanceSessions, new: InterestOptions) {
    val old = InterestOptions.read(sessions.state(interestTool).options)
    sessions.setOptions(interestTool, new.asMap()) { drafts ->
        val updated = drafts.toMutableMap()
        fun convert(id: String, operation: (BigDecimal) -> BigDecimal) {
            val value = drafts[id]?.let(::parseFinanceDraft) ?: return
            updated[id] = try {
                operation(value).toString().replace('.', ',')
            } catch (_: ArithmeticException) {
                "" // An unavailable conversion calls for a new value, never a reinterpretation.
            }
        }
        if (old.durationMultiplier != new.durationMultiplier) convert(TIME) {
            it.multiply(new.durationMultiplier).divide(old.durationMultiplier, interestPrecision)
        }
        if (old.effective != new.effective && !old.simple && !new.simple) convert(RATE) {
            CompoundRate.from(it.movePointLeft(2), old).rate(new.effective).movePointRight(2)
        }
        updated
    }
}
