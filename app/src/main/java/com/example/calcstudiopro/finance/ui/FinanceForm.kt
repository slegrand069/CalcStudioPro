package com.example.calcstudiopro.finance.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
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
import com.example.calcstudiopro.finance.FinanceValue
import com.example.calcstudiopro.finance.FinanceNumberPresentation
import com.example.calcstudiopro.finance.financeDisplayUnit
import com.example.calcstudiopro.finance.parseFinanceDraft
import com.example.calcstudiopro.finance.presentFinanceNumber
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
    validateLabel: String = "Valider le calcul",
    resultLabel: (String) -> String? = { it },
    onTable: (() -> Unit)? = null,
    onGraph: (() -> Unit)? = null,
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
            val selected = variable.id == form.unknownId
            val calculated = !tool.isEditable(variable.id, form.unknownId)
            val unit = tool.displayUnit(variable, form.options)
            val draft = if (calculated) "" else form.drafts[variable.id].orEmpty()
            val numericalValue = if (calculated) current?.values?.get(variable.id)
            else parseFinanceDraft(draft)?.let { FinanceValue(it, unit) }
            FinanceVariableInput(
                variable, selected,
                draft = draft,
                presentation = numericalValue?.let { presentFinanceNumber(it, settings) },
                symbol = financeDisplayUnit(unit, settings),
                error = invalid?.fields?.get(variable.id),
                onSelect = if (tool.reversible) ({ onSelect(variable.id) }) else null,
                onEdit = { onEdit(variable.id, it) },
                readOnly = calculated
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
        is FinanceResult.Explained -> result.message
    }
    statusText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    current?.values?.forEach { (id, value) ->
        if (id != form.unknownId && id != tool.complementaryFields[form.unknownId]) {
            val label = resultLabel(id)?.let { tool.variables.firstOrNull { field -> field.id == id }?.label ?: it }
                ?: return@forEach
            Text("$label · ${formatFinanceValue(value, settings)}")
        }
    }
    FinanceFormActions(
        enabled = current != null,
        onTable = onTable, onGraph = onGraph, onUnderstand = onUnderstand,
        saveLabel = validateLabel, onSave = onValidate, onReset = onReset,
        onCopy = {
            if (current != null) {
                val primary = current.values[form.unknownId]
                val text = primary?.number?.toString()?.replace('.', ',') ?: current.values.entries.joinToString("\n") {
                    "${it.key}\t${it.value.number.toString().replace('.', ',')}"
                }
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Résultat financier", text))) }
            }
        }
    )
}

@Composable
internal fun FinanceVariableInput(
    variable: FinanceVariable,
    selected: Boolean,
    draft: String,
    presentation: FinanceNumberPresentation?,
    symbol: String,
    error: String?,
    onSelect: (() -> Unit)?,
    onEdit: (String) -> Unit,
    readOnly: Boolean = selected
) {
    var editing by remember(variable.id, readOnly, symbol) { mutableStateOf(false) }
    val value = when {
        editing && !readOnly -> draft
        readOnly -> presentation?.label.orEmpty()
        else -> presentation?.text ?: draft
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onSelect != null) {
            RadioButton(selected, onSelect, modifier = Modifier
                .testTag("finance-unknown-${variable.id}")
                .semantics { contentDescription = "Calculer ${variable.label}" })
        }
        val supporting = error ?: if (presentation?.roundedToZero == true)
            "Valeur non nulle avant arrondi" else variable.explanation
        OutlinedTextField(
            value,
            onValueChange = { edited ->
                if (!readOnly && edited != value) {
                    editing = true
                    onEdit(edited)
                }
            },
            modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) editing = false }
                .bringFocusedFieldIntoView().testTag("finance-value-${variable.id}"),
            label = { Text(when {
                selected -> "${variable.label} à calculer"
                readOnly -> "${variable.label} · calculé"
                else -> variable.label
            }) },
            suffix = if (symbol.isEmpty()) null else ({ Text(symbol) }),
            supportingText = supporting?.let { { Text(it) } },
            readOnly = readOnly,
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
        if (variable.allowNegative && !readOnly) {
            TextButton(
                onClick = { onEdit(if (draft.startsWith("-") || draft.startsWith("−")) draft.drop(1) else "-" + draft.removePrefix("+")) },
                modifier = Modifier.semantics { contentDescription = "Changer le signe de ${variable.label}" }
            ) { Text("±") }
        }
    }
}
