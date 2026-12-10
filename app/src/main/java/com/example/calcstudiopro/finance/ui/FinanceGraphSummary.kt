package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceUnit
import com.example.calcstudiopro.finance.FinanceValue
import com.example.calcstudiopro.finance.formatFinanceValue
import com.example.calcstudiopro.finance.interest.InterestOutcome
import com.example.calcstudiopro.finance.interest.InterestReading
import java.math.BigDecimal

@Composable
internal fun InterestReadingPanel(reading: InterestReading, comparing: Boolean, settings: FinanceSettings) {
    FinanceSummaryPanel("Lecture à ${formatFinanceValue(reading.duration, settings)}") {
        Text("${reading.primary.label} · ${money(reading.primary.capital, settings)}")
        val other = reading.alternate
        if (other != null) Text("${other.label} · ${money(other.capital, settings)}")
        else if (comparing) Text("Mécanisme comparé indisponible à cette durée.")
        reading.compoundMinusSimple?.let { CompoundDifference(it, settings) }
    }
}

@Composable
internal fun InterestFinalPanel(reading: InterestReading, comparing: Boolean, settings: FinanceSettings) {
    FinanceSummaryPanel("Bilan à échéance") {
        Text("Durée totale · ${formatFinanceValue(reading.duration, settings)}")
        val outcomes = if (!comparing) listOf(reading.primary) else if (reading.primary.simple)
            listOf(reading.primary, reading.alternate) else listOf(reading.alternate, reading.primary)
        val headers = if (comparing) listOf("Simples", "Composés") else listOf(reading.primary.label)
        fun row(label: String, value: (InterestOutcome) -> String) =
            FinanceSummaryRow(label, outcomes.map { it?.let(value) ?: "—" })
        FinanceSummaryTable(headers, listOf(
            row("Capital initial") { money(it.initial, settings) },
            row("Capital final") { money(it.capital, settings) },
            row("Intérêts / perte") { money(it.interest, settings) },
            row("Rendement global") {
                it.globalReturn?.let { rate -> formatFinanceValue(FinanceValue(rate, FinanceUnit.PERCENT), settings) }
                    ?: "Indéfini"
            }
        ))
        if (comparing && reading.alternate == null) Text("Mécanisme comparé indisponible à échéance.")
        reading.compoundMinusSimple?.let { CompoundDifference(it, settings) }
    }
}

private fun money(number: BigDecimal, settings: FinanceSettings) =
    formatFinanceValue(FinanceValue(number, FinanceUnit.AMOUNT), settings)

@Composable
private fun CompoundDifference(difference: BigDecimal, settings: FinanceSettings) {
    Text("Écart composés moins simples · ${money(difference, settings)}")
}

@Composable
internal fun FinanceSummaryPanel(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

internal data class FinanceSummaryRow(val label: String, val values: List<String>)

@Composable
internal fun FinanceSummaryTable(headers: List<String>, rows: List<FinanceSummaryRow>) {
    FinanceSummaryLine("", headers, isHeader = true)
    HorizontalDivider()
    for (row in rows) FinanceSummaryLine(row.label, row.values)
}

@Composable
private fun FinanceSummaryLine(label: String, values: List<String>, isHeader: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val style = if (isHeader) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall
        Text(label, Modifier.weight(1.05f), style = style)
        for (value in values) {
            Text(value, Modifier.weight(1f), textAlign = TextAlign.End, style = style)
        }
    }
}
