package com.example.calcstudiopro.functions.analysis.ui

import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.CompiledMathExpression
import com.example.calcstudiopro.domain.functions.DifferentiatedExpressionEvaluation
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyResult
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.domain.functions.analysis.RootSearchResult
import com.example.calcstudiopro.domain.functions.analysis.TangentNormalResult
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong

enum class FunctionAnalysisFamily(val label: String) {
    ROOTS_AND_INTERSECTIONS("Racines / intersections"),
    FUNCTION_STUDY("Étude de fonction"),
    DERIVATIVES("Dérivées"),
    TANGENT_NORMAL("Tangente / normale")
}

enum class FunctionAnalysisExecutionStatus {
    NO_RESULT, INVALID_FORM, READY, RUNNING, CANCELLATION_REQUESTED, CANCELLED,
    AVAILABLE, PARTIAL, STALE, TECHNICAL_ERROR
}

@JvmInline
value class FunctionAnalysisRequestId(val value: Long)

class FunctionAnalysisRequestIdGenerator(initialValue: Long = 0L) {
    private val counter = AtomicLong(initialValue)
    fun next(): FunctionAnalysisRequestId = FunctionAnalysisRequestId(counter.incrementAndGet())
}

data class FunctionAnalysisInputSnapshot(
    val slotId: FunctionSlotId,
    val validatedExpression: String,
    val colorArgb: Long,
    val compiledExpression: CompiledMathExpression
)

/** Immutable context snapshot; compiled ASTs are immutable and are shared without reparsing. */
class FunctionAnalysisContextSnapshot(
    val studyId: String,
    functions: List<FunctionAnalysisInputSnapshot>,
    parameters: Map<Char, Double>,
    val angleMode: FunctionAngleMode,
    val identityToken: String
) {
    val functions: List<FunctionAnalysisInputSnapshot> = Collections.unmodifiableList(functions.toList())
    val parameters: Map<Char, Double> = Collections.unmodifiableMap(parameters.toMap())
}

/** Captures only validated, compiled expressions and the parameters they actually reference. */
fun FunctionStudy.analysisContextSnapshot(slotIds: Set<FunctionSlotId>): FunctionAnalysisContextSnapshot {
    val selected = FunctionSlotId.ordered.filter { it in slotIds }.mapNotNull { slotId ->
        val slot = slot(slotId)
        val source = slot.validatedExpression?.takeIf(String::isNotBlank)
        val compiled = slot.compiledExpression
        if (source != null && compiled != null) {
            FunctionAnalysisInputSnapshot(slotId, source, slot.color.argb, compiled)
        } else {
            null
        }
    }
    val usedParameters = selected.flatMap { it.compiledExpression.metadata.parameterDependencies }.toSortedSet()
    val parameterSnapshot = usedParameters.associateWith { parameters.values[it] ?: 1.0 }
    val usesAngleMode = selected.any { it.compiledExpression.metadata.dependsOnAngleMode }
    val tokenParts = buildList {
        add(id.toString())
        if (usesAngleMode) add(angleMode.name)
        selected.forEach { add("${it.slotId.code}:${it.validatedExpression}") }
        parameterSnapshot.forEach { (name, value) -> add("$name=$value") }
    }
    return FunctionAnalysisContextSnapshot(id.toString(), selected, parameterSnapshot, angleMode, tokenParts.joinToString("|"))
}

fun FunctionAnalysisContextSnapshot.matchesCurrent(study: FunctionStudy, selectedSlots: Set<FunctionSlotId>): Boolean =
    identityToken == study.analysisContextSnapshot(selectedSlots).identityToken

object FunctionAnalysisIdentity {
    fun search(context: FunctionAnalysisContextSnapshot, first: FunctionSlotId, second: FunctionSlotId?, minimum: Double, maximum: Double, level: RootSearchLevel): String =
        listOf("search", context.identityToken, first.code, second?.code.orEmpty(), minimum.toBits(), maximum.toBits(), level.name).joinToString("|")

    fun study(context: FunctionAnalysisContextSnapshot, slot: FunctionSlotId, minimum: Double, maximum: Double, level: RootSearchLevel): String =
        listOf("study", context.identityToken, slot.code, minimum.toBits(), maximum.toBits(), level.name).joinToString("|")

    fun point(context: FunctionAnalysisContextSnapshot, slot: FunctionSlotId, x: Double, tangent: Boolean): String =
        listOf(if (tangent) "tangent" else "derivatives", context.identityToken, slot.code, x.toBits()).joinToString("|")
}

sealed interface FunctionAnalysisRequest {
    val requestId: FunctionAnalysisRequestId
    val context: FunctionAnalysisContextSnapshot
    val identityKey: String
    data class Search(
        override val requestId: FunctionAnalysisRequestId,
        override val context: FunctionAnalysisContextSnapshot,
        val firstSlot: FunctionSlotId,
        val secondSlot: FunctionSlotId? = null,
        val minimumX: Double,
        val maximumX: Double,
        val level: RootSearchLevel,
        override val identityKey: String
    ) : FunctionAnalysisRequest
    data class FunctionStudy(
        override val requestId: FunctionAnalysisRequestId,
        override val context: FunctionAnalysisContextSnapshot,
        val slot: FunctionSlotId,
        val minimumX: Double,
        val maximumX: Double,
        val level: RootSearchLevel,
        override val identityKey: String
    ) : FunctionAnalysisRequest
    data class DerivativesAt(
        override val requestId: FunctionAnalysisRequestId,
        override val context: FunctionAnalysisContextSnapshot,
        val slot: FunctionSlotId,
        val x: Double,
        override val identityKey: String
    ) : FunctionAnalysisRequest
    data class TangentNormalAt(
        override val requestId: FunctionAnalysisRequestId,
        override val context: FunctionAnalysisContextSnapshot,
        val slot: FunctionSlotId,
        val x: Double,
        override val identityKey: String
    ) : FunctionAnalysisRequest
}

sealed interface FunctionAnalysisUiState {
    data object NoResult : FunctionAnalysisUiState
    data class InvalidForm(val fieldErrors: Map<String, String>) : FunctionAnalysisUiState
    data object Ready : FunctionAnalysisUiState
    data class Running(val request: FunctionAnalysisRequest, val cancellationRequested: Boolean = false) : FunctionAnalysisUiState
    data object Cancelled : FunctionAnalysisUiState
    data class Available(val request: FunctionAnalysisRequest, val result: FunctionAnalysisResultPayload) : FunctionAnalysisUiState
    data class Partial(val request: FunctionAnalysisRequest, val result: FunctionAnalysisResultPayload, val diagnostics: List<String>) : FunctionAnalysisUiState
    data class Stale(val request: FunctionAnalysisRequest, val previousResult: FunctionAnalysisResultPayload) : FunctionAnalysisUiState
    data class TechnicalError(val message: String, val diagnostic: String? = null) : FunctionAnalysisUiState
}

sealed interface FunctionAnalysisResultPayload {
    data class Search(val result: RootSearchResult) : FunctionAnalysisResultPayload
data class Intersections(
        val result: RootSearchResult,
        val points: List<FunctionAnalysisIntersectionResult>,
        val supplementalScalarEvaluations: Int
    ) : FunctionAnalysisResultPayload
    data class Study(val result: FunctionNumericalStudyResult) : FunctionAnalysisResultPayload
    data class Derivatives(val result: DifferentiatedExpressionEvaluation) : FunctionAnalysisResultPayload
    data class TangentNormal(val result: TangentNormalResult) : FunctionAnalysisResultPayload
}

data class FunctionAnalysisIntersectionResult(
    val x: Double,
    val y: Double?,
    val status: String,
    val diagnostic: String? = null
)

data class ParsedXInterval(val minimum: Double, val maximum: Double)

data class XIntervalValidation(val value: ParsedXInterval? = null, val errors: Map<String, String> = emptyMap())

data class FunctionAnalysisSearchValidation(
    val interval: ParsedXInterval? = null,
    val intervalErrors: Map<String, String> = emptyMap(),
    val selectionError: String? = null
) {
    val isValid: Boolean get() = interval != null && selectionError == null
}

/** Coordinates are presentation data; a missing ordinate stays missing rather than being fabricated. */
data class FunctionAnalysisIntersectionPoint(
    val x: Double,
    val y: Double?,
    val status: String,
    val ordinateStatus: String? = null
)

enum class FunctionAnalysisMathColumnKind { POINT, INTERVAL, DOMAIN_BREAK }
enum class FunctionAnalysisIntervalClassification {
    INCREASING, DECREASING, CONSTANT, CONCAVE, CONVEX, AFFINE, OUT_OF_DOMAIN, INDETERMINATE, UNCERTAIN
}
enum class FunctionAnalysisPointClassification {
    REGULAR, ZERO, DOMAIN_BOUNDARY, DOMAIN_BREAK, UNDEFINED, INDETERMINATE, INFLECTION, UNCERTAIN
}

enum class FunctionAnalysisValueStatus { VALID, UNDEFINED, INDETERMINATE, NON_FINITE, UNSUPPORTED, UNSTABLE }

data class FunctionAnalysisDisplayedValue(
    val label: String,
    val formattedValue: String?,
    val status: FunctionAnalysisValueStatus,
    val diagnostic: String? = null
)

/** One aligned point/interval column for a variation or curvature table. */
data class FunctionAnalysisMathColumn(
    val kind: FunctionAnalysisMathColumnKind,
    val xLabel: String = "",
    val derivative: String = "",
    val secondDerivative: String = "",
    val functionValue: String = "",
    val variation: String = "",
    val curvature: String = "",
    val intervalClassification: FunctionAnalysisIntervalClassification? = null,
    val pointClassification: FunctionAnalysisPointClassification? = null,
    val accessibleStatus: String? = null
)

object FunctionAnalysisFormValidation {
    fun interval(minimumText: String, maximumText: String): XIntervalValidation {
        val errors = linkedMapOf<String, String>()
        val minimum = parseFinite(minimumText)
        val maximum = parseFinite(maximumText)
        if (minimum == null) errors["x-min"] = "Saisissez un nombre fini."
        if (maximum == null) errors["x-max"] = "Saisissez un nombre fini."
        if (minimum != null && maximum != null && minimum >= maximum) errors["x-max"] = "X max doit être supérieur à X min."
        return if (errors.isEmpty()) XIntervalValidation(ParsedXInterval(minimum!!, maximum!!)) else XIntervalValidation(errors = errors)
    }

    fun point(text: String): Double? = parseFinite(text)

    fun search(
        minimumText: String,
        maximumText: String,
        availableSlotCodes: Set<String>,
        firstSlotCode: String,
        secondSlotCode: String?,
        intersections: Boolean
    ): FunctionAnalysisSearchValidation {
        val interval = interval(minimumText, maximumText)
        val selectionError = when {
            intersections && availableSlotCodes.size < 2 -> "Deux fonctions validées et compilables sont nécessaires."
            firstSlotCode !in availableSlotCodes -> "Sélectionnez une fonction validée et compilable."
            intersections && (secondSlotCode == null || secondSlotCode !in availableSlotCodes) -> "Sélectionnez la deuxième fonction."
            intersections && secondSlotCode == firstSlotCode -> "Choisissez deux fonctions différentes."
            else -> null
        }
        return FunctionAnalysisSearchValidation(interval.value, interval.errors, selectionError)
    }

    private fun parseFinite(text: String): Double? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.count { it == ',' } > 1 || (',' in trimmed && '.' in trimmed)) return null
        return trimmed.replace('−', '-').replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)
    }
}
