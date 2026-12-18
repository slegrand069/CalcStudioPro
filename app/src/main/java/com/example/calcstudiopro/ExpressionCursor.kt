package com.example.calcstudiopro

/** Offsets refer to the displayed source string. Function openers and word operators are atomic. */
internal data class ExpressionCursor(val text: String = "", val offset: Int = 0) {
    val boundaries: List<Int> get() {
        val result = mutableListOf(0)
        var index = 0
        while (index < text.length) {
            val token = atomicTokens.firstOrNull { text.startsWith(it, index, ignoreCase = true) }
            index += token?.length ?: 1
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
        return ExpressionCursor(text.removeRange(previous, position), previous).let { it.at(it.offset) }
    }

    private companion object {
        val atomicTokens = listOf("asin(", "acos(", "atan(", "sqrt(", "pow(", "exp(", "sin(", "cos(",
            "tan(", "ln(", "log(", " AND ", " XOR ", " OR ", "NOT ")
    }
}
