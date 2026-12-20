package com.example.calcstudiopro.domain

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.personal.PersonalFunction
import com.example.calcstudiopro.personal.PersonalFunctionEvaluationContext
import com.example.calcstudiopro.personal.logicReservedNames
import kotlin.math.*

internal class PersonalCalculationException(message: String) : IllegalArgumentException(message)

class CalculatorEngine {
    internal fun evaluatePersonal(
        expression: String, context: PersonalFunctionEvaluationContext, function: PersonalFunction? = null,
        arguments: List<Double> = emptyList()
    ): CalculationEvaluation<Double> {
        val result = evaluatePersonalTyped(expression, context, function, arguments)
        return CalculationEvaluation(result.scalar.number(), result.pair)
    }

    internal fun evaluatePersonalTyped(
        expression: String, context: PersonalFunctionEvaluationContext, function: PersonalFunction? = null,
        arguments: List<Double> = emptyList()
    ): CalculationEvaluation<ScientificValue> {
        val state = EvaluationState()
        return if (function == null) Parser(expression, context.angleUnit, context, state).parse()
        else CalculationEvaluation(evaluateFunction(function, arguments.map { ScientificValue.Number(it) }, context, state))
    }

    internal fun analyzeCalls(definition: String, parameters: List<String>, context: PersonalFunctionEvaluationContext): List<CallSite>? {
        val state = EvaluationState(analysis = true)
        return try {
            Parser(definition, context.angleUnit, context, state,
                parameters.associateWith { ScientificValue.Number(1.0) }, definitionMode = true).parse()
            state.calls.toList()
        } catch (_: IllegalArgumentException) { null }
    }

    private fun evaluateFunction(
        function: PersonalFunction, arguments: List<ScientificValue>,
        context: PersonalFunctionEvaluationContext, state: EvaluationState
    ): ScientificValue {
        function.parameters.firstOrNull { it in logicReservedNames }?.let {
            throw PersonalCalculationException("Paramètre réservé dans ${function.name} : $it")
        }
        if (arguments.size < function.parameters.size) throw PersonalCalculationException("${function.name} : pas assez de paramètres")
        if (arguments.size > function.parameters.size) throw PersonalCalculationException("${function.name} : trop de paramètres")
        if (function.id in state.active) throw PersonalCalculationException("Appel circulaire de fonctions")
        if (state.active.size >= EvaluationState.MAX_CALLS) throw PersonalCalculationException("Limite de calcul dépassée")
        state.active.add(function.id)
        try {
            val locals = function.parameters.zip(arguments).toMap()
            // Check the whole definition before executing any branch.
            if (state.validated.add(function)) {
                Parser(function.definition, context.angleUnit, context, state, locals,
                    definitionMode = true, syntaxOnly = true).parse()
            }
            return Parser(function.definition, context.angleUnit, context, state, locals, definitionMode = true).parse().scalar
        } catch (e: PersonalCalculationException) {
            if (e.message?.contains(" dans ") != true &&
                (e.message?.startsWith("Variable inconnue") == true ||
                 e.message?.startsWith("Mémoire inconnue") == true ||
                 e.message?.startsWith("Fonction inconnue") == true)) {
                throw PersonalCalculationException("${e.message} dans ${function.name}")
            }
            throw e
        } catch (e: IllegalArgumentException) {
            val message = if (e.message == "Division par zéro") "Division par zéro dans ${function.name}"
                else if (e.message in setOf("Logarithme invalide", "Racine carrée invalide", "Tangente indéfinie",
                        "Arcsinus invalide", "Arccosinus invalide", "Factorielle invalide", "Résultat non fini"))
                    "${e.message} dans ${function.name}"
                else "Syntaxe incorrecte dans ${function.name}"
            throw PersonalCalculationException(message)
        } finally { state.active.removeAt(state.active.lastIndex) }
    }

    internal data class CallSite(val name: String, val start: Int, val end: Int)

    private class EvaluationState(val analysis: Boolean = false) {
        val active = mutableListOf<String>()
        val calls = mutableListOf<CallSite>()
        val validated = mutableSetOf<PersonalFunction>()
        private var depth = 0
        private var steps = 0
        fun <T> nested(block: () -> T): T {
            if (++steps > MAX_STEPS || depth >= MAX_DEPTH) throw PersonalCalculationException("Limite de calcul dépassée")
            depth++
            return try { block() } finally { depth-- }
        }
        companion object {
            const val MAX_DEPTH = 96
            const val MAX_CALLS = 32
            const val MAX_STEPS = 100_000
            const val MAX_SOURCE_LENGTH = 100_000
        }
    }

    fun evaluate(expression: String, angleUnit: AngleUnit = AngleUnit.DEGREES): Double =
        evaluateResult(expression, angleUnit).scalar

    fun evaluateResult(expression: String, angleUnit: AngleUnit = AngleUnit.DEGREES): CalculationEvaluation<Double> {
        val normalized = expression.replace("×", "*").replace("÷", "/").replace("−", "-").replace("π", "pi")
        val result = Parser(normalized, angleUnit).parse()
        return CalculationEvaluation(result.scalar.number(), result.pair)
    }

    private class Parser(
        input: String, private val angleUnit: AngleUnit,
        private val context: PersonalFunctionEvaluationContext? = null,
        private val state: EvaluationState = EvaluationState(),
        private val locals: Map<String, ScientificValue> = emptyMap(),
        private val definitionMode: Boolean = false,
        syntaxOnly: Boolean = false
    ) {
        private val input = if (context == null) input else input.replace('×', '*').replace('÷', '/').replace('−', '-')
        private var pos = 0
        private var commaIsDecimal = !definitionMode
        private var executing = !syntaxOnly && !state.analysis
        private var euclideanSpan: EuclideanSpan? = null
        private fun number(value: Double): ScientificValue = ScientificValue.Number(value)
        private fun bool(value: Boolean): ScientificValue = ScientificValue.BooleanValue(value)
        private fun <T> suppressed(block: () -> T): T {
            val previous = executing
            executing = false
            return try { block() } finally { executing = previous }
        }

        fun parse(): CalculationEvaluation<ScientificValue> {
            if (input.length > EvaluationState.MAX_SOURCE_LENGTH) throw PersonalCalculationException("Limite de calcul dépassée")
            val result = parseExpression()
            skipSpaces()
            if (!definitionMode && pos < input.length && isLogicStart()) {
                throw PersonalCalculationException("Construction réservée aux fonctions personnelles")
            }
            require(pos == input.length) { "Expression invalide" }
            if (executing) result.number()
            return CalculationEvaluation(result, euclideanSpan?.takeIf { it.isWholeExpression(input) }?.result)
        }

        private fun parseExpression(): ScientificValue = state.nested {
            if (definitionMode) parseOr() else parseSum()
        }

        // Logical precedence is lower than comparisons and arithmetic.
        private fun parseOr(): ScientificValue {
            var value = parseAnd()
            while (match("OR") || match("||") || match("∨")) {
                val left = executing && value.condition()
                val right = if (executing && left) suppressed { parseAnd() } else parseAnd()
                value = if (executing) bool(left || right.condition()) else number(0.0)
            }
            return value
        }

        private fun parseAnd(): ScientificValue {
            var value = parseNot()
            while (match("AND") || match("&&") || match("∧")) {
                val left = executing && value.condition()
                val right = if (executing && !left) suppressed { parseNot() } else parseNot()
                value = if (executing) bool(left && right.condition()) else number(0.0)
            }
            return value
        }

        private fun parseNot(): ScientificValue = state.nested {
            if (match("NOT") || match("¬") || (!peek("!=") && match("!"))) {
                val value = parseNot()
                if (executing) bool(!value.condition()) else number(0.0)
            } else parseComparison()
        }

        private fun parseComparison(): ScientificValue {
            var left = parseSum()
            var result = true
            var compared = false
            while (true) {
                val operator = listOf("<=", ">=", "!=", "==", "≠", "≤", "≥", "=", "<", ">")
                    .firstOrNull { match(it) } ?: break
                compared = true
                val right = if (executing && !result) suppressed { parseSum() } else parseSum()
                if (executing && result) {
                    val a = left.number()
                    val b = right.number()
                    result = when (operator) {
                        "=", "==" -> a == b
                        "!=", "≠" -> a != b
                        "<" -> a < b
                        ">" -> a > b
                        "<=", "≤" -> a <= b
                        else -> a >= b
                    }
                }
                left = right
            }
            return if (compared && executing) bool(result) else left
        }

        private fun parseSum(): ScientificValue {
            var value = parseTerm()
            while (true) {
                val op = when {
                    match("+") -> "+"
                    match("-") -> "-"
                    else -> return value
                }
                val start = pos
                val right = parseTerm()
                if (executing) {
                    val rightText = input.substring(start, pos).trim()
                    val a = value.number()
                    val b = right.number()
                    val delta = if (rightText.endsWith("%") || rightText.endsWith("‰")) a * b else b
                    value = number(if (op == "+") a + delta else a - delta)
                }
            }
        }

        private fun parseTerm(): ScientificValue {
            skipSpaces()
            val termStart = pos
            var factorStart = pos
            var value = parseUnary()
            var implicit = isNumericLiteral(input.substring(factorStart, pos))
            while (true) {
                when {
                    match("*") -> {
                        factorStart = pos
                        val right = parseUnary()
                        if (executing) value = number(value.number() * right.number())
                        implicit = isNumericLiteral(input.substring(factorStart, pos))
                    }
                    match("/") -> {
                        val divisor = parseUnary()
                        if (executing) {
                            require(divisor.number() != 0.0) { "Division par zéro" }
                            value = number(value.number() / divisor.number())
                        }
                        implicit = false
                    }
                    match(EuclideanDivision.OPERATOR.toString()) -> {
                        val left = input.substring(termStart, pos - 1)
                        val rightStart = pos
                        val divisor = parseUnary()
                        if (executing) {
                            val pair = EuclideanDivision.divideDecimal(value.number(), divisor.number(), left, input.substring(rightStart, pos))
                            value = number(pair.scalar.toDouble())
                            euclideanSpan = EuclideanSpan(termStart, pos, pair)
                        }
                        implicit = false
                    }
                    implicit && startsFunctionCall() -> {
                        val right = parseUnary()
                        if (executing) value = number(value.number() * right.number())
                        implicit = false
                    }
                    else -> return value
                }
            }
        }

        private fun parseUnary(): ScientificValue = state.nested {
            when {
                match("+") -> parseUnary()
                match("-") -> {
                    val value = parseUnary()
                    if (executing) number(-value.number()) else number(0.0)
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): ScientificValue {
            val base = parsePostfix()
            return if (match("^")) {
                val exponent = parseUnary()
                if (executing) number(base.number().pow(exponent.number())) else number(0.0)
            } else base
        }

        private fun parsePostfix(): ScientificValue {
            var value = parsePrimary()
            while (true) {
                skipSpaces()
                when {
                    definitionMode && peek("!=") -> return value
                    eat('!') -> if (executing) {
                        val n = value.number()
                        require(n >= 0.0 && n <= 170.0 && n % 1.0 == 0.0) { "Factorielle invalide" }
                        var factorial = 1.0
                        for (i in 2..n.toInt()) factorial *= i
                        value = number(factorial)
                    }
                    eat('%') -> if (executing) value = number(value.number() / 100.0)
                    eat('‰') -> if (executing) value = number(value.number() / 1000.0)
                    else -> return value
                }
            }
        }

        private fun parsePrimary(): ScientificValue {
            skipSpaces()
            if (context != null && eat('π')) return number(PI)
            if (eat('(')) {
                val value = parseExpression()
                skipSpaces()
                require(eat(')')) { "Parenthèse fermante manquante" }
                return value
            }
            if (pos < input.length && (input[pos].isLetter() || input[pos] == '_')) {
                val start = pos++
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_')) pos++
                val name = input.substring(start, pos)
                val end = pos
                skipSpaces()
                if (definitionMode && name in forbiddenCommands) throw PersonalCalculationException("Opération interdite : $name")
                if (eat('(')) return parseCall(name, start, end)
                locals[name]?.let { return it }
                if (!executing) return number(0.0)
                if (definitionMode && name == "TRUE") return bool(true)
                if (definitionMode && name == "FALSE") return bool(false)
                if (name in forbiddenCommands || name in logicNames) {
                    throw PersonalCalculationException("Opération interdite : $name")
                }
                context?.memories?.entries?.firstOrNull { it.key.toString() == name }?.value?.let { value ->
                    return number(when (value) {
                        is CalculatorValue.Integer -> value.value.toDouble()
                        is CalculatorValue.Decimal -> value.value
                    })
                }
                if (name == "pi") return number(PI)
                if (name == "e") return number(E)
                if (name.length == 1 && name[0] in 'a'..'z') throw PersonalCalculationException("Mémoire inconnue : $name")
                throw PersonalCalculationException("Variable inconnue : $name")
            }
            return parseNumber()
        }

        private fun parseCall(name: String, start: Int, end: Int): ScientificValue {
            if (state.analysis) state.calls.add(CallSite(name, start, end))
            if (definitionMode && name in logicNames && name !in setOf("IF", "APPROX"))
                throw PersonalCalculationException("Opération interdite : $name")
            if (context == null && name != "pow" && name !in unaryNames) throw IllegalArgumentException("Fonction inconnue")
            if (!definitionMode && name in logicNames && context?.functions?.findByName(name) == null)
                throw PersonalCalculationException("Construction réservée aux fonctions personnelles : $name")
            // Preserve the historical decimal comma inside unary native calls in the legacy parser.
            val previous = commaIsDecimal
            commaIsDecimal = context == null && name != "pow"
            val args = mutableListOf<ScientificValue>()
            try {
                skipSpaces()
                if (!eat(')')) {
                    while (true) {
                        val index = args.size
                        val condition = if (definitionMode && name == "IF" && index > 0 && executing)
                            args.first().condition() else false
                        val skip = definitionMode && name == "IF" && executing &&
                            ((index == 1 && !condition) || (index == 2 && condition))
                        args.add(if (skip) suppressed { parseExpression() } else parseExpression())
                        skipSpaces()
                        if (eat(')')) break
                        require(eat(',')) { "Séparateur d'arguments attendu" }
                    }
                }
            } finally { commaIsDecimal = previous }
            if (definitionMode && name in setOf("IF", "APPROX")) {
                if (args.size != 3) throw PersonalCalculationException("$name : 3 paramètres attendus")
                if (!executing) return number(0.0)
                if (name == "IF") return if (args[0].condition()) args[1] else args[2]
                val tolerance = args[2] as? ScientificValue.Number
                    ?: throw PersonalCalculationException("Tolérance APPROX invalide")
                if (!tolerance.value.isFinite() || tolerance.value < 0.0)
                    throw PersonalCalculationException("Tolérance APPROX invalide")
                return bool(abs(args[0].number() - args[1].number()) <= tolerance.value)
            }
            if (!executing) return number(0.0)
            context?.functions?.findByName(name)?.let { return CalculatorEngine().evaluateFunction(it, args, context, state) }
            if (name == "pow") {
                require(args.size == 2) { "La fonction pow attend exactement deux arguments" }
                return number(args[0].number().pow(args[1].number()))
            }
            if (name in unaryNames) {
                require(args.size == 1) { "Nombre de paramètres incorrect" }
                return number(applyUnary(name, args[0].number()))
            }
            throw PersonalCalculationException("Fonction inconnue : $name")
        }

        private fun applyUnary(name: String, argument: Double): Double = when (name) {
                    "ln" -> {
                        require(argument > 0.0) {
                            "Logarithme invalide"
                        }
                        ln(argument)
                    }

                    "log" -> {
                        require(argument > 0.0) {
                            "Logarithme invalide"
                        }
                        log10(argument)
                    }

                    "exp" -> exp(argument)
                    "sqrt" -> {
                        require(argument >= 0.0) {
                            "Racine carrée invalide"
                        }
                        sqrt(argument)
                    }

                    "sin" -> sin(angleUnit.toRadians(argument))
                    "cos" -> cos(angleUnit.toRadians(argument))
                    "tan" -> {
                        val radians = angleUnit.toRadians(argument)
                        require(kotlin.math.abs(cos(radians)) > 1e-12) {
                            "Tangente indéfinie"
                        }
                        tan(radians)
                    }


                    "asin" -> {
                        require(argument in -1.0..1.0) {
                            "Arcsinus invalide"
                        }
                        angleUnit.fromRadians(asin(argument))
                    }

                    "acos" -> {
                        require(argument in -1.0..1.0) {
                            "Arccosinus invalide"
                        }
                        angleUnit.fromRadians(acos(argument))
                    }

                    "atan" -> angleUnit.fromRadians(atan(argument))

                    else -> throw IllegalArgumentException(
                        "Fonction inconnue"
                    )
                }


        private fun parseNumber(): ScientificValue {
            val start = pos
            var decimalFound = false
            while (pos < input.length) {
                val c = input[pos]
                when {
                    c.isDigit() -> pos++
                    (c == '.' || (c == ',' && commaIsDecimal)) && !decimalFound -> { decimalFound = true; pos++ }
                    else -> break
                }
            }
            require(pos > start) { "Nombre attendu" }
            val text = input.substring(start, pos)
            require(text != ".") { "Nombre invalide" }
            return if (!executing) number(0.0) else number(text.replace(',', '.').toDouble())
        }

        private fun startsFunctionCall(): Boolean {
            if (pos >= input.length || !(input[pos].isLetter() || context != null && input[pos] == '_')) return false
            var end = pos
            while (end < input.length && (input[end].isLetterOrDigit() || input[end] == '_')) end++
            val name = input.substring(pos, end)
            if (context == null && name !in unaryNames && name != "pow") return false
            while (end < input.length && input[end].isWhitespace()) end++
            return end < input.length && input[end] == '('
        }

        private fun isNumericLiteral(value: String): Boolean {
            val text = value.trim().removePrefix("-").removePrefix("+")
            if (text.isEmpty()) return false
            var decimalFound = false
            for (c in text) when {
                c.isDigit() -> Unit
                (c == '.' || c == ',') && !decimalFound -> decimalFound = true
                else -> return false
            }
            return true
        }

        private fun isLogicStart(): Boolean =
            listOf("<", ">", "=", "!=", "≠", "≤", "≥", "&&", "||", "∧", "∨", "¬").any { peek(it) } ||
                listOf("AND", "OR", "NOT").any { wordAt(it) }

        private fun wordAt(word: String): Boolean {
            if (!input.startsWith(word, pos)) return false
            fun identifier(c: Char) = c.isLetterOrDigit() || c == '_'
            return (pos == 0 || !identifier(input[pos - 1])) &&
                (pos + word.length == input.length || !identifier(input[pos + word.length]))
        }

        private fun match(token: String): Boolean {
            skipSpaces()
            if (token.first().isLetter()) {
                if (!wordAt(token)) return false
            } else if (!input.startsWith(token, pos)) return false
            pos += token.length
            return true
        }

        private fun peek(token: String): Boolean = input.startsWith(token, pos)
        private fun eat(char: Char): Boolean {
            if (pos < input.length && input[pos] == char) { pos++; return true }
            return false
        }

        private fun skipSpaces() {
            while (pos < input.length) {
                if (input[pos].isWhitespace()) pos++
                else if (definitionMode && input.startsWith("//", pos)) {
                    pos += 2
                    while (pos < input.length && input[pos] != '\n' && input[pos] != '\r') pos++
                } else return
            }
        }

        private val unaryNames = setOf("ln", "log", "exp", "sqrt", "sin", "cos", "tan", "asin", "acos", "atan")
        private val logicNames = logicReservedNames
        private val forbiddenCommands = setOf("ANS", "STO", "RCL", "CLM", "DEG", "RAD", "FOR", "WHILE",
            "B2", "B8", "B10", "B16", "FRAC", "DEC", "NRM", "SCI")
    }
}
