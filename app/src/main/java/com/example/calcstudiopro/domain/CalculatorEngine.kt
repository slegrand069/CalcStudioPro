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
        arguments: List<Double> = emptyList(), control: CalculationControl = CalculationControl(context.budget),
        typedArguments: List<ScientificValue>? = null
    ): CalculationEvaluation<ScientificValue> {
        val rootName = function?.name ?: Regex("""\s*([A-Za-z_][A-Za-z0-9_]*)\s*\([^()]*\)\s*""")
            .matchEntire(expression)?.groupValues?.get(1)
        val state = EvaluationState(control = control, rootName = rootName)
        val result = if (function == null) Parser(expression, context.angleUnit, context, state).parse()
        else CalculationEvaluation(evaluateFunction(function, typedArguments ?: arguments.map { ScientificValue.Number(it) }, context, state))
        return result.copy(diagnostics = control.diagnostics)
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
        function.parameters.firstOrNull { it in com.example.calcstudiopro.personal.personalReservedNames }?.let {
            throw PersonalCalculationException("Paramètre réservé dans ${function.name} : $it")
        }
        if (arguments.size < function.parameters.size) throw PersonalCalculationException("${function.name} : pas assez de paramètres")
        if (arguments.size > function.parameters.size) throw PersonalCalculationException("${function.name} : trop de paramètres")
        if (function.id in state.active) throw PersonalCalculationException("Appel circulaire de fonctions")
        if (state.active.size >= EvaluationState.MAX_CALLS) throw PersonalCalculationException("Limite de calcul dépassée")
        state.active.add(function.id)
        try {
            val locals = function.parameters.zip(arguments).toMap()
            // Compile once per evaluation, including all branches and loop bodies.
            val compiled = state.compiled.getOrPut(function) {
                Parser(function.definition, context.angleUnit, context, state, definitionMode = true, compiling = true)
                    .parse().scalar as ScientificValue.Expression
            }
            val previous = state.progressRoot
            state.progressRoot = state.rootName == function.name && state.active.size == 1 && compiled.rootLoop
            return try { compiled.run(locals).checked() } finally { state.progressRoot = previous }
        } catch (e: PersonalCalculationException) {
            if (e.message?.contains(" dans ") != true &&
                (e.message?.startsWith("Variable inconnue") == true ||
                 e.message?.startsWith("Mémoire inconnue") == true ||
                 e.message?.startsWith("Fonction inconnue") == true)) {
                throw PersonalCalculationException("${e.message} dans ${function.name}")
            }
            throw e
        } catch (e: IllegalArgumentException) {
            val message = if (e.message?.contains(" attend ") == true) e.message.orEmpty()
                else if (e.message == "Division par zéro") "Division par zéro dans ${function.name}"
                else if (e.message?.let { it.startsWith("Borne") || it.startsWith("Pas ") ||
                    PersonalPrimitives.names.any { name -> it.startsWith("$name :") } } == true)
                    "${e.message} dans ${function.name}"
                else if (e.message in setOf("Logarithme invalide", "Racine carrée invalide", "Tangente indéfinie",
                        "Arcsinus invalide", "Arccosinus invalide", "Factorielle invalide", "Résultat non fini"))
                    "${e.message} dans ${function.name}"
                else "Syntaxe incorrecte dans ${function.name}"
            throw PersonalCalculationException(message)
        } finally { state.active.removeAt(state.active.lastIndex) }
    }

    internal data class CallSite(val name: String, val start: Int, val end: Int)

    private class EvaluationState(val analysis: Boolean = false, val control: CalculationControl = CalculationControl(),
        val rootName: String? = null) {
        val active = mutableListOf<String>()
        val calls = mutableListOf<CallSite>()
        val compiled = mutableMapOf<PersonalFunction, ScientificValue.Expression>()
        private var depth = 0
        private var steps = 0
        private var nodeDepth = 0
        var progressRoot = false
        fun node(block: () -> ScientificValue): ScientificValue {
            control.step()
            if (nodeDepth >= 128) throw PersonalCalculationException("Limite de profondeur dépassée")
            nodeDepth++
            return try { block() } finally { nodeDepth-- }
        }
        fun <T> nested(block: () -> T): T {
            if (++steps and 255 == 0) control.check()
            if (steps > MAX_STEPS || depth >= MAX_DEPTH) throw PersonalCalculationException("Limite de calcul dépassée")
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
        syntaxOnly: Boolean = false, private val compiling: Boolean = false
    ) {
        private val input = if (context == null) input else input.replace('×', '*').replace('÷', '/').replace('−', '-')
        private var pos = 0
        private var commaIsDecimal = !definitionMode
        private var executing = !syntaxOnly && !state.analysis && !compiling
        private var euclideanSpan: EuclideanSpan? = null
        private var dynamicCalls = 0
        private fun number(value: Double): ScientificValue = ScientificValue.Number(value)
        private fun power(a: ScientificValue, b: ScientificValue): ScientificValue {
            if (context?.domain == NumericDomain.CPLX &&
                (a is ScientificValue.ComplexValue || b is ScientificValue.ComplexValue ||
                    a.number() < 0 && b.number() % 1.0 != 0.0)) {
                return ScientificValue.ComplexValue(a.complex().operation(b.complex(), "^"))
            }
            return numericOperation(a, b, "^")
        }
        private fun bool(value: Boolean): ScientificValue = ScientificValue.BooleanValue(value)
        private fun deferred(block: (Map<String, ScientificValue>) -> ScientificValue): ScientificValue.Expression =
            ScientificValue.Expression({ frame -> state.node { block(frame) } })
        private fun valueAt(value: ScientificValue, frame: Map<String, ScientificValue>): ScientificValue =
            if (value is ScientificValue.Expression) value.run(frame) else value
        private fun unary(value: ScientificValue, op: (ScientificValue) -> ScientificValue): ScientificValue =
            if (compiling) deferred { op(valueAt(value, it)) } else if (executing) op(value) else number(0.0)
        private fun binary(left: ScientificValue, right: ScientificValue, op: (ScientificValue, ScientificValue) -> ScientificValue): ScientificValue =
            if (compiling) deferred { op(valueAt(left, it), valueAt(right, it)) }
            else if (executing) op(left, right) else number(0.0)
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
            if (executing) result.checked()
            val compiled = if (compiling && result !is ScientificValue.Expression) deferred { result } else result
            return CalculationEvaluation(compiled, euclideanSpan?.takeIf { it.isWholeExpression(input) }?.result)
        }

        private fun parseExpression(): ScientificValue = state.nested {
            if (definitionMode) parseOr() else parseSum()
        }

        // Logical precedence is lower than comparisons and arithmetic.
        private fun parseOr(): ScientificValue {
            var value = parseAnd()
            while (match("OR") || match("||") || match("∨")) {
                if (compiling) {
                    val previous = value
                    val right = parseAnd()
                    value = deferred { frame -> bool(valueAt(previous, frame).condition() || valueAt(right, frame).condition()) }
                    continue
                }
                val left = executing && value.condition()
                val right = if (executing && left) suppressed { parseAnd() } else parseAnd()
                value = if (executing) bool(left || right.condition()) else number(0.0)
            }
            return value
        }

        private fun parseAnd(): ScientificValue {
            var value = parseNot()
            while (match("AND") || match("&&") || match("∧")) {
                if (compiling) {
                    val previous = value
                    val right = parseNot()
                    value = deferred { frame -> bool(valueAt(previous, frame).condition() && valueAt(right, frame).condition()) }
                    continue
                }
                val left = executing && value.condition()
                val right = if (executing && !left) suppressed { parseNot() } else parseNot()
                value = if (executing) bool(left && right.condition()) else number(0.0)
            }
            return value
        }

        private fun parseNot(): ScientificValue = state.nested {
            if (match("NOT") || match("¬") || (!peek("!=") && match("!"))) {
                val value = parseNot()
                unary(value) { bool(!it.condition()) }
            } else parseComparison()
        }

        private fun parseComparison(): ScientificValue {
            if (compiling) {
                val operands = mutableListOf(parseSum())
                val operators = mutableListOf<String>()
                while (true) {
                    val op = listOf("<=", ">=", "!=", "==", "≠", "≤", "≥", "=", "<", ">").firstOrNull { match(it) } ?: break
                    operators.add(op)
                    operands.add(parseSum())
                }
                if (operators.isEmpty()) return operands.first()
                return deferred { frame ->
                    var left = valueAt(operands.first(), frame)
                    var result = true
                    for (i in operators.indices) {
                        val right = valueAt(operands[i + 1], frame)
                        if (!compare(left, right, operators[i])) { result = false; break }
                        left = right
                    }
                    bool(result)
                }
            }
            var left = parseSum()
            var result = true
            var compared = false
            while (true) {
                val operator = listOf("<=", ">=", "!=", "==", "≠", "≤", "≥", "=", "<", ">")
                    .firstOrNull { match(it) } ?: break
                compared = true
                val right = if (executing && !result) suppressed { parseSum() } else parseSum()
                if (executing && result) {
                    result = compare(left, right, operator)
                }
                left = right
            }
            return if (compared && executing) bool(result) else left
        }

        private fun compare(a: ScientificValue, b: ScientificValue, operator: String): Boolean = when (operator) {
            "=", "==" -> numericEqual(a, b)
            "!=", "≠" -> !numericEqual(a, b)
            "<" -> a.number() < b.number()
            ">" -> a.number() > b.number()
            "<=", "≤" -> a.number() <= b.number()
            else -> a.number() >= b.number()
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
                val previous = value
                val percent = input.substring(start, pos).trim().let { it.endsWith("%") || it.endsWith("‰") }
                value = binary(previous, right) { l, r ->
                    val delta = if (percent) numericOperation(l, r, "*") else r
                    numericOperation(l, delta, op)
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
                        value = binary(value, right) { l, r -> numericOperation(l, r, "*") }
                        implicit = isNumericLiteral(input.substring(factorStart, pos))
                    }
                    match("/") -> {
                        val divisor = parseUnary()
                        value = binary(value, divisor) { l, r ->
                            numericOperation(l, r, "/")
                        }
                        implicit = false
                    }
                    match(EuclideanDivision.OPERATOR.toString()) -> {
                        val left = input.substring(termStart, pos - 1)
                        val rightStart = pos
                        val divisor = parseUnary()
                        val rightEnd = pos
                        val rightText = input.substring(rightStart, pos)
                        value = binary(value, divisor) { current, d ->
                            val pair = EuclideanDivision.divideDecimal(current.number(), d.number(), left, rightText)
                            if (!compiling) euclideanSpan = EuclideanSpan(termStart, rightEnd, pair)
                            number(pair.scalar.toDouble())
                        }
                        implicit = false
                    }
                    implicit && peek("ⅈ") -> {
                        val right = parseUnary()
                        value = binary(value, right) { l, r -> numericOperation(l, r, "*") }
                        implicit = false
                    }
                    implicit && startsFunctionCall() -> {
                        val right = parseUnary()
                        value = binary(value, right) { l, r -> numericOperation(l, r, "*") }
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
                    unary(value) { if (it is ScientificValue.ComplexValue)
                        ScientificValue.ComplexValue(ComplexNumber(-it.value.re, -it.value.im)) else number(-it.number()) }
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): ScientificValue {
            val base = parsePostfix()
            return if (match("^")) {
                val exponent = parseUnary()
                binary(base, exponent) { a, b -> power(a, b) }
            } else base
        }

        private fun parsePostfix(): ScientificValue {
            var value = parsePrimary()
            while (true) {
                skipSpaces()
                when {
                    definitionMode && peek("!=") -> return value
                    eat('!') -> value = unary(value) {
                        val n = it.number()
                        require(n >= 0.0 && n <= 170.0 && n % 1.0 == 0.0) { "Factorielle invalide" }
                        var factorial = 1.0
                        for (i in 2..n.toInt()) factorial *= i
                        number(factorial)
                    }
                    eat('%') -> value = unary(value) { numericOperation(it, number(100.0), "/") }
                    eat('‰') -> value = unary(value) { numericOperation(it, number(1000.0), "/") }
                    else -> return value
                }
            }
        }

        private fun parsePrimary(): ScientificValue {
            skipSpaces()
            if (eat('ⅈ')) {
                if (compiling || state.analysis) return deferred {
                    require(context?.domain == NumericDomain.CPLX) { "Mode CPLX requis" }
                    ScientificValue.ComplexValue(ComplexNumber(0.0, 1.0))
                }
                require(context?.domain == NumericDomain.CPLX) { "Mode CPLX requis" }
                return ScientificValue.ComplexValue(ComplexNumber(0.0, 1.0))
            }
            if (input.startsWith("CSP.", pos)) {
                val start = pos
                pos += 4
                val nameStart = pos
                while (pos < input.length && input[pos].isLetter()) pos++
                val native = input.substring(nameStart, pos)
                require(native in ComplexFunctions.names + ComplexRoots.names && eat('(')) { "Primitive complexe inconnue" }
                return parseCall("CSP.$native", start, pos - 1)
            }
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
                if (compiling) return deferred { frame -> resolveName(name, frame) }
                if (!executing) return number(0.0)
                return resolveName(name, locals)
            }
            return parseNumber()
        }

        private fun resolveName(name: String, frame: Map<String, ScientificValue>): ScientificValue {
                frame[name]?.let { return it }
                if (definitionMode && name == "TRUE") return bool(true)
                if (definitionMode && name == "FALSE") return bool(false)
                if (name in forbiddenCommands || name in logicNames) {
                    throw PersonalCalculationException("Opération interdite : $name")
                }
                context?.memories?.entries?.firstOrNull { it.key.toString() == name }?.value?.let { value ->
                    return number(when (value) {
                        is CalculatorValue.Integer -> value.value.toDouble()
                        is CalculatorValue.Decimal -> value.value
                        is CalculatorValue.Complex -> return ScientificValue.ComplexValue(value.value).also {
                            require(context.domain == NumericDomain.CPLX || value.value.isReal) { "Mode CPLX requis" }
                        }
                    })
                }
                if (name == "pi") return number(PI)
                if (name == "e") return number(E)
                if (name == "ACC") throw PersonalCalculationException("ACC hors de ITERATE ou WHILE")
                if (name.length == 1 && name[0] in 'a'..'z') throw PersonalCalculationException("Mémoire inconnue : $name")
                throw PersonalCalculationException("Variable inconnue : $name")
        }

        private fun parseCall(name: String, start: Int, end: Int): ScientificValue {
            if (state.analysis) state.calls.add(CallSite(name, start, end))
            if ((compiling || state.analysis) && name in iterationNames) return parseIteration(name)
            if ((compiling || state.analysis) && name == "LET") return parseLet()
            if ((compiling || state.analysis) && name == "WHILE") return parseWhile()
            if (!definitionMode && name in setOf("LET", "WHILE") && context?.functions?.findByName(name) == null)
                throw PersonalCalculationException("Construction réservée aux fonctions personnelles : $name")
            if (compiling && name !in unaryNames && name !in PersonalPrimitives.names && name !in setOf("IF", "APPROX", "pow")) dynamicCalls++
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
            if (compiling) return deferred { frame ->
                when (name) {
                    "IF" -> {
                        require(args.size == 3) { "IF : 3 paramètres attendus" }
                        valueAt(if (valueAt(args[0], frame).condition()) args[1] else args[2], frame)
                    }
                    else -> invoke(name, args.map { valueAt(it, frame) })
                }
            }.also {
                if (name == "IF" || name == "APPROX") {
                    if (args.size != 3) throw PersonalCalculationException("$name : 3 paramètres attendus")
                }
            }
            if (!executing) return number(0.0)
            return invoke(name, args)
        }

        private fun invoke(name: String, args: List<ScientificValue>): ScientificValue {
            if (definitionMode && name in setOf("IF", "APPROX")) {
                if (args.size != 3) throw PersonalCalculationException("$name : 3 paramètres attendus")
                if (name == "IF") return if (args[0].condition()) args[1] else args[2]
                val tolerance = args[2] as? ScientificValue.Number
                    ?: throw PersonalCalculationException("Tolérance APPROX invalide")
                if (!tolerance.value.isFinite() || tolerance.value < 0.0)
                    throw PersonalCalculationException("Tolérance APPROX invalide")
                return bool(args[0].complex().operation(args[1].complex(), "-").magnitude() <= tolerance.value)
            }
            if (context != null && name in ListPrimitives.names)
                return ListPrimitives.evaluate(name, args, state.control)
            if (definitionMode && name in PersonalPrimitives.names)
                return PersonalPrimitives.evaluate(name, args, angleUnit, state.control)
            context?.functions?.findByName(name)?.let { return CalculatorEngine().evaluateFunction(it, args, context, state) }
            val complexName = name.removePrefix("CSP.")
            if (complexName in ComplexRoots.names) {
                require(context?.domain == NumericDomain.CPLX) { "Mode CPLX requis" }
                return ComplexRoots.invoke(complexName, args, state.control)
            }
            if (complexName in ComplexFunctions.names) {
                require(context?.domain == NumericDomain.CPLX) { "Mode CPLX requis" }
                return ComplexFunctions.invoke(complexName, args, angleUnit)
            }
            if (name == "pow") {
                require(args.size == 2) { "La fonction pow attend exactement deux arguments" }
                return power(args[0], args[1])
            }
            if (name in unaryNames) {
                require(args.size == 1) { "Nombre de paramètres incorrect" }
                val arg = args[0]
                if (context?.domain == NumericDomain.CPLX) {
                    if (arg is ScientificValue.ComplexValue) return ComplexFunctions.scientific(name, arg.value, angleUnit)
                    val x = arg.number()
                    if ((name in setOf("ln", "log") && x < 0) || (name == "sqrt" && x < 0) ||
                        (name in setOf("asin", "acos") && abs(x) > 1))
                        return ComplexFunctions.scientific(name, ComplexNumber(x, 0.0), angleUnit)
                }
                return number(applyUnary(name, arg.number()))
            }
            throw PersonalCalculationException("Fonction inconnue : $name")
        }

        private fun parseBindingName(): String {
            skipSpaces()
            val start = pos
            require(pos < input.length && (input[pos].isLetter() || input[pos] == '_')) { "Nom local invalide" }
            pos++
            while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_')) pos++
            val name = input.substring(start, pos)
            if (!Regex("[A-Za-z_][A-Za-z0-9_]*").matches(name) ||
                name in com.example.calcstudiopro.personal.personalReservedNames || name in forbiddenCommands)
                throw PersonalCalculationException("Nom local réservé ou invalide : $name")
            skipSpaces()
            return name
        }

        private fun parseLet(): ScientificValue {
            dynamicCalls++
            val name = parseBindingName()
            require(eat(',')) { "LET : séparateur attendu" }
            val initial = parseExpression()
            skipSpaces()
            require(eat(',')) { "LET : séparateur attendu" }
            val body = parseExpression()
            skipSpaces()
            require(eat(')')) { "LET : 3 paramètres attendus" }
            return deferred { frame ->
                val value = valueAt(initial, frame).checked()
                valueAt(body, frame + (name to value))
            }
        }

        private fun parseWhile(): ScientificValue {
            dynamicCalls++
            val initial = parseExpression()
            skipSpaces()
            require(eat(',')) { "WHILE : 3 paramètres attendus" }
            val condition = parseExpression()
            skipSpaces()
            require(eat(',')) { "WHILE : 3 paramètres attendus" }
            val body = parseExpression()
            skipSpaces()
            require(eat(')')) { "WHILE : 3 paramètres attendus" }
            return deferred { frame ->
                fun accumulator(value: ScientificValue): ScientificValue {
                    if (value !is ScientificValue.Number && value !is ScientificValue.ComplexValue && value !is ScientificValue.ListValue)
                        throw PersonalCalculationException("WHILE : accumulateur numérique ou liste attendu")
                    return value.checked()
                }
                var acc = accumulator(valueAt(initial, frame))
                val local = frame.toMutableMap()
                while (true) {
                    local["ACC"] = acc
                    if (!valueAt(condition, local).condition()) break
                    state.control.iteration()
                    acc = accumulator(valueAt(body, local))
                }
                acc
            }
        }

        private fun parseIteration(name: String): ScientificValue {
            val before = dynamicCalls++
            val index = parseBindingName()
            val args = mutableListOf<ScientificValue>()
            skipSpaces()
            while (eat(',')) {
                args.add(parseExpression())
                skipSpaces()
            }
            require(eat(')')) { "Parenthèse fermante manquante" }
            val iterate = name == "ITERATE"
            val collect = name == "COLLECT"
            val required = if (iterate) 4 else 3
            if (args.size !in required..required + if (collect) 2 else 1)
                throw PersonalCalculationException("$name : nombre de paramètres incorrect")
            val simple = dynamicCalls == before + 1
            val expression = deferred { frame ->
                val first = exactIndex(valueAt(args[0], frame))
                val last = exactIndex(valueAt(args[1], frame))
                var acc = if (iterate) valueAt(args[2], frame).checked()
                    else if (collect) ScientificValue.ListValue(NumericList.EMPTY)
                    else number(if (name == "PROD") 1.0 else 0.0)
                val stepPosition = if (collect) 4 else required
                val step = if (args.size > stepPosition) exactIndex(valueAt(args[stepPosition], frame)) else if (first <= last) 1L else -1L
                require(step != 0L && (first == last || (first < last && step > 0) || (first > last && step < 0))) { "Pas incompatible" }
                val count = kotlin.math.abs(last - first) / kotlin.math.abs(step) + 1
                if (simple && state.progressRoot) state.control.knownTotal(count)
                var current = first
                var remaining = count
                val local = frame.toMutableMap()
                while (remaining-- > 0) {
                    state.control.iteration()
                    local[index] = number(current.toDouble())
                    if (iterate) local["ACC"] = acc
                    if (collect && args.size >= 4 && !valueAt(args[3], local).condition()) {
                        if (remaining > 0) current += step
                        continue
                    }
                    val result = valueAt(args[if (iterate) 3 else 2], local).checked()
                    acc = when (name) {
                        "SUM" -> numericOperation(acc, result, "+")
                        "PROD" -> numericOperation(acc, result, "*")
                        "COLLECT" -> ListPrimitives.evaluate("APPEND", listOf(acc, result), state.control)
                        else -> result
                    }
                    if (remaining > 0) current += step
                }
                acc.checked() // reject non-finite arithmetic, retain list and boolean types
                acc
            }
            return ScientificValue.Expression(expression.run, rootLoop = simple)
        }

        private fun exactIndex(value: ScientificValue): Long {
            val n = value.number()
            require(n % 1.0 == 0.0 && abs(n) <= 9007199254740991.0) { "Borne ou pas entier invalide" }
            return n.toLong()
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
            if (pos > start && pos < input.length && input[pos] in "eE") {
                var end = pos + 1
                if (end < input.length && input[end] in "+-") end++
                val digits = end
                while (end < input.length && input[end].isDigit()) end++
                if (end > digits) pos = end
            }
            require(pos > start) { "Nombre attendu" }
            val text = input.substring(start, pos)
            require(text != ".") { "Nombre invalide" }
            return if (!executing && !compiling) number(0.0) else number(text.replace(',', '.').toDouble())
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
        private val iterationNames = setOf("SUM", "PROD", "ITERATE", "COLLECT")
        private val logicNames = logicReservedNames
        private val forbiddenCommands = setOf("ANS", "STO", "RCL", "CLM", "DEG", "RAD", "FOR",
            "B2", "B8", "B10", "B16", "FRAC", "DEC", "NRM", "SCI")
    }
}
