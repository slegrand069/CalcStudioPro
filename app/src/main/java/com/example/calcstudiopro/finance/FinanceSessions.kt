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
    internal val calculatedInputs: FinanceInputs? = null,
    val complementaryId: String? = null
) {
    val availableResult: FinanceResult.Available? get() = result as? FinanceResult.Available
    fun isEditable(variableId: String): Boolean = variableId != unknownId && variableId != complementaryId
}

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
        if (!tool.isEditable(variableId, form.unknownId) || tool.variables.none { it.id == variableId }) return form
        if (form.drafts[variableId] == value) return form
        return update(tool, form.copy(drafts = form.drafts + (variableId to value)))
    }

    fun selectUnknown(tool: FinanceTool, variableId: String): FinanceFormState {
        val form = state(tool)
        val oldId = form.unknownId ?: return form
        if (oldId == variableId || tool.variables.none { it.id == variableId }) return form
        val released = tool.variables.filter {
            !tool.isEditable(it.id, oldId) && tool.isEditable(it.id, variableId)
        }
        val drafts = form.drafts.toMutableMap()
        for (field in released) {
            val value = form.availableResult?.values?.get(field.id)?.takeIf {
                it.unit == tool.displayUnit(field, form.options) && (field.allowNegative || it.number.signum() >= 0)
            }
            if (value != null) drafts[field.id] = value.number.toString().replace('.', ',')
        }
        return update(tool, form.copy(unknownId = variableId, drafts = drafts))
    }

    fun setOptions(
        tool: FinanceTool,
        options: Map<String, String>,
        transformDrafts: (Map<String, String>) -> Map<String, String> = { it }
    ): FinanceFormState? {
        val form = state(tool)
        if (!tool.accepts(FinanceInputs(form.unknownId, options = options, flows = form.flows))) return null
        return update(tool, form.copy(options = options.toMap(), drafts = transformDrafts(form.drafts)))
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
        val pending = form.copy(
            result = FinanceResult.Incomplete,
            calculatedInputs = null,
            complementaryId = tool.complementaryFields[form.unknownId]
        )
        val values = mutableMapOf<String, FinanceValue>()
        val errors = mutableMapOf<String, String>()
        var incomplete = false
        for (variable in tool.variables.filter { tool.isEditable(it.id, form.unknownId) }) {
            val text = normalizeFinanceDraft(form.drafts[variable.id].orEmpty())
            val number = text.replace(',', '.').toBigDecimalOrNull()
            when {
                incompleteFinanceNumber.matches(text) -> incomplete = true
                number == null -> errors[variable.id] = "Nombre invalide"
                !variable.allowNegative && number.signum() < 0 -> errors[variable.id] = "Valeur négative interdite"
                else -> values[variable.id] = FinanceValue(number, tool.displayUnit(variable, form.options))
            }
        }
        if (errors.isNotEmpty()) return pending.copy(result = FinanceResult.Invalid(errors))
        if (incomplete || tool.engine == null) return pending
        val inputs = FinanceInputs(form.unknownId, values.toMap(), form.options, form.flows)
        val calculated = tool.engine.calculate(inputs)
        val unknown = tool.variables.firstOrNull { it.id == form.unknownId }
        val result = if (calculated is FinanceResult.Available && unknown != null) {
            val value = calculated.values[unknown.id]
            if (value == null || value.unit != tool.displayUnit(unknown, form.options) ||
                (!unknown.allowNegative && value.number.signum() < 0))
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
