package com.example.calcstudiopro.finance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@ConsistentCopyVisibility
data class FinanceFormState internal constructor(
    val unknownId: String?,
    val drafts: Map<String, String>,
    val options: Map<String, String>,
    val flows: List<FinanceFlow>,
    val result: FinanceResult = FinanceResult.Incomplete,
    internal val calculatedInputs: FinanceInputs? = null
) {
    val availableResult: FinanceResult.Available? get() = result as? FinanceResult.Available
    fun isEditable(variableId: String): Boolean = variableId != unknownId
}

private val incompleteNumber = Regex("[+-]?(?:[.,]|[0-9]+[.,]|[0-9.,]+[eE][+-]?)?")

private fun FinanceInputs.toForm() = FinanceFormState(
    unknownId, values.mapValues { it.value.number.toString().replace('.', ',') }, options.toMap(), flows.toList()
)

/** Owned by the activity ViewModel. Drafts never enter saved instance state or disk storage. */
class FinanceSessions {
    private val forms = MutableStateFlow<Map<String, FinanceFormState>>(emptyMap())
    val states = forms.asStateFlow()

    fun state(tool: FinanceTool): FinanceFormState =
        forms.value[tool.id] ?: update(tool, tool.initialInputs.toForm())

    fun edit(tool: FinanceTool, variableId: String, value: String): FinanceFormState {
        val form = state(tool)
        if (!form.isEditable(variableId) || tool.variables.none { it.id == variableId }) return form
        return update(tool, form.copy(drafts = form.drafts + (variableId to value)))
    }

    fun selectUnknown(tool: FinanceTool, variableId: String): FinanceFormState {
        val form = state(tool)
        val oldId = form.unknownId ?: return form
        if (oldId == variableId || tool.variables.none { it.id == variableId }) return form
        val oldVariable = tool.variables.first { it.id == oldId }
        val value = form.availableResult?.values?.get(oldId)?.takeIf {
            it.unit == oldVariable.unit && (oldVariable.allowNegative || it.number.signum() >= 0)
        }
        // Keep the hidden draft while a field is selected. Only a current usable result replaces it.
        val drafts = if (value == null) form.drafts
        else form.drafts + (oldId to value.number.toString().replace('.', ','))
        return update(tool, form.copy(unknownId = variableId, drafts = drafts))
    }

    fun setOptions(tool: FinanceTool, options: Map<String, String>): FinanceFormState? {
        val form = state(tool)
        if (!tool.accepts(FinanceInputs(form.unknownId, options = options, flows = form.flows))) return null
        return update(tool, form.copy(options = options.toMap()))
    }

    fun setFlows(tool: FinanceTool, flows: List<FinanceFlow>): FinanceFormState? {
        if (!tool.acceptsFlows) return null
        return update(tool, state(tool).copy(flows = flows.toList()))
    }

    fun reset(tool: FinanceTool): FinanceFormState = update(tool, tool.initialInputs.toForm())

    fun load(tool: FinanceTool, inputs: FinanceInputs): FinanceFormState? =
        if (tool.accepts(inputs)) update(tool, inputs.toForm()) else null

    fun validatedCalculation(tool: FinanceTool): FinanceCalculation? {
        val form = state(tool)
        val inputs = form.calculatedInputs ?: return null
        val result = form.availableResult ?: return null
        return FinanceCalculation(tool, inputs, result)
    }

    private fun update(tool: FinanceTool, form: FinanceFormState): FinanceFormState =
        calculate(tool, form).also { calculated -> forms.update { it + (tool.id to calculated) } }

    private fun calculate(tool: FinanceTool, form: FinanceFormState): FinanceFormState {
        val pending = form.copy(result = FinanceResult.Incomplete, calculatedInputs = null)
        val values = mutableMapOf<String, FinanceValue>()
        val errors = mutableMapOf<String, String>()
        var incomplete = false
        for (variable in tool.variables.filter { form.isEditable(it.id) }) {
            val text = form.drafts[variable.id].orEmpty().trim().replace('−', '-')
            val number = text.replace(',', '.').toBigDecimalOrNull()
            when {
                incompleteNumber.matches(text) -> incomplete = true
                number == null -> errors[variable.id] = "Nombre invalide"
                !variable.allowNegative && number.signum() < 0 -> errors[variable.id] = "Valeur négative interdite"
                else -> values[variable.id] = FinanceValue(number, variable.unit)
            }
        }
        if (errors.isNotEmpty()) return pending.copy(result = FinanceResult.Invalid(errors))
        if (incomplete || tool.engine == null) return pending
        val inputs = FinanceInputs(form.unknownId, values.toMap(), form.options, form.flows)
        val calculated = tool.engine.calculate(inputs)
        val unknown = tool.variables.firstOrNull { it.id == form.unknownId }
        val result = if (calculated is FinanceResult.Available && unknown != null) {
            val value = calculated.values[unknown.id]
            if (value == null || value.unit != unknown.unit || (!unknown.allowNegative && value.number.signum() < 0))
                FinanceResult.Indeterminate
            else calculated
        } else calculated
        return pending.copy(result = result, calculatedInputs = inputs)
    }
}

@ConsistentCopyVisibility
data class FinanceCalculation internal constructor(
    val tool: FinanceTool,
    val inputs: FinanceInputs,
    val result: FinanceResult.Available
)

data class FinanceExample(val toolId: String, val inputs: FinanceInputs) {
    fun load(tool: FinanceTool, sessions: FinanceSessions): FinanceFormState? =
        if (tool.id == toolId) sessions.load(tool, inputs) else null
}
