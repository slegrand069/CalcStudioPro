package com.example.calcstudiopro.finance

import java.math.BigDecimal

data class FinanceColumn(val title: String, val unit: FinanceUnit? = null, val widthDp: Int = 140) {
    init { require(title.isNotBlank() && widthDp > 0) }

    fun header(settings: FinanceSettings): String {
        val symbol = unit?.symbol(settings).orEmpty()
        return if (symbol.isEmpty()) title else "$title ($symbol)"
    }
}

sealed interface FinanceCell {
    data class Label(val text: String) : FinanceCell
    data class Number(val value: BigDecimal) : FinanceCell
    data object Empty : FinanceCell
}

data class FinanceTable(val columns: List<FinanceColumn>, val rows: List<List<FinanceCell>>) {
    init {
        require(columns.isNotEmpty())
        require(rows.all { it.size == columns.size }) { "La ligne doit renseigner chaque colonne." }
    }

    /** Streaming CSV in French notation. Numeric cells are exported at their original precision. */
    fun writeCsv(output: Appendable, settings: FinanceSettings) {
        output.appendRecord(columns.map { it.header(settings) })
        for (row in rows) {
            output.appendRecord(row.map { cell ->
                when (cell) {
                    FinanceCell.Empty -> ""
                    is FinanceCell.Label -> cell.text
                    is FinanceCell.Number -> financeDecimalText(cell.value)
                }
            })
        }
    }

    private fun Appendable.appendRecord(values: List<String>) {
        values.forEachIndexed { index, value ->
            if (index > 0) append(';')
            if (value.any { it == ';' || it == '"' || it == '\r' || it == '\n' }) {
                append('"').append(value.replace("\"", "\"\"")).append('"')
            } else append(value)
        }
        append("\r\n")
    }
}
