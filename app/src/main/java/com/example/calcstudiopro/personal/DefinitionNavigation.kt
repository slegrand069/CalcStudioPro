package com.example.calcstudiopro.personal

/** Source offsets are UTF-16 offsets, as in TextFieldValue. Comments end at a line break. */
internal fun nextDefinitionArgument(source: String, cursor: Int): Int? {
    var index = cursor.coerceIn(0, source.length)
    // Determine whether the starting position is already inside a comment.
    val lineStart = if (index == 0) 0 else source.lastIndexOfAny(charArrayOf('\n', '\r'), index - 1) + 1
    val comment = source.indexOf("//", lineStart)
    if (comment >= 0 && comment < index) {
        index = comment
    }
    while (index < source.length) {
        if (source.startsWith("//", index)) {
            while (index < source.length && source[index] != '\n' && source[index] != '\r') index++
        } else if (source[index] == ',') {
            index++
            while (index < source.length && source[index].isWhitespace()) index++
            return index
        } else index++
    }
    return null
}

internal data class DefinitionParenthesis(val offset: Int, val depth: Int, val partner: Int?)

internal fun definitionParentheses(source: String): List<DefinitionParenthesis> {
    val result = mutableListOf<DefinitionParenthesis>()
    val stack = ArrayDeque<Int>()
    var index = 0
    while (index < source.length) {
        when {
            source.startsWith("//", index) -> {
                while (index < source.length && source[index] != '\n' && source[index] != '\r') index++
                continue
            }
            source[index] == '(' -> {
                stack.addLast(result.size)
                result.add(DefinitionParenthesis(index, stack.size - 1, null))
            }
            source[index] == ')' -> {
                val open = stack.removeLastOrNull()
                val depth = open?.let { result[it].depth } ?: 0
                if (open != null) result[open] = result[open].copy(partner = index)
                result.add(DefinitionParenthesis(index, depth, open?.let { result[it].offset }))
            }
        }
        index++
    }
    return result
}

/** Prefer the parenthesis immediately before the caret, then the one immediately after it. */
internal fun activeDefinitionParenthesis(pairs: List<DefinitionParenthesis>, cursor: Int): DefinitionParenthesis? =
    pairs.firstOrNull { it.offset == cursor - 1 } ?: pairs.firstOrNull { it.offset == cursor }
