
package com.example.calcstudiopro.domain

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.personal.PersonalFunction
import com.example.calcstudiopro.personal.PersonalFunctionEvaluationContext
import com.example.calcstudiopro.personal.PersonalFunctionLookup
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.asin
import kotlin.math.acos
import kotlin.math.atan

internal class PersonalCalculationException(message: String) : IllegalArgumentException(message)

class CalculatorEngine {

    internal fun evaluatePersonal(
        expression: String, context: PersonalFunctionEvaluationContext, function: PersonalFunction? = null,
        arguments: List<Double> = emptyList()
    ): CalculationEvaluation<Double> {
        val state = EvaluationState()
        return if (function == null) Parser(expression, context.angleUnit, context, state).parse()
        else CalculationEvaluation(evaluateFunction(function, arguments, context, state))
    }

    /** Source offsets refer to the unmodified definition, including comments and whitespace. */
    internal fun analyzeCalls(definition: String, parameters: List<String>, context: PersonalFunctionEvaluationContext): List<CallSite>? {
        val state = EvaluationState(analysis = true)
        return try {
            Parser(definition, context.angleUnit, context, state, parameters.associateWith { 1.0 }, definitionMode = true).parse()
            state.calls.toList()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun evaluateFunction(
        function: PersonalFunction, arguments: List<Double>, context: PersonalFunctionEvaluationContext, state: EvaluationState
    ): Double {
        if (arguments.size < function.parameters.size) throw PersonalCalculationException("${function.name} : pas assez de paramètres")
        if (arguments.size > function.parameters.size) throw PersonalCalculationException("${function.name} : trop de paramètres")
        if (function.id in state.active) throw PersonalCalculationException("Appel circulaire de fonctions")
        if (state.active.size >= EvaluationState.MAX_CALLS) throw PersonalCalculationException("Limite de calcul dépassée")
        state.active.add(function.id)
        try {
            val locals = function.parameters.zip(arguments).toMap()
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
        } finally {
            state.active.removeAt(state.active.lastIndex)
        }
    }

    internal data class CallSite(val name: String, val start: Int, val end: Int)

    private class EvaluationState(val analysis: Boolean = false) {
        val active = mutableListOf<String>()
        val calls = mutableListOf<CallSite>()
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
        val normalized = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")

        val parser = Parser(normalized, angleUnit)
        return parser.parse()
    }

    private class Parser(
        input: String,
        private val angleUnit: AngleUnit,
        private val context: PersonalFunctionEvaluationContext? = null,
        private val state: EvaluationState = EvaluationState(),
        private val locals: Map<String, Double> = emptyMap(),
        private val definitionMode: Boolean = false
    ) {
        private val input = if (context == null) input else input.replace('×', '*').replace('÷', '/').replace('−', '-')
        private var pos = 0
        private var commaIsDecimal = !definitionMode

        private var euclideanSpan: EuclideanSpan? = null

        fun parse(): CalculationEvaluation<Double> {
            if (input.length > EvaluationState.MAX_SOURCE_LENGTH) throw PersonalCalculationException("Limite de calcul dépassée")
            val result = parseExpression()
            skipSpaces()

            require(pos == input.length) {
                "Expression invalide"
            }
            require(result.isFinite()) {
                "Résultat non fini"
            }
            return CalculationEvaluation(result, euclideanSpan?.takeIf { it.isWholeExpression(input) }?.result)
        }

        // Addition et soustraction
        private fun parseExpression(): Double = state.nested { parseExpressionBody() }

        private fun parseExpressionBody(): Double {
            var value = parseTerm()

            while (true) {
                skipSpaces()
                when {
                    eat('+') -> {
                        val start = pos
                        val right = parseTerm()
                        val rightText = input.substring(start, pos).trim()
                        value += if (rightText.endsWith("%") || rightText.endsWith("‰")) {
                            value * right
                        } else {
                            right
                        }
                    }

                    eat('-') -> {
                        val start = pos
                        val right = parseTerm()
                        val rightText = input.substring(start, pos).trim()
                        value -= if (rightText.endsWith("%") || rightText.endsWith("‰")) {
                            value * right
                        } else {
                            right
                        }
                    }

                    else -> return value
                }
            }
        }

        // Multiplication et division
        private fun parseTerm(): Double {
            skipSpaces()
            val termStart = pos
            var factorStart = pos
            var value = parseUnary()
            var canImplicitlyMultiplyFunction =
                isNumericLiteral(input.substring(factorStart, pos))

            while (true) {
                skipSpaces()
                when {
                    eat('*') -> {
                        factorStart = pos
                        value *= parseUnary()
                        canImplicitlyMultiplyFunction =
                            isNumericLiteral(input.substring(factorStart, pos))
                    }

                    eat('/') -> {
                        val divisor = parseUnary()
                        require(state.analysis || divisor != 0.0) {
                            "Division par zéro"
                        }
                        value = if (state.analysis) 1.0 else value / divisor
                        canImplicitlyMultiplyFunction = false
                    }

                    eat(EuclideanDivision.OPERATOR) -> {
                        val left = input.substring(termStart, pos - 1)
                        val rightStart = pos
                        val divisor = parseUnary()
                        if (!state.analysis) {
                            val pair = EuclideanDivision.divideDecimal(value, divisor, left, input.substring(rightStart, pos))
                            value = pair.scalar.toDouble()
                            euclideanSpan = EuclideanSpan(termStart, pos, pair)
                        }
                        canImplicitlyMultiplyFunction = false
                    }

                    canImplicitlyMultiplyFunction && startsFunctionCall() -> {
                        value *= parseUnary()
                        canImplicitlyMultiplyFunction = false
                    }

                    else -> return value
                }
            }
        }

        private fun isNumericLiteral(value: String): Boolean {
            val number = value.trim().removePrefix("-").removePrefix("+")
            if (number.isEmpty()) return false

            var decimalFound = false
            for (character in number) {
                when {
                    character.isDigit() -> Unit
                    (character == '.' || character == ',') && !decimalFound -> decimalFound = true
                    else -> return false
                }
            }
            return true
        }

        private fun startsFunctionCall(): Boolean {
            if (pos >= input.length || !(input[pos].isLetter() || context != null && input[pos] == '_')) return false

            if (context != null) {
                var end = pos + 1
                while (end < input.length && (input[end].isLetterOrDigit() || input[end] == '_')) end++
                while (end < input.length && input[end].isWhitespace()) end++
                return end < input.length && input[end] == '('
            }

            var nameEnd = pos
            while (nameEnd < input.length && input[nameEnd].isLetter()) nameEnd++
            val name = input.substring(pos, nameEnd)
            if (name !in setOf("ln", "log", "exp", "sqrt", "pow", "sin", "cos", "tan", "asin", "acos", "atan")) {
                return false
            }

            while (nameEnd < input.length && input[nameEnd].isWhitespace()) nameEnd++
            return nameEnd < input.length && input[nameEnd] == '('
        }
        // Signes + et -
        private fun parseUnary(): Double = state.nested { parseUnaryBody() }

        private fun parseUnaryBody(): Double {
            skipSpaces()
            return when {
                eat('+') -> parseUnary()
                eat('-') -> -parseUnary()
                else -> parsePower()
            }
        }

        // Puissance, associativité à droite
        private fun parsePower(): Double {
            val base = parsePostfix()
            skipSpaces()

            return if (eat('^')) {
                base.pow(parseUnary())
            } else {
                base
            }
        }

        // Factorielle et pourcentage postfixés
        private fun parsePostfix(): Double {
            var value = parsePrimary()

            while (true) {
                skipSpaces()
                when {
                    eat('!') -> {
                        require(state.analysis || value >= 0.0 &&
                                value <= 170.0 &&
                                value % 1.0 == 0.0) {
                            "Factorielle invalide"
                        }
                        var factorial = 1.0
                        for (i in 2..if (state.analysis) 1 else value.toInt()) {
                            factorial *= i
                        }
                        value = factorial
                    }

                    eat('%') -> value /= 100.0
                    eat('‰') -> value /= 1000.0
                    else -> return value
                }
            }
        }

        // Nombres, constantes, fonctions et parenthèses
        private fun parsePrimary(): Double {
            skipSpaces()

            if (context != null) return parsePersonalPrimary()

            if (eat('(')) {
                val value = parseExpression()
                skipSpaces()
                require(eat(')')) {
                    "Parenthèse fermante manquante"
                }
                return value
            }

            if (pos < input.length && input[pos].isLetter()) {
                val start = pos
                while (pos < input.length && input[pos].isLetter()) {
                    pos++
                }
                val name = input.substring(start, pos)

                when (name) {
                    "pi" -> return PI
                    "e" -> return kotlin.math.E
                }

                skipSpaces()
                require(eat('(')) {
                    "Parenthèse ouvrante manquante"
                }

                if (name == "pow") {
                    return parsePowFunction()
                }

                val argument = parseExpressionWithCommaDecimal(true)
                skipSpaces()
                require(eat(')')) {
                    "Parenthèse fermante manquante"
                }

                return applyUnary(name, argument)
            }

            return parseNumber()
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

        private fun parsePersonalPrimary(): Double {
            if (eat('π')) return 1.0.takeIf { state.analysis } ?: PI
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
                if (definitionMode && name in forbiddenCommands) {
                    throw PersonalCalculationException("Opération interdite : $name")
                }
                if (eat('(')) {
                    if (state.analysis && name in locals) throw IllegalArgumentException("Paramètre appelé comme fonction")
                    if (state.analysis) state.calls.add(CallSite(name, start, end))
                    val args = mutableListOf<Double>()
                    val previous = commaIsDecimal
                    commaIsDecimal = false
                    try {
                        skipSpaces()
                        if (!eat(')')) {
                            while (true) {
                                args.add(parseExpression())
                                skipSpaces()
                                if (eat(')')) break
                                require(eat(',')) { "Séparateur d'arguments attendu" }
                            }
                        }
                    } finally {
                        commaIsDecimal = previous
                    }
                    if (state.analysis) return 1.0
                    val personal = context!!.functions.findByName(name)
                    if (personal != null) return CalculatorEngine().evaluateFunction(personal, args, context, state)
                    if (name == "pow") {
                        require(args.size == 2) { "La fonction pow attend exactement deux arguments" }
                        return args[0].pow(args[1])
                    }
                    if (name in unaryNames) {
                        require(args.size == 1) { "Nombre de paramètres incorrect" }
                        return applyUnary(name, args[0])
                    }
                    throw PersonalCalculationException("Fonction inconnue : $name")
                }
                locals[name]?.let { return it }
                if (state.analysis) return 1.0
                if (name in forbiddenCommands) {
                    throw PersonalCalculationException("Opération interdite : $name")
                }
                context!!.memories.entries.firstOrNull { it.key.toString() == name }?.value?.let { value ->
                    return when (value) {
                        is CalculatorValue.Integer -> value.value.toDouble()
                        is CalculatorValue.Decimal -> value.value
                    }
                }
                if (name == "pi") return PI
                if (name == "e") return kotlin.math.E
                if (name.length == 1 && name[0] in 'a'..'z') throw PersonalCalculationException("Mémoire inconnue : $name")
                throw PersonalCalculationException("Variable inconnue : $name")
            }
            return parseNumber()
        }

        private val unaryNames = setOf("ln", "log", "exp", "sqrt", "sin", "cos", "tan", "asin", "acos", "atan")
        private val forbiddenCommands = setOf("ANS", "STO", "RCL", "CLM", "DEG", "RAD", "FOR", "WHILE",
            "B2", "B8", "B10", "B16", "FRAC", "DEC", "NRM", "SCI")

        private fun parseExpressionWithCommaDecimal(enabled: Boolean): Double {
            val previous = commaIsDecimal
            commaIsDecimal = enabled
            return try {
                parseExpression()
            } finally {
                commaIsDecimal = previous
            }
        }

        private fun parsePowFunction(): Double {
            val base = parseExpressionWithCommaDecimal(false)
            skipSpaces()
            require(eat(',')) {
                "Séparateur d'arguments manquant dans pow"
            }

            val exponent = parseExpressionWithCommaDecimal(false)
            skipSpaces()
            require(eat(')')) {
                "La fonction pow attend exactement deux arguments"
            }
            return base.pow(exponent)
        }
        private fun parseNumber(): Double {
            val start = pos
            var decimalFound = false

            while (pos < input.length) {
                val c = input[pos]
                when {
                    c.isDigit() -> pos++
                    (c == '.' || (c == ',' && commaIsDecimal)) && !decimalFound -> {
                        decimalFound = true
                        pos++
                    }
                    else -> break
                }
            }

            require(pos > start) {
                "Nombre attendu"
            }

            val number = input.substring(start, pos)
            require(number != ".") {
                "Nombre invalide"
            }

            return if (state.analysis) 1.0 else number.replace(',', '.').toDouble()
        }

        private fun eat(char: Char): Boolean {
            if (pos < input.length && input[pos] == char) {
                pos++
                return true
            }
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
    }
}
