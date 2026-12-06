package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceFamily
import com.example.calcstudiopro.finance.FinanceHistoryRecord
import com.example.calcstudiopro.finance.FinanceScreenState
import com.example.calcstudiopro.finance.FinanceUnit
import com.example.calcstudiopro.finance.FinanceValue
import com.example.calcstudiopro.finance.financeDecimalText
import com.example.calcstudiopro.finance.formatFinanceValue
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun FinanceHistoryScreen(
    state: FinanceScreenState,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onOpen: (String) -> Unit,
    onDismissMessage: () -> Unit
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val history = state.saved?.history
    FinanceLazyPage("Historique financier", onMode, onBack) {
        item { FinanceMessage(state.message, onDismissMessage) }
        when {
            history == null -> if (state.message == null) item { CircularProgressIndicator() }
            history.isEmpty() -> item { Text("Aucun calcul financier enregistré.") }
            else -> {
                item {
                    TextButton(onClick = { confirm = true }) { Text("Effacer l’historique") }
                }
                items(history, key = { it.id }) { record ->
                    val entry = record.entry
                    val family = FinanceFamily.entries.firstOrNull { it.id == entry?.familyId }
                    ElevatedCard(onClick = { onOpen(record.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            family?.let { Icon(it.icon(), null, tint = MaterialTheme.colorScheme.secondary) }
                            Column {
                                Text(entry?.toolLabel ?: "Entrée incompatible", style = MaterialTheme.typography.titleSmall)
                                if (family != null) Text(family.label, style = MaterialTheme.typography.bodyMedium)
                                Text(formatHistoryTime(record.timestamp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Effacer l’historique financier ?") },
            text = { Text("Tous les calculs financiers enregistrés seront supprimés.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onClear()
                }) { Text("Effacer") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler") } }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FinanceHistoryDetails(
    record: FinanceHistoryRecord?,
    state: FinanceScreenState,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onRecall: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val entry = record?.entry
    FinanceLazyPage(entry?.toolLabel ?: "Calcul financier", onMode, onBack) {
        item { FinanceMessage(state.message, onDismissMessage) }
        if (record == null) {
            item {
                if (state.saved != null) Text("Ce calcul financier est introuvable.")
                else if (state.message == null) CircularProgressIndicator()
            }
            return@FinanceLazyPage
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry != null) TextButton(onClick = onRecall) { Text("Rappeler les données") }
                TextButton(onClick = onDelete, modifier = Modifier.testTag("finance-history-delete")) {
                    Text("Supprimer cette entrée")
                }
            }
            Text(formatHistoryTime(record.timestamp))
        }
        if (entry == null) {
            item { Text("Cette entrée est incompatible avec cette version de CalcStudioPro.") }
            return@FinanceLazyPage
        }
        val formatter: (FinanceValue) -> String = { formatFinanceValue(it, entry.displaySettings) }
        item {
            val family = FinanceFamily.entries.firstOrNull { it.id == entry.familyId }
            Text(family?.label ?: entry.familyId)
            entry.inputs.unknownId?.let { Text("Variable calculée · $it") }
        }
        if (entry.inputs.values.isNotEmpty() || entry.inputs.options.isNotEmpty()) item {
            HistoryHeading("Données et options")
            entry.inputs.values.forEach { (key, value) -> Text("$key · ${formatter(value)}") }
            entry.inputs.options.forEach { (key, value) -> Text("$key · $value") }
        }
        if (entry.inputs.flows.isNotEmpty()) {
            item { HistoryHeading("Flux") }
            items(entry.inputs.flows) { flow ->
                Text("Période ${financeDecimalText(flow.period)} · ${formatter(FinanceValue(flow.amount, FinanceUnit.AMOUNT))}")
            }
        }
        item {
            HistoryHeading(if (entry.result.approximate) "Résultats approchés" else "Résultats")
            entry.result.values.forEach { (key, value) -> Text("$key · ${formatter(value)}") }
        }
    }
}

@Composable
private fun HistoryHeading(title: String) {
    HorizontalDivider()
    Text(title, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.titleSmall)
}

private val historyDateFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .withLocale(Locale.FRANCE)

private fun formatHistoryTime(time: Instant): String = historyDateFormat.withZone(ZoneId.systemDefault()).format(time)
