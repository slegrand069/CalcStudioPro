package com.example.calcstudiopro.finance

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val csvTimestamp = DateTimeFormatter.ofPattern("uuuu-MM-dd_HH-mm-ss", Locale.ROOT)

internal fun financeCsvName(nature: String, requestedAt: LocalDateTime = LocalDateTime.now()): String {
    require(nature.matches(Regex("[A-Za-z0-9]+")))
    return "CalcStudioPro_${nature}_${csvTimestamp.format(requestedAt)}.csv"
}
