package com.example.calcstudiopro.personal

internal enum class SyntaxKind { COMMENT, NUMBER, KEYWORD, LOCAL, CALL }
internal data class SyntaxSpan(val start: Int, val end: Int, val kind: SyntaxKind)

/** Tolerant lexer for editing, including unfinished calls. Never evaluates the source. */
internal fun personalSyntaxSpans(source: String, parameters: List<String>): List<SyntaxSpan> {
    if (source.length > 100_000) return emptyList()
    val tokens = Regex("//[^\\r\\n]*|[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)?|(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)|\\S")
        .findAll(source).toList()
    data class Call(val name: String, val open: Int, val separators: MutableList<Int> = mutableListOf())
    data class Binding(val name: String, val start: Int, val end: Int, val declaration: Int = -1)
    val stack = ArrayDeque<Call>()
    val bindings = mutableListOf<Binding>()
    fun close(call: Call, end: Int) {
        val bounds = listOf(call.open) + call.separators + end
        fun argStart(index: Int) = bounds.getOrNull(index)?.plus(1)
        fun argEnd(index: Int) = bounds.getOrNull(index + 1)
        val first = tokens.getOrNull(call.open + 1)
        val name = first?.value.orEmpty()
        val binder = Regex("[A-Za-z_][A-Za-z0-9_]*").matches(name) && call.separators.firstOrNull() == call.open + 2
        if (call.name == "LET" && binder && bounds.size >= 4) {
            bindings.add(Binding(name, argStart(2)!!, end, call.open + 1))
        }
        if (call.name in setOf("SUM", "PROD", "ITERATE", "COLLECT") && binder) {
            val body = if (call.name == "ITERATE") 4 else 3
            argStart(body)?.let { start ->
                argEnd(body)?.let { finish -> bindings.add(Binding(name, start, finish, call.open + 1)) }
                if (call.name == "COLLECT" && bounds.size >= 6)
                    bindings.add(Binding(name, argStart(4)!!, argEnd(4)!!))
                if (call.name == "ITERATE") bindings.add(Binding("ACC", start, argEnd(body) ?: end))
            }
        }
        if (call.name == "WHILE" && bounds.size >= 4)
            bindings.add(Binding("ACC", argStart(1)!!, end))
    }
    tokens.forEachIndexed { index, token ->
        when (token.value) {
            "(" -> stack.addLast(Call(tokens.getOrNull(index - 1)?.value.orEmpty(), index))
            "," -> stack.lastOrNull()?.separators?.add(index)
            ")" -> if (stack.isNotEmpty()) close(stack.removeLast(), index)
        }
    }
    while (stack.isNotEmpty()) close(stack.removeLast(), tokens.size)
    // At most the parser's nesting depth worth of overlapping scopes is meaningful.
    if (bindings.size > 10_000) return emptyList()
    val starts = bindings.groupBy { it.start }
    val ends = bindings.groupBy { it.end }
    val declarations = bindings.mapTo(mutableSetOf()) { it.declaration }
    val active = mutableMapOf<String, Int>()
    return tokens.mapIndexedNotNull { index, token ->
        ends[index]?.forEach { active[it.name] = (active[it.name] ?: 0) - 1 }
        starts[index]?.forEach { active[it.name] = (active[it.name] ?: 0) + 1 }
        val text = token.value
        val kind = when {
            text.startsWith("//") -> SyntaxKind.COMMENT
            text.first().isDigit() || text.first() == '.' -> SyntaxKind.NUMBER
            text in parameters || index in declarations || (active[text] ?: 0) > 0 -> SyntaxKind.LOCAL
            text == "ⅈ" || text in personalReservedNames || text.removePrefix("CSP.") in
                (com.example.calcstudiopro.domain.ComplexFunctions.names + com.example.calcstudiopro.domain.ComplexRoots.names) -> SyntaxKind.KEYWORD
            text.first().isLetter() && tokens.getOrNull(index + 1)?.value == "(" -> SyntaxKind.CALL
            else -> null
        }
        kind?.let { SyntaxSpan(token.range.first, token.range.last + 1, it) }
    }
}
