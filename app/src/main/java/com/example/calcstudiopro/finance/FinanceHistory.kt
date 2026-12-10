package com.example.calcstudiopro.finance

import java.time.Instant
import java.util.UUID

data class FinanceHistoryEntry(
    val id: String,
    val timestamp: Instant,
    val familyId: String,
    val toolId: String,
    val toolLabel: String,
    val inputs: FinanceInputs,
    val result: FinanceResult.Available,
    val displaySettings: FinanceSettings
) {
    companion object {
        internal fun create(calculation: FinanceCalculation, settings: FinanceSettings, now: Instant) =
            FinanceHistoryEntry(
                UUID.randomUUID().toString(), now, calculation.tool.family.id, calculation.tool.id,
                calculation.tool.label, calculation.inputs, calculation.result, settings
            )
    }
}

data class FinanceHistoryRecord(
    val id: String,
    val timestamp: Instant,
    val entry: FinanceHistoryEntry?
)

sealed interface FinanceRecall {
    data class Open(val tool: FinanceTool) : FinanceRecall
    data object Incompatible : FinanceRecall
    data object Unavailable : FinanceRecall
}

fun recallFinanceEntry(
    record: FinanceHistoryRecord,
    tools: Map<String, FinanceTool>,
    sessions: FinanceSessions
): FinanceRecall {
    val entry = record.entry ?: return FinanceRecall.Incompatible
    val tool = tools[entry.toolId]?.takeIf { it.engine != null } ?: return FinanceRecall.Unavailable
    val missingInput = tool.variables.any { tool.isEditable(it.id, entry.inputs.unknownId) && it.id !in entry.inputs.values }
    val missingOption = !entry.inputs.options.keys.containsAll(tool.initialInputs.options.keys)
    if (tool.family.id != entry.familyId || missingInput || missingOption || sessions.load(tool, entry.inputs) == null) {
        return FinanceRecall.Incompatible
    }
    return FinanceRecall.Open(tool)
}
