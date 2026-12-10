package com.example.calcstudiopro.finance

import java.math.BigDecimal
import java.math.MathContext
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
        require(amountDecimals in AMOUNT_DECIMALS && rateDecimals in RATE_DECIMALS)
    }

    companion object {
        val AMOUNT_DECIMALS = 0..2
        val RATE_DECIMALS = 0..4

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
    DAYS("days", "jours"),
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
    data class Explained(val status: FinanceResult, val message: String) : FinanceResult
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
    val optionValues: Map<String, Set<String>> = emptyMap(),
    val complementaryFields: Map<String, String> = emptyMap(),
    val displayUnit: (FinanceVariable, Map<String, String>) -> FinanceUnit = { field, _ -> field.unit }
) {
    init {
        require(id.matches(Regex("[a-z0-9-]+")))
        require(variables.map { it.id }.distinct().size == variables.size)
        require(reversible == (initialInputs.unknownId != null))
        require(accepts(initialInputs))
    }

    fun isEditable(variableId: String, unknown: String?): Boolean =
        variableId != unknown && variableId != complementaryFields[unknown]

    fun accepts(inputs: FinanceInputs): Boolean {
        val unknown = inputs.unknownId
        return (if (reversible) variables.any { it.id == unknown } else unknown == null) &&
            (acceptsFlows || inputs.flows.isEmpty()) &&
            inputs.options.all { (key, value) -> optionValues[key]?.contains(value) == true } &&
            inputs.values.all { (key, value) ->
                isEditable(key, unknown) && variables.any {
                    it.id == key && displayUnit(it, inputs.options) == value.unit &&
                        (it.allowNegative || value.number.signum() >= 0)
                }
            }
    }
}

fun formatFinanceValue(value: FinanceValue, settings: FinanceSettings): String {
    val number = presentFinanceNumber(value, settings).label
    val unit = when {
        value.unit == FinanceUnit.YEARS && value.number.abs() < BigDecimal("2") -> "an"
        value.unit == FinanceUnit.DAYS && value.number.abs() < BigDecimal("2") -> "jour"
        else -> financeDisplayUnit(value.unit, settings)
    }
    return if (unit.isEmpty()) number else "$number $unit"
}

internal fun financeDisplayUnit(unit: FinanceUnit, settings: FinanceSettings): String = when (unit) {
    FinanceUnit.NOMINAL_RATE, FinanceUnit.EFFECTIVE_RATE -> "%"
    else -> unit.symbol(settings)
}

internal data class FinanceNumberPresentation(val text: String, val roundedToZero: Boolean) {
    val label: String get() = if (roundedToZero) "≈ $text" else text
}

internal fun presentFinanceNumber(value: FinanceValue, settings: FinanceSettings): FinanceNumberPresentation {
    val decimals = when (value.unit) {
        FinanceUnit.AMOUNT -> settings.amountDecimals
        FinanceUnit.PERCENT, FinanceUnit.NOMINAL_RATE, FinanceUnit.EFFECTIVE_RATE -> settings.rateDecimals
        FinanceUnit.YEARS, FinanceUnit.MONTHS, FinanceUnit.DAYS, FinanceUnit.PERIODS, FinanceUnit.NUMBER -> 2
    }
    val number = value.number
    val integerDigits = number.precision().toLong() - number.scale()
    if (number.signum() != 0 && integerDigits > 9) {
        val scientific = BigDecimal(number.unscaledValue(), number.precision() - 1)
            .round(MathContext(decimals + 1, RoundingMode.HALF_UP))
        val exponent = integerDigits - 1 + if (scientific.abs() >= BigDecimal.TEN) 1 else 0
        val mantissa = if (scientific.abs() >= BigDecimal.TEN) scientific.movePointLeft(1) else scientific
        return FinanceNumberPresentation("${financeDecimalText(mantissa.stripTrailingZeros())}E$exponent", false)
    }
    val display = when {
        number.signum() == 0 || integerDigits < -decimals -> BigDecimal.ZERO.setScale(decimals)
        else -> number.setScale(decimals, RoundingMode.HALF_UP)
    }
    val unpadded = when (value.unit) {
        FinanceUnit.AMOUNT, FinanceUnit.PERCENT, FinanceUnit.NOMINAL_RATE, FinanceUnit.EFFECTIVE_RATE -> display
        else -> display.stripTrailingZeros()
    }
    val parts = unpadded.abs().toPlainString().split('.', limit = 2)
    val whole = parts[0].reversed().chunked(3).joinToString("\u202F").reversed()
    val negative = number.signum() < 0
    val text = (if (negative) "-" else "") + whole + if (parts.size == 2) ",${parts[1]}" else ""
    return FinanceNumberPresentation(text, number.signum() != 0 && display.signum() == 0)
}

internal fun normalizeFinanceDraft(text: String): String =
    text.trim().replace(" ", "").replace("\u202F", "").replace("\u00A0", "").replace('−', '-')

internal val incompleteFinanceNumber = Regex("[+-]?(?:[.,]|[0-9]+[.,]|[0-9.,]+[eE][+-]?)?")

internal fun parseFinanceDraft(text: String): BigDecimal? {
    val normalized = normalizeFinanceDraft(text)
    if (incompleteFinanceNumber.matches(normalized)) return null
    return normalized.replace(',', '.').toBigDecimalOrNull()
}

internal fun financeDecimalText(number: BigDecimal): String {
    val plain = number.scale() <= 1000 && number.precision().toLong() - number.scale() <= 1000
    return (if (plain) number.toPlainString() else number.toString()).replace('.', ',')
}
