package com.example.calcstudiopro.functions.domain

import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import java.util.Collections
import java.util.UUID

/** Last accepted values for each analysis form. Invalid text is deliberately kept in the UI only. */
data class FunctionAnalysisFormSettings(
    val selectedSlot: FunctionSlotId = FunctionSlotId.F1,
    val secondSlot: FunctionSlotId = FunctionSlotId.F2,
    val minimumX: Double = -5.0,
    val maximumX: Double = 5.0,
    val pointX: Double = 2.0,
    val level: RootSearchLevel = RootSearchLevel.STANDARD
) {
    fun isValid(interval: Boolean): Boolean = pointX.isFinite() &&
        (!interval || (minimumX.isFinite() && maximumX.isFinite() && minimumX < maximumX))
}

data class FunctionAnalysisSettings(
    val roots: FunctionAnalysisFormSettings = FunctionAnalysisFormSettings(),
    val intersections: FunctionAnalysisFormSettings = FunctionAnalysisFormSettings(secondSlot = FunctionSlotId.F2),
    val functionStudy: FunctionAnalysisFormSettings = FunctionAnalysisFormSettings(),
    val derivatives: FunctionAnalysisFormSettings = FunctionAnalysisFormSettings(),
    val tangentNormal: FunctionAnalysisFormSettings = FunctionAnalysisFormSettings()
) {
    fun validationError(): String? = when {
        listOf(roots, intersections, functionStudy).any { !it.isValid(true) } -> "Invalid analysis interval"
        intersections.selectedSlot == intersections.secondSlot -> "Intersection functions must be distinct"
        listOf(derivatives, tangentNormal).any { !it.isValid(false) } -> "Invalid analysis point"
        else -> null
    }
}

enum class FunctionAnalysisHistoryType { ROOTS, INTERSECTIONS, FUNCTION_STUDY, DERIVATIVES, TANGENT_NORMAL }

/** Durable request snapshot only. This model intentionally has no result, AST, or execution state fields. */
class FunctionAnalysisHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampEpochMillis: Long,
    val type: FunctionAnalysisHistoryType,
    val studyId: FunctionStudyId,
    functionSlots: List<FunctionSlotId>,
    expressions: Map<FunctionSlotId, String>,
    parameters: Map<Char, Double>,
    val angleMode: FunctionAngleMode,
    val minimumX: Double? = null,
    val maximumX: Double? = null,
    val pointX: Double? = null,
    val level: RootSearchLevel? = null
) {
    val functionSlots: List<FunctionSlotId> = Collections.unmodifiableList(functionSlots.toList())
    val expressions: Map<FunctionSlotId, String> = Collections.unmodifiableMap(LinkedHashMap(expressions))
    val parameters: Map<Char, Double> = Collections.unmodifiableMap(LinkedHashMap(parameters))

    fun validationError(): String? = when {
        id.isBlank() || id.length > MAX_ID_LENGTH -> "Invalid history ID"
        timestampEpochMillis < 0 -> "Invalid history timestamp"
        functionSlots.isEmpty() || functionSlots.size > 2 || functionSlots.distinct().size != functionSlots.size -> "Invalid history function selection"
        (type == FunctionAnalysisHistoryType.INTERSECTIONS && functionSlots.size != 2) ||
            (type != FunctionAnalysisHistoryType.INTERSECTIONS && functionSlots.size != 1) -> "Invalid history function selection"
        expressions.keys != functionSlots.toSet() || expressions.values.any { it.isBlank() || it.length > MAX_EXPRESSION_LENGTH } -> "Invalid history expressions"
        parameters.size > MAX_PARAMETERS || parameters.any { !it.key.isLetter() || it.key.lowercaseChar() in setOf('x', 'e', 't', 'π') || !it.value.isFinite() } -> "Invalid history parameters"
        (minimumX == null) != (maximumX == null) -> "Incomplete history interval"
        minimumX != null && (!minimumX.isFinite() || maximumX == null || !maximumX.isFinite() || minimumX >= maximumX) -> "Invalid history interval"
        pointX != null && !pointX.isFinite() -> "Invalid history point"
        (type == FunctionAnalysisHistoryType.ROOTS || type == FunctionAnalysisHistoryType.INTERSECTIONS || type == FunctionAnalysisHistoryType.FUNCTION_STUDY) &&
            (minimumX == null || level == null || pointX != null) -> "Missing interval analysis fields"
        (type == FunctionAnalysisHistoryType.DERIVATIVES || type == FunctionAnalysisHistoryType.TANGENT_NORMAL) &&
            (pointX == null || minimumX != null || level != null) -> "Missing point analysis field"
        else -> null
    }

    fun equivalentTo(other: FunctionAnalysisHistoryEntry): Boolean = type == other.type && studyId == other.studyId &&
        functionSlots == other.functionSlots && expressions == other.expressions && parameters == other.parameters &&
        angleMode == other.angleMode && minimumX?.toBits() == other.minimumX?.toBits() &&
        maximumX?.toBits() == other.maximumX?.toBits() && pointX?.toBits() == other.pointX?.toBits() && level == other.level

    fun refreshed(timestamp: Long): FunctionAnalysisHistoryEntry = FunctionAnalysisHistoryEntry(
        id, timestamp, type, studyId, functionSlots, expressions, parameters, angleMode,
        minimumX, maximumX, pointX, level
    )

    /** Re-associates a copied request with a duplicated study while preserving its stable entry ID and snapshot. */
    fun withStudyId(newStudyId: FunctionStudyId): FunctionAnalysisHistoryEntry =
        if (studyId == newStudyId) this else FunctionAnalysisHistoryEntry(
            id, timestampEpochMillis, type, newStudyId, functionSlots, expressions, parameters, angleMode,
            minimumX, maximumX, pointX, level
        )

    override fun equals(other: Any?): Boolean = other is FunctionAnalysisHistoryEntry && id == other.id &&
        timestampEpochMillis == other.timestampEpochMillis && type == other.type && studyId == other.studyId &&
        functionSlots == other.functionSlots && expressions == other.expressions && parameters == other.parameters &&
        angleMode == other.angleMode && minimumX?.toBits() == other.minimumX?.toBits() &&
        maximumX?.toBits() == other.maximumX?.toBits() && pointX?.toBits() == other.pointX?.toBits() && level == other.level

    override fun hashCode(): Int = listOf(id, timestampEpochMillis, type, studyId, functionSlots, expressions,
        parameters, angleMode, minimumX?.toBits(), maximumX?.toBits(), pointX?.toBits(), level).hashCode()

    companion object {
        const val MAX_ID_LENGTH = 80
        const val MAX_EXPRESSION_LENGTH = 4096
        const val MAX_PARAMETERS = 128
        const val MAX_ENTRIES = 30
    }
}

fun normalizeAnalysisHistory(entries: List<FunctionAnalysisHistoryEntry>): List<FunctionAnalysisHistoryEntry> {
    require(entries.all { it.validationError() == null })
    val normalized = ArrayList<FunctionAnalysisHistoryEntry>(entries.size)
    entries.sortedByDescending { it.timestampEpochMillis }.forEach { entry ->
        val previous = normalized.lastOrNull()
        if (previous?.equivalentTo(entry) == true) normalized[normalized.lastIndex] = previous.refreshed(entry.timestampEpochMillis)
        else normalized += entry
    }
    return Collections.unmodifiableList(normalized.take(FunctionAnalysisHistoryEntry.MAX_ENTRIES))
}
