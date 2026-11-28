package com.example.calcstudiopro.functions.analysis.ui

import com.example.calcstudiopro.functions.domain.FunctionSlotId

/** Conservative display-only formatting. Unsupported exponent syntax is kept verbatim. */
fun formatAnalysisExpression(source: String): String {
    val superscripts = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '-' to '⁻', '+' to '⁺'
    )
    val powered = Regex("\\^([+-]?\\d+)(?![\\w.])").replace(source) { match ->
        match.groupValues[1].map { superscripts[it] ?: it }.joinToString("")
    }
    return powered
        .replace("*", " × ")
        .replace(Regex("(?<![eE])\\s*-\\s*"), " − ")
        .replace(Regex("(?<![eE])\\s*\\+\\s*"), " + ")
        .trim()
}

fun FunctionSlotId.analysisLabel(): String = "f${number.toSubscript()}(x)"

private fun Int.toSubscript(): String = toString().map { digit ->
    when (digit) {
        '0' -> '₀'; '1' -> '₁'; '2' -> '₂'; '3' -> '₃'; '4' -> '₄'
        '5' -> '₅'; '6' -> '₆'; '7' -> '₇'; '8' -> '₈'; else -> '₉'
    }
}.joinToString("")
