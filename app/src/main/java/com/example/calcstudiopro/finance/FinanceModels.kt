package com.example.calcstudiopro.finance

import java.math.BigDecimal
import java.math.RoundingMode

enum class FinanceFamily(val id: String, val label: String, val subtitle: String) {
    INTEREST("interest", "Intérêts", "Simples et composés"),
    LOANS("loans", "Emprunts", "Crédit et amortissement"),
    SAVINGS("savings", "Épargne", "Capital et versements"),
    RETURN("return", "Rendement", "Performance, VAN, TRI"),
    INFLATION("inflation", "Inflation", "Pouvoir d'achat"),
    COMMERCE("commerce", "Commerce", "TVA, marges et remises")
}

data class FinanceSettings(
    val currencySymbol: String = "€",
    val amountDecimals: Int = 2,
    val rateDecimals: Int = 4
) {
    init {
        require(isValidSymbol(currencySymbol))
        require(amountDecimals in DECIMALS && rateDecimals in DECIMALS)
    }

    companion object {
        val DECIMALS = 0..12

        fun isValidSymbol(value: String): Boolean =
            value.isNotBlank() && value.length <= 8 && value.none(Char::isISOControl)
    }
}

enum class FinanceUnit(val id: String, val label: String) {
    NUMBER("number", ""),
    AMOUNT("amount", ""),
    PERCENT("percent", "%"),
    NOMINAL_RATE("nominal-rate", "% nominal"),
    EFFECTIVE_RATE("effective-rate", "% effectif"),
    YEARS("years", "ans"),
    MONTHS("months", "mois"),
    PERIODS("periods", "périodes");

    fun symbol(settings: FinanceSettings): String =
        if (this == AMOUNT) settings.currencySymbol else label
}

enum class FinancePeriodicity(val id: String) {
    MONTHLY("monthly"), QUARTERLY("quarterly"), SEMIANNUAL("semiannual"), ANNUAL("annual")
}

enum class FinancePaymentTiming(val id: String) { START("start"), END("end") }

/** Rates are expressed in percentage points, e.g. 4.25 denotes 4.25%. */
data class FinanceValue(val number: BigDecimal, val unit: FinanceUnit)

data class FinanceFlow(val period: BigDecimal, val amount: BigDecimal)

data class FinanceInputs(
    val unknownId: String? = null,
    val values: Map<String, FinanceValue> = emptyMap(),
    val options: Map<String, String> = emptyMap(),
    val flows: List<FinanceFlow> = emptyList()
)

sealed interface FinanceResult {
    data object Incomplete : FinanceResult
    data class Invalid(val fields: Map<String, String>, val message: String? = null) : FinanceResult
    data class Available(
        val values: Map<String, FinanceValue>,
        val approximate: Boolean = false
    ) : FinanceResult {
        init { require(values.isNotEmpty()) }
    }
    data object NoSolution : FinanceResult
    data object MultipleSolutions : FinanceResult
    data object Indeterminate : FinanceResult
    data object NumericalLimit : FinanceResult
}

data class FinanceVariable(
    val id: String,
    val label: String,
    val unit: FinanceUnit,
    val allowNegative: Boolean = false,
    val explanation: String? = null
)

fun interface FinanceEngine {
    fun calculate(inputs: FinanceInputs): FinanceResult
}

data class FinanceTool(
    val id: String,
    val family: FinanceFamily,
    val label: String,
    val variables: List<FinanceVariable>,
    val initialInputs: FinanceInputs = FinanceInputs(),
    val engine: FinanceEngine? = null,
    val reversible: Boolean = true,
    val acceptsFlows: Boolean = false,
    val optionValues: Map<String, Set<String>> = emptyMap()
) {
    init {
        require(id.matches(Regex("[a-z0-9-]+")))
        require(variables.map { it.id }.distinct().size == variables.size)
        require(reversible == (initialInputs.unknownId != null))
        require(accepts(initialInputs))
    }

    fun accepts(inputs: FinanceInputs): Boolean {
        val unknown = inputs.unknownId
        return (if (reversible) variables.any { it.id == unknown } else unknown == null) &&
            (acceptsFlows || inputs.flows.isEmpty()) &&
            inputs.options.all { (key, value) -> optionValues[key]?.contains(value) == true } &&
            inputs.values.all { (key, value) ->
                key != unknown && variables.any {
                    it.id == key && it.unit == value.unit && (it.allowNegative || value.number.signum() >= 0)
                }
            }
    }
}

fun formatFinanceValue(value: FinanceValue, settings: FinanceSettings): String {
    val number = formatFinanceNumber(value, settings)
    val unit = value.unit.symbol(settings)
    return if (unit.isEmpty()) number else "$number $unit"
}

fun formatFinanceNumber(value: FinanceValue, settings: FinanceSettings): String {
    val decimals = when (value.unit) {
        FinanceUnit.AMOUNT -> settings.amountDecimals
        FinanceUnit.PERCENT, FinanceUnit.NOMINAL_RATE, FinanceUnit.EFFECTIVE_RATE -> settings.rateDecimals
        else -> null
    }
    val number = value.number
    val integerDigits = number.precision().toLong() - number.scale()
    val display = when {
        decimals == null || integerDigits > 1000 -> number
        number.signum() == 0 || integerDigits < -decimals -> BigDecimal.ZERO.setScale(decimals)
        else -> number.setScale(decimals, RoundingMode.HALF_UP)
    }
    return financeDecimalText(display)
}

internal fun financeDecimalText(number: BigDecimal): String {
    val plain = number.scale() <= 1000 && number.precision().toLong() - number.scale() <= 1000
    return (if (plain) number.toPlainString() else number.toString()).replace('.', ',')
}
