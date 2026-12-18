package com.example.calcstudiopro

/** Offsets refer to the displayed source string. Function openers and word operators are atomic. */
internal data class ExpressionCursor(val text: String = "", val offset: Int = 0) {
    val boundaries: List<Int> get() {
        val result = mutableListOf(0)
        var index = 0
        while (index < text.length) {
            val operator = atomicTokens.firstOrNull { text.startsWith(it, index, ignoreCase = true) }
            if (operator != null) index += operator.length
            else if (text[index].isLetter() || text[index] == '_') {
                var end = index + 1
                while (end < text.length && (text[end].isLetterOrDigit() || text[end] == '_')) end++
                if (end < text.length && text[end] == '(') index = end + 1
                else index++
            } else index++
            result += index
        }
        return result
    }

    fun at(requested: Int): ExpressionCursor {
        val target = requested.coerceIn(0, text.length)
        val nearest = boundaries.minBy { kotlin.math.abs(it - target) }
        return copy(offset = nearest)
    }

    fun left(): ExpressionCursor = copy(offset = boundaries.lastOrNull { it < offset } ?: 0)
    fun right(): ExpressionCursor = copy(offset = boundaries.firstOrNull { it > offset } ?: text.length)
    fun start(): ExpressionCursor = copy(offset = 0)
    fun end(): ExpressionCursor = copy(offset = text.length)

    fun insert(token: String): ExpressionCursor {
        val position = at(offset).offset
        val updated = text.substring(0, position) + token + text.substring(position)
        val cursor = ExpressionCursor(updated, position + token.length)
        return if (cursor.offset in cursor.boundaries) cursor else cursor.at(cursor.offset)
    }

    fun backspace(): ExpressionCursor {
        val position = at(offset).offset
        val previous = boundaries.lastOrNull { it < position } ?: return copy(offset = 0)
        if (text[position - 1] == '(') {
            var end = position
            while (end < text.length && text[end] == ',') end++
            if (end < text.length && text[end] == ')') {
                return ExpressionCursor(text.removeRange(previous, end + 1), previous)
            }
        }
        return ExpressionCursor(text.removeRange(previous, position), previous).let { it.at(it.offset) }
    }

    private companion object {
        val atomicTokens = listOf("asin(", "acos(", "atan(", "sqrt(", "pow(", "exp(", "sin(", "cos(",
            "tan(", "ln(", "log(", " AND ", " XOR ", " OR ", "NOT ")
    }
}
