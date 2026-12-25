package com.example.calcstudiopro.personal

import com.example.calcstudiopro.formatResult

internal fun listPreview(values: List<Double>, format: (Double) -> String = ::formatResult): String {
    if (values.isEmpty()) return "LIST() · 0 élément"
    val preview = values.take(4).joinToString(" ; ", transform = format)
    return "[$preview${if (values.size > 4) " ; …" else ""}] · ${values.size} élément${if (values.size > 1) "s" else ""}"
}
