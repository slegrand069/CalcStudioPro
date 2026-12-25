package com.example.calcstudiopro.personal

import com.example.calcstudiopro.formatResult

internal fun listPreview(values: List<Double>, format: (Double) -> String = ::formatResult): String {
    if (values.isEmpty()) return "LIST() · 0 élément"
    val preview = (0 until minOf(4, values.size)).joinToString(" ; ") { index ->
        val scalar = (values as? com.example.calcstudiopro.domain.NumericList)?.scalar(index)
        if (scalar is com.example.calcstudiopro.domain.ScientificValue.ComplexValue)
            com.example.calcstudiopro.complexDisplay(scalar.value) else format(values[index])
    }
    return "[$preview${if (values.size > 4) " ; …" else ""}] · ${values.size} élément${if (values.size > 1) "s" else ""}"
}
