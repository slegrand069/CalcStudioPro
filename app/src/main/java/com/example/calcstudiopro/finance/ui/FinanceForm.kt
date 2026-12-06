package com.example.calcstudiopro.finance.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceFormState
import com.example.calcstudiopro.finance.FinanceResult
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceTool
import com.example.calcstudiopro.finance.FinanceVariable
import com.example.calcstudiopro.finance.FinanceViewModel
import com.example.calcstudiopro.finance.formatFinanceNumber
import com.example.calcstudiopro.finance.formatFinanceValue
import com.example.calcstudiopro.ui.components.bringFocusedFieldIntoView
import kotlinx.coroutines.launch

@Composable
internal fun FinanceToolScreen(
    tool: FinanceTool,
    viewModel: FinanceViewModel,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onUnderstand: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsState()
    val sessions = viewModel.sessions
    val forms by sessions.states.collectAsState()
    val initialForm = remember(tool.id) { sessions.state(tool) }
    val form = forms[tool.id] ?: initialForm
    FinancePage(tool.label, onMode, onBack) {
        FinanceMessage(state.message, { viewModel.notify(null) })
        FinanceForm(
            tool, form, state.saved?.settings ?: FinanceSettings(),
            onEdit = { id, value -> sessions.edit(tool, id, value) },
            onSelect = { id -> sessions.selectUnknown(tool, id) },
            onReset = { sessions.reset(tool) },
            onValidate = { viewModel.validate(tool) },
            onUnderstand = onUnderstand
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FinanceForm(
    tool: FinanceTool,
    form: FinanceFormState,
    settings: FinanceSettings,
    onEdit: (String, String) -> Unit,
    onSelect: (String) -> Unit,
    onReset: () -> Unit,
    onValidate: () -> Unit,
    onUnderstand: (() -> Unit)? = null,
    additionalInputs: @Composable () -> Unit = {}
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val current = form.availableResult
    val invalid = form.result as? FinanceResult.Invalid
    Column(
        if (tool.reversible) Modifier.selectableGroup() else Modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tool.variables.forEach { variable ->
            val selected = !form.isEditable(variable.id)
            FinanceVariableInput(
                variable, selected,
                value = if (selected) current?.values?.get(variable.id)?.let {
                    formatFinanceNumber(it, settings)
                }.orEmpty() else form.drafts[variable.id].orEmpty(),
                symbol = variable.unit.symbol(settings),
                error = invalid?.fields?.get(variable.id),
                onSelect = if (tool.reversible) ({ onSelect(variable.id) }) else null,
                onEdit = { onEdit(variable.id, it) }
            )
        }
    }
    additionalInputs()
    val statusText = when (val result = form.result) {
        FinanceResult.Incomplete -> "Complétez les données du calcul."
        is FinanceResult.Invalid -> result.message ?: "Vérifiez les données saisies."
        is FinanceResult.Available -> if (result.approximate) "Résultat approché." else null
        FinanceResult.NoSolution -> "Aucune solution."
        FinanceResult.MultipleSolutions -> "Plusieurs solutions possibles."
        FinanceResult.Indeterminate -> "Résultat indéterminé."
        FinanceResult.NumericalLimit -> "Limite du calcul numérique atteinte."
    }
    statusText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    current?.values?.forEach { (id, value) ->
        if (id != form.unknownId) {
            val label = tool.variables.firstOrNull { it.id == id }?.label ?: id
            Text("$label · ${formatFinanceValue(value, settings)}")
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onValidate, enabled = current != null) { Text("Valider le calcul") }
        TextButton(
            enabled = current != null,
            onClick = {
                if (current != null) {
                    val primary = current.values[form.unknownId]
                    val text = primary?.number?.toString()?.replace('.', ',') ?: current.values.entries.joinToString("\n") {
                        "${it.key}\t${it.value.number.toString().replace('.', ',')}"
                    }
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Résultat financier", text))) }
                }
            }
        ) { Text("Copier le résultat") }
        TextButton(onClick = onReset) { Text("Réinitialiser") }
        onUnderstand?.let { TextButton(onClick = it) { Text("Comprendre") } }
    }
}

@Composable
internal fun FinanceVariableInput(
    variable: FinanceVariable,
    selected: Boolean,
    value: String,
    symbol: String,
    error: String?,
    onSelect: (() -> Unit)?,
    onEdit: (String) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onSelect != null) {
            RadioButton(selected, onSelect, modifier = Modifier
                .testTag("finance-unknown-${variable.id}")
                .semantics { contentDescription = "Calculer ${variable.label}" })
        }
        val supporting = error ?: variable.explanation
        OutlinedTextField(
            value, onEdit, Modifier.weight(1f).bringFocusedFieldIntoView().testTag("finance-value-${variable.id}"),
            label = { Text(if (selected) "${variable.label} à calculer" else variable.label) },
            suffix = if (symbol.isEmpty()) null else ({ Text(symbol) }),
            supportingText = supporting?.let { { Text(it) } },
            readOnly = selected,
            singleLine = true,
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surface,
                focusedContainerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surface
            )
        )
        if (variable.allowNegative && !selected) {
            TextButton(
                onClick = { onEdit(if (value.startsWith("-") || value.startsWith("−")) value.drop(1) else "-" + value.removePrefix("+")) },
                modifier = Modifier.semantics { contentDescription = "Changer le signe de ${variable.label}" }
            ) { Text("±") }
        }
    }
}
